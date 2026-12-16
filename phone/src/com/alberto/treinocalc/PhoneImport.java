package com.alberto.treinocalc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lógica pura (sem Android) do app do celular: leitura do CSV
 * exportado/compartilhado por arquivo. Testável na JVM do desktop.
 * A sincronização com o relógio é apenas por Bluetooth (v128).
 */
public class PhoneImport {

    /** dd/MM/yyyy ou yyyy-MM-dd -> yyyy-MM-dd; null se inválida. */
    public static String parseCsvDate(String s) {
        if (s == null) return null;
        s = s.trim();
        String iso;
        if (s.length() == 10 && s.charAt(2) == '/' && s.charAt(5) == '/') {
            iso = s.substring(6, 10) + "-" + s.substring(3, 5) + "-" + s.substring(0, 2);
        } else {
            iso = s;
        }
        return Stats.parseDate(iso) != null ? iso : null;
    }

    private static String unquote(String s) {
        s = s.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1).replace("\"\"", "\"").trim();
        }
        return s;
    }

    private static String col(String[] parts, Map<String, Integer> idx, String name) {
        Integer i = idx.get(name);
        if (i == null || i.intValue() >= parts.length) return "";
        return unquote(parts[i.intValue()]);
    }

    /**
     * Lê o CSV do Treino (separador ';', vírgula decimal), mapeando as
     * colunas pelo nome no cabeçalho. Aceita o formato antigo de 7 colunas
     * (data;hora;maquina;exercicio;peso_kg;repeticoes;volume_kg) e o novo
     * de 12 colunas (com grupo_muscular, rpe, tecnica, fc_media, fc_maxima).
     * Retorna null se o arquivo for inválido — nesse caso nada deve mudar.
     */
    public static List<ExportData.Entry> parseCsv(String text) {
        if (text == null) return null;
        String clean = text;
        if (clean.length() > 0 && clean.charAt(0) == '\uFEFF') {
            clean = clean.substring(1);
        }
        String[] lines = clean.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        Map<String, Integer> idx = null;
        List<ExportData.Entry> out = new ArrayList<ExportData.Entry>();
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.length() == 0) continue;
            if (idx == null) {
                String[] head = line.split(";", -1);
                idx = new HashMap<String, Integer>();
                for (int i = 0; i < head.length; i++) {
                    idx.put(unquote(head[i]).toLowerCase(Locale.US), Integer.valueOf(i));
                }
                if (!idx.containsKey("data") || !idx.containsKey("hora")
                        || !idx.containsKey("maquina")
                        || !(idx.containsKey("peso_kg") || idx.containsKey("peso"))
                        || !idx.containsKey("repeticoes")) {
                    return null;
                }
                continue;
            }
            String[] p = line.split(";", -1);
            String date = parseCsvDate(col(p, idx, "data"));
            String time = col(p, idx, "hora");
            if (date == null || time.length() < 4 || time.indexOf(':') < 0) return null;
            try {
                int machine = Integer.parseInt(col(p, idx, "maquina"));
                String pesoTxt = idx.containsKey("peso_kg")
                        ? col(p, idx, "peso_kg") : col(p, idx, "peso");
                double weight = Double.parseDouble(pesoTxt.replace(',', '.'));
                int reps = Integer.parseInt(col(p, idx, "repeticoes"));
                String volTxt = col(p, idx, "volume_kg");
                double volume = volTxt.length() == 0
                        ? weight * reps
                        : Double.parseDouble(volTxt.replace(',', '.'));
                if (weight < 0 || reps < 0 || volume < 0) return null;
                out.add(new ExportData.Entry(date, time, machine, weight, reps, volume,
                        col(p, idx, "exercicio"),
                        ExportData.parseDoubleSafe(col(p, idx, "rpe")),
                        col(p, idx, "tecnica"),
                        col(p, idx, "grupo_muscular"),
                        ExportData.parseIntSafe(col(p, idx, "fc_media")),
                        ExportData.parseIntSafe(col(p, idx, "fc_maxima"))));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (idx == null || out.isEmpty()) return null;
        Collections.sort(out, new Comparator<ExportData.Entry>() {
            public int compare(ExportData.Entry a, ExportData.Entry b) {
                int c = a.date.compareTo(b.date);
                return c != 0 ? c : a.time.compareTo(b.time);
            }
        });
        return out;
    }

}
