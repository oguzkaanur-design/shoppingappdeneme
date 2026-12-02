package com.shoppingapp.data.catalog

import com.shoppingapp.data.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Avatar artık bir emoji değil, anahtar + kategori sözleşmesidir; görseli
 * ProductIcons çizer. Testler ürün adı → anahtar/kategori eşlemesini korur.
 */
class ProductAvatarsTest {

    @Test
    fun commonGroceriesAreDetected() {
        listOf(
            "Vollmilch 3,5% Fett", "Gouda Scheiben 400 g", "Kaşar peyniri",
            "Eier aus Freilandhaltung 10 Stück", "Vollkornbrot 500 g", "Domates 1 kg",
            "Elma", "Muz", "ja! Spaghetti 500 g", "Çikolata bitter",
            "Spülmittel 500 ml", "Toilettenpapier 10 Rollen", "Tornavida seti",
            "Batterien AA 4 Stück", "Katzenfutter 400 g"
        ).forEach { name ->
            assertNotNull("Tanınmayan ürün: $name", ProductAvatars.detect(name))
        }
    }

    @Test
    fun turkishAndGermanSpellingsShareOneAvatar() {
        assertEquals(
            ProductAvatars.detect("Süt")?.key,
            ProductAvatars.detect("Milch")?.key
        )
        assertEquals(
            ProductAvatars.detect("Yumurta")?.key,
            ProductAvatars.detect("Eier")?.key
        )
        assertEquals(
            ProductAvatars.detect("Bulaşık deterjanı")?.key,
            ProductAvatars.detect("Spülmittel")?.key
        )
        assertEquals(
            ProductAvatars.detect("ÜZÜM")?.key,
            ProductAvatars.detect("Weintrauben")?.key
        )
    }

    @Test
    fun shortWordsDoNotMatchInsideOtherWords() {
        // "ei" (yumurta) "Reiniger" içinde geçiyor diye yumurta çıkmamalı.
        val eggs = ProductAvatars.detect("Eier")?.key
        assertTrue(
            "Reiniger yumurta olarak tanınmamalı",
            ProductAvatars.detect("Reiniger Zitrone")?.key != eggs
        )
        assertTrue(
            "Eis yumurta olarak tanınmamalı",
            ProductAvatars.detect("Eis am Stiel")?.key != eggs
        )
        assertTrue(
            "Reis yumurta olarak tanınmamalı",
            ProductAvatars.detect("Reis 1 kg")?.key != eggs
        )
    }

    @Test
    fun twoWordPhrasesBeatSingleWords() {
        assertEquals(
            "Elma suyu meyve suyu olmalı",
            ProductAvatars.detect("Apfelsaft")?.key,
            ProductAvatars.detect("Elma suyu 1 l")?.key
        )
        assertEquals(
            "Maden suyu su olmalı",
            ProductAvatars.detect("Mineralwasser")?.key,
            ProductAvatars.detect("Maden suyu 6×0,5 l")?.key
        )
        assertEquals(
            "Kedi maması evcil hayvan olmalı",
            ProductAvatars.detect("Katzenfutter")?.key,
            ProductAvatars.detect("Kedi maması 2 kg")?.key
        )
    }

    @Test
    fun turkishSuffixesStillMatch() {
        assertEquals(
            ProductAvatars.detect("Ekmek")?.key,
            ProductAvatars.detect("Tam buğday ekmeği")?.key
        )
        assertEquals(
            ProductAvatars.detect("Süt")?.key,
            ProductAvatars.detect("Sütü kaynat")?.key
        )
        assertEquals(
            ProductAvatars.detect("Yumurta")?.key,
            ProductAvatars.detect("Yumurtalar 10'lu")?.key
        )
        assertEquals(
            ProductAvatars.detect("Peynir")?.key,
            ProductAvatars.detect("Peynirler")?.key
        )
    }

    @Test
    fun userChoiceIsStableAndAutoFallsBackToDetection() {
        val product = Product(
            name = "Domates",
            barcode = "CUSTOM_1",
            categoryId = 1L,
            unit = "Adet",
            avatarKey = "cheese"
        )
        assertEquals("cheese", ProductAvatars.byKey(product.avatarKey)?.key)
        assertEquals(
            ProductAvatars.detect("Domates")?.key,
            ProductAvatars.detect(product.copy(avatarKey = null).name)?.key
        )
    }

    @Test
    fun detectionAlsoFeedsTheCategory() {
        assertEquals(1L, ProductAvatars.categoryFor("Domates"))
        assertEquals(2L, ProductAvatars.categoryFor("Peynir"))
        assertEquals(3L, ProductAvatars.categoryFor("Mineralwasser"))
        // Makarna meyve-sebze değil, atıştırmalık/temel gıda sayılır.
        assertEquals(4L, ProductAvatars.categoryFor("Makarna"))
        assertEquals(5L, ProductAvatars.categoryFor("Deterjan"))
        assertNull(ProductAvatars.categoryFor("???"))
    }

    @Test
    fun everyAvatarIsSelectableAndWellFormed() {
        val keys = ProductAvatars.all.map { it.key }
        assertEquals("Avatar anahtarları benzersiz olmalı", keys.size, keys.toSet().size)
        ProductAvatars.all.forEach { avatar ->
            assertTrue("Ad boş: ${avatar.key}", avatar.name.isNotBlank())
            assertTrue("Kategori tanımsız: ${avatar.key}", avatar.categoryId in 1L..5L)
            assertTrue("Anahtar boş: ${avatar.key}", avatar.keywords.isNotEmpty())
            assertNotNull(
                "Anahtarla geri bulunamıyor: ${avatar.key}",
                ProductAvatars.byKey(avatar.key)
            )
        }
    }
}
