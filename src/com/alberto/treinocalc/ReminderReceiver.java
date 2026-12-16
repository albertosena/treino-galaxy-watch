package com.alberto.treinocalc;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/**
 * Lembrete de treino (v13): dispara nos dias escolhidos e reagenda
 * após reiniciar o relógio. Nunca derruba o app.
 */
public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            SharedPreferences prefs =
                    context.getSharedPreferences("treino", Context.MODE_PRIVATE);
            if (!prefs.getBoolean("reminder_on", false)) return;

            if (intent != null
                    && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
                schedule(context, prefs);
                return;
            }

            // Calendar: domingo=1 ... sábado=7 -> seg=1 ... dom=7
            int calDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
            int isoDay = calDay == Calendar.SUNDAY ? 7 : calDay - 1;
            String days = prefs.getString("reminder_days", "1,3,5");
            boolean today = false;
            for (String d : days.split(",")) {
                if (d.trim().equals(String.valueOf(isoDay))) today = true;
            }
            if (!today) return;

            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(
                        "lembretes", "Lembretes de treino",
                        NotificationManager.IMPORTANCE_DEFAULT));
            }
            Intent open = new Intent(context, MainActivity.class);
            open.putExtra("quick", true);
            PendingIntent pi = PendingIntent.getActivity(context, 8, open,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(context, "lembretes")
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("Hora do treino 💪")
                    .setContentText("Toque para abrir o Treino")
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(8, n);
        } catch (Exception ignored) {
            // lembrete opcional
        }
    }

    private void schedule(Context context, SharedPreferences prefs) {
        try {
            AlarmManager am = (AlarmManager)
                    context.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent intent = new Intent(context, ReminderReceiver.class);
            intent.setAction("com.alberto.treinocalc.LEMBRETE");
            PendingIntent pi = PendingIntent.getBroadcast(context, 7, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, prefs.getInt("reminder_hour", 18));
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                cal.add(Calendar.DAY_OF_YEAR, 1);
            }
            am.setRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY, pi);
        } catch (Exception ignored) {
        }
    }
}
