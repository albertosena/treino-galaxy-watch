import com.alberto.treinocalc.Advanced;
import com.alberto.treinocalc.ExportData;
import com.alberto.treinocalc.Features;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Testes desktop (JVM) da camada pura Advanced (roadmap v41-v100).
 * Rodar: javac -d /tmp/tc-test src/com/alberto/treinocalc/ExportData.java
 *        src/com/alberto/treinocalc/Stats.java
 *        src/com/alberto/treinocalc/Features.java
 *        src/com/alberto/treinocalc/Advanced.java tests/AdvancedTest.java
 *        && java -cp /tmp/tc-test AdvancedTest
 */
public class AdvancedTest {

    private static int count = 0;

    private static void check(boolean cond, String msg) {
        count++;
        if (!cond) throw new AssertionError("FALHOU: " + msg);
    }

    private static void eq(Object expected, Object actual, String msg) {
        count++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado <" + expected + "> obtido <" + actual + ">");
        }
    }

    private static void eqDouble(double expected, double actual, String msg) {
        count++;
        if (Math.abs(expected - actual) > 1e-9) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado <" + expected + "> obtido <" + actual + ">");
        }
    }

    private static void near(double expected, double actual, double tol, String msg) {
        count++;
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError("FALHOU: " + msg
                    + " — esperado ~<" + expected + "> obtido <" + actual + ">");
        }
    }

    private static ExportData.Entry entry(String date, String time, int machine,
                                          String exercise, double weight, int reps) {
        return new ExportData.Entry(date, time, machine, weight, reps,
                weight * reps, exercise);
    }

    private static ExportData.Entry entryFull(String date, String time, int machine,
                                              String exercise, double weight, int reps,
                                              double rpe, String muscle,
                                              int hrAvg, int hrMax) {
        return new ExportData.Entry(date, time, machine, weight, reps,
                weight * reps, exercise, rpe, "", muscle, hrAvg, hrMax);
    }

    /** Histórico base: supino evoluindo seg/qua, leg press, remada. */
    private static List<ExportData.Entry> history() {
        List<ExportData.Entry> list = new ArrayList<ExportData.Entry>();
        list.add(entryFull("2026-11-02", "18:00", 1, "Supino", 50, 10, 8, "Peito", 120, 140));
        list.add(entryFull("2026-11-04", "18:05", 1, "Supino", 52.5, 10, 8, "Peito", 122, 142));
        list.add(entryFull("2026-11-09", "18:00", 1, "Supino", 55, 10, 8.5, "Peito", 125, 145));
        list.add(entryFull("2026-11-11", "18:10", 1, "Supino", 57.5, 10, 8.5, "Peito", 126, 146));
        list.add(entryFull("2026-11-16", "18:00", 1, "Supino", 60, 10, 9, "Peito", 128, 148));
        list.add(entry("2026-11-16", "18:20", 3, "Leg press", 120, 10));
        list.add(entry("2026-11-18", "18:00", 2, "Remada", 60, 10));
        list.add(entry("2026-12-14", "18:00", 1, "Supino", 62.5, 10));
        list.add(entry("2026-12-14", "18:15", 3, "Leg press", 130, 10));
        list.add(entry("2026-12-16", "18:00", 2, "Remada", 65, 10));
        return list;
    }

    public static void main(String[] args) {
        testEmptyHistory();
        testFavoritesRecents();
        testRestAndProgression();
        testPlateauPeriodization();
        testOneRmMuscleForecastFatigue();
        testReportAndTrainer();
        testHrZonesCaloriesBody();
        testIntegrityCsv();
        testAchievementsChallengesCompare();
        testRetrospectiveProjectionReminderGhost();
        testPlanGeneration();
        testI18n();
        System.out.println(count + " verificações — OK");
    }

    private static void testEmptyHistory() {
        List<ExportData.Entry> empty = new ArrayList<ExportData.Entry>();
        LocalDate today = LocalDate.of(2026, 12, 16);
        check(Advanced.favorites(empty, 5).isEmpty(), "favoritos vazio");
        check(Advanced.favorites(null, 5).isEmpty(), "favoritos null");
        check(Advanced.recents(empty, 5).isEmpty(), "recentes vazio");
        check(!Advanced.progression(empty, 1, "Supino", null).found,
                "progressão sem histórico");
        check(!Advanced.detectPlateau(empty, "Supino", 4).plateau,
                "platô sem histórico");
        check(Advanced.plateaus(empty).isEmpty(), "platôs vazio");
        check(!Advanced.oneRmTrend(empty, "Supino").found, "1RM sem histórico");
        eq(9, Advanced.muscleVolumeAlerts(empty, today, 7, 4, 20).size(),
                "alertas incluem grupos zerados");
        check(!Advanced.recordForecast(empty, "Supino").found, "meta sem histórico");
        eqDouble(0, Advanced.fatigue(empty, today).score, "fadiga vazia = 0");
        check(Advanced.evolutionReport(empty, today.minusDays(29), today)
                .contains("Sem treinos"), "relatório vazio");
        check(Advanced.trainerAnswer(empty, "recorde?", today)
                .contains("Ainda não há"), "treinador sem histórico");
        check(Advanced.integrityCheck(empty).ok(), "integridade vazia ok");
        check(Advanced.importCsv("").entries.isEmpty(), "csv vazio");
        check(!Advanced.achievements(empty, today).get(0).unlocked,
                "conquista bloqueada sem histórico");
        eq(3, Advanced.weeklyChallenges(empty, today).size(), "desafios semanais");
        eq(3, Advanced.monthlyChallenges(empty, today).size(), "desafios mensais");
        check(Advanced.yearlyRetrospective(empty, 2026).contains("Sem treinos"),
                "retrospectiva vazia");
        check(!Advanced.projectGoal(empty, "Supino", 100, today).found,
                "projeção sem histórico");
        check(!Advanced.smartReminder(empty).found, "lembrete sem histórico");
        check(!Advanced.ghostMode(empty, today).found, "fantasma sem histórico");
        eq(3, Advanced.generatePlan(empty, Advanced.Goal.HIPERTROFIA, 3).size(),
                "ficha gerada sem histórico usa padrão");
        check(Advanced.bodyWeightTrend(null, 3).text.contains("Sem medidas"),
                "peso corporal sem medidas");
    }

    private static void testFavoritesRecents() {
        List<ExportData.Entry> h = history();
        List<Advanced.Favorite> favs = Advanced.favorites(h, 0);
        eq("Supino", favs.get(0).exercise, "favorito é o supino");
        eq(6, favs.get(0).sets, "favorito séries");
        eq(6, favs.get(0).days, "favorito dias");
        eqDouble(62.5, favs.get(0).maxWeight, "favorito recorde");
        eq("2026-12-14", favs.get(0).lastDate, "favorito último dia");
        eq(2, Advanced.favorites(h, 2).size(), "favoritos com limite");
        List<Advanced.Favorite> recents = Advanced.recents(h, 0);
        eq("Remada", recents.get(0).exercise, "recente é a remada (16/12)");
        eq("2026-12-16", recents.get(0).lastDate, "recente data");
    }

    private static void testRestAndProgression() {
        eq(Advanced.Goal.FORCA, Advanced.parseGoal("força"), "parseGoal força");
        eq(Advanced.Goal.FORCA, Advanced.parseGoal("strength"), "parseGoal strength");
        eq(Advanced.Goal.RESISTENCIA, Advanced.parseGoal("resistência"),
                "parseGoal resistência");
        eq(Advanced.Goal.EMAGRECIMENTO, Advanced.parseGoal("perder peso"),
                "parseGoal emagrecimento");
        eq(Advanced.Goal.HIPERTROFIA, Advanced.parseGoal(null), "parseGoal null");
        eq(180, Advanced.restForGoal(Advanced.Goal.FORCA), "descanso força");
        eq(90, Advanced.restForGoal(Advanced.Goal.HIPERTROFIA), "descanso hipertrofia");
        eq(45, Advanced.restForGoal(Advanced.Goal.RESISTENCIA), "descanso resistência");

        // Hipertrofia 90 + composto 30 + RPE 9 (+60) = 180.
        eq(180, Advanced.adaptiveRest(history(), "Supino", 9,
                Advanced.Goal.HIPERTROFIA).seconds, "descanso adaptativo composto+RPE");
        // Isolado, RPE baixo: 90 - 15 = 75.
        eq(75, Advanced.adaptiveRest(history(), "Rosca direta", 6,
                Advanced.Goal.HIPERTROFIA).seconds, "descanso adaptativo leve");
        check(Advanced.adaptiveRest(history(), "Supino", 0,
                Advanced.Goal.FORCA).seconds >= 180,
                "descanso usa RPE do histórico");

        Advanced.ProgressionRule rule = new Advanced.ProgressionRule(5, 8, 12);
        List<ExportData.Entry> top = Arrays.asList(
                entry("2026-12-14", "18:00", 1, "Supino", 60, 12));
        Advanced.Progression up = Advanced.progression(top, 1, "Supino", rule);
        eq("subir", up.action, "progressão sobe no topo da faixa");
        eqDouble(65, up.weight, "progressão usa step configurado (5 kg)");
        eq(8, up.reps, "progressão volta ao mínimo da faixa");

        List<ExportData.Entry> mid = Arrays.asList(
                entry("2026-12-14", "18:00", 1, "Supino", 60, 9));
        Advanced.Progression plus = Advanced.progression(mid, 1, "Supino", rule);
        eq("+1 rep", plus.action, "progressão +1 rep");
        eq(10, plus.reps, "progressão reps+1");

        List<ExportData.Entry> maxed = Arrays.asList(
                entryFull("2026-12-14", "18:00", 1, "Supino", 60, 6, 10, "Peito", 0, 0));
        Advanced.Progression down = Advanced.progression(maxed, 1, "Supino", rule);
        eq("reduzir", down.action, "progressão reduz com RPE 10 abaixo da faixa");
        eqDouble(55, down.weight, "redução de 10% arredondada ao step");

        check(!Advanced.progression(top, 1, "Crucifixo", rule).found,
                "progressão não herda peso de outro exercício");

        Advanced.ProgressionRule strength =
                Advanced.ProgressionRule.forGoal(Advanced.Goal.FORCA);
        eq(3, strength.repMin, "regra força repMin");
        eq(6, strength.repMax, "regra força repMax");
    }

    private static void testPlateauPeriodization() {
        List<ExportData.Entry> stuck = Arrays.asList(
                entry("2026-11-02", "18:00", 1, "Supino", 60, 10),
                entry("2026-11-09", "18:00", 1, "Supino", 62.5, 10),
                entry("2026-11-16", "18:00", 1, "Supino", 62.5, 9),
                entry("2026-11-23", "18:00", 1, "Supino", 60, 10),
                entry("2026-11-30", "18:00", 1, "Supino", 62.5, 10));
        Advanced.Plateau p = Advanced.detectPlateau(stuck, "supino", 4);
        check(p.plateau, "platô detectado");
        eq(5, p.sessions, "platô sessões");
        check(p.text.contains("Platô"), "platô texto");
        eq(1, Advanced.plateaus(stuck).size(), "lista de platôs");
        check(!Advanced.detectPlateau(history(), "Supino", 4).plateau,
                "sem platô quando evolui");
        check(Advanced.detectPlateau(stuck.subList(0, 2), "Supino", 4).text
                .contains("só 2 sessões"), "platô exige sessões mínimas");

        eq("carga", Advanced.periodization(0).phase, "semana 0 carga");
        eq("carga", Advanced.periodization(1).phase, "semana 1 carga");
        eq("choque", Advanced.periodization(2).phase, "semana 2 choque");
        eq("deload", Advanced.periodization(3).phase, "semana 3 deload");
        eq(60, Advanced.periodization(3).loadPercent, "deload 60%");
        eq("carga", Advanced.periodization(4).phase, "ciclo repete");
        eq("deload", Advanced.periodization(-1).phase, "índice negativo normaliza");
        eq("choque", Advanced.periodizationFrom(LocalDate.of(2026, 11, 2),
                LocalDate.of(2026, 11, 16)).phase, "periodização por datas");
    }

    private static void testOneRmMuscleForecastFatigue() {
        eqDouble(80, Advanced.estimate1Rm(80, 1), "1RM com 1 rep");
        near(80, Advanced.estimate1Rm(60, 10), 0.01, "1RM Epley 60x10");
        eqDouble(0, Advanced.estimate1Rm(0, 10), "1RM peso zero");

        Advanced.OneRmTrend trend = Advanced.oneRmTrend(history(), "Supino");
        check(trend.found, "tendência 1RM encontrada");
        eq(6, trend.sessions, "tendência sessões");
        check(trend.slopeKgPerWeek > 0, "tendência positiva");
        check(trend.confidence > 0 && trend.confidence <= 0.95,
                "confiança entre 0 e 0,95");
        check(trend.text.contains("1RM estimado"), "tendência texto");

        LocalDate ref = LocalDate.of(2026, 12, 16);
        List<ExportData.Entry> alertEntries = Arrays.asList(
                entry("2026-12-14", "18:00", 1, "Supino", 60, 10),
                entry("2026-12-15", "18:00", 1, "Supino", 60, 10),
                entry("2026-12-16", "18:00", 1, "Crucifixo", 20, 10),
                entry("2026-12-16", "18:20", 2, "Remada", 60, 10),
                entry("2026-12-16", "18:40", 2, "Puxada", 50, 10));
        List<Advanced.MuscleAlert> alerts =
                Advanced.muscleVolumeAlerts(alertEntries, ref, 7, 2, 2);
        boolean sawHigh = false;
        boolean sawLow = false;
        for (Advanced.MuscleAlert a : alerts) {
            if ("alto".equals(a.level)) sawHigh = true;
            if ("baixo".equals(a.level)) sawLow = true;
        }
        check(sawHigh, "alerta de volume alto");
        check(sawLow, "alerta de volume baixo (grupo zerado)");

        Advanced.RecordForecast forecast =
                Advanced.recordForecast(history(), "Supino");
        check(forecast.found, "previsão encontrada");
        eqDouble(62.5, forecast.currentBest, "previsão recorde atual");
        eqDouble(65, forecast.suggestedGoal, "meta é próximo múltiplo de 2,5");
        check(forecast.estimatedWeeks > 0, "previsão estima semanas");

        List<ExportData.Entry> hardWeek = Arrays.asList(
                entryFull("2026-12-15", "18:00", 1, "Supino", 60, 10, 9.5, "Peito", 150, 170),
                entryFull("2026-12-16", "18:00", 3, "Leg press", 120, 10, 9.5, "Pernas", 155, 175));
        Advanced.Fatigue fatigue = Advanced.fatigue(hardWeek, ref);
        check(fatigue.score > 45, "fadiga relevante em semana dura: " + fatigue.score);
        eqDouble(9.5, fatigue.avgRpe, "fadiga RPE médio");
        eq(153, fatigue.avgHr, "fadiga FC média arredondada");
        check(fatigue.text.contains("Fadiga"), "fadiga texto");
    }

    private static void testReportAndTrainer() {
        LocalDate today = LocalDate.of(2026, 12, 16);
        String report = Advanced.evolutionReport(history(),
                LocalDate.of(2026, 12, 1), today);
        check(report.contains("Evolução de 01/12/2026"), "relatório título");
        check(report.contains("Dias de treino: 2"), "relatório dias");
        check(report.contains("Grupo com maior volume"), "relatório grupo");

        List<ExportData.Entry> h = history();
        check(Advanced.trainerAnswer(h, "qual meu recorde no supino?", today)
                .contains("Recorde de Supino"), "Q&A recorde com exercício");
        check(Advanced.trainerAnswer(h, "estou em platô?", today)
                .contains("platô"), "Q&A platô");
        check(Advanced.trainerAnswer(h, "como foi minha semana?", today)
                .contains("Nesta semana"), "Q&A semana");
        check(Advanced.trainerAnswer(h, "qual meu volume total?", today)
                .contains("Volume total"), "Q&A volume");
        check(Advanced.trainerAnswer(h, "o que treinar hoje? próximo treino", today)
                .contains("Sugestão"), "Q&A próximo treino");
        check(Advanced.trainerAnswer(h, "volume por grupo muscular", today)
                .contains("grupo muscular"), "Q&A grupo muscular");
        check(Advanced.trainerAnswer(h, "quanto descanso?", today)
                .contains("Descanse"), "Q&A descanso");
        check(Advanced.trainerAnswer(h, "estou cansado, fadiga?", today)
                .contains("Fadiga"), "Q&A fadiga");
        check(Advanced.trainerAnswer(h, "qual minha meta no supino?", today)
                .contains("Meta sugerida"), "Q&A meta");
        check(Advanced.trainerAnswer(h, "quantas calorias gasto?", today)
                .contains("kcal"), "Q&A calorias");
        check(Advanced.trainerAnswer(h, "qual meu exercício favorito?", today)
                .contains("mais treinados"), "Q&A favorito");
        check(Advanced.trainerAnswer(h, "qual minha frequência?", today)
                .contains("dia(s)"), "Q&A frequência");
        check(Advanced.trainerAnswer(h, "me conta uma piada", today)
                .contains("Posso responder"), "Q&A desconhecida lista tópicos");
    }

    private static void testHrZonesCaloriesBody() {
        List<Advanced.HrZoneDef> zones = Advanced.hrZonesCustom(200, null);
        eq(5, zones.size(), "5 zonas padrão");
        eq(100, zones.get(0).minBpm, "zona 1 começa em 50% de 200");
        eq(200, zones.get(4).maxBpm, "zona 5 termina na FC máxima");
        eq("Repouso/leve", Advanced.hrZoneCustom(90, zones), "abaixo da zona 1");
        eq("Zona 2 moderada", Advanced.hrZoneCustom(130, zones), "zona 2");
        eq("Zona 5 máxima", Advanced.hrZoneCustom(210, zones), "acima da máxima");
        eq("Sem leitura", Advanced.hrZoneCustom(0, zones), "sem FC");
        List<Advanced.HrZoneDef> custom =
                Advanced.hrZonesCustom(180, new int[]{60, 75, 90});
        eq(2, custom.size(), "zonas personalizadas");
        eq(108, custom.get(0).minBpm, "zona personalizada 60% de 180");
        eq(5, Advanced.hrZonesCustom(0, new int[]{90, 50}).size(),
                "percentuais inválidos caem no padrão");

        java.util.LinkedHashMap<String, Integer> tiz = Advanced.timeInZones(
                new int[]{90, 110, 130, 130, 190}, 60, zones);
        eq(60, tiz.get("Repouso/leve"), "tempo em repouso");
        eq(120, tiz.get("Zona 2 moderada"), "tempo na zona 2");
        eq(60, tiz.get("Zona 5 máxima"), "tempo na zona 5");
        java.util.LinkedHashMap<String, Integer> tizSamples = Advanced.timeInZones(
                Arrays.asList(new Advanced.HrSample(150, 90),
                        new Advanced.HrSample(0, 600)), zones);
        eq(90, tizSamples.get("Zona 3 forte"), "tempo por amostras ignora FC 0");

        double withHr = Advanced.calorieEstimate(60, 140, 80, 30, true);
        check(withHr > 300 && withHr < 900, "calorias Keytel plausíveis: " + withHr);
        check(Advanced.calorieEstimate(60, 0, 80, 30, true) > 0,
                "calorias sem FC usa MET");
        eqDouble(0, Advanced.calorieEstimate(0, 140, 80, 30, true),
                "calorias 0 minutos");
        check(Advanced.calorieEstimate(60, 140, 80, 30, false) > 0,
                "calorias fórmula feminina");
        check(Advanced.calorieEstimateDay(history(),
                LocalDate.of(2026, 11, 2), 60, 80) > 0, "calorias do dia com FC");

        List<Features.BodyEntry> body = Arrays.asList(
                new Features.BodyEntry("2026-11-01", 84, 0, 0),
                new Features.BodyEntry("2026-11-08", 83, 0, 0),
                new Features.BodyEntry("2026-11-15", 82, 0, 0),
                new Features.BodyEntry("2026-11-22", 81, 0, 0),
                new Features.BodyEntry("2026-11-29", 80, 0, 0),
                new Features.BodyEntry("2026-12-06", 0, 0, 0));
        List<Double> avg = Advanced.bodyWeightMovingAverage(body, 3);
        eq(5, avg.size(), "média móvel ignora peso zero");
        eqDouble(83, avg.get(2), "média móvel janela 3");
        eqDouble(81, avg.get(4), "média móvel última");
        Advanced.BodyTrend trend = Advanced.bodyWeightTrend(body, 2);
        check(trend.found, "tendência corporal encontrada");
        eqDouble(80.5, trend.currentAvgKg, "peso médio recente");
        check(trend.deltaKg < 0, "peso caindo");
        check(trend.slopeKgPerWeek < 0, "inclinação negativa");
    }

    private static void testIntegrityCsv() {
        List<ExportData.Entry> messy = new ArrayList<ExportData.Entry>();
        messy.add(entry("2026-12-14", "18:00", 1, "Supino", 60, 10));
        messy.add(entry("2026-12-14", "18:00", 1, "Supino", 60, 10)); // duplicata
        messy.add(new ExportData.Entry("2026-13-40", "25:99", -1, -5, 0,
                999, "X", 12, "", "", 250, 100));
        messy.add(entry("2027-01-01", "10:00", 1, "Supino", 60, 10)); // futuro
        Advanced.Integrity integrity = Advanced.integrityCheck(messy,
                LocalDate.of(2026, 12, 16));
        eq(4, integrity.checked, "integridade checou todas");
        check(!integrity.ok(), "integridade detecta problemas");
        String issues = integrity.issues.toString();
        check(issues.contains("duplicata"), "integridade duplicata");
        check(issues.contains("data inválida"), "integridade data inválida");
        check(issues.contains("data no futuro"), "integridade futuro");
        check(issues.contains("volume"), "integridade volume divergente");
        check(issues.contains("RPE"), "integridade RPE");
        check(issues.contains("FC máxima menor"), "integridade FC");
        check(Advanced.integrityCheck(history()).ok(),
                "histórico limpo passa na integridade");

        String csvPt = "data;hora;maquina;exercicio;peso_kg;repeticoes;rpe\n"
                + "14/12/2026;18:00;1;Supino;62,5;10;8,5\n"
                + "15/12/2026;18:00;3;Leg press;130;10;\n"
                + "linha;quebrada;;;;;\n";
        Advanced.CsvImport imported = Advanced.importCsv(csvPt);
        eq(';', imported.delimiter, "csv detecta ponto e vírgula");
        eq(2, imported.entries.size(), "csv importa linhas válidas");
        eq(1, imported.skippedRows, "csv conta linha inválida");
        eq("2026-12-14", imported.entries.get(0).date, "csv data dd/MM/yyyy");
        eqDouble(62.5, imported.entries.get(0).weight, "csv decimal com vírgula");
        eqDouble(625, imported.entries.get(0).volume, "csv volume calculado");
        eqDouble(8.5, imported.entries.get(0).rpe, "csv rpe");
        check(imported.mappedColumns.containsKey("exercise"), "csv mapeia exercício");

        String csvEn = "date,time,machine,exercise,weight,reps,volume\n"
                + "2026-12-14,18:00,1,\"Supino, inclinado\",60.5,10,605\n";
        Advanced.CsvImport importedEn = Advanced.importCsv(csvEn);
        eq(',', importedEn.delimiter, "csv detecta vírgula");
        eq(1, importedEn.entries.size(), "csv en importa");
        eq("Supino, inclinado", importedEn.entries.get(0).exercise,
                "csv respeita aspas");
        eqDouble(60.5, importedEn.entries.get(0).weight, "csv decimal com ponto");

        Advanced.CsvImport noHeader = Advanced.importCsv("a;b;c\n1;2;3\n");
        check(noHeader.entries.isEmpty(), "csv sem colunas obrigatórias");
        check(!noHeader.warnings.isEmpty(), "csv avisa cabeçalho inválido");
    }

    private static void testAchievementsChallengesCompare() {
        LocalDate today = LocalDate.of(2026, 12, 16);
        List<Advanced.Achievement> medals = Advanced.achievements(history(), today);
        check(medals.size() >= 10, "lista de medalhas");
        check(medals.get(0).unlocked, "primeiro treino desbloqueado");
        boolean club100 = false;
        for (Advanced.Achievement a : medals) {
            if ("peso-100kg".equals(a.id)) club100 = a.unlocked;
            check(a.progress <= a.target, "progresso limitado ao alvo: " + a.id);
        }
        check(club100, "clube dos 100 kg com leg press 130");

        List<Advanced.Challenge> week = Advanced.weeklyChallenges(history(), today);
        eq(3, week.size(), "3 desafios semanais");
        // Semana de 14/12: 3 séries em 2 dias.
        eqDouble(2, week.get(0).current, "desafio dias da semana");
        eqDouble(3, week.get(1).current, "desafio séries da semana");
        check(week.get(2).target > 0, "desafio volume tem alvo");
        List<Advanced.Challenge> month = Advanced.monthlyChallenges(history(), today);
        eqDouble(2, month.get(0).current, "desafio dias do mês");
        for (Advanced.Challenge c : month) {
            check(c.percent >= 0 && c.percent <= 100, "percentual válido");
        }

        Advanced.PeriodComparison months = Advanced.compareMonths(history(),
                YearMonth.of(2026, 12), YearMonth.of(2026, 11));
        eq("2026-12", months.labelA, "comparação rótulo mês A");
        eqDouble(625 + 1300 + 650, months.volumeA, "comparação volume dezembro");
        check(months.volumeB > 0, "comparação volume novembro");
        check(!Double.isNaN(months.volumeChangePercent), "comparação percentual");
        Advanced.PeriodComparison years = Advanced.compareYears(history(), 2026, 2025);
        eq(0, years.setsB, "ano sem treino zerado");
        check(Double.isNaN(years.volumeChangePercent),
                "percentual NaN sem base");
        Advanced.PeriodComparison periods = Advanced.comparePeriods(history(),
                LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4));
        eq(3, periods.setsA, "comparação períodos séries A");
        check(periods.text.contains("kg"), "comparação texto");
    }

    private static void testRetrospectiveProjectionReminderGhost() {
        String retro = Advanced.yearlyRetrospective(history(), 2026);
        check(retro.contains("Retrospectiva de 2026"), "retrospectiva título");
        check(retro.contains("Melhor mês: novembro"), "retrospectiva melhor mês");
        check(retro.contains("Exercício mais treinado: Supino"),
                "retrospectiva exercício");
        check(retro.contains("Maior peso do ano: 130 kg"), "retrospectiva maior peso");

        LocalDate today = LocalDate.of(2026, 12, 16);
        Advanced.GoalProjection projection =
                Advanced.projectGoal(history(), "Supino", 70, today);
        check(projection.found && projection.reachable, "projeção alcançável");
        check(projection.weeksNeeded > 0, "projeção semanas");
        check(projection.projectedDate.isAfter(today), "projeção data futura");
        Advanced.GoalProjection done =
                Advanced.projectGoal(history(), "Supino", 60, today);
        eq(0, done.weeksNeeded, "meta já alcançada");
        List<ExportData.Entry> flat = Arrays.asList(
                entry("2026-11-02", "18:00", 1, "Supino", 60, 10),
                entry("2026-11-09", "18:00", 1, "Supino", 60, 10),
                entry("2026-11-16", "18:00", 1, "Supino", 59, 10));
        check(!Advanced.projectGoal(flat, "Supino", 70, today).reachable,
                "projeção inalcançável sem tendência");

        // Histórico seg/qua às 18h em várias semanas.
        List<ExportData.Entry> routine = new ArrayList<ExportData.Entry>();
        String[] dates = {"2026-11-02", "2026-11-04", "2026-11-09", "2026-11-11",
                "2026-11-16", "2026-11-18", "2026-12-14", "2026-12-16"};
        for (String d : dates) routine.add(entry(d, "18:05", 1, "Supino", 60, 10));
        Advanced.Reminder reminder = Advanced.smartReminder(routine);
        check(reminder.found, "lembrete encontrado");
        eq(Arrays.asList(1, 3), reminder.weekdays, "lembrete seg e qua");
        eq(18, reminder.hour, "lembrete hora típica");
        eq(5, reminder.minute, "lembrete minuto mediano");
        check(reminder.text.contains("segunda-feira"), "lembrete texto");

        List<ExportData.Entry> ghostEntries = Arrays.asList(
                entry("2026-12-09", "18:00", 1, "Supino", 60, 10),
                entry("2026-12-09", "18:15", 3, "Leg press", 100, 10),
                entry("2026-12-16", "18:00", 1, "Supino", 60, 10));
        Advanced.Ghost ghost = Advanced.ghostMode(ghostEntries, today);
        check(ghost.found, "fantasma encontrado");
        eqDouble(1600, ghost.targetVolume, "fantasma volume alvo");
        eq(2, ghost.targetSets, "fantasma séries alvo");
        near(37.5, ghost.percent, 0.01, "fantasma percentual de hoje");
        check(ghost.text.contains("Fantasma"), "fantasma texto");
    }

    private static void testPlanGeneration() {
        List<Features.Plan> generated = Advanced.generatePlan(history(),
                Advanced.Goal.HIPERTROFIA, 3);
        eq(3, generated.size(), "ficha gerada 3 dias");
        boolean usesKnown = false;
        for (Features.Plan plan : generated) {
            check(!plan.items.isEmpty(), "ficha gerada não vazia: " + plan.name);
            for (Features.PlanItem item : plan.items) {
                eq(3, item.targetSets, "hipertrofia 3 séries");
                eq(10, item.targetReps, "hipertrofia 10 reps");
                if ("Supino".equals(item.exercise) && item.machine == 1) {
                    usesKnown = true;
                }
            }
        }
        check(usesKnown, "ficha gerada usa exercício conhecido");
        eq(2, Advanced.generatePlan(history(), Advanced.Goal.FORCA, 1).size(),
                "dias limitado ao mínimo 2");
        eq(6, Advanced.generatePlan(history(), Advanced.Goal.FORCA, 9).size(),
                "dias limitado ao máximo 6");
        eq(4, Advanced.generatePlan(history(), Advanced.Goal.FORCA, 3)
                .get(0).items.get(0).targetSets, "força 4 séries");

        List<Features.Plan> original = Features.defaultPlans();
        List<Features.Plan> kept = Advanced.adjustPlansAfterMissed(original, 3);
        eq(3, kept.get(0).items.get(0).targetSets, "poucos dias mantém séries");
        List<Features.Plan> week = Advanced.adjustPlansAfterMissed(original, 10);
        eq(2, week.get(0).items.get(0).targetSets, "10 dias: -1 série");
        List<Features.Plan> twoWeeks = Advanced.adjustPlansAfterMissed(original, 20);
        eq(2, twoWeeks.get(0).items.get(0).targetSets, "20 dias: 60% das séries");
        eq(8, twoWeeks.get(0).items.get(0).targetReps, "20 dias: -2 reps");
        List<Features.Plan> month = Advanced.adjustPlansAfterMissed(original, 40);
        eq(1, month.get(0).items.get(0).targetSets, "40 dias: 1 série");
        eq(3, original.get(0).items.get(0).targetSets,
                "ajuste não altera a ficha original");
        check(Advanced.missedDaysAdvice(40).contains("retorno gradual"),
                "conselho retorno gradual");
        check(Advanced.adjustPlansAfterMissed(null, 10).isEmpty(),
                "ajuste null vazio");
    }

    private static void testI18n() {
        check(Advanced.stringKeys().size() >= 30, "pelo menos 30 chaves i18n");
        eq("Iniciar", Advanced.label("start_set", "pt"), "i18n pt");
        eq("Iniciar", Advanced.label("start_set", "pt-BR"), "i18n pt-BR");
        eq("Start", Advanced.label("start_set", "en"), "i18n en");
        eq("Start", Advanced.label("start_set", "en-US"), "i18n en-US");
        eq("Iniciar", Advanced.label("start_set", "es"), "i18n es");
        eq("Iniciar", Advanced.label("start_set", "fr"),
                "i18n idioma desconhecido cai para pt");
        eq("Iniciar", Advanced.label("start_set", null), "i18n null cai para pt");
        eq("chave_inexistente", Advanced.label("chave_inexistente", "en"),
                "i18n chave desconhecida retorna a chave");
        eq(Advanced.stringKeys().size(), Advanced.labels("en").size(),
                "tabela completa en");
        eq("Heart rate", Advanced.labels("en").get("heart_rate"),
                "tabela en frequência cardíaca");
        for (String key : Advanced.stringKeys()) {
            check(Advanced.label(key, "pt").length() > 0, "i18n pt preenchido: " + key);
            check(Advanced.label(key, "en").length() > 0, "i18n en preenchido: " + key);
            check(Advanced.label(key, "es").length() > 0, "i18n es preenchido: " + key);
        }
    }
}
