package com.shoppingapp.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Room şema geçişlerinin tek kaynağı.
 *
 * Kural: [ShoppingDatabase] sürümünü artırdığında, o adım için buraya bir [Migration] ekle ve
 * [ALL] listesine koy. Eksik bir geçiş artık veriyi sessizce silmez; uygulama açılırken
 * `IllegalStateException` ile durur, böylece hata kullanıcı verisini yok etmek yerine
 * geliştirme sırasında görünür olur.
 */
object AppMigrations {

    /** v3 yalnızca Pfand defterini ekler; mevcut alışveriş verisi korunur. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `pfand_entries` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`label` TEXT NOT NULL, " +
                    "`unitAmount` REAL NOT NULL, " +
                    "`quantity` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`isReturned` INTEGER NOT NULL)"
            )
        }
    }

    /** v4, checkout toplamının kullandığı birim fiyatı ekler. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE `products` ADD COLUMN `priceEuro` REAL NOT NULL DEFAULT 0"
            )
        }
    }

    /** v5, prospektüsten eklenen fırsat ürünleri için ayrı tablo ekler; mevcut veri korunur. */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `flyer_list_items` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`offerId` INTEGER NOT NULL, " +
                    "`storeName` TEXT NOT NULL, " +
                    "`storeColor` INTEGER NOT NULL, " +
                    "`productName` TEXT NOT NULL, " +
                    "`description` TEXT NOT NULL, " +
                    "`unitPrice` REAL NOT NULL, " +
                    "`quantity` INTEGER NOT NULL, " +
                    "`imagePath` TEXT, " +
                    "`validFromEpochMs` INTEGER NOT NULL, " +
                    "`validToEpochMs` INTEGER NOT NULL, " +
                    "`addedAt` INTEGER NOT NULL)"
            )
        }
    }

    /** v6, cebimdeki nakit/banka hareketleri için tablo ekler; mevcut veri korunur. */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `money_entries` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`account` TEXT NOT NULL, " +
                    "`amount` REAL NOT NULL, " +
                    "`note` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)"
            )
        }
    }

    /**
     * v7, sık sorgulanan kolonlara indeks ekler: barkod araması, aktif liste, kiler
     * ürünü, geçmiş satırları, Pfand durumu ve Cebim sıralaması. Veri değişmez.
     */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_products_barcode` ON `products` (`barcode`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_isPurchased` ON `list_items` (`isPurchased`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_productId` ON `list_items` (`productId`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_pantry_items_productId` ON `pantry_items` (`productId`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_history_purchaseDate` ON `purchase_history` (`purchaseDate`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_history_items_historyId` ON `purchase_history_items` (`historyId`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_history_items_productId` ON `purchase_history_items` (`productId`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_pfand_entries_isReturned` ON `pfand_entries` (`isReturned`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_money_entries_createdAt` ON `money_entries` (`createdAt`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_flyer_list_items_validToEpochMs` ON `flyer_list_items` (`validToEpochMs`)")
        }
    }

    /**
     * v8, kullanıcının seçtiği ürün avatarını saklar. Kolon boş (NULL) kalabilir:
     * o durumda simge ürün adından ve kategoriden üretilir, yani eski kayıtlar da
     * yeni tahminden yararlanır.
     */
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `products` ADD COLUMN `avatarKey` TEXT")
        }
    }

    /**
     * v9, Korb listesindeki her satıra son değişiklik zamanını ekler. Eski
     * kayıtlar eklenme zamanını taşır; böylece web ile ilk birleştirmede yeni
     * bir düzenleme gibi görünmezler.
     */
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE `list_items` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0"
            )
            database.execSQL(
                "UPDATE `list_items` SET `updatedAt` = `addedAt` WHERE `updatedAt` = 0"
            )
        }
    }

    /**
     * v10, Cebim modülünü kaldırır: yalnızca para hareketleri tablosu düşer.
     * Ürünler, liste, kiler, alışveriş geçmişi, Pfand kayıtları ve fırsat ürünleri
     * olduğu gibi kalır. Eski yedeklerdeki `moneyEntries` alanı okunur ama
     * veritabanına yazılmaz (bkz. BackupValidator).
     */
    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("DROP TABLE IF EXISTS `money_entries`")
        }
    }

    /**
     * v11, kilerde aynı ürün için tek satır garantisi verir: `productId` unique index
     * olur. Eski sürümlerde oluşmuş kopyalar silinmez; miktarları en küçük kimlikli
     * satırda toplanır, eşik ve son kullanma tarihi o satırdan korunur.
     */
    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Aynı ürünün satırlarını geçici tabloda topla; UPDATE sırasında satırlar
            // teker teker değiştiği için doğrudan alt sorgu yanlış toplam verirdi.
            database.execSQL("DROP TABLE IF EXISTS `pantry_totals`")
            database.execSQL(
                "CREATE TEMP TABLE `pantry_totals` AS " +
                    "SELECT `productId`, SUM(`currentQuantity`) AS `total` " +
                    "FROM `pantry_items` GROUP BY `productId`"
            )
            database.execSQL(
                "UPDATE `pantry_items` SET `currentQuantity` = (" +
                    "SELECT `total` FROM `pantry_totals` " +
                    "WHERE `pantry_totals`.`productId` = `pantry_items`.`productId`)"
            )
            database.execSQL(
                "DELETE FROM `pantry_items` WHERE `id` NOT IN (" +
                    "SELECT MIN(`id`) FROM `pantry_items` GROUP BY `productId`)"
            )
            database.execSQL("DROP TABLE IF EXISTS `pantry_totals`")

            database.execSQL("DROP INDEX IF EXISTS `index_pantry_items_productId`")
            database.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_pantry_items_productId` " +
                    "ON `pantry_items` (`productId`)"
            )
        }
    }

    /** `Room.databaseBuilder(...).addMigrations(*AppMigrations.ALL)` için sıralı liste. */
    val ALL: Array<Migration> = arrayOf(
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11
    )
}
