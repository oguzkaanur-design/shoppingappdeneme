package com.shoppingapp.ui

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shoppingapp.MainActivity
import com.shoppingapp.data.dao.ShoppingDao
import com.shoppingapp.data.model.ListItem
import com.shoppingapp.data.model.Product
import com.shoppingapp.data.model.PurchaseHistory
import com.shoppingapp.data.model.PurchaseHistoryItem
import com.shoppingapp.data.repository.ShoppingRepository
import com.shoppingapp.di.BackgroundEntryPoint
import com.shoppingapp.security.AppLock
import com.shoppingapp.ui.theme.ThemeStore
import dagger.hilt.android.EntryPointAccessors
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Ana ekranda satır içi hızlı fiyat: alt sayfa açılmadan fiyat yazılır ve
 * "son fiyat" — alışveriş geçmişindeki son ödenen birim fiyat, barkod
 * ekranındakiyle aynı kaynak — tek dokunuşla uygulanır.
 */
@RunWith(AndroidJUnit4::class)
class KorbInlinePriceTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var dao: ShoppingDao
    private var productId = 0L
    private var listItemId = 0L
    private var historyId = 0L

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        AppLock.clear(context)
        ThemeStore.init(context)
        ThemeStore.reset(context)

        val entryPoint = EntryPointAccessors.fromApplication(
            context,
            BackgroundEntryPoint::class.java
        )
        dao = entryPoint.shoppingDao()
        val repository: ShoppingRepository = entryPoint.shoppingRepository()

        runBlocking(Dispatchers.IO) {
            repository.seedConfig()
            repository.initDefaultData()

            val stamp = System.currentTimeMillis()
            productId = dao.insertProduct(
                Product(
                    name = "TEST Fiyat $stamp",
                    barcode = "PRICE_$stamp",
                    categoryId = 1L,
                    unit = "Adet",
                    defaultStoreId = 1L,
                    priceEuro = 0.0
                )
            )
            listItemId = dao.insertListItem(
                ListItem(
                    productId = productId,
                    storeId = 1L,
                    quantity = 1.0,
                    isPurchased = false,
                    addedAt = stamp
                )
            )
            // Son ödenen fiyat kaydı: "son fiyat" önerisi buradan okunur.
            historyId = dao.insertPurchaseHistory(
                PurchaseHistory(
                    storeId = 1L,
                    totalAmount = LAST_PRICE,
                    pfandTotal = 0.0,
                    purchaseDate = stamp
                )
            )
            dao.insertPurchaseHistoryItem(
                PurchaseHistoryItem(
                    historyId = historyId,
                    productId = productId,
                    priceEuro = LAST_PRICE,
                    quantity = 1.0
                )
            )
        }

        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()

        if (::dao.isInitialized && listItemId > 0L) {
            runBlocking(Dispatchers.IO) {
                dao.getAllListItemsOnce()
                    .filter { it.id == listItemId }
                    .forEach { dao.deleteListItem(it) }
            }
        }

        AppLock.clear(context)
    }

    @Test
    fun inlinePriceSavesTypedValueAndAppliesLastPrice() {
        val priceTag = "korb_row_price_$listItemId"

        waitForTag(ShoppingScreenTestTags.LIST)
        composeRule.onNodeWithTag(ShoppingScreenTestTags.LIST)
            .performScrollToNode(hasTestTag(priceTag))

        // 1) Son fiyat tek dokunuşla uygulanır (barkodla aynı kaynak).
        composeRule.onNodeWithTag(priceTag, useUnmergedTree = true).performClick()
        waitForTag("korb_inline_price")
        waitForTag("korb_last_price")
        composeRule.onNodeWithTag("korb_last_price", useUnmergedTree = true).performClick()
        waitForProductPrice(LAST_PRICE)
        waitUntilGone("korb_inline_price")

        // 2) Alan yeniden açılıp elle yazılan fiyat kaydedilir.
        composeRule.onNodeWithTag(priceTag, useUnmergedTree = true).performClick()
        waitForTag("korb_inline_price")
        composeRule.onNodeWithTag("korb_inline_price", useUnmergedTree = true)
            .performTextReplacement("1,99")
        composeRule.onNodeWithTag("korb_inline_price", useUnmergedTree = true)
            .performImeAction()
        waitForProductPrice(1.99)
        waitUntilGone("korb_inline_price")
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun waitUntilGone(tag: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
    }

    /** Fiyat arka planda yazıldığı için veritabanı değişene kadar bekle. */
    private fun waitForProductPrice(expected: Double) {
        composeRule.waitUntil(10_000) {
            runBlocking(Dispatchers.IO) {
                dao.getProductById(productId)?.priceEuro?.let { abs(it - expected) < 0.001 } == true
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        const val LAST_PRICE = 3.49
    }
}
