package com.shoppingapp.text

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuantityTextTest {

    @Test
    fun englishLanguageUsesPluralResources() {
        assertTrue(isEnglishLanguage("en"))
        assertTrue(isEnglishLanguage("EN"))
    }

    @Test
    fun otherAndMissingLanguagesUseTranslatedFallbacks() {
        assertFalse(isEnglishLanguage("de"))
        assertFalse(isEnglishLanguage("tr"))
        assertFalse(isEnglishLanguage("en-US"))
        assertFalse(isEnglishLanguage(null))
    }
}
