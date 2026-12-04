package com.shoppingapp.data.dao

import androidx.room.*
import com.shoppingapp.data.model.*
import com.shoppingapp.data.pfand.PfandCashInResult
import com.shoppingapp.data.pfand.PfandPlanError
import com.shoppingapp.data.pfand.PfandPlanResult
import com.shoppingapp.data.pfand.PfandReturnPlanner
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: Product): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStore(store: Store): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: Category): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListItem(item: ListItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPantryItem(item: PantryItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseHistory(history: PurchaseHistory): Long

    @Query("SELECT * FROM products WHERE barcode = :barcode")
    suspend fun getProductByBarcode(barcode: String): Product?

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProductById(id: Long): Product?

    @Query("SELECT * FROM products WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findProductByName(name: String): Product?

    /** Kullanıcı listede avatarı değiştirdiğinde yalnız o kolon güncellenir. */
    @Query("UPDATE products SET avatarKey = :avatarKey WHERE id = :productId")
    suspend fun setProductAvatar(productId: Long, avatarKey: String?)

    @Query("SELECT * FROM products")
    fun getAllProducts(): Flow<List<Product>>

    @Query("SELECT * FROM list_items")
    fun getAllListItems(): Flow<List<ListItem>>

    @Query("SELECT * FROM list_items WHERE isPurchased = 0")
    fun getActiveListItemsFlow(): Flow<List<ListItem>>

    @Query("SELECT * FROM list_items WHERE productId = :productId AND isPurchased = 0 ORDER BY addedAt ASC LIMIT 1")
    suspend fun getActiveListItemForProduct(productId: Long): ListItem?

    @Query("SELECT * FROM stores")
    fun getAllStores(): Flow<List<Store>>

    @Query("SELECT * FROM categories")
    fun getAllCategories(): Flow<List<Category>>

    @Query("SELECT * FROM pantry_items")
    fun getPantryItems(): Flow<List<PantryItem>>

    @Query("SELECT * FROM pantry_items")
    suspend fun getPantryItemsOnce(): List<PantryItem>

    // ---- Kiler (Pantry) ----

    @Query(
        "SELECT pi.id AS id, pi.productId AS productId, p.name AS name, p.unit AS unit, " +
            "p.categoryId AS categoryId, pi.currentQuantity AS currentQuantity, " +
            "pi.minThreshold AS minThreshold, pi.expiryDate AS expiryDate, " +
            "p.defaultStoreId AS defaultStoreId, p.priceEuro AS priceEuro " +
            "FROM pantry_items pi INNER JOIN products p ON p.id = pi.productId " +
            "ORDER BY p.name COLLATE NOCASE ASC"
    )
    fun getPantryRows(): Flow<List<PantryRow>>

    @Query(
        "SELECT pi.id AS id, pi.productId AS productId, p.name AS name, p.unit AS unit, " +
            "p.categoryId AS categoryId, pi.currentQuantity AS currentQuantity, " +
            "pi.minThreshold AS minThreshold, pi.expiryDate AS expiryDate, " +
            "p.defaultStoreId AS defaultStoreId, p.priceEuro AS priceEuro " +
            "FROM pantry_items pi INNER JOIN products p ON p.id = pi.productId " +
            "ORDER BY p.name COLLATE NOCASE ASC"
    )
    suspend fun getPantryRowsOnce(): List<PantryRow>

    @Query("SELECT * FROM pantry_items WHERE productId = :productId LIMIT 1")
    suspend fun getPantryItemForProduct(productId: Long): PantryItem?

    @Delete
    suspend fun deletePantryItem(item: PantryItem)

    @Query("UPDATE pantry_items SET currentQuantity = :quantity WHERE id = :id")
    suspend fun setPantryQuantity(id: Long, quantity: Double)

    /**
     * Alışveriş tamamlanınca kilerdeki stoğu artırır. Kayıt yoksa hiçbir şey yapmaz;
     * böylece geçmişteki her ürün kendiliğinden kilere eklenmez.
     */
    @Query("UPDATE pantry_items SET currentQuantity = currentQuantity + :amount WHERE productId = :productId")
    suspend fun increasePantryQuantity(productId: Long, amount: Double)

    /**
     * Kiler satırını tek SQL ifadesiyle artırır: miktar veritabanında toplanır, yani
     * okuma ile yazma arasında başka bir işlem araya girip eski değeri ezemez.
     * Eşik yazılır; `expiryDate` null ise mevcut tarih korunur. Negatif miktar
     * stoğu azaltmaz.
     *
     * @return etkilenen satır sayısı; 0 ise ürünün kilerde kaydı yoktur.
     */
    @Query(
        "UPDATE pantry_items SET currentQuantity = currentQuantity + MAX(:quantity, 0), " +
            "minThreshold = :minThreshold, " +
            "expiryDate = COALESCE(:expiryDate, expiryDate) " +
            "WHERE productId = :productId"
    )
    suspend fun incrementPantryRow(
        productId: Long,
        quantity: Double,
        minThreshold: Double,
        expiryDate: Long?
    ): Int

    /**
     * Kilerde ürün varsa miktarı SQL'de artırır, yoksa satırı oluşturur. İki adım tek
     * transaction'dadır ve `productId` unique index'i ikinci bir satırı engeller;
     * böylece eşzamanlı çağrılar birbirinin miktarını ezmez.
     */
    @Transaction
    suspend fun addPantryQuantity(
        productId: Long,
        quantity: Double,
        minThreshold: Double,
        expiryDate: Long?
    ): Long {
        val updated = incrementPantryRow(productId, quantity, minThreshold, expiryDate)
        if (updated == 0) {
            insertPantryItem(
                PantryItem(
                    productId = productId,
                    currentQuantity = quantity.coerceAtLeast(0.0),
                    minThreshold = minThreshold,
                    expiryDate = expiryDate
                )
            )
        }
        return getPantryItemForProduct(productId)?.id ?: 0L
    }

    @Query("DELETE FROM pantry_items")
    suspend fun clearPantryItems()

    // ---- İstatistik ve hızlı ekleme ----

    @Query(
        "SELECT phi.historyId AS historyId, phi.productId AS productId, p.name AS name, " +
            "p.unit AS unit, p.categoryId AS categoryId, p.pfandAmount AS pfandAmount, " +
            "phi.priceEuro AS priceEuro, phi.quantity AS quantity, " +
            "ph.purchaseDate AS purchaseDate, ph.storeId AS storeId " +
            "FROM purchase_history_items phi " +
            "INNER JOIN purchase_history ph ON ph.id = phi.historyId " +
            "INNER JOIN products p ON p.id = phi.productId " +
            "ORDER BY ph.purchaseDate ASC, phi.id ASC"
    )
    fun getHistoryLines(): Flow<List<PurchaseHistoryLine>>

    @Query(
        "SELECT p.id AS productId, p.name AS name, p.unit AS unit, p.categoryId AS categoryId, " +
            "p.defaultStoreId AS defaultStoreId, p.priceEuro AS priceEuro, " +
            "COUNT(phi.id) AS times, MAX(ph.purchaseDate) AS lastAt " +
            "FROM purchase_history_items phi " +
            "INNER JOIN purchase_history ph ON ph.id = phi.historyId " +
            "INNER JOIN products p ON p.id = phi.productId " +
            "GROUP BY p.id ORDER BY times DESC, lastAt DESC LIMIT :limit"
    )
    fun getFrequentProducts(limit: Int): Flow<List<FrequentProductRow>>

    @Query("SELECT * FROM purchase_history ORDER BY purchaseDate DESC LIMIT 1")
    suspend fun getLastPurchaseOnce(): PurchaseHistory?

    /** Ürün için en son ödenen birim fiyat (fiyatı girilmemiş satırlar atlanır). */
    @Query(
        "SELECT phi.priceEuro AS priceEuro, ph.purchaseDate AS purchaseDate, s.name AS storeName " +
            "FROM purchase_history_items phi " +
            "INNER JOIN purchase_history ph ON ph.id = phi.historyId " +
            "LEFT JOIN stores s ON s.id = ph.storeId " +
            "WHERE phi.productId = :productId AND phi.priceEuro > 0 " +
            "ORDER BY ph.purchaseDate DESC, phi.id DESC LIMIT 1"
    )
    suspend fun getLastPriceForProduct(productId: Long): LastPriceRow?

    @Query("SELECT * FROM purchase_history_items WHERE historyId = :historyId ORDER BY id ASC")
    suspend fun getHistoryItemsOnce(historyId: Long): List<PurchaseHistoryItem>

    @Query("SELECT * FROM list_items WHERE isPurchased = 0")
    suspend fun getActiveListItemsOnce(): List<ListItem>

    @Query("SELECT * FROM list_items WHERE id = :id")
    suspend fun getListItemById(id: Long): ListItem?

    @Query("SELECT * FROM list_items")
    suspend fun getAllListItemsOnce(): List<ListItem>

    @Query("SELECT COUNT(*) FROM list_items WHERE isPurchased = 0")
    suspend fun getPendingCountOnce(): Int

    @Query(
        "SELECT p.name AS name, li.quantity AS quantity, p.unit AS unit " +
            "FROM list_items li INNER JOIN products p ON p.id = li.productId " +
            "WHERE li.isPurchased = 0 ORDER BY li.addedAt ASC LIMIT :limit"
    )
    suspend fun getPendingPreview(limit: Int): List<PendingPreviewRow>

    // ---- Yedekleme (tek seferlik okuma / toplu yazma) ----

    @Query("SELECT * FROM products")
    suspend fun getProductsOnce(): List<Product>

    @Query("SELECT * FROM stores")
    suspend fun getStoresOnce(): List<Store>

    @Query("SELECT * FROM categories")
    suspend fun getCategoriesOnce(): List<Category>

    @Query("SELECT * FROM purchase_history")
    suspend fun getPurchaseHistoryOnce(): List<PurchaseHistory>

    @Query("SELECT * FROM purchase_history_items")
    suspend fun getPurchaseHistoryItemsOnce(): List<PurchaseHistoryItem>

    @Query("SELECT * FROM pfand_entries")
    suspend fun getPfandEntriesOnce(): List<PfandEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(items: List<Product>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStores(items: List<Store>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<Category>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListItems(items: List<ListItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPantryItems(items: List<PantryItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseHistories(items: List<PurchaseHistory>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseHistoryItems(items: List<PurchaseHistoryItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPfandEntries(items: List<PfandEntry>)

    @Query("DELETE FROM stores")
    suspend fun clearStores()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("SELECT * FROM purchase_history")
    fun getPurchaseHistory(): Flow<List<PurchaseHistory>>

    @Update
    suspend fun updateListItem(item: ListItem)

    @Delete
    suspend fun deleteListItem(item: ListItem)

    @Query("DELETE FROM list_items WHERE isPurchased = 1")
    suspend fun clearPurchasedItems()

    @Query("DELETE FROM list_items")
    suspend fun clearAllListItems()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Query("DELETE FROM purchase_history_items")
    suspend fun clearPurchaseHistoryItems()

    @Query("DELETE FROM purchase_history")
    suspend fun clearPurchaseHistory()

    @Query("DELETE FROM pfand_entries")
    suspend fun clearAllPfandEntries()

    @Query("SELECT * FROM stores WHERE id = :id")
    suspend fun getStoreById(id: Long): Store?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseHistoryItem(item: PurchaseHistoryItem): Long

    @Query("UPDATE products SET priceEuro = :price WHERE id = :productId")
    suspend fun updateProductPrice(productId: Long, price: Double)

    @Query("SELECT * FROM products WHERE imageUrl IS NULL")
    suspend fun getProductsWithoutImage(): List<Product>

    // ---- Pfand ----

    @Query("SELECT * FROM pfand_entries WHERE isReturned = 0 ORDER BY createdAt DESC")
    fun getPendingPfand(): Flow<List<PfandEntry>>

    @Query("SELECT * FROM pfand_entries WHERE isReturned = 1 ORDER BY createdAt DESC")
    fun getReturnedPfand(): Flow<List<PfandEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPfandEntry(entry: PfandEntry): Long

    @Delete
    suspend fun deletePfandEntry(entry: PfandEntry)

    @Query("UPDATE pfand_entries SET quantity = :quantity WHERE id = :id")
    suspend fun updatePfandQuantity(id: Long, quantity: Int)

    @Query("UPDATE pfand_entries SET isReturned = 1 WHERE isReturned = 0")
    suspend fun markAllPfandReturned()

    @Query("DELETE FROM pfand_entries WHERE isReturned = 1")
    suspend fun clearReturnedPfand()

    // ---- Pfand ----

    @Query("SELECT * FROM pfand_entries WHERE isReturned = 0")
    suspend fun getPendingPfandOnce(): List<PfandEntry>

    @Query("SELECT * FROM pfand_entries WHERE isReturned = 1 ORDER BY createdAt DESC")
    suspend fun getReturnedPfandOnce(): List<PfandEntry>

    /**
     * Kasadan alınan tutarı iade eder: tutarla tam eşleşen adetleri bekleyen
     * kayıtlardan düşer, kalanları korur ve iade edilenleri geçmişe yazar.
     *
     * Korb yalnızca alışveriş uygulamasıdır; iade gerçek para hareketi üretmez.
     * Tek transaction olması bilinçli: adet düşümü ile iade kaydı birbirinden
     * koparsa aynı Pfand iki kez iade edilmiş görünür.
     */
    @Transaction
    suspend fun cashInPfand(amountCents: Int): PfandCashInResult {
        val pending = getPendingPfandOnce()
        return when (val planned = PfandReturnPlanner.plan(pending, amountCents)) {
            is PfandPlanResult.Error -> PfandCashInResult(error = planned.reason)
            is PfandPlanResult.Ready -> {
                val plan = planned.plan
                plan.lines.forEach { line ->
                    val entry = pending.firstOrNull { it.id == line.entryId } ?: return@forEach
                    val left = entry.quantity - line.quantity
                    if (left > 0) {
                        updatePfandQuantity(entry.id, left)
                    } else {
                        deletePfandEntry(entry)
                    }
                    // İade geçmişi, kısmi iade edilen adedi ayrı bir kayıt olarak tutar.
                    insertPfandEntry(
                        entry.copy(
                            id = 0,
                            quantity = line.quantity,
                            isReturned = true,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }
                PfandCashInResult(
                    amountCents = plan.amountCents,
                    returnedUnits = plan.returnedUnits,
                    remainingUnits = plan.remainingUnits
                )
            }
        }
    }

    /**
     * Tek bir Pfand kaydının tamamını iade alır. Web köprüsündeki "İade al"
     * düğmesi bunu kullanır; böylece tutar aynı olsa bile başka kayıtların
     * adetleri düşmez.
     */
    @Transaction
    suspend fun cashInPfandEntry(entryId: Long): PfandCashInResult {
        val entry = getPendingPfandOnce().firstOrNull { it.id == entryId }
            ?: return PfandCashInResult(error = PfandPlanError.NO_PENDING)
        if (entry.quantity <= 0) {
            return PfandCashInResult(error = PfandPlanError.NO_PENDING)
        }
        val unitCents = PfandReturnPlanner.unitCents(entry)
        if (unitCents <= 0) {
            return PfandCashInResult(error = PfandPlanError.INVALID_AMOUNT)
        }
        val amountCents = unitCents * entry.quantity
        deletePfandEntry(entry)
        insertPfandEntry(
            entry.copy(
                id = 0,
                isReturned = true,
                createdAt = System.currentTimeMillis()
            )
        )
        val remaining = getPendingPfandOnce()
        return PfandCashInResult(
            amountCents = amountCents,
            returnedUnits = entry.quantity,
            remainingUnits = remaining.sumOf { it.quantity }
        )
    }

}
