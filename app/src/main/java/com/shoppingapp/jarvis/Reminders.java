package com.shoppingapp.jarvis;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Keeps one AlarmManager alarm per note reminder. The web app owns the list;
 * this class only mirrors it into SharedPreferences so alarms survive a reboot
 * and the app being closed or updated.
 */
final class Reminders {
    static final String CHANNEL = "murekkep-reminders";
    static final String ALARM_CHANNEL = "murekkep-reminders-alarm";
    static final String ALARM_FALLBACK_CHANNEL = "murekkep-reminders-alarm-sound";
    private static final String PREFS = "murekkep.reminders";
    private static final String KEY = "items";

    private Reminders() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, "Hatırlatıcılar", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Notlar için kurduğun saatli hatırlatıcılar");
        manager.createNotificationChannel(channel);

        // The ring itself comes from AlarmRing; this channel stays silent so
        // the sound is not started twice. The fallback channel below carries
        // the sound when AlarmRing cannot start.
        NotificationChannel alarm = new NotificationChannel(
                ALARM_CHANNEL,
                "Alarmlı hatırlatıcılar",
                NotificationManager.IMPORTANCE_HIGH);
        alarm.setDescription("Alarm sesiyle çalan not hatırlatıcıları");
        alarm.setSound(null, null);
        alarm.enableVibration(true);
        alarm.setVibrationPattern(new long[]{0, 700, 500, 700, 500, 900});
        alarm.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(alarm);

        // AlarmRing plays the ringtone itself. When it cannot start one (no
        // alarm sound on the device, a broken ringtone file), the reminder is
        // posted on this channel instead, so the system still plays a sound and
        // vibrates rather than letting the alarm go by silently.
        NotificationChannel fallback = new NotificationChannel(
                ALARM_FALLBACK_CHANNEL,
                "Alarmlı hatırlatıcılar (yedek ses)",
                NotificationManager.IMPORTANCE_HIGH);
        fallback.setDescription(
                "Alarm sesi çalınamadığında hatırlatıcıyı sesle ve titreşimle duyurur");
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        if (sound != null) {
            fallback.setSound(sound, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
        }
        fallback.enableVibration(true);
        fallback.setVibrationPattern(new long[]{0, 700, 500, 700, 500, 900});
        fallback.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(fallback);
    }

    /** Replaces the stored list with the JSON sent by the web app. */
    static synchronized int sync(Context context, String json) {
        SharedPreferences prefs = prefs(context);
        cancelStored(context, prefs.getString(KEY, "[]"));
        prefs.edit().putString(KEY, json == null ? "[]" : json).apply();
        return scheduleStored(context);
    }

    /** Re-arms future alarms after a reboot, update or permission change. */
    static synchronized int reschedule(Context context) {
        return scheduleStored(context);
    }

    static synchronized void cancel(Context context, String id) {
        if (id == null || id.isEmpty()) return;
        SharedPreferences prefs = prefs(context);
        JSONArray next = new JSONArray();
        try {
            JSONArray list = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < list.length(); i += 1) {
                JSONObject item = list.optJSONObject(i);
                if (item == null) continue;
                if (!id.equals(item.optString("id", ""))) next.put(item);
            }
        } catch (Exception ignored) {
            // A corrupt list is replaced by an empty one below.
        }
        prefs.edit().putString(KEY, next.toString()).apply();
        cancelAlarm(context, id);
    }

    private static int scheduleStored(Context context) {
        ensureChannel(context);
        String raw = prefs(context).getString(KEY, "[]");
        int scheduled = 0;
        try {
            JSONArray list = new JSONArray(raw == null ? "[]" : raw);
            long now = System.currentTimeMillis();
            for (int i = 0; i < list.length(); i += 1) {
                JSONObject item = list.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id", "");
                long at = item.optLong("at", 0);
                if (id.isEmpty() || at <= now + 1000) continue;
                schedule(
                        context,
                        id,
                        item.optString("title", ""),
                        item.optString("body", ""),
                        at,
                        item.optBoolean("alarm", false));
                scheduled += 1;
            }
        } catch (Exception ignored) {
            // A corrupt list leaves the existing alarms untouched.
        }
        return scheduled;
    }

    private static void schedule(
            Context context, String id, String title, String body, long at, boolean alarm) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        PendingIntent pending = pending(context, id, title, body, alarm);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && !manager.canScheduleExactAlarms()) {
                // Without the special exact-alarm grant Android may batch this;
                // it still arrives, just not to the exact minute.
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
            } else {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
            }
        } catch (SecurityException denied) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
        }
    }

    private static void cancelStored(Context context, String raw) {
        try {
            JSONArray list = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < list.length(); i += 1) {
                JSONObject item = list.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id", "");
                if (!id.isEmpty()) cancelAlarm(context, id);
            }
        } catch (Exception ignored) {
            // Nothing to cancel when the stored list cannot be parsed.
        }
    }

    private static void cancelAlarm(Context context, String id) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        PendingIntent pending = pending(context, id, "", "", false);
        manager.cancel(pending);
        pending.cancel();
    }

    private static PendingIntent pending(
            Context context, String id, String title, String body, boolean alarm) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ReminderReceiver.REMIND);
        intent.putExtra("id", id);
        intent.putExtra("title", title);
        intent.putExtra("body", body);
        intent.putExtra("alarm", alarm);
        return PendingIntent.getBroadcast(
                context,
                codeFor(id),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** A stable, non-negative request code for a note id. */
    static int codeFor(String id) {
        return id.hashCode() & 0x7fffffff;
    }
}
