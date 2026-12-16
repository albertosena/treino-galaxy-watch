import com.alberto.treinocalc.HomeLayout;

/**
 * Testes JVM do orçamento da home (v133): play nunca cortado e
 * anel de descanso na extremidade sempre visível.
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/HomeLayout.java \
 *   tests/HomeLayoutTest.java && java -cp /tmp/tc-test HomeLayoutTest
 */
public class HomeLayoutTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    public static void main(String[] args) {
        check(HomeLayout.firstScreenDp() <= 230,
                "primeira tela <= 230dp, atual "
                        + HomeLayout.firstScreenDp());
        check(HomeLayout.firstScreenDp() == 221,
                "primeira tela fecha em 221dp");
        check(HomeLayout.bottomMarginDp() >= 10,
                "margem abaixo do play >= 10dp, atual "
                        + HomeLayout.bottomMarginDp());
        check(HomeLayout.bottomMarginDp() == 19,
                "margem abaixo do play é 19dp");
        check(HomeLayout.playFullyInside(),
                "play inteiro dentro do círculo de 240dp");
        check(HomeLayout.PLAY >= 44, "play continua tocável");
        check(HomeLayout.LAST_TEXT >= 18,
                "linha da última vez tem altura legível");

        // Anel na extremidade: perto da borda, mas visível.
        check(HomeLayout.EDGE_RING_RADIUS_DP >= 110f,
                "anel abraça a extremidade (raio >= 110dp)");
        check(HomeLayout.edgeRingFullyVisible(),
                "anel inteiro visível nos 240dp");
        check(HomeLayout.edgeRingOuterDp() > 115f,
                "borda externa do anel a >115dp do centro");
        check(HomeLayout.EDGE_RING_STROKE_DP >= 4f
                && HomeLayout.EDGE_RING_STROKE_DP <= 7f,
                "traço do anel legível sem comer a tela");

        // Opções (v149, mock): cabe inteira sem rolagem, com
        // preto embaixo, e cada linha dentro da corda do
        // círculo na sua altura (nada corta na curva).
        check(HomeLayout.optionsDp() <= 230,
                "Opções <= 230dp, atual " + HomeLayout.optionsDp());
        check(HomeLayout.optionsDp() == 198,
                "Opções fecha em 198dp");
        check(HomeLayout.SCREEN_DP - HomeLayout.optionsDp() >= 10,
                "preto abaixo do grupo em Opções");
        check(HomeLayout.chordWidthDp(HomeLayout.optionsPillsTopDp()
                        + HomeLayout.OPT_PILLS)
                        >= HomeLayout.OPT_PILLS_WIDTH,
                "pílulas RPE/técnica dentro do círculo");
        check(HomeLayout.chordWidthDp(HomeLayout.optionsDp())
                        >= HomeLayout.OPT_GROUP_WIDTH,
                "pílula do grupo dentro do círculo");
        check(HomeLayout.chordWidthDp(120) == 240.0,
                "corda no centro é o diâmetro");

        // Menu em diamante (v149, mock): idem, sem rolagem.
        check(HomeLayout.menuDp() <= 230,
                "Menu <= 230dp, atual " + HomeLayout.menuDp());
        check(HomeLayout.menuDp() == 213, "Menu fecha em 213dp");
        check(HomeLayout.SCREEN_DP - HomeLayout.menuDp() >= 10,
                "preto abaixo de Ajustes no Menu");
        int middleBottom = HomeLayout.MENU_TOP_PAD + HomeLayout.MENU_ARC
                + HomeLayout.MENU_GREEN_ARC + HomeLayout.MENU_SPACER
                + HomeLayout.MENU_ITEM * 2;
        check(HomeLayout.chordWidthDp(middleBottom)
                        >= HomeLayout.MENU_MIDDLE_WIDTH,
                "Resumo/Sincronizar dentro do círculo");
        check(HomeLayout.MENU_ICON >= 40,
                "ícones do Menu continuam tocáveis");

        System.out.println("HomeLayoutTest OK (" + count + " verificações)");
    }
}
