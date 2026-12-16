import com.alberto.treinocalc.SwipeLogic;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Testes desktop (JVM) das decisões do voltar arrastando (v134).
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/SwipeLogic.java \
 *   tests/SwipeLogicTest.java && java -cp /tmp/tc-test SwipeLogicTest
 */
public class SwipeLogicTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    private static String readMainActivity() throws Exception {
        String[] candidates = {
                "src/com/alberto/treinocalc/MainActivity.java",
                "../src/com/alberto/treinocalc/MainActivity.java",
                System.getProperty("user.home")
                        + "/workspace/galaxy-watch-treino/src/com/"
                        + "alberto/treinocalc/MainActivity.java"
        };
        for (String c : candidates) {
            File f = new File(c);
            if (f.isFile()) {
                return new String(Files.readAllBytes(f.toPath()),
                        StandardCharsets.UTF_8);
            }
        }
        throw new AssertionError("MainActivity.java não encontrado");
    }

    public static void main(String[] args) throws Exception {
        float slop = 10f;

        // canGoBack: pilha manda; órfã fora da main volta p/ main;
        // main com pilha vazia não volta (sair é do sistema).
        check(SwipeLogic.canGoBack(true, "main"),
                "pilha com tela anterior volta");
        check(SwipeLogic.canGoBack(true, "history"),
                "pilha em tela secundária volta");
        check(SwipeLogic.canGoBack(false, "history"),
                "órfã (pilha vazia, não-main) volta p/ main");
        check(SwipeLogic.canGoBack(false, "setSession"),
                "sessão órfã volta (com limpeza)");
        check(SwipeLogic.canGoBack(false, "keypad"),
                "teclado órfão volta/cancela");
        check(!SwipeLogic.canGoBack(false, "main"),
                "main com pilha vazia não volta");
        check(!SwipeLogic.canGoBack(false, null),
                "tela null com pilha vazia não volta");

        // shouldCommit (v147): arrasto p/ ESQUERDA de QUALQUER
        // ponto da tela, mesmo limiar curto — borda e meio
        // idênticos. Direita nunca intercepta (gesto de sair do
        // Wear OS). Toque sem movimento (ou curto) não
        // intercepta: é clique, e o long-press parado passa.
        check(!SwipeLogic.shouldCommit(0, 0, slop),
                "toque parado é clique, não intercepta");
        check(!SwipeLogic.shouldCommit(-9, 0, slop),
                "abaixo da trava de direção não intercepta");
        check(SwipeLogic.shouldCommit(-11, 0, slop),
                "passou da trava intercepta, de qualquer ponto");
        check(SwipeLogic.shouldCommit(-11, 0, true, slop)
                        == SwipeLogic.shouldCommit(-11, 0, false, slop),
                "borda e meio da tela: mesmo limiar");
        check(SwipeLogic.shouldCommit(-15, 0, false, slop),
                "meio da tela: 1,5x slop já intercepta");
        check(!SwipeLogic.shouldCommit(-30, 25, true, slop),
                "diagonal sem dominância não é roubada");
        check(SwipeLogic.shouldCommit(-40, 25, true, slop),
                "horizontal dominante p/ esquerda intercepta");
        check(SwipeLogic.shouldCommit(-31, 25, false, slop),
                "dominância de 1,2x basta no meio da tela");
        check(!SwipeLogic.shouldCommit(30, 0, true, slop),
                "arrasto p/ direita nunca volta (sair é do sistema)");
        check(!SwipeLogic.shouldCommit(60, 0, false, slop),
                "direita longa também não intercepta");
        check(!SwipeLogic.shouldCommit(-30, -25, false, slop),
                "diagonal p/ cima sem dominância não rouba");
        check(!SwipeLogic.shouldCommit(-5, 40, false, slop),
                "vertical claro nunca vira voltar");

        // Rolagem vertical: para de acompanhar o gesto.
        check(SwipeLogic.isVerticalScroll(-2, 25, slop),
                "vertical claro é rolagem");
        check(!SwipeLogic.isVerticalScroll(-30, 25, slop),
                "horizontal dominante não é rolagem");
        check(!SwipeLogic.isVerticalScroll(0, 15, slop),
                "vertical curto ainda acompanha");
        check(!SwipeLogic.isVerticalScroll(-20, 25, slop),
                "diagonal sem dominância não mata o gesto");
        check(SwipeLogic.isVerticalScroll(-10, 25, slop),
                "vertical dominante é rolagem");

        // shouldFinish: distância ou flick p/ esquerda; antes
        // cancela; direita nunca confirma.
        float commit = 40f;
        check(SwipeLogic.shouldFinish(-41, 0f, commit),
                "passou do limiar confirma");
        check(!SwipeLogic.shouldFinish(-40, 0f, commit),
                "no limiar sem flick cancela");
        check(SwipeLogic.shouldFinish(-25, -0.8f, commit),
                "flick rápido p/ esquerda confirma");
        check(!SwipeLogic.shouldFinish(-25, -0.3f, commit),
                "arrasto curto e lento cancela");
        check(!SwipeLogic.shouldFinish(-15, -2f, commit),
                "flick curtíssimo cancela");
        check(!SwipeLogic.shouldFinish(0, 0f, commit),
                "sem arrasto cancela");
        check(!SwipeLogic.shouldFinish(41, 0.8f, commit),
                "direita nunca confirma o voltar");
        check(!SwipeLogic.shouldFinish(-25, 0.8f, commit),
                "velocidade p/ direita não confirma");

        // Velocidade recente do flick (sinal acompanha a direção).
        check(SwipeLogic.recentVelocity(-30, 40) == -0.75f,
                "velocidade do último trecho p/ esquerda");
        check(SwipeLogic.recentVelocity(-30, 0) == 0f,
                "dt zero não divide");
        check(SwipeLogic.shouldFinish(-25,
                SwipeLogic.recentVelocity(-30, 40), commit),
                "segurar e soltar rápido confirma pelo flick");

        // Gestos da home (v149, corrigido pelo Alberto): cima
        // abre Opções, esquerda abre o Menu, direita é sair do
        // app (sistema, nunca interceptada), baixo nada.
        check(SwipeLogic.homeGesture(0, -30, slop)
                        == SwipeLogic.HOME_UP,
                "home: cima abre Opções");
        check(SwipeLogic.homeGesture(-30, 0, slop)
                        == SwipeLogic.HOME_LEFT,
                "home: esquerda abre o Menu");
        check(SwipeLogic.homeGesture(30, 0, slop)
                        == SwipeLogic.HOME_NONE,
                "home: direita é sair do app, não intercepta");
        check(SwipeLogic.homeGesture(60, 0, slop)
                        == SwipeLogic.HOME_NONE,
                "home: direita longa também sai do app");
        check(SwipeLogic.homeGesture(0, 30, slop)
                        == SwipeLogic.HOME_NONE,
                "home: baixo não faz nada");
        check(SwipeLogic.homeGesture(0, 0, slop)
                        == SwipeLogic.HOME_NONE,
                "home: toque parado é clique");
        check(SwipeLogic.homeGesture(-9, 0, slop)
                        == SwipeLogic.HOME_NONE,
                "home: abaixo da trava não abre Menu");
        check(SwipeLogic.homeGesture(-30, -25, slop)
                        == SwipeLogic.HOME_NONE,
                "home: diagonal sem dominância não abre nada");
        check(SwipeLogic.homeGesture(-40, -25, slop)
                        == SwipeLogic.HOME_LEFT,
                "home: esquerda dominante abre o Menu");
        check(SwipeLogic.homeGesture(-25, -40, slop)
                        == SwipeLogic.HOME_UP,
                "home: cima dominante abre Opções");
        check(SwipeLogic.shouldFinishHome(SwipeLogic.HOME_UP,
                        -41, 0f, commit),
                "Opções: passou do limiar confirma");
        check(!SwipeLogic.shouldFinishHome(SwipeLogic.HOME_UP,
                        -25, -0.3f, commit),
                "Opções: curto e lento cancela");
        check(SwipeLogic.shouldFinishHome(SwipeLogic.HOME_UP,
                        -25, -0.8f, commit),
                "Opções: flick p/ cima confirma");
        check(SwipeLogic.shouldFinishHome(SwipeLogic.HOME_LEFT,
                        -41, 0f, commit),
                "Menu: passou do limiar confirma");
        check(SwipeLogic.shouldFinishHome(SwipeLogic.HOME_LEFT,
                        -25, -0.8f, commit),
                "Menu: flick p/ esquerda confirma");
        check(!SwipeLogic.shouldFinishHome(SwipeLogic.HOME_LEFT,
                        41, 0.8f, commit),
                "Menu: direita nunca confirma (sair é do sistema)");
        check(!SwipeLogic.shouldFinishHome(SwipeLogic.HOME_NONE,
                        -60, -2f, commit),
                "sem gesto travado nada confirma");

        // Opções (v150): arrastar p/ BAIXO volta p/ a home,
        // inverso do cima que abriu. Dominância vertical,
        // qualquer ponto; cima/diagonal não interceptam e o
        // voltar p/ esquerda continua valendo em Opções.
        check(SwipeLogic.shouldCommitDown(0, 30, slop),
                "Opções: baixo trava a volta p/ home");
        check(!SwipeLogic.shouldCommitDown(0, 9, slop),
                "Opções: abaixo da trava não intercepta");
        check(!SwipeLogic.shouldCommitDown(0, -30, slop),
                "Opções: cima não volta p/ home");
        check(!SwipeLogic.shouldCommitDown(25, 30, slop),
                "Opções: diagonal sem dominância não rouba");
        check(SwipeLogic.shouldCommitDown(10, 30, slop),
                "Opções: baixo dominante intercepta");
        check(!SwipeLogic.shouldCommitDown(-40, 10, slop),
                "Opções: esquerda é o voltar, não o baixo");
        check(SwipeLogic.shouldCommit(-40, 10, slop),
                "Opções: esquerda continua voltando");
        check(SwipeLogic.shouldFinishDown(41, 0f, commit),
                "Opções: passou do limiar volta p/ home");
        check(!SwipeLogic.shouldFinishDown(40, 0f, commit),
                "Opções: no limiar sem flick cancela");
        check(SwipeLogic.shouldFinishDown(25, 0.8f, commit),
                "Opções: flick p/ baixo confirma");
        check(!SwipeLogic.shouldFinishDown(25, 0.3f, commit),
                "Opções: curto e lento cancela");
        check(!SwipeLogic.shouldFinishDown(-41, -0.8f, commit),
                "Opções: cima nunca confirma a volta");
        check(!SwipeLogic.shouldFinishDown(15, 2f, commit),
                "Opções: flick curtíssimo cancela");

        // v145/v149: inventário de telas — toda tela do
        // MainActivity está registrada e nasce em presentScreen
        // (embrulhada em SwipeBackLayout); só a home é raiz.
        // v148: fichas/favoritos/recordes/mais saíram; v149:
        // Opções e Menu viraram telas próprias (16 telas).
        Set<String> inventory = new HashSet<String>();
        for (String id : SwipeLogic.SCREENS) {
            check(inventory.add(id), "tela duplicada: " + id);
            check(SwipeLogic.canGoBack(false, id)
                            == !SwipeLogic.isRoot(id),
                    "órfã volta, raiz não: " + id);
            check(SwipeLogic.canGoBack(true, id),
                    "com pilha sempre volta: " + id);
        }
        check(SwipeLogic.SCREENS.length == 16,
                "16 telas auditadas (v149)");
        check(SwipeLogic.isRoot("main") && !SwipeLogic.isRoot("sync"),
                "só a home é raiz");
        String main = readMainActivity();
        Set<String> presented = new HashSet<String>();
        Matcher m = Pattern.compile(
                "presentScreen\\([^;]*?,\\s*\"([A-Za-z]+)\"\\)")
                .matcher(main);
        while (m.find()) presented.add(m.group(1));
        // keypad chega via showRingKeypad(screenId).
        check(main.contains("presentScreen(root, screenId)"),
                "teclado em anel passa por presentScreen");
        presented.add("keypad");
        check(presented.equals(inventory),
                "inventário == telas apresentadas: " + presented);
        // v148: nenhuma tela removida volta — nem id no
        // inventário, nem método, nem rótulo de navegação.
        String[] removedIds = {"numberInput", "records", "plans",
                "newPlan", "planDetail", "more", "muscles", "body",
                "heart", "goals", "monthly", "report", "favorites",
                "diary"};
        for (String id : removedIds) {
            check(!inventory.contains(id),
                    "tela removida fora do inventário: " + id);
            check(!presented.contains(id),
                    "tela removida não é apresentada: " + id);
        }
        String[] removedMethods = {"showPlans", "showNewPlan",
                "showPlanDetail", "showFavorites", "showRecords",
                "showMore", "showMuscles", "showBodyCardio",
                "showHeart", "showGoals", "showMonthly",
                "showTextReport", "showDiary", "showGeneratedPlan",
                "showHelp", "showNumberInput", "startVoice"};
        for (String method : removedMethods) {
            check(!main.contains(method),
                    "método removido não volta: " + method);
        }
        String[] removedLabels = {"\"Fichas\"", "\"Favoritos\"",
                "\"Recordes\"", "\"Mais\""};
        for (String label : removedLabels) {
            check(!main.contains(label),
                    "rótulo de navegação removido: " + label);
        }
        // v149: Ajustes de volta ao Menu (diamante), fora de
        // Sincronizar; Opções/Menu só pelos gestos da home e a
        // home não rola mais (sem bloco abaixo da dobra).
        check(main.contains("RoundIconView.GEAR, \"Ajustes\""),
                "Ajustes no diamante do Menu");
        check(!main.contains("button(\"Ajustes\""),
                "sem pílula de Ajustes em Sincronizar");
        check(main.contains("showOptions()")
                        && main.contains("showMenu()"),
                "telas de Opções e Menu existem");
        check(main.contains("public void onSwipeUp()")
                        && main.contains("public void onSwipeLeft()"),
                "gestos da home ligados: cima e esquerda");
        check(!main.contains("onSwipeRight"),
                "direita na home é sair do app, sem gesto nosso");
        // v150: Opções volta p/ home arrastando p/ baixo; home
        // mostra só o nome da máquina (cadastro), não o do
        // exercício (que segue em Opções/sessão).
        check(main.contains("public boolean canSwipeDown()")
                        && main.contains("\"options\".equals(currentScreen)"),
                "baixo só em Opções");
        check(main.contains("public void onSwipeDown()")
                        && main.contains("returnToMain()"),
                "baixo em Opções volta p/ a home");
        check(main.contains("machineDisplayName()")
                        && main.contains("registered.exercise"),
                "home lê o nome da máquina do cadastro");
        check(main.contains("setTextIfChanged(exerciseValue, machineName)"),
                "home exibe o nome da máquina");
        check(!main.contains("setTextIfChanged(exerciseValue, exName)"),
                "home não exibe mais o nome do exercício");
        check(!main.contains("presentScreen(scroll(root), \"main\")"),
                "home sem rolagem (Opções/Menu fora dela)");
        check(SwipeLogic.isRoot("main")
                        && !SwipeLogic.canGoBack(false, "main"),
                "home raiz: esquerda abre Menu, não volta");
        // Nenhum caminho mostra tela sem embrulho: setContentView
        // só com wrapped/view já preparada, sem AlertDialog.
        check(!main.contains("new AlertDialog"),
                "sem AlertDialog no relógio");
        check(!Pattern.compile("setContentView\\((?!wrapped\\))")
                        .matcher(main.replace("setContentView(view)",
                                "setContentView(wrapped)")).find(),
                "setContentView só com tela embrulhada");

        // v146/v147: o layout ignora o pedido do ScrollView de não
        // interceptar (causa do "só pega no canto") e usa os
        // limiares curtos iguais em qualquer ponto.
        String layout = null;
        for (String c : new String[]{
                "src/com/alberto/treinocalc/SwipeBackLayout.java",
                "../src/com/alberto/treinocalc/SwipeBackLayout.java"}) {
            File lf = new File(c);
            if (lf.isFile()) {
                layout = new String(Files.readAllBytes(lf.toPath()),
                        StandardCharsets.UTF_8);
                break;
            }
        }
        check(layout != null, "SwipeBackLayout.java encontrado");
        check(layout.contains("requestDisallowInterceptTouchEvent"),
                "layout ignora disallow-intercept dos filhos");
        check(layout.contains("directionSlopPx = 10 * density"),
                "trava de direção de 10 dp");
        check(layout.contains("commitPx = 40 * density"),
                "confirmação com 40 dp");
        check(!layout.contains("edgePx"),
                "sem faixa de borda: qualquer ponto vale");
        // v147: indicador "›" na borda direita, conteúdo segue
        // o dedo p/ esquerda, saída animada p/ esquerda.
        check(layout.contains("\u203a") || layout.contains("›"),
                "indicador › na borda direita");
        check(layout.contains("Math.min(0, ev.getX() - downX)"),
                "arrasto só p/ esquerda (dx negativo)");
        check(layout.contains("translationX(-getWidth()"),
                "animação de saída p/ esquerda");
        // v150: modo baixo em Opções, conteúdo segue o dedo
        // p/ baixo e sai animado p/ baixo.
        check(layout.contains("MODE_DOWN")
                        && layout.contains("shouldCommitDown")
                        && layout.contains("shouldFinishDown"),
                "layout com gesto p/ baixo em Opções");
        check(layout.contains("Math.max(0, ev.getY() - downY)"),
                "arrasto p/ baixo segue o dedo");
        check(layout.contains("translationY(getHeight()"),
                "animação de saída p/ baixo");

        System.out.println("SwipeLogicTest OK (" + count
                + " verificações)");
    }
}
