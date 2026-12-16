package com.alberto.treinocalc;

/**
 * Lógica pura do tamanho dos valores numéricos da home (v128).
 *
 * O tile de peso/reps tem cerca de 99 dp de largura no círculo de
 * 240 dp. Descontados o respiro lateral do tile (3+3 dp) e os dois
 * steppers circulares de 24 dp, sobram ~45 dp para o número. A fonte
 * encolhe conforme o comprimento para o valor nunca sumir entre os
 * botões (bug relatado: depois do 9, o número desaparecia com os
 * steppers antigos de 28 dp e fonte fixa de 22 sp — só restavam
 * ~31 dp e o ellipsize apagava o texto de dois dígitos).
 */
public final class ValueText {

    private ValueText() { }

    /** Largura útil aproximada do valor entre os steppers, em dp. */
    public static final int STEPPER_VALUE_WIDTH_DP = 45;

    /**
     * Tamanho da fonte (sp) de um valor entre steppers −/+.
     * Exemplos: "9" e "10" e "60" -> 22; "100" -> 19;
     * "22,5" -> 17; "100,5" -> 15; mais longo -> 13.
     */
    public static float stepperValueSizeSp(String value) {
        int len = value == null ? 0 : value.length();
        if (len <= 2) return 22f;
        if (len == 3) return 19f;
        if (len == 4) return 17f;
        if (len == 5) return 15f;
        return 13f;
    }

    /**
     * Tamanho da fonte (sp) de um valor sem steppers (máquina),
     * que tem o tile quase inteiro para si.
     */
    public static float plainValueSizeSp(String value) {
        int len = value == null ? 0 : value.length();
        if (len <= 2) return 24f;
        if (len == 3) return 22f;
        if (len == 4) return 19f;
        return 16f;
    }

    /**
     * Peso herói da home redonda (v129): valor gigante no centro do
     * círculo, ~96 dp livres entre os steppers laterais de 34 dp
     * (linha de 192 dp). Encolhe por comprimento para "100,5"
     * continuar inteiro: "60" -> 54; "100" -> 46; "22,5" -> 40;
     * "100,5" -> 34.
     */
    public static float heroValueSizeSp(String value) {
        int len = value == null ? 0 : value.length();
        if (len <= 2) return 54f;
        if (len == 3) return 46f;
        if (len == 4) return 40f;
        if (len == 5) return 34f;
        return 28f;
    }

    /**
     * Valor das pílulas SÉRIES/REPETIÇÕES (v129): pílula de 92 dp,
     * steppers de 22 dp, ~42 dp livres para o número.
     * "4"/"10" -> 20; "100" -> 17; mais longo -> 14.
     */
    public static float pillValueSizeSp(String value) {
        int len = value == null ? 0 : value.length();
        if (len <= 2) return 20f;
        if (len == 3) return 17f;
        return 14f;
    }

    /**
     * Nome do exercício no topo da home (v129): largura útil de
     * ~132 dp onde o círculo ainda é estreito. Nome longo encolhe
     * por faixas antes de qualquer reticências.
     */
    public static float exerciseNameSizeSp(String name) {
        int len = name == null ? 0 : name.length();
        if (len <= 8) return 24f;
        if (len <= 11) return 21f;
        if (len <= 14) return 18f;
        if (len <= 18) return 15f;
        return 13f;
    }

    /**
     * Nome grande do exercício na tela de Opções (v149, mock
     * aprovado): DUAS linhas centradas em ~196 dp úteis, como
     * "Extensão de / Tronco" do mock. Nome curto nasce gigante
     * (34 sp) e nome longo encolhe por faixas p/ caber inteiro
     * nas duas linhas — sem reticências, nunca corta na curva
     * (na v148 era uma linha só e "EXTENSAO DE TRONCO NO
     * BAN..." cortava na foto do Alberto).
     */
    public static float optionsExerciseSizeSp(String name) {
        int len = name == null ? 0 : name.length();
        if (len <= 8) return 34f;
        if (len <= 14) return 30f;
        if (len <= 20) return 26f;
        if (len <= 30) return 22f;
        if (len <= 42) return 18f;
        return 15f;
    }

    /**
     * Linha "Volume X kg · 1RM Y kg" das opções (v148): fonte
     * pelo comprimento para caber nos ~204 dp úteis sem cortar
     * como no print da v147. "Volume 277,5 kg · 1RM 27,8 kg"
     * (30 caracteres) usa 12 sp.
     */
    public static float volumeLineSizeSp(String line) {
        int len = line == null ? 0 : line.length();
        if (len <= 26) return 13f;
        if (len <= 30) return 12f;
        if (len <= 34) return 11f;
        return 10f;
    }
}
