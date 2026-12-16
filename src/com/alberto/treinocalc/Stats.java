package com.alberto.treinocalc;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lógica pura (sem Android) de estatísticas: resumo semanal,
 * histórico por dia e recordes pessoais. Testável na JVM do desktop.
 */
public class Stats {

    /** Segunda-feira da semana que contém a data. */
    public static LocalDate weekStart(LocalDate date) {
        return date.with(DayOfWeek.MONDAY);
    }

    public static List<ExportData.Entry> inRange(List<ExportData.Entry> entries,
                                                  LocalDate from, LocalDate toInclusive) {
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>();
        for (ExportData.Entry e : entries) {
            LocalDate d = parseDate(e.date);
            if (d == null) continue;
            if (!d.isBefore(from) && !d.isAfter(toInclusive)) out.add(e);
        }
        return out;
    }

    public static LocalDate parseDate(String iso) {
        try {
            return LocalDate.parse(iso);
        } catch (Exception e) {
            return null;
        }
    }

    public static class WeekSummary {
        public LocalDate start;              // segunda
        public LocalDate end;                // domingo
        public double totalVolume;
        public int totalSets;
        public int[] setsPerDay = new int[7];        // seg..dom
        public double[] volumePerDay = new double[7];
        public double prevTotalVolume;
        public int prevTotalSets;
        /** "Máq. 3 · Supino" -> volume, ordenado desc. */
        public LinkedHashMap<String, Double> volumeByMachine = new LinkedHashMap<String, Double>();
    }

    public static WeekSummary weekSummary(List<ExportData.Entry> entries, LocalDate today) {
        WeekSummary w = new WeekSummary();
        w.start = weekStart(today);
        w.end = w.start.plusDays(6);
        List<ExportData.Entry> cur = inRange(entries, w.start, w.end);
        List<ExportData.Entry> prev = inRange(entries, w.start.minusDays(7), w.start.minusDays(1));

        Map<String, Double> byMachine = new TreeMap<String, Double>();
        for (ExportData.Entry e : cur) {
            w.totalVolume += e.volume;
            w.totalSets++;
            LocalDate d = parseDate(e.date);
            if (d != null) {
                int idx = d.getDayOfWeek().getValue() - 1; // seg=0
                w.setsPerDay[idx]++;
                w.volumePerDay[idx] += e.volume;
            }
            String label = "Máq. " + e.machine
                    + (e.exercise.length() > 0 ? " · " + e.exercise : "");
            Double v = byMachine.get(label);
            byMachine.put(label, (v == null ? 0 : v) + e.volume);
        }
        for (ExportData.Entry e : prev) {
            w.prevTotalVolume += e.volume;
            w.prevTotalSets++;
        }
        List<Map.Entry<String, Double>> sorted =
                new ArrayList<Map.Entry<String, Double>>(byMachine.entrySet());
        Collections.sort(sorted, new Comparator<Map.Entry<String, Double>>() {
            public int compare(Map.Entry<String, Double> a, Map.Entry<String, Double> b) {
                return Double.compare(b.getValue(), a.getValue());
            }
        });
        for (Map.Entry<String, Double> e : sorted) {
            w.volumeByMachine.put(e.getKey(), e.getValue());
        }
        return w;
    }

    /** Variação percentual vs semana anterior; NaN se não houver base. */
    public static double percentChange(double current, double previous) {
        if (previous <= 0) return Double.NaN;
        return (current - previous) / previous * 100.0;
    }

    public static class DayTotal {
        public String date;
        public int sets;
        public double volume;
    }

    /** Dias com treino, mais recente primeiro. */
    public static List<DayTotal> dayTotals(List<ExportData.Entry> entries) {
        Map<String, DayTotal> map = new TreeMap<String, DayTotal>();
        for (ExportData.Entry e : entries) {
            DayTotal d = map.get(e.date);
            if (d == null) {
                d = new DayTotal();
                d.date = e.date;
                map.put(e.date, d);
            }
            d.sets++;
            d.volume += e.volume;
        }
        List<DayTotal> out = new ArrayList<DayTotal>(map.values());
        Collections.sort(out, new Comparator<DayTotal>() {
            public int compare(DayTotal a, DayTotal b) {
                return b.date.compareTo(a.date);
            }
        });
        return out;
    }

    public static class Record {
        public int machine;
        public String exercise = "";
        public double maxWeight;
        public double maxVolume;
        public String maxWeightDate = "";
    }

    /** Recordes por máquina, ordenados por número da máquina. */
    public static List<Record> records(List<ExportData.Entry> entries) {
        Map<Integer, Record> map = new TreeMap<Integer, Record>();
        for (ExportData.Entry e : entries) {
            Record r = map.get(e.machine);
            if (r == null) {
                r = new Record();
                r.machine = e.machine;
                map.put(e.machine, r);
            }
            if (e.weight > r.maxWeight) {
                r.maxWeight = e.weight;
                r.maxWeightDate = e.date;
                if (e.exercise.length() > 0) r.exercise = e.exercise;
            }
            if (e.volume > r.maxVolume) r.maxVolume = e.volume;
            if (r.exercise.length() == 0 && e.exercise.length() > 0) {
                r.exercise = e.exercise;
            }
        }
        return new ArrayList<Record>(map.values());
    }

    /**
     * Mensagem de recorde se a nova série superar o recorde anterior da
     * máquina (peso ou volume). Vazio se não houver recorde anterior
     * ou se não superar.
     */
    public static String recordMessage(List<ExportData.Entry> entries, int machine,
                                       double weight, double volume) {
        double maxW = 0;
        double maxV = 0;
        boolean has = false;
        for (ExportData.Entry e : entries) {
            if (e.machine != machine) continue;
            has = true;
            if (e.weight > maxW) maxW = e.weight;
            if (e.volume > maxV) maxV = e.volume;
        }
        if (!has) return "";
        boolean newWeight = weight > maxW;
        boolean newVolume = volume > maxV;
        if (newWeight && newVolume) return "🏆 Novo recorde de peso e volume!";
        if (newWeight) return "🏆 Novo recorde de peso!";
        if (newVolume) return "🏆 Novo recorde de volume!";
        return "";
    }
}
