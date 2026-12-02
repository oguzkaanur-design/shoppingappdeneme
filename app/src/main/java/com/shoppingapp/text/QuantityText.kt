package com.shoppingapp.text

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** English is the only locale with verified one/other noun forms. */
internal fun isEnglishLanguage(language: String?): Boolean =
    language.equals("en", ignoreCase = true)

/** English is the only locale with verified one/other noun forms. */
fun Context.isEnglishUi(): Boolean =
    isEnglishLanguage(resources.configuration.locales[0].language)

/**
 * Uses a plural resource for English and the existing translated string for
 * every other locale, so untranslated plural categories are never guessed.
 */
fun Context.quantityText(
    @PluralsRes pluralRes: Int,
    @StringRes fallbackRes: Int,
    quantity: Int,
    vararg formatArgs: Any
): String = if (isEnglishUi()) {
    resources.getQuantityString(pluralRes, quantity, *formatArgs)
} else {
    getString(fallbackRes, *formatArgs)
}

/** For an English-only combined label that has no one-argument fallback string. */
fun Context.englishQuantityText(
    @PluralsRes pluralRes: Int,
    quantity: Int,
    vararg formatArgs: Any
): String = resources.getQuantityString(pluralRes, quantity, *formatArgs)

@Composable
fun quantityTextResource(
    @PluralsRes pluralRes: Int,
    @StringRes fallbackRes: Int,
    quantity: Int,
    vararg formatArgs: Any
): String {
    val context = LocalContext.current
    return context.quantityText(pluralRes, fallbackRes, quantity, *formatArgs)
}
