package com.alberto.treinocalc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lógica pura (sem Android) de exportação dos dados de treino:
 * lê as entradas salvas por data, gera CSV e a página HTML de resumo.
 * Fica separada para poder ser testada na JVM do desktop.
 */
public class ExportData {

    public static class Entry {
        public final String date;    // yyyy-MM-dd
        public final String time;    // HH:mm
        public final int machine;
        public final double weight;
        public final int reps;
        public final double volume;
        public final String exercise; // pode ser "" (registros antigos, v1/v2)
        public final double rpe;       // 0 = não informado (v8)
        public final String technique; // "", "Drop set", "Bi-set", "Até a falha" (v8)
        public final String muscle;    // grupo muscular (v9), "" em registros antigos
        public final int hrAvg;        // FC média bpm, 0 = sem sensor (v11)
        public final int hrMax;        // FC máxima bpm, 0 = sem sensor (v11)
        public final double kcal;      // kcal da condução, 0 = sem (v132)
        public final int durationSec;  // duração da condução, 0 = sem (v132)

        public Entry(String date, String time, int machine,
                     double weight, int reps, double volume) {
            this(date, time, machine, weight, reps, volume, "");
        }

        public Entry(String date, String time, int machine,
                     double weight, int reps, double volume, String exercise) {
            this(date, time, machine, weight, reps, volume, exercise,
                    0, "", "", 0, 0, 0, 0);
        }

        public Entry(String date, String time, int machine,
                     double weight, int reps, double volume, String exercise,
                     double rpe, String technique, String muscle,
                     int hrAvg, int hrMax) {
            this(date, time, machine, weight, reps, volume, exercise,
                    rpe, technique, muscle, hrAvg, hrMax, 0, 0);
        }

        public Entry(String date, String time, int machine,
                     double weight, int reps, double volume, String exercise,
                     double rpe, String technique, String muscle,
                     int hrAvg, int hrMax, double kcal, int durationSec) {
            this.date = date;
            this.time = time;
            this.machine = machine;
            this.weight = weight;
            this.reps = reps;
            this.volume = volume;
            this.exercise = exercise == null ? "" : exercise.trim();
            this.rpe = rpe;
            this.technique = technique == null ? "" : technique.trim();
            this.muscle = muscle == null ? "" : muscle.trim();
            this.hrAvg = hrAvg;
            this.hrMax = hrMax;
            this.kcal = kcal;
            this.durationSec = durationSec;
        }
    }

    /**
     * Extrai todas as séries de todos os dias a partir do mapa do
     * SharedPreferences. Chaves: "log_yyyy-MM-dd", valor com linhas
     * "hora|maquina|peso|reps|volume" (v1/v2) ou
     * "hora|maquina|peso|reps|volume|exercicio" (v3+).
     * Resultado ordenado por data/hora.
     */
    public static List<Entry> parse(Map<String, ?> all) {
        List<Entry> out = new ArrayList<Entry>();
        if (all == null) return out;
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String key = e.getKey();
            if (key == null || !key.startsWith("log_")) continue;
            String date = key.substring(4);
            if (!(e.getValue() instanceof String)) continue;
            String raw = (String) e.getValue();
            if (raw.length() == 0) continue;
            for (String line : raw.split("\n")) {
                String[] p = line.trim().split("\\|");
                if (p.length < 5) continue;
                try {
                    out.add(new Entry(
                            date,
                            p[0],
                            Integer.parseInt(p[1].trim()),
                            Double.parseDouble(p[2].trim()),
                            Integer.parseInt(p[3].trim()),
                            Double.parseDouble(p[4].trim()),
                            p.length >= 6 ? p[5].trim() : "",
                            p.length >= 7 ? parseDoubleSafe(p[6]) : 0,
                            p.length >= 8 ? p[7].trim() : "",
                            p.length >= 9 ? p[8].trim() : "",
                            p.length >= 10 ? parseIntSafe(p[9]) : 0,
                            p.length >= 11 ? parseIntSafe(p[10]) : 0,
                            p.length >= 12 ? parseDoubleSafe(p[11]) : 0,
                            p.length >= 13 ? parseIntSafe(p[12]) : 0));
                } catch (NumberFormatException ignored) {
                    // linha inválida: pula
                }
            }
        }
        Collections.sort(out, new Comparator<Entry>() {
            public int compare(Entry a, Entry b) {
                int c = a.date.compareTo(b.date);
                if (c != 0) return c;
                return a.time.compareTo(b.time);
            }
        });
        return out;
    }

    public static double parseDoubleSafe(String s) {
        try { return Double.parseDouble(s.trim().replace(',', '.')); }
        catch (Exception e) { return 0; }
    }

    public static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) { return 0; }
    }

    public static double totalVolume(List<Entry> entries) {
        double total = 0;
        for (Entry e : entries) total += e.volume;
        return total;
    }

    public static int dayCount(List<Entry> entries) {
        Set<String> days = new HashSet<String>();
        for (Entry e : entries) days.add(e.date);
        return days.size();
    }

    /** Número com vírgula decimal, sem zeros desnecessários (padrão BR). */
    public static String fmtCsv(double v) {
        String s;
        if (v == Math.floor(v)) {
            s = String.format(Locale.US, "%.0f", v);
        } else {
            s = String.format(Locale.US, "%.2f", v);
            while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
            if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        }
        return s.replace('.', ',');
    }

    /** Remove separadores que quebrariam o CSV/armazenamento. */
    public static String csvSafe(String s) {
        if (s == null) return "";
        return s.replace(';', ',').replace('|', ' ')
                .replace('\n', ' ').replace('\r', ' ').trim();
    }

    public static String fmtDateBr(String iso) {
        if (iso != null && iso.length() == 10) {
            return iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4);
        }
        return iso == null ? "" : iso;
    }

    /**
     * CSV separado por ponto e vírgula e com vírgula decimal,
     * para abrir direto no Excel em português.
     */
    public static String toCsv(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append("data;hora;maquina;exercicio;grupo_muscular;peso_kg;repeticoes;volume_kg;rpe;tecnica;fc_media;fc_maxima;kcal;duracao_s\r\n");
        for (Entry e : entries) {
            sb.append(fmtDateBr(e.date)).append(';')
                    .append(e.time).append(';')
                    .append(e.machine).append(';')
                    .append(csvSafe(e.exercise)).append(';')
                    .append(csvSafe(e.muscle)).append(';')
                    .append(fmtCsv(e.weight)).append(';')
                    .append(e.reps).append(';')
                    .append(fmtCsv(e.volume)).append(';')
                    .append(e.rpe > 0 ? fmtCsv(e.rpe) : "").append(';')
                    .append(csvSafe(e.technique)).append(';')
                    .append(e.hrAvg > 0 ? String.valueOf(e.hrAvg) : "").append(';')
                    .append(e.hrMax > 0 ? String.valueOf(e.hrMax) : "")
                    .append(';')
                    .append(e.kcal > 0 ? fmtCsv(e.kcal) : "")
                    .append(';')
                    .append(e.durationSec > 0
                            ? String.valueOf(e.durationSec) : "")
                    .append("\r\n");
        }
        return sb.toString();
    }

    /** Página HTML simples (pt-BR) com resumo e link de download do CSV. */
    // ---------- backup / restauração (v5) ----------

    public static final String BACKUP_HEADER = "TREINOCALC-BACKUP v2";
    public static final String BACKUP_HEADER_V1 = "TREINOCALC-BACKUP v1";

    /** Backup em texto: cabeçalho + uma linha por série. */
    public static String toBackup(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append(BACKUP_HEADER).append("\n");
        sb.append("# Treino — backup dos treinos. Guarde este arquivo.\n");
        sb.append("# data|hora|maquina|exercicio|peso_kg|repeticoes|volume_kg|rpe|tecnica|grupo_muscular|fc_media|fc_maxima|kcal|duracao_s\n");
        for (Entry e : entries) {
            sb.append(e.date).append('|').append(e.time).append('|')
                    .append(e.machine).append('|').append(csvSafe(e.exercise)).append('|')
                    .append(e.weight).append('|').append(e.reps).append('|')
                    .append(e.volume).append('|').append(e.rpe).append('|')
                    .append(csvSafe(e.technique)).append('|')
                    .append(csvSafe(e.muscle)).append('|')
                    .append(e.hrAvg).append('|').append(e.hrMax)
                    .append('|').append(e.kcal)
                    .append('|').append(e.durationSec).append("\n");
        }
        return sb.toString();
    }

    /**
     * Lê um backup. Retorna null se o formato for inválido
     * (cabeçalho errado ou linha quebrada) — nesse caso nada deve mudar.
     */
    public static List<Entry> parseBackup(String text) {
        if (text == null) return null;
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        List<Entry> out = new ArrayList<Entry>();
        boolean headerSeen = false;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.length() == 0) continue;
            if (!headerSeen) {
                if (!line.equals(BACKUP_HEADER) && !line.equals(BACKUP_HEADER_V1)) return null;
                headerSeen = true;
                continue;
            }
            if (line.startsWith("#")) continue;
            if (line.startsWith("BODY|") || line.startsWith("CARDIO|")
                    || line.startsWith("PLAN|") || line.startsWith("SETTING|")
                    || line.startsWith("GROUP|")
                    || line.startsWith("MACHINE|")
                    || line.startsWith("EXERCISE|")) continue;
            // GROUP|/MACHINE|/EXERCISE| são o cadastro (Registry,
            // Registry): aqui só as séries interessam; quem lê o
            // cadastro é Features.parseBackupFull.
            String[] p = line.split("\\|", -1);
            if (p.length != 7 && p.length < 12) return null;
            if (Stats.parseDate(p[0].trim()) == null) return null;
            try {
                int machine = Integer.parseInt(p[2].trim());
                double weight = Double.parseDouble(p[4].trim().replace(',', '.'));
                int reps = Integer.parseInt(p[5].trim());
                double volume = Double.parseDouble(p[6].trim().replace(',', '.'));
                if (weight < 0 || reps < 0) return null;
                out.add(new Entry(p[0].trim(), p[1].trim(), machine,
                        weight, reps, volume, p[3].trim(),
                        p.length >= 12 ? parseDoubleSafe(p[7]) : 0,
                        p.length >= 12 ? p[8].trim() : "",
                        p.length >= 12 ? p[9].trim() : "",
                        p.length >= 12 ? parseIntSafe(p[10]) : 0,
                        p.length >= 12 ? parseIntSafe(p[11]) : 0,
                        p.length >= 14 ? parseDoubleSafe(p[12]) : 0,
                        p.length >= 14 ? parseIntSafe(p[13]) : 0));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (!headerSeen) return null;
        Collections.sort(out, new Comparator<Entry>() {
            public int compare(Entry a, Entry b) {
                int c = a.date.compareTo(b.date);
                return c != 0 ? c : a.time.compareTo(b.time);
            }
        });
        return out;
    }

    public static class MergeResult {
        public List<Entry> merged;
        public int added;
        public int duplicates;
    }

    private static String dedupeKey(Entry e) {
        return e.date + "|" + e.time + "|" + e.machine + "|" + e.weight + "|" + e.reps;
    }

    /** Mescla sem duplicar (data+hora+máquina+peso+reps). Duplicada
     *  com mais dados (FC/kcal/duração, v132) substitui a pobre:
     *  sincronizar no meio da condução e de novo no fim não perde
     *  as calorias calculadas ao terminar. */
    public static MergeResult merge(List<Entry> existing, List<Entry> incoming) {
        MergeResult r = new MergeResult();
        r.merged = new ArrayList<Entry>(existing);
        Map<String, Integer> indexByKey =
                new java.util.HashMap<String, Integer>();
        for (int i = 0; i < r.merged.size(); i++) {
            indexByKey.put(dedupeKey(r.merged.get(i)), i);
        }
        for (Entry e : incoming) {
            String k = dedupeKey(e);
            Integer idx = indexByKey.get(k);
            if (idx != null) {
                r.duplicates++;
                Entry cur = r.merged.get(idx.intValue());
                if (richness(e) > richness(cur)) {
                    r.merged.set(idx.intValue(), e);
                }
            } else {
                indexByKey.put(k, r.merged.size());
                r.merged.add(e);
                r.added++;
            }
        }
        Collections.sort(r.merged, new Comparator<Entry>() {
            public int compare(Entry a, Entry b) {
                int c = a.date.compareTo(b.date);
                return c != 0 ? c : a.time.compareTo(b.time);
            }
        });
        return r;
    }

    private static int richness(Entry e) {
        int n = 0;
        if (e.hrAvg > 0) n++;
        if (e.hrMax > 0) n++;
        if (e.kcal > 0) n++;
        if (e.durationSec > 0) n++;
        if (e.exercise.length() > 0) n++;
        return n;
    }

    /** Linha no formato de armazenamento do SharedPreferences. */
    public static String storageLine(Entry e) {
        return e.time + "|" + e.machine + "|" + e.weight + "|" + e.reps
                + "|" + e.volume + "|" + csvSafe(e.exercise)
                + "|" + e.rpe + "|" + csvSafe(e.technique)
                + "|" + csvSafe(e.muscle) + "|" + e.hrAvg + "|" + e.hrMax
                + "|" + e.kcal + "|" + e.durationSec;
    }
}
