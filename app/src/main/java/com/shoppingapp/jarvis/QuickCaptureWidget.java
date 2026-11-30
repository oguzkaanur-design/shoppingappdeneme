package com.shoppingapp.jarvis;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

/**
 * Ana ekrandaki “Hızlı not” widget'ı. Android widget'ları metin kutusu
 * barındıramadığı için dokunuş uygulamayı ?capture=1 ile açar; hızlı yakalama
 * paneli imleç yazmaya hazır gelir.
 */
public class QuickCaptureWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        RemoteViews views = new RemoteViews(
                context.getPackageName(), com.shoppingapp.R.layout.widget_quick_capture);
        PendingIntent open = PendingIntent.getActivity(
                context,
                0,
                captureIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(com.shoppingapp.R.id.widget_quick_capture, open);
        manager.updateAppWidget(ids, views);
    }

    /** Same address the launcher shortcut uses, so both land on one panel. */
    private static Intent captureIntent(Context context) {
        Intent intent = new Intent(context, JarvisActivity.class);
        intent.setAction(Intent.ACTION_VIEW);
        intent.setData(Uri.parse(JarvisConfig.APP_URL + "?capture=1"));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return intent;
    }
}
