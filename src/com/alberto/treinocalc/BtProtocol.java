package com.alberto.treinocalc;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

/**
 * Protocolo Bluetooth RFCOMM entre relógio e celular (v21+), lógica pura.
 *
 * Sem nenhum import de Android: só framing, chunking, handshake e backoff,
 * testáveis na JVM desktop (tests/BtProtocolTest.java). Quem abre o socket
 * RFCOMM (BluetoothServerSocket no relógio, BluetoothSocket no celular)
 * usa SERVICE_UUID dos dois lados e empurra os bytes lidos para o Decoder.
 *
 * Formato do frame (big-endian):
 *   [0..1]   magic "TC" (0x54 0x43)
 *   [2]      versão do protocolo (PROTOCOL_VERSION)
 *   [3]      tipo (HELLO, DATA_CHUNK, ...)
 *   [4..7]   sequência (int; quem envia incrementa, pode dar a volta)
 *   [8..11]  tamanho do payload (0..MAX_PAYLOAD_SIZE)
 *   [12..]   payload
 *   [fim-4]  CRC32 de todos os bytes anteriores do frame
 *
 * Fluxo típico de sincronização (payload de dados = backup texto/JSON):
 *   celular -> HELLO            (buildHello: app, versão, aparelho, séries)
 *   relógio -> HELLO_ACK        (idem, do lado do relógio)
 *   celular -> REQUEST_DATA     (payload texto livre, ex.: "backup")
 *   relógio -> DATA_CHUNK x N   (splitChunks; cada chunk é autodescritivo)
 *   relógio -> DATA_END         (buildDataEnd: total, tamanho, CRC geral)
 *   celular -> ACK              (payload texto; ou NACK com os índices que
 *                                faltam, buildMissingList, para retomar)
 *   celular -> PUSH_DATA        (anuncia envio celular->relógio; em seguida
 *                                vêm DATA_CHUNK/DATA_END como acima, e o
 *                                relógio responde RESULT com texto do que
 *                                foi importado/mesclado)
 *   qualquer lado -> PING/PONG  (keepalive), ERROR (texto), BYE (encerra)
 *
 * ACK, NACK, RESULT e ERROR carregam payload de texto UTF-8 por convenção.
 * NACK de retomada: texto gerado por buildMissingList (índices separados
 * por vírgula); quem enviou reenvia só aqueles chunks, reconstruídos com
 * chunkPayload(transferId, dados, indice) — sem precisar reenviar tudo.
 */
public class BtProtocol {

    /**
     * UUID fixo do serviço RFCOMM do Treino. É um UUID customizado
     * (NÃO o SPP padrão 00001101-...), gerado uma única vez para este app:
     * os dois lados precisam usar exatamente este valor, para sempre —
     * trocar o UUID quebra a compatibilidade com versões já instaladas.
     * No Android: UUID.fromString(BtProtocol.SERVICE_UUID).
     */
    public static final String SERVICE_UUID =
            "553fe41d-06fb-495b-8b98-49c3bfbf8b3a";

    /**
     * UUID do canal RFCOMM inseguro de reserva (v121). UUID separado de
     * propósito: registrar o mesmo UUID em listener seguro e inseguro ao
     * mesmo tempo deixa o SDP ambíguo e o celular pode cair no canal
     * errado. O relógio escuta os dois canais; o celular tenta primeiro
     * o seguro (SERVICE_UUID) e, se a conexão/handshake falhar, o
     * inseguro (este). Relógios pareados pelo app Wearable nem sempre
     * aceitam canal clássico seguro de um app comum — foi o sintoma da
     * v120 ("read failed, socket might closed or timeout, read ret: -1").
     */
    public static final String SERVICE_UUID_INSECURE =
            "553fe41d-06fb-495b-8b98-49c3bfbf8b3b";

    public static final int PROTOCOL_VERSION = 1;

    /** Identificação do app no handshake; o outro lado rejeita se diferir. */
    public static final String APP_ID = "com.alberto.treinocalc";

    // Tipos de mensagem.
    public static final int HELLO = 1;        // abertura (celular -> relógio)
    public static final int HELLO_ACK = 2;    // resposta do handshake
    public static final int REQUEST_DATA = 3; // pede os dados (backup)
    public static final int DATA_CHUNK = 4;   // um pedaço dos dados
    public static final int DATA_END = 5;     // fim da transferência
    public static final int ACK = 6;          // recebido e íntegro
    public static final int NACK = 7;         // faltam chunks (lista no texto)
    public static final int PUSH_DATA = 8;    // celular vai enviar dados
    public static final int RESULT = 9;       // resultado da importação
    public static final int PING = 10;
    public static final int PONG = 11;
    public static final int ERROR = 12;       // texto descrevendo o erro
    public static final int BYE = 13;         // encerramento limpo

    /** Bytes de dados por chunk (sem contar o cabeçalho do chunk). */
    public static final int MAX_CHUNK_SIZE = 1024;

    /** Cabeçalho do payload de um DATA_CHUNK (ver parseChunk). */
    public static final int CHUNK_HEADER_SIZE = 20;

    /** Maior payload aceito num frame (chunks usam bem menos que isto). */
    public static final int MAX_PAYLOAD_SIZE = 8192;

    /** Maior transferência aceita (backup de texto fica muito abaixo). */
    public static final int MAX_TOTAL_LENGTH = 16 * 1024 * 1024;

    public static final int HEADER_SIZE = 12;
    public static final int TRAILER_SIZE = 4; // CRC32
    public static final int MAX_FRAME_SIZE =
            HEADER_SIZE + MAX_PAYLOAD_SIZE + TRAILER_SIZE;

    private static final int MAGIC_0 = 0x54; // 'T'
    private static final int MAGIC_1 = 0x43; // 'C'

    // Códigos de erro do ProtocolException.
    public static final int ERR_MAGIC = 1;
    public static final int ERR_VERSION = 2;
    public static final int ERR_TYPE = 3;
    public static final int ERR_LENGTH = 4;
    public static final int ERR_CRC = 5;         // CRC do frame
    public static final int ERR_CHUNK = 6;       // chunk inconsistente
    public static final int ERR_PAYLOAD_CRC = 7; // CRC dos dados remontados
    public static final int ERR_HELLO = 8;

    /** Erro de protocolo detectável/testável (frame ou chunk inválido). */
    public static class ProtocolException extends Exception {
        public final int code;

        public ProtocolException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    /** Um frame decodificado. payload é cópia; tratar como somente leitura. */
    public static class Frame {
        public final int type;
        public final int seq;
        public final byte[] payload;

        public Frame(int type, int seq, byte[] payload) {
            this.type = type;
            this.seq = seq;
            this.payload = payload == null
                    ? new byte[0] : Arrays.copyOf(payload, payload.length);
        }

        /** Payload interpretado como texto UTF-8. */
        public String payloadText() {
            return text(payload);
        }

        @Override
        public String toString() {
            return "Frame{" + typeName(type) + " seq=" + seq
                    + " payload=" + payload.length + "B}";
        }
    }

    // ------------------------------------------------------------------
    // Utilidades básicas
    // ------------------------------------------------------------------

    public static boolean isValidType(int type) {
        return type >= HELLO && type <= BYE;
    }

    public static String typeName(int type) {
        switch (type) {
            case HELLO: return "HELLO";
            case HELLO_ACK: return "HELLO_ACK";
            case REQUEST_DATA: return "REQUEST_DATA";
            case DATA_CHUNK: return "DATA_CHUNK";
            case DATA_END: return "DATA_END";
            case ACK: return "ACK";
            case NACK: return "NACK";
            case PUSH_DATA: return "PUSH_DATA";
            case RESULT: return "RESULT";
            case PING: return "PING";
            case PONG: return "PONG";
            case ERROR: return "ERROR";
            case BYE: return "BYE";
            default: return "DESCONHECIDO(" + type + ")";
        }
    }

    public static byte[] utf8(String s) {
        try {
            return (s == null ? "" : s).getBytes("UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 indisponível", e);
        }
    }

    public static String text(byte[] bytes) {
        if (bytes == null) return "";
        try {
            return new String(bytes, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 indisponível", e);
        }
    }

    /** CRC32 (sem sinal, 0..2^32-1) dos bytes dados. */
    public static long crc32(byte[] data, int off, int len) {
        CRC32 crc = new CRC32();
        if (data != null && len > 0) crc.update(data, off, len);
        return crc.getValue();
    }

    public static long crc32(byte[] data) {
        return data == null ? crc32(null, 0, 0) : crc32(data, 0, data.length);
    }

    private static void putInt(byte[] b, int off, int v) {
        b[off] = (byte) (v >>> 24);
        b[off + 1] = (byte) (v >>> 16);
        b[off + 2] = (byte) (v >>> 8);
        b[off + 3] = (byte) v;
    }

    private static int getInt(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16)
                | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    // ------------------------------------------------------------------
    // Framing: encode + decoder incremental
    // ------------------------------------------------------------------

    /**
     * Monta um frame pronto para escrever no socket.
     * payload null vira payload vazio.
     */
    public static byte[] encodeFrame(int type, int seq, byte[] payload) {
        if (!isValidType(type)) {
            throw new IllegalArgumentException("tipo inválido: " + type);
        }
        int len = payload == null ? 0 : payload.length;
        if (len > MAX_PAYLOAD_SIZE) {
            throw new IllegalArgumentException(
                    "payload de " + len + "B acima do máximo "
                            + MAX_PAYLOAD_SIZE + "B (use chunks)");
        }
        byte[] frame = new byte[HEADER_SIZE + len + TRAILER_SIZE];
        frame[0] = (byte) MAGIC_0;
        frame[1] = (byte) MAGIC_1;
        frame[2] = (byte) PROTOCOL_VERSION;
        frame[3] = (byte) type;
        putInt(frame, 4, seq);
        putInt(frame, 8, len);
        if (len > 0) System.arraycopy(payload, 0, frame, HEADER_SIZE, len);
        putInt(frame, HEADER_SIZE + len,
                (int) crc32(frame, 0, HEADER_SIZE + len));
        return frame;
    }

    public static byte[] encodeFrame(int type, int seq) {
        return encodeFrame(type, seq, null);
    }

    /** Atalho para mensagens de texto (HELLO, ACK, RESULT, ERROR...). */
    public static byte[] encodeTextFrame(int type, int seq, String payload) {
        return encodeFrame(type, seq, utf8(payload));
    }

    /**
     * Decoder incremental: aceita bytes parciais (como vêm do socket, em
     * pedaços de qualquer tamanho) e devolve os frames que se completaram.
     *
     * Frame corrompido (magic/versão/tipo/tamanho/CRC inválidos) lança
     * ProtocolException com o código do problema e "envenena" o decoder:
     * feeds seguintes lançam IllegalStateException até reset(). Num stream
     * RFCOMM íntegro isso só acontece com bug ou dessincronia — melhor
     * falhar alto e reconectar do que tentar adivinhar ressincronia.
     */
    public static class Decoder {
        private byte[] buf = new byte[2048];
        private int start = 0;
        private int end = 0;
        private boolean failed = false;

        public List<Frame> feed(byte[] data) throws ProtocolException {
            return data == null
                    ? feed(new byte[0], 0, 0) : feed(data, 0, data.length);
        }

        public List<Frame> feed(byte[] data, int off, int len)
                throws ProtocolException {
            if (failed) {
                throw new IllegalStateException(
                        "decoder em estado de erro; chame reset()");
            }
            if (data == null || len < 0 || off < 0 || off + len > data.length) {
                throw new IllegalArgumentException("faixa inválida no feed");
            }
            append(data, off, len);
            List<Frame> frames = new ArrayList<Frame>();
            try {
                Frame f;
                while ((f = tryParse()) != null) frames.add(f);
            } catch (ProtocolException e) {
                failed = true;
                throw e;
            }
            if (start == end) {
                start = 0;
                end = 0;
            }
            return frames;
        }

        /** Bytes guardados aguardando o resto de um frame. */
        public int bufferedBytes() {
            return end - start;
        }

        public boolean isFailed() {
            return failed;
        }

        /** Limpa buffer e estado de erro (ex.: após reconectar). */
        public void reset() {
            start = 0;
            end = 0;
            failed = false;
        }

        private void append(byte[] data, int off, int len) {
            if (len == 0) return;
            if (buf.length - end < len) {
                int buffered = end - start;
                if (start > 0) {
                    System.arraycopy(buf, start, buf, 0, buffered);
                    start = 0;
                    end = buffered;
                }
                if (buf.length - end < len) {
                    int cap = buf.length;
                    while (cap - end < len) cap *= 2;
                    buf = Arrays.copyOf(buf, cap);
                }
            }
            System.arraycopy(data, off, buf, end, len);
            end += len;
        }

        /** Um frame completo, ou null se ainda faltam bytes. */
        private Frame tryParse() throws ProtocolException {
            int available = end - start;
            if (available == 0) return null;
            if ((buf[start] & 0xFF) != MAGIC_0
                    || (available >= 2 && (buf[start + 1] & 0xFF) != MAGIC_1)) {
                throw new ProtocolException(ERR_MAGIC,
                        "magic inválido (esperado \"TC\")");
            }
            if (available >= 3 && (buf[start + 2] & 0xFF) != PROTOCOL_VERSION) {
                throw new ProtocolException(ERR_VERSION,
                        "versão de protocolo incompatível: "
                                + (buf[start + 2] & 0xFF)
                                + " (esperado " + PROTOCOL_VERSION + ")");
            }
            if (available >= 4 && !isValidType(buf[start + 3] & 0xFF)) {
                throw new ProtocolException(ERR_TYPE,
                        "tipo de mensagem desconhecido: "
                                + (buf[start + 3] & 0xFF));
            }
            if (available < HEADER_SIZE) return null;
            int payloadLen = getInt(buf, start + 8);
            if (payloadLen < 0 || payloadLen > MAX_PAYLOAD_SIZE) {
                throw new ProtocolException(ERR_LENGTH,
                        "tamanho de payload inválido: " + payloadLen);
            }
            int frameLen = HEADER_SIZE + payloadLen + TRAILER_SIZE;
            if (available < frameLen) return null;
            long expected = getInt(buf, start + HEADER_SIZE + payloadLen)
                    & 0xFFFFFFFFL;
            long actual = crc32(buf, start, HEADER_SIZE + payloadLen);
            if (actual != expected) {
                throw new ProtocolException(ERR_CRC,
                        "CRC do frame não confere (seq="
                                + getInt(buf, start + 4) + ")");
            }
            Frame frame = new Frame(buf[start + 3] & 0xFF,
                    getInt(buf, start + 4),
                    Arrays.copyOfRange(buf, start + HEADER_SIZE,
                            start + HEADER_SIZE + payloadLen));
            start += frameLen;
            return frame;
        }
    }

    // ------------------------------------------------------------------
    // Chunking: dividir os dados e remontar do outro lado
    //
    // Payload de um DATA_CHUNK (big-endian):
    //   [0..3]   transferId  (identifica a transferência; muda a cada envio)
    //   [4..7]   index       (0..total-1)
    //   [8..11]  total       (quantidade de chunks)
    //   [12..15] totalLength (tamanho dos dados completos, em bytes)
    //   [16..19] CRC32 dos dados completos
    //   [20..]   dados deste chunk (até MAX_CHUNK_SIZE bytes)
    //
    // Cada chunk é autodescritivo de propósito: o receptor remonta mesmo
    // recebendo fora de ordem, duplicado, ou retomando após reconexão —
    // basta pedir os índices que faltam (missingIndexes) e o emissor
    // reconstruir só aqueles com chunkPayload(...).
    // Dados vazios viram um único chunk de 0 bytes (total=1).
    // ------------------------------------------------------------------

    /** Um chunk já interpretado (parseChunk). */
    public static class Chunk {
        public final int transferId;
        public final int index;
        public final int total;
        public final int totalLength;
        public final long payloadCrc; // CRC32 dos dados completos
        public final byte[] data;

        public Chunk(int transferId, int index, int total, int totalLength,
                     long payloadCrc, byte[] data) {
            this.transferId = transferId;
            this.index = index;
            this.total = total;
            this.totalLength = totalLength;
            this.payloadCrc = payloadCrc;
            this.data = data == null
                    ? new byte[0] : Arrays.copyOf(data, data.length);
        }
    }

    /** Quantos chunks um payload deste tamanho gera (mínimo 1). */
    public static int chunkCount(int totalLength) {
        if (totalLength < 0 || totalLength > MAX_TOTAL_LENGTH) {
            throw new IllegalArgumentException(
                    "tamanho total inválido: " + totalLength);
        }
        return totalLength == 0
                ? 1 : (totalLength + MAX_CHUNK_SIZE - 1) / MAX_CHUNK_SIZE;
    }

    /** Tamanho esperado dos dados do chunk de índice dado. */
    public static int chunkDataLength(int totalLength, int index) {
        int total = chunkCount(totalLength);
        if (index < 0 || index >= total) {
            throw new IllegalArgumentException(
                    "índice de chunk fora da faixa: " + index + "/" + total);
        }
        if (totalLength == 0) return 0;
        return index < total - 1
                ? MAX_CHUNK_SIZE
                : totalLength - MAX_CHUNK_SIZE * (total - 1);
    }

    /**
     * Monta o payload de um chunk específico a partir dos dados completos.
     * É o que o emissor usa na retomada: reenviar só os índices pedidos.
     */
    public static byte[] chunkPayload(int transferId, byte[] data, int index) {
        byte[] full = data == null ? new byte[0] : data;
        int total = chunkCount(full.length);
        int dataLen = chunkDataLength(full.length, index);
        return buildChunkPayload(transferId, index, total, full.length,
                crc32(full), full, index * MAX_CHUNK_SIZE, dataLen);
    }

    /**
     * Monta o payload de um chunk a partir das peças (valida consistência:
     * total, índice e tamanho dos dados precisam bater com totalLength).
     */
    public static byte[] buildChunkPayload(int transferId, int index,
            int total, int totalLength, long payloadCrc,
            byte[] data, int off, int len) {
        if (total != chunkCount(totalLength)) {
            throw new IllegalArgumentException("total de chunks " + total
                    + " incompatível com " + totalLength + " bytes");
        }
        if (len != chunkDataLength(totalLength, index)) {
            throw new IllegalArgumentException("chunk " + index + " com "
                    + len + " bytes, esperado "
                    + chunkDataLength(totalLength, index));
        }
        if (len > 0 && (data == null || off < 0 || off + len > data.length)) {
            throw new IllegalArgumentException("faixa de dados inválida");
        }
        byte[] payload = new byte[CHUNK_HEADER_SIZE + len];
        putInt(payload, 0, transferId);
        putInt(payload, 4, index);
        putInt(payload, 8, total);
        putInt(payload, 12, totalLength);
        putInt(payload, 16, (int) payloadCrc);
        if (len > 0) {
            System.arraycopy(data, off, payload, CHUNK_HEADER_SIZE, len);
        }
        return payload;
    }

    /** Divide os dados em payloads de DATA_CHUNK, em ordem. */
    public static List<byte[]> splitChunks(int transferId, byte[] data) {
        byte[] full = data == null ? new byte[0] : data;
        int total = chunkCount(full.length);
        List<byte[]> chunks = new ArrayList<byte[]>(total);
        for (int i = 0; i < total; i++) {
            chunks.add(chunkPayload(transferId, full, i));
        }
        return chunks;
    }

    /**
     * Interpreta e valida o payload de um DATA_CHUNK recebido.
     * Lança ProtocolException (ERR_CHUNK) se algo estiver inconsistente.
     */
    public static Chunk parseChunk(byte[] payload) throws ProtocolException {
        if (payload == null || payload.length < CHUNK_HEADER_SIZE) {
            throw new ProtocolException(ERR_CHUNK, "chunk curto demais");
        }
        int transferId = getInt(payload, 0);
        int index = getInt(payload, 4);
        int total = getInt(payload, 8);
        int totalLength = getInt(payload, 12);
        long payloadCrc = getInt(payload, 16) & 0xFFFFFFFFL;
        if (totalLength < 0 || totalLength > MAX_TOTAL_LENGTH
                || total != chunkCountSafe(totalLength)
                || index < 0 || index >= total
                || payload.length - CHUNK_HEADER_SIZE
                        != chunkDataLength(totalLength, index)) {
            throw new ProtocolException(ERR_CHUNK,
                    "chunk inconsistente (index=" + index + " total=" + total
                            + " totalLength=" + totalLength + " dados="
                            + (payload.length - CHUNK_HEADER_SIZE) + "B)");
        }
        return new Chunk(transferId, index, total, totalLength, payloadCrc,
                Arrays.copyOfRange(payload, CHUNK_HEADER_SIZE, payload.length));
    }

    private static int chunkCountSafe(int totalLength) {
        return (totalLength < 0 || totalLength > MAX_TOTAL_LENGTH)
                ? -1 : chunkCount(totalLength);
    }

    /**
     * Remonta os dados a partir dos chunks recebidos, em qualquer ordem.
     * O primeiro chunk fixa transferId/total/totalLength/CRC esperados;
     * chunk de outra transferência ou inconsistente lança ProtocolException.
     * Duplicado idêntico é ignorado (accept retorna false); duplicado com
     * dados diferentes para o mesmo índice é erro.
     */
    public static class Reassembler {
        private int transferId;
        private int total = -1; // -1 = nenhum chunk ainda
        private int totalLength;
        private long payloadCrc;
        private byte[][] chunks;
        private int received = 0;

        /** Aceita o payload cru de um DATA_CHUNK. */
        public boolean accept(byte[] chunkPayload) throws ProtocolException {
            return accept(parseChunk(chunkPayload));
        }

        /** true se o chunk era novo; false se era duplicado idêntico. */
        public boolean accept(Chunk chunk) throws ProtocolException {
            if (chunk == null) {
                throw new ProtocolException(ERR_CHUNK, "chunk null");
            }
            if (total < 0) {
                transferId = chunk.transferId;
                total = chunk.total;
                totalLength = chunk.totalLength;
                payloadCrc = chunk.payloadCrc;
                chunks = new byte[total][];
            } else if (chunk.transferId != transferId
                    || chunk.total != total
                    || chunk.totalLength != totalLength
                    || chunk.payloadCrc != payloadCrc) {
                throw new ProtocolException(ERR_CHUNK,
                        "chunk de outra transferência (transferId="
                                + chunk.transferId + ", esperado "
                                + transferId + ")");
            }
            byte[] existing = chunks[chunk.index];
            if (existing != null) {
                if (Arrays.equals(existing, chunk.data)) return false;
                throw new ProtocolException(ERR_CHUNK,
                        "chunk " + chunk.index
                                + " duplicado com dados diferentes");
            }
            chunks[chunk.index] =
                    Arrays.copyOf(chunk.data, chunk.data.length);
            received++;
            return true;
        }

        public boolean isStarted() {
            return total >= 0;
        }

        public boolean isComplete() {
            return total >= 0 && received == total;
        }

        public int receivedCount() {
            return received;
        }

        /** Total de chunks, ou -1 se nenhum chunk chegou ainda. */
        public int totalChunks() {
            return total;
        }

        public int transferId() {
            return transferId;
        }

        public int totalLength() {
            return totalLength;
        }

        public boolean hasChunk(int index) {
            return chunks != null && index >= 0 && index < total
                    && chunks[index] != null;
        }

        /** Índices que ainda faltam (para NACK/retomada), em ordem. */
        public List<Integer> missingIndexes() {
            List<Integer> missing = new ArrayList<Integer>();
            if (total < 0) return missing;
            for (int i = 0; i < total; i++) {
                if (chunks[i] == null) missing.add(Integer.valueOf(i));
            }
            return missing;
        }

        /** 0..100; 0 se nada chegou, 100 quando completo. */
        public int progressPercent() {
            return total <= 0 ? 0 : (received * 100) / total;
        }

        /**
         * Dados remontados, com o CRC geral conferido.
         * IllegalStateException se ainda faltam chunks;
         * ProtocolException (ERR_PAYLOAD_CRC) se o CRC não conferir.
         */
        public byte[] assemble() throws ProtocolException {
            if (!isComplete()) {
                throw new IllegalStateException("transferência incompleta: "
                        + received + "/" + Math.max(total, 0) + " chunks");
            }
            byte[] full = new byte[totalLength];
            for (int i = 0; i < total; i++) {
                System.arraycopy(chunks[i], 0, full,
                        i * MAX_CHUNK_SIZE, chunks[i].length);
            }
            if (crc32(full) != payloadCrc) {
                throw new ProtocolException(ERR_PAYLOAD_CRC,
                        "CRC dos dados remontados não confere");
            }
            return full;
        }

        /** assemble() se completo; null se ainda faltam chunks. */
        public byte[] assembleIfComplete() throws ProtocolException {
            return isComplete() ? assemble() : null;
        }

        /** Esquece tudo (nova transferência / reconexão). */
        public void reset() {
            total = -1;
            totalLength = 0;
            payloadCrc = 0;
            chunks = null;
            received = 0;
        }
    }

    // ------------------------------------------------------------------
    // DATA_END e lista de faltantes (NACK de retomada)
    // ------------------------------------------------------------------

    /** Resumo da transferência, para o payload do DATA_END. */
    public static class DataEnd {
        public final int transferId;
        public final int totalChunks;
        public final int totalLength;
        public final long payloadCrc;

        public DataEnd(int transferId, int totalChunks, int totalLength,
                       long payloadCrc) {
            this.transferId = transferId;
            this.totalChunks = totalChunks;
            this.totalLength = totalLength;
            this.payloadCrc = payloadCrc;
        }
    }

    public static byte[] buildDataEnd(int transferId, byte[] data) {
        byte[] full = data == null ? new byte[0] : data;
        return buildDataEnd(transferId, chunkCount(full.length),
                full.length, crc32(full));
    }

    public static byte[] buildDataEnd(int transferId, int totalChunks,
                                      int totalLength, long payloadCrc) {
        byte[] payload = new byte[16];
        putInt(payload, 0, transferId);
        putInt(payload, 4, totalChunks);
        putInt(payload, 8, totalLength);
        putInt(payload, 12, (int) payloadCrc);
        return payload;
    }

    public static DataEnd parseDataEnd(byte[] payload)
            throws ProtocolException {
        if (payload == null || payload.length != 16) {
            throw new ProtocolException(ERR_CHUNK, "DATA_END inválido");
        }
        DataEnd end = new DataEnd(getInt(payload, 0), getInt(payload, 4),
                getInt(payload, 8), getInt(payload, 12) & 0xFFFFFFFFL);
        if (end.totalChunks != chunkCountSafe(end.totalLength)) {
            throw new ProtocolException(ERR_CHUNK,
                    "DATA_END inconsistente (chunks=" + end.totalChunks
                            + " totalLength=" + end.totalLength + ")");
        }
        return end;
    }

    /** O DATA_END recebido bate com o que o Reassembler está montando? */
    public static boolean matchesDataEnd(Reassembler reassembler,
                                         DataEnd end) {
        return reassembler != null && end != null && reassembler.isStarted()
                && reassembler.transferId() == end.transferId
                && reassembler.totalChunks() == end.totalChunks
                && reassembler.totalLength() == end.totalLength;
    }

    /**
     * Texto do NACK de retomada: índices faltantes separados por vírgula
     * (ex.: "1,4,9"; lista vazia vira texto vazio).
     */
    public static String buildMissingList(List<Integer> missing) {
        if (missing == null || missing.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < missing.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(missing.get(i).intValue());
        }
        return sb.toString();
    }

    /** Inverso de buildMissingList; texto inválido lança ProtocolException. */
    public static List<Integer> parseMissingList(String text)
            throws ProtocolException {
        List<Integer> missing = new ArrayList<Integer>();
        if (text == null || text.trim().isEmpty()) return missing;
        String[] parts = text.trim().split(",");
        for (int i = 0; i < parts.length; i++) {
            try {
                int index = Integer.parseInt(parts[i].trim());
                if (index < 0) throw new NumberFormatException("negativo");
                missing.add(Integer.valueOf(index));
            } catch (NumberFormatException e) {
                throw new ProtocolException(ERR_CHUNK,
                        "lista de faltantes inválida: \"" + text + "\"");
            }
        }
        return missing;
    }

    // ------------------------------------------------------------------
    // Handshake (HELLO / HELLO_ACK)
    //
    // Formato texto, campos chave=valor separados por '|', com escape de
    // barra invertida nos valores (\\, \|, \=, \n, \r):
    //   TC-HELLO|app=com.alberto.treinocalc|proto=1|version=6.5
    //           |role=watch|device=Galaxy Watch7|sets=1234
    //           |last=2026-12-16 Supino 60kg
    //
    // sets = quantidade de séries registradas; last = descrição livre da
    // última série (pode ser vazia). Servem para os dois lados decidirem
    // quem está mais atualizado antes de transferir qualquer coisa.
    // ------------------------------------------------------------------

    private static final String HELLO_PREFIX = "TC-HELLO";

    /** Handshake já interpretado (parseHello). */
    public static class Hello {
        public final String appId;
        public final int protocolVersion;
        public final String appVersion;
        public final String role;       // "watch", "phone" ou ""
        public final String deviceName;
        public final int setsCount;
        public final String lastEntry;  // pode ser ""

        public Hello(String appId, int protocolVersion, String appVersion,
                     String role, String deviceName, int setsCount,
                     String lastEntry) {
            this.appId = appId == null ? "" : appId;
            this.protocolVersion = protocolVersion;
            this.appVersion = appVersion == null ? "" : appVersion;
            this.role = role == null ? "" : role;
            this.deviceName = deviceName == null ? "" : deviceName;
            this.setsCount = setsCount;
            this.lastEntry = lastEntry == null ? "" : lastEntry;
        }

        /** false se o outro lado fala outra versão do protocolo. */
        public boolean isProtocolCompatible() {
            return protocolVersion == PROTOCOL_VERSION;
        }
    }

    public static String buildHello(String appVersion, String role,
            String deviceName, int setsCount, String lastEntry) {
        if (setsCount < 0) {
            throw new IllegalArgumentException(
                    "setsCount negativo: " + setsCount);
        }
        StringBuilder sb = new StringBuilder(HELLO_PREFIX);
        appendField(sb, "app", APP_ID);
        appendField(sb, "proto", String.valueOf(PROTOCOL_VERSION));
        appendField(sb, "version", appVersion);
        appendField(sb, "role", role);
        appendField(sb, "device", deviceName);
        appendField(sb, "sets", String.valueOf(setsCount));
        appendField(sb, "last", lastEntry);
        return sb.toString();
    }

    public static String buildHello(String appVersion, String deviceName,
                                    int setsCount, String lastEntry) {
        return buildHello(appVersion, "", deviceName, setsCount, lastEntry);
    }

    /** buildHello já em bytes UTF-8, pronto para o payload do frame. */
    public static byte[] buildHelloPayload(String appVersion, String role,
            String deviceName, int setsCount, String lastEntry) {
        return utf8(buildHello(appVersion, role, deviceName,
                setsCount, lastEntry));
    }

    public static Hello parseHello(byte[] payload) throws ProtocolException {
        return parseHello(text(payload));
    }

    /**
     * Interpreta um HELLO/HELLO_ACK. Rejeita (ProtocolException ERR_HELLO)
     * formato inválido, campo obrigatório faltando, sets negativo e,
     * principalmente, app id diferente do nosso — outro app qualquer que
     * por acaso conecte no mesmo UUID não passa do handshake.
     * Versão de protocolo diferente NÃO é rejeitada aqui: quem chama
     * confere isProtocolCompatible() e responde ERROR se for o caso.
     */
    public static Hello parseHello(String hello) throws ProtocolException {
        if (hello == null) {
            throw new ProtocolException(ERR_HELLO, "hello null");
        }
        List<String> tokens = splitEscaped(hello, '|');
        if (tokens.isEmpty() || !HELLO_PREFIX.equals(tokens.get(0))) {
            throw new ProtocolException(ERR_HELLO,
                    "hello sem prefixo " + HELLO_PREFIX);
        }
        String app = null, version = null, role = "", device = null;
        String last = "";
        Integer proto = null, sets = null;
        for (int i = 1; i < tokens.size(); i++) {
            String token = tokens.get(i);
            int eq = indexOfUnescaped(token, '=');
            if (eq <= 0) {
                throw new ProtocolException(ERR_HELLO,
                        "campo de hello inválido: \"" + token + "\"");
            }
            String key = token.substring(0, eq);
            String value = unescape(token.substring(eq + 1));
            if ("app".equals(key)) {
                if (app != null) throw duplicateField(key);
                app = value;
            } else if ("proto".equals(key)) {
                if (proto != null) throw duplicateField(key);
                proto = parseHelloInt(key, value);
            } else if ("version".equals(key)) {
                if (version != null) throw duplicateField(key);
                version = value;
            } else if ("role".equals(key)) {
                role = value;
            } else if ("device".equals(key)) {
                if (device != null) throw duplicateField(key);
                device = value;
            } else if ("sets".equals(key)) {
                if (sets != null) throw duplicateField(key);
                sets = parseHelloInt(key, value);
            } else if ("last".equals(key)) {
                last = value;
            }
            // Chave desconhecida: ignora (compatibilidade futura).
        }
        if (app == null || proto == null || version == null
                || device == null || sets == null) {
            throw new ProtocolException(ERR_HELLO,
                    "hello incompleto (faltam campos obrigatórios)");
        }
        if (!APP_ID.equals(app)) {
            throw new ProtocolException(ERR_HELLO,
                    "app id inesperado no hello: \"" + app + "\"");
        }
        if (proto.intValue() < 1) {
            throw new ProtocolException(ERR_HELLO,
                    "versão de protocolo inválida no hello: " + proto);
        }
        if (sets.intValue() < 0) {
            throw new ProtocolException(ERR_HELLO,
                    "sets negativo no hello: " + sets);
        }
        return new Hello(app, proto.intValue(), version, role, device,
                sets.intValue(), last);
    }

    private static ProtocolException duplicateField(String key) {
        return new ProtocolException(ERR_HELLO,
                "campo repetido no hello: " + key);
    }

    private static Integer parseHelloInt(String key, String value)
            throws ProtocolException {
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new ProtocolException(ERR_HELLO,
                    "campo " + key + " não é número no hello: \""
                            + value + "\"");
        }
    }

    private static void appendField(StringBuilder sb, String key,
                                    String value) {
        sb.append('|').append(key).append('=').append(escape(value));
    }

    private static String escape(String value) {
        if (value == null) return "";
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '|': sb.append("\\|"); break;
                case '=': sb.append("\\="); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String unescape(String value) throws ProtocolException {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (i + 1 >= value.length()) {
                throw new ProtocolException(ERR_HELLO,
                        "escape incompleto no hello");
            }
            char next = value.charAt(++i);
            switch (next) {
                case '\\': sb.append('\\'); break;
                case '|': sb.append('|'); break;
                case '=': sb.append('='); break;
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                default:
                    throw new ProtocolException(ERR_HELLO,
                            "escape desconhecido no hello: \\" + next);
            }
        }
        return sb.toString();
    }

    /** Divide nos separadores que não estão escapados (mantém os escapes). */
    private static List<String> splitEscaped(String s, char separator) {
        List<String> parts = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                current.append(c).append(s.charAt(++i));
            } else if (c == separator) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts;
    }

    private static int indexOfUnescaped(String s, char target) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++; // pula o caractere escapado
            } else if (c == target) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------
    // E/S de frames sobre um stream (socket RFCOMM ou pipe em teste)
    // ------------------------------------------------------------------

    /** Escreve um frame e dá flush na hora (sem buffering escondido). */
    public static void writeFrame(OutputStream out, int type, int seq,
                                  byte[] payload) throws IOException {
        out.write(encodeFrame(type, seq, payload));
        out.flush();
    }

    public static void writeTextFrame(OutputStream out, int type, int seq,
                                      String payload) throws IOException {
        writeFrame(out, type, seq, utf8(payload));
    }

    /**
     * Leitor bloqueante de frames: readFrame() devolve o próximo frame
     * completo, ou null no fim do stream (o outro lado fechou). Frames
     * que chegam juntos num read só ficam enfileirados. É o código de
     * leitura usado pelos DOIS apps (relógio e celular) — o teste de
     * troca completa sobre pipes exercita exatamente este caminho.
     */
    public static class FrameReader {
        private final InputStream in;
        private final Decoder decoder = new Decoder();
        private final java.util.ArrayDeque<Frame> pending =
                new java.util.ArrayDeque<Frame>();
        private final byte[] buf = new byte[4096];
        private boolean eof = false;

        public FrameReader(InputStream in) {
            if (in == null) throw new IllegalArgumentException("in null");
            this.in = in;
        }

        /** Próximo frame, ou null se o stream acabou. */
        public Frame readFrame() throws IOException, ProtocolException {
            while (pending.isEmpty()) {
                if (eof) return null;
                int n = in.read(buf);
                if (n < 0) {
                    eof = true;
                    return null;
                }
                if (n == 0) continue;
                pending.addAll(decoder.feed(buf, 0, n));
            }
            return pending.removeFirst();
        }

        public boolean isEof() {
            return eof;
        }
    }

    // ------------------------------------------------------------------
    // Escolha do aparelho pareado (celular)
    // ------------------------------------------------------------------

    /**
     * Pontua o nome de um aparelho Bluetooth pareado como "parece um
     * relógio". Maior = mais provável. Negativo = quase certamente NÃO
     * é relógio (fone, caixa de som, TV...) e deve ser pulado — na v120
     * o celular pegava o primeiro nome com "galaxy", que podia ser um
     * Galaxy Buds, e a conexão morria com "read failed... read ret: -1".
     */
    public static int watchCandidateScore(String deviceName) {
        if (deviceName == null) return 0;
        String n = deviceName.toLowerCase(java.util.Locale.US).trim();
        if (n.length() == 0) return 0;
        if (n.contains("buds") || n.contains("airpods")
                || n.contains("headphone") || n.contains("headset")
                || n.contains("speaker") || n.contains("soundbar")
                || n.contains(" tv") || n.startsWith("tv")
                || n.contains("car") || n.contains("mouse")
                || n.contains("keyboard") || n.contains("teclado")) {
            return -100;
        }
        int score = 0;
        if (n.contains("watch")) score += 100;
        if (n.contains("wear")) score += 60;
        // Modelos de relógio Samsung: SM-L310 (Watch7), SM-R8xx/R9xx...
        if (n.contains("sm-l") || n.contains("sm-r")) score += 80;
        if (n.contains("galaxy")) score += 20;
        if (n.contains("fit") || n.contains("band")) score += 10;
        return score;
    }

    // ------------------------------------------------------------------
    // Backoff de reconexão
    // ------------------------------------------------------------------

    public static final long BASE_RETRY_MS = 500;
    public static final long MAX_RETRY_MS = 30_000;

    /**
     * Espera antes da próxima tentativa de reconexão: dobra a cada
     * tentativa (500ms, 1s, 2s, 4s, ...) com teto de 30s.
     * attempt começa em 0; negativo conta como 0. Sem jitter de propósito
     * (determinístico e testável) — quem chama pode somar um jitter
     * pequeno se quiser dessincronizar os dois lados.
     */
    public static long nextRetryDelayMs(int attempt) {
        if (attempt <= 0) return BASE_RETRY_MS;
        if (attempt >= 16) return MAX_RETRY_MS; // já passaria do teto
        return Math.min(MAX_RETRY_MS, BASE_RETRY_MS << attempt);
    }
}
