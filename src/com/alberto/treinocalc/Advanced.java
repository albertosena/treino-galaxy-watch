package com.alberto.treinocalc;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Lógica pura (sem Android, Java 8) do roadmap v41-v100 do Treino,
 * em implementações simplificadas e reais sobre o modelo existente:
 * {@link ExportData.Entry} (date/time/machine/weight/reps/volume/
 * exercise/rpe/technique/muscle/hrAvg/hrMax), {@link Features.Plan},
 * {@link Features.PlanItem} e {@link Features.BodyEntry}.
 *
 * Tudo é determinístico (desempates explícitos), tolera histórico
 * vazio/null e textos voltados ao usuário são pt-BR com vírgula decimal.
 * Estimativas (1RM, calorias, fadiga, projeções) documentam a fórmula
 * e são ordem de grandeza, não prescrição.
 */
public class Advanced {

    private Advanced() {
    }

    // ---------- utilidades ----------

    private static List<ExportData.Entry> safe(List<ExportData.Entry> entries) {
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>();
        if (entries != null) {
            for (ExportData.Entry e : entries) if (e != null) out.add(e);
        }
        return out;
    }

    /** Minúsculas, sem acentos. */
    static String norm(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim(), Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            int t = Character.getType(c);
            if (t == Character.NON_SPACING_MARK
                    || t == Character.COMBINING_SPACING_MARK
                    || t == Character.ENCLOSING_MARK) continue;
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString().trim();
    }

    private static String fmt(double v) {
        return ExportData.fmtCsv(Math.round(v * 10.0) / 10.0);
    }

    private static String label(ExportData.Entry e) {
        return e.exercise != null && e.exercise.trim().length() > 0
                ? e.exercise.trim() : "Máq. " + e.machine;
    }

    private static String keyOf(ExportData.Entry e) {
        return e.machine + "|" + norm(label(e));
    }

    private static List<ExportData.Entry> sorted(List<ExportData.Entry> entries) {
        List<ExportData.Entry> out = safe(entries);
        Collections.sort(out, new Comparator<ExportData.Entry>() {
            public int compare(ExportData.Entry a, ExportData.Entry b) {
                int c = String.valueOf(a.date).compareTo(String.valueOf(b.date));
                if (c != 0) return c;
                c = String.valueOf(a.time).compareTo(String.valueOf(b.time));
                if (c != 0) return c;
                c = a.machine - b.machine;
                return c != 0 ? c : label(a).compareTo(label(b));
            }
        });
        return out;
    }

    private static List<ExportData.Entry> forExercise(
            List<ExportData.Entry> entries, String exercise) {
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>();
        String wanted = norm(exercise);
        for (ExportData.Entry e : safe(entries)) {
            if (wanted.length() == 0 || norm(label(e)).equals(wanted)
                    || norm(e.exercise).equals(wanted)) out.add(e);
        }
        return sorted(out);
    }

    /** Regressão linear simples: retorna {inclinação/dia, intercepto, R²}. */
    private static double[] regression(List<Double> xs, List<Double> ys) {
        int n = xs.size();
        if (n < 2) return new double[]{0, n == 1 ? ys.get(0) : 0, 0};
        double mx = 0, my = 0;
        for (int i = 0; i < n; i++) { mx += xs.get(i); my += ys.get(i); }
        mx /= n; my /= n;
        double sxy = 0, sxx = 0, syy = 0;
        for (int i = 0; i < n; i++) {
            double dx = xs.get(i) - mx, dy = ys.get(i) - my;
            sxy += dx * dy; sxx += dx * dx; syy += dy * dy;
        }
        if (sxx == 0) return new double[]{0, my, 0};
        double slope = sxy / sxx;
        double r2 = syy == 0 ? 1 : (sxy * sxy) / (sxx * syy);
        return new double[]{slope, my - slope * mx, Math.max(0, Math.min(1, r2))};
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static String signed(double v, String unit) {
        return (v > 0 ? "+" : v < 0 ? "-" : "") + fmt(Math.abs(v)) + unit;
    }

    // ---------- objetivo ----------

    public enum Goal { FORCA, HIPERTROFIA, RESISTENCIA, EMAGRECIMENTO }

    /** Aceita pt/en ("força", "strength", "hipertrofia", "hypertrophy",
     *  "resistência", "endurance", "emagrecimento", "fat loss"...).
     *  Desconhecido/null = HIPERTROFIA. */
    public static Goal parseGoal(String text) {
        String n = norm(text);
        if (n.contains("forc") || n.contains("strength") || n.contains("power")) {
            return Goal.FORCA;
        }
        if (n.contains("resist") || n.contains("endurance")) return Goal.RESISTENCIA;
        if (n.contains("emagrec") || n.contains("perda") || n.contains("perder")
                || n.contains("fat")
                || n.contains("defin")) return Goal.EMAGRECIMENTO;
        return Goal.HIPERTROFIA;
    }

    public static String goalLabel(Goal goal) {
        if (goal == Goal.FORCA) return "Força";
        if (goal == Goal.RESISTENCIA) return "Resistência";
        if (goal == Goal.EMAGRECIMENTO) return "Emagrecimento";
        return "Hipertrofia";
    }

    // ---------- favoritos e recentes ----------

    public static class Favorite {
        public int machine;
        public String exercise = "";
        public int sets;
        public int days;
        public String lastDate = "";
        public double totalVolume;
        public double maxWeight;
    }

    private static List<Favorite> aggregate(List<ExportData.Entry> entries) {
        Map<String, Favorite> map = new LinkedHashMap<String, Favorite>();
        Map<String, Set<String>> days = new HashMap<String, Set<String>>();
        for (ExportData.Entry e : sorted(entries)) {
            String k = keyOf(e);
            Favorite f = map.get(k);
            if (f == null) {
                f = new Favorite();
                f.machine = e.machine;
                f.exercise = label(e);
                map.put(k, f);
                days.put(k, new HashSet<String>());
            }
            f.sets++;
            f.totalVolume += e.volume;
            if (e.weight > f.maxWeight) f.maxWeight = e.weight;
            if (e.date != null && e.date.compareTo(f.lastDate) > 0) {
                f.lastDate = e.date;
            }
            days.get(k).add(String.valueOf(e.date));
        }
        for (Map.Entry<String, Favorite> e : map.entrySet()) {
            e.getValue().days = days.get(e.getKey()).size();
        }
        return new ArrayList<Favorite>(map.values());
    }

    /** Mais treinados: séries desc, dias desc, último treino desc, nome. */
    public static List<Favorite> favorites(List<ExportData.Entry> entries, int limit) {
        List<Favorite> out = aggregate(entries);
        Collections.sort(out, new Comparator<Favorite>() {
            public int compare(Favorite a, Favorite b) {
                int c = b.sets - a.sets;
                if (c != 0) return c;
                c = b.days - a.days;
                if (c != 0) return c;
                c = b.lastDate.compareTo(a.lastDate);
                return c != 0 ? c : a.exercise.compareTo(b.exercise);
            }
        });
        return limit > 0 && out.size() > limit
                ? new ArrayList<Favorite>(out.subList(0, limit)) : out;
    }

    /** Exercícios distintos pelo treino mais recente primeiro. */
    public static List<Favorite> recents(List<ExportData.Entry> entries, int limit) {
        List<Favorite> out = aggregate(entries);
        Collections.sort(out, new Comparator<Favorite>() {
            public int compare(Favorite a, Favorite b) {
                int c = b.lastDate.compareTo(a.lastDate);
                if (c != 0) return c;
                c = b.sets - a.sets;
                return c != 0 ? c : a.exercise.compareTo(b.exercise);
            }
        });
        return limit > 0 && out.size() > limit
                ? new ArrayList<Favorite>(out.subList(0, limit)) : out;
    }

    // ---------- descanso ----------

    public static class RestAdvice {
        public int seconds;
        public String text = "";
    }

    /** Descanso base por objetivo, em segundos. */
    public static int restForGoal(Goal goal) {
        if (goal == Goal.FORCA) return 180;
        if (goal == Goal.RESISTENCIA) return 45;
        if (goal == Goal.EMAGRECIMENTO) return 60;
        return 90;
    }

    private static boolean isCompound(String exercise) {
        String n = norm(exercise);
        String[] words = {"agachamento", "terra", "leg press", "supino",
                "remada", "puxada", "desenvolvimento", "barra fixa", "stiff"};
        for (String w : words) if (n.contains(w)) return true;
        return false;
    }

    /**
     * Descanso adaptativo: base do objetivo, +30s em exercício composto,
     * RPE >= 9: +60s; >= 8: +30s; 0 < RPE <= 6: -15s (mínimo 30s).
     * Se rpe <= 0, usa o RPE médio recente do exercício no histórico.
     */
    public static RestAdvice adaptiveRest(List<ExportData.Entry> entries,
                                          String exercise, double rpe, Goal goal) {
        double usedRpe = rpe;
        if (usedRpe <= 0) {
            double sum = 0;
            int n = 0;
            for (ExportData.Entry e : forExercise(entries, exercise)) {
                if (e.rpe > 0) { sum += e.rpe; n++; }
            }
            if (n > 0) usedRpe = sum / n;
        }
        int seconds = restForGoal(goal);
        StringBuilder why = new StringBuilder("base de ")
                .append(goalLabel(goal).toLowerCase()).append(" (")
                .append(seconds).append("s)");
        if (isCompound(exercise)) {
            seconds += 30;
            why.append(", +30s por ser composto");
        }
        if (usedRpe >= 9) { seconds += 60; why.append(", +60s pelo RPE alto"); }
        else if (usedRpe >= 8) { seconds += 30; why.append(", +30s pelo RPE"); }
        else if (usedRpe > 0 && usedRpe <= 6) {
            seconds -= 15;
            why.append(", -15s pelo RPE baixo");
        }
        seconds = Math.max(30, seconds);
        RestAdvice a = new RestAdvice();
        a.seconds = seconds;
        a.text = "Descanse " + seconds + "s (" + why + ").";
        return a;
    }

    // ---------- progressão configurável ----------

    public static class ProgressionRule {
        public double stepKg = 2.5;
        public int repMin = 8;
        public int repMax = 12;

        public ProgressionRule() {
        }

        public ProgressionRule(double stepKg, int repMin, int repMax) {
            this.stepKg = stepKg > 0 ? stepKg : 2.5;
            this.repMin = repMin > 0 ? repMin : 8;
            this.repMax = repMax >= this.repMin ? repMax : this.repMin;
        }

        public static ProgressionRule forGoal(Goal goal) {
            if (goal == Goal.FORCA) return new ProgressionRule(2.5, 3, 6);
            if (goal == Goal.RESISTENCIA) return new ProgressionRule(1.25, 15, 20);
            if (goal == Goal.EMAGRECIMENTO) return new ProgressionRule(1.25, 12, 15);
            return new ProgressionRule(2.5, 8, 12);
        }
    }

    public static class Progression {
        public boolean found;
        public double weight;
        public int reps;
        /** "subir", "manter", "+1 rep", "reduzir" ou "sem histórico". */
        public String action = "sem histórico";
        public String text = "";
    }

    /**
     * Progressão dupla configurável sobre a última série do último dia
     * (máquina + exercício, como Features.suggestion):
     * reps >= repMax e RPE < 9,5: +stepKg e volta a repMin;
     * RPE >= 10 e reps < repMin: -10% (arredondado ao step);
     * RPE >= 9,5: manter; senão mesmo peso e +1 rep até repMax.
     */
    public static Progression progression(List<ExportData.Entry> entries,
                                          int machine, String exercise,
                                          ProgressionRule rule) {
        ProgressionRule r = rule == null ? new ProgressionRule() : rule;
        Progression p = new Progression();
        p.reps = r.repMin;
        // v144: progressão é do exercício, sem herdar da máquina.
        List<ExportData.Entry> pool = Features.entriesForExercise(
                entries, machine, exercise);
        pool = sorted(pool);
        if (pool.isEmpty()) {
            p.text = "Sem histórico neste exercício ainda: comece leve, "
                    + r.repMin + "-" + r.repMax + " repetições.";
            return p;
        }
        ExportData.Entry last = pool.get(pool.size() - 1);
        p.found = true;
        String lastDesc = "Última vez: " + fmt(last.weight) + " kg × "
                + last.reps + " (" + ExportData.fmtDateBr(last.date) + "). ";
        if (last.rpe >= 10 && last.reps < r.repMin) {
            double reduced = Math.max(r.stepKg,
                    Math.round(last.weight * 0.9 / r.stepKg) * r.stepKg);
            p.weight = reduced;
            p.reps = r.repMin;
            p.action = "reduzir";
            p.text = lastDesc + "RPE máximo abaixo da faixa: reduza para "
                    + fmt(reduced) + " kg × " + r.repMin + " (deload leve).";
        } else if (last.reps >= r.repMax && last.rpe < 9.5) {
            p.weight = last.weight + r.stepKg;
            p.reps = r.repMin;
            p.action = "subir";
            p.text = lastDesc + "Topo da faixa (" + r.repMax + "): suba para "
                    + fmt(p.weight) + " kg (+" + fmt(r.stepKg) + " kg) × "
                    + r.repMin + ".";
        } else if (last.rpe >= 9.5) {
            p.weight = last.weight;
            p.reps = last.reps;
            p.action = "manter";
            p.text = lastDesc + "RPE " + fmt(last.rpe) + ": mantenha "
                    + fmt(last.weight) + " kg × " + last.reps + " para consolidar.";
        } else {
            p.weight = last.weight;
            p.reps = Math.min(r.repMax, last.reps + 1);
            p.action = "+1 rep";
            p.text = lastDesc + "Mantenha " + fmt(last.weight)
                    + " kg e busque " + p.reps + " repetições (faixa "
                    + r.repMin + "-" + r.repMax + ").";
        }
        return p;
    }

    // ---------- platô e periodização ----------

    public static class Plateau {
        public String exercise = "";
        public boolean plateau;
        public int sessions;
        public double bestWeight;
        public long spanDays;
        public String text = "";
    }

    /**
     * Platô: com pelo menos minSessions sessões (padrão 4), o melhor
     * peso das 3 sessões mais recentes não superou o melhor peso das
     * sessões anteriores.
     */
    public static Plateau detectPlateau(List<ExportData.Entry> entries,
                                        String exercise, int minSessions) {
        Plateau p = new Plateau();
        p.exercise = exercise == null ? "" : exercise.trim();
        int need = minSessions >= 4 ? minSessions : 4;
        Map<String, Double> bestByDay = new TreeMap<String, Double>();
        for (ExportData.Entry e : forExercise(entries, exercise)) {
            if (Stats.parseDate(e.date) == null) continue;
            Double cur = bestByDay.get(e.date);
            if (cur == null || e.weight > cur) bestByDay.put(e.date, e.weight);
            if (e.weight > p.bestWeight) p.bestWeight = e.weight;
        }
        p.sessions = bestByDay.size();
        if (p.sessions == 0) {
            p.text = "Sem histórico de " + p.exercise + " para avaliar platô.";
            return p;
        }
        List<String> dates = new ArrayList<String>(bestByDay.keySet());
        p.spanDays = ChronoUnit.DAYS.between(
                Stats.parseDate(dates.get(0)),
                Stats.parseDate(dates.get(dates.size() - 1)));
        if (p.sessions < need) {
            p.text = "Ainda são só " + p.sessions + " sessões de " + p.exercise
                    + "; platô só dá para avaliar com " + need + " ou mais.";
            return p;
        }
        double recentBest = 0, beforeBest = 0;
        for (int i = 0; i < dates.size(); i++) {
            double w = bestByDay.get(dates.get(i));
            if (i >= dates.size() - 3) recentBest = Math.max(recentBest, w);
            else beforeBest = Math.max(beforeBest, w);
        }
        p.plateau = recentBest <= beforeBest;
        p.text = p.plateau
                ? "Platô em " + p.exercise + ": melhor peso das últimas 3 sessões ("
                + fmt(recentBest) + " kg) não passou do anterior ("
                + fmt(beforeBest) + " kg). Considere deload, variar repetições "
                + "ou trocar o exercício por algumas semanas."
                : "Sem platô em " + p.exercise + ": você evoluiu para "
                + fmt(recentBest) + " kg nas últimas sessões.";
        return p;
    }

    /** Exercícios em platô, ordenados pelo nome. */
    public static List<Plateau> plateaus(List<ExportData.Entry> entries) {
        Set<String> names = new HashSet<String>();
        for (ExportData.Entry e : safe(entries)) names.add(label(e));
        List<Plateau> out = new ArrayList<Plateau>();
        for (String name : names) {
            Plateau p = detectPlateau(entries, name, 4);
            if (p.plateau) out.add(p);
        }
        Collections.sort(out, new Comparator<Plateau>() {
            public int compare(Plateau a, Plateau b) {
                return a.exercise.compareTo(b.exercise);
            }
        });
        return out;
    }

    public static class PeriodPhase {
        public int weekIndex;       // 0 = primeira semana do ciclo
        public String phase = "";   // carga | choque | deload
        public int loadPercent;     // % sugerido da carga normal
        public String text = "";
    }

    /** Ciclo de 4 semanas: carga, carga, choque, deload (repete). */
    public static PeriodPhase periodization(int weekIndex) {
        PeriodPhase p = new PeriodPhase();
        p.weekIndex = ((weekIndex % 4) + 4) % 4;
        if (p.weekIndex == 2) {
            p.phase = "choque";
            p.loadPercent = 105;
            p.text = "Semana de choque: tente +5% de carga ou +1 série, "
                    + "sem ir à falha em tudo.";
        } else if (p.weekIndex == 3) {
            p.phase = "deload";
            p.loadPercent = 60;
            p.text = "Semana de deload: cerca de 60% da carga e metade "
                    + "das séries para recuperar.";
        } else {
            p.phase = "carga";
            p.loadPercent = p.weekIndex == 0 ? 95 : 100;
            p.text = "Semana de carga: progressão normal, "
                    + p.loadPercent + "% da carga de referência.";
        }
        return p;
    }

    /** Fase contando semanas inteiras desde o início do ciclo. */
    public static PeriodPhase periodizationFrom(LocalDate cycleStart, LocalDate today) {
        LocalDate start = cycleStart == null ? LocalDate.now() : cycleStart;
        LocalDate ref = today == null ? LocalDate.now() : today;
        long weeks = ChronoUnit.DAYS.between(Stats.weekStart(start),
                Stats.weekStart(ref)) / 7;
        return periodization((int) weeks);
    }

    // ---------- 1RM ----------

    /** 1RM estimado (Epley): peso × (1 + reps/30). reps=1 retorna o peso. */
    public static double estimate1Rm(double weight, int reps) {
        if (weight <= 0 || reps <= 0) return 0;
        if (reps == 1) return weight;
        return weight * (1.0 + reps / 30.0);
    }

    public static class OneRmTrend {
        public String exercise = "";
        public boolean found;
        public double current1Rm;
        public double slopeKgPerWeek;
        /** 0..1: cresce com nº de sessões e com o ajuste (R²) da reta. */
        public double confidence;
        public int sessions;
        public String text = "";
    }

    /** Tendência do melhor 1RM estimado por sessão (regressão linear). */
    public static OneRmTrend oneRmTrend(List<ExportData.Entry> entries,
                                        String exercise) {
        OneRmTrend t = new OneRmTrend();
        t.exercise = exercise == null ? "" : exercise.trim();
        Map<String, Double> bestByDay = new TreeMap<String, Double>();
        for (ExportData.Entry e : forExercise(entries, exercise)) {
            if (Stats.parseDate(e.date) == null) continue;
            double rm = estimate1Rm(e.weight, e.reps);
            Double cur = bestByDay.get(e.date);
            if (cur == null || rm > cur) bestByDay.put(e.date, rm);
        }
        t.sessions = bestByDay.size();
        if (t.sessions == 0) {
            t.text = "Sem histórico de " + t.exercise + " para estimar 1RM.";
            return t;
        }
        t.found = true;
        List<String> dates = new ArrayList<String>(bestByDay.keySet());
        LocalDate first = Stats.parseDate(dates.get(0));
        List<Double> xs = new ArrayList<Double>();
        List<Double> ys = new ArrayList<Double>();
        for (String d : dates) {
            xs.add((double) ChronoUnit.DAYS.between(first, Stats.parseDate(d)));
            ys.add(bestByDay.get(d));
        }
        t.current1Rm = ys.get(ys.size() - 1);
        double[] reg = regression(xs, ys);
        t.slopeKgPerWeek = reg[0] * 7.0;
        double byCount = Math.min(1.0, t.sessions / 8.0);
        t.confidence = t.sessions < 2 ? 0.2
                : clamp(0.25 + 0.45 * byCount + 0.3 * reg[2], 0, 0.95);
        t.text = "1RM estimado de " + t.exercise + ": " + fmt(t.current1Rm)
                + " kg, tendência de " + signed(t.slopeKgPerWeek, " kg/semana")
                + " (" + t.sessions + " sessões, confiança "
                + Math.round(t.confidence * 100) + "%).";
        return t;
    }

    // ---------- alertas de volume por grupo ----------

    public static class MuscleAlert {
        public String muscle = "";
        public int sets;
        public double volume;
        /** "baixo", "ok" ou "alto". */
        public String level = "ok";
        public String text = "";
    }

    /**
     * Séries por grupo muscular nos últimos windowDays dias (inclui ref).
     * Abaixo de lowSets = "baixo"; acima de highSets = "alto".
     * Inclui grupos zerados; ordenado por séries desc, nome.
     */
    public static List<MuscleAlert> muscleVolumeAlerts(
            List<ExportData.Entry> entries, LocalDate ref, int windowDays,
            int lowSets, int highSets) {
        LocalDate end = ref == null ? LocalDate.now() : ref;
        int window = windowDays > 0 ? windowDays : 7;
        LocalDate start = end.minusDays(window - 1);
        int low = lowSets > 0 ? lowSets : 4;
        int high = highSets >= low ? highSets : 20;
        Map<String, MuscleAlert> map = new LinkedHashMap<String, MuscleAlert>();
        for (String muscle : Features.MUSCLES) {
            MuscleAlert a = new MuscleAlert();
            a.muscle = muscle;
            map.put(muscle, a);
        }
        for (ExportData.Entry e : safe(entries)) {
            LocalDate d = Stats.parseDate(e.date);
            if (d == null || d.isBefore(start) || d.isAfter(end)) continue;
            String muscle = e.muscle != null && e.muscle.trim().length() > 0
                    ? e.muscle.trim() : Features.muscleFor(e.exercise, null);
            MuscleAlert a = map.get(muscle);
            if (a == null) {
                a = new MuscleAlert();
                a.muscle = muscle;
                map.put(muscle, a);
            }
            a.sets++;
            a.volume += e.volume;
        }
        List<MuscleAlert> out = new ArrayList<MuscleAlert>(map.values());
        for (MuscleAlert a : out) {
            if (a.sets < low) {
                a.level = "baixo";
                a.text = a.muscle + ": só " + a.sets + " séries em " + window
                        + " dias (mínimo sugerido " + low + ").";
            } else if (a.sets > high) {
                a.level = "alto";
                a.text = a.muscle + ": " + a.sets + " séries em " + window
                        + " dias (acima de " + high + "); cuidado com recuperação.";
            } else {
                a.level = "ok";
                a.text = a.muscle + ": " + a.sets + " séries em " + window
                        + " dias, dentro da faixa.";
            }
        }
        Collections.sort(out, new Comparator<MuscleAlert>() {
            public int compare(MuscleAlert a, MuscleAlert b) {
                int c = b.sets - a.sets;
                return c != 0 ? c : a.muscle.compareTo(b.muscle);
            }
        });
        return out;
    }

    // ---------- previsão de recorde / meta ----------

    public static class RecordForecast {
        public String exercise = "";
        public boolean found;
        public double currentBest;
        public double suggestedGoal;
        /** -1 = sem tendência positiva para estimar. */
        public int estimatedWeeks = -1;
        public String text = "";
    }

    /**
     * Meta sugerida = próximo múltiplo de 2,5 kg acima do recorde.
     * Prazo pela inclinação do melhor peso por sessão (regressão).
     */
    public static RecordForecast recordForecast(List<ExportData.Entry> entries,
                                                String exercise) {
        RecordForecast f = new RecordForecast();
        f.exercise = exercise == null ? "" : exercise.trim();
        Map<String, Double> bestByDay = new TreeMap<String, Double>();
        for (ExportData.Entry e : forExercise(entries, exercise)) {
            if (Stats.parseDate(e.date) == null) continue;
            Double cur = bestByDay.get(e.date);
            if (cur == null || e.weight > cur) bestByDay.put(e.date, e.weight);
            if (e.weight > f.currentBest) f.currentBest = e.weight;
        }
        if (bestByDay.isEmpty()) {
            f.suggestedGoal = 2.5;
            f.text = "Sem histórico de " + f.exercise
                    + ": registre a primeira sessão para definir uma meta.";
            return f;
        }
        f.found = true;
        f.suggestedGoal = (Math.floor(f.currentBest / 2.5) + 1) * 2.5;
        List<String> dates = new ArrayList<String>(bestByDay.keySet());
        LocalDate first = Stats.parseDate(dates.get(0));
        List<Double> xs = new ArrayList<Double>();
        List<Double> ys = new ArrayList<Double>();
        for (String d : dates) {
            xs.add((double) ChronoUnit.DAYS.between(first, Stats.parseDate(d)));
            ys.add(bestByDay.get(d));
        }
        double slopePerWeek = regression(xs, ys)[0] * 7.0;
        if (slopePerWeek > 0.01) {
            f.estimatedWeeks = Math.max(1, (int) Math.ceil(
                    (f.suggestedGoal - f.currentBest) / slopePerWeek));
        }
        f.text = "Recorde de " + f.exercise + ": " + fmt(f.currentBest)
                + " kg. Meta sugerida: " + fmt(f.suggestedGoal) + " kg"
                + (f.estimatedWeeks > 0
                ? ", em cerca de " + f.estimatedWeeks + " semana(s) no ritmo atual."
                : "; sem tendência de alta recente para estimar prazo.");
        return f;
    }

    // ---------- fadiga ----------

    public static class Fatigue {
        public double score;        // 0..100
        public String level = "sem dados"; // leve | moderada | alta | sem dados
        public int sets;
        public double volume;
        public double avgRpe;       // 0 = não informado
        public int avgHr;           // 0 = sem sensor
        public String text = "";
    }

    /**
     * Fadiga dos últimos 7 dias (inclui ref), fórmula transparente:
     * RPE médio/10 × 50 (sem RPE, assume 7) + séries/20 (teto 1) × 30
     * + FC média acima de 100 bpm (teto 180) × 20. Total 0-100.
     */
    public static Fatigue fatigue(List<ExportData.Entry> entries, LocalDate ref) {
        Fatigue f = new Fatigue();
        LocalDate end = ref == null ? LocalDate.now() : ref;
        LocalDate start = end.minusDays(6);
        double rpeSum = 0;
        int rpeN = 0;
        long hrSum = 0;
        int hrN = 0;
        for (ExportData.Entry e : safe(entries)) {
            LocalDate d = Stats.parseDate(e.date);
            if (d == null || d.isBefore(start) || d.isAfter(end)) continue;
            f.sets++;
            f.volume += e.volume;
            if (e.rpe > 0) { rpeSum += e.rpe; rpeN++; }
            if (e.hrAvg > 0) { hrSum += e.hrAvg; hrN++; }
        }
        if (f.sets == 0) {
            f.text = "Sem treinos nos últimos 7 dias: fadiga zerada.";
            return f;
        }
        f.avgRpe = rpeN > 0 ? rpeSum / rpeN : 0;
        f.avgHr = hrN > 0 ? (int) Math.round((double) hrSum / hrN) : 0;
        double rpePart = (f.avgRpe > 0 ? f.avgRpe : 7) / 10.0 * 50;
        double volumePart = Math.min(1.0, f.sets / 20.0) * 30;
        double hrPart = f.avgHr > 0
                ? clamp((f.avgHr - 100) / 80.0, 0, 1) * 20 : 0;
        f.score = clamp(rpePart + volumePart + hrPart, 0, 100);
        f.level = f.score >= 70 ? "alta" : f.score >= 45 ? "moderada" : "leve";
        f.text = "Fadiga " + f.level + " (" + Math.round(f.score) + "/100): "
                + f.sets + " séries e " + fmt(f.volume) + " kg em 7 dias"
                + (f.avgRpe > 0 ? ", RPE médio " + fmt(f.avgRpe) : "")
                + (f.avgHr > 0 ? ", FC média " + f.avgHr + " bpm" : "")
                + (f.score >= 70 ? ". Considere um deload ou um dia leve." : ".");
        return f;
    }

    // ---------- relatório de evolução ----------

    /** Relatório pt-BR do período, comparado ao período anterior de
     *  mesma duração. */
    public static String evolutionReport(List<ExportData.Entry> entries,
                                         LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (start.isAfter(end)) { LocalDate tmp = start; start = end; end = tmp; }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        List<ExportData.Entry> cur = Stats.inRange(safe(entries), start, end);
        List<ExportData.Entry> prev = Stats.inRange(safe(entries),
                start.minusDays(days), start.minusDays(1));
        StringBuilder sb = new StringBuilder();
        sb.append("Evolução de ").append(ExportData.fmtDateBr(start.toString()))
                .append(" a ").append(ExportData.fmtDateBr(end.toString()))
                .append("\n");
        if (cur.isEmpty()) {
            sb.append("Sem treinos no período.");
            return sb.toString();
        }
        double volume = 0, prevVolume = 0;
        Set<String> trainDays = new HashSet<String>();
        for (ExportData.Entry e : cur) { volume += e.volume; trainDays.add(e.date); }
        for (ExportData.Entry e : prev) prevVolume += e.volume;
        sb.append("Dias de treino: ").append(trainDays.size())
                .append(" · Séries: ").append(cur.size())
                .append(" · Volume: ").append(fmt(volume)).append(" kg");
        if (prevVolume > 0) {
            double pct = (volume - prevVolume) / prevVolume * 100;
            sb.append(" (").append(signed(Math.round(pct * 10) / 10.0, "%"))
                    .append(" vs período anterior)");
        }
        sb.append("\n");
        List<Favorite> favs = favorites(cur, 1);
        if (!favs.isEmpty()) {
            sb.append("Exercício mais treinado: ").append(favs.get(0).exercise)
                    .append(" (").append(favs.get(0).sets).append(" séries, recorde ")
                    .append(fmt(favs.get(0).maxWeight)).append(" kg)\n");
        }
        LinkedHashMap<String, Double> byMuscle = Features.volumeByMuscle(cur, null);
        if (!byMuscle.isEmpty()) {
            Map.Entry<String, Double> top = byMuscle.entrySet().iterator().next();
            sb.append("Grupo com maior volume: ").append(top.getKey())
                    .append(" (").append(fmt(top.getValue())).append(" kg)\n");
        }
        List<Plateau> stuck = plateaus(cur);
        sb.append(stuck.isEmpty()
                ? "Nenhum platô detectado no período."
                : "Platô detectado em: " + joinPlateaus(stuck) + ".");
        return sb.toString();
    }

    private static String joinPlateaus(List<Plateau> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(list.get(i).exercise);
        }
        return sb.toString();
    }

    // ---------- treinador por regras (Q&A) ----------

    /**
     * Resposta por palavras-chave sobre o histórico (sem IA externa):
     * recorde, volume, semana, platô, próximo treino, grupo muscular,
     * descanso, fadiga, meta, calorias, favorito, frequência, ajuda.
     * Se a pergunta citar um exercício conhecido, responde sobre ele.
     */
    public static String trainerAnswer(List<ExportData.Entry> entries,
                                       String question, LocalDate today) {
        LocalDate ref = today == null ? LocalDate.now() : today;
        List<ExportData.Entry> all = safe(entries);
        String q = norm(question);
        if (all.isEmpty()) {
            return "Ainda não há treinos registrados. Registre a primeira "
                    + "série e eu passo a responder sobre recordes, volume e evolução.";
        }
        String mentioned = null;
        for (Favorite f : favorites(all, 0)) {
            if (q.contains(norm(f.exercise))) { mentioned = f.exercise; break; }
        }
        if (q.contains("plato") || q.contains("travado") || q.contains("estagnado")) {
            if (mentioned != null) return detectPlateau(all, mentioned, 4).text;
            List<Plateau> stuck = plateaus(all);
            return stuck.isEmpty()
                    ? "Nenhum exercício em platô no momento. Continue a progressão."
                    : "Platô detectado em: " + joinPlateaus(stuck)
                    + ". Considere deload ou variar as repetições.";
        }
        if (q.contains("recorde") || q.contains("maximo") || q.contains("1rm")) {
            if (mentioned != null) {
                return recordForecast(all, mentioned).text + " "
                        + oneRmTrend(all, mentioned).text;
            }
            Favorite best = null;
            for (Favorite f : favorites(all, 0)) {
                if (best == null || f.maxWeight > best.maxWeight) best = f;
            }
            return "Seu maior peso é " + fmt(best.maxWeight) + " kg em "
                    + best.exercise + ". Pergunte \"recorde do "
                    + best.exercise.toLowerCase() + "\" para detalhes.";
        }
        if (q.contains("proximo") || q.contains("treinar hoje")
                || q.contains("o que treino") || q.contains("sugest")) {
            List<MuscleAlert> alerts = muscleVolumeAlerts(all, ref, 7, 4, 20);
            MuscleAlert lowest = alerts.get(alerts.size() - 1);
            List<Favorite> recent = recents(all, 1);
            return "Sugestão: priorize " + lowest.muscle + " (só "
                    + lowest.sets + " séries nos últimos 7 dias)."
                    + (recent.isEmpty() ? ""
                    : " Último treino foi " + recent.get(0).exercise + " em "
                    + ExportData.fmtDateBr(recent.get(0).lastDate) + ".");
        }
        if (q.contains("grupo") || q.contains("musculo") || q.contains("muscular")) {
            LinkedHashMap<String, Double> byMuscle =
                    Features.volumeByMuscle(all, null);
            StringBuilder sb = new StringBuilder("Volume por grupo muscular: ");
            boolean first = true;
            for (Map.Entry<String, Double> e : byMuscle.entrySet()) {
                if (!first) sb.append("; ");
                first = false;
                sb.append(e.getKey()).append(" ").append(fmt(e.getValue()))
                        .append(" kg");
            }
            return sb.append(".").toString();
        }
        if (q.contains("semana")) {
            Stats.WeekSummary w = Stats.weekSummary(all, ref);
            String pct = "";
            double change = Stats.percentChange(w.totalVolume, w.prevTotalVolume);
            if (!Double.isNaN(change)) {
                pct = " (" + signed(Math.round(change * 10) / 10.0, "%")
                        + " vs semana anterior)";
            }
            return "Nesta semana: " + w.totalSets + " séries, "
                    + fmt(w.totalVolume) + " kg de volume em "
                    + Features.trainingDaysInWeek(all, ref) + " dia(s)" + pct + ".";
        }
        if (q.contains("volume")) {
            double total = 0;
            for (ExportData.Entry e : all) total += e.volume;
            return "Volume total registrado: " + fmt(total) + " kg em "
                    + all.size() + " séries e " + ExportData.dayCount(all)
                    + " dia(s) de treino.";
        }
        if (q.contains("descanso") || q.contains("descansar")
                || q.contains("intervalo")) {
            return adaptiveRest(all, mentioned == null ? "" : mentioned,
                    0, Goal.HIPERTROFIA).text
                    + " Para força, " + restForGoal(Goal.FORCA)
                    + "s; resistência, " + restForGoal(Goal.RESISTENCIA) + "s.";
        }
        if (q.contains("fadiga") || q.contains("cansado") || q.contains("cansaco")) {
            return fatigue(all, ref).text;
        }
        if (q.contains("meta") || q.contains("objetivo")) {
            String target = mentioned;
            if (target == null) {
                List<Favorite> favs = favorites(all, 1);
                target = favs.isEmpty() ? "" : favs.get(0).exercise;
            }
            return recordForecast(all, target).text;
        }
        if (q.contains("caloria") || q.contains("kcal")) {
            return "Estimativa grosseira: uma sessão de 60 min a FC média "
                    + "de 120 bpm gasta cerca de "
                    + Math.round(calorieEstimate(60, 120, 80, 30, true))
                    + " kcal (fórmula de Keytel, 80 kg). Ajuste peso/FC "
                    + "para refinar.";
        }
        if (q.contains("favorito") || q.contains("mais treino")
                || q.contains("mais faco")) {
            List<Favorite> favs = favorites(all, 3);
            StringBuilder sb = new StringBuilder("Seus exercícios mais treinados: ");
            for (int i = 0; i < favs.size(); i++) {
                if (i > 0) sb.append("; ");
                sb.append(favs.get(i).exercise).append(" (")
                        .append(favs.get(i).sets).append(" séries)");
            }
            return sb.append(".").toString();
        }
        if (q.contains("frequencia") || q.contains("quantos dias")
                || q.contains("sequencia") || q.contains("streak")) {
            return "Você treinou " + ExportData.dayCount(all) + " dia(s) no total, "
                    + Features.trainingDaysInWeek(all, ref)
                    + " nesta semana; sequência atual de "
                    + Features.streakDays(all, ref) + " dia(s).";
        }
        return "Posso responder sobre: recorde, volume, semana, platô, "
                + "próximo treino, grupo muscular, descanso, fadiga, meta, "
                + "calorias, favorito e frequência. Ex.: \"qual meu recorde "
                + "no supino?\"";
    }

    // ---------- zonas de FC personalizadas ----------

    public static class HrZoneDef {
        public String name = "";
        public int minBpm;   // inclusive
        public int maxBpm;   // exclusive, exceto última zona

        public HrZoneDef() {
        }

        public HrZoneDef(String name, int minBpm, int maxBpm) {
            this.name = name == null ? "" : name;
            this.minBpm = minBpm;
            this.maxBpm = maxBpm;
        }
    }

    public static class HrSample {
        public int bpm;
        public int seconds;

        public HrSample(int bpm, int seconds) {
            this.bpm = bpm;
            this.seconds = seconds;
        }
    }

    /**
     * Zonas a partir de percentuais da FC máxima, ex.: {50,60,70,80,90,100}
     * gera 5 zonas. Percentuais inválidos/não crescentes caem no padrão
     * 50-60-70-80-90-100. FC máxima <= 0 usa 190 bpm.
     */
    public static List<HrZoneDef> hrZonesCustom(int maxHr, int[] percents) {
        int max = maxHr > 0 ? maxHr : 190;
        int[] pct = percents;
        boolean valid = pct != null && pct.length >= 2;
        if (valid) {
            for (int i = 0; i < pct.length; i++) {
                if (pct[i] <= 0 || pct[i] > 110
                        || (i > 0 && pct[i] <= pct[i - 1])) valid = false;
            }
        }
        if (!valid) pct = new int[]{50, 60, 70, 80, 90, 100};
        String[] names = {"Zona 1 leve", "Zona 2 moderada", "Zona 3 forte",
                "Zona 4 muito forte", "Zona 5 máxima"};
        List<HrZoneDef> out = new ArrayList<HrZoneDef>();
        for (int i = 0; i + 1 < pct.length; i++) {
            String name = i < names.length ? names[i] : "Zona " + (i + 1);
            out.add(new HrZoneDef(name,
                    (int) Math.round(max * pct[i] / 100.0),
                    (int) Math.round(max * pct[i + 1] / 100.0)));
        }
        return out;
    }

    /** Nome da zona do bpm; abaixo da primeira = "Repouso/leve". */
    public static String hrZoneCustom(int bpm, List<HrZoneDef> zones) {
        if (bpm <= 0) return "Sem leitura";
        if (zones == null || zones.isEmpty()) return Features.hrZone(bpm);
        if (bpm < zones.get(0).minBpm) return "Repouso/leve";
        for (int i = 0; i < zones.size(); i++) {
            HrZoneDef z = zones.get(i);
            if (bpm >= z.minBpm && (bpm < z.maxBpm || i == zones.size() - 1)) {
                return z.name;
            }
        }
        return zones.get(zones.size() - 1).name;
    }

    /** Segundos em cada zona (inclui "Repouso/leve"), na ordem das zonas. */
    public static LinkedHashMap<String, Integer> timeInZones(
            List<HrSample> samples, List<HrZoneDef> zones) {
        List<HrZoneDef> zs = zones == null || zones.isEmpty()
                ? hrZonesCustom(190, null) : zones;
        LinkedHashMap<String, Integer> out = new LinkedHashMap<String, Integer>();
        out.put("Repouso/leve", 0);
        for (HrZoneDef z : zs) out.put(z.name, 0);
        if (samples != null) {
            for (HrSample s : samples) {
                if (s == null || s.bpm <= 0 || s.seconds <= 0) continue;
                String zone = hrZoneCustom(s.bpm, zs);
                Integer cur = out.get(zone);
                out.put(zone, (cur == null ? 0 : cur) + s.seconds);
            }
        }
        return out;
    }

    /** Amostras uniformes: cada bpm vale secondsPerSample segundos. */
    public static LinkedHashMap<String, Integer> timeInZones(
            int[] bpmSamples, int secondsPerSample, List<HrZoneDef> zones) {
        List<HrSample> samples = new ArrayList<HrSample>();
        if (bpmSamples != null) {
            for (int bpm : bpmSamples) {
                samples.add(new HrSample(bpm, Math.max(1, secondsPerSample)));
            }
        }
        return timeInZones(samples, zones);
    }

    // ---------- calorias ----------

    /**
     * Estimativa de calorias da sessão (kcal), fórmula de Keytel et al.
     * (2005) a partir da FC média:
     *   homem: kcal/min = (-55,0969 + 0,6309·FC + 0,1988·kg + 0,2017·idade)/4,184
     *   mulher: kcal/min = (-20,4022 + 0,4472·FC - 0,1263·kg + 0,074·idade)/4,184
     * Sem FC (avgHr <= 0), usa 6 METs de musculação:
     *   kcal/min = 6 × 3,5 × kg / 200.
     * Peso <= 0 usa 80 kg; idade <= 0 usa 30. Nunca negativo.
     * É estimativa grosseira, só ordem de grandeza.
     */
    public static double calorieEstimate(int minutes, int avgHr, double bodyKg,
                                         int age, boolean male) {
        if (minutes <= 0) return 0;
        double kg = bodyKg <= 0 ? 80 : bodyKg;
        int years = age <= 0 ? 30 : age;
        double perMin;
        if (avgHr > 0) {
            perMin = male
                    ? (-55.0969 + 0.6309 * avgHr + 0.1988 * kg + 0.2017 * years) / 4.184
                    : (-20.4022 + 0.4472 * avgHr - 0.1263 * kg + 0.074 * years) / 4.184;
        } else {
            perMin = 6.0 * 3.5 * kg / 200.0;
        }
        return Math.max(0, perMin * minutes);
    }

    /** Calorias estimadas de um dia usando a FC média das séries do dia. */
    public static double calorieEstimateDay(List<ExportData.Entry> entries,
                                            LocalDate date, int minutes,
                                            double bodyKg) {
        LocalDate ref = date == null ? LocalDate.now() : date;
        long sum = 0;
        int n = 0;
        for (ExportData.Entry e : safe(entries)) {
            if (ref.toString().equals(e.date) && e.hrAvg > 0) {
                sum += e.hrAvg;
                n++;
            }
        }
        int avgHr = n > 0 ? (int) Math.round((double) sum / n) : 0;
        return calorieEstimate(minutes, avgHr, bodyKg, 30, true);
    }

    // ---------- peso corporal ----------

    private static List<Features.BodyEntry> bodyWeights(
            List<Features.BodyEntry> body) {
        List<Features.BodyEntry> out = new ArrayList<Features.BodyEntry>();
        if (body != null) {
            for (Features.BodyEntry b : body) {
                if (b != null && b.weightKg > 0
                        && Stats.parseDate(b.date) != null) out.add(b);
            }
        }
        Collections.sort(out, new Comparator<Features.BodyEntry>() {
            public int compare(Features.BodyEntry a, Features.BodyEntry b) {
                return a.date.compareTo(b.date);
            }
        });
        return out;
    }

    /** Média móvel do peso (janela em medições), um valor por medição. */
    public static List<Double> bodyWeightMovingAverage(
            List<Features.BodyEntry> body, int window) {
        List<Features.BodyEntry> weights = bodyWeights(body);
        int w = window > 0 ? window : 3;
        List<Double> out = new ArrayList<Double>();
        for (int i = 0; i < weights.size(); i++) {
            double sum = 0;
            int n = 0;
            for (int j = Math.max(0, i - w + 1); j <= i; j++) {
                sum += weights.get(j).weightKg;
                n++;
            }
            out.add(sum / n);
        }
        return out;
    }

    public static class BodyTrend {
        public boolean found;
        public double currentAvgKg;
        public double previousAvgKg;
        public double deltaKg;
        public double slopeKgPerWeek;
        public int measurements;
        public String text = "";
    }

    /**
     * Tendência do peso: média das últimas window medições contra as
     * window anteriores, mais inclinação semanal (regressão).
     */
    public static BodyTrend bodyWeightTrend(List<Features.BodyEntry> body,
                                            int window) {
        BodyTrend t = new BodyTrend();
        List<Features.BodyEntry> weights = bodyWeights(body);
        t.measurements = weights.size();
        if (weights.isEmpty()) {
            t.text = "Sem medidas de peso corporal registradas.";
            return t;
        }
        t.found = true;
        int w = window > 0 ? window : 3;
        int curFrom = Math.max(0, weights.size() - w);
        double curSum = 0;
        for (int i = curFrom; i < weights.size(); i++) curSum += weights.get(i).weightKg;
        t.currentAvgKg = curSum / (weights.size() - curFrom);
        int prevTo = curFrom;
        int prevFrom = Math.max(0, prevTo - w);
        if (prevTo > prevFrom) {
            double prevSum = 0;
            for (int i = prevFrom; i < prevTo; i++) prevSum += weights.get(i).weightKg;
            t.previousAvgKg = prevSum / (prevTo - prevFrom);
            t.deltaKg = t.currentAvgKg - t.previousAvgKg;
        } else {
            t.previousAvgKg = t.currentAvgKg;
        }
        LocalDate first = Stats.parseDate(weights.get(0).date);
        List<Double> xs = new ArrayList<Double>();
        List<Double> ys = new ArrayList<Double>();
        for (Features.BodyEntry b : weights) {
            xs.add((double) ChronoUnit.DAYS.between(first, Stats.parseDate(b.date)));
            ys.add(b.weightKg);
        }
        t.slopeKgPerWeek = regression(xs, ys)[0] * 7.0;
        t.text = "Peso médio recente: " + fmt(t.currentAvgKg) + " kg ("
                + signed(t.deltaKg, " kg") + " vs janela anterior), tendência de "
                + signed(t.slopeKgPerWeek, " kg/semana") + ".";
        return t;
    }

    // ---------- integridade ----------

    public static class Integrity {
        public int checked;
        public List<String> issues = new ArrayList<String>();

        public boolean ok() {
            return issues.isEmpty();
        }
    }

    /** Checagens de sanidade sem data de referência (sem "futuro"). */
    public static Integrity integrityCheck(List<ExportData.Entry> entries) {
        return integrityCheck(entries, null);
    }

    /**
     * Reporta (sem corrigir): data inválida/futura, hora inválida,
     * máquina negativa, peso/reps fora da faixa, volume divergente de
     * peso×reps (>1 kg e >1%), RPE fora de 1-10, FC fora de 30-230 ou
     * máxima < média, e duplicatas exatas.
     */
    public static Integrity integrityCheck(List<ExportData.Entry> entries,
                                           LocalDate today) {
        Integrity result = new Integrity();
        List<ExportData.Entry> all = entries == null
                ? new ArrayList<ExportData.Entry>() : entries;
        Set<String> seen = new HashSet<String>();
        int index = 0;
        for (ExportData.Entry e : all) {
            index++;
            result.checked++;
            String where = "série " + index + " (" + e.date + " " + e.time
                    + " " + label(e) + "): ";
            LocalDate d = Stats.parseDate(e.date);
            if (d == null) {
                result.issues.add(where + "data inválida");
            } else if (today != null && d.isAfter(today)) {
                result.issues.add(where + "data no futuro");
            }
            if (!validTime(e.time)) result.issues.add(where + "hora inválida");
            if (e.machine < 0) result.issues.add(where + "máquina negativa");
            if (e.weight < 0 || e.weight > 1000) {
                result.issues.add(where + "peso fora da faixa (" + fmt(e.weight) + " kg)");
            }
            if (e.reps <= 0 || e.reps > 200) {
                result.issues.add(where + "repetições fora da faixa (" + e.reps + ")");
            }
            double expected = e.weight * e.reps;
            if (Math.abs(e.volume - expected) > Math.max(1.0, expected * 0.01)) {
                result.issues.add(where + "volume " + fmt(e.volume)
                        + " kg diverge de peso×reps (" + fmt(expected) + " kg)");
            }
            if (e.rpe != 0 && (e.rpe < 1 || e.rpe > 10)) {
                result.issues.add(where + "RPE fora de 1-10 (" + fmt(e.rpe) + ")");
            }
            if (e.hrAvg != 0 && (e.hrAvg < 30 || e.hrAvg > 230)) {
                result.issues.add(where + "FC média fora de 30-230 (" + e.hrAvg + ")");
            }
            if (e.hrMax != 0 && (e.hrMax < 30 || e.hrMax > 230)) {
                result.issues.add(where + "FC máxima fora de 30-230 (" + e.hrMax + ")");
            }
            if (e.hrAvg > 0 && e.hrMax > 0 && e.hrMax < e.hrAvg) {
                result.issues.add(where + "FC máxima menor que a média");
            }
            String dupKey = e.date + "|" + e.time + "|" + e.machine + "|"
                    + e.weight + "|" + e.reps + "|" + norm(e.exercise);
            if (!seen.add(dupKey)) result.issues.add(where + "duplicata exata");
        }
        return result;
    }

    private static boolean validTime(String time) {
        if (time == null || time.length() != 5 || time.charAt(2) != ':') {
            return false;
        }
        try {
            int h = Integer.parseInt(time.substring(0, 2));
            int m = Integer.parseInt(time.substring(3, 5));
            return h >= 0 && h <= 23 && m >= 0 && m <= 59;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    // ---------- importação CSV genérica ----------

    public static class CsvImport {
        public List<ExportData.Entry> entries = new ArrayList<ExportData.Entry>();
        public char delimiter;
        /** Campo interno -> cabeçalho original encontrado. */
        public LinkedHashMap<String, String> mappedColumns =
                new LinkedHashMap<String, String>();
        public int skippedRows;
        public List<String> warnings = new ArrayList<String>();
    }

    private static String headerKey(String header) {
        return norm(header).replaceAll("[^a-z0-9]", "");
    }

    private static String fieldForHeader(String header) {
        String h = headerKey(header);
        if (h.equals("data") || h.equals("date") || h.equals("dia")
                || h.equals("fecha")) return "date";
        if (h.equals("hora") || h.equals("time") || h.equals("horario")) return "time";
        if (h.equals("maquina") || h.equals("machine") || h.equals("equipamento")) {
            return "machine";
        }
        if (h.equals("exercicio") || h.equals("exercise") || h.equals("nome")
                || h.equals("name") || h.equals("ejercicio")) return "exercise";
        if (h.equals("peso") || h.equals("pesokg") || h.equals("weight")
                || h.equals("weightkg") || h.equals("carga") || h.equals("kg")) {
            return "weight";
        }
        if (h.equals("repeticoes") || h.equals("reps") || h.equals("repetitions")
                || h.equals("rep") || h.equals("repeticiones")) return "reps";
        if (h.equals("volume") || h.equals("volumekg")) return "volume";
        if (h.equals("rpe")) return "rpe";
        if (h.equals("tecnica") || h.equals("technique")) return "technique";
        if (h.equals("grupo") || h.equals("grupomuscular") || h.equals("muscle")
                || h.equals("musclegroup")) return "muscle";
        if (h.equals("fcmedia") || h.equals("hravg") || h.equals("fc")
                || h.equals("heartrate")) return "hrAvg";
        if (h.equals("fcmaxima") || h.equals("hrmax") || h.equals("fcmax")) {
            return "hrMax";
        }
        return null;
    }

    /** Divide uma linha CSV respeitando aspas duplas ("" = aspa literal). */
    private static List<String> splitCsvLine(String line, char delimiter) {
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == delimiter) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString().trim());
        return out;
    }

    private static char detectDelimiter(String headerLine) {
        char[] candidates = {';', ',', '\t', '|'};
        char best = ';';
        int bestCount = -1;
        for (char c : candidates) {
            int count = 0;
            for (int i = 0; i < headerLine.length(); i++) {
                if (headerLine.charAt(i) == c) count++;
            }
            if (count > bestCount) { bestCount = count; best = c; }
        }
        return best;
    }

    private static String parseCsvDate(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (Stats.parseDate(s) != null) return s;
        // dd/MM/yyyy ou dd-MM-yyyy
        String[] p = s.split("[/\\-]");
        if (p.length == 3 && p[2].length() == 4) {
            try {
                LocalDate d = LocalDate.of(Integer.parseInt(p[2]),
                        Integer.parseInt(p[1]), Integer.parseInt(p[0]));
                return d.toString();
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    private static double parseCsvDouble(String raw) {
        if (raw == null) return 0;
        String s = raw.trim().replace("kg", "").trim();
        // "1.234,5" (milhar pt-BR) e "62,5" viram ponto decimal.
        if (s.contains(",") && s.contains(".")) {
            s = s.replace(".", "").replace(',', '.');
        } else {
            s = s.replace(',', '.');
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /**
     * Importa CSV de outro app/planilha: detecta o delimitador
     * (; , tab ou |), mapeia colunas pelo cabeçalho em pt/en/es,
     * aceita data yyyy-MM-dd ou dd/MM/yyyy e decimal com vírgula ou
     * ponto. Obrigatórias: data, peso e repetições. Sem máquina, usa 0;
     * sem volume, calcula peso×reps. Linhas inválidas são contadas.
     */
    public static CsvImport importCsv(String text) {
        CsvImport result = new CsvImport();
        if (text == null || text.trim().length() == 0) {
            result.warnings.add("Arquivo vazio.");
            return result;
        }
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        int headerIdx = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().length() > 0) { headerIdx = i; break; }
        }
        if (headerIdx < 0) {
            result.warnings.add("Arquivo vazio.");
            return result;
        }
        result.delimiter = detectDelimiter(lines[headerIdx]);
        List<String> headers = splitCsvLine(lines[headerIdx], result.delimiter);
        Map<String, Integer> column = new HashMap<String, Integer>();
        for (int i = 0; i < headers.size(); i++) {
            String field = fieldForHeader(headers.get(i));
            if (field != null && !column.containsKey(field)) {
                column.put(field, i);
                result.mappedColumns.put(field, headers.get(i));
            }
        }
        if (!column.containsKey("date") || !column.containsKey("weight")
                || !column.containsKey("reps")) {
            result.warnings.add("Cabeçalho sem colunas obrigatórias "
                    + "(data, peso e repetições).");
            return result;
        }
        for (int i = headerIdx + 1; i < lines.length; i++) {
            if (lines[i].trim().length() == 0) continue;
            List<String> cells = splitCsvLine(lines[i], result.delimiter);
            String date = parseCsvDate(cell(cells, column, "date"));
            double weight = parseCsvDouble(cell(cells, column, "weight"));
            double repsValue = parseCsvDouble(cell(cells, column, "reps"));
            if (date == null || Double.isNaN(weight) || Double.isNaN(repsValue)
                    || weight < 0 || repsValue <= 0) {
                result.skippedRows++;
                continue;
            }
            int reps = (int) Math.round(repsValue);
            double volume = parseCsvDouble(cell(cells, column, "volume"));
            if (Double.isNaN(volume) || volume <= 0) volume = weight * reps;
            double machineValue = parseCsvDouble(cell(cells, column, "machine"));
            int machine = Double.isNaN(machineValue) ? 0 : (int) machineValue;
            double rpe = parseCsvDouble(cell(cells, column, "rpe"));
            double hrAvg = parseCsvDouble(cell(cells, column, "hrAvg"));
            double hrMax = parseCsvDouble(cell(cells, column, "hrMax"));
            String time = cell(cells, column, "time");
            result.entries.add(new ExportData.Entry(date,
                    validTime(time) ? time : "00:00", machine, weight, reps,
                    volume, cell(cells, column, "exercise"),
                    Double.isNaN(rpe) ? 0 : rpe,
                    cell(cells, column, "technique"),
                    cell(cells, column, "muscle"),
                    Double.isNaN(hrAvg) ? 0 : (int) hrAvg,
                    Double.isNaN(hrMax) ? 0 : (int) hrMax));
        }
        result.entries = sorted(result.entries);
        if (result.skippedRows > 0) {
            result.warnings.add(result.skippedRows
                    + " linha(s) inválida(s) ignorada(s).");
        }
        return result;
    }

    private static String cell(List<String> cells, Map<String, Integer> column,
                               String field) {
        Integer idx = column.get(field);
        if (idx == null || idx >= cells.size()) return "";
        String v = cells.get(idx);
        return v == null ? "" : v.trim();
    }

    // ---------- conquistas / medalhas ----------

    public static class Achievement {
        public String id = "";
        public String title = "";
        public String description = "";
        public boolean unlocked;
        public double progress;
        public double target;
    }

    private static Achievement achievement(String id, String title,
                                           String description,
                                           double progress, double target) {
        Achievement a = new Achievement();
        a.id = id;
        a.title = title;
        a.description = description;
        a.progress = Math.min(progress, target);
        a.target = target;
        a.unlocked = progress >= target;
        return a;
    }

    /** Medalhas a partir das estatísticas (sequência conta até ref). */
    public static List<Achievement> achievements(List<ExportData.Entry> entries,
                                                 LocalDate ref) {
        List<ExportData.Entry> all = safe(entries);
        LocalDate today = ref == null ? LocalDate.now() : ref;
        double volume = 0;
        double maxWeight = 0;
        Set<String> exercises = new HashSet<String>();
        for (ExportData.Entry e : all) {
            volume += e.volume;
            if (e.weight > maxWeight) maxWeight = e.weight;
            exercises.add(keyOf(e));
        }
        int days = ExportData.dayCount(all);
        int streak = Features.streakDays(all, today);
        List<Achievement> out = new ArrayList<Achievement>();
        out.add(achievement("primeiro-treino", "Primeiro treino",
                "Registrar a primeira série", all.size(), 1));
        out.add(achievement("series-50", "50 séries",
                "Acumular 50 séries", all.size(), 50));
        out.add(achievement("series-250", "250 séries",
                "Acumular 250 séries", all.size(), 250));
        out.add(achievement("dias-7", "Uma semana de treino",
                "Treinar em 7 dias diferentes", days, 7));
        out.add(achievement("dias-30", "Um mês de treino",
                "Treinar em 30 dias diferentes", days, 30));
        out.add(achievement("dias-100", "100 dias de treino",
                "Treinar em 100 dias diferentes", days, 100));
        out.add(achievement("volume-10t", "10 toneladas",
                "Levantar 10.000 kg de volume total", volume, 10000));
        out.add(achievement("volume-50t", "50 toneladas",
                "Levantar 50.000 kg de volume total", volume, 50000));
        out.add(achievement("volume-100t", "100 toneladas",
                "Levantar 100.000 kg de volume total", volume, 100000));
        out.add(achievement("peso-100kg", "Clube dos 100 kg",
                "Levantar 100 kg em uma série", maxWeight, 100));
        out.add(achievement("variedade-5", "Variedade",
                "Treinar 5 exercícios diferentes", exercises.size(), 5));
        out.add(achievement("sequencia-3", "Sequência de 3 dias",
                "Treinar 3 dias seguidos", streak, 3));
        out.add(achievement("sequencia-7", "Sequência de 7 dias",
                "Treinar 7 dias seguidos", streak, 7));
        return out;
    }

    // ---------- desafios ----------

    public static class Challenge {
        public String id = "";
        public String title = "";
        public double current;
        public double target;
        public String unit = "";
        public boolean done;
        public int percent;
    }

    private static Challenge challenge(String id, String title, double current,
                                       double target, String unit) {
        Challenge c = new Challenge();
        c.id = id;
        c.title = title;
        c.current = current;
        c.target = target;
        c.unit = unit;
        c.done = current >= target;
        c.percent = target > 0
                ? (int) Math.min(100, Math.round(current / target * 100)) : 0;
        return c;
    }

    private static double volumeBetween(List<ExportData.Entry> entries,
                                        LocalDate from, LocalDate to) {
        double total = 0;
        for (ExportData.Entry e : Stats.inRange(safe(entries), from, to)) {
            total += e.volume;
        }
        return total;
    }

    /**
     * Desafios da semana (seg-dom de ref): 3 dias, 12 séries e volume
     * 5% acima da semana anterior (ou 5.000 kg sem base anterior).
     */
    public static List<Challenge> weeklyChallenges(List<ExportData.Entry> entries,
                                                   LocalDate ref) {
        LocalDate today = ref == null ? LocalDate.now() : ref;
        LocalDate start = Stats.weekStart(today);
        LocalDate end = start.plusDays(6);
        List<ExportData.Entry> week = Stats.inRange(safe(entries), start, end);
        double prevVolume = volumeBetween(entries,
                start.minusDays(7), start.minusDays(1));
        double volumeTarget = prevVolume > 0
                ? Math.round(prevVolume * 1.05) : 5000;
        List<Challenge> out = new ArrayList<Challenge>();
        out.add(challenge("semana-dias", "Treinar 3 dias na semana",
                Features.trainingDaysInWeek(entries, today), 3, "dias"));
        out.add(challenge("semana-series", "Completar 12 séries na semana",
                week.size(), 12, "séries"));
        out.add(challenge("semana-volume", "Superar o volume da semana anterior",
                volumeBetween(entries, start, end), volumeTarget, "kg"));
        return out;
    }

    /** Desafios do mês de ref: 12 dias, 60 séries e volume +5% vs mês anterior. */
    public static List<Challenge> monthlyChallenges(List<ExportData.Entry> entries,
                                                    LocalDate ref) {
        LocalDate today = ref == null ? LocalDate.now() : ref;
        YearMonth month = YearMonth.from(today);
        Features.Monthly m = Features.monthly(entries, month);
        double volumeTarget = m.prevVolume > 0
                ? Math.round(m.prevVolume * 1.05) : 20000;
        List<Challenge> out = new ArrayList<Challenge>();
        out.add(challenge("mes-dias", "Treinar 12 dias no mês", m.days, 12, "dias"));
        out.add(challenge("mes-series", "Completar 60 séries no mês",
                m.sets, 60, "séries"));
        out.add(challenge("mes-volume", "Superar o volume do mês anterior",
                m.volume, volumeTarget, "kg"));
        return out;
    }

    // ---------- comparação de períodos ----------

    public static class PeriodComparison {
        public String labelA = "";
        public String labelB = "";
        public double volumeA;
        public double volumeB;
        public int setsA;
        public int setsB;
        public int daysA;
        public int daysB;
        /** NaN quando B não tem volume (sem base de comparação). */
        public double volumeChangePercent = Double.NaN;
        public String text = "";
    }

    /** Compara período A contra período B (A é o mais recente, por convenção). */
    public static PeriodComparison comparePeriods(List<ExportData.Entry> entries,
                                                  LocalDate fromA, LocalDate toA,
                                                  LocalDate fromB, LocalDate toB) {
        PeriodComparison c = new PeriodComparison();
        c.labelA = ExportData.fmtDateBr(String.valueOf(fromA)) + " a "
                + ExportData.fmtDateBr(String.valueOf(toA));
        c.labelB = ExportData.fmtDateBr(String.valueOf(fromB)) + " a "
                + ExportData.fmtDateBr(String.valueOf(toB));
        List<ExportData.Entry> a = fromA == null || toA == null
                ? new ArrayList<ExportData.Entry>()
                : Stats.inRange(safe(entries), fromA, toA);
        List<ExportData.Entry> b = fromB == null || toB == null
                ? new ArrayList<ExportData.Entry>()
                : Stats.inRange(safe(entries), fromB, toB);
        Set<String> daysA = new HashSet<String>();
        Set<String> daysB = new HashSet<String>();
        for (ExportData.Entry e : a) { c.volumeA += e.volume; daysA.add(e.date); }
        for (ExportData.Entry e : b) { c.volumeB += e.volume; daysB.add(e.date); }
        c.setsA = a.size();
        c.setsB = b.size();
        c.daysA = daysA.size();
        c.daysB = daysB.size();
        c.volumeChangePercent = Stats.percentChange(c.volumeA, c.volumeB);
        c.text = c.labelA + ": " + fmt(c.volumeA) + " kg, " + c.setsA
                + " séries, " + c.daysA + " dia(s). " + c.labelB + ": "
                + fmt(c.volumeB) + " kg, " + c.setsB + " séries, " + c.daysB
                + " dia(s)."
                + (Double.isNaN(c.volumeChangePercent) ? ""
                : " Volume " + signed(
                Math.round(c.volumeChangePercent * 10) / 10.0, "%") + ".");
        return c;
    }

    public static PeriodComparison compareMonths(List<ExportData.Entry> entries,
                                                 YearMonth a, YearMonth b) {
        YearMonth ma = a == null ? YearMonth.now() : a;
        YearMonth mb = b == null ? ma.minusMonths(1) : b;
        PeriodComparison c = comparePeriods(entries,
                ma.atDay(1), ma.atEndOfMonth(), mb.atDay(1), mb.atEndOfMonth());
        c.labelA = ma.toString();
        c.labelB = mb.toString();
        return c;
    }

    public static PeriodComparison compareYears(List<ExportData.Entry> entries,
                                                int yearA, int yearB) {
        PeriodComparison c = comparePeriods(entries,
                LocalDate.of(yearA, 1, 1), LocalDate.of(yearA, 12, 31),
                LocalDate.of(yearB, 1, 1), LocalDate.of(yearB, 12, 31));
        c.labelA = String.valueOf(yearA);
        c.labelB = String.valueOf(yearB);
        return c;
    }

    // ---------- retrospectiva anual ----------

    private static final String[] MONTHS_PT = {
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    };

    private static final String[] WEEKDAYS_PT = {
            "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira",
            "sexta-feira", "sábado", "domingo"
    };

    /** Retrospectiva pt-BR do ano: totais, melhor mês, destaques. */
    public static String yearlyRetrospective(List<ExportData.Entry> entries,
                                             int year) {
        List<ExportData.Entry> yearEntries = Stats.inRange(safe(entries),
                LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
        StringBuilder sb = new StringBuilder();
        sb.append("Retrospectiva de ").append(year).append("\n");
        if (yearEntries.isEmpty()) {
            sb.append("Sem treinos registrados em ").append(year).append(".");
            return sb.toString();
        }
        double volume = 0;
        double[] monthVolume = new double[12];
        int[] weekdayDays = new int[7];
        Set<String> days = new HashSet<String>();
        Set<String> countedWeekday = new HashSet<String>();
        for (ExportData.Entry e : yearEntries) {
            volume += e.volume;
            days.add(e.date);
            LocalDate d = Stats.parseDate(e.date);
            if (d != null) {
                monthVolume[d.getMonthValue() - 1] += e.volume;
                if (countedWeekday.add(e.date)) {
                    weekdayDays[d.getDayOfWeek().getValue() - 1]++;
                }
            }
        }
        int bestMonth = 0;
        for (int i = 1; i < 12; i++) {
            if (monthVolume[i] > monthVolume[bestMonth]) bestMonth = i;
        }
        int bestWeekday = 0;
        for (int i = 1; i < 7; i++) {
            if (weekdayDays[i] > weekdayDays[bestWeekday]) bestWeekday = i;
        }
        sb.append("Dias de treino: ").append(days.size())
                .append(" · Séries: ").append(yearEntries.size())
                .append(" · Volume total: ").append(fmt(volume)).append(" kg\n");
        sb.append("Melhor mês: ").append(MONTHS_PT[bestMonth])
                .append(" (").append(fmt(monthVolume[bestMonth])).append(" kg)\n");
        sb.append("Dia da semana favorito: ").append(WEEKDAYS_PT[bestWeekday])
                .append(" (").append(weekdayDays[bestWeekday]).append(" treinos)\n");
        List<Favorite> favs = favorites(yearEntries, 1);
        if (!favs.isEmpty()) {
            sb.append("Exercício mais treinado: ").append(favs.get(0).exercise)
                    .append(" (").append(favs.get(0).sets).append(" séries)\n");
        }
        Favorite heaviest = null;
        for (Favorite f : favorites(yearEntries, 0)) {
            if (heaviest == null || f.maxWeight > heaviest.maxWeight) heaviest = f;
        }
        if (heaviest != null) {
            sb.append("Maior peso do ano: ").append(fmt(heaviest.maxWeight))
                    .append(" kg em ").append(heaviest.exercise).append(".");
        }
        return sb.toString();
    }

    // ---------- projeção de meta de longo prazo ----------

    public static class GoalProjection {
        public String exercise = "";
        public boolean found;
        public boolean reachable;
        public double currentBest;
        public double targetWeight;
        public double weeklyRateKg;
        /** -1 = não alcançável no ritmo atual; 0 = já alcançado. */
        public int weeksNeeded = -1;
        public LocalDate projectedDate;
        public String text = "";
    }

    /**
     * Projeta quando o recorde do exercício atinge targetWeight, pela
     * inclinação semanal do melhor peso por sessão (regressão linear).
     */
    public static GoalProjection projectGoal(List<ExportData.Entry> entries,
                                             String exercise,
                                             double targetWeight,
                                             LocalDate today) {
        GoalProjection g = new GoalProjection();
        g.exercise = exercise == null ? "" : exercise.trim();
        g.targetWeight = targetWeight;
        LocalDate ref = today == null ? LocalDate.now() : today;
        Map<String, Double> bestByDay = new TreeMap<String, Double>();
        for (ExportData.Entry e : forExercise(entries, exercise)) {
            if (Stats.parseDate(e.date) == null) continue;
            Double cur = bestByDay.get(e.date);
            if (cur == null || e.weight > cur) bestByDay.put(e.date, e.weight);
            if (e.weight > g.currentBest) g.currentBest = e.weight;
        }
        if (bestByDay.isEmpty()) {
            g.text = "Sem histórico de " + g.exercise + " para projetar a meta.";
            return g;
        }
        g.found = true;
        if (g.currentBest >= targetWeight) {
            g.reachable = true;
            g.weeksNeeded = 0;
            g.projectedDate = ref;
            g.text = "Meta já alcançada: " + fmt(g.currentBest) + " kg em "
                    + g.exercise + " (alvo " + fmt(targetWeight) + " kg).";
            return g;
        }
        List<String> dates = new ArrayList<String>(bestByDay.keySet());
        LocalDate first = Stats.parseDate(dates.get(0));
        List<Double> xs = new ArrayList<Double>();
        List<Double> ys = new ArrayList<Double>();
        for (String d : dates) {
            xs.add((double) ChronoUnit.DAYS.between(first, Stats.parseDate(d)));
            ys.add(bestByDay.get(d));
        }
        g.weeklyRateKg = regression(xs, ys)[0] * 7.0;
        if (g.weeklyRateKg <= 0.01) {
            g.text = "No ritmo atual (" + signed(g.weeklyRateKg, " kg/semana")
                    + ") a meta de " + fmt(targetWeight) + " kg em " + g.exercise
                    + " não é alcançável; mude o estímulo ou revise a meta.";
            return g;
        }
        g.reachable = true;
        g.weeksNeeded = (int) Math.ceil(
                (targetWeight - g.currentBest) / g.weeklyRateKg);
        g.projectedDate = ref.plusWeeks(g.weeksNeeded);
        g.text = "De " + fmt(g.currentBest) + " kg para " + fmt(targetWeight)
                + " kg em " + g.exercise + ": cerca de " + g.weeksNeeded
                + " semana(s) a " + signed(g.weeklyRateKg, " kg/semana")
                + " (por volta de "
                + ExportData.fmtDateBr(g.projectedDate.toString()) + ").";
        return g;
    }

    // ---------- lembrete inteligente ----------

    public static class Reminder {
        public boolean found;
        /** Dias da semana usuais: 1=segunda ... 7=domingo, em ordem. */
        public List<Integer> weekdays = new ArrayList<Integer>();
        public int hour;
        public int minute;
        public String text = "";
    }

    /**
     * Dias da semana em que o usuário costuma treinar (contagem de dias
     * distintos >= 2 e >= metade do dia mais frequente) e horário típico
     * (hora mais comum; minuto mediano dentro dela). Exige >= 3 dias.
     */
    public static Reminder smartReminder(List<ExportData.Entry> entries) {
        Reminder r = new Reminder();
        List<ExportData.Entry> all = safe(entries);
        Map<Integer, Set<String>> daysByWeekday =
                new HashMap<Integer, Set<String>>();
        Map<Integer, Integer> hourCount = new HashMap<Integer, Integer>();
        Map<Integer, List<Integer>> minutesByHour =
                new HashMap<Integer, List<Integer>>();
        Set<String> allDays = new HashSet<String>();
        for (ExportData.Entry e : all) {
            LocalDate d = Stats.parseDate(e.date);
            if (d == null) continue;
            allDays.add(e.date);
            int weekday = d.getDayOfWeek().getValue();
            Set<String> set = daysByWeekday.get(weekday);
            if (set == null) {
                set = new HashSet<String>();
                daysByWeekday.put(weekday, set);
            }
            set.add(e.date);
            if (validTime(e.time)) {
                int h = Integer.parseInt(e.time.substring(0, 2));
                int m = Integer.parseInt(e.time.substring(3, 5));
                Integer c = hourCount.get(h);
                hourCount.put(h, c == null ? 1 : c + 1);
                List<Integer> minutes = minutesByHour.get(h);
                if (minutes == null) {
                    minutes = new ArrayList<Integer>();
                    minutesByHour.put(h, minutes);
                }
                minutes.add(m);
            }
        }
        if (allDays.size() < 3) {
            r.text = "Histórico curto para sugerir lembrete (treine em "
                    + "pelo menos 3 dias diferentes).";
            return r;
        }
        int maxCount = 0;
        for (Set<String> set : daysByWeekday.values()) {
            maxCount = Math.max(maxCount, set.size());
        }
        for (int weekday = 1; weekday <= 7; weekday++) {
            Set<String> set = daysByWeekday.get(weekday);
            int count = set == null ? 0 : set.size();
            if (count >= 2 && count * 2 >= maxCount) r.weekdays.add(weekday);
        }
        if (r.weekdays.isEmpty()) {
            // Sem padrão repetido: usa o dia mais frequente.
            int bestWeekday = 1;
            for (int weekday = 1; weekday <= 7; weekday++) {
                Set<String> set = daysByWeekday.get(weekday);
                if (set != null && set.size() == maxCount) {
                    bestWeekday = weekday;
                    break;
                }
            }
            r.weekdays.add(bestWeekday);
        }
        int bestHour = 18;
        int bestHourCount = -1;
        for (int h = 0; h < 24; h++) {
            Integer c = hourCount.get(h);
            if (c != null && c > bestHourCount) {
                bestHourCount = c;
                bestHour = h;
            }
        }
        r.hour = bestHour;
        List<Integer> minutes = minutesByHour.get(bestHour);
        if (minutes != null && !minutes.isEmpty()) {
            Collections.sort(minutes);
            r.minute = minutes.get(minutes.size() / 2);
        }
        r.found = true;
        StringBuilder sb = new StringBuilder("Você costuma treinar ");
        for (int i = 0; i < r.weekdays.size(); i++) {
            if (i > 0) sb.append(i == r.weekdays.size() - 1 ? " e " : ", ");
            sb.append(WEEKDAYS_PT[r.weekdays.get(i) - 1]);
        }
        sb.append(", por volta das ")
                .append(String.format("%02d:%02d", r.hour, r.minute))
                .append(". Sugestão: lembrete 1h antes nesses dias.");
        r.text = sb.toString();
        return r;
    }

    // ---------- modo fantasma ----------

    public static class Ghost {
        public boolean found;
        public String ghostDate = "";
        public double targetVolume;
        public int targetSets;
        public double todayVolume;
        public int todaySets;
        /** % do volume fantasma já feito hoje; NaN sem fantasma. */
        public double percent = Double.NaN;
        public String text = "";
    }

    /** Meta do dia = o que foi feito no mesmo dia da semana passada. */
    public static Ghost ghostMode(List<ExportData.Entry> entries, LocalDate today) {
        Ghost g = new Ghost();
        LocalDate ref = today == null ? LocalDate.now() : today;
        LocalDate ghostDay = ref.minusDays(7);
        g.ghostDate = ghostDay.toString();
        for (ExportData.Entry e : safe(entries)) {
            if (ghostDay.toString().equals(e.date)) {
                g.targetVolume += e.volume;
                g.targetSets++;
            } else if (ref.toString().equals(e.date)) {
                g.todayVolume += e.volume;
                g.todaySets++;
            }
        }
        g.found = g.targetSets > 0;
        if (!g.found) {
            g.text = "Sem treino em " + ExportData.fmtDateBr(g.ghostDate)
                    + " para usar como fantasma de hoje.";
            return g;
        }
        g.percent = g.targetVolume > 0
                ? g.todayVolume / g.targetVolume * 100 : 100;
        g.text = "Fantasma de " + ExportData.fmtDateBr(g.ghostDate) + ": "
                + g.targetSets + " séries e " + fmt(g.targetVolume)
                + " kg. Hoje: " + g.todaySets + " séries e "
                + fmt(g.todayVolume) + " kg (" + Math.round(g.percent)
                + "% do fantasma)"
                + (g.percent >= 100 ? " — fantasma vencido!" : ".");
        return g;
    }

    // ---------- geração e ajuste de ficha ----------

    private static final String[][] SPLITS = {
            {"Peito", "Costas", "Pernas", "Ombros", "Bíceps", "Tríceps"},
            {"Peito", "Ombros", "Tríceps"},
            {"Costas", "Bíceps", "Abdômen"},
            {"Pernas", "Panturrilha", "Abdômen"},
            {"Peito", "Costas", "Ombros"},
            {"Pernas", "Bíceps", "Tríceps", "Panturrilha"},
            {"Peito", "Tríceps", "Ombros"},
            {"Costas", "Bíceps", "Abdômen"},
            {"Pernas", "Panturrilha"},
            {"Peito", "Ombros", "Bíceps", "Tríceps"},
            {"Costas", "Pernas", "Abdômen"},
            {"Peito", "Costas", "Pernas", "Ombros"},
    };

    /**
     * Gera fichas a partir do objetivo e do histórico: usa os exercícios
     * conhecidos (favoritos) de cada grupo do split; sem histórico de um
     * grupo, cai nos exercícios padrão de Features.defaultPlans().
     * daysPerWeek limitado a 2-6. Séries/reps pelo objetivo.
     */
    public static List<Features.Plan> generatePlan(List<ExportData.Entry> entries,
                                                   Goal goal, int daysPerWeek) {
        Goal g = goal == null ? Goal.HIPERTROFIA : goal;
        int days = (int) clamp(daysPerWeek, 2, 6);
        ProgressionRule rule = ProgressionRule.forGoal(g);
        int targetReps = (rule.repMin + rule.repMax) / 2;
        int targetSets = g == Goal.FORCA ? 4 : g == Goal.RESISTENCIA ? 2 : 3;

        // Exercício conhecido por grupo (favorito primeiro).
        Map<String, Favorite> knownByMuscle = new HashMap<String, Favorite>();
        Map<String, String> muscleOfFavorite = new HashMap<String, String>();
        for (ExportData.Entry e : safe(entries)) {
            String muscle = e.muscle != null && e.muscle.trim().length() > 0
                    ? e.muscle.trim() : Features.muscleFor(e.exercise, null);
            muscleOfFavorite.put(keyOf(e), muscle);
        }
        for (Favorite f : favorites(entries, 0)) {
            String muscle = muscleOfFavorite.get(f.machine + "|" + norm(f.exercise));
            if (muscle != null && !knownByMuscle.containsKey(muscle)) {
                knownByMuscle.put(muscle, f);
            }
        }
        Map<String, Features.PlanItem> defaultByMuscle =
                new HashMap<String, Features.PlanItem>();
        for (Features.Plan plan : Features.defaultPlans()) {
            for (Features.PlanItem item : plan.items) {
                String muscle = Features.muscleFor(item.exercise, null);
                if (!defaultByMuscle.containsKey(muscle)) {
                    defaultByMuscle.put(muscle, item);
                }
            }
        }

        int[] splitIdx = days == 2 ? new int[]{0, 0}
                : days == 3 ? new int[]{1, 2, 3}
                : days == 4 ? new int[]{1, 2, 3, 11}
                : days == 5 ? new int[]{6, 7, 8, 9, 10}
                : new int[]{6, 7, 8, 9, 10, 11};
        List<Features.Plan> out = new ArrayList<Features.Plan>();
        for (int i = 0; i < days; i++) {
            Features.Plan plan = new Features.Plan(
                    "Gerado " + (char) ('A' + i) + " (" + goalLabel(g) + ")");
            Set<String> used = new HashSet<String>();
            for (String muscle : SPLITS[splitIdx[i]]) {
                Favorite known = knownByMuscle.get(muscle);
                if (known != null && used.add(norm(known.exercise))) {
                    plan.items.add(new Features.PlanItem(known.machine,
                            known.exercise, targetSets, targetReps));
                } else {
                    Features.PlanItem fallback = defaultByMuscle.get(muscle);
                    if (fallback != null && used.add(norm(fallback.exercise))) {
                        plan.items.add(new Features.PlanItem(fallback.machine,
                                fallback.exercise, targetSets, targetReps));
                    }
                }
                if (plan.items.size() >= 6) break;
            }
            if (plan.items.isEmpty()) {
                plan.items.add(new Features.PlanItem(1, "Supino",
                        targetSets, targetReps));
            }
            out.add(plan);
        }
        return out;
    }

    /**
     * Ajusta a ficha após dias sem treinar (cópia nova, sem alterar a
     * original): < 7 dias mantém; 7-13: -1 série (mín. 2);
     * 14-27: 60% das séries (mín. 1) e -2 reps (mín. 5);
     * >= 28: retorno gradual com 1 série e reps mínimas da faixa (8).
     */
    public static List<Features.Plan> adjustPlansAfterMissed(
            List<Features.Plan> plans, int missedDays) {
        List<Features.Plan> out = new ArrayList<Features.Plan>();
        if (plans == null) return out;
        for (Features.Plan plan : plans) {
            if (plan == null) continue;
            Features.Plan copy = new Features.Plan(plan.name);
            if (plan.items != null) {
                for (Features.PlanItem item : plan.items) {
                    if (item == null) continue;
                    int sets = item.targetSets;
                    int reps = item.targetReps;
                    if (missedDays >= 28) {
                        sets = 1;
                        reps = Math.min(reps, 8);
                    } else if (missedDays >= 14) {
                        sets = Math.max(1, (int) Math.round(sets * 0.6));
                        reps = Math.max(5, reps - 2);
                    } else if (missedDays >= 7) {
                        sets = Math.max(2, sets - 1);
                    }
                    copy.items.add(new Features.PlanItem(item.machine,
                            item.exercise, sets, reps));
                }
            }
            out.add(copy);
        }
        return out;
    }

    /** Explicação pt-BR do ajuste por dias perdidos. */
    public static String missedDaysAdvice(int missedDays) {
        if (missedDays < 7) {
            return "Poucos dias parado: siga a ficha normalmente, "
                    + "sem compensar o que perdeu.";
        }
        if (missedDays < 14) {
            return missedDays + " dias parado: reduza 1 série por exercício "
                    + "na primeira semana de volta.";
        }
        if (missedDays < 28) {
            return missedDays + " dias parado: volte com cerca de 60% das "
                    + "séries e 2 repetições a menos por 1-2 semanas.";
        }
        return missedDays + " dias parado: retorno gradual, 1 série por "
                + "exercício e carga leve na primeira semana.";
    }

    // ---------- i18n (pt/en/es) ----------

    /** chave, pt, en, es. Fallback sempre para pt. */
    private static final String[][] STRINGS = {
            {"app_name", "Treino", "Treino", "Treino"},
            {"start_set", "Iniciar", "Start", "Iniciar"},
            {"machine", "Máquina", "Machine", "Máquina"},
            {"exercise", "Exercício", "Exercise", "Ejercicio"},
            {"weight", "Peso", "Weight", "Peso"},
            {"reps", "Repetições", "Reps", "Repeticiones"},
            {"volume", "Volume", "Volume", "Volumen"},
            {"rest", "Descanso", "Rest", "Descanso"},
            {"history", "Histórico", "History", "Historial"},
            {"records", "Recordes", "Records", "Récords"},
            {"week", "Semana", "Week", "Semana"},
            {"month", "Mês", "Month", "Mes"},
            {"plan", "Ficha", "Plan", "Rutina"},
            {"body", "Corpo", "Body", "Cuerpo"},
            {"cardio", "Cardio", "Cardio", "Cardio"},
            {"settings", "Ajustes", "Settings", "Ajustes"},
            {"export", "Exportar", "Export", "Exportar"},
            {"backup", "Backup", "Backup", "Copia de seguridad"},
            {"restore", "Restaurar", "Restore", "Restaurar"},
            {"goal", "Objetivo", "Goal", "Objetivo"},
            {"favorites", "Favoritos", "Favorites", "Favoritos"},
            {"recents", "Recentes", "Recents", "Recientes"},
            {"progress", "Evolução", "Progress", "Progreso"},
            {"fatigue", "Fadiga", "Fatigue", "Fatiga"},
            {"muscle_group", "Grupo muscular", "Muscle group", "Grupo muscular"},
            {"heart_rate", "Frequência cardíaca", "Heart rate", "Frecuencia cardíaca"},
            {"calories", "Calorias", "Calories", "Calorías"},
            {"streak", "Sequência", "Streak", "Racha"},
            {"challenge", "Desafio", "Challenge", "Desafío"},
            {"achievement", "Conquista", "Achievement", "Logro"},
            {"reminder", "Lembrete", "Reminder", "Recordatorio"},
            {"today", "Hoje", "Today", "Hoy"},
            {"save", "Salvar", "Save", "Guardar"},
            {"cancel", "Cancelar", "Cancel", "Cancelar"},
            {"delete", "Excluir", "Delete", "Eliminar"},
            {"next_workout", "Próximo treino", "Next workout", "Próximo entrenamiento"},
    };

    public static List<String> stringKeys() {
        List<String> out = new ArrayList<String>();
        for (String[] row : STRINGS) out.add(row[0]);
        return out;
    }

    /**
     * Rótulo da interface. lang aceita "pt", "pt-BR", "en", "en-US",
     * "es" etc.; idioma desconhecido ou tradução ausente cai para pt.
     * Chave desconhecida retorna a própria chave.
     */
    public static String label(String key, String lang) {
        String l = lang == null ? "pt" : lang.trim().toLowerCase();
        int col = l.startsWith("en") ? 2 : l.startsWith("es") ? 3 : 1;
        for (String[] row : STRINGS) {
            if (row[0].equals(key)) {
                String value = row[col];
                return value == null || value.length() == 0 ? row[1] : value;
            }
        }
        return key == null ? "" : key;
    }

    /** Tabela completa do idioma (chave -> rótulo), na ordem definida. */
    public static LinkedHashMap<String, String> labels(String lang) {
        LinkedHashMap<String, String> out = new LinkedHashMap<String, String>();
        for (String key : stringKeys()) out.put(key, label(key, lang));
        return out;
    }
}
