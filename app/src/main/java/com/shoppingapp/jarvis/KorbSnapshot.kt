package com.shoppingapp.jarvis

import com.shoppingapp.data.model.Category
import com.shoppingapp.data.model.ListItem
import com.shoppingapp.data.model.MoneyEntry
import com.shoppingapp.data.model.PantryRow
import com.shoppingapp.data.model.PfandEntry
import com.shoppingapp.data.model.Product
import com.shoppingapp.data.model.PurchaseHistory
import com.shoppingapp.data.model.Store
import org.json.JSONArray
import org.json.JSONObject

/**
 * The read model shared with the Jarvis web dashboard.
 *
 * Only the fields the dashboard needs are exported; the native Room tables stay
 * the source of truth. Product, store and category names are denormalized so
 * the browser does not have to mirror the relational schema.
 */
internal object KorbSnapshot {
    fun build(
        products: List<Product>,
        stores: List<Store>,
        categories: List<Category>,
        listItems: List<ListItem>,
        pantryRows: List<PantryRow>,
        pfandEntries: List<PfandEntry>,
        moneyEntries: List<MoneyEntry>,
        history: List<PurchaseHistory>,
        now: Long = System.currentTimeMillis(),
    ): String {
        val productById = products.associateBy { it.id }
        val storeById = stores.associateBy { it.id }
        val categoryById = categories.associateBy { it.id }

        fun storeName(id: Long?): String =
            id?.let { storeById[it]?.name }.orEmpty()

        fun categoryName(id: Long?): String =
            id?.let { categoryById[it]?.nameTr ?: categoryById[it]?.nameDe }.orEmpty()

        val items = JSONArray()
        listItems
            .sortedBy { it.addedAt }
            .takeLast(200)
            .forEach { item ->
                val product = productById[item.productId]
                items.put(
                    JSONObject()
                        .put("id", item.id.toString())
                        .put("name", product?.name ?: "Ürün")
                        .put("qty", item.quantity)
                        .put("done", item.isPurchased)
                        .put("unit", product?.unit ?: "Adet")
                        .put("store", storeName(item.storeId))
                        .put("category", categoryName(product?.categoryId))
                        .put("price", product?.priceEuro ?: 0.0)
                        .put("pfand", product?.pfandAmount ?: 0.0)
                        .put("addedAt", item.addedAt)
                        .put("updatedAt", item.updatedAt),
                )
            }

        val pantry = JSONArray()
        pantryRows
            .sortedBy { it.name.lowercase() }
            .take(300)
            .forEach { row ->
                pantry.put(
                    JSONObject()
                        .put("id", row.id.toString())
                        .put("name", row.name)
                        .put("qty", row.currentQuantity)
                        .put("min", row.minThreshold)
                        .put("unit", row.unit)
                        .put("expiry", row.expiryDate ?: JSONObject.NULL)
                        .put("store", storeName(row.defaultStoreId))
                        .put("category", categoryName(row.categoryId))
                        .put("price", row.priceEuro),
                )
            }

        val pfand = JSONArray()
        pfandEntries
            .sortedWith(compareBy<PfandEntry> { it.isReturned }.thenByDescending { it.createdAt })
            .take(300)
            .forEach { entry ->
                pfand.put(
                    JSONObject()
                        .put("id", entry.id.toString())
                        .put("label", entry.label)
                        .put("unitAmount", entry.unitAmount)
                        .put("qty", entry.quantity)
                        .put("createdAt", entry.createdAt)
                        .put("returned", entry.isReturned)
                        .put("total", entry.unitAmount * entry.quantity),
                )
            }

        val money = JSONArray()
        moneyEntries
            .sortedWith(compareByDescending<MoneyEntry> { it.createdAt }.thenByDescending { it.id })
            .take(300)
            .forEach { entry ->
                money.put(
                    JSONObject()
                        .put("id", entry.id.toString())
                        .put("account", entry.account)
                        .put("amount", entry.amount)
                        .put("note", entry.note)
                        .put("createdAt", entry.createdAt),
                )
            }

        val historyRows = JSONArray()
        history
            .sortedWith(compareByDescending<PurchaseHistory> { it.purchaseDate }.thenByDescending { it.id })
            .take(120)
            .forEach { entry ->
                historyRows.put(
                    JSONObject()
                        .put("id", entry.id.toString())
                        .put("date", entry.purchaseDate)
                        .put("total", entry.totalAmount)
                        .put("pfand", entry.pfandTotal)
                        .put("store", storeName(entry.storeId)),
                )
            }

        val storeRows = JSONArray()
        stores.sortedBy { it.name.lowercase() }.take(120).forEach { store ->
            storeRows.put(
                JSONObject()
                    .put("id", store.id.toString())
                    .put("name", store.name)
                    .put("color", store.colorHex),
            )
        }

        val categoryRows = JSONArray()
        categories.sortedBy { it.nameTr.lowercase() }.take(120).forEach { category ->
            categoryRows.put(
                JSONObject()
                    .put("id", category.id.toString())
                    .put("name", category.nameTr)
                    .put("nameDe", category.nameDe)
                    .put("color", category.colorHex),
            )
        }

        return JSONObject()
            .put("version", 1)
            .put("updatedAt", now)
            .put("items", items)
            .put("pantry", pantry)
            .put("pfand", pfand)
            .put("money", money)
            .put("history", historyRows)
            .put("stores", storeRows)
            .put("categories", categoryRows)
            .toString()
    }
}
