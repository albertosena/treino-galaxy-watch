package com.alberto.treinocalc;

import java.util.Locale;

/**
 * Mapa puro (testável na JVM) das imagens embutidas do app do celular
 * (v136/v139; v142: aparelho realista sem pessoa, foco no aparelho, 480x600):
 * cada máquina numerada da Pratique tem uma imagem gerada em
 * assets/img/maquina-NN.webp; grupos usam imagem anatômica.
 * A foto escolhida pelo Alberto sempre tem prioridade sobre a embutida.
 */
public final class MachineImages {

    /** Máquinas numeradas cadastradas (01–45, faltam 10/29/39/41/42). */
    public static final int[] MACHINE_NUMBERS = {
            1, 2, 3, 4, 5, 6, 7, 8, 9, 11, 12, 13, 14, 15, 16, 17, 18, 19,
            20, 21, 22, 23, 24, 25, 26, 27, 28, 30, 31, 32, 33, 34, 35, 36,
            37, 38, 40, 43, 44, 45};

    private MachineImages() { }

    public static boolean hasMachineImage(int number) {
        for (int n : MACHINE_NUMBERS) if (n == number) return true;
        return false;
    }

    /** Asset da máquina, ou null se o número não tem imagem embutida. */
    public static String assetForMachine(int number) {
        if (!hasMachineImage(number)) return null;
        return String.format(Locale.US, "img/maquina-%02d.webp", number);
    }

    /** Imagens anatômicas dos grupos (v139): músculo em verde. */
    public static final String[] GROUP_ASSETS = {
            "img/grupo-peito.webp", "img/grupo-costas.webp",
            "img/grupo-pernas.webp", "img/grupo-ombros.webp",
            "img/grupo-bracos.webp", "img/grupo-core.webp",
            "img/grupo-gluteos.webp", "img/grupo-panturrilha.webp",
            "img/grupo-cardio.webp"};

    /** Imagem anatômica do grupo muscular (header do card, v139). */
    public static String assetForGroup(String group) {
        String g = group == null ? "" : group.trim().toLowerCase(Locale.US);
        if (g.startsWith("peito")) return GROUP_ASSETS[0];
        if (g.startsWith("costa")) return GROUP_ASSETS[1];
        if (g.startsWith("perna")) return GROUP_ASSETS[2];
        if (g.startsWith("ombro")) return GROUP_ASSETS[3];
        if (g.startsWith("bra")) return GROUP_ASSETS[4];
        if (g.startsWith("core") || g.startsWith("abd")) return GROUP_ASSETS[5];
        if (g.startsWith("gl")) return GROUP_ASSETS[6];
        if (g.startsWith("panturrilha")) return GROUP_ASSETS[7];
        if (g.startsWith("cardio")) return GROUP_ASSETS[8];
        return "img/halteres.webp";
    }

    /** Imagem genérica (hero do Início / exercícios sem número). */
    public static String heroAsset() {
        return "img/halteres.webp";
    }
}
