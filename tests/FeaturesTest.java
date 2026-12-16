import com.alberto.treinocalc.ExportData;
import com.alberto.treinocalc.Features;

import java.nio.charset.Charset;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Testes desktop (JVM) da camada pura Features (v6-v15).
 * Rodar: javac -d /tmp/tc-test src/com/alberto/treinocalc/ExportData.java
 *        src/com/alberto/treinocalc/Stats.java
 *        src/com/alberto/treinocalc/Features.java tests/FeaturesTest.java
 *        && java -cp /tmp/tc-test FeaturesTest
 */
public class FeaturesTest {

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

    private static ExportData.Entry entry(String date, String time, int machine,
                                          String exercise, double weight, int reps) {
        return new ExportData.Entry(date, time, machine, weight, reps,
                weight * reps, exercise);
    }

    private static ExportData.Entry entryFull(String date, String time, int machine,
                                              String exercise, double weight, int reps,
                                              double rpe, String technique,
                                              String muscle, int hrAvg, int hrMax) {
        return new ExportData.Entry(date, time, machine, weight, reps,
                weight * reps, exercise, rpe, technique, muscle, hrAvg, hrMax);
    }

    public static void main(String[] args) {
        testMuscles();
        testVolumeByMuscle();
        testSuggestion();
        testPlans();
        testBodyCardio();
        testMonthlyAndFrequency();
        testHr();
        testPdf();
        testJson();
        testBackupFull();
        testMerges();
        testLastExerciseAndCalories();
        System.out.println(count + " verificações — OK");
    }

    // ---------- grupos musculares ----------

    private static void testMuscles() {
        eq(9, Features.MUSCLES.length, "MUSCLES tem 9 grupos");
        eq("Peito", Features.MUSCLES[0], "MUSCLES[0]");
        eq("Outro", Features.MUSCLES[8], "MUSCLES[8]");

        eq("Peito", Features.muscleFor("Supino reto", null), "supino");
        eq("Peito", Features.muscleFor("CRUCIFIXO", null), "crucifixo maiúsculas");
        eq("Peito", Features.muscleFor("Peck deck", null), "peck");
        eq("Costas", Features.muscleFor("Remada curvada", null), "remada");
        eq("Costas", Features.muscleFor("Puxada alta", null), "puxada");
        eq("Costas", Features.muscleFor("Barra fixa", null), "barra fixa");
        eq("Costas", Features.muscleFor("Pulldown", null), "pulldown");
        eq("Pernas", Features.muscleFor("Leg press 45", null), "leg press");
        eq("Pernas", Features.muscleFor("Agachamento livre", null), "agachamento");
        eq("Pernas", Features.muscleFor("Cadeira extensora", null), "cadeira extensora");
        eq("Pernas", Features.muscleFor("Mesa flexora", null), "mesa flexora");
        eq("Pernas", Features.muscleFor("Cadeira abdutora", null), "cadeira");
        eq("Pernas", Features.muscleFor("Stiff", null), "stiff");
        eq("Pernas", Features.muscleFor("Levantamento terra", null), "terra");
        eq("Ombros", Features.muscleFor("Desenvolvimento", null), "desenvolvimento");
        eq("Ombros", Features.muscleFor("Elevação lateral", null), "elevação lateral c/ acento");
        eq("Ombros", Features.muscleFor("elevacao lateral", null), "elevacao lateral s/ acento");
        eq("Ombros", Features.muscleFor("Ombro máquina", null), "ombro");
        eq("Bíceps", Features.muscleFor("Rosca direta", null), "rosca");
        eq("Tríceps", Features.muscleFor("Tríceps na polia", null), "tríceps c/ acento");
        eq("Tríceps", Features.muscleFor("triceps testa", null), "triceps s/ acento");
        eq("Panturrilha", Features.muscleFor("Panturrilha sentado", null), "panturrilha");
        eq("Abdômen", Features.muscleFor("Abdômen infra", null), "abdômen");
        eq("Abdômen", Features.muscleFor("Abdominal supra", null), "abdominal");
        eq("Outro", Features.muscleFor("Exercício misterioso", null), "desconhecido");
        eq("Outro", Features.muscleFor("", null), "vazio");
        eq("Outro", Features.muscleFor(null, null), "null");

        Map<String, String> overrides = new HashMap<String, String>();
        overrides.put("Supino reto", "Ombros");
        overrides.put("minha máquina", "Pernas");
        eq("Ombros", Features.muscleFor("Supino reto", overrides),
                "override exato vence o padrão");
        eq("Pernas", Features.muscleFor("Minha Máquina", overrides),
                "override sem diferenciar maiúsculas");
        eq("Peito", Features.muscleFor("Supino inclinado", overrides),
                "sem override usa o padrão");
    }

    private static void testVolumeByMuscle() {
        List<ExportData.Entry> entries = Arrays.asList(
                entry("2026-12-01", "10:00", 1, "Supino", 60, 10),          // Peito 600
                entryFull("2026-12-01", "10:10", 2, "Qualquer", 50, 10,
                        0, "", "Costas", 0, 0),                              // Costas 500 (salvo)
                entry("2026-12-02", "10:00", 3, "Leg press", 100, 10),       // Pernas 1000
                entry("2026-12-02", "10:10", 1, "Crucifixo", 20, 10));      // Peito +200
        LinkedHashMap<String, Double> byMuscle =
                Features.volumeByMuscle(entries, null);
        eq(Arrays.asList("Pernas", "Peito", "Costas"),
                new ArrayList<String>(byMuscle.keySet()),
                "volumeByMuscle ordenado desc");
        eqDouble(1000, byMuscle.get("Pernas"), "volume Pernas");
        eqDouble(800, byMuscle.get("Peito"), "volume Peito soma exercícios");
        eqDouble(500, byMuscle.get("Costas"), "volume usa grupo salvo");

        Map<String, String> overrides = new HashMap<String, String>();
        overrides.put("Leg press", "Outro");
        LinkedHashMap<String, Double> withOverride =
                Features.volumeByMuscle(entries, overrides);
        eqDouble(1000, withOverride.get("Outro"), "override vale no volume");
        check(Features.volumeByMuscle(null, null).isEmpty(),
                "volumeByMuscle null = vazio");
    }

    // ---------- sugestão ----------

    private static void testSuggestion() {
        // Sem histórico.
        Features.Suggestion none = Features.suggestion(
                new ArrayList<ExportData.Entry>(), 1, "Supino", 10);
        check(!none.found, "sem histórico: found=false");
        check(none.text.contains("Sem histórico"), "sem histórico: texto");

        // Atingiu o alvo -> +2,5 kg (último dia manda, não o dia antigo).
        List<ExportData.Entry> progress = Arrays.asList(
                entry("2026-12-01", "10:00", 1, "Supino", 50, 10),
                entry("2026-12-08", "10:00", 1, "Supino", 60, 10),
                entry("2026-12-08", "10:05", 1, "Supino", 60, 10));
        Features.Suggestion up = Features.suggestion(progress, 1, "Supino", 10);
        check(up.found, "progresso: found");
        eqDouble(62.5, up.weight, "progresso: +2,5 kg");
        eq(10, up.reps, "progresso: volta ao alvo");
        check(up.text.contains("+2,5 kg"), "progresso: texto menciona +2,5 kg");
        check(up.text.contains("60 kg"), "progresso: texto menciona última vez");
        check(up.text.contains("62,5"), "progresso: vírgula decimal no texto");

        // Abaixo do alvo -> mesmo peso, +1 rep.
        List<ExportData.Entry> below = Arrays.asList(
                entry("2026-12-08", "10:00", 1, "Supino", 60, 8));
        Features.Suggestion plusOne = Features.suggestion(below, 1, "Supino", 10);
        eqDouble(60, plusOne.weight, "+1 rep: mesmo peso");
        eq(9, plusOne.reps, "+1 rep: 8 -> 9");
        check(plusOne.text.contains("+1 rep"), "+1 rep: texto");

        // +1 rep não passa do alvo.
        List<ExportData.Entry> almost = Arrays.asList(
                entry("2026-12-08", "10:00", 1, "Supino", 60, 9));
        eq(10, Features.suggestion(almost, 1, "Supino", 10).reps,
                "+1 rep limitado ao alvo");

        // RPE alto -> consolidar, mesmo tendo atingido o alvo.
        List<ExportData.Entry> hard = Arrays.asList(
                entryFull("2026-12-08", "10:00", 1, "Supino", 60, 10,
                        9.5, "", "Peito", 0, 0));
        Features.Suggestion consolidate =
                Features.suggestion(hard, 1, "Supino", 10);
        eqDouble(60, consolidate.weight, "RPE 9,5: mantém peso");
        eq(10, consolidate.reps, "RPE 9,5: mantém reps");
        check(consolidate.text.contains("consolidar"), "RPE 9,5: texto consolidar");
        check(consolidate.text.contains("9,5"), "RPE 9,5: texto com vírgula");

        // v144: peso é do exercício; desconhecido NÃO herda da máquina.
        List<ExportData.Entry> twoExercises = Arrays.asList(
                entry("2026-12-08", "10:00", 1, "Supino", 60, 10),
                entry("2026-12-09", "10:00", 1, "Crucifixo", 20, 10));
        eqDouble(22.5, Features.suggestion(twoExercises, 1, "crucifixo", 10).weight,
                "sugestão filtra pelo exercício");
        check(!Features.suggestion(twoExercises, 1, "Inexistente", 10).found,
                "exercício sem registro não herda peso da máquina");
        eq(1, Features.entriesForExercise(twoExercises, 1,
                "CRUCIFIXO").size(), "entriesForExercise normaliza nome");
        eq(0, Features.entriesForExercise(twoExercises, 1, "").size(),
                "entriesForExercise sem nome não casa nomeados");
        check(!Features.suggestion(twoExercises, 99, "", 10).found,
                "outra máquina sem histórico");

        // Alvo padrão quando <= 0.
        eq(10, Features.suggestion(progress, 1, "Supino", 0).reps,
                "targetReps<=0 usa 10");
    }

    // ---------- fichas ----------

    private static void testPlans() {
        List<Features.Plan> defaults = Features.defaultPlans();
        eq(3, defaults.size(), "3 fichas padrão");
        eq("A", defaults.get(0).name, "ficha A");
        eq(3, defaults.get(0).items.size(), "ficha A tem 3 itens");
        eq("Supino", defaults.get(0).items.get(0).exercise, "A1 Supino");
        eq(1, defaults.get(0).items.get(0).machine, "A1 máquina 1");
        eq("Desenvolvimento", defaults.get(0).items.get(1).exercise, "A2");
        eq(2, defaults.get(0).items.get(1).machine, "A2 máquina 2");
        eq("Tríceps", defaults.get(0).items.get(2).exercise, "A3");
        eq("B", defaults.get(1).name, "ficha B");
        eq("Remada", defaults.get(1).items.get(0).exercise, "B1");
        eq("Puxada", defaults.get(1).items.get(1).exercise, "B2");
        eq("Rosca direta", defaults.get(1).items.get(2).exercise, "B3");
        eq("C", defaults.get(2).name, "ficha C");
        eq(4, defaults.get(2).items.size(), "ficha C tem 4 itens");
        eq("Leg press", defaults.get(2).items.get(0).exercise, "C1");
        eq("Cadeira extensora", defaults.get(2).items.get(1).exercise, "C2");
        eq("Mesa flexora", defaults.get(2).items.get(2).exercise, "C3");
        eq("Panturrilha", defaults.get(2).items.get(3).exercise, "C4");
        eq(4, defaults.get(2).items.get(3).machine, "C4 máquina 4");
        for (Features.Plan plan : defaults) {
            for (Features.PlanItem item : plan.items) {
                eq(3, item.targetSets, "padrão 3 séries");
                eq(10, item.targetReps, "padrão 10 reps");
            }
        }

        // Roundtrip incluindo ficha vazia e ordem preservada.
        List<Features.Plan> plans = new ArrayList<Features.Plan>(defaults);
        plans.add(new Features.Plan("D vazia"));
        plans.add(new Features.Plan("E"));
        plans.get(4).items.add(new Features.PlanItem(7, "Rosca martelo", 4, 12));
        String serialized = Features.serializePlans(plans);
        check(serialized.contains("PLAN|A|1|Supino|3|10"), "serialize formato");
        check(serialized.contains("PLAN|D vazia\n"), "ficha vazia codificada");
        List<Features.Plan> parsed = Features.parsePlans(serialized);
        eq(plans.size(), parsed.size(), "roundtrip: nº de fichas");
        for (int i = 0; i < plans.size(); i++) {
            eq(plans.get(i).name, parsed.get(i).name, "roundtrip nome " + i);
            eq(plans.get(i).items.size(), parsed.get(i).items.size(),
                    "roundtrip itens " + i);
            for (int j = 0; j < plans.get(i).items.size(); j++) {
                Features.PlanItem a = plans.get(i).items.get(j);
                Features.PlanItem b = parsed.get(i).items.get(j);
                eq(a.machine, b.machine, "roundtrip máquina");
                eq(a.exercise, b.exercise, "roundtrip exercício");
                eq(a.targetSets, b.targetSets, "roundtrip séries");
                eq(a.targetReps, b.targetReps, "roundtrip reps");
            }
        }
        eq(serialized, Features.serializePlans(parsed),
                "roundtrip estável (serialize de novo)");

        // Linhas inválidas são ignoradas.
        List<Features.Plan> messy = Features.parsePlans(
                "lixo\nPLAN|X|abc|Supino|3|10\nPLAN|X|1|Supino|3\n"
                        + "PLAN|X|1|Supino|0|10\nBODY|2026-12-01|80|90|35\n"
                        + "PLAN|Y|2|Remada|3|10\n");
        eq(1, messy.size(), "parsePlans ignora inválidas");
        eq("Y", messy.get(0).name, "parsePlans mantém a válida");
        check(Features.parsePlans(null).isEmpty(), "parsePlans null");
        eq("", Features.serializePlans(null), "serializePlans null");
    }

    // ---------- corpo e cardio ----------

    private static void testBodyCardio() {
        Map<String, Object> prefs = new HashMap<String, Object>();
        prefs.put("body_2026-12-10", "81.5|92|36.5");
        prefs.put("body_2026-12-01", "82,5|93|0");
        prefs.put("body_invalida", "80|90|35");
        prefs.put("outra_chave", "x");
        prefs.put("cardio_log",
                "2026-12-05|07:00|Corrida|30|5.2|320\n"
                        + "2026-12-01|07:30|Bike|45|15,5|400\n"
                        + "linha quebrada\n"
                        + "2026-13-40|07:00|Corrida|10|1|100\n");

        List<Features.BodyEntry> body = Features.parseBody(prefs);
        eq(2, body.size(), "parseBody ignora chave inválida");
        eq("2026-12-01", body.get(0).date, "parseBody ordenado");
        eqDouble(82.5, body.get(0).weightKg, "parseBody vírgula decimal");
        eqDouble(0, body.get(0).armCm, "parseBody zero permitido");
        eqDouble(81.5, body.get(1).weightKg, "parseBody peso");
        eqDouble(36.5, body.get(1).armCm, "parseBody braço");

        eq("BODY|2026-12-10|81.5|92|36.5", Features.bodyLine(body.get(1)),
                "bodyLine formato");

        List<Features.CardioEntry> cardio = Features.parseCardio(prefs);
        eq(2, cardio.size(), "parseCardio ignora linhas inválidas");
        eq("2026-12-01", cardio.get(0).date, "parseCardio ordenado");
        eq("Bike", cardio.get(0).type, "parseCardio tipo");
        eq(45, cardio.get(0).minutes, "parseCardio minutos");
        eqDouble(15.5, cardio.get(0).km, "parseCardio km vírgula");
        eq("CARDIO|2026-12-05|07:00|Corrida|30|5.2|320",
                Features.cardioLine(cardio.get(1)), "cardioLine formato");

        String csv = Features.bodyCardioCsv(body, cardio);
        check(csv.contains("data;peso_kg;cintura_cm;braco_cm"),
                "csv corpo: cabeçalho");
        check(csv.contains("01/12/2026;82,5;93;"), "csv corpo: linha pt-BR");
        check(csv.contains("data;hora;tipo;minutos;distancia_km;kcal"),
                "csv cardio: cabeçalho");
        check(csv.contains("01/12/2026;07:30;Bike;45;15,5;400"),
                "csv cardio: linha pt-BR");
        check(csv.indexOf("Corpo") < csv.indexOf("Cardio"),
                "csv: seção corpo antes de cardio");

        check(Features.parseBody(null).isEmpty(), "parseBody null");
        check(Features.parseCardio(null).isEmpty(), "parseCardio null");
    }

    // ---------- mensal / frequência ----------

    private static void testMonthlyAndFrequency() {
        List<ExportData.Entry> entries = Arrays.asList(
                entry("2026-11-10", "10:00", 1, "Supino", 50, 10),   // nov 500
                entry("2026-11-10", "10:10", 3, "Leg press", 90, 10),// nov 900
                entry("2026-12-01", "10:00", 1, "Supino", 60, 10),   // dez 600
                entry("2026-12-01", "10:10", 1, "Supino", 65, 8),    // dez 520
                entry("2026-12-03", "10:00", 3, "Leg press", 100, 10),// dez 1000
                entry("2027-01-05", "10:00", 1, "Supino", 70, 10));  // outro mês
        Features.Monthly m = Features.monthly(entries, YearMonth.of(2026, 12));
        eq(YearMonth.of(2026, 12), m.month, "monthly mês");
        eqDouble(2120, m.volume, "monthly volume");
        eqDouble(1400, m.prevVolume, "monthly volume anterior");
        eq(3, m.sets, "monthly séries");
        eq(2, m.prevSets, "monthly séries anteriores");
        eq(2, m.days, "monthly dias");
        eq(1, m.prevDays, "monthly dias anteriores");
        eq(Arrays.asList("Leg press", "Supino"),
                new ArrayList<String>(m.maxWeightByExercise.keySet()),
                "monthly recordes ordenados desc");
        eqDouble(100, m.maxWeightByExercise.get("Leg press"), "recorde leg press");
        eqDouble(65, m.maxWeightByExercise.get("Supino"), "recorde supino do mês");

        Features.Monthly empty = Features.monthly(entries, YearMonth.of(2026, 6));
        eqDouble(0, empty.volume, "monthly mês vazio");
        eqDouble(0, empty.prevVolume, "monthly anterior vazio");

        // Sequência: 2026-12-16 é quarta-feira.
        LocalDate today = LocalDate.of(2026, 12, 16);
        List<ExportData.Entry> streak = Arrays.asList(
                entry("2026-12-13", "10:00", 1, "Supino", 60, 10),
                entry("2026-12-14", "10:00", 1, "Supino", 60, 10),
                entry("2026-12-15", "10:00", 1, "Supino", 60, 10),
                entry("2026-12-15", "11:00", 1, "Supino", 60, 10),
                entry("2026-12-16", "10:00", 1, "Supino", 60, 10));
        eq(4, Features.streakDays(streak, today), "streak até hoje");
        eq(3, Features.streakDays(streak.subList(0, 4), today),
                "streak terminando ontem conta");
        eq(0, Features.streakDays(streak.subList(0, 2), today),
                "streak quebrada = 0");
        eq(0, Features.streakDays(null, today), "streak sem dados");

        // Semana seg 14/12 a dom 20/12/2026.
        List<ExportData.Entry> week = Arrays.asList(
                entry("2026-12-13", "10:00", 1, "Supino", 60, 10), // dom anterior
                entry("2026-12-14", "10:00", 1, "Supino", 60, 10), // seg
                entry("2026-12-16", "10:00", 1, "Supino", 60, 10), // qua
                entry("2026-12-16", "11:00", 1, "Supino", 60, 10), // qua de novo
                entry("2026-12-20", "10:00", 1, "Supino", 60, 10), // dom
                entry("2026-12-21", "10:00", 1, "Supino", 60, 10));// seg seguinte
        eq(3, Features.trainingDaysInWeek(week, today),
                "dias na semana seg-dom, distintos");

        int[] calendar = Features.calendarSets(entries, YearMonth.of(2026, 12));
        eq(31, calendar.length, "calendário dezembro tem 31 dias");
        eq(2, calendar[0], "calendário dia 1");
        eq(0, calendar[1], "calendário dia 2");
        eq(1, calendar[2], "calendário dia 3");
        eq(28, Features.calendarSets(entries, YearMonth.of(2027, 2)).length,
                "calendário fevereiro 2027");
    }

    // ---------- frequência cardíaca ----------

    private static void testHr() {
        eq("Sem leitura", Features.hrZone(0), "zona 0");
        eq("Sem leitura", Features.hrZone(-5), "zona negativa");
        eq("Repouso/leve", Features.hrZone(60), "zona repouso");
        eq("Repouso/leve", Features.hrZone(99), "zona 99");
        eq("Zona 1 leve", Features.hrZone(100), "zona 1 início");
        eq("Zona 1 leve", Features.hrZone(119), "zona 1 fim");
        eq("Zona 2 moderada", Features.hrZone(120), "zona 2");
        eq("Zona 3 forte", Features.hrZone(140), "zona 3");
        eq("Zona 4 muito forte", Features.hrZone(160), "zona 4");
        eq("Zona 4 muito forte", Features.hrZone(179), "zona 4 fim");
        eq("Zona 5 máxima", Features.hrZone(180), "zona 5");
        eq("Zona 5 máxima", Features.hrZone(210), "zona 5 alta");

        eqDouble(0, Features.calorieKcalPerMin(0, 80), "calorias sem FC");
        check(Features.calorieKcalPerMin(50, 40) >= 0, "calorias nunca negativas");
        double light = Features.calorieKcalPerMin(110, 80);
        double hard = Features.calorieKcalPerMin(160, 80);
        check(hard > light && light > 0, "calorias crescem com a FC");
        check(Features.calorieKcalPerMin(140, 100)
                        > Features.calorieKcalPerMin(140, 60),
                "calorias crescem com o peso");
        eqDouble(Features.calorieKcalPerMin(140, 80),
                Features.calorieKcalPerMin(140, 0),
                "peso <= 0 usa 80 kg");
        check(hard > 8 && hard < 25, "calorias em faixa plausível: " + hard);
    }

    // ---------- PDF ----------

    private static void testPdf() {
        List<ExportData.Entry> entries = Arrays.asList(
                entry("2026-11-10", "10:00", 1, "Supino", 50, 10),
                entry("2026-12-01", "10:00", 1, "Supino (máquina)", 60, 10),
                entry("2026-12-03", "10:00", 3, "Leg press", 100, 10));
        List<Features.BodyEntry> body = Arrays.asList(
                new Features.BodyEntry("2026-12-01", 82.5, 93, 36),
                new Features.BodyEntry("2026-12-15", 81.5, 92, 36.5));
        List<Features.CardioEntry> cardio = Arrays.asList(
                new Features.CardioEntry("2026-12-05", "07:00", "Corrida",
                        30, 5.2, 320));
        byte[] pdf = Features.pdfReport(entries, body, cardio,
                YearMonth.of(2026, 12));
        String text = new String(pdf, Charset.forName("ISO-8859-1"));

        check(text.startsWith("%PDF-1.4"), "PDF começa com %PDF");
        check(text.trim().endsWith("%%EOF"), "PDF termina com %%EOF");
        check(text.contains("/WinAnsiEncoding"), "PDF declara WinAnsiEncoding");
        check(text.contains("relatório mensal"), "PDF título com acento");
        check(text.contains("Treino \u0097 relatório"),
                "PDF travessão em WinAnsi, não vira ?");
        check(text.contains("dezembro de 2026"), "PDF mês pt-BR");
        check(text.contains("Volume total: 1600 kg"), "PDF volume do mês");
        check(text.contains("mês anterior"), "PDF comparação mês anterior");
        check(text.contains("Supino \\(máquina\\)"),
                "PDF escapa parênteses");
        check(text.contains("Peso mais recente: 81,5 kg"), "PDF corpo");
        check(text.contains("Distância total: 5,2 km"), "PDF cardio");

        // xref: startxref aponta para "xref" e cada offset para "N 0 obj".
        int startxrefAt = text.lastIndexOf("startxref");
        check(startxrefAt > 0, "PDF tem startxref");
        String tail = text.substring(startxrefAt);
        long xrefPos = Long.parseLong(tail.split("\\s+")[1]);
        check(text.startsWith("xref", (int) xrefPos),
                "startxref aponta para a tabela xref");
        String[] xrefLines = text.substring((int) xrefPos).split("\n");
        // xrefLines[0]="xref", [1]="0 N", [2]=objeto livre, depois os offsets.
        int total = Integer.parseInt(xrefLines[1].trim().split("\\s+")[1]);
        check(total > 5, "xref lista os objetos");
        for (int i = 1; i < total; i++) {
            long offset = Long.parseLong(xrefLines[2 + i].trim().split("\\s+")[0]);
            check(text.startsWith(i + " 0 obj", (int) offset),
                    "offset xref do objeto " + i);
        }
        check(text.contains("/Root 1 0 R"), "PDF trailer Root");

        // Sem dados também gera PDF válido.
        byte[] emptyPdf = Features.pdfReport(null, null, null,
                YearMonth.of(2026, 12));
        String emptyText = new String(emptyPdf, Charset.forName("ISO-8859-1"));
        check(emptyText.startsWith("%PDF") && emptyText.trim().endsWith("%%EOF"),
                "PDF vazio válido");
        check(emptyText.contains("Sem séries neste mês"), "PDF vazio texto");
    }

    // ---------- JSON ----------

    private static void testJson() {
        List<ExportData.Entry> entries = Arrays.asList(
                entryFull("2026-12-01", "10:00", 1,
                        "Supino \"inclinado\" \\ teste", 62.5, 10,
                        8.5, "Drop set", "", 120, 145),
                entry("2026-12-01", "10:10", 3, "Leg press", 100, 10));
        List<Features.BodyEntry> body = Arrays.asList(
                new Features.BodyEntry("2026-12-01", 82.5, 93, 36));
        List<Features.CardioEntry> cardio = Arrays.asList(
                new Features.CardioEntry("2026-12-05", "07:00", "Corrida",
                        30, 5.2, 320));
        String json = Features.jsonData(entries, body, cardio,
                Features.defaultPlans());

        check(json.startsWith("{\"app\":\"TreinoCalc\",\"versao\":19,"),
                "JSON cabeçalho");
        check(json.endsWith("]}"), "JSON fecha");
        check(json.contains("\"exercicio\":\"Supino \\\"inclinado\\\" \\\\ teste\""),
                "JSON escapa aspas e barra");
        check(json.contains("\"grupoMuscular\":\"Peito\""),
                "JSON grupo inferido quando vazio");
        check(json.contains("\"pesoKg\":62.5"), "JSON número com ponto");
        check(json.contains("\"repeticoes\":10"), "JSON repetições");
        check(json.contains("\"rpe\":8.5"), "JSON rpe");
        check(json.contains("\"tecnica\":\"Drop set\""), "JSON técnica");
        check(json.contains("\"fcMedia\":120"), "JSON fc média");
        check(json.contains("\"fcMaxima\":145"), "JSON fc máxima");
        check(json.contains("\"corpo\":[{\"data\":\"2026-12-01\",\"pesoKg\":82.5"),
                "JSON corpo");
        check(json.contains("\"cardio\":[{\"data\":\"2026-12-05\""),
                "JSON cardio");
        check(json.contains("\"distanciaKm\":5.2"), "JSON cardio km");
        check(json.contains("\"fichas\":[{\"nome\":\"A\""), "JSON fichas");
        check(json.contains("\"seriesAlvo\":3"), "JSON ficha séries alvo");

        String emptyJson = Features.jsonData(null, null, null, null);
        eq("{\"app\":\"TreinoCalc\",\"versao\":19,\"series\":[],"
                        + "\"corpo\":[],\"cardio\":[],\"fichas\":[]}",
                emptyJson, "JSON vazio");
    }

    // ---------- backup completo ----------

    private static void testBackupFull() {
        List<ExportData.Entry> entries = Arrays.asList(
                entryFull("2026-12-01", "10:00", 1, "Supino", 60, 10,
                        8.5, "Drop set", "Peito", 120, 145),
                entry("2026-12-03", "10:00", 3, "Leg press", 100, 10));
        List<Features.BodyEntry> body = Arrays.asList(
                new Features.BodyEntry("2026-12-01", 82.5, 93, 36),
                new Features.BodyEntry("2026-12-15", 81.5, 0, 36.5));
        List<Features.CardioEntry> cardio = Arrays.asList(
                new Features.CardioEntry("2026-12-05", "07:00", "Corrida",
                        30, 5.2, 320));
        List<Features.Plan> plans = new ArrayList<Features.Plan>(
                Features.defaultPlans());
        plans.add(new Features.Plan("D vazia"));

        String backup = Features.backupFull(entries, body, cardio, plans);
        check(backup.startsWith("TREINOCALC-BACKUP v2"), "backup cabeçalho v2");
        check(backup.contains("BODY|2026-12-01|82.5|93|36"), "backup BODY");
        check(backup.contains("CARDIO|2026-12-05|07:00|Corrida|30|5.2|320"),
                "backup CARDIO");
        check(backup.contains("PLAN|A|1|Supino|3|10"), "backup PLAN");
        check(backup.contains("PLAN|D vazia"), "backup PLAN vazia");

        Features.BackupFull parsed = Features.parseBackupFull(backup);
        check(parsed != null, "parseBackupFull roundtrip não-null");
        eq(2, parsed.entries.size(), "roundtrip séries");
        eq("Supino", parsed.entries.get(0).exercise, "roundtrip exercício");
        eqDouble(8.5, parsed.entries.get(0).rpe, "roundtrip rpe");
        eq("Drop set", parsed.entries.get(0).technique, "roundtrip técnica");
        eq("Peito", parsed.entries.get(0).muscle, "roundtrip grupo");
        eq(120, parsed.entries.get(0).hrAvg, "roundtrip fc média");
        eq(145, parsed.entries.get(0).hrMax, "roundtrip fc máxima");
        eq(2, parsed.body.size(), "roundtrip corpo");
        eqDouble(81.5, parsed.body.get(1).weightKg, "roundtrip peso corpo");
        eqDouble(0, parsed.body.get(1).waistCm, "roundtrip cintura zero");
        eq(1, parsed.cardio.size(), "roundtrip cardio");
        eq("Corrida", parsed.cardio.get(0).type, "roundtrip cardio tipo");
        eqDouble(5.2, parsed.cardio.get(0).km, "roundtrip cardio km");
        eq(4, parsed.plans.size(), "roundtrip fichas incl. vazia");
        eq("D vazia", parsed.plans.get(3).name, "roundtrip ficha vazia");
        eq(0, parsed.plans.get(3).items.size(), "ficha vazia sem itens");

        // Cadastro de máquinas (v134): registryText anexado e
        // recolhido no parse, sem quebrar as séries.
        eq("", parsed.registryText, "backup sem cadastro: registryText vazio");
        String registryText = "GROUP|Peito\nGROUP|Core\n"
                + "MACHINE|1|Abdômen|Core||maquina-1.jpg\n"
                + "MACHINE|25|Supino reto|Peito|banco 30|m25.jpg\n"
                + "EXERCISE|4|Crucifixo no cross|Peito\n"
                + "EXERCISE|4|Tríceps corda|Braços\n";
        String withRegistry = Features.backupFull(entries, body,
                cardio, plans, registryText);
        check(withRegistry.contains("MACHINE|25|Supino reto|Peito"),
                "backup com cadastro contém MACHINE");
        Features.BackupFull parsedReg =
                Features.parseBackupFull(withRegistry);
        check(parsedReg != null, "parse com cadastro não-null");
        eq(2, parsedReg.entries.size(),
                "cadastro não vira série no parse");
        eq(registryText, parsedReg.registryText,
                "registryText roundtrip exato");
        eq(2, ExportData.parseBackup(withRegistry).size(),
                "parseBackup ignora GROUP/MACHINE/EXERCISE");
        check(parsedReg.registryText.contains(
                "EXERCISE|4|Crucifixo no cross|Peito"),
                "EXERCISE viaja no backup (sync relógio/celular)");
        eq(backup, Features.backupFull(entries, body, cardio, plans,
                null), "registryText null mantém formato antigo");
        eq(backup, Features.backupFull(entries, body, cardio, plans,
                ""), "registryText vazio mantém formato antigo");

        // Backup antigo v1: aceito, seções vazias.
        String v1 = "TREINOCALC-BACKUP v1\n"
                + "# comentário\n"
                + "2026-11-01|09:00|1|Supino|50.0|10|500.0\n"
                + "2026-11-02|09:00|3||90.0|10|900.0\n";
        Features.BackupFull old = Features.parseBackupFull(v1);
        check(old != null, "backup v1 aceito");
        eq(2, old.entries.size(), "v1 séries");
        eq("Supino", old.entries.get(0).exercise, "v1 exercício");
        eqDouble(0, old.entries.get(0).rpe, "v1 sem rpe");
        check(old.body.isEmpty() && old.cardio.isEmpty() && old.plans.isEmpty(),
                "v1 seções vazias");

        // Inválidos retornam null.
        check(Features.parseBackupFull(null) == null, "backup null");
        check(Features.parseBackupFull("qualquer coisa") == null,
                "backup cabeçalho inválido");
        check(Features.parseBackupFull(
                "TREINOCALC-BACKUP v2\nlinha quebrada\n") == null,
                "backup linha de série inválida");
    }

    // ---------- mesclagens ----------

    private static void testMerges() {
        List<Features.BodyEntry> existingBody = Arrays.asList(
                new Features.BodyEntry("2026-12-01", 82.5, 0, 36),
                new Features.BodyEntry("2026-12-10", 81.5, 92, 36.5));
        List<Features.BodyEntry> incomingBody = Arrays.asList(
                new Features.BodyEntry("2026-12-01", 99, 93, 99),
                new Features.BodyEntry("2026-12-15", 81, 91.5, 36.5));
        List<Features.BodyEntry> mergedBody =
                Features.mergeBody(existingBody, incomingBody);
        eq(3, mergedBody.size(), "mergeBody união por data");
        eq("2026-12-01", mergedBody.get(0).date, "mergeBody ordenado");
        eqDouble(82.5, mergedBody.get(0).weightKg,
                "mergeBody mantém peso existente");
        eqDouble(93, mergedBody.get(0).waistCm,
                "mergeBody preenche cintura zerada");
        eqDouble(36, mergedBody.get(0).armCm, "mergeBody mantém braço");
        eqDouble(81, mergedBody.get(2).weightKg, "mergeBody adiciona nova data");
        eqDouble(0, existingBody.get(0).waistCm,
                "mergeBody não altera a lista original");
        eq(2, Features.mergeBody(existingBody, null).size(),
                "mergeBody incoming null");

        List<Features.CardioEntry> existingCardio = Arrays.asList(
                new Features.CardioEntry("2026-12-05", "07:00", "Corrida",
                        30, 5.2, 320));
        List<Features.CardioEntry> incomingCardio = Arrays.asList(
                new Features.CardioEntry("2026-12-05", "07:00", "corrida",
                        30, 9.9, 999),
                new Features.CardioEntry("2026-12-06", "07:00", "Bike",
                        45, 15.5, 400),
                new Features.CardioEntry("2026-12-05", "18:00", "Corrida",
                        30, 5.0, 310));
        List<Features.CardioEntry> mergedCardio =
                Features.mergeCardio(existingCardio, incomingCardio);
        eq(3, mergedCardio.size(), "mergeCardio sem duplicar");
        eq("2026-12-05", mergedCardio.get(0).date, "mergeCardio ordenado");
        eqDouble(5.2, mergedCardio.get(0).km,
                "mergeCardio mantém a sessão existente");
        eq("18:00", mergedCardio.get(1).time,
                "mergeCardio mesmo dia outra hora entra");
        eq("Bike", mergedCardio.get(2).type, "mergeCardio adiciona nova");
        eq(1, Features.mergeCardio(existingCardio, null).size(),
                "mergeCardio incoming null");
    }

    // ---------- última vez + calorias + permissão FC (v132) ----------

    private static void testLastExerciseAndCalories() {
        List<ExportData.Entry> entries = Arrays.asList(
                entry("2026-12-10", "10:00", 1, "Abdômen", 17.5, 15),
                entry("2026-12-14", "10:00", 1, "Abdômen", 10, 15),
                entry("2026-12-14", "10:05", 1, "Abdômen", 20, 15),
                entry("2026-12-14", "10:10", 1, "Abdômen", 20, 15),
                entry("2026-12-14", "10:15", 1, "Abdômen", 20, 12),
                entry("2026-12-15", "10:00", 2, "Pulldown", 60, 10));
        Features.LastExercise last =
                Features.lastExercise(entries, 1, "Abdômen");
        check(last.found, "última vez encontrada");
        eqDouble(20, last.weight, "última vez peso modal ignora aquecimento");
        eq(4, last.sets, "última vez conta séries do último dia");
        eq(15, last.reps, "última vez reps modais no peso modal");
        eq("2026-12-14", last.date, "última vez data do último dia");
        // v144: exercício sem registro não herda o peso da máquina.
        check(!Features.lastExercise(entries, 1, "Outro").found,
                "última vez sem fallback p/ máquina");
        check(!Features.lastExercise(entries, 1, "").found,
                "última vez sem nome não casa séries nomeadas");
        check(!Features.lastExercise(entries, 99, "").found,
                "última vez sem histórico");
        check(!Features.lastExercise(null, 1, "").found,
                "última vez null");
        // Empate de peso: vence o último; empate de reps idem.
        List<ExportData.Entry> tie = Arrays.asList(
                entry("2026-12-14", "10:00", 1, "Supino", 60, 10),
                entry("2026-12-14", "10:05", 1, "Supino", 65, 8));
        Features.LastExercise tieLast =
                Features.lastExercise(tie, 1, "Supino");
        eqDouble(65, tieLast.weight, "última vez empate peso = último");
        eq(8, tieLast.reps, "última vez reps do peso modal");

        eqDouble(Features.calorieKcalPerMin(130, 80) * 10,
                Features.caloriesTotal(130, 80, 600),
                "calorias total = kcal/min x minutos");
        eqDouble(0, Features.caloriesTotal(0, 80, 600),
                "calorias sem FC = 0");
        eqDouble(0, Features.caloriesTotal(130, 80, 0),
                "calorias sem duração = 0");
        check(Features.caloriesTotal(150, 0, 1800) > 0,
                "calorias peso padrão 80kg");

        eq(Features.HR_START, Features.hrPermissionAction(true, true, false),
                "FC permissão concedida liga sem pedir");
        eq(Features.HR_ASK, Features.hrPermissionAction(false, false, false),
                "FC permissão pede na primeira vez");
        eq(Features.HR_SKIP, Features.hrPermissionAction(false, true, false),
                "FC permissão negada não pede de novo");
        eq(Features.HR_ASK, Features.hrPermissionAction(false, true, true),
                "FC toque explícito pode pedir de novo");

        // kcal/duração sobrevivem a storage/backup/CSV e merge rico.
        ExportData.Entry rich = new ExportData.Entry(
                "2026-12-14", "10:15", 1, 20, 12, 240, "Abdômen",
                0, "", "Abdômen", 128, 145, 42.5, 720);
        Map<String, Object> prefs = new HashMap<String, Object>();
        prefs.put("log_2026-12-14", ExportData.storageLine(rich));
        ExportData.Entry back = ExportData.parse(prefs).get(0);
        eqDouble(42.5, back.kcal, "kcal no storage");
        eq(720, back.durationSec, "duração no storage");
        ExportData.Entry back2 = ExportData.parseBackup(
                ExportData.toBackup(Arrays.asList(rich))).get(0);
        eqDouble(42.5, back2.kcal, "kcal no backup");
        eq(720, back2.durationSec, "duração no backup");
        check(ExportData.toCsv(Arrays.asList(rich)).contains("42,5;720"),
                "kcal/duração no CSV");
        ExportData.Entry poor = entry("2026-12-14", "10:15", 1,
                "Abdômen", 20, 12);
        ExportData.MergeResult merged = ExportData.merge(
                Arrays.asList(poor), Arrays.asList(rich));
        eq(1, merged.merged.size(), "merge kcal sem duplicar");
        eqDouble(42.5, merged.merged.get(0).kcal,
                "merge duplicada rica substitui pobre");
        // Formato antigo (11 campos) continua lendo.
        Map<String, Object> old = new HashMap<String, Object>();
        old.put("log_2026-12-01",
                "10:00|1|20.0|15|300.0|Abdômen|0.0||Abdômen|120|140");
        eqDouble(0, ExportData.parse(old).get(0).kcal,
                "formato antigo sem kcal lê 0");
    }
}
