import com.alberto.treinocalc.NavStack;

/** Testes da pilha de navegação (v123), JVM desktop. */
public class NavStackTest {
    private static int count = 0;

    private static void check(boolean cond, String label) {
        count++;
        if (!cond) throw new AssertionError(label);
    }

    private static void eq(Object expected, Object actual, String label) {
        count++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(label + ": esperado " + expected
                    + ", veio " + actual);
        }
    }

    public static void main(String[] args) {
        NavStack nav = new NavStack();
        check(!nav.canGoBack(), "raiz não volta");
        check(nav.pop() == null, "pop na raiz é null");
        check(nav.peek() == null, "peek na raiz é null");

        // main -> more -> settings: voltar desempilha um por vez.
        nav.push("main", 120);
        nav.push("more", 340);
        check(nav.canGoBack(), "com pilha pode voltar");
        eq("more", nav.peek().screenId, "topo é more");
        eq(340, nav.peek().scrollY, "rolagem de more guardada");
        eq("more", nav.pop().screenId, "volta para more");
        eq("main", nav.peek().screenId, "depois main");
        eq(120, nav.pop().scrollY, "rolagem da main preservada");
        check(!nav.canGoBack(), "voltou à raiz");

        // popTo(main) limpa tudo acima e devolve a main.
        nav.push("main", 55);
        nav.push("exercisePicker", 0);
        nav.push("exerciseCustom", 0);
        check(nav.contains("main"), "contém main");
        check(!nav.contains("sync"), "não contém sync");
        NavStack.Entry root = nav.popTo("main");
        check(root != null && root.scrollY == 55, "popTo devolve main c/ rolagem");
        eq(0, nav.size(), "pilha vazia após popTo(main)");
        check(nav.popTo("main") == null, "popTo ausente é null");

        // Hierarquia de fichas: main -> plans -> planDetail.
        nav.push("main", 0);
        nav.push("plans", 200);
        eq("[main, plans]", nav.ids().toString(), "ids base->topo");
        nav.clear();
        eq(0, nav.size(), "clear esvazia");

        System.out.println("NavStackTest: " + count + " verificações OK");
    }
}
