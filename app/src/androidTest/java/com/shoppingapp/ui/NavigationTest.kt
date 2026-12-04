package com.shoppingapp.ui

import android.content.Context
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shoppingapp.MainActivity
import com.shoppingapp.security.AppLock
import com.shoppingapp.ui.theme.ThemeStore
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Yeni alt gezinme sözleşmesi: dört sekme (Liste, Kiler, Prospekt, Fırsatlar),
 * Cebim sekmesi yok; Pfand alışveriş ekranından, rapor istatistiklerden açılır.
 * Testler etiketlerle çalışır; cihaz dili ne olursa olsun kararlıdır.
 */
@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        AppLock.clear(context)
        ThemeStore.init(context)
        ThemeStore.reset(context)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForTag("nav_home")
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun fourTabsExistAndMoneyTabIsGone() {
        listOf("nav_home", "nav_pantry", "nav_offers", "nav_flyerList").forEach { tag ->
            waitForTag(tag)
            composeRule.onNodeWithTag(tag, useUnmergedTree = true)
                .performClick()
                .assertIsSelected()
        }
        // Cebim/money rotası tamamen kaldırıldı.
        composeRule.onNodeWithTag("nav_money", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun pfandOpensFromTheShoppingMenuWithoutItsOwnTab() {
        composeRule.onNodeWithTag("shopping_overflow", useUnmergedTree = true).performClick()
        waitForTag("shopping_menu_pfand")
        composeRule.onNodeWithTag("shopping_menu_pfand", useUnmergedTree = true).performClick()

        waitForTag("pfand_screen")
        // Pfand'a menüden gidilir; alt gezinmede kendi sekmesi yoktur.
        assertFalse(
            "Pfand alt sekmelerde olmamalı",
            composeRule.onAllNodes(hasTestTag("nav_pfand"), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun reportOpensFromStats() {
        // Ana ekranda istatistikler ⋯ menüsünden açılır.
        composeRule.onNodeWithTag("shopping_overflow", useUnmergedTree = true).performClick()
        waitForTag("shopping_menu_stats")
        composeRule.onNodeWithTag("shopping_menu_stats", useUnmergedTree = true).performClick()
        waitForTag("stats_report")
        composeRule.onNodeWithTag("stats_report", useUnmergedTree = true).performClick()
        waitForTag("report_screen")
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodes(hasTestTag(tag), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }
}
