package com.shoppingapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.shoppingapp.MainActivity
import com.shoppingapp.R
import com.shoppingapp.jarvis.JarvisActivity
import com.shoppingapp.jarvis.JarvisConfig
import com.shoppingapp.notifications.NotificationHelper

/** Widget ve uygulama arasındaki küçük rota sözleşmesi. */
object QuickActionRoutes {
    const val ADD_PRODUCT = "add_product"
    const val TODAY = "home"
}

/**
 * Üç eylemli küçük ana ekran widget'ı. Widget içinde form yok: her düğme
 * uygulamanın mevcut giriş ekranını açar. Ürün kaydı doğrudan
 * [com.shoppingapp.ui.ShoppingViewModel] → [com.shoppingapp.data.repository.ShoppingRepository]
 * → Room akışına gider.
 */
class QuickActionsWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_actions)
        views.setOnClickPendingIntent(
            R.id.widget_action_product,
            korbIntent(context, QuickActionRoutes.ADD_PRODUCT, requestCode = 20)
        )
        views.setOnClickPendingIntent(
            R.id.widget_action_note,
            noteIntent(context)
        )
        views.setOnClickPendingIntent(
            R.id.widget_action_today,
            korbIntent(context, QuickActionRoutes.TODAY, requestCode = 22)
        )
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }

    private fun korbIntent(context: Context, route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationHelper.EXTRA_ROUTE, route)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Mevcut Jarvis hızlı yakalama paneli; metin kutusu uygulama içinde açılır. */
    private fun noteIntent(context: Context): PendingIntent {
        val intent = Intent(context, JarvisActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(JarvisConfig.APP_URL + "?capture=1")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            21,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
