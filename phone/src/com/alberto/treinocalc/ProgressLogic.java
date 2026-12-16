package com.alberto.treinocalc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lógica pura da tela Histórico/Progresso do celular (v140, fiel ao
 * mockup aprovado): filtro por exercício, período 4S/12S/1A, volume
 * por semana, eixo do gráfico, recorde com delta e sessões recentes.
 * Sem Android — testável na JVM (tests/ProgressLogicTest.java).
 */
public final class ProgressLogic {

    private ProgressLogic() { }

    public static final String ALL_KEY = "";
    public static final int[] PERIOD_WEEKS = {4, 12, 52};
    public static final String[] PERIOD_LABELS = {"4S", "12S", "1A"};

    private static final String[] MONTHS = {
            "jan", "fev", "mar", "abr", "mai", "jun",
            "jul", "ago", "set", "out", "nov", "dez"};

    // ---------------- filtro por exercício ----------------

    /** Opção do seletor: chave estável, rótulo e máquina representativa. */
    public static final class Option {
        public final String key;
        public final String label;
        public final int machine;
        public final int sets;
        public final String latestKey;

        Option(String key, String label, int machine, int sets,
               String latestKey) {
            this.key = key;
            this.label = label;
            this.machine = machine;
            this.sets = sets;
            this.latestKey = latestKey;
        }
    }

    /** Chave de uma série: nome normalizado ou "maquina:N" sem nome. */
    public static String entryKey(ExportData.Entry e) {
        if (e == null) return ALL_KEY;
        String name = e.exercise == null ? "" : e.exercise.trim();
        if (name.length() > 0) {
            return "ex:" + name.toLowerCase(new Locale("pt", "BR"));
        }
        return "maquina:" + e.machine;
    }

    /** Rótulo curto de uma série (nome ou "Máquina N"). */
    public static String entryLabel(ExportData.Entry e) {
        if (e == null) return "Todos";
        String name = e.exercise == null ? "" : e.exercise.trim();
        return name.length() > 0 ? name : "Máquina " + e.machine;
    }

    private static String dateTimeKey(ExportData.Entry e) {
        return (e.date == null ? "" : e.date) + " "
                + (e.time == null ? "" : e.time);
    }

    /**
     * Opções do seletor a partir das séries reais: "Todos" primeiro,
     * depois exercícios por nº de séries (desempate: mais recente).
     */
    public static List<Option> options(List<ExportData.Entry> entries) {
        List<Option> out = new ArrayList<Option>();
        int total = entries == null ? 0 : entries.size();
        out.add(new Option(ALL_KEY, "Todos", 0, total, ""));
        if (entries == null || entries.isEmpty()) return out;

        Map<String, Option> byKey = new LinkedHashMap<String, Option>();
        for (ExportData.Entry e : entries) {
            if (e == null) continue;
            String key = entryKey(e);
            Option cur = byKey.get(key);
            String latest = dateTimeKey(e);
            if (cur == null) {
                byKey.put(key, new Option(key, entryLabel(e), e.machine,
                        1, latest));
            } else {
                boolean newer = latest.compareTo(cur.latestKey) >= 0;
                byKey.put(key, new Option(key,
                        newer ? entryLabel(e) : cur.label,
                        newer ? e.machine : cur.machine,
                        cur.sets + 1,
                        newer ? latest : cur.latestKey));
            }
        }
        List<Option> rest = new ArrayList<Option>(byKey.values());
        Collections.sort(rest, new Comparator<Option>() {
            public int compare(Option a, Option b) {
                if (a.sets != b.sets) return b.sets - a.sets;
                return b.latestKey.compareTo(a.latestKey);
            }
        });
        out.addAll(rest);
        return out;
    }

    /**
     * Filtro padrão: exercício mais treinado (desempate: mais
     * recente), como o Pulldown do mockup. "" (Todos) sem séries.
     */
    public static String defaultKey(List<ExportData.Entry> entries) {
        List<Option> opts = options(entries);
        return opts.size() > 1 ? opts.get(1).key : ALL_KEY;
    }

    /** Séries do filtro ("" = todas), na ordem original. */
    public static List<ExportData.Entry> filter(
            List<ExportData.Entry> entries, String key) {
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>();
        if (entries == null) return out;
        for (ExportData.Entry e : entries) {
            if (e == null) continue;
            if (key == null || key.length() == 0
                    || key.equals(entryKey(e))) {
                out.add(e);
            }
        }
        return out;
    }

    // ---------------- período / volume por semana ----------------

    /** Semanas do período (4, 12 ou 52); outro valor cai em 4. */
    public static int periodWeeks(int weeks) {
        for (int w : PERIOD_WEEKS) if (w == weeks) return w;
        return 4;
    }

    /** Rótulo do segmento: 4 -> "4S", 12 -> "12S", 52 -> "1A". */
    public static String periodLabel(int weeks) {
        for (int i = 0; i < PERIOD_WEEKS.length; i++) {
            if (PERIOD_WEEKS[i] == weeks) return PERIOD_LABELS[i];
        }
        return PERIOD_LABELS[0];
    }

    /**
     * Volume (kg) de cada uma das últimas {@code weeks} semanas
     * (seg–dom), da mais antiga para a atual.
     */
    public static double[] weeklyVolumes(List<ExportData.Entry> entries,
                                         int weeks, LocalDate today) {
        int n = periodWeeks(weeks);
        double[] out = new double[n];
        if (entries == null || today == null) return out;
        LocalDate thisWeek = Stats.weekStart(today);
        for (ExportData.Entry e : entries) {
            if (e == null) continue;
            LocalDate d = Stats.parseDate(e.date);
            if (d == null) continue;
            long diff = (thisWeek.toEpochDay()
                    - Stats.weekStart(d).toEpochDay()) / 7;
            if (diff >= 0 && diff < n) {
                out[n - 1 - (int) diff] += e.volume;
            }
        }
        return out;
    }

    /** Rótulos do eixo X como no mockup: S1, S2, ... Sn. */
    public static List<String> weekLabels(int weeks) {
        int n = periodWeeks(weeks);
        List<String> out = new ArrayList<String>();
        for (int i = 1; i <= n; i++) out.add("S" + i);
        return out;
    }

    /**
     * De quantas em quantas semanas rotular o eixo X para não
     * embolar: 4S/12S mostra tudo ou metade; 1A, a cada 13.
     */
    public static int labelStep(int weeks) {
        int n = periodWeeks(weeks);
        if (n <= 6) return 1;
        if (n <= 12) return 2;
        return 13;
    }

    // ---------------- eixo Y ----------------

    /**
     * Teto "redondo" do eixo Y (passos 1/2/2,5/5/10 × potência de
     * 10), sempre >= máximo e > 0. Ex.: 795 -> 1000, 4280 -> 5000.
     */
    public static double axisMax(double max) {
        if (max <= 0) return 1000;
        double pow = Math.pow(10, Math.floor(Math.log10(max)));
        double[] steps = {1, 2, 2.5, 5, 10};
        for (double s : steps) {
            if (s * pow >= max) return s * pow;
        }
        return 10 * pow;
    }

    /** Rótulo do eixo Y: 0, 500, 2k, 2,5k, 10k... */
    public static String axisLabel(double value) {
        if (value <= 0) return "0";
        if (value < 1000) {
            return String.valueOf(Math.round(value));
        }
        double k = value / 1000.0;
        if (Math.abs(k - Math.round(k)) < 1e-9) {
            return Math.round(k) + "k";
        }
        return ExportData.fmtCsv(k) + "k";
    }

    // ---------------- recorde ----------------

    /** Recorde de peso do filtro + delta vs recorde anterior. */
    public static final class Record {
        public final ExportData.Entry entry;
        /** kg acima do maior peso anterior ao recorde; 0 se é o 1º. */
        public final double delta;

        Record(ExportData.Entry entry, double delta) {
            this.entry = entry;
            this.delta = delta;
        }
    }

    /**
     * Maior peso das séries (empate: o mais antigo que atingiu) e
     * quanto ele supera o maior peso registrado antes dele.
     */
    public static Record record(List<ExportData.Entry> entries) {
        if (entries == null || entries.isEmpty()) return null;
        ExportData.Entry best = null;
        for (ExportData.Entry e : entries) {
            if (e == null) continue;
            if (best == null || e.weight > best.weight
                    || (e.weight == best.weight
                            && dateTimeKey(e).compareTo(
                                    dateTimeKey(best)) < 0)) {
                best = e;
            }
        }
        if (best == null) return null;
        double prev = 0;
        for (ExportData.Entry e : entries) {
            if (e == null || e == best) continue;
            if (dateTimeKey(e).compareTo(dateTimeKey(best)) < 0) {
                prev = Math.max(prev, e.weight);
            }
        }
        double delta = prev > 0 ? best.weight - prev : 0;
        return new Record(best, Math.max(0, delta));
    }

    // ---------------- sessões recentes ----------------

    /** Sessão = séries de um dia (já filtradas). */
    public static final class Session {
        public final String date;
        public final List<ExportData.Entry> sets;
        public final String exercise;
        public final int machine;
        public final int reps;
        public final double volume;
        public final double kcal;
        public final int hrAvg;

        Session(String date, List<ExportData.Entry> sets, String exercise,
                int machine, int reps, double volume, double kcal,
                int hrAvg) {
            this.date = date;
            this.sets = sets;
            this.exercise = exercise;
            this.machine = machine;
            this.reps = reps;
            this.volume = volume;
            this.kcal = kcal;
            this.hrAvg = hrAvg;
        }

        /** "Pulldown · 4 × 8" como no mockup. */
        public String detailLine() {
            return exercise + " \u00B7 " + sets.size() + " \u00D7 " + reps;
        }
    }

    /**
     * Últimas {@code limit} sessões (dias), da mais recente para a
     * mais antiga. Exercício principal = o com mais séries no dia;
     * reps = reps mais frequentes dele (empate: a maior).
     */
    public static List<Session> recentSessions(
            List<ExportData.Entry> entries, int limit) {
        List<Session> out = new ArrayList<Session>();
        if (entries == null || entries.isEmpty() || limit <= 0) return out;
        Map<String, List<ExportData.Entry>> byDay =
                new LinkedHashMap<String, List<ExportData.Entry>>();
        for (ExportData.Entry e : entries) {
            if (e == null || e.date == null) continue;
            List<ExportData.Entry> day = byDay.get(e.date);
            if (day == null) {
                day = new ArrayList<ExportData.Entry>();
                byDay.put(e.date, day);
            }
            day.add(e);
        }
        List<String> dates = new ArrayList<String>(byDay.keySet());
        Collections.sort(dates, Collections.reverseOrder());
        for (String date : dates) {
            if (out.size() >= limit) break;
            List<ExportData.Entry> day = byDay.get(date);
            // exercício principal do dia
            Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
            for (ExportData.Entry e : day) {
                String k = entryKey(e);
                Integer c = counts.get(k);
                counts.put(k, Integer.valueOf(c == null ? 1 : c.intValue() + 1));
            }
            String mainKey = null;
            int mainCount = -1;
            for (Map.Entry<String, Integer> en : counts.entrySet()) {
                if (en.getValue().intValue() > mainCount) {
                    mainCount = en.getValue().intValue();
                    mainKey = en.getKey();
                }
            }
            String exercise = "";
            int machine = 0;
            Map<Integer, Integer> repCounts =
                    new LinkedHashMap<Integer, Integer>();
            double volume = 0, kcal = 0;
            int hrSum = 0, hrCount = 0;
            for (ExportData.Entry e : day) {
                volume += e.volume;
                kcal += e.kcal;
                if (e.hrAvg > 0) { hrSum += e.hrAvg; hrCount++; }
                if (mainKey != null && mainKey.equals(entryKey(e))) {
                    exercise = entryLabel(e);
                    machine = e.machine;
                    Integer c = repCounts.get(Integer.valueOf(e.reps));
                    repCounts.put(Integer.valueOf(e.reps),
                            Integer.valueOf(c == null ? 1 : c.intValue() + 1));
                }
            }
            int reps = 0, bestRepCount = -1;
            for (Map.Entry<Integer, Integer> en : repCounts.entrySet()) {
                int c = en.getValue().intValue();
                int r = en.getKey().intValue();
                if (c > bestRepCount || (c == bestRepCount && r > reps)) {
                    bestRepCount = c;
                    reps = r;
                }
            }
            int hrAvg = hrCount > 0
                    ? (int) Math.round((double) hrSum / hrCount) : 0;
            out.add(new Session(date, day, exercise, machine, reps,
                    volume, kcal, hrAvg));
        }
        return out;
    }

    /** Data curta do mockup: "16 dez 2026". */
    public static String sessionDateLabel(String isoDate) {
        LocalDate d = Stats.parseDate(isoDate);
        if (d == null) return isoDate == null ? "" : isoDate;
        return d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1]
                + " " + d.getYear();
    }
}
