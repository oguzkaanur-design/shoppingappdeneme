package com.shoppingapp.jarvis

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shoppingapp.R
import kotlin.math.roundToInt

/**
 * Shown over the WebView when the HUD cannot be rendered. It keeps the local
 * Korb entry points reachable instead of leaving an empty screen: one button
 * opens the native shopping list, the other retries the HUD.
 */
class JarvisFallbackView(
    context: Context,
    onShopping: () -> Unit,
    onRetry: () -> Unit,
) : ScrollView(context) {

    private fun Int.dp(): Int = (this * resources.displayMetrics.density).roundToInt()

    init {
        isFillViewport = true
        visibility = View.GONE
        setBackgroundColor(Color.parseColor("#F2EEE6"))

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24.dp(), 56.dp(), 24.dp(), 32.dp())
        }

        panel.addView(
            TextView(context).apply {
                text = context.getString(R.string.jarvis_unavailable_title)
                setTextColor(Color.parseColor("#1D2925"))
                textSize = 24f
                gravity = Gravity.CENTER_HORIZONTAL
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        panel.addView(
            TextView(context).apply {
                text = context.getString(R.string.jarvis_unavailable_body)
                setTextColor(Color.parseColor("#53625B"))
                textSize = 16f
                setLineSpacing(4.dp().toFloat(), 1f)
                gravity = Gravity.CENTER_HORIZONTAL
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 12.dp() },
        )

        panel.addView(
            Button(context).apply {
                text = context.getString(R.string.jarvis_open_shopping)
                isAllCaps = false
                textSize = 16f
                minHeight = 48.dp()
                setOnClickListener { onShopping() }
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 24.dp() },
        )

        panel.addView(
            Button(context).apply {
                text = context.getString(R.string.action_retry)
                isAllCaps = false
                textSize = 16f
                minHeight = 48.dp()
                setOnClickListener { onRetry() }
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 8.dp() },
        )

        addView(
            panel,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
    }
}
