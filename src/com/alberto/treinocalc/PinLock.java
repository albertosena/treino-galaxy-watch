package com.alberto.treinocalc;

import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Lógica pura (sem Android) de PIN de bloqueio: hash SHA-256 com sal,
 * verificação em tempo constante e bloqueio temporário após erros
 * seguidos. Testável na JVM do desktop (tests/PinLockTest.java).
 *
 * O que guardar nas SharedPreferences (nunca o PIN em claro):
 *   - registro:  createRecord(pin)  -> "v1$<salHex>$<hashHex>"
 *   - estado:    estado.serialize() -> "falhas;bloqueadoAteMs;bloqueios"
 * Restaurar com verify(pin, registro) e PinLock.parse(texto).
 *
 * Observação honesta: PIN de 4–8 dígitos tem pouca entropia e SHA-256
 * é rápido; o sal evita tabela pronta/reuso entre aparelhos e a defesa
 * real contra chute é o bloqueio com espera crescente abaixo (5 erros
 * -> 30 s, dobrando a cada novo bloqueio, teto de 15 min). Quem tiver
 * o arquivo de prefs e tempo ilimitado ainda consegue testar os
 * 10 mil PINs de 4 dígitos offline — PIN aqui é trava de tela contra
 * curioso com o aparelho na mão, não criptografia dos dados.
 */
public class PinLock {

    /** Erros seguidos que disparam o bloqueio. */
    public static final int MAX_FAILURES = 5;
    /** Espera do primeiro bloqueio; dobra a cada bloqueio seguinte. */
    public static final long BASE_LOCKOUT_MS = 30_000L;
    /** Teto da espera de bloqueio. */
    public static final long MAX_LOCKOUT_MS = 15 * 60_000L;
    public static final int MIN_PIN_LENGTH = 4;
    public static final int MAX_PIN_LENGTH = 8;

    // Resultados de checkPin().
    public static final int RESULT_OK = 0;
    public static final int RESULT_WRONG = 1;
    public static final int RESULT_LOCKED = 2;

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int SALT_BYTES = 16;

    private int failures;       // erros seguidos desde o último acerto/bloqueio
    private long lockedUntilMs; // instante (epoch ms) em que o bloqueio acaba
    private int lockouts;       // quantos bloqueios já houve (p/ espera crescente)

    public PinLock() {
        this(0, 0L, 0);
    }

    private PinLock(int failures, long lockedUntilMs, int lockouts) {
        this.failures = failures;
        this.lockedUntilMs = lockedUntilMs;
        this.lockouts = lockouts;
    }

    // ---------------- formato e hash ----------------

    /** PIN válido: só dígitos, de 4 a 8. */
    public static boolean isValidPinFormat(String pin) {
        if (pin == null) return false;
        if (pin.length() < MIN_PIN_LENGTH
                || pin.length() > MAX_PIN_LENGTH) return false;
        for (int i = 0; i < pin.length(); i++) {
            char c = pin.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /** Sal aleatório novo, em hex (32 caracteres). */
    public static String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        return toHex(salt);
    }

    /** SHA-256(sal + ":" + PIN) em hex. Determinístico p/ mesmo sal. */
    public static String hashPin(String pin, String saltHex) {
        if (pin == null || saltHex == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((saltHex + ":" + pin).getBytes(UTF8));
            return toHex(digest);
        } catch (Exception e) {
            // SHA-256 existe em toda JVM/Android; se faltar, sem hash.
            return "";
        }
    }

    /**
     * Registro completo para guardar: "v1$<salHex>$<hashHex>".
     * Retorna "" se o PIN estiver fora do formato — quem chama deve
     * validar com isValidPinFormat() e avisar o usuário antes.
     */
    public static String createRecord(String pin) {
        if (!isValidPinFormat(pin)) return "";
        String salt = generateSalt();
        return "v1$" + salt + "$" + hashPin(pin, salt);
    }

    /**
     * Confere o PIN contra o registro de createRecord(), comparando em
     * tempo constante. Registro malformado/adulterado -> false.
     */
    public static boolean verify(String pin, String record) {
        if (pin == null || record == null) return false;
        String[] parts = record.split("\\$", -1);
        if (parts.length != 3 || !"v1".equals(parts[0])) return false;
        String expected = parts[2];
        String actual = hashPin(pin, parts[1]);
        if (expected.length() == 0 || actual.length() == 0) return false;
        return MessageDigest.isEqual(
                expected.getBytes(UTF8), actual.getBytes(UTF8));
    }

    // ---------------- bloqueio por erros ----------------

    public boolean isLocked(long nowMs) {
        return nowMs < lockedUntilMs;
    }

    /** Ms restantes de bloqueio (0 se não estiver bloqueado). */
    public long remainingLockMs(long nowMs) {
        return Math.max(0L, lockedUntilMs - nowMs);
    }

    /** Tentativas restantes antes do próximo bloqueio. */
    public int attemptsLeft(long nowMs) {
        if (isLocked(nowMs)) return 0;
        return Math.max(0, MAX_FAILURES - failures);
    }

    /**
     * Registra um erro no instante nowMs. Ao atingir MAX_FAILURES,
     * bloqueia por BASE_LOCKOUT_MS dobrando a cada bloqueio anterior
     * (teto MAX_LOCKOUT_MS) e zera o contador de erros. Erro durante o
     * bloqueio é ignorado (não prorroga a espera). Devolve os ms de
     * bloqueio restantes após o registro (0 = ainda pode tentar).
     */
    public long recordFailure(long nowMs) {
        if (isLocked(nowMs)) return remainingLockMs(nowMs);
        failures++;
        if (failures >= MAX_FAILURES) {
            long wait = BASE_LOCKOUT_MS << Math.min(lockouts, 10);
            if (wait > MAX_LOCKOUT_MS || wait <= 0) wait = MAX_LOCKOUT_MS;
            lockedUntilMs = nowMs + wait;
            lockouts++;
            failures = 0;
            return wait;
        }
        return 0L;
    }

    /** Acerto: zera erros, bloqueio e a escalada de espera. */
    public void recordSuccess() {
        failures = 0;
        lockedUntilMs = 0L;
        lockouts = 0;
    }

    /**
     * Fluxo completo de uma tentativa: se bloqueado, nem confere o PIN
     * (mesmo o certo espera o fim do bloqueio) e devolve RESULT_LOCKED;
     * certo -> RESULT_OK e zera o estado; errado -> RESULT_WRONG e
     * conta o erro (podendo disparar o bloqueio). Quem chama persiste
     * serialize() depois de cada tentativa.
     */
    public int checkPin(String pin, String record, long nowMs) {
        if (isLocked(nowMs)) return RESULT_LOCKED;
        if (verify(pin, record)) {
            recordSuccess();
            return RESULT_OK;
        }
        recordFailure(nowMs);
        return RESULT_WRONG;
    }

    // ---------------- persistência do estado ----------------

    /** "falhas;bloqueadoAteMs;bloqueios" para guardar nas prefs. */
    public String serialize() {
        return failures + ";" + lockedUntilMs + ";" + lockouts;
    }

    /**
     * Restaura de serialize(). Texto ausente/malformado -> estado novo
     * (sem bloqueio), nunca exceção.
     */
    public static PinLock parse(String text) {
        if (text == null) return new PinLock();
        try {
            String[] parts = text.trim().split(";", -1);
            if (parts.length != 3) return new PinLock();
            int failures = Integer.parseInt(parts[0].trim());
            long lockedUntil = Long.parseLong(parts[1].trim());
            int lockouts = Integer.parseInt(parts[2].trim());
            if (failures < 0 || lockedUntil < 0 || lockouts < 0) {
                return new PinLock();
            }
            return new PinLock(
                    Math.min(failures, MAX_FAILURES), lockedUntil, lockouts);
        } catch (NumberFormatException e) {
            return new PinLock();
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
