package com.shoppingapp.jarvis;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Android drops AlarmManager alarms on reboot and after an app update. The
 * reminder list is stored in SharedPreferences, so re-arming it here keeps
 * future reminders working without opening the app first.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Reminders.reschedule(context);
        }
    }
}
