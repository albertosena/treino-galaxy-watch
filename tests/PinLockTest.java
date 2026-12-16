import com.alberto.treinocalc.PinLock;

/** Testes do PIN com sal + bloqueio por erros, JVM desktop. */
public class PinLockTest {
    private static int count = 0;

    private static void eq(long expected, long actual, String label) {
        count++;
        if (expected != actual) {
            throw new AssertionError(label + ": esperado " + expected
                    + ", veio " + actual);
        }
    }

    private static void check(boolean cond, String label) {
        count++;
        if (!cond) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        long t0 = 1_700_000_000_000L;

        // Formato: 4 a 8 dígitos, só dígitos.
        check(PinLock.isValidPinFormat("1234"), "4 dígitos ok");
        check(PinLock.isValidPinFormat("12345678"), "8 dígitos ok");
        check(!PinLock.isValidPinFormat("123"), "3 dígitos não");
        check(!PinLock.isValidPinFormat("123456789"), "9 dígitos não");
        check(!PinLock.isValidPinFormat("12a4"), "letra não");
        check(!PinLock.isValidPinFormat(""), "vazio não");
        check(!PinLock.isValidPinFormat(null), "null não");

        // Sal: hex de 16 bytes, diferente a cada geração.
        String salt1 = PinLock.generateSalt();
        String salt2 = PinLock.generateSalt();
        eq(32, salt1.length(), "sal tem 32 hex");
        check(!salt1.equals(salt2), "sais diferentes");

        // Hash: determinístico com o mesmo sal, muda com sal/PIN.
        String h1 = PinLock.hashPin("1234", salt1);
        eq(64, h1.length(), "SHA-256 em hex tem 64");
        check(h1.equals(PinLock.hashPin("1234", salt1)),
                "mesmo PIN+sal, mesmo hash");
        check(!h1.equals(PinLock.hashPin("1234", salt2)),
                "sal diferente, hash diferente");
        check(!h1.equals(PinLock.hashPin("1235", salt1)),
                "PIN diferente, hash diferente");
        check(!h1.contains("1234"), "hash não contém o PIN");

        // Registro completo: cria, confere certo/errado/adulterado.
        String record = PinLock.createRecord("4321");
        check(record.startsWith("v1$"), "registro versionado");
        eq(3, record.split("\\$", -1).length, "registro tem 3 partes");
        check(PinLock.verify("4321", record), "PIN certo confere");
        check(!PinLock.verify("4322", record), "PIN errado não confere");
        check(!PinLock.verify(null, record), "PIN null não confere");
        check(!PinLock.verify("4321", null), "registro null não confere");
        check(!PinLock.verify("4321", ""), "registro vazio não confere");
        check(!PinLock.verify("4321", "lixo"), "registro lixo não confere");
        String tampered = record.substring(0, record.length() - 1)
                + (record.endsWith("0") ? "1" : "0");
        check(!PinLock.verify("4321", tampered),
                "hash adulterado não confere");
        check(PinLock.createRecord("12").length() == 0,
                "PIN fora do formato não gera registro");
        check(!PinLock.createRecord("4321").equals(record),
                "mesmo PIN, registro diferente (sal novo)");

        // Bloqueio: 4 erros ainda tentam, o 5º bloqueia por 30 s.
        PinLock lock = new PinLock();
        check(!lock.isLocked(t0), "começa desbloqueado");
        eq(PinLock.MAX_FAILURES, lock.attemptsLeft(t0),
                "tentativas cheias no início");
        for (int i = 1; i < PinLock.MAX_FAILURES; i++) {
            eq(0, lock.recordFailure(t0), "erro " + i + " sem bloqueio");
            eq(PinLock.MAX_FAILURES - i, lock.attemptsLeft(t0),
                    "tentativas após erro " + i);
        }
        eq(PinLock.BASE_LOCKOUT_MS, lock.recordFailure(t0),
                "5º erro bloqueia 30 s");
        check(lock.isLocked(t0), "bloqueado agora");
        check(lock.isLocked(t0 + PinLock.BASE_LOCKOUT_MS - 1),
                "bloqueado até o fim");
        check(!lock.isLocked(t0 + PinLock.BASE_LOCKOUT_MS),
                "desbloqueia no instante final");
        eq(PinLock.BASE_LOCKOUT_MS - 10_000,
                lock.remainingLockMs(t0 + 10_000), "restante diminui");
        eq(0, lock.attemptsLeft(t0), "sem tentativas durante bloqueio");

        // Erro durante o bloqueio não prorroga a espera.
        eq(PinLock.BASE_LOCKOUT_MS - 5_000,
                lock.recordFailure(t0 + 5_000),
                "erro no bloqueio não prorroga");
        check(!lock.isLocked(t0 + PinLock.BASE_LOCKOUT_MS),
                "fim do bloqueio inalterado");

        // Fluxo completo: certo durante bloqueio espera; depois entra.
        PinLock flow = new PinLock();
        for (int i = 0; i < PinLock.MAX_FAILURES; i++) {
            eq(PinLock.RESULT_WRONG,
                    flow.checkPin("0000", record, t0), "erro " + i);
        }
        check(flow.isLocked(t0), "bloqueou após 5 erros no fluxo");
        eq(PinLock.RESULT_LOCKED, flow.checkPin("4321", record, t0 + 1_000),
                "PIN certo durante bloqueio espera");
        long after = t0 + PinLock.BASE_LOCKOUT_MS;
        eq(PinLock.RESULT_OK, flow.checkPin("4321", record, after),
                "PIN certo após bloqueio entra");
        eq(PinLock.MAX_FAILURES, flow.attemptsLeft(after),
                "acerto zera tentativas");

        // Escalada: segundo bloqueio seguido espera o dobro;
        // acerto no meio zera a escalada.
        PinLock esc = new PinLock();
        for (int i = 0; i < PinLock.MAX_FAILURES; i++) esc.recordFailure(t0);
        long t1 = t0 + PinLock.BASE_LOCKOUT_MS;
        long secondWait = 0;
        for (int i = 0; i < PinLock.MAX_FAILURES; i++) {
            secondWait = esc.recordFailure(t1);
        }
        eq(PinLock.BASE_LOCKOUT_MS * 2, secondWait,
                "segundo bloqueio dobra a espera");
        esc.recordSuccess();
        long t2 = t1 + PinLock.BASE_LOCKOUT_MS * 2;
        long thirdWait = 0;
        for (int i = 0; i < PinLock.MAX_FAILURES; i++) {
            thirdWait = esc.recordFailure(t2);
        }
        eq(PinLock.BASE_LOCKOUT_MS, thirdWait,
                "acerto zera a escalada da espera");

        // Teto da espera: nunca passa de MAX_LOCKOUT_MS.
        PinLock cap = new PinLock();
        long now = t0;
        long wait = 0;
        for (int round = 0; round < 12; round++) {
            for (int i = 0; i < PinLock.MAX_FAILURES; i++) {
                wait = cap.recordFailure(now);
            }
            check(wait <= PinLock.MAX_LOCKOUT_MS,
                    "espera respeita o teto, rodada " + round);
            now += wait;
        }
        eq(PinLock.MAX_LOCKOUT_MS, wait, "espera satura no teto");

        // Persistência: serialize/parse preserva bloqueio e contadores.
        PinLock saved = new PinLock();
        saved.recordFailure(t0);
        saved.recordFailure(t0);
        PinLock restored = PinLock.parse(saved.serialize());
        eq(PinLock.MAX_FAILURES - 2, restored.attemptsLeft(t0),
                "erros restaurados");
        PinLock blocked = new PinLock();
        for (int i = 0; i < PinLock.MAX_FAILURES; i++) {
            blocked.recordFailure(t0);
        }
        PinLock blockedBack = PinLock.parse(blocked.serialize());
        check(blockedBack.isLocked(t0 + 1_000), "bloqueio restaurado");
        eq(blocked.remainingLockMs(t0 + 1_000),
                blockedBack.remainingLockMs(t0 + 1_000),
                "restante restaurado igual");

        // Parse defensivo: lixo vira estado novo, sem exceção.
        check(!PinLock.parse(null).isLocked(t0), "parse null desbloqueado");
        check(!PinLock.parse("").isLocked(t0), "parse vazio desbloqueado");
        check(!PinLock.parse("a;b;c").isLocked(t0), "parse lixo desbloqueado");
        check(!PinLock.parse("1;2").isLocked(t0), "parse curto desbloqueado");
        check(!PinLock.parse("-1;-5;-2").isLocked(t0),
                "parse negativo desbloqueado");

        System.out.println(count + " verificações PinLock — OK");
    }
}
