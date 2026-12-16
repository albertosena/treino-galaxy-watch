import com.alberto.treinocalc.BtProtocol;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Testes do protocolo Bluetooth RFCOMM (v21), JVM desktop. */
public class BtProtocolTest {
    private static int count = 0;

    private static void eq(long expected, long actual, String label) {
        count++;
        if (expected != actual) {
            throw new AssertionError(label + ": esperado " + expected
                    + ", veio " + actual);
        }
    }

    private static void eqStr(String expected, String actual, String label) {
        count++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(label + ": esperado \"" + expected
                    + "\", veio \"" + actual + "\"");
        }
    }

    private static void check(boolean cond, String label) {
        count++;
        if (!cond) throw new AssertionError(label);
    }

    private static void checkBytes(byte[] expected, byte[] actual,
                                   String label) {
        count++;
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError(label + ": bytes diferentes (esperado "
                    + (expected == null ? -1 : expected.length) + "B, veio "
                    + (actual == null ? -1 : actual.length) + "B)");
        }
    }

    /** Dados determinísticos de tamanho dado (padrão que não se repete cedo). */
    private static byte[] sampleData(int size) {
        byte[] data = new byte[size];
        for (int i = 0; i < size; i++) {
            data[i] = (byte) ((i * 31 + (i >> 3) + 7) & 0xFF);
        }
        return data;
    }

    /** Espera ProtocolException com o código dado ao alimentar o decoder. */
    private static void expectFeedError(BtProtocol.Decoder decoder,
            byte[] bytes, int code, String label) {
        count++;
        try {
            decoder.feed(bytes);
        } catch (BtProtocol.ProtocolException e) {
            if (e.code != code) {
                throw new AssertionError(label + ": código esperado " + code
                        + ", veio " + e.code + " (" + e.getMessage() + ")");
            }
            return;
        }
        throw new AssertionError(label + ": devia ter lançado ProtocolException");
    }

    public static void main(String[] args) throws Exception {
        // ---------- constantes ----------
        eq(1, BtProtocol.PROTOCOL_VERSION, "versão do protocolo é 1");
        check(BtProtocol.MAX_CHUNK_SIZE > 0, "chunk tem tamanho positivo");
        check(BtProtocol.MAX_PAYLOAD_SIZE
                >= BtProtocol.CHUNK_HEADER_SIZE + BtProtocol.MAX_CHUNK_SIZE,
                "payload máximo comporta um chunk cheio");
        // UUID fixo e válido (não é o SPP padrão).
        eqStr("553fe41d-06fb-495b-8b98-49c3bfbf8b3a",
                UUID.fromString(BtProtocol.SERVICE_UUID).toString(),
                "SERVICE_UUID é o UUID customizado fixo");
        check(!BtProtocol.SERVICE_UUID.startsWith("00001101"),
                "SERVICE_UUID não é o SPP padrão");

        // ---------- roundtrip de frame ----------
        int[] types = {
            BtProtocol.HELLO, BtProtocol.HELLO_ACK, BtProtocol.REQUEST_DATA,
            BtProtocol.DATA_CHUNK, BtProtocol.DATA_END, BtProtocol.ACK,
            BtProtocol.NACK, BtProtocol.PUSH_DATA, BtProtocol.RESULT,
            BtProtocol.PING, BtProtocol.PONG, BtProtocol.ERROR,
            BtProtocol.BYE
        };
        for (int i = 0; i < types.length; i++) {
            byte[] payload = BtProtocol.utf8("oi|çãõ " + i);
            byte[] encoded = BtProtocol.encodeFrame(types[i], 100 + i, payload);
            eq(BtProtocol.HEADER_SIZE + payload.length
                    + BtProtocol.TRAILER_SIZE, encoded.length,
                    "tamanho do frame " + BtProtocol.typeName(types[i]));
            List<BtProtocol.Frame> frames =
                    new BtProtocol.Decoder().feed(encoded);
            eq(1, frames.size(), "um frame decodificado");
            eq(types[i], frames.get(0).type, "tipo preservado");
            eq(100 + i, frames.get(0).seq, "sequência preservada");
            checkBytes(payload, frames.get(0).payload, "payload preservado");
        }

        // Payload vazio, null, seq extrema e texto.
        BtProtocol.Decoder d0 = new BtProtocol.Decoder();
        List<BtProtocol.Frame> f0 = d0.feed(
                BtProtocol.encodeFrame(BtProtocol.PING, Integer.MAX_VALUE));
        eq(1, f0.size(), "PING sem payload");
        eq(Integer.MAX_VALUE, f0.get(0).seq, "seq máxima preservada");
        eq(0, f0.get(0).payload.length, "payload vazio");
        List<BtProtocol.Frame> f0b = d0.feed(BtProtocol.encodeTextFrame(
                BtProtocol.RESULT, -1, "importadas 12 séries"));
        eq(-1, f0b.get(0).seq, "seq negativa (volta do contador)");
        eqStr("importadas 12 séries", f0b.get(0).payloadText(),
                "payload de texto UTF-8");

        // Vários frames num feed só, em ordem.
        byte[] a = BtProtocol.encodeTextFrame(BtProtocol.PING, 1, "a");
        byte[] b = BtProtocol.encodeTextFrame(BtProtocol.PONG, 2, "b");
        byte[] c = BtProtocol.encodeFrame(BtProtocol.BYE, 3);
        byte[] all = new byte[a.length + b.length + c.length];
        System.arraycopy(a, 0, all, 0, a.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        System.arraycopy(c, 0, all, a.length + b.length, c.length);
        List<BtProtocol.Frame> multi = new BtProtocol.Decoder().feed(all);
        eq(3, multi.size(), "três frames num feed");
        eq(BtProtocol.PING, multi.get(0).type, "ordem 1");
        eq(BtProtocol.PONG, multi.get(1).type, "ordem 2");
        eq(BtProtocol.BYE, multi.get(2).type, "ordem 3");

        // ---------- feeds parciais ----------
        byte[] wire = BtProtocol.encodeTextFrame(
                BtProtocol.HELLO, 42, "TC-HELLO|app=x");
        BtProtocol.Decoder bytewise = new BtProtocol.Decoder();
        List<BtProtocol.Frame> got = null;
        for (int i = 0; i < wire.length; i++) {
            got = bytewise.feed(wire, i, 1);
            if (i < wire.length - 1) {
                eq(0, got.size(), "byte a byte: nada antes do fim (" + i + ")");
            }
        }
        eq(1, got.size(), "byte a byte: frame no último byte");
        eq(42, got.get(0).seq, "byte a byte: seq");
        eqStr("TC-HELLO|app=x", got.get(0).payloadText(),
                "byte a byte: payload");
        eq(0, bytewise.bufferedBytes(), "buffer vazio após frame completo");

        // Cortando em qualquer ponto: primeira metade nada, resto completa.
        for (int cut = 0; cut <= wire.length; cut++) {
            BtProtocol.Decoder d = new BtProtocol.Decoder();
            List<BtProtocol.Frame> first = d.feed(wire, 0, cut);
            List<BtProtocol.Frame> rest =
                    d.feed(wire, cut, wire.length - cut);
            eq(cut == wire.length ? 1 : 0, first.size(),
                    "corte em " + cut + ": primeira parte");
            eq(cut == wire.length ? 0 : 1, rest.size(),
                    "corte em " + cut + ": resto completa");
        }

        // Frame completo + começo do próximo no mesmo feed.
        BtProtocol.Decoder partial = new BtProtocol.Decoder();
        byte[] oneAndHalf = new byte[a.length + 5];
        System.arraycopy(a, 0, oneAndHalf, 0, a.length);
        System.arraycopy(b, 0, oneAndHalf, a.length, 5);
        eq(1, partial.feed(oneAndHalf).size(),
                "frame completo sai, parcial fica");
        eq(5, partial.bufferedBytes(), "5 bytes aguardando");
        List<BtProtocol.Frame> completed =
                partial.feed(b, 5, b.length - 5);
        eq(1, completed.size(), "segundo frame completa depois");
        eq(BtProtocol.PONG, completed.get(0).type, "segundo é PONG");

        // ---------- frame corrompido ----------
        byte[] corrupt = BtProtocol.encodeTextFrame(
                BtProtocol.ACK, 7, "ok");
        corrupt[BtProtocol.HEADER_SIZE] ^= 0x01; // vira um bit do payload
        BtProtocol.Decoder dCorrupt = new BtProtocol.Decoder();
        expectFeedError(dCorrupt, corrupt, BtProtocol.ERR_CRC,
                "payload adulterado detectado pelo CRC");
        check(dCorrupt.isFailed(), "decoder envenenado após erro");
        count++;
        try {
            dCorrupt.feed(a);
            throw new AssertionError("feed após erro devia falhar");
        } catch (IllegalStateException expected) {
            // esperado: precisa de reset()
        }
        dCorrupt.reset();
        check(!dCorrupt.isFailed(), "reset limpa o erro");
        eq(1, dCorrupt.feed(a).size(), "decoder volta a funcionar no reset");

        byte[] badMagic = BtProtocol.encodeFrame(BtProtocol.PING, 1);
        badMagic[0] = 'X';
        expectFeedError(new BtProtocol.Decoder(), badMagic,
                BtProtocol.ERR_MAGIC, "magic inválido detectado");

        byte[] badVersion = BtProtocol.encodeFrame(BtProtocol.PING, 1);
        badVersion[2] = 99;
        expectFeedError(new BtProtocol.Decoder(), badVersion,
                BtProtocol.ERR_VERSION, "versão incompatível detectada");

        byte[] badType = BtProtocol.encodeFrame(BtProtocol.PING, 1);
        badType[3] = 77;
        expectFeedError(new BtProtocol.Decoder(), badType,
                BtProtocol.ERR_TYPE, "tipo desconhecido detectado");

        // Cabeçalho anunciando payload gigante: rejeita sem esperar os bytes.
        byte[] huge = BtProtocol.encodeFrame(BtProtocol.DATA_CHUNK, 1);
        huge[8] = 0x7F;
        huge[9] = (byte) 0xFF;
        huge[10] = (byte) 0xFF;
        huge[11] = (byte) 0xFF;
        expectFeedError(new BtProtocol.Decoder(), huge,
                BtProtocol.ERR_LENGTH, "tamanho absurdo detectado");

        // Encode rejeita tipo inválido e payload acima do máximo.
        count++;
        try {
            BtProtocol.encodeFrame(77, 1, null);
            throw new AssertionError("encode com tipo inválido devia falhar");
        } catch (IllegalArgumentException expected) {
            // esperado
        }
        count++;
        try {
            BtProtocol.encodeFrame(BtProtocol.DATA_CHUNK, 1,
                    new byte[BtProtocol.MAX_PAYLOAD_SIZE + 1]);
            throw new AssertionError("encode acima do máximo devia falhar");
        } catch (IllegalArgumentException expected) {
            // esperado
        }
        eq(1, new BtProtocol.Decoder().feed(BtProtocol.encodeFrame(
                BtProtocol.DATA_CHUNK, 1,
                new byte[BtProtocol.MAX_PAYLOAD_SIZE])).size(),
                "payload no tamanho máximo passa");

        // ---------- chunking ----------
        eq(1, BtProtocol.chunkCount(0), "vazio vira 1 chunk");
        eq(1, BtProtocol.chunkCount(BtProtocol.MAX_CHUNK_SIZE),
                "exatamente um chunk cheio");
        eq(2, BtProtocol.chunkCount(BtProtocol.MAX_CHUNK_SIZE + 1),
                "um byte a mais, dois chunks");

        byte[] data = sampleData(2500); // 1024 + 1024 + 452
        List<byte[]> chunks = BtProtocol.splitChunks(9, data);
        eq(3, chunks.size(), "2500 bytes em 3 chunks");
        eq(BtProtocol.CHUNK_HEADER_SIZE + 1024, chunks.get(0).length,
                "chunk 0 cheio");
        eq(BtProtocol.CHUNK_HEADER_SIZE + 452, chunks.get(2).length,
                "último chunk parcial");
        BtProtocol.Chunk parsed0 = BtProtocol.parseChunk(chunks.get(0));
        eq(9, parsed0.transferId, "chunk: transferId");
        eq(0, parsed0.index, "chunk: index");
        eq(3, parsed0.total, "chunk: total");
        eq(2500, parsed0.totalLength, "chunk: totalLength");
        eq(BtProtocol.crc32(data), parsed0.payloadCrc,
                "chunk: CRC dos dados completos");
        checkBytes(Arrays.copyOfRange(data, 0, 1024), parsed0.data,
                "chunk: dados do primeiro pedaço");

        // Reconstruir um chunk isolado (retomada) bate com o split.
        checkBytes(chunks.get(1), BtProtocol.chunkPayload(9, data, 1),
                "chunkPayload reconstrói o chunk 1");

        // Dados vazios: um chunk de 0 bytes, remonta vazio.
        List<byte[]> emptyChunks = BtProtocol.splitChunks(1, new byte[0]);
        eq(1, emptyChunks.size(), "vazio: um chunk");
        BtProtocol.Reassembler emptyRe = new BtProtocol.Reassembler();
        check(emptyRe.accept(emptyChunks.get(0)), "vazio: chunk aceito");
        check(emptyRe.isComplete(), "vazio: completo");
        eq(0, emptyRe.assemble().length, "vazio: remonta 0 bytes");

        // Chunk malformado é rejeitado no parse.
        count++;
        try {
            BtProtocol.parseChunk(new byte[5]);
            throw new AssertionError("chunk curto devia falhar");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_CHUNK, e.code, "chunk curto: ERR_CHUNK");
        }
        byte[] truncated = Arrays.copyOf(chunks.get(0),
                chunks.get(0).length - 1);
        count++;
        try {
            BtProtocol.parseChunk(truncated);
            throw new AssertionError("chunk truncado devia falhar");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_CHUNK, e.code, "chunk truncado: ERR_CHUNK");
        }

        // ---------- reassembler: fora de ordem, duplicado, faltantes ----------
        BtProtocol.Reassembler re = new BtProtocol.Reassembler();
        check(!re.isStarted(), "reassembler começa vazio");
        eq(-1, re.totalChunks(), "total desconhecido no início");
        check(re.missingIndexes().isEmpty(), "sem faltantes antes de começar");
        check(re.assembleIfComplete() == null, "incompleto remonta null");

        check(re.accept(chunks.get(2)), "chunk 2 primeiro (fora de ordem)");
        check(re.accept(chunks.get(0)), "chunk 0 depois");
        check(!re.accept(chunks.get(0)), "duplicado idêntico ignorado");
        eq(2, re.receivedCount(), "dois chunks únicos recebidos");
        eq(3, re.totalChunks(), "total aprendido do primeiro chunk");
        check(!re.isComplete(), "ainda incompleto");
        eq(66, re.progressPercent(), "progresso 2/3");
        List<Integer> missing = re.missingIndexes();
        eq(1, missing.size(), "falta um chunk");
        eq(1, missing.get(0).intValue(), "falta o chunk 1");
        check(re.hasChunk(0) && !re.hasChunk(1) && re.hasChunk(2),
                "hasChunk reflete o recebido");

        count++;
        try {
            re.assemble();
            throw new AssertionError("assemble incompleto devia falhar");
        } catch (IllegalStateException expected) {
            // esperado
        }

        // Retomada: o receptor pede os faltantes (NACK), o emissor
        // reconstrói só aqueles e o receptor completa.
        String nack = BtProtocol.buildMissingList(missing);
        eqStr("1", nack, "NACK lista o índice faltante");
        List<Integer> requested = BtProtocol.parseMissingList(nack);
        eq(1, requested.size(), "NACK interpretado");
        for (int i = 0; i < requested.size(); i++) {
            check(re.accept(BtProtocol.chunkPayload(
                    9, data, requested.get(i).intValue())),
                    "chunk retomado aceito");
        }
        check(re.isComplete(), "completo após retomada");
        eq(100, re.progressPercent(), "progresso 100%");
        check(re.missingIndexes().isEmpty(), "nada faltando");
        checkBytes(data, re.assemble(), "dados remontados idênticos");

        // Lista de faltantes: vários, vazia e inválida.
        eqStr("1,4,9", BtProtocol.buildMissingList(
                Arrays.asList(1, 4, 9)), "lista com vários índices");
        eqStr("", BtProtocol.buildMissingList(
                Arrays.<Integer>asList()), "lista vazia vira texto vazio");
        eq(3, BtProtocol.parseMissingList("1, 4,9").size(),
                "parse tolera espaços");
        eq(0, BtProtocol.parseMissingList("").size(), "parse de vazio");
        count++;
        try {
            BtProtocol.parseMissingList("1,x,3");
            throw new AssertionError("lista inválida devia falhar");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_CHUNK, e.code, "lista inválida: ERR_CHUNK");
        }

        // Chunk de outra transferência não mistura.
        BtProtocol.Reassembler re2 = new BtProtocol.Reassembler();
        re2.accept(chunks.get(0));
        count++;
        try {
            re2.accept(BtProtocol.splitChunks(10, data).get(1));
            throw new AssertionError("outra transferência devia falhar");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_CHUNK, e.code,
                    "outra transferência: ERR_CHUNK");
        }

        // Duplicado com dados diferentes para o mesmo índice é erro.
        byte[] otherData = sampleData(2500);
        otherData[0] ^= 0x01;
        byte[] conflicting = BtProtocol.buildChunkPayload(9, 0, 3, 2500,
                BtProtocol.crc32(data), otherData, 0, 1024);
        count++;
        try {
            re2.accept(conflicting);
            throw new AssertionError("duplicado conflitante devia falhar");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_CHUNK, e.code,
                    "duplicado conflitante: ERR_CHUNK");
        }

        // CRC geral errado: remonta, mas a conferência final reprova.
        byte[] small = sampleData(100);
        byte[] badCrcChunk = BtProtocol.buildChunkPayload(3, 0, 1, 100,
                BtProtocol.crc32(small) ^ 1, small, 0, 100);
        BtProtocol.Reassembler reBad = new BtProtocol.Reassembler();
        reBad.accept(badCrcChunk);
        check(reBad.isComplete(), "chunk único completa");
        count++;
        try {
            reBad.assemble();
            throw new AssertionError("CRC geral errado devia falhar");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_PAYLOAD_CRC, e.code,
                    "CRC geral errado: ERR_PAYLOAD_CRC");
        }

        // Transferência grande atravessando frames de verdade:
        // split -> encodeFrame -> decoder byte a byte -> reassembler.
        byte[] backup = BtProtocol.utf8(
                "# Treino — backup\n" + repeat("2026-12-16;supino;60;10\n", 300));
        List<byte[]> wireChunks = BtProtocol.splitChunks(77, backup);
        BtProtocol.Decoder wireDecoder = new BtProtocol.Decoder();
        BtProtocol.Reassembler wireRe = new BtProtocol.Reassembler();
        int seq = 0;
        for (int i = wireChunks.size() - 1; i >= 0; i--) { // ordem invertida
            byte[] frame = BtProtocol.encodeFrame(
                    BtProtocol.DATA_CHUNK, seq++, wireChunks.get(i));
            for (int j = 0; j < frame.length; j++) {
                List<BtProtocol.Frame> fs = wireDecoder.feed(frame, j, 1);
                for (int k = 0; k < fs.size(); k++) {
                    eq(BtProtocol.DATA_CHUNK, fs.get(k).type,
                            "frame de chunk no fio");
                    wireRe.accept(fs.get(k).payload);
                }
            }
        }
        check(wireRe.isComplete(), "transferência completa pelo fio");
        checkBytes(backup, wireRe.assemble(),
                "backup remontado idêntico pelo fio");

        // ---------- DATA_END ----------
        BtProtocol.DataEnd end = BtProtocol.parseDataEnd(
                BtProtocol.buildDataEnd(77, backup));
        eq(77, end.transferId, "DATA_END: transferId");
        eq(wireChunks.size(), end.totalChunks, "DATA_END: total de chunks");
        eq(backup.length, end.totalLength, "DATA_END: tamanho total");
        eq(BtProtocol.crc32(backup), end.payloadCrc, "DATA_END: CRC");
        check(BtProtocol.matchesDataEnd(wireRe, end),
                "DATA_END bate com o reassembler");
        check(!BtProtocol.matchesDataEnd(new BtProtocol.Reassembler(), end),
                "DATA_END não bate com reassembler vazio");
        count++;
        try {
            BtProtocol.parseDataEnd(new byte[10]);
            throw new AssertionError("DATA_END curto devia falhar");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_CHUNK, e.code, "DATA_END curto: ERR_CHUNK");
        }

        // ---------- handshake ----------
        String hello = BtProtocol.buildHello(
                "6.5", "watch", "Galaxy Watch|7", 1234,
                "2026-12-16 Supino \\ reto = 60kg\n10 reps");
        BtProtocol.Hello parsed = BtProtocol.parseHello(hello);
        eqStr(BtProtocol.APP_ID, parsed.appId, "hello: app id");
        eq(BtProtocol.PROTOCOL_VERSION, parsed.protocolVersion,
                "hello: versão do protocolo");
        check(parsed.isProtocolCompatible(), "hello: protocolo compatível");
        eqStr("6.5", parsed.appVersion, "hello: versão do app");
        eqStr("watch", parsed.role, "hello: papel");
        eqStr("Galaxy Watch|7", parsed.deviceName,
                "hello: device com | escapado");
        eq(1234, parsed.setsCount, "hello: séries");
        eqStr("2026-12-16 Supino \\ reto = 60kg\n10 reps", parsed.lastEntry,
                "hello: última série com escapes");

        // Roundtrip pelos bytes do payload (como vai no frame).
        BtProtocol.Hello viaBytes = BtProtocol.parseHello(
                BtProtocol.buildHelloPayload("6.5", "phone", "S25 Ultra",
                        0, ""));
        eqStr("phone", viaBytes.role, "hello bytes: papel");
        eqStr("S25 Ultra", viaBytes.deviceName, "hello bytes: device");
        eq(0, viaBytes.setsCount, "hello bytes: zero séries");
        eqStr("", viaBytes.lastEntry, "hello bytes: sem última série");

        // App id errado é rejeitado.
        String foreign = hello.replace(BtProtocol.APP_ID, "com.outro.app");
        count++;
        try {
            BtProtocol.parseHello(foreign);
            throw new AssertionError("app id errado devia ser rejeitado");
        } catch (BtProtocol.ProtocolException e) {
            eq(BtProtocol.ERR_HELLO, e.code, "app id errado: ERR_HELLO");
        }

        // Formatos inválidos são rejeitados.
        String[] invalidHellos = {
            "",
            "oi",
            "TC-HELLO",
            "TC-HELLO|app=" + BtProtocol.APP_ID,
            "TC-HELLO|app=" + BtProtocol.APP_ID
                    + "|proto=x|version=1|device=d|sets=1",
            "TC-HELLO|app=" + BtProtocol.APP_ID
                    + "|proto=1|version=1|device=d|sets=-5",
            "TC-HELLO|app=" + BtProtocol.APP_ID
                    + "|proto=1|version=1|device=d|sets=1|sets=2",
            "TC-HELLO|app=" + BtProtocol.APP_ID
                    + "|proto=1|version=1|device=d|sets=1|last=abc\\",
        };
        for (int i = 0; i < invalidHellos.length; i++) {
            count++;
            try {
                BtProtocol.parseHello(invalidHellos[i]);
                throw new AssertionError(
                        "hello inválido " + i + " devia ser rejeitado");
            } catch (BtProtocol.ProtocolException e) {
                if (e.code != BtProtocol.ERR_HELLO) {
                    throw new AssertionError("hello inválido " + i
                            + ": código " + e.code);
                }
            }
        }

        // Protocolo de outra versão: interpreta, mas marca incompatível
        // (quem chama responde ERROR em vez de seguir a sincronização).
        BtProtocol.Hello future = BtProtocol.parseHello(
                hello.replace("proto=1", "proto=2"));
        eq(2, future.protocolVersion, "hello futuro: versão lida");
        check(!future.isProtocolCompatible(),
                "hello futuro: incompatível");

        // Campo desconhecido é ignorado (compatibilidade futura).
        BtProtocol.Hello extra = BtProtocol.parseHello(hello + "|novo=sim");
        eq(1234, extra.setsCount, "hello com campo extra ainda lê");

        // ---------- backoff ----------
        eq(500, BtProtocol.nextRetryDelayMs(0), "backoff tentativa 0");
        eq(1000, BtProtocol.nextRetryDelayMs(1), "backoff tentativa 1");
        eq(2000, BtProtocol.nextRetryDelayMs(2), "backoff tentativa 2");
        eq(4000, BtProtocol.nextRetryDelayMs(3), "backoff tentativa 3");
        eq(8000, BtProtocol.nextRetryDelayMs(4), "backoff tentativa 4");
        eq(16000, BtProtocol.nextRetryDelayMs(5), "backoff tentativa 5");
        eq(BtProtocol.MAX_RETRY_MS, BtProtocol.nextRetryDelayMs(6),
                "backoff bate no teto");
        eq(BtProtocol.MAX_RETRY_MS, BtProtocol.nextRetryDelayMs(100),
                "backoff continua no teto");
        eq(BtProtocol.MAX_RETRY_MS,
                BtProtocol.nextRetryDelayMs(Integer.MAX_VALUE),
                "backoff sem overflow em tentativa absurda");
        eq(BtProtocol.BASE_RETRY_MS, BtProtocol.nextRetryDelayMs(-3),
                "backoff negativo conta como 0");

        // ---------- v121: canal de reserva e escolha do aparelho ----------
        eqStr("553fe41d-06fb-495b-8b98-49c3bfbf8b3b",
                UUID.fromString(BtProtocol.SERVICE_UUID_INSECURE).toString(),
                "SERVICE_UUID_INSECURE é o UUID de reserva fixo");
        check(!BtProtocol.SERVICE_UUID.equals(
                BtProtocol.SERVICE_UUID_INSECURE),
                "UUID seguro e de reserva são diferentes (SDP sem ambiguidade)");
        check(BtProtocol.watchCandidateScore("Galaxy Watch7 (SM-L310)")
                > BtProtocol.watchCandidateScore("Galaxy Buds2 Pro"),
                "relógio pontua acima de fone Galaxy");
        check(BtProtocol.watchCandidateScore("Galaxy Buds2 Pro") < 0,
                "Galaxy Buds é descartado como candidato");
        check(BtProtocol.watchCandidateScore("SM-L310") > 0,
                "modelo SM-L310 parece relógio");
        check(BtProtocol.watchCandidateScore("Galaxy Watch7")
                > BtProtocol.watchCandidateScore("Galaxy S25 Ultra"),
                "Watch pontua acima de celular Galaxy");
        eq(0, BtProtocol.watchCandidateScore(null), "nome null pontua 0");
        eq(0, BtProtocol.watchCandidateScore(""), "nome vazio pontua 0");

        // ---------- v121: troca completa sobre pipes (os dois papéis) ----------
        // Simula celular <-> relógio usando o MESMO FrameReader/writeFrame
        // dos apps: HELLO/HELLO_ACK, REQUEST, chunks com um pedaço
        // "perdido" de propósito -> NACK -> reenvio, ACK, PUSH de volta
        // com RESULT e BYE. Se o handshake tivesse deadlock, isto trava
        // e o join com prazo reprova o teste.
        fullExchangeOverPipes();

        System.out.println(count + " verificações BtProtocol — OK");
    }

    private static void fullExchangeOverPipes() throws Exception {
        final java.io.PipedInputStream phoneIn =
                new java.io.PipedInputStream(65536);
        final java.io.PipedOutputStream watchOut =
                new java.io.PipedOutputStream(phoneIn);
        final java.io.PipedInputStream watchIn =
                new java.io.PipedInputStream(65536);
        final java.io.PipedOutputStream phoneOut =
                new java.io.PipedOutputStream(watchIn);
        final byte[] watchData = sampleData(5000); // vários chunks
        final byte[] phoneData = sampleData(2500);
        final String[] watchError = new String[1];
        final byte[][] watchReceived = new byte[1][];

        Thread watch = new Thread(new Runnable() {
            public void run() {
                try {
                    BtProtocol.FrameReader reader =
                            new BtProtocol.FrameReader(watchIn);
                    int seq = 1;
                    BtProtocol.Reassembler re = new BtProtocol.Reassembler();
                    byte[] lastSent = null;
                    int lastId = 0;
                    boolean droppedOnce = false;
                    BtProtocol.Frame f;
                    while ((f = reader.readFrame()) != null) {
                        if (f.type == BtProtocol.HELLO) {
                            BtProtocol.parseHello(f.payload);
                            BtProtocol.writeFrame(watchOut,
                                    BtProtocol.HELLO_ACK, seq++,
                                    BtProtocol.buildHelloPayload("10.1",
                                            "watch", "SM-L310", 3, ""));
                        } else if (f.type == BtProtocol.REQUEST_DATA) {
                            lastSent = watchData;
                            lastId = 42;
                            java.util.List<byte[]> chunks =
                                    BtProtocol.splitChunks(lastId, lastSent);
                            for (int i = 0; i < chunks.size(); i++) {
                                if (i == 2 && !droppedOnce) {
                                    droppedOnce = true;
                                    continue; // perde um pedaço de propósito
                                }
                                BtProtocol.writeFrame(watchOut,
                                        BtProtocol.DATA_CHUNK, seq++,
                                        chunks.get(i));
                            }
                            BtProtocol.writeFrame(watchOut,
                                    BtProtocol.DATA_END, seq++,
                                    BtProtocol.buildDataEnd(lastId, lastSent));
                        } else if (f.type == BtProtocol.NACK) {
                            for (Integer idx : BtProtocol.parseMissingList(
                                    f.payloadText())) {
                                BtProtocol.writeFrame(watchOut,
                                        BtProtocol.DATA_CHUNK, seq++,
                                        BtProtocol.chunkPayload(lastId,
                                                lastSent, idx.intValue()));
                            }
                            BtProtocol.writeFrame(watchOut,
                                    BtProtocol.DATA_END, seq++,
                                    BtProtocol.buildDataEnd(lastId, lastSent));
                        } else if (f.type == BtProtocol.PUSH_DATA) {
                            re.reset();
                        } else if (f.type == BtProtocol.DATA_CHUNK) {
                            re.accept(f.payload);
                        } else if (f.type == BtProtocol.DATA_END) {
                            if (re.isComplete()) {
                                watchReceived[0] = re.assemble();
                                BtProtocol.writeTextFrame(watchOut,
                                        BtProtocol.RESULT, seq++, "OK: tudo");
                            } else {
                                BtProtocol.writeTextFrame(watchOut,
                                        BtProtocol.NACK, seq++,
                                        BtProtocol.buildMissingList(
                                                re.missingIndexes()));
                            }
                        } else if (f.type == BtProtocol.BYE) {
                            return;
                        }
                        // ACK: nada a fazer
                    }
                } catch (Exception e) {
                    watchError[0] = e.toString();
                }
            }
        }, "teste-relogio");
        watch.setDaemon(true);
        watch.start();

        // Papel do celular, na mesma ordem do PhoneActivity.
        BtProtocol.FrameReader reader = new BtProtocol.FrameReader(phoneIn);
        int seq = 1;
        BtProtocol.writeFrame(phoneOut, BtProtocol.HELLO, seq++,
                BtProtocol.buildHelloPayload("10.1", "phone",
                        "SM-S938B", 0, ""));
        BtProtocol.Frame ack = reader.readFrame();
        check(ack != null && ack.type == BtProtocol.HELLO_ACK,
                "pipe: celular recebe HELLO_ACK");
        BtProtocol.Hello hello = BtProtocol.parseHello(ack.payload);
        eqStr("SM-L310", hello.deviceName, "pipe: relógio identificado");
        BtProtocol.writeTextFrame(phoneOut, BtProtocol.REQUEST_DATA, seq++,
                "backup");
        BtProtocol.Reassembler re = new BtProtocol.Reassembler();
        byte[] received = null;
        int nackRounds = 0;
        while (received == null) {
            BtProtocol.Frame f = reader.readFrame();
            check(f != null, "pipe: stream não fecha no meio dos dados");
            if (f.type == BtProtocol.DATA_CHUNK) {
                re.accept(f.payload);
            } else if (f.type == BtProtocol.DATA_END) {
                if (re.isComplete()) {
                    received = re.assemble();
                } else {
                    nackRounds++;
                    BtProtocol.writeTextFrame(phoneOut, BtProtocol.NACK,
                            seq++, BtProtocol.buildMissingList(
                                    re.missingIndexes()));
                }
            }
        }
        checkBytes(watchData, received,
                "pipe: dados do relógio remontados íntegros");
        eq(1, nackRounds, "pipe: um NACK pelo pedaço perdido");
        BtProtocol.writeTextFrame(phoneOut, BtProtocol.ACK, seq++, "ok");
        // Envio de volta celular -> relógio.
        BtProtocol.writeTextFrame(phoneOut, BtProtocol.PUSH_DATA, seq++,
                "backup");
        for (byte[] chunk : BtProtocol.splitChunks(7, phoneData)) {
            BtProtocol.writeFrame(phoneOut, BtProtocol.DATA_CHUNK, seq++,
                    chunk);
        }
        BtProtocol.writeFrame(phoneOut, BtProtocol.DATA_END, seq++,
                BtProtocol.buildDataEnd(7, phoneData));
        BtProtocol.Frame result = reader.readFrame();
        check(result != null && result.type == BtProtocol.RESULT,
                "pipe: relógio confirma envio de volta");
        eqStr("OK: tudo", result.payloadText(), "pipe: texto do RESULT");
        BtProtocol.writeTextFrame(phoneOut, BtProtocol.BYE, seq++, "");
        watch.join(5000);
        check(!watch.isAlive(), "pipe: relógio encerra sem deadlock");
        check(watchError[0] == null,
                "pipe: sem erro no papel do relógio"
                        + (watchError[0] == null ? "" : ": " + watchError[0]));
        checkBytes(phoneData, watchReceived[0],
                "pipe: dados do celular remontados íntegros no relógio");
    }

    private static String repeat(String s, int times) {
        StringBuilder sb = new StringBuilder(s.length() * times);
        for (int i = 0; i < times; i++) sb.append(s);
        return sb.toString();
    }
}
