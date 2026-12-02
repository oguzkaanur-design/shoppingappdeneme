package com.shoppingapp.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class EnglishPluralResourcesTest {

    @Test
    fun englishPluralsDefineSingularAndPluralForms() {
        for (locale in listOf("values-en", "values-en-rGB")) {
            val file = resourceFile(locale)
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val plurals = document.getElementsByTagName("plurals")
            assertEquals("$locale plural count", 43, plurals.length)
            val byName = mutableMapOf<String, Map<String, String>>()

            for (index in 0 until plurals.length) {
                val plural = plurals.item(index) as Element
                val name = plural.getAttribute("name")
                val items = plural.getElementsByTagName("item")
                val quantities = (0 until items.length).associate { itemIndex ->
                    val item = items.item(itemIndex) as Element
                    item.getAttribute("quantity") to item.textContent
                }

                assertNotNull("$locale/$name is missing its one form", quantities["one"])
                assertNotNull("$locale/$name is missing its other form", quantities["other"])
                assertFalse(
                    "$locale/$name has a plural noun in its one form",
                    quantities.getValue("one").contains(" items"),
                )
                byName[name] = quantities
            }

            val expectedForms = mapOf(
                "p_x_urun_plural" to ("%1\$d item" to "%1\$d items"),
                "stats_purchase_count_plural" to ("%1\$d purchase recorded" to "%1\$d purchases recorded"),
                "lock_locked_out_plural" to ("Try again in %1\$d second" to "Try again in %1\$d seconds"),
                "stats_last_weeks_plural" to ("Last %1\$d week" to "Last %1\$d weeks"),
                "stats_last_months_plural" to ("Last %1\$d month" to "Last %1\$d months"),
                "share_import_found_plural" to ("%1\$d product found" to "%1\$d products found"),
                "pfand_return_done_plural" to (
                    "Returned %1\$s · %2\$d item added to Cash" to
                        "Returned %1\$s · %2\$d items added to Cash"
                    ),
            )
            for ((name, expected) in expectedForms) {
                val forms = byName.getValue(name)
                assertEquals("$locale/$name one form", expected.first, forms["one"])
                assertEquals("$locale/$name other form", expected.second, forms["other"])
            }
        }
    }

    private fun resourceFile(locale: String): File {
        var directory = File(".").absoluteFile
        while (true) {
            val candidate = File(directory, "app/src/main/res/$locale/strings.xml")
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: error("cannot find $locale/strings.xml")
        }
    }
}
