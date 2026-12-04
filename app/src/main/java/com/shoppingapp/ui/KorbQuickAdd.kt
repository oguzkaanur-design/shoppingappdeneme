package com.shoppingapp.ui

import com.shoppingapp.data.model.Store
import java.util.Locale

/**
 * HTML prototipindeki hızlı ekleme ayrıştırıcısının Kotlin karşılığı.
 *
 * "2 patates, rossmann'dan şampuan, yarım kilo kıyma" metni tek tek satırlara
 * ayrılır; market öneki ("dm'den"), miktar ve birim tanınır, kalan kısım ürün
 * adı olur. Tanınmayan metin olduğu gibi ürün adı kabul edilir (adet 1).
 */
internal data class QuickEntry(
    val name: String,
    val storeId: Long,
    val quantity: Double,
    val unit: String
)

private val TR = Locale.forLanguageTag("tr")

private val QUICK_SPLIT = Regex("[,;\\n]+|\\s+ve\\s+", RegexOption.IGNORE_CASE)
private val STORE_PREFIX =
    Regex("^(\\p{L}+)['’](?:dan|den|tan|ten)\\s+(.+)$", RegexOption.IGNORE_CASE)
private val QTY_PREFIX = Regex(
    "^(\\d+(?:[.,]\\d+)?)\\s*(kilo|kg|gram|gr|litre|lt|ml|adet|paket|tane|şişe|kutu|demet)\\s+(.+)$",
    RegexOption.IGNORE_CASE
)
private val QTY_WORD = Regex(
    "^(yarım|çeyrek|bir)\\s+(kilo|kg|litre|lt|demet|paket|adet)\\s+(.+)$",
    RegexOption.IGNORE_CASE
)

internal fun parseQuickEntries(text: String, stores: List<Store>): List<QuickEntry> =
    text.split(QUICK_SPLIT).mapNotNull { part -> parseQuickEntry(part, stores) }

private fun parseQuickEntry(rawPart: String, stores: List<Store>): QuickEntry? {
    var part = rawPart.trim()
    if (part.isBlank()) return null
    var storeId = 0L

    STORE_PREFIX.find(part)?.let { match ->
        val store = stores.firstOrNull {
            it.name.equals(match.groupValues[1].trim(), ignoreCase = true)
        }
        if (store != null) {
            storeId = store.id
            part = match.groupValues[2].trim()
        }
    }

    var quantity = 1.0
    var unit = "Adet"

    val measured = QTY_PREFIX.find(part)
    if (measured != null) {
        quantity = measured.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 1.0
        unit = unitFor(measured.groupValues[2])
        part = measured.groupValues[3].trim()
    } else {
        QTY_WORD.find(part)?.let { spoken ->
            quantity = when (spoken.groupValues[1].lowercase(TR)) {
                "yarım" -> 0.5
                "çeyrek" -> 0.25
                else -> 1.0
            }
            unit = unitFor(spoken.groupValues[2])
            part = spoken.groupValues[3].trim()
        }
    }

    if (part.isBlank()) return null
    val name = part.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(TR) else char.toString()
    }
    return QuickEntry(
        name = name,
        storeId = storeId,
        quantity = quantity.coerceAtLeast(0.1),
        unit = unit
    )
}

private fun unitFor(raw: String): String = when (raw.lowercase(TR)) {
    "kilo", "kg" -> "kg"
    "gram", "gr" -> "g"
    "litre", "lt" -> "L"
    "ml" -> "ml"
    "demet" -> "Demet"
    "paket" -> "Paket"
    "şişe" -> "Şişe"
    "kutu" -> "Kutu"
    else -> "Adet"
}
