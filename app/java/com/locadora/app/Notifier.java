package com.locadora.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/** Avisos locais de episódios novos (sem servidor push).
 *  As datas vêm do catalogo.json (episodios_novos), agendadas às 10h. */
public class Notifier {
    static final String CANAL = "episodios_novos";

    static void criarCanal(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CANAL) == null) {
            NotificationChannel ch = new NotificationChannel(
                CANAL, "Episódios novos", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Aviso quando sai episódio novo das séries que você acompanha");
            nm.createNotificationChannel(ch);
        }
    }

    static void reagendar(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences("locadora", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("notificacoes", true)) return;
        String json = prefs.getString("episodios", "[]");
        try {
            JSONArray arr = new JSONArray(json);
            AlarmManager am = ctx.getSystemService(AlarmManager.class);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject ep = arr.getJSONObject(i);
                String data = ep.optString("data", "");
                String[] p = data.split("-");
                if (p.length != 3) continue;
                Calendar cal = Calendar.getInstance();
                cal.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1,
                        Integer.parseInt(p[2]), 10, 0, 0);
                cal.set(Calendar.MILLISECOND, 0);
                if (cal.getTimeInMillis() <= System.currentTimeMillis()) continue;
                Intent i2 = new Intent(ctx, EpisodeReceiver.class);
                i2.putExtra("titulo", ep.optString("titulo", "Sua série"));
                i2.putExtra("episodio", ep.optString("episodio", ""));
                int codigo = (ep.optString("titulo") + data).hashCode();
                PendingIntent pi = PendingIntent.getBroadcast(ctx, codigo, i2,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                if (am != null) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
                }
            }
        } catch (Exception ignored) { }
    }

    static void cancelarTudo(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences("locadora", Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(prefs.getString("episodios", "[]"));
            AlarmManager am = ctx.getSystemService(AlarmManager.class);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject ep = arr.getJSONObject(i);
                int codigo = (ep.optString("titulo") + ep.optString("data")).hashCode();
                PendingIntent pi = PendingIntent.getBroadcast(ctx, codigo,
                    new Intent(ctx, EpisodeReceiver.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                if (am != null) am.cancel(pi);
            }
        } catch (Exception ignored) { }
    }

    static void mostrar(Context ctx, String titulo, String episodio) {
        criarCanal(ctx);
        Intent abrir = new Intent(ctx, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(ctx, titulo.hashCode(), abrir,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String texto = "Episódio novo de " + titulo
            + (episodio == null || episodio.isEmpty() ? "" : " (" + episodio + ")")
            + " saiu hoje. Procure na UNITV!";
        Notification n = new Notification.Builder(ctx, CANAL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🎬 Locadora")
            .setContentText(texto)
            .setStyle(new Notification.BigTextStyle().bigText(texto))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build();
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(titulo.hashCode(), n);
    }
}
