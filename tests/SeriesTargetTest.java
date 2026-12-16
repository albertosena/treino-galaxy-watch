import com.alberto.treinocalc.SeriesTarget;

/**
 * Testes desktop (JVM) da meta de séries (v129): o play conduz
 * série por série até completar a meta da pílula SÉRIES.
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/SeriesTarget.java \
 *   tests/SeriesTargetTest.java && java -cp /tmp/tc-test SeriesTargetTest
 */
public class SeriesTargetTest {

    private static int count = 0;

    private static void eq(int expected, int actual, String msg) {
        count++;
        if (expected != actual) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado <" + expected + "> obtido <" + actual + ">");
        }
    }

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    public static void main(String[] args) {
        // clamp da meta (steppers da pílula SÉRIES)
        eq(1, SeriesTarget.clampSets(0), "zero vira 1");
        eq(1, SeriesTarget.clampSets(-3), "negativo vira 1");
        eq(4, SeriesTarget.clampSets(4), "4 fica 4");
        eq(10, SeriesTarget.clampSets(10), "10 fica 10 (depois do 9)");
        eq(20, SeriesTarget.clampSets(99), "teto 20");

        // condução 4 séries: 1 de 4 -> ... -> completa
        SeriesTarget run = new SeriesTarget(4);
        eq(1, run.currentSet(), "começa na série 1");
        check("Série 1 de 4".equals(run.progressText()), "texto série 1 de 4");
        check(run.hasNextAfterCurrent(), "há próxima depois da 1ª");
        eq(3, run.remainingAfterCurrent(), "restam 3 depois da atual");
        check(run.onSetSaved(), "salvou 1ª, conduz a próxima");
        eq(2, run.currentSet(), "agora série 2");
        check("Série 2 de 4".equals(run.progressText()), "texto série 2 de 4");
        check(run.onSetSaved(), "salvou 2ª");
        check(run.onSetSaved(), "salvou 3ª, ainda falta a 4ª");
        eq(4, run.currentSet(), "agora série 4");
        check(!run.hasNextAfterCurrent(), "sem próxima depois da última");
        eq(0, run.remainingAfterCurrent(), "nada resta depois da última");
        check(!run.onSetSaved(), "salvou 4ª, meta completa");
        check(run.isComplete(), "completa");
        eq(4, run.savedSets, "4 salvas");
        eq(4, run.currentSet(), "currentSet não passa da meta");
        check(!run.onSetSaved(), "salvar além não quebra");
        eq(4, run.savedSets, "não conta além da meta");

        // meta 1: uma série e acabou (comportamento antigo)
        SeriesTarget single = new SeriesTarget(1);
        check(!single.hasNextAfterCurrent(), "meta 1 sem próxima");
        check(!single.onSetSaved(), "meta 1 completa na primeira");
        check(single.isComplete(), "meta 1 completa");

        // meta inválida no construtor é corrigida
        eq(1, new SeriesTarget(0).targetSets, "construtor corrige zero");
        eq(20, new SeriesTarget(50).targetSets, "construtor corrige teto");

        System.out.println(count + " verificações — OK");
    }
}
