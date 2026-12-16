import com.alberto.treinocalc.ValueText;

/**
 * Testes desktop (JVM) do tamanho dos valores da home (v128):
 * o número entre os steppers nunca some depois do 9.
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/ValueText.java \
 *   tests/ValueTextTest.java && java -cp /tmp/tc-test ValueTextTest
 */
public class ValueTextTest {

    private static int count = 0;

    private static void eq(float expected, float actual, String msg) {
        count++;
        if (Math.abs(expected - actual) > 0.001f) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado <" + expected + "> obtido <" + actual + ">");
        }
    }

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    public static void main(String[] args) {
        // entre steppers: 1-2 dígitos grandes, depois encolhe
        eq(22f, ValueText.stepperValueSizeSp("9"), "9 grande");
        eq(22f, ValueText.stepperValueSizeSp("10"), "10 continua grande");
        eq(22f, ValueText.stepperValueSizeSp("60"), "60 grande");
        eq(19f, ValueText.stepperValueSizeSp("100"), "100 encolhe");
        eq(17f, ValueText.stepperValueSizeSp("22,5"), "decimal encolhe");
        eq(15f, ValueText.stepperValueSizeSp("100,5"), "decimal longo");
        eq(13f, ValueText.stepperValueSizeSp("1000,5"), "muito longo");
        eq(22f, ValueText.stepperValueSizeSp(""), "vazio não quebra");
        eq(22f, ValueText.stepperValueSizeSp(null), "null não quebra");

        // monotônico: quanto mais longo, menor ou igual
        String[] samples = {"9", "10", "100", "22,5", "100,5", "1000,5"};
        float prev = Float.MAX_VALUE;
        for (String sample : samples) {
            float size = ValueText.stepperValueSizeSp(sample);
            check(size <= prev, "tamanho não cresce com o comprimento");
            prev = size;
        }

        // máquina (sem steppers) tem mais espaço
        eq(24f, ValueText.plainValueSizeSp("25"), "máquina 25 grande");
        eq(22f, ValueText.plainValueSizeSp("100"), "máquina 100");
        eq(19f, ValueText.plainValueSizeSp("1000"), "máquina 1000");
        check(ValueText.STEPPER_VALUE_WIDTH_DP >= 44,
                "largura útil entre steppers comporta 2 dígitos");

        // peso herói da home redonda (v129): gigante e sempre inteiro
        eq(54f, ValueText.heroValueSizeSp("60"), "herói 60 gigante");
        eq(54f, ValueText.heroValueSizeSp("9"), "herói 9 gigante");
        eq(46f, ValueText.heroValueSizeSp("100"), "herói 100 encolhe");
        eq(40f, ValueText.heroValueSizeSp("22,5"), "herói decimal encolhe");
        eq(34f, ValueText.heroValueSizeSp("100,5"), "herói decimal longo");
        eq(28f, ValueText.heroValueSizeSp("1000,5"), "herói muito longo");
        String[] heroSamples = {"9", "60", "100", "22,5", "100,5", "1000,5"};
        prev = Float.MAX_VALUE;
        for (String sample : heroSamples) {
            float size = ValueText.heroValueSizeSp(sample);
            check(size <= prev, "herói não cresce com o comprimento");
            prev = size;
        }

        // pílulas séries/repetições (v129)
        eq(20f, ValueText.pillValueSizeSp("4"), "pílula 4 grande");
        eq(20f, ValueText.pillValueSizeSp("10"), "pílula 10 depois do 9");
        eq(17f, ValueText.pillValueSizeSp("100"), "pílula 100 encolhe");
        eq(14f, ValueText.pillValueSizeSp("1000"), "pílula muito longo");

        // nome do exercício no topo (v129)
        eq(24f, ValueText.exerciseNameSizeSp("Pulldown"), "Pulldown grande");
        eq(21f, ValueText.exerciseNameSizeSp("Supino reto"), "nome médio");
        eq(18f, ValueText.exerciseNameSizeSp("Remada curvada"), "nome longo");
        eq(13f, ValueText.exerciseNameSizeSp("Levantamento terra sumô"),
                "nome muito longo encolhe");

        // nome grande de Opções em duas linhas (v149, mock)
        eq(34f, ValueText.optionsExerciseSizeSp("Abdômen"),
                "opções: Abdômen gigante");
        eq(30f, ValueText.optionsExerciseSizeSp("Supino reto"),
                "opções: nome médio encolhe");
        eq(30f, ValueText.optionsExerciseSizeSp("Remada curvada"),
                "opções: nome longo encolhe");
        eq(26f, ValueText.optionsExerciseSizeSp("Levantamento terra"),
                "opções: nome muito longo encolhe");
        eq(18f, ValueText.optionsExerciseSizeSp(
                        "Desenvolvimento com halteres sentado"),
                "opções: nome enorme cabe em duas linhas");
        eq(18f, ValueText.optionsExerciseSizeSp(
                        "EXTENSAO DE TRONCO NO BANCO ROMANO"),
                "opções: nome da foto da v148 sem reticências");
        check(ValueText.optionsExerciseSizeSp("Abdômen")
                        > ValueText.exerciseNameSizeSp("Abdômen"),
                "opções maior que o topo da home");

        // linha de volume das opções (v148): nunca corta
        eq(13f, ValueText.volumeLineSizeSp("Volume 60 kg · 1RM 22 kg"),
                "volume curto grande");
        eq(12f, ValueText.volumeLineSizeSp(
                        "Volume 277,5 kg · 1RM 27,8 kg"),
                "volume do print da v147 cabe");
        eq(11f, ValueText.volumeLineSizeSp(
                        "Volume 1.277,5 kg · 1RM 127,8 kg"),
                "volume longo encolhe");
        eq(10f, ValueText.volumeLineSizeSp(
                        "Volume 12.277,5 kg · 1RM 1.127,8 kg"),
                "volume enorme encolhe mais");

        System.out.println(count + " verificações — OK");
    }
}
