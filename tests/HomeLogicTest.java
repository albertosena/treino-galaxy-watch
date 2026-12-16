import com.alberto.treinocalc.ExportData;
import com.alberto.treinocalc.Features;
import com.alberto.treinocalc.HomeLogic;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Testes desktop (JVM) da lógica pura da Home do celular (v138):
 * saudação por hora, milhares pt-BR, faixa/barras da semana, estado
 * da pílula de sincronização e último treino.
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/ExportData.java \
 *   src/com/alberto/treinocalc/Features.java \
 *   phone/src/com/alberto/treinocalc/HomeLogic.java \
 *   tests/HomeLogicTest.java && java -cp /tmp/tc-test HomeLogicTest
 */
public class HomeLogicTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    private static void eq(String expected, String actual, String msg) {
        check(expected.equals(actual),
                msg + " (esperado=" + expected + ", veio=" + actual + ")");
    }

    public static void main(String[] args) {
        // saudação por hora (fronteiras 12h e 18h)
        eq("Bom dia", HomeLogic.greeting(0), "0h bom dia");
        eq("Bom dia", HomeLogic.greeting(5), "5h bom dia");
        eq("Bom dia", HomeLogic.greeting(11), "11h bom dia");
        eq("Boa tarde", HomeLogic.greeting(12), "12h boa tarde");
        eq("Boa tarde", HomeLogic.greeting(16), "16h boa tarde");
        eq("Boa tarde", HomeLogic.greeting(17), "17h boa tarde");
        eq("Boa noite", HomeLogic.greeting(18), "18h boa noite");
        eq("Boa noite", HomeLogic.greeting(23), "23h boa noite");

        // milhares pt-BR
        eq("0", HomeLogic.formatThousands(0), "0");
        eq("795", HomeLogic.formatThousands(795), "795 sem ponto");
        eq("4.280", HomeLogic.formatThousands(4280), "4.280 do mockup");
        eq("12.345.678", HomeLogic.formatThousands(12345678), "milhões");
        eq("-1.234", HomeLogic.formatThousands(-1234), "negativo");

        // faixa da semana
        eq("14 \u2014 20 dez", HomeLogic.weekRangeLabel(
                LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20)),
                "mesmo mês");
        eq("12 \u2014 18 mai", HomeLogic.weekRangeLabel(
                LocalDate.of(2026, 5, 12), LocalDate.of(2026, 5, 18)),
                "mockup 12-18 mai");
        eq("28 dez \u2014 3 jan", HomeLogic.weekRangeLabel(
                LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)),
                "virada de mês/ano");
        eq("", HomeLogic.weekRangeLabel(null, null), "nulo");

        // barras da semana
        double[] vol = {0, 2000, 1000, 4280, 0, 3000, 50};
        double[] f = HomeLogic.weekBarFractions(vol);
        check(f.length == 7, "7 barras");
        check(f[0] == HomeLogic.EMPTY_BAR_FRACTION, "seg vazia = toco");
        check(f[4] == HomeLogic.EMPTY_BAR_FRACTION, "sex vazia = toco");
        check(Math.abs(f[3] - 1.0) < 1e-9, "maior dia = 1.0");
        check(Math.abs(f[1] - 2000.0 / 4280.0) < 1e-9, "proporcional");
        check(f[6] == HomeLogic.MIN_BAR_FRACTION, "dia pequeno tem piso");
        double[] empty = HomeLogic.weekBarFractions(new double[7]);
        for (double v : empty) {
            check(v == HomeLogic.EMPTY_BAR_FRACTION, "semana vazia = tocos");
        }
        check(HomeLogic.weekBarFractions(null).length == 7, "null seguro");
        check(HomeLogic.weekDayHasVolume(vol, 1), "ter com volume");
        check(!HomeLogic.weekDayHasVolume(vol, 0), "seg sem volume");
        check(!HomeLogic.weekDayHasVolume(null, 0), "null sem volume");
        check(!HomeLogic.weekDayHasVolume(vol, 9), "índice fora");

        // pílula de sincronização
        check(HomeLogic.syncPillState(true, false, "", true)
                == HomeLogic.PILL_SYNCING, "sincronizando vence tudo");
        check(HomeLogic.syncPillState(false, false, "", true)
                == HomeLogic.PILL_SYNCED, "já sincronizou");
        check(HomeLogic.syncPillState(false, false, "", false)
                == HomeLogic.PILL_NEVER, "nunca sincronizou");
        check(HomeLogic.syncPillState(false, false,
                "Relógio não encontrado por Bluetooth agora. Abra "
                        + "Sincronizar no relógio e toque em Sincronizar.",
                true) == HomeLogic.PILL_NOT_FOUND,
                "falha silenciosa do auto-sync vira estado curto");
        check(HomeLogic.syncPillState(false, true,
                "Bluetooth: falhou na etapa \"conectar\".", true)
                == HomeLogic.PILL_NOT_FOUND, "erro manual vira não encontrado");
        check(HomeLogic.syncPillState(false, false,
                "Sincronizado por Bluetooth \u2713 2 série(s) nova(s).",
                true) == HomeLogic.PILL_SYNCED, "sucesso mantém sincronizado");
        eq("Relógio sincronizado",
                HomeLogic.syncPillLabel(HomeLogic.PILL_SYNCED), "rótulo ok");
        eq("Relógio não encontrado",
                HomeLogic.syncPillLabel(HomeLogic.PILL_NOT_FOUND),
                "rótulo erro curto");
        eq("Sincronizando\u2026",
                HomeLogic.syncPillLabel(HomeLogic.PILL_SYNCING),
                "rótulo sincronizando");

        // último treino: mais recente por data+hora, fora de ordem
        List<ExportData.Entry> entries = new ArrayList<ExportData.Entry>();
        entries.add(new ExportData.Entry("2026-12-16", "10:00", 1, 18.5, 15,
                277.5, "Abdômen"));
        entries.add(new ExportData.Entry("2026-12-14", "09:00", 2, 40, 10,
                400, "Supino"));
        entries.add(new ExportData.Entry("2026-12-16", "11:30", 1, 18.5, 15,
                277.5, "Abdômen"));
        entries.add(new ExportData.Entry("2026-12-16", "11:00", 1, 15, 12,
                180, "Abdômen"));
        ExportData.Entry latest = HomeLogic.latestEntry(entries);
        check(latest != null && latest.machine == 1
                && "11:30".equals(latest.time), "última série por hora");
        check(HomeLogic.latestEntry(null) == null, "null sem último");
        check(HomeLogic.latestEntry(new ArrayList<ExportData.Entry>())
                == null, "vazio sem último");

        Features.LastExercise last = Features.lastExercise(entries, 1, "Abdômen");
        eq("18,5 kg \u00B7 3 \u00D7 15", HomeLogic.lastWorkoutLine(last),
                "linha do mockup: peso modal, séries do dia, reps modais");
        eq("", HomeLogic.lastWorkoutLine(null), "sem histórico, linha vazia");
        eq("", HomeLogic.lastWorkoutLine(
                Features.lastExercise(entries, 99, "")), "máquina sem treino");

        System.out.println("HomeLogicTest OK: " + count + " verificações");
    }
}
