package com.shoppingapp.jarvis;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

/** Fires when a note reminder's alarm goes off and shows the notification. */
public class ReminderReceiver extends BroadcastReceiver {
    static final String REMIND = "com.murekkep.notes.REMIND";
    static final String DISMISS = "com.murekkep.notes.DISMISS";

    @Override
    public void onReceive(Context context, Intent intent) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (DISMISS.equals(intent.getAction())) {
            AlarmRing.stop();
            if (manager != null) manager.cancel(intent.getIntExtra("code", 0));
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        String noteId = intent.getStringExtra("id");
        if (noteId == null || noteId.isEmpty()) return;
        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        if (title == null || title.trim().isEmpty()) title = "Jarvis";
        if (body == null) body = "";
        boolean alarm = intent.getBooleanExtra("alarm", false);

        Reminders.ensureChannel(context);
        if (manager == null) return;

        // AlarmRing plays the ringtone on a silent channel. If it cannot start,
        // the fallback channel plays its own sound and vibration so an alarm
        // reminder is never completely silent.
        String channel = Reminders.CHANNEL;
        if (alarm) {
            channel = AlarmRing.start(context)
                    ? Reminders.ALARM_CHANNEL
                    : Reminders.ALARM_FALLBACK_CHANNEL;
        }

        int code = Reminders.codeFor(noteId);
        Intent open = new Intent(context, JarvisActivity.class);
        open.setAction(Intent.ACTION_VIEW);
        open.setData(Uri.parse(JarvisConfig.APP_URL + "?open=" + Uri.encode(noteId)));
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(
                context,
                code,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Dismissing (or opening) the alarm stops the ringtone immediately.
        Intent dismiss = new Intent(context, ReminderReceiver.class);
        dismiss.setAction(DISMISS);
        dismiss.putExtra("code", code);
        PendingIntent stop = PendingIntent.getBroadcast(
                context,
                code,
                dismiss,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, channel)
                : new Notification.Builder(context);
        builder.setSmallIcon(com.shoppingapp.R.drawable.ic_reminder)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH);

        if (alarm) {
            builder.setCategory(Notification.CATEGORY_ALARM)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setDeleteIntent(stop)
                    .addAction(0, "Kapat", stop);
            // Waking the screen with the note needs Android 14's user grant.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                    || manager.canUseFullScreenIntent()) {
                builder.setFullScreenIntent(tap, true);
            }
        } else {
            builder.setCategory(Notification.CATEGORY_REMINDER);
        }
        manager.notify(code, builder.build());
    }
}
