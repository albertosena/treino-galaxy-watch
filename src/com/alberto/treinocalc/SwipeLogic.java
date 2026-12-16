package com.alberto.treinocalc;

/**
 * Decisões puras do "voltar arrastando para a ESQUERDA" (v147),
 * separadas do SwipeBackLayout (Android) para serem testadas na
 * JVM (tests/SwipeLogicTest). O arrasto começa em QUALQUER
 * ponto da tela (v146): trava de direção após ~10 dp,
 * confirmação com ~40 dp ou flick, rolagem vertical nunca
 * roubada, toque sem movimento continua sendo clique.
 * Por que esquerda e não direita: o Wear OS reserva o arrastar
 * para a direita como gesto do sistema para sair do app e ganha
 * a disputa contra o app (Alberto testou a v146 e não resolveu);
 * ele escolheu arrastar para a esquerda, que não conflita.
 *
 * v149 (pedido do Alberto, corrigido por ele): na HOME,
 * arrastar para CIMA abre Opções e arrastar para a ESQUERDA
 * abre o Menu — as duas telas saíram da rolagem da home e só
 * existem por esses gestos. Arrastar para a direita na home
 * continua sendo sair do app (gesto do sistema, intacto).
 * Fora da home, esquerda volta uma tela, como antes; cima e
 * direita não fazem nada. Na home, baixo não faz nada.
 *
 * v150 (pedido do Alberto): em Opções, arrastar para BAIXO
 * também volta p/ a home — o caminho inverso do gesto que
 * abriu Opções (cima na home). Opções não rola, então não há
 * conflito com rolagem; esquerda continua voltando também.
 */
public final class SwipeLogic {

    /**
     * Inventário auditado (v149) de TODAS as telas do relógio:
     * cada id aqui nasce em MainActivity.presentScreen, que
     * embrulha o conteúdo em SwipeBackLayout — nenhuma tela é
     * mostrada por outro caminho (setContentView só existe em
     * presentScreen/navigateBack/returnToMain, sempre com a
     * View já embrulhada). "keypad" é o teclado em anel;
     * "setSession" cobre série e descanso; "setDone" é o
     * resumo. Na v148 as telas de fichas, favoritos, recordes
     * e "mais" (e tudo dentro delas) saíram do relógio a
     * pedido do Alberto. Na v149 Opções e Menu viraram telas
     * próprias (gestos na home): 16 telas. O teste de
     * inventário (tests/SwipeLogicTest) lê o MainActivity.java
     * e falha se surgir tela fora desta lista — ou se alguma
     * tela removida voltar.
     */
    public static final String[] SCREENS = {
            "main", "options", "menu", "keypad", "history",
            "exercisePicker", "exerciseCustom", "setSession",
            "setDone", "weekly", "days", "day",
            "rpe", "muscle", "settings", "sync"
    };

    /** A home é a única raiz: arrastar nela não sai do app. */
    public static boolean isRoot(String screenId) {
        return "main".equals(screenId);
    }

    private SwipeLogic() {
    }

    /**
     * Há para onde voltar? Sim se a pilha tem tela anterior OU se
     * a tela atual não é a principal (tela "órfã" com pilha vazia
     * volta para a principal — nunca fica presa sem gesto).
     * Na principal com pilha vazia, arrastar não faz nada (sair do
     * app continua sendo o gesto/botão do sistema).
     */
    public static boolean canGoBack(boolean navCanGoBack,
                                    String currentScreen) {
        if (navCanGoBack) return true;
        return currentScreen != null && !isRoot(currentScreen);
    }

    /**
     * Trava de direção (v146): o arrasto — começando em qualquer
     * ponto, centro, botão, lista ou tecla do anel — já se
     * comprometeu com o voltar? Basta passar do slop de direção
     * (~10 dp, passado pelo layout) com dx NEGATIVO (esquerda)
     * dominante sobre |dy| (1,2x). dx positivo (direita) nunca
     * intercepta: é o gesto de sair do Wear OS. Sem movimento
     * ou movimento curto é
     * toque/clique e passa direto para o filho; long-press
     * parado também não é afetado (só o arrasto cancela).
     */
    public static boolean shouldCommit(float dx, float dy,
                                       float slop) {
        return dx < -slop && -dx > Math.abs(dy) * 1.2f;
    }

    /**
     * Compatibilidade: a posição inicial não importa mais
     * (v146) — borda e meio da tela têm o mesmo limiar curto.
     */
    public static boolean shouldCommit(float dx, float dy,
                                       boolean fromEdge, float slop) {
        return shouldCommit(dx, dy, slop);
    }

    /**
     * O movimento virou rolagem vertical? Para de acompanhar.
     * Exige dominância vertical clara (1,5x): um começo diagonal
     * que ainda pode virar arrasto para a esquerda continua sendo
     * acompanhado (v145) — antes bastava |dy| &gt; dx para o gesto
     * morrer, mesmo em telas roláveis onde o dedo começa torto.
     */
    public static boolean isVerticalScroll(float dx, float dy,
                                           float slop) {
        return Math.abs(dy) > slop * 2
                && Math.abs(dy) > Math.max(-dx, 0) * 1.5f;
    }

    /**
     * Velocidade recente do dedo (px/ms) a partir do último
     * trecho do arrasto. Usar a média desde o toque (v144 e
     * anteriores) diluía o flick de quem segura, pensa e solta
     * rápido: o voltar cancelava mesmo com flick claro (v145).
     */
    public static float recentVelocity(float dxSegment, long dtMs) {
        if (dtMs <= 0) return 0f;
        return dxSegment / dtMs;
    }

    /**
     * Soltou o dedo: confirma o voltar se arrastou para a
     * esquerda (dx negativo) além do limiar, ou se foi um flick
     * rápido para a esquerda (mais da metade do limiar com
     * velocidade &lt; -0,55 px/ms). Antes disso, cancela e a tela
     * volta ao lugar. dx/velocidade positivos (direita) nunca
     * confirmam.
     */
    public static boolean shouldFinish(float dx, float velocityPxPerMs,
                                       float commitPx) {
        return dx < -commitPx
                || (dx < -commitPx * 0.55f && velocityPxPerMs < -0.55f);
    }

    // ---------- Opções: arrastar p/ baixo volta (v150) ----------

    /**
     * Trava de direção do voltar p/ baixo em Opções: dy
     * POSITIVO (baixo) dominante sobre |dx| (1,2x) após o
     * mesmo slop curto, de qualquer ponto da tela. Cima e
     * diagonal sem dominância não interceptam; esquerda
     * continua sendo o voltar de sempre (shouldCommit).
     */
    public static boolean shouldCommitDown(float dx, float dy,
                                           float slop) {
        return dy > slop && dy > Math.abs(dx) * 1.2f;
    }

    /**
     * Soltou o dedo em Opções: confirma a volta p/ a home se
     * arrastou p/ baixo (dy positivo) além do limiar, ou flick
     * rápido p/ baixo (mais da metade do limiar com velocidade
     * &gt; 0,55 px/ms). Antes disso, cancela e a tela volta.
     */
    public static boolean shouldFinishDown(float dy,
                                           float velocityPxPerMs,
                                           float commitPx) {
        return dy > commitPx
                || (dy > commitPx * 0.55f && velocityPxPerMs > 0.55f);
    }

    // ---------- gestos da home (v149) ----------

    /** Nenhum gesto da home travado. */
    public static final int HOME_NONE = 0;
    /** Home: arrastar p/ cima abre Opções. */
    public static final int HOME_UP = 1;
    /** Home: arrastar p/ esquerda abre o Menu. */
    public static final int HOME_LEFT = 2;

    /**
     * Qual gesto da home o arrasto travou? Cima (dy negativo
     * dominante) abre Opções; esquerda (dx negativo dominante)
     * abre o Menu. Direita é sair do app (sistema) e nunca é
     * interceptada; baixo/diagonal sem dominância: nada (a
     * home é raiz e não rola mais — Opções/Menu saíram da
     * rolagem na v149). Mesmo slop curto do voltar, de
     * qualquer ponto da tela.
     */
    public static int homeGesture(float dx, float dy, float slop) {
        if (dy < -slop && -dy > Math.abs(dx) * 1.2f) return HOME_UP;
        if (dx < -slop && -dx > Math.abs(dy) * 1.2f) return HOME_LEFT;
        return HOME_NONE;
    }

    /**
     * Soltou o dedo num gesto da home: confirma com distância
     * além do limiar na direção do gesto, ou flick rápido nela
     * (mais da metade do limiar com |velocidade| &gt; 0,55
     * px/ms no sinal certo). distance/velocity já vêm com o
     * sinal da direção (cima e esquerda: negativos) — o
     * chamador passa os eixos certos.
     */
    public static boolean shouldFinishHome(int gesture,
                                           float distance,
                                           float velocityPxPerMs,
                                           float commitPx) {
        if (gesture == HOME_UP) {
            return distance < -commitPx
                    || (distance < -commitPx * 0.55f
                            && velocityPxPerMs < -0.55f);
        }
        if (gesture == HOME_LEFT) {
            return distance < -commitPx
                    || (distance < -commitPx * 0.55f
                            && velocityPxPerMs < -0.55f);
        }
        return false;
    }
}
