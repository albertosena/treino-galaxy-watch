import com.alberto.treinocalc.SetRest;

/** Testes do descanso apenas entre séries (v130), JVM desktop. */
public class SetRestTest {
    private static int count = 0;

    private static void eq(long expected, long actual, String label) {
        count++;
        if (expected != actual) {
            throw new AssertionError(label + ": esperado " + expected
                    + ", veio " + actual);
        }
    }

    private static void check(boolean cond, String label) {
        count++;
        if (!cond) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        long t0 = 1_000_000L;

        // Normalização/migração do descanso.
        eq(60, SetRest.normalizeRestSeconds(0), "sem escolha vira 60s");
        eq(60, SetRest.normalizeRestSeconds(10), "valor curto antigo vira 60s");
        eq(45, SetRest.normalizeRestSeconds(45), "45s mantido");
        eq(90, SetRest.normalizeRestSeconds(80), "80s aproxima para 90s");
        eq(120, SetRest.normalizeRestSeconds(999), "teto 120s");

        // Série inteira sem cronômetro; check inicia descanso entre séries.
        SetRest r = new SetRest(4, 60);
        eq(SetRest.READY, r.state, "começa fazendo a série");
        eq(0, r.remainingMs(t0), "sem descanso durante a série");
        check(!r.tick(t0 + 999_999), "série não expira sozinha");
        check("Série 1 de 4".equals(r.progressText()), "progresso inicial");
        check(!r.completeSet(t0), "primeira série não completa a meta");
        eq(1, r.completedSets, "uma série salva");
        eq(SetRest.RESTING, r.state, "descanso após a série");
        eq(60_000, r.remainingMs(t0), "descanso de 60s");
        check(Math.abs(r.remainingFraction(t0) - 1f) < 0.001f,
                "anel cheio no início");
        check(Math.abs(r.remainingFraction(t0 + 30_000) - 0.5f) < 0.001f,
                "anel na metade");
        check(!r.tick(t0 + 59_999), "ainda descansando");
        check(r.tick(t0 + 60_000), "fim do descanso avisa uma vez");
        eq(SetRest.READY, r.state, "pronto para a próxima série");
        check(!r.tick(t0 + 61_000), "não avisa de novo");
        check("Série 2 de 4".equals(r.progressText()), "progresso série 2");

        // Check durante descanso não salva outra série.
        check(!r.completeSet(t0 + 70_000), "segunda série salva");
        check(!r.completeSet(t0 + 71_000), "check no descanso ignorado");
        eq(2, r.completedSets, "continua com duas séries");

        // Pular descanso.
        r.skipRest();
        eq(SetRest.READY, r.state, "descanso pulado");

        // Trocar descanso durante a contagem recalcula do toque.
        check(!r.completeSet(t0 + 80_000), "terceira série salva");
        r.setRestSeconds(30, t0 + 100_000);
        eq(30_000, r.remainingMs(t0 + 100_000), "novo descanso de 30s");

        // Desfazer durante descanso volta para a mesma série.
        check(r.undoLastSet(), "desfez última série");
        eq(2, r.completedSets, "voltou para duas séries");
        eq(SetRest.READY, r.state, "desfazer cancela descanso");
        check("Série 3 de 4".equals(r.progressText()), "refaz a série 3");

        // Última série não inicia descanso.
        check(!r.completeSet(t0 + 140_000), "série 3 refeita");
        r.skipRest();
        check(r.completeSet(t0 + 150_000), "série 4 completa a meta");
        eq(SetRest.DONE, r.state, "meta completa");
        eq(0, r.remainingMs(t0 + 150_000), "sem descanso após a última");
        check(r.isComplete(), "completo");

        // Desfazer no resumo permite refazer a última.
        check(r.undoLastSet(), "desfez no resumo");
        eq(SetRest.READY, r.state, "pronto para refazer a última");
        eq(3, r.completedSets, "três séries após desfazer resumo");

        // Meta de uma série: check vai direto ao fim.
        SetRest single = new SetRest(1, 90);
        check(single.completeSet(t0), "uma série completa direto");
        eq(SetRest.DONE, single.state, "sem descanso com meta 1");

        System.out.println(count + " verificações SetRest — OK");
    }
}
