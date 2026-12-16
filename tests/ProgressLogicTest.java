import com.alberto.treinocalc.ExportData;
import com.alberto.treinocalc.ProgressLogic;
import com.alberto.treinocalc.Stats;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Testes desktop (JVM) da lógica pura do Histórico/Progresso (v140):
 * filtro por exercício, período 4S/12S/1A, volume por semana, eixo
 * do gráfico, recorde com delta e sessões recentes.
 * Rodar: javac -encoding UTF-8 -d /tmp/tc-test \
 *   src/com/alberto/treinocalc/ExportData.java \
 *   src/com/alberto/treinocalc/Stats.java \
 *   phone/src/com/alberto/treinocalc/ProgressLogic.java \
 *   tests/ProgressLogicTest.java && java -cp /tmp/tc-test ProgressLogicTest
 */
public class ProgressLogicTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    private static void eq(String expected, String actual, String msg) {
        check(expected.equals(actual),
                msg + " (esperado=" + expected + ", veio=" + actual + ")");
    }

    private static ExportData.Entry e(String date, int machine, double weight,
                                      int reps, String exercise) {
        return new ExportData.Entry(date, "10:00", machine, weight, reps,
                weight * reps, exercise, 0, "", "", 0, 0, 0, 0);
    }

    private static ExportData.Entry eHr(String date, String time, int machine,
                                        double weight, int reps,
                                        String exercise, int hrAvg,
                                        double kcal) {
        return new ExportData.Entry(date, time, machine, weight, reps,
                weight * reps, exercise, 0, "", "", hrAvg, hrAvg + 20,
                kcal, 600);
    }

    public static void main(String[] args) {
        // ---------- filtro / opções ----------
        List<ExportData.Entry> entries = new ArrayList<ExportData.Entry>();
        entries.add(e("2026-12-01", 25, 50, 8, "Pulldown"));
        entries.add(e("2026-12-01", 25, 50, 8, "Pulldown"));
        entries.add(e("2026-12-08", 25, 60, 8, "Pulldown"));
        entries.add(e("2026-12-16", 1, 18.5, 15, "Abdômen"));
        entries.add(e("2026-12-16", 25, 60, 8, "Pulldown"));
        entries.add(e("2026-12-16", 7, 40, 10, ""));

        List<ProgressLogic.Option> opts = ProgressLogic.options(entries);
        check(opts.size() == 4, "Todos + 3 exercícios");
        eq("", opts.get(0).key, "primeiro é Todos");
        eq("Todos", opts.get(0).label, "rótulo Todos");
        check(opts.get(0).sets == 6, "Todos conta tudo");
        eq("Pulldown", opts.get(1).label, "mais treinado primeiro");
        check(opts.get(1).sets == 4 && opts.get(1).machine == 25,
                "Pulldown 4 séries máquina 25");
        eq(ProgressLogic.entryKey(entries.get(0)),
                ProgressLogic.defaultKey(entries), "padrão = mais treinado");
        eq("", ProgressLogic.defaultKey(new ArrayList<ExportData.Entry>()),
                "sem séries, padrão Todos");
        check(ProgressLogic.options(null).size() == 1, "null só Todos");

        check(ProgressLogic.filter(entries, "").size() == 6, "filtro Todos");
        check(ProgressLogic.filter(entries,
                ProgressLogic.defaultKey(entries)).size() == 4,
                "filtro Pulldown");
        check(ProgressLogic.filter(entries, "maquina:7").size() == 1,
                "filtro sem nome por máquina");
        eq("Máquina 7", ProgressLogic.entryLabel(entries.get(5)),
                "rótulo sem nome");

        // desempate do padrão: mais recente vence
        List<ExportData.Entry> tie = new ArrayList<ExportData.Entry>();
        tie.add(e("2026-12-01", 1, 10, 10, "A"));
        tie.add(e("2026-12-16", 2, 10, 10, "B"));
        eq("B", ProgressLogic.options(tie).get(1).label,
                "empate vai para o mais recente");

        // ---------- período ----------
        check(ProgressLogic.periodWeeks(4) == 4, "4S");
        check(ProgressLogic.periodWeeks(12) == 12, "12S");
        check(ProgressLogic.periodWeeks(52) == 52, "1A");
        check(ProgressLogic.periodWeeks(8) == 4, "inválido cai em 4");
        eq("4S", ProgressLogic.periodLabel(4), "rótulo 4S");
        eq("12S", ProgressLogic.periodLabel(12), "rótulo 12S");
        eq("1A", ProgressLogic.periodLabel(52), "rótulo 1A");

        // quarta 16/12/2026; semana começa seg 14/12
        LocalDate today = LocalDate.of(2026, 12, 16);
        check(Stats.weekStart(today).equals(LocalDate.of(2026, 12, 14)),
                "semana seg 14/12");
        List<ExportData.Entry> pull = ProgressLogic.filter(entries,
                ProgressLogic.defaultKey(entries));
        double[] v4 = ProgressLogic.weeklyVolumes(pull, 4, today);
        check(v4.length == 4, "4 semanas");
        check(v4[0] == 0, "S1 vazia");
        // 01/12 (ter) semana de 30/11 = 2 semanas atrás: 2×400
        check(Math.abs(v4[1] - 800) < 1e-9, "S2 volume 800, veio " + v4[1]);
        // 08/12 semana de 07/12: 480
        check(Math.abs(v4[2] - 480) < 1e-9, "S3 volume 480");
        // semana atual: 480
        check(Math.abs(v4[3] - 480) < 1e-9, "S4 volume 480");
        double[] v52 = ProgressLogic.weeklyVolumes(pull, 52, today);
        check(v52.length == 52, "1 ano = 52 semanas");
        check(Math.abs(v52[51] - 480) < 1e-9, "última semana do ano");
        check(ProgressLogic.weeklyVolumes(null, 12, today).length == 12,
                "null seguro");
        List<String> labels = ProgressLogic.weekLabels(4);
        eq("S1", labels.get(0), "rótulo S1");
        eq("S4", labels.get(3), "rótulo S4");
        check(ProgressLogic.labelStep(4) == 1, "4S rotula tudo");
        check(ProgressLogic.labelStep(12) == 2, "12S rotula metade");
        check(ProgressLogic.labelStep(52) == 13, "1A rotula trimestres");

        // ---------- eixo Y ----------
        check(ProgressLogic.axisMax(0) == 1000, "eixo vazio 1000");
        check(ProgressLogic.axisMax(795) == 1000, "795 -> 1000");
        check(ProgressLogic.axisMax(1000) == 1000, "1000 -> 1000");
        check(ProgressLogic.axisMax(4280) == 5000, "4280 -> 5000");
        check(ProgressLogic.axisMax(8000) == 10000, "8000 -> 10000");
        check(ProgressLogic.axisMax(2100) == 2500, "2100 -> 2500");
        eq("0", ProgressLogic.axisLabel(0), "eixo 0");
        eq("500", ProgressLogic.axisLabel(500), "eixo 500");
        eq("2k", ProgressLogic.axisLabel(2000), "eixo 2k do mockup");
        eq("8k", ProgressLogic.axisLabel(8000), "eixo 8k do mockup");
        eq("2,5k", ProgressLogic.axisLabel(2500), "eixo 2,5k");

        // ---------- recorde + delta ----------
        ProgressLogic.Record rec = ProgressLogic.record(pull);
        check(rec != null && rec.entry.weight == 60, "recorde 60 kg");
        eq("2026-12-08", rec.entry.date, "recorde na 1ª vez que atingiu");
        check(Math.abs(rec.delta - 10) < 1e-9, "delta +10 kg do mockup");
        List<ExportData.Entry> one = new ArrayList<ExportData.Entry>();
        one.add(e("2026-12-16", 25, 60, 8, "Pulldown"));
        check(ProgressLogic.record(one).delta == 0, "1º recorde sem delta");
        check(ProgressLogic.record(new ArrayList<ExportData.Entry>()) == null,
                "sem séries, sem recorde");

        // ---------- sessões recentes ----------
        List<ExportData.Entry> sess = new ArrayList<ExportData.Entry>();
        sess.add(eHr("2026-05-12", "10:00", 25, 60, 8, "Pulldown", 140, 78));
        sess.add(eHr("2026-05-12", "10:10", 25, 60, 8, "Pulldown", 144, 78));
        sess.add(eHr("2026-05-12", "10:20", 25, 60, 8, "Pulldown", 142, 78));
        sess.add(eHr("2026-05-12", "10:30", 25, 60, 8, "Pulldown", 142, 78));
        sess.add(e("2026-05-05", 25, 55, 8, "Pulldown"));
        sess.add(e("2026-12-16", 1, 18.5, 15, "Abdômen"));
        List<ProgressLogic.Session> recent =
                ProgressLogic.recentSessions(sess, 3);
        check(recent.size() == 3, "3 sessões");
        eq("2026-12-16", recent.get(0).date, "mais recente primeiro");
        eq("Abdômen · 1 × 15", recent.get(0).detailLine(),
                "linha da sessão Abdômen");
        eq("Pulldown · 4 × 8", recent.get(1).detailLine(),
                "linha do mockup 4 × 8");
        check(Math.abs(recent.get(1).kcal - 312) < 1e-9,
                "312 kcal do mockup");
        check(recent.get(1).hrAvg == 142, "142 bpm do mockup");
        check(recent.get(1).machine == 25, "máquina da sessão");
        check(ProgressLogic.recentSessions(sess, 2).size() == 2, "limite");
        check(ProgressLogic.recentSessions(null, 3).isEmpty(), "null vazio");
        eq("12 mai 2026", ProgressLogic.sessionDateLabel("2026-05-12"),
                "data do mockup");
        eq("16 dez 2026", ProgressLogic.sessionDateLabel("2026-12-16"),
                "data dez");

        System.out.println("ProgressLogicTest OK (" + count + " verificações)");
    }
}
