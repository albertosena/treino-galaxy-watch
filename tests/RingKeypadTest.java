import com.alberto.treinocalc.RingKeypad;

/**
 * Testes desktop (JVM) do teclado em anel (v131): geometria dentro
 * do círculo de 240 dp, ordem horária correta (a imagem-conceito
 * duplicou o 9 e esqueceu o 8) e buffer de digitação.
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/RingKeypad.java \
 *   tests/RingKeypadTest.java && java -cp /tmp/tc-test RingKeypadTest
 */
public class RingKeypadTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    private static void eq(Object expected, Object actual, String msg) {
        count++;
        if (!expected.equals(actual)) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado <" + expected + "> obtido <" + actual + ">");
        }
    }

    public static void main(String[] args) {
        // ordem horária correta, sem duplicar/esquecer dígito
        eq("1234567890⌫,", new String(RingKeypad.keys(true)),
                "anel decimal");
        eq("1234567890⌫C", new String(RingKeypad.keys(false)),
                "anel inteiro troca vírgula por limpar");
        check(RingKeypad.keys(true).length == 12, "12 posições");

        // geometria: toda tecla inteira dentro do círculo, com margem
        for (int i = 0; i < RingKeypad.POSITIONS; i++) {
            float x = RingKeypad.keyCenterX(i);
            float y = RingKeypad.keyCenterY(i);
            double distCenter = Math.hypot(x - 120, y - 120);
            check(Math.abs(distCenter - RingKeypad.RING_RADIUS_DP) < 0.01,
                    "tecla " + i + " no raio do anel");
            check(distCenter + RingKeypad.KEY_DIAMETER_DP / 2 <= 120,
                    "tecla " + i + " não encosta na curva");
            check(x - RingKeypad.KEY_DIAMETER_DP / 2 >= 0
                    && x + RingKeypad.KEY_DIAMETER_DP / 2 <= 240
                    && y - RingKeypad.KEY_DIAMETER_DP / 2 >= 0
                    && y + RingKeypad.KEY_DIAMETER_DP / 2 <= 240,
                    "tecla " + i + " dentro dos 240 dp");
        }
        check(RingKeypad.edgeMarginDp() >= 10,
                "margem de preto até a curva");
        check(RingKeypad.neighbourDistanceDp()
                        > RingKeypad.KEY_DIAMETER_DP,
                "vizinhas não se sobrepõem");

        // ângulos: 30° entre vizinhas, sempre no sentido horário
        for (int i = 1; i < RingKeypad.POSITIONS; i++) {
            check(Math.abs(RingKeypad.angleDeg(i)
                    - RingKeypad.angleDeg(i - 1) - 30f) < 0.001f,
                    "passo de 30 graus na posição " + i);
        }
        // "2" e "3" no topo, como no conceito; "1" superior esquerdo
        check(RingKeypad.keyCenterY(1) < 60
                && RingKeypad.keyCenterY(2) < 60, "2 e 3 no topo");
        check(RingKeypad.keyCenterX(0) < 120
                && RingKeypad.keyCenterY(0) < 120, "1 superior esquerdo");
        check(RingKeypad.keyCenterX(5) > 180, "6 à direita");

        // buffer: digitar máquina 25 e confirmar
        RingKeypad.Buffer b = new RingKeypad.Buffer(false);
        check(b.isEmpty(), "começa vazio");
        b.press('2');
        b.press('5');
        eq("25", b.display(), "digitou 25");
        b.press(RingKeypad.BACKSPACE);
        eq("2", b.display(), "apagou um");
        b.press(RingKeypad.CLEAR);
        check(b.isEmpty(), "C limpa tudo");
        check(!b.press(RingKeypad.BACKSPACE), "apagar vazio não muda");
        check(!b.press(RingKeypad.COMMA), "inteiro sem vírgula");

        // buffer decimal: 22,5
        RingKeypad.Buffer d = new RingKeypad.Buffer(true);
        check(!d.press(RingKeypad.COMMA), "vírgula sem dígito não entra");
        d.press('2');
        d.press('2');
        d.press(RingKeypad.COMMA);
        d.press('5');
        eq("22,5", d.display(), "exibe 22,5");
        eq("22.5", d.raw(), "parse usa ponto");
        check(!d.press(RingKeypad.COMMA), "segunda vírgula não entra");

        // limite de comprimento
        RingKeypad.Buffer max = new RingKeypad.Buffer(false);
        for (int i = 0; i < 10; i++) max.press('9');
        check(max.length() == RingKeypad.MAX_LENGTH, "respeita o máximo");

        // coroa: ajusta a partir do atual ou do digitado, sem negativo
        RingKeypad.Buffer crown = new RingKeypad.Buffer(true);
        crown.adjustBy(60, 2.5);
        eq("62,5", crown.display(), "coroa soma no atual");
        crown.adjustBy(60, -2.5);
        eq("60", crown.display(), "coroa volta sem ,0");
        RingKeypad.Buffer crownInt = new RingKeypad.Buffer(false);
        crownInt.adjustBy(10, -1);
        eq("9", crownInt.display(), "coroa inteiro");
        crownInt.adjustBy(10, -100);
        eq("0", crownInt.display(), "nunca negativo");

        // fonte do centro encolhe, nunca some
        check(RingKeypad.centerValueSizeSp("25") == 44f, "25 gigante");
        check(RingKeypad.centerValueSizeSp("22,5")
                < RingKeypad.centerValueSizeSp("25"), "decimal encolhe");
        check(RingKeypad.centerValueSizeSp("1000,5") >= 20f,
                "longo continua legível");

        System.out.println("RingKeypadTest OK: " + count + " verificações");
    }
}
