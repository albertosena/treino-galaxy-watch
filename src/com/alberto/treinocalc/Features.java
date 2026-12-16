package com.alberto.treinocalc;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Lógica pura (sem Android) das versões 6-15 do Treino:
 * grupos musculares, sugestão de progressão, fichas de treino,
 * corpo/cardio, estatísticas mensais, frequência cardíaca,
 * relatório PDF, JSON e backup completo.
 *
 * Somente Java 8 + java.time, para compilar contra o android.jar
 * e ser testável na JVM do desktop. Textos voltados ao usuário
 * em pt-BR, com vírgula decimal.
 */
public class Features {

    public static final String[] MUSCLES = {
            "Peito", "Costas", "Pernas", "Ombros", "Bíceps",
            "Tríceps", "Panturrilha", "Abdômen", "Outro"
    };

    private Features() {
    }

    // ---------- utilidades internas ----------

    /** Minúsculas e sem acentos, para comparações tolerantes. */
    private static String norm(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim(), Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) {
                continue;
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString().trim();
    }

    /** Número pt-BR sem zeros desnecessários (ex.: 62,5). */
    private static String fmt(double v) {
        return ExportData.fmtCsv(v);
    }

    /** Número com ponto decimal, sem zeros desnecessários (armazenamento/JSON). */
    private static String numPlain(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "0";
        if (v == Math.floor(v) && Math.abs(v) < 1e15) {
            return String.valueOf((long) v);
        }
        String s = String.format(Locale.US, "%.4f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        if (s.equals("-0")) s = "0";
        return s;
    }

    private static List<ExportData.Entry> safeEntries(List<ExportData.Entry> entries) {
        return entries == null
                ? new ArrayList<ExportData.Entry>() : entries;
    }

    // ---------- grupos musculares (v9) ----------

    /**
     * Grupo muscular de um exercício. As correções do usuário
     * (overrides, chave = nome do exercício) vencem: primeiro a
     * chave exata, depois sem diferenciar maiúsculas. Sem correção,
     * vale o mapeamento padrão por palavra-chave, sem diferenciar
     * maiúsculas nem acentos.
     */
    public static String muscleFor(String exercise, Map<String, String> overrides) {
        String name = exercise == null ? "" : exercise.trim();
        if (overrides != null && name.length() > 0) {
            String exact = overrides.get(name);
            if (exact != null && exact.trim().length() > 0) return exact.trim();
            for (Map.Entry<String, String> e : overrides.entrySet()) {
                if (e.getKey() != null
                        && e.getKey().trim().equalsIgnoreCase(name)
                        && e.getValue() != null
                        && e.getValue().trim().length() > 0) {
                    return e.getValue().trim();
                }
            }
        }
        String n = norm(name);
        if (n.length() == 0) return "Outro";
        // Específicos primeiro, para não cair em regra genérica errada.
        if (n.contains("panturrilha")) return "Panturrilha";
        if (n.contains("abdomen") || n.contains("abdominal")) return "Abdômen";
        if (n.contains("triceps")) return "Tríceps";
        if (n.contains("rosca") || n.contains("biceps")) return "Bíceps";
        if (n.contains("supino") || n.contains("crucifixo") || n.contains("peck")) {
            return "Peito";
        }
        if (n.contains("remada") || n.contains("puxada")
                || n.contains("barra fixa") || n.contains("pulldown")) {
            return "Costas";
        }
        if (n.contains("leg press") || n.contains("agachamento")
                || n.contains("extensora") || n.contains("flexora")
                || n.contains("cadeira") || n.contains("stiff")
                || n.contains("terra")) {
            return "Pernas";
        }
        if (n.contains("desenvolvimento") || n.contains("elevacao lateral")
                || n.contains("ombro")) {
            return "Ombros";
        }
        return "Outro";
    }

    /**
     * Volume total por grupo muscular, do maior para o menor
     * (empate em ordem alfabética). Usa o grupo salvo na série;
     * registros antigos sem grupo são classificados pelo nome.
     */
    public static LinkedHashMap<String, Double> volumeByMuscle(
            List<ExportData.Entry> entries, Map<String, String> overrides) {
        Map<String, Double> totals = new HashMap<String, Double>();
        for (ExportData.Entry e : safeEntries(entries)) {
            String muscle = e.muscle != null && e.muscle.trim().length() > 0
                    ? e.muscle.trim() : muscleFor(e.exercise, overrides);
            Double v = totals.get(muscle);
            totals.put(muscle, (v == null ? 0 : v) + e.volume);
        }
        List<Map.Entry<String, Double>> sorted =
                new ArrayList<Map.Entry<String, Double>>(totals.entrySet());
        Collections.sort(sorted, new Comparator<Map.Entry<String, Double>>() {
            public int compare(Map.Entry<String, Double> a,
                               Map.Entry<String, Double> b) {
                int c = Double.compare(b.getValue(), a.getValue());
                return c != 0 ? c : a.getKey().compareTo(b.getKey());
            }
        });
        LinkedHashMap<String, Double> out = new LinkedHashMap<String, Double>();
        for (Map.Entry<String, Double> e : sorted) out.put(e.getKey(), e.getValue());
        return out;
    }

    // ---------- sugestão de progressão ----------

    public static class Suggestion {
        public boolean found;
        public double weight;
        public int reps;
        public String text = "";
    }

    /**
     * Sugestão transparente a partir do último dia de treino
     * NESTE exercício (máquina + nome, v144 — sem herdar peso de
     * outro exercício da mesma máquina). A série de referência é
     * a última daquele dia:
     * - RPE >= 9,5: manter peso e repetições (consolidar);
     * - repetições >= alvo: +2,5 kg, voltando ao alvo de repetições;
     * - repetições < alvo: mesmo peso, buscando +1 repetição
     *   (sem passar do alvo).
     */
    /**
     * Séries de UM exercício (v144): chave máquina + nome
     * normalizado, sem cair para a máquina inteira — peso é do
     * exercício, não do aparelho. Nome vazio casa só séries
     * legadas também sem nome naquela máquina.
     */
    public static List<ExportData.Entry> entriesForExercise(
            List<ExportData.Entry> entries, int machine,
            String exercise) {
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>();
        String wanted = norm(exercise);
        for (ExportData.Entry e : safeEntries(entries)) {
            if (e.machine == machine
                    && norm(e.exercise).equals(wanted)) {
                out.add(e);
            }
        }
        return out;
    }

    public static Suggestion suggestion(List<ExportData.Entry> entries,
                                        int machine, String exercise,
                                        int targetReps) {
        int target = targetReps <= 0 ? 10 : targetReps;
        Suggestion s = new Suggestion();
        s.reps = target;

        List<ExportData.Entry> pool =
                entriesForExercise(entries, machine, exercise);
        if (pool.isEmpty()) {
            s.found = false;
            s.weight = 0;
            s.text = "Sem histórico neste exercício ainda.";
            return s;
        }

        String lastDate = "";
        for (ExportData.Entry e : pool) {
            if (e.date != null && e.date.compareTo(lastDate) > 0) {
                lastDate = e.date;
            }
        }
        ExportData.Entry last = null;
        for (ExportData.Entry e : pool) {
            if (!lastDate.equals(e.date)) continue;
            // Última série do dia; em empate de horário, a que
            // aparece depois na lista (ordem de registro).
            if (last == null || e.time.compareTo(last.time) >= 0) last = e;
        }

        s.found = true;
        String lastDesc = "Última vez: " + fmt(last.weight) + " kg × "
                + last.reps + (last.reps == 1 ? " repetição" : " repetições")
                + " (" + ExportData.fmtDateBr(last.date) + ").";
        if (last.rpe >= 9.5) {
            s.weight = last.weight;
            s.reps = last.reps;
            s.text = lastDesc + " RPE " + fmt(last.rpe)
                    + ": mantenha " + fmt(last.weight) + " kg × " + last.reps
                    + " para consolidar antes de subir a carga.";
        } else if (last.reps >= target) {
            s.weight = last.weight + 2.5;
            s.reps = target;
            s.text = lastDesc + " Você atingiu o alvo: tente "
                    + fmt(s.weight) + " kg (+2,5 kg) × " + target + ".";
        } else {
            s.weight = last.weight;
            s.reps = Math.min(target, last.reps + 1);
            s.text = lastDesc + " Mantenha " + fmt(last.weight)
                    + " kg e busque +1 rep: " + s.reps
                    + (s.reps == 1 ? " repetição." : " repetições.");
        }
        return s;
    }

    // ---------- última vez (v132) ----------

    /** Resumo da última vez nesta máquina/exercício, para a pílula da home. */
    public static class LastExercise {
        public boolean found;
        public double weight; // peso mais frequente do último dia
        public int sets;      // nº de séries daquele dia
        public int reps;      // reps mais frequentes (no peso modal)
        public String date = "";
    }

    /**
     * Agrega o ÚLTIMO dia de treino NESTE exercício (máquina +
     * nome normalizado, v144; exercício sem registro = não
     * encontrado, nunca o peso de outro exercício da máquina).
     * Peso = valor mais frequente do dia (empate: o da
     * última série); séries = quantidade de séries do dia; reps =
     * valor mais frequente entre as séries com o peso modal
     * (empate: o da última dessas séries). Assim "20 kg · 3 séries
     * · 15 reps" continua verdade mesmo com uma série de aquecimento
     * ou uma última série com menos reps.
     */
    public static LastExercise lastExercise(List<ExportData.Entry> entries,
                                            int machine, String exercise) {
        LastExercise out = new LastExercise();
        List<ExportData.Entry> pool =
                entriesForExercise(entries, machine, exercise);
        if (pool.isEmpty()) return out;

        String lastDate = "";
        for (ExportData.Entry e : pool) {
            if (e.date != null && e.date.compareTo(lastDate) > 0) {
                lastDate = e.date;
            }
        }
        List<ExportData.Entry> day = new ArrayList<ExportData.Entry>();
        for (ExportData.Entry e : pool) {
            if (lastDate.equals(e.date)) day.add(e);
        }
        if (day.isEmpty()) return out;

        out.found = true;
        out.date = lastDate;
        out.sets = day.size();
        out.weight = modalWeight(day);
        out.reps = modalReps(day, out.weight);
        return out;
    }

    private static double modalWeight(List<ExportData.Entry> day) {
        double best = day.get(day.size() - 1).weight;
        int bestCount = -1;
        for (ExportData.Entry e : day) {
            int count = 0;
            for (ExportData.Entry o : day) {
                if (o.weight == e.weight) count++;
            }
            // >= : em empate vence o peso que aparece por último.
            if (count >= bestCount) {
                bestCount = count;
                best = e.weight;
            }
        }
        return best;
    }

    private static int modalReps(List<ExportData.Entry> day, double weight) {
        int best = day.get(day.size() - 1).reps;
        int bestCount = -1;
        for (ExportData.Entry e : day) {
            if (e.weight != weight) continue;
            int count = 0;
            for (ExportData.Entry o : day) {
                if (o.weight == weight && o.reps == e.reps) count++;
            }
            if (count >= bestCount) {
                bestCount = count;
                best = e.reps;
            }
        }
        return best;
    }

    // ---------- fichas de treino (planos) ----------

    public static class PlanItem {
        public int machine;
        public String exercise = "";
        public int targetSets;
        public int targetReps;

        public PlanItem() {
        }

        public PlanItem(int machine, String exercise,
                        int targetSets, int targetReps) {
            this.machine = machine;
            this.exercise = exercise == null ? "" : exercise.trim();
            this.targetSets = targetSets;
            this.targetReps = targetReps;
        }
    }

    public static class Plan {
        public String name = "";
        public List<PlanItem> items = new ArrayList<PlanItem>();

        public Plan() {
        }

        public Plan(String name) {
            this.name = name == null ? "" : name.trim();
        }

        public Plan(String name, List<PlanItem> items) {
            this.name = name == null ? "" : name.trim();
            this.items = items == null
                    ? new ArrayList<PlanItem>() : items;
        }
    }

    /** Fichas A, B e C padrão: 3 séries × 10 repetições em tudo. */
    public static List<Plan> defaultPlans() {
        List<Plan> plans = new ArrayList<Plan>();

        Plan a = new Plan("A");
        a.items.add(new PlanItem(1, "Supino", 3, 10));
        a.items.add(new PlanItem(2, "Desenvolvimento", 3, 10));
        a.items.add(new PlanItem(3, "Tríceps", 3, 10));
        plans.add(a);

        Plan b = new Plan("B");
        b.items.add(new PlanItem(1, "Remada", 3, 10));
        b.items.add(new PlanItem(2, "Puxada", 3, 10));
        b.items.add(new PlanItem(3, "Rosca direta", 3, 10));
        plans.add(b);

        Plan c = new Plan("C");
        c.items.add(new PlanItem(1, "Leg press", 3, 10));
        c.items.add(new PlanItem(2, "Cadeira extensora", 3, 10));
        c.items.add(new PlanItem(3, "Mesa flexora", 3, 10));
        c.items.add(new PlanItem(4, "Panturrilha", 3, 10));
        plans.add(c);

        return plans;
    }

    /**
     * Uma linha por item: "PLAN|nome|maquina|exercicio|series|reps".
     * Ficha sem itens vira só "PLAN|nome", para o nome não se perder.
     */
    public static String serializePlans(List<Plan> plans) {
        StringBuilder sb = new StringBuilder();
        if (plans == null) return "";
        for (Plan plan : plans) {
            if (plan == null) continue;
            String name = ExportData.csvSafe(plan.name);
            if (plan.items == null || plan.items.isEmpty()) {
                sb.append("PLAN|").append(name).append("\n");
            } else {
                for (PlanItem item : plan.items) {
                    if (item == null) continue;
                    sb.append("PLAN|").append(name).append('|')
                            .append(item.machine).append('|')
                            .append(ExportData.csvSafe(item.exercise)).append('|')
                            .append(item.targetSets).append('|')
                            .append(item.targetReps).append("\n");
                }
            }
        }
        return sb.toString();
    }

    /**
     * Inverso de serializePlans. Linhas inválidas ou de outro tipo
     * são ignoradas; a ordem das fichas e dos itens é preservada,
     * inclusive fichas vazias ("PLAN|nome" sozinha).
     */
    public static List<Plan> parsePlans(String text) {
        List<Plan> plans = new ArrayList<Plan>();
        if (text == null) return plans;
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (!line.startsWith("PLAN|")) continue;
            String[] p = line.split("\\|", -1);
            if (p.length == 2) {
                // Ficha vazia: sempre uma ficha nova.
                plans.add(new Plan(p[1].trim()));
                continue;
            }
            if (p.length != 6) continue;
            int machine;
            int sets;
            int reps;
            try {
                machine = Integer.parseInt(p[2].trim());
                sets = Integer.parseInt(p[4].trim());
                reps = Integer.parseInt(p[5].trim());
            } catch (NumberFormatException e) {
                continue;
            }
            if (machine < 0 || sets <= 0 || reps <= 0) continue;
            String name = p[1].trim();
            Plan plan;
            if (!plans.isEmpty()
                    && plans.get(plans.size() - 1).name.equals(name)) {
                plan = plans.get(plans.size() - 1);
            } else {
                plan = new Plan(name);
                plans.add(plan);
            }
            plan.items.add(new PlanItem(machine, p[3].trim(), sets, reps));
        }
        return plans;
    }

    // ---------- corpo e cardio ----------

    public static class BodyEntry {
        public String date = "";   // yyyy-MM-dd
        public double weightKg;
        public double waistCm;
        public double armCm;

        public BodyEntry() {
        }

        public BodyEntry(String date, double weightKg,
                         double waistCm, double armCm) {
            this.date = date == null ? "" : date.trim();
            this.weightKg = weightKg;
            this.waistCm = waistCm;
            this.armCm = armCm;
        }
    }

    public static class CardioEntry {
        public String date = "";   // yyyy-MM-dd
        public String time = "";   // HH:mm
        public String type = "";
        public int minutes;
        public double km;
        public double kcal;

        public CardioEntry() {
        }

        public CardioEntry(String date, String time, String type,
                           int minutes, double km, double kcal) {
            this.date = date == null ? "" : date.trim();
            this.time = time == null ? "" : time.trim();
            this.type = type == null ? "" : type.trim();
            this.minutes = minutes;
            this.km = km;
            this.kcal = kcal;
        }
    }

    private static int compareBody(BodyEntry a, BodyEntry b) {
        return a.date.compareTo(b.date);
    }

    private static int compareCardio(CardioEntry a, CardioEntry b) {
        int c = a.date.compareTo(b.date);
        if (c != 0) return c;
        c = a.time.compareTo(b.time);
        return c != 0 ? c : a.type.compareTo(b.type);
    }

    /**
     * Medidas do corpo a partir das preferências: chaves
     * "body_yyyy-MM-dd", valor "kg|cintura|braco" (zeros = não
     * medido). Ordenado por data; chaves/valores inválidos pulam.
     */
    public static List<BodyEntry> parseBody(Map<String, ?> prefs) {
        List<BodyEntry> out = new ArrayList<BodyEntry>();
        if (prefs == null) return out;
        for (Map.Entry<String, ?> e : prefs.entrySet()) {
            String key = e.getKey();
            if (key == null || !key.startsWith("body_")) continue;
            String date = key.substring(5);
            if (Stats.parseDate(date) == null) continue;
            if (!(e.getValue() instanceof String)) continue;
            String[] p = ((String) e.getValue()).split("\\|", -1);
            out.add(new BodyEntry(date,
                    p.length >= 1 ? ExportData.parseDoubleSafe(p[0]) : 0,
                    p.length >= 2 ? ExportData.parseDoubleSafe(p[1]) : 0,
                    p.length >= 3 ? ExportData.parseDoubleSafe(p[2]) : 0));
        }
        Collections.sort(out, new Comparator<BodyEntry>() {
            public int compare(BodyEntry a, BodyEntry b) {
                return compareBody(a, b);
            }
        });
        return out;
    }

    /** "BODY|data|kg|cintura|braco" (ponto decimal, p/ armazenamento). */
    public static String bodyLine(BodyEntry b) {
        if (b == null) return "";
        return "BODY|" + b.date + "|" + numPlain(b.weightKg)
                + "|" + numPlain(b.waistCm) + "|" + numPlain(b.armCm);
    }

    /**
     * Cardio a partir das preferências: chave "cardio_log", linhas
     * "data|hora|tipo|minutos|km|kcal". Ordenado por data/hora;
     * linhas inválidas pulam.
     */
    public static List<CardioEntry> parseCardio(Map<String, ?> prefs) {
        List<CardioEntry> out = new ArrayList<CardioEntry>();
        if (prefs == null) return out;
        Object value = prefs.get("cardio_log");
        if (!(value instanceof String)) return out;
        String[] lines = ((String) value).replace("\r\n", "\n")
                .replace('\r', '\n').split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.length() == 0) continue;
            String[] p = line.split("\\|", -1);
            if (p.length < 6) continue;
            if (Stats.parseDate(p[0].trim()) == null) continue;
            out.add(new CardioEntry(p[0].trim(), p[1].trim(), p[2].trim(),
                    ExportData.parseIntSafe(p[3]),
                    ExportData.parseDoubleSafe(p[4]),
                    ExportData.parseDoubleSafe(p[5])));
        }
        Collections.sort(out, new Comparator<CardioEntry>() {
            public int compare(CardioEntry a, CardioEntry b) {
                return compareCardio(a, b);
            }
        });
        return out;
    }

    /** "CARDIO|data|hora|tipo|minutos|km|kcal" (ponto decimal). */
    public static String cardioLine(CardioEntry c) {
        if (c == null) return "";
        return "CARDIO|" + c.date + "|" + c.time + "|"
                + ExportData.csvSafe(c.type) + "|" + c.minutes
                + "|" + numPlain(c.km) + "|" + numPlain(c.kcal);
    }

    /**
     * CSV com duas seções (corpo e cardio), ponto e vírgula e
     * vírgula decimal, para abrir no Excel em português.
     */
    public static String bodyCardioCsv(List<BodyEntry> body,
                                       List<CardioEntry> cardio) {
        StringBuilder sb = new StringBuilder();
        sb.append("Corpo\r\n");
        sb.append("data;peso_kg;cintura_cm;braco_cm\r\n");
        if (body != null) {
            for (BodyEntry b : body) {
                sb.append(ExportData.fmtDateBr(b.date)).append(';')
                        .append(b.weightKg > 0 ? ExportData.fmtCsv(b.weightKg) : "")
                        .append(';')
                        .append(b.waistCm > 0 ? ExportData.fmtCsv(b.waistCm) : "")
                        .append(';')
                        .append(b.armCm > 0 ? ExportData.fmtCsv(b.armCm) : "")
                        .append("\r\n");
            }
        }
        sb.append("\r\nCardio\r\n");
        sb.append("data;hora;tipo;minutos;distancia_km;kcal\r\n");
        if (cardio != null) {
            for (CardioEntry c : cardio) {
                sb.append(ExportData.fmtDateBr(c.date)).append(';')
                        .append(c.time).append(';')
                        .append(ExportData.csvSafe(c.type)).append(';')
                        .append(c.minutes).append(';')
                        .append(ExportData.fmtCsv(c.km)).append(';')
                        .append(ExportData.fmtCsv(c.kcal))
                        .append("\r\n");
            }
        }
        return sb.toString();
    }

    // ---------- estatísticas mensais e frequência ----------

    public static class Monthly {
        public YearMonth month;
        public double volume;
        public double prevVolume;
        public int sets;
        public int prevSets;
        public int days;
        public int prevDays;
        /** Maior peso do mês por exercício, do maior para o menor. */
        public LinkedHashMap<String, Double> maxWeightByExercise =
                new LinkedHashMap<String, Double>();
    }

    /** Totais do mês e do mês anterior, com recordes por exercício. */
    public static Monthly monthly(List<ExportData.Entry> entries,
                                  YearMonth month) {
        Monthly m = new Monthly();
        m.month = month == null ? YearMonth.now() : month;
        YearMonth prev = m.month.minusMonths(1);
        Set<String> days = new HashSet<String>();
        Set<String> prevDays = new HashSet<String>();
        Map<String, Double> maxWeight = new HashMap<String, Double>();
        for (ExportData.Entry e : safeEntries(entries)) {
            LocalDate d = Stats.parseDate(e.date);
            if (d == null) continue;
            YearMonth ym = YearMonth.from(d);
            if (ym.equals(m.month)) {
                m.volume += e.volume;
                m.sets++;
                days.add(e.date);
                String label = e.exercise != null
                        && e.exercise.trim().length() > 0
                        ? e.exercise.trim() : "Máq. " + e.machine;
                Double cur = maxWeight.get(label);
                if (cur == null || e.weight > cur) {
                    maxWeight.put(label, e.weight);
                }
            } else if (ym.equals(prev)) {
                m.prevVolume += e.volume;
                m.prevSets++;
                prevDays.add(e.date);
            }
        }
        m.days = days.size();
        m.prevDays = prevDays.size();
        List<Map.Entry<String, Double>> sorted =
                new ArrayList<Map.Entry<String, Double>>(maxWeight.entrySet());
        Collections.sort(sorted, new Comparator<Map.Entry<String, Double>>() {
            public int compare(Map.Entry<String, Double> a,
                               Map.Entry<String, Double> b) {
                int c = Double.compare(b.getValue(), a.getValue());
                return c != 0 ? c : a.getKey().compareTo(b.getKey());
            }
        });
        for (Map.Entry<String, Double> e : sorted) {
            m.maxWeightByExercise.put(e.getKey(), e.getValue());
        }
        return m;
    }

    private static Set<LocalDate> trainingDates(List<ExportData.Entry> entries) {
        Set<LocalDate> dates = new HashSet<LocalDate>();
        for (ExportData.Entry e : safeEntries(entries)) {
            LocalDate d = Stats.parseDate(e.date);
            if (d != null) dates.add(d);
        }
        return dates;
    }

    /**
     * Dias seguidos de treino terminando hoje ou ontem (ontem conta
     * para a sequência não zerar antes do treino de hoje).
     */
    public static int streakDays(List<ExportData.Entry> entries,
                                 LocalDate today) {
        LocalDate ref = today == null ? LocalDate.now() : today;
        Set<LocalDate> dates = trainingDates(entries);
        LocalDate cursor;
        if (dates.contains(ref)) {
            cursor = ref;
        } else if (dates.contains(ref.minusDays(1))) {
            cursor = ref.minusDays(1);
        } else {
            return 0;
        }
        int streak = 0;
        while (dates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    /** Dias distintos com treino na semana atual (segunda a domingo). */
    public static int trainingDaysInWeek(List<ExportData.Entry> entries,
                                         LocalDate today) {
        LocalDate ref = today == null ? LocalDate.now() : today;
        LocalDate start = Stats.weekStart(ref);
        LocalDate end = start.plusDays(6);
        int count = 0;
        for (LocalDate d : trainingDates(entries)) {
            if (!d.isBefore(start) && !d.isAfter(end)) count++;
        }
        return count;
    }

    /** Séries por dia do mês: índice 0 = dia 1. */
    public static int[] calendarSets(List<ExportData.Entry> entries,
                                     YearMonth month) {
        YearMonth ym = month == null ? YearMonth.now() : month;
        int[] sets = new int[ym.lengthOfMonth()];
        for (ExportData.Entry e : safeEntries(entries)) {
            LocalDate d = Stats.parseDate(e.date);
            if (d == null) continue;
            if (YearMonth.from(d).equals(ym)) sets[d.getDayOfMonth() - 1]++;
        }
        return sets;
    }

    // ---------- frequência cardíaca ----------

    /** Zona de frequência cardíaca em pt-BR. */
    public static String hrZone(int bpm) {
        if (bpm <= 0) return "Sem leitura";
        if (bpm < 100) return "Repouso/leve";
        if (bpm < 120) return "Zona 1 leve";
        if (bpm < 140) return "Zona 2 moderada";
        if (bpm < 160) return "Zona 3 forte";
        if (bpm < 180) return "Zona 4 muito forte";
        return "Zona 5 máxima";
    }

    /**
     * Estimativa de gasto calórico em kcal/min a partir da FC.
     * Fórmula de Keytel et al. para homens, fixando a idade em
     * 30 anos (o app não guarda idade/sexo):
     *   kcal/min = (0,6309·FC + 0,1988·peso + 0,2017·30 − 55,0969) / 4,184
     * É uma estimativa grosseira, só para ordem de grandeza.
     * Peso <= 0 usa 80 kg; FC <= 0 retorna 0; nunca retorna negativo.
     */
    public static double calorieKcalPerMin(int bpm, double bodyKg) {
        if (bpm <= 0) return 0;
        double kg = bodyKg <= 0 ? 80 : bodyKg;
        double kcal = (0.6309 * bpm + 0.1988 * kg
                + 0.2017 * 30 - 55.0969) / 4.184;
        return Math.max(0, kcal);
    }

    /**
     * Calorias estimadas da condução inteira (v132): kcal/min de
     * Keytel na FC média × duração em minutos. Sem FC média ou sem
     * duração retorna 0 (resumo mostra só o tempo). Peso corporal
     * <= 0 usa 80 kg (mesma regra de calorieKcalPerMin).
     */
    public static double caloriesTotal(int avgBpm, double bodyKg,
                                       long durationSec) {
        if (avgBpm <= 0 || durationSec <= 0) return 0;
        return calorieKcalPerMin(avgBpm, bodyKg) * (durationSec / 60.0);
    }

    // Permissão de FC: pedir UMA vez (v132). Decisão pura/testável.
    public static final int HR_START = 0;   // já autorizado: ligar
    public static final int HR_ASK = 1;     // pedir agora (primeira vez
                                            // ou toque explícito)
    public static final int HR_SKIP = 2;    // já negou: não incomodar

    /**
     * granted: BODY_SENSORS concedida. askedBefore: já pedimos uma
     * vez (e foi negada, senão granted seria true). explicit: o
     * Alberto tocou em ligar FC / ativar em Ajustes — aí pode pedir
     * de novo, porque foi ele quem pediu.
     */
    public static int hrPermissionAction(boolean granted,
                                         boolean askedBefore,
                                         boolean explicit) {
        if (granted) return HR_START;
        if (explicit || !askedBefore) return HR_ASK;
        return HR_SKIP;
    }

    // ---------- relatório PDF ----------

    private static final String[] MONTHS_PT = {
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    };

    private static String monthLabel(YearMonth month) {
        return MONTHS_PT[month.getMonthValue() - 1] + " de " + month.getYear();
    }

    private static String signed(double v, String unit) {
        String sign = v > 0 ? "+" : (v < 0 ? "-" : "");
        return sign + fmt(Math.abs(v)) + unit;
    }

    private static List<String> pdfLines(List<ExportData.Entry> entries,
                                         List<BodyEntry> body,
                                         List<CardioEntry> cardio,
                                         YearMonth month) {
        Monthly m = monthly(entries, month);
        List<String> lines = new ArrayList<String>();
        lines.add("Treino — relatório mensal");
        lines.add("Mês: " + monthLabel(m.month));
        lines.add("");
        lines.add("Resumo do mês");
        lines.add("Volume total: " + fmt(m.volume) + " kg");
        lines.add("Séries: " + m.sets);
        lines.add("Dias de treino: " + m.days);
        lines.add("");
        lines.add("Comparação com o mês anterior ("
                + monthLabel(m.month.minusMonths(1)) + ")");
        String pct = "";
        if (m.prevVolume > 0) {
            double change = (m.volume - m.prevVolume) / m.prevVolume * 100.0;
            pct = " (" + signed(Math.round(change * 10.0) / 10.0, "%") + ")";
        }
        lines.add("Volume: " + fmt(m.volume) + " kg contra "
                + fmt(m.prevVolume) + " kg — diferença de "
                + signed(m.volume - m.prevVolume, " kg") + pct);
        lines.add("Séries: " + m.sets + " contra " + m.prevSets
                + " — diferença de " + signed(m.sets - m.prevSets, ""));
        lines.add("Dias de treino: " + m.days + " contra " + m.prevDays
                + " — diferença de " + signed(m.days - m.prevDays, ""));
        lines.add("");
        lines.add("Maior peso por exercício no mês");
        if (m.maxWeightByExercise.isEmpty()) {
            lines.add("Sem séries neste mês.");
        } else {
            for (Map.Entry<String, Double> e : m.maxWeightByExercise.entrySet()) {
                lines.add("- " + e.getKey() + ": " + fmt(e.getValue()) + " kg");
            }
        }
        lines.add("");
        lines.add("Corpo");
        if (body == null || body.isEmpty()) {
            lines.add("Sem medidas registradas.");
        } else {
            List<BodyEntry> sorted = new ArrayList<BodyEntry>(body);
            Collections.sort(sorted, new Comparator<BodyEntry>() {
                public int compare(BodyEntry a, BodyEntry b) {
                    return compareBody(a, b);
                }
            });
            BodyEntry first = null;
            BodyEntry last = null;
            for (BodyEntry b : sorted) {
                if (b.weightKg > 0) {
                    if (first == null) first = b;
                    last = b;
                }
            }
            lines.add("Medidas registradas: " + sorted.size());
            if (last != null) {
                lines.add("Peso mais recente: " + fmt(last.weightKg) + " kg ("
                        + ExportData.fmtDateBr(last.date) + ")");
                if (first != null && first != last) {
                    lines.add("Variação de peso no período: "
                            + signed(last.weightKg - first.weightKg, " kg")
                            + " (de " + fmt(first.weightKg) + " kg em "
                            + ExportData.fmtDateBr(first.date) + ")");
                }
                if (last.waistCm > 0) {
                    lines.add("Cintura mais recente: " + fmt(last.waistCm) + " cm");
                }
                if (last.armCm > 0) {
                    lines.add("Braço mais recente: " + fmt(last.armCm) + " cm");
                }
            }
        }
        lines.add("");
        lines.add("Cardio");
        if (cardio == null || cardio.isEmpty()) {
            lines.add("Sem sessões de cardio registradas.");
        } else {
            int minutes = 0;
            double km = 0;
            double kcal = 0;
            for (CardioEntry c : cardio) {
                minutes += c.minutes;
                km += c.km;
                kcal += c.kcal;
            }
            lines.add("Sessões: " + cardio.size());
            lines.add("Tempo total: " + minutes + " min");
            lines.add("Distância total: " + fmt(km) + " km");
            lines.add("Calorias estimadas: " + fmt(kcal) + " kcal");
        }
        return lines;
    }

    /**
     * Codifica em WinAnsi: ISO-8859-1 mais os sinais tipográficos
     * que o WinAnsi tem e o ISO-8859-1 não (travessão, aspas curvas
     * etc.), para não virarem "?" no PDF.
     */
    private static byte[] winAnsi(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int b;
            switch (c) {
                case '\u20AC': b = 0x80; break; // €
                case '\u2026': b = 0x85; break; // …
                case '\u2018': b = 0x91; break; // ‘
                case '\u2019': b = 0x92; break; // ’
                case '\u201C': b = 0x93; break; // “
                case '\u201D': b = 0x94; break; // ”
                case '\u2022': b = 0x95; break; // •
                case '\u2013': b = 0x96; break; // –
                case '\u2014': b = 0x97; break; // —
                default: b = c <= 0xFF ? c : '?';
            }
            out.write(b);
        }
        return out.toByteArray();
    }

    private static String pdfEscape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' || c == '(' || c == ')') sb.append('\\');
            sb.append(c);
        }
        return sb.toString();
    }

    /**
     * PDF 1.4 válido, gerado em Java puro (sem biblioteca):
     * texto em Helvetica/WinAnsi (acentos via ISO-8859-1),
     * paginado, com xref e offsets corretos.
     */
    public static byte[] pdfReport(List<ExportData.Entry> entries,
                                   List<BodyEntry> body,
                                   List<CardioEntry> cardio,
                                   YearMonth month) {
        YearMonth ym = month == null ? YearMonth.now() : month;
        List<String> lines = pdfLines(entries, body, cardio, ym);
        int linesPerPage = 44;
        int pageCount = Math.max(1,
                (lines.size() + linesPerPage - 1) / linesPerPage);
        Charset latin1 = Charset.forName("ISO-8859-1");

        // Objetos: 1=Catalog, 2=Pages, 3=Font,
        // depois pares (Page, Contents) por página.
        List<byte[]> objects = new ArrayList<byte[]>();
        objects.add(("<< /Type /Catalog /Pages 2 0 R >>").getBytes(latin1));
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pageCount; i++) {
            if (i > 0) kids.append(' ');
            kids.append(4 + i * 2).append(" 0 R");
        }
        objects.add(("<< /Type /Pages /Kids [" + kids + "] /Count "
                + pageCount + " >>").getBytes(latin1));
        objects.add(("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica "
                + "/Encoding /WinAnsiEncoding >>").getBytes(latin1));

        for (int page = 0; page < pageCount; page++) {
            int contentId = 5 + page * 2;
            objects.add(("<< /Type /Page /Parent 2 0 R "
                    + "/MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 3 0 R >> >> "
                    + "/Contents " + contentId + " 0 R >>").getBytes(latin1));

            StringBuilder content = new StringBuilder();
            int from = page * linesPerPage;
            int to = Math.min(lines.size(), from + linesPerPage);
            int y = 800;
            for (int i = from; i < to; i++) {
                String line = lines.get(i);
                if (line.length() > 95) line = line.substring(0, 95);
                int size = i == 0 ? 17 : 11;
                if (line.length() > 0) {
                    content.append("BT /F1 ").append(size)
                            .append(" Tf 48 ").append(y).append(" Td (")
                            .append(pdfEscape(line)).append(") Tj ET\n");
                }
                y -= i == 0 ? 26 : 16;
            }
            byte[] stream = winAnsi(content.toString());
            ByteArrayOutputStream obj = new ByteArrayOutputStream();
            byte[] head = ("<< /Length " + stream.length + " >>\nstream\n")
                    .getBytes(latin1);
            byte[] tail = "\nendstream".getBytes(latin1);
            obj.write(head, 0, head.length);
            obj.write(stream, 0, stream.length);
            obj.write(tail, 0, tail.length);
            objects.add(obj.toByteArray());
        }

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        byte[] header = "%PDF-1.4\n".getBytes(latin1);
        pdf.write(header, 0, header.length);
        long[] offsets = new long[objects.size() + 1];
        for (int i = 0; i < objects.size(); i++) {
            offsets[i + 1] = pdf.size();
            byte[] open = ((i + 1) + " 0 obj\n").getBytes(latin1);
            byte[] close = "\nendobj\n".getBytes(latin1);
            pdf.write(open, 0, open.length);
            byte[] bodyBytes = objects.get(i);
            pdf.write(bodyBytes, 0, bodyBytes.length);
            pdf.write(close, 0, close.length);
        }
        long xrefPos = pdf.size();
        StringBuilder xref = new StringBuilder();
        xref.append("xref\n0 ").append(objects.size() + 1).append("\n");
        xref.append("0000000000 65535 f \n");
        for (int i = 1; i <= objects.size(); i++) {
            xref.append(String.format(Locale.US, "%010d 00000 n \n", offsets[i]));
        }
        xref.append("trailer\n<< /Size ").append(objects.size() + 1)
                .append(" /Root 1 0 R >>\nstartxref\n").append(xrefPos)
                .append("\n%%EOF\n");
        byte[] xrefBytes = xref.toString().getBytes(latin1);
        pdf.write(xrefBytes, 0, xrefBytes.length);
        return pdf.toByteArray();
    }

    // ---------- JSON ----------

    private static String jsonString(String s) {
        StringBuilder sb = new StringBuilder();
        sb.append('"');
        if (s != null) {
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"': sb.append("\\\""); break;
                    case '\\': sb.append("\\\\"); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    case '\b': sb.append("\\b"); break;
                    case '\f': sb.append("\\f"); break;
                    default:
                        if (c < 0x20) {
                            sb.append(String.format(Locale.US,
                                    "\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private static String jsonNum(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "0";
        if (v == Math.floor(v) && Math.abs(v) < 1e15) {
            return String.valueOf((long) v);
        }
        return Double.toString(v);
    }

    /**
     * Todos os dados em JSON válido (chaves em pt-BR):
     * {"app":"TreinoCalc","versao":19,"series":[...],
     *  "corpo":[...],"cardio":[...],"fichas":[...]}
     */
    public static String jsonData(List<ExportData.Entry> entries,
                                  List<BodyEntry> body,
                                  List<CardioEntry> cardio,
                                  List<Plan> plans) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"app\":\"TreinoCalc\",\"versao\":19,\"series\":[");
        boolean first = true;
        for (ExportData.Entry e : safeEntries(entries)) {
            if (!first) sb.append(',');
            first = false;
            String muscle = e.muscle != null && e.muscle.trim().length() > 0
                    ? e.muscle.trim() : muscleFor(e.exercise, null);
            sb.append("{\"data\":").append(jsonString(e.date))
                    .append(",\"hora\":").append(jsonString(e.time))
                    .append(",\"maquina\":").append(e.machine)
                    .append(",\"exercicio\":").append(jsonString(e.exercise))
                    .append(",\"grupoMuscular\":").append(jsonString(muscle))
                    .append(",\"pesoKg\":").append(jsonNum(e.weight))
                    .append(",\"repeticoes\":").append(e.reps)
                    .append(",\"volumeKg\":").append(jsonNum(e.volume))
                    .append(",\"rpe\":").append(jsonNum(e.rpe))
                    .append(",\"tecnica\":").append(jsonString(e.technique))
                    .append(",\"fcMedia\":").append(e.hrAvg)
                    .append(",\"fcMaxima\":").append(e.hrMax)
                    .append('}');
        }
        sb.append("],\"corpo\":[");
        first = true;
        if (body != null) {
            for (BodyEntry b : body) {
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"data\":").append(jsonString(b.date))
                        .append(",\"pesoKg\":").append(jsonNum(b.weightKg))
                        .append(",\"cinturaCm\":").append(jsonNum(b.waistCm))
                        .append(",\"bracoCm\":").append(jsonNum(b.armCm))
                        .append('}');
            }
        }
        sb.append("],\"cardio\":[");
        first = true;
        if (cardio != null) {
            for (CardioEntry c : cardio) {
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"data\":").append(jsonString(c.date))
                        .append(",\"hora\":").append(jsonString(c.time))
                        .append(",\"tipo\":").append(jsonString(c.type))
                        .append(",\"minutos\":").append(c.minutes)
                        .append(",\"distanciaKm\":").append(jsonNum(c.km))
                        .append(",\"kcal\":").append(jsonNum(c.kcal))
                        .append('}');
            }
        }
        sb.append("],\"fichas\":[");
        first = true;
        if (plans != null) {
            for (Plan plan : plans) {
                if (plan == null) continue;
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"nome\":").append(jsonString(plan.name))
                        .append(",\"itens\":[");
                boolean firstItem = true;
                if (plan.items != null) {
                    for (PlanItem item : plan.items) {
                        if (item == null) continue;
                        if (!firstItem) sb.append(',');
                        firstItem = false;
                        sb.append("{\"maquina\":").append(item.machine)
                                .append(",\"exercicio\":")
                                .append(jsonString(item.exercise))
                                .append(",\"seriesAlvo\":").append(item.targetSets)
                                .append(",\"repeticoesAlvo\":")
                                .append(item.targetReps)
                                .append('}');
                    }
                }
                sb.append("]}");
            }
        }
        sb.append("]}");
        return sb.toString();
    }


    // ---------- backup completo ----------

    public static class BackupFull {
        public List<ExportData.Entry> entries =
                new ArrayList<ExportData.Entry>();
        public List<BodyEntry> body = new ArrayList<BodyEntry>();
        public List<CardioEntry> cardio = new ArrayList<CardioEntry>();
        public List<Plan> plans = new ArrayList<Plan>();
        /** Linhas GROUP|/MACHINE|/EXERCISE| do cadastro (Registry);
         *  "" em backups antigos, sem cadastro. */
        public String registryText = "";
    }

    /**
     * Backup completo: o backup de séries do ExportData (cabeçalho
     * v2) seguido das linhas BODY, CARDIO e PLAN.
     */
    public static String backupFull(List<ExportData.Entry> entries,
                                    List<BodyEntry> body,
                                    List<CardioEntry> cardio,
                                    List<Plan> plans) {
        return backupFull(entries, body, cardio, plans, null);
    }

    /**
     * Backup completo com o cadastro de máquinas/grupos (v134):
     * registryText (Registry.serialize) é anexado ao final.
     * Null/vazio mantém o formato anterior, byte a byte.
     */
    public static String backupFull(List<ExportData.Entry> entries,
                                    List<BodyEntry> body,
                                    List<CardioEntry> cardio,
                                    List<Plan> plans,
                                    String registryText) {
        StringBuilder sb = new StringBuilder();
        sb.append(ExportData.toBackup(safeEntries(entries)));
        if (body != null) {
            for (BodyEntry b : body) {
                if (b != null) sb.append(bodyLine(b)).append("\n");
            }
        }
        if (cardio != null) {
            for (CardioEntry c : cardio) {
                if (c != null) sb.append(cardioLine(c)).append("\n");
            }
        }
        sb.append(serializePlans(plans));
        if (registryText != null && registryText.trim().length() > 0) {
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') {
                sb.append('\n');
            }
            // Só apara quebras das pontas: espaços dentro dos
            // campos do cadastro são dados.
            String reg = registryText;
            while (reg.startsWith("\n") || reg.startsWith("\r")) {
                reg = reg.substring(1);
            }
            while (reg.endsWith("\n") || reg.endsWith("\r")) {
                reg = reg.substring(0, reg.length() - 1);
            }
            sb.append(reg).append('\n');
        }
        return sb.toString();
    }

    /**
     * Lê um backup completo. Retorna null se o cabeçalho ou alguma
     * linha de série for inválida (nada deve mudar nesse caso).
     * Backups antigos v1 são aceitos, com as seções vazias.
     * Linhas BODY/CARDIO malformadas são ignoradas. As linhas
     * GROUP|/MACHINE|/EXERCISE| do cadastro são recolhidas em
     * registryText para o Registry.parse de quem chamou.
     */
    public static BackupFull parseBackupFull(String text) {
        List<ExportData.Entry> entries = ExportData.parseBackup(text);
        if (entries == null) return null;
        BackupFull result = new BackupFull();
        result.entries = entries;
        result.plans = parsePlans(text);

        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n')
                .split("\n");
        StringBuilder registrySb = new StringBuilder();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("GROUP|")
                    || line.startsWith("MACHINE|")
                    || line.startsWith("EXERCISE|")) {
                registrySb.append(line).append('\n');
            } else if (line.startsWith("BODY|")) {
                String[] p = line.split("\\|", -1);
                if (p.length != 5) continue;
                if (Stats.parseDate(p[1].trim()) == null) continue;
                try {
                    result.body.add(new BodyEntry(p[1].trim(),
                            Double.parseDouble(p[2].trim().replace(',', '.')),
                            Double.parseDouble(p[3].trim().replace(',', '.')),
                            Double.parseDouble(p[4].trim().replace(',', '.'))));
                } catch (NumberFormatException ignored) {
                    // linha malformada: pula
                }
            } else if (line.startsWith("CARDIO|")) {
                String[] p = line.split("\\|", -1);
                if (p.length != 7) continue;
                if (Stats.parseDate(p[1].trim()) == null) continue;
                try {
                    result.cardio.add(new CardioEntry(p[1].trim(),
                            p[2].trim(), p[3].trim(),
                            Integer.parseInt(p[4].trim()),
                            Double.parseDouble(p[5].trim().replace(',', '.')),
                            Double.parseDouble(p[6].trim().replace(',', '.'))));
                } catch (NumberFormatException ignored) {
                    // linha malformada: pula
                }
            }
        }
        Collections.sort(result.body, new Comparator<BodyEntry>() {
            public int compare(BodyEntry a, BodyEntry b) {
                return compareBody(a, b);
            }
        });
        Collections.sort(result.cardio, new Comparator<CardioEntry>() {
            public int compare(CardioEntry a, CardioEntry b) {
                return compareCardio(a, b);
            }
        });
        result.registryText = registrySb.toString();
        return result;
    }

    // ---------- mesclagens (restauração sem apagar) ----------

    /**
     * Une medidas por data sem apagar nada: valor existente
     * diferente de zero é mantido; campos zerados são preenchidos
     * com os valores que chegam. Não altera as listas recebidas.
     */
    public static List<BodyEntry> mergeBody(List<BodyEntry> existing,
                                            List<BodyEntry> incoming) {
        Map<String, BodyEntry> byDate = new TreeMap<String, BodyEntry>();
        List<List<BodyEntry>> sources = new ArrayList<List<BodyEntry>>();
        sources.add(existing);
        sources.add(incoming);
        for (List<BodyEntry> source : sources) {
            if (source == null) continue;
            for (BodyEntry b : source) {
                if (b == null || b.date == null || b.date.length() == 0) {
                    continue;
                }
                BodyEntry cur = byDate.get(b.date);
                if (cur == null) {
                    byDate.put(b.date, new BodyEntry(b.date, b.weightKg,
                            b.waistCm, b.armCm));
                } else {
                    if (cur.weightKg == 0) cur.weightKg = b.weightKg;
                    if (cur.waistCm == 0) cur.waistCm = b.waistCm;
                    if (cur.armCm == 0) cur.armCm = b.armCm;
                }
            }
        }
        return new ArrayList<BodyEntry>(byDate.values());
    }

    /**
     * Une sessões de cardio sem duplicar: mesma data, hora, tipo
     * (sem diferenciar maiúsculas) e minutos conta como a mesma
     * sessão, e a já existente é mantida. Não altera as listas
     * recebidas; resultado ordenado por data/hora.
     */
    public static List<CardioEntry> mergeCardio(List<CardioEntry> existing,
                                                List<CardioEntry> incoming) {
        List<CardioEntry> out = new ArrayList<CardioEntry>();
        Set<String> seen = new HashSet<String>();
        List<List<CardioEntry>> sources = new ArrayList<List<CardioEntry>>();
        sources.add(existing);
        sources.add(incoming);
        for (List<CardioEntry> source : sources) {
            if (source == null) continue;
            for (CardioEntry c : source) {
                if (c == null) continue;
                String key = c.date + "|" + c.time + "|"
                        + norm(c.type) + "|" + c.minutes;
                if (seen.contains(key)) continue;
                seen.add(key);
                out.add(new CardioEntry(c.date, c.time, c.type,
                        c.minutes, c.km, c.kcal));
            }
        }
        Collections.sort(out, new Comparator<CardioEntry>() {
            public int compare(CardioEntry a, CardioEntry b) {
                return compareCardio(a, b);
            }
        });
        return out;
    }
}
