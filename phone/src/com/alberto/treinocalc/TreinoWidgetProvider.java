package com.alberto.treinocalc;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Widget da tela inicial do celular: séries e volume da semana,
 * sequência atual e data do último treino. Toque abre o PhoneActivity.
 *
 * Lê os mesmos dados locais do PhoneActivity, sem duplicar formato:
 * SharedPreferences "treinocalc_celular", chave "backup" (texto no
 * formato ExportData.toBackup/parseBackup) e, para o rodapé, a chave
 * "ultima_sincronizacao". As contas reaproveitam as classes puras que
 * o build-phone.sh já copia para o celular (ExportData, Stats,
 * Features) — igual à tela Início: Stats.weekSummary +
 * Features.streakDays.
 *
 * INTEGRAÇÃO — trecho necessário no phone/AndroidManifest.xml, dentro
 * de <application> (ainda NÃO aplicado; quem integra é o PhoneActivity):
 *
 *     <receiver
 *         android:name=".TreinoWidgetProvider"
 *         android:exported="true"
 *         android:label="Treino">
 *         <intent-filter>
 *             <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
 *         </intent-filter>
 *         <meta-data
 *             android:name="android.appwidget.provider"
 *             android:resource="@xml/widget_treino_info" />
 *     </receiver>
 *
 * Depois de sincronizar/importar (persist()), vale chamar
 * TreinoWidgetProvider.updateAll(context) para o widget refletir os
 * dados novos na hora, sem esperar o período de 30 min.
 */
public class TreinoWidgetProvider extends AppWidgetProvider {

    // Mesmas chaves do PhoneActivity (loadLocal/persist/sincronização).
    private static final String PREFS = "treinocalc_celular";
    private static final String KEY_BACKUP = "backup";
    private static final String KEY_LAST_SYNC = "ultima_sincronizacao";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager,
                         int[] appWidgetIds) {
        RemoteViews views = buildViews(context);
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, views);
        }
    }

    /**
     * Atualiza todos os widgets colocados na tela inicial.
     * Seguro chamar mesmo sem nenhum widget (vira no-op) e de qualquer
     * thread. Chamar após sincronizar/importar dados novos.
     */
    public static void updateAll(Context context) {
        if (context == null) return;
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(
                    new ComponentName(context, TreinoWidgetProvider.class));
            if (ids == null || ids.length == 0) return;
            RemoteViews views = buildViews(context);
            for (int id : ids) {
                manager.updateAppWidget(id, views);
            }
        } catch (Exception e) {
            // Widget nunca pode derrubar o app (ex.: launcher sem suporte).
        }
    }

    private static RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(),
                R.layout.widget_treino);

        // Toque em qualquer lugar do widget abre o app.
        Intent open = new Intent(context, PhoneActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pending);

        List<ExportData.Entry> entries = loadEntries(context);
        if (entries.isEmpty()) {
            views.setTextViewText(R.id.widget_series_value, "—");
            views.setTextViewText(R.id.widget_volume_value, "—");
            views.setTextViewText(R.id.widget_streak_value, "—");
            views.setTextViewText(R.id.widget_last_value, "—");
            views.setTextViewText(R.id.widget_status,
                    "Sincronize com o relógio para ver seus treinos");
            return views;
        }

        LocalDate today = LocalDate.now();
        Stats.WeekSummary week = Stats.weekSummary(entries, today);
        int streak = Features.streakDays(entries, today);
        ExportData.Entry last = lastEntry(entries);

        views.setTextViewText(R.id.widget_series_value,
                String.valueOf(week.totalSets));
        views.setTextViewText(R.id.widget_volume_value,
                fmtKg(week.totalVolume));
        views.setTextViewText(R.id.widget_streak_value,
                streak + (streak == 1 ? " dia" : " dias"));
        views.setTextViewText(R.id.widget_last_value,
                last == null ? "—" : ExportData.fmtDateBr(last.date));

        String lastSync = context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST_SYNC, "");
        views.setTextViewText(R.id.widget_status,
                lastSync != null && lastSync.length() > 0
                        ? "Última sincronização: " + lastSync
                        : "Toque para abrir o Treino");
        return views;
    }

    /** Mesmo caminho do PhoneActivity.loadLocal(); vazio se algo falhar. */
    private static List<ExportData.Entry> loadEntries(Context context) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS,
                    Context.MODE_PRIVATE);
            String backup = prefs.getString(KEY_BACKUP, "");
            if (backup == null || backup.length() == 0) {
                return new ArrayList<ExportData.Entry>();
            }
            List<ExportData.Entry> parsed = ExportData.parseBackup(backup);
            return parsed != null ? parsed
                    : new ArrayList<ExportData.Entry>();
        } catch (Exception e) {
            // Dado corrompido não pode quebrar o launcher: mostra vazio.
            return new ArrayList<ExportData.Entry>();
        }
    }

    /** Série mais recente (data+hora), sem depender da ordem da lista. */
    private static ExportData.Entry lastEntry(List<ExportData.Entry> entries) {
        ExportData.Entry best = null;
        for (ExportData.Entry e : entries) {
            if (best == null
                    || e.date.compareTo(best.date) > 0
                    || (e.date.equals(best.date)
                            && e.time.compareTo(best.time) > 0)) {
                best = e;
            }
        }
        return best;
    }

    /** Igual ao PhoneActivity.fmtKg: kg inteiro com vírgula decimal. */
    private static String fmtKg(double v) {
        return ExportData.fmtCsv(Math.round(v)) + " kg";
    }
}
