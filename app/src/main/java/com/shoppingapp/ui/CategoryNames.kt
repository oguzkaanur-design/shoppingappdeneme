package com.shoppingapp.ui

import com.shoppingapp.data.model.Category
import java.util.Locale

/**
 * Kategoriler iki dilli saklanır (Almanca/Türkçe). Arayüz dili Türkçe değilse
 * mağaza ürünleri ve reyon adlarıyla tutarlı olması için Almanca ad gösterilir.
 */
fun Category.displayName(locale: Locale = Locale.getDefault()): String =
    if (locale.language == "tr") {
        nameTr.ifBlank { nameDe }
    } else {
        nameDe.ifBlank { nameTr }
    }
