package com.alberto.treinocalc;

/**
 * Orçamento vertical puro da primeira tela da home (v133) e
 * geometria do anel de descanso na extremidade.
 *
 * Causa do play cortado (v132, foto real e preview): a soma das
 * alturas fixas fechava em 233 dp dos 240 dp, sobrando só ~7 dp
 * abaixo do botão. Na curva inferior qualquer arredondamento de
 * dp, inset de janela ou sombra de elevação empurrava o círculo
 * para fora da área visível. A v133 comprime a primeira tela
 * para 221 dp, com 19 dp de preto abaixo do play, e este teste
 * trava o orçamento para não regredir.
 */
public final class HomeLayout {

    public static final int SCREEN_DP = 240;

    // Alturas fixas da primeira tela, na ordem (dp).
    public static final int TOP_PAD = 5;
    public static final int ARC = 15;
    public static final int EXERCISE = 23;
    public static final int PESO_LABEL = 11;
    public static final int HERO = 48;
    public static final int SPACER_1 = 3;
    public static final int PILLS = 40;
    public static final int SPACER_2 = 4;
    public static final int LAST_TEXT = 20;
    public static final int SPACER_3 = 6;
    public static final int PLAY = 46;

    /** Total da primeira tela até a base do play. */
    public static int firstScreenDp() {
        return TOP_PAD + ARC + EXERCISE + PESO_LABEL + HERO
                + SPACER_1 + PILLS + SPACER_2 + LAST_TEXT
                + SPACER_3 + PLAY;
    }

    /** Preto abaixo do play até a borda inferior. */
    public static int bottomMarginDp() {
        return SCREEN_DP - firstScreenDp();
    }

    /**
     * O play inteiro cabe no círculo? Centro do play em
     * (120, firstScreen - PLAY/2); o ponto mais distante do
     * centro da tela é a base do botão.
     */
    public static boolean playFullyInside() {
        double cx = SCREEN_DP / 2.0;
        double cy = SCREEN_DP / 2.0;
        double playCy = firstScreenDp() - PLAY / 2.0;
        double dist = Math.hypot(cx - cx, playCy - cy) + PLAY / 2.0;
        return dist <= SCREEN_DP / 2.0;
    }

    // Anel de descanso na extremidade (v133): abraça o perímetro.
    public static final float EDGE_RING_RADIUS_DP = 114f;
    public static final float EDGE_RING_STROKE_DP = 5f;

    /** Borda externa do anel, a partir do centro. */
    public static float edgeRingOuterDp() {
        return EDGE_RING_RADIUS_DP + EDGE_RING_STROKE_DP / 2f;
    }

    /** O anel inteiro fica visível dentro dos 240 dp? */
    public static boolean edgeRingFullyVisible() {
        return edgeRingOuterDp() <= SCREEN_DP / 2f;
    }


    // ---------- Opções e Menu (v149, mock aprovado) ----------
    // Telas próprias, sem rolagem, desenhadas p/ caber inteiras
    // no círculo de 240 dp como no mock: título em arco, arco
    // verde, conteúdo centrado e preto generoso embaixo. Os
    // orçamentos fecham abaixo de 230 dp e as larguras por
    // linha respeitam a corda do círculo naquela altura
    // (chordWidthDp), p/ nenhuma pílula/ícone cortar na curva
    // como nas fotos da v148.

    /** Largura da corda do círculo a y dp do topo. */
    public static double chordWidthDp(double yDp) {
        double dy = yDp - SCREEN_DP / 2.0;
        double half = Math.sqrt(Math.max(0,
                (SCREEN_DP / 2.0) * (SCREEN_DP / 2.0) - dy * dy));
        return half * 2;
    }

    // Opções, na ordem (dp): topo, arco OPÇÕES, arco verde,
    // respiro, nome em 2 linhas, divisor, volume/1RM, respiro,
    // pílulas RPE/técnica, respiro, pílula do grupo.
    public static final int OPT_TOP_PAD = 4;
    public static final int OPT_ARC = 20;
    public static final int OPT_GREEN_ARC = 10;
    public static final int OPT_SPACER_1 = 2;
    public static final int OPT_NAME = 50;
    public static final int OPT_DIVIDER = 8;
    public static final int OPT_VOLUME = 18;
    public static final int OPT_SPACER_2 = 8;
    public static final int OPT_PILLS = 36;
    public static final int OPT_SPACER_3 = 6;
    public static final int OPT_GROUP = 36;
    public static final int OPT_NAME_WIDTH = 196;
    public static final int OPT_VOLUME_WIDTH = 204;
    public static final int OPT_PILLS_WIDTH = 180;
    public static final int OPT_GROUP_WIDTH = 124;

    /** Total de Opções até a base da pílula do grupo. */
    public static int optionsDp() {
        return OPT_TOP_PAD + OPT_ARC + OPT_GREEN_ARC + OPT_SPACER_1
                + OPT_NAME + OPT_DIVIDER + OPT_VOLUME + OPT_SPACER_2
                + OPT_PILLS + OPT_SPACER_3 + OPT_GROUP;
    }

    /** Y (dp do topo) onde começam as pílulas RPE/técnica. */
    public static int optionsPillsTopDp() {
        return OPT_TOP_PAD + OPT_ARC + OPT_GREEN_ARC + OPT_SPACER_1
                + OPT_NAME + OPT_DIVIDER + OPT_VOLUME + OPT_SPACER_2;
    }

    // Menu em diamante (dp): topo, arco MENU, arco verde,
    // respiro e 3 linhas de item (ícone 44 + rótulo). Histórico
    // no topo, Resumo/Sincronizar no meio, Ajustes embaixo.
    public static final int MENU_TOP_PAD = 4;
    public static final int MENU_ARC = 20;
    public static final int MENU_GREEN_ARC = 10;
    public static final int MENU_SPACER = 2;
    public static final int MENU_ICON = 44;
    public static final int MENU_LABEL = 15;
    public static final int MENU_ITEM = MENU_ICON + MENU_LABEL;
    public static final int MENU_MIDDLE_WIDTH = 180;

    /** Total do Menu até a base do rótulo de Ajustes. */
    public static int menuDp() {
        return MENU_TOP_PAD + MENU_ARC + MENU_GREEN_ARC + MENU_SPACER
                + MENU_ITEM * 3;
    }

    private HomeLayout() { }
}
