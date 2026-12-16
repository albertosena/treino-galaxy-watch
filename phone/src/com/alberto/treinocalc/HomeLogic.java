package com.alberto.treinocalc;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Lógica pura da Home do celular (v138, fiel ao mockup aprovado):
 * saudação por hora, formatação pt-BR, faixa da semana, alturas das
 * barras, estado curto da pílula de sincronização e escolha do último
 * treino. Sem Android — testável na JVM (tests/HomeLogicTest.java).
 */
public final class HomeLogic {

    private HomeLogic() { }

    // ---------------- saudação ----------------

    /** "Bom dia" / "Boa tarde" / "Boa noite" pela hora (0–23). */
    public static String greeting(int hour) {
        int h = ((hour % 24) + 24) % 24;
        if (h < 12) return "Bom dia";
        if (h < 18) return "Boa tarde";
        return "Boa noite";
    }

    // ---------------- números pt-BR ----------------

    /** Milhares com ponto, padrão pt-BR: 4280 -> "4.280". */
    public static String formatThousands(long value) {
        boolean negative = value < 0;
        String digits = String.valueOf(negative ? -value : value);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) out.append('.');
            out.append(digits.charAt(i));
        }
        return (negative ? "-" : "") + out.toString();
    }

    // ---------------- semana ----------------

    private static final String[] MONTHS = {
            "jan", "fev", "mar", "abr", "mai", "jun",
            "jul", "ago", "set", "out", "nov", "dez"};

    /**
     * Faixa da semana como no mockup: mesmo mês "14 — 20 dez";
     * meses diferentes "28 dez — 3 jan".
     */
    public static String weekRangeLabel(LocalDate start, LocalDate end) {
        if (start == null || end == null) return "";
        String endLabel = end.getDayOfMonth() + " "
                + MONTHS[end.getMonthValue() - 1];
        if (start.getMonthValue() == end.getMonthValue()
                && start.getYear() == end.getYear()) {
            return start.getDayOfMonth() + " \u2014 " + endLabel;
        }
        return start.getDayOfMonth() + " "
                + MONTHS[start.getMonthValue() - 1]
                + " \u2014 " + endLabel;
    }

    /** Altura mínima (fração) da barra de um dia sem treino: toco curto. */
    public static final double EMPTY_BAR_FRACTION = 0.18;
    /** Altura mínima de um dia com treino, para nunca sumir. */
    public static final double MIN_BAR_FRACTION = 0.16;

    /**
     * Frações (0–1) das 7 barras seg–dom a partir do volume por dia.
     * Dia vazio vira toco curto cinza; dia com volume é proporcional
     * ao maior dia da semana, com piso mínimo visível.
     */
    public static double[] weekBarFractions(double[] volumePerDay) {
        double[] out = new double[7];
        double max = 0;
        if (volumePerDay != null) {
            for (int i = 0; i < Math.min(7, volumePerDay.length); i++) {
                if (volumePerDay[i] > max) max = volumePerDay[i];
            }
        }
        for (int i = 0; i < 7; i++) {
            double v = volumePerDay != null && i < volumePerDay.length
                    ? volumePerDay[i] : 0;
            if (v <= 0 || max <= 0) {
                out[i] = EMPTY_BAR_FRACTION;
            } else {
                out[i] = Math.max(MIN_BAR_FRACTION, Math.min(1.0, v / max));
            }
        }
        return out;
    }

    /** Dia com treino na semana? (decide verde apagado vs cinza). */
    public static boolean weekDayHasVolume(double[] volumePerDay, int index) {
        return volumePerDay != null && index >= 0
                && index < volumePerDay.length && volumePerDay[index] > 0;
    }

    // ---------------- pílula de sincronização ----------------

    public static final int PILL_SYNCED = 0;
    public static final int PILL_SYNCING = 1;
    public static final int PILL_NOT_FOUND = 2;
    public static final int PILL_NEVER = 3;

    /**
     * Estado curto da pílula da Home. A mensagem detalhada continua
     * em Ajustes → Relógio; aqui só o estado. A falha silenciosa da
     * sincronização automática chega com statusError=false e a
     * mensagem longa "Relógio não encontrado..." — também é
     * reconhecida, para a Home nunca mostrar o parágrafo de erro.
     */
    public static int syncPillState(boolean syncing, boolean statusError,
                                    String statusMessage,
                                    boolean hasLastSync) {
        if (syncing) return PILL_SYNCING;
        String msg = statusMessage == null ? ""
                : statusMessage.toLowerCase(new Locale("pt", "BR"));
        if (msg.contains("não encontrado") || msg.contains("nao encontrado")) {
            return PILL_NOT_FOUND;
        }
        if (statusError && msg.length() > 0) return PILL_NOT_FOUND;
        return hasLastSync ? PILL_SYNCED : PILL_NEVER;
    }

    /** Texto curto da pílula para cada estado. */
    public static String syncPillLabel(int state) {
        switch (state) {
            case PILL_SYNCING: return "Sincronizando\u2026";
            case PILL_NOT_FOUND: return "Relógio não encontrado";
            case PILL_NEVER: return "Relógio não sincronizado";
            case PILL_SYNCED:
            default: return "Relógio sincronizado";
        }
    }

    // ---------------- último treino ----------------

    /**
     * Série mais recente (data + hora), independente da ordem da
     * lista; empate fica com a última da lista. Null se não houver.
     */
    public static ExportData.Entry latestEntry(
            List<ExportData.Entry> entries) {
        if (entries == null || entries.isEmpty()) return null;
        ExportData.Entry best = null;
        String bestKey = "";
        for (ExportData.Entry e : entries) {
            if (e == null) continue;
            String key = (e.date == null ? "" : e.date) + " "
                    + (e.time == null ? "" : e.time);
            if (best == null || key.compareTo(bestKey) >= 0) {
                best = e;
                bestKey = key;
            }
        }
        return best;
    }

    /**
     * Linha do último treino como no mockup: "18,5 kg · 3 × 15"
     * (peso modal do último dia na máquina/exercício, séries do dia
     * e reps modais — agregação de Features.lastExercise).
     */
    public static String lastWorkoutLine(Features.LastExercise last) {
        if (last == null || !last.found) return "";
        return ExportData.fmtCsv(last.weight) + " kg \u00B7 "
                + last.sets + " \u00D7 " + last.reps;
    }
}
