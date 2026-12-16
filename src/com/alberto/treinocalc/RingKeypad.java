package com.alberto.treinocalc;

/**
 * Teclado numérico em anel (v131, conceito aprovado pelo Alberto:
 * "Genial, faz o preview"). Os dígitos moram num círculo ao redor do
 * valor, seguindo a curva da tela redonda de 240 dp (44 mm) — sem
 * grade retangular, sem rolagem, nada encostando na borda.
 *
 * Geometria (dp, círculo de 240, centro 120/120):
 * - 12 posições igualmente espaçadas (30° entre vizinhas), em ordem
 *   horária a partir do canto superior esquerdo:
 *   1, 2, 3, 4, 5, 6, 7, 8, 9, 0, ⌫, ,/C e de volta ao 1.
 * - Raio do anel (centro da tela -> centro da tecla): 88 dp.
 * - Diâmetro da tecla: 38 dp. Borda externa da tecla a 88+19 = 107 dp
 *   do centro, ou seja, 13 dp de preto até a curva (raio 120).
 * - Distância entre centros vizinhos: 2*88*sin(15°) ≈ 45,5 dp,
 *   maior que o diâmetro (38): vão de ~7,5 dp, sem sobreposição.
 * - Miolo livre: raio 88-19 = 69 dp (138 dp de largura) para o
 *   rótulo, o valor gigante e o confirmar verde no centro.
 *
 * A posição extra do anel é a vírgula decimal quando o campo aceita
 * decimal (peso/corpo/cardio); em campo inteiro ela vira "C"
 * (limpar), mantendo as 12 posições e a simetria em qualquer campo.
 * Segurar o ⌫ também limpa tudo.
 */
public final class RingKeypad {

    private RingKeypad() { }

    public static final float SCREEN_DIAMETER_DP = 240f;
    public static final float CENTER_DP = 120f;
    public static final float RING_RADIUS_DP = 88f;
    public static final float KEY_DIAMETER_DP = 38f;
    public static final float CONFIRM_DIAMETER_DP = 44f;
    public static final int POSITIONS = 12;
    public static final int MAX_LENGTH = 7;

    /** Ângulo da posição 0 ("1"), em graus; cresce no sentido horário. */
    public static final float START_ANGLE_DEG = -135f;

    public static final char BACKSPACE = '⌫';
    public static final char CLEAR = 'C';
    public static final char COMMA = ',';

    /** Teclas do anel em ordem horária, a partir do superior esquerdo. */
    public static char[] keys(boolean decimal) {
        return new char[]{
                '1', '2', '3', '4', '5', '6', '7', '8', '9', '0',
                BACKSPACE, decimal ? COMMA : CLEAR
        };
    }

    /** Ângulo (graus, 0 = direita, horário positivo) da posição i. */
    public static float angleDeg(int index) {
        return START_ANGLE_DEG + index * (360f / POSITIONS);
    }

    /** Centro X da tecla i, em dp, num círculo de 240 dp. */
    public static float keyCenterX(int index) {
        return CENTER_DP + RING_RADIUS_DP
                * (float) Math.cos(Math.toRadians(angleDeg(index)));
    }

    /** Centro Y da tecla i, em dp, num círculo de 240 dp. */
    public static float keyCenterY(int index) {
        return CENTER_DP + RING_RADIUS_DP
                * (float) Math.sin(Math.toRadians(angleDeg(index)));
    }

    /** Margem de preto entre a borda externa da tecla e a curva. */
    public static float edgeMarginDp() {
        return CENTER_DP - (RING_RADIUS_DP + KEY_DIAMETER_DP / 2f);
    }

    /** Distância entre os centros de duas teclas vizinhas, em dp. */
    public static float neighbourDistanceDp() {
        return 2f * RING_RADIUS_DP
                * (float) Math.sin(Math.toRadians(180f / POSITIONS));
    }

    /**
     * Buffer de digitação: começa vazio (o valor atual aparece apagado
     * no centro) e só substitui ao confirmar com algo digitado —
     * mesmo comportamento do teclado antigo.
     */
    public static final class Buffer {
        private final boolean decimal;
        private final StringBuilder text = new StringBuilder();

        public Buffer(boolean decimal) {
            this.decimal = decimal;
        }

        public boolean isEmpty() { return text.length() == 0; }

        public int length() { return text.length(); }

        /** Texto interno, com ponto decimal (para parse). */
        public String raw() { return text.toString(); }

        /** Texto de exibição, com vírgula decimal. */
        public String display() { return text.toString().replace('.', ','); }

        /** Aplica uma tecla do anel. Retorna true se algo mudou. */
        public boolean press(char key) {
            if (key == BACKSPACE) {
                if (text.length() == 0) return false;
                text.deleteCharAt(text.length() - 1);
                return true;
            }
            if (key == CLEAR) {
                if (text.length() == 0) return false;
                text.setLength(0);
                return true;
            }
            if (key == COMMA) {
                if (!decimal || text.length() == 0
                        || text.indexOf(".") >= 0
                        || text.length() >= MAX_LENGTH) {
                    return false;
                }
                text.append('.');
                return true;
            }
            if (key >= '0' && key <= '9') {
                if (text.length() >= MAX_LENGTH) return false;
                text.append(key);
                return true;
            }
            return false;
        }

        public void clear() { text.setLength(0); }

        /**
         * Coroa giratória: soma delta ao valor digitado (ou ao atual,
         * se nada foi digitado) e deixa o resultado no buffer.
         * Nunca fica negativo; inteiro arredonda.
         */
        public void adjustBy(double current, double delta) {
            double base = current;
            if (text.length() > 0) {
                try {
                    base = Double.parseDouble(text.toString());
                } catch (NumberFormatException ignored) {
                    base = current;
                }
            }
            double value = Math.max(0, base + delta);
            text.setLength(0);
            if (decimal) {
                // 22.5 -> "22.5"; 60.0 -> "60" (sem ,0 à toa)
                if (value == Math.floor(value)) {
                    text.append(String.valueOf((long) value));
                } else {
                    text.append(String.valueOf(
                            Math.round(value * 10) / 10.0));
                }
            } else {
                text.append(String.valueOf(Math.round(value)));
            }
        }
    }

    /** Fonte do valor no centro do anel, encolhendo por comprimento. */
    public static float centerValueSizeSp(String value) {
        int len = value == null ? 0 : value.length();
        if (len <= 2) return 44f;
        if (len == 3) return 38f;
        if (len == 4) return 32f;
        if (len == 5) return 27f;
        return 23f;
    }
}
