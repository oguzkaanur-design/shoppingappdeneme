package com.shoppingapp.jarvis;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

/**
 * Plays the phone's alarm sound for an alarm reminder. Playing audio keeps the
 * process at foreground importance, so the ring survives the receiver
 * returning; it stops when the notification is dismissed, opened or after a
 * minute, whichever comes first. Returns whether the ringtone actually
 * started, so the caller can fall back to the notification channel's sound.
 */
final class AlarmRing {
    private static final long LIMIT_MS = 60_000;
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final Runnable stopRunnable = AlarmRing::stop;

    private static MediaPlayer player;

    private AlarmRing() {}

    static synchronized boolean start(Context context) {
        stop();
        MediaPlayer next = new MediaPlayer();
        try {
            Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            if (sound == null) return false;
            next.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            next.setDataSource(context, sound);
            next.setLooping(true);
            next.prepare();
            next.start();
        } catch (Exception error) {
            try {
                next.release();
            } catch (Exception ignored) {
                // The player never started, so there is nothing to release.
            }
            return false;
        }
        player = next;
        handler.postDelayed(stopRunnable, LIMIT_MS);
        return true;
    }

    static synchronized void stop() {
        handler.removeCallbacks(stopRunnable);
        MediaPlayer current = player;
        player = null;
        if (current == null) return;
        try {
            current.stop();
        } catch (Exception ignored) {
            // It may already have finished.
        }
        try {
            current.release();
        } catch (Exception ignored) {
            // Released twice is harmless here.
        }
    }
}
