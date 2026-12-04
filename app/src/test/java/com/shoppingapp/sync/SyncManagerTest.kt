package com.shoppingapp.sync

import com.shoppingapp.data.backup.BackupChecksum
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Senkronizasyonun uçtan uca davranışı: gerçek HTTP (MockWebServer), gerçek
 * parmak izi ve gerçek dosya tabanlı metadata; yalnızca cihaz veritabanı
 * yerine bir vekil ([FakeGateway]) kullanılır.
 */
class SyncManagerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var drive: DriveBackupClient
    private lateinit var stateFile: File
    private lateinit var store: FileSyncStateStore
    private lateinit var gateway: FakeGateway
    private lateinit var manager: SyncManager

    private val account = "google:user@example.com"

    // Drive'ın döndürdüğü ve yükleme yanıtının bildirdiği zamanlar bilinçli
    // olarak farklı: normal testler parmak izi karşılaştırma yolunu kullanır.
    private val remoteModified = "2026-02-02T00:00:00.000Z"
    private val uploadedModified = "2026-01-01T00:00:00.000Z"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        drive = DriveBackupClient(OkHttpClient()).apply {
            apiBase = server.url("/drive/v3").toString().trimEnd('/')
            uploadBase = server.url("/upload/drive/v3").toString().trimEnd('/')
        }
        stateFile = File(temp.newFolder("sync"), "state.json")
        store = FileSyncStateStore(stateFile)
        gateway = FakeGateway(backup(item(id = 1, quantity = 2.0)))
        manager = SyncManager(gateway, drive, store)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // ---- Gerekli senaryolar ----

    @Test
    fun `ilk yukleme Drive bosken dosyayi olusturur`() = runBlocking {
        remoteMissing()
        uploadResponse()

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.FIRST_UPLOAD, outcome)
        assertEquals(2, server.requestCount)
        assertEquals("GET", server.takeRequest().method)
        val upload = server.takeRequest()
        assertEquals("POST", upload.method)
        assertTrue(upload.path!!.startsWith("/upload/drive/v3/files?uploadType=multipart"))
        assertEquals(BackupChecksum.of(gateway.json), store.read(account)?.localChecksum)
        assertEquals(BackupChecksum.of(gateway.json), store.read(account)?.remoteChecksum)
        assertEquals(uploadedModified, store.read(account)?.remoteModifiedTime)
    }

    @Test
    fun `uzak veri daha yeniyken indirir`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0))
        gateway.json = base
        store.write(account, baseState(BackupChecksum.of(base)))
        val remote = backup(item(id = 1, quantity = 2.0), item(id = 2, quantity = 1.0))
        remoteFound()
        remoteContent(remote)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.DOWNLOADED, outcome)
        assertEquals(remote, gateway.restored)
        assertEquals(remote, gateway.json)
        assertEquals(BackupChecksum.of(remote), store.read(account)?.localChecksum)
        assertEquals(BackupChecksum.of(remote), store.read(account)?.remoteChecksum)
        assertEquals(remoteModified, store.read(account)?.remoteModifiedTime)
        assertEquals("Yalnızca bul ve indir", 2, server.requestCount)
    }

    @Test
    fun `yerel veri degismisken yukler`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0))
        val local = backup(item(id = 1, quantity = 2.0), item(id = 2, quantity = 1.0))
        gateway.json = local
        store.write(account, baseState(BackupChecksum.of(base)))
        remoteFound()
        remoteContent(base)
        uploadResponse()

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.UPLOADED, outcome)
        assertNull("Yerel veri değişmedi, geri yükleme olmamalı", gateway.restored)
        assertEquals("GET", server.takeRequest().method)
        assertEquals("GET", server.takeRequest().method)
        val patch = server.takeRequest()
        assertEquals("PATCH", patch.method)
        assertEquals(local, patch.body.readUtf8())
        assertEquals(BackupChecksum.of(local), store.read(account)?.remoteChecksum)
    }

    @Test
    fun `iki taraf da degismediyse gereksiz aktarim yapilmaz`() = runBlocking {
        val same = backup(item(id = 1, quantity = 2.0))
        store.write(account, baseState(BackupChecksum.of(same)))
        remoteFound()
        remoteContent(same)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.UP_TO_DATE, outcome)
        assertEquals("Yalnızca bul + indir", 2, server.requestCount)
        assertNull(gateway.restored)
        assertEquals(BackupChecksum.of(same), store.read(account)?.localChecksum)
    }

    @Test
    fun `iki taraf da degistiyse cakisma bildirilir ve hicbir taraf yazilmaz`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0))
        val local = backup(item(id = 1, quantity = 5.0))
        val remote = backup(item(id = 1, quantity = 2.0), item(id = 2, quantity = 3.0))
        gateway.json = local
        store.write(account, baseState(BackupChecksum.of(base)))
        remoteFound()
        remoteContent(remote)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.CONFLICT, outcome)
        assertNull("Çakışmada yerel veri değişmemeli", gateway.restored)
        assertEquals(local, gateway.json)
        assertEquals(
            "Çakışmada taban güncellenmemeli",
            BackupChecksum.of(base),
            store.read(account)?.localChecksum
        )
        assertEquals("Yazma isteği olmamalı", 2, server.requestCount)
    }

    @Test
    fun `uygulama yeniden acildiginda taban korunur`() = runBlocking {
        val first = backup(item(id = 1, quantity = 2.0))
        gateway.json = first
        remoteMissing()
        uploadResponse()
        assertEquals(SyncOutcome.FIRST_UPLOAD, manager.syncNow("token", account).getOrThrow())

        // Yeni süreç: aynı dosyadan yeni store ve yeni SyncManager.
        val reopened = FileSyncStateStore(stateFile)
        assertEquals(store.read(account), reopened.read(account))

        // Yerel değişmedi, uzak değişti: taban korunmuşsa indirir; kopsaydı
        // "ilk senkronizasyon" sayılıp çakışma üretirdi.
        val remote = backup(item(id = 1, quantity = 2.0), item(id = 2, quantity = 1.0))
        remoteFound()
        remoteContent(remote)

        val outcome = SyncManager(gateway, drive, reopened)
            .syncNow("token", account)
            .getOrThrow()

        assertEquals(SyncOutcome.DOWNLOADED, outcome)
        assertEquals(remote, gateway.restored)
    }

    @Test
    fun `google hesabi degisince onceki hesabin tabani kullanilmaz`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0))
        store.write(account, baseState(BackupChecksum.of(base)))
        gateway.json = base // yerel değişmedi
        val remote = backup(item(id = 1, quantity = 9.0)) // eski tabana göre uzak değişmiş
        remoteFound()
        remoteContent(remote)

        // Eski hesabın tabanı okunsaydı "uzak değişti" denip indirilirdi.
        val outcome = manager.syncNow("token", "google:other@example.com").getOrThrow()

        assertEquals(SyncOutcome.CONFLICT, outcome)
        assertNull("Başka hesabın tabanıyla indirme yapılmamalı", gateway.restored)
        assertNull(store.read("google:other@example.com"))
        assertEquals(BackupChecksum.of(base), store.read(account)?.localChecksum)
    }

    // ---- Ek güvenlik ve doğruluk davranışları ----

    @Test
    fun `sadece createdAt degistiyse gereksiz yukleme yapilmaz`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0), createdAt = 100)
        gateway.json = backup(item(id = 1, quantity = 2.0), createdAt = 999_999)
        store.write(account, baseState(BackupChecksum.of(base)))
        remoteFound()
        remoteContent(base)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.UP_TO_DATE, outcome)
        assertEquals("Bul + indir; yazma yok", 2, server.requestCount)
    }

    @Test
    fun `dokunulmamis demo verisi ilk senkronizasyonda indirmeyi engellemez`() = runBlocking {
        val demo = backup(item(id = 1, quantity = 2.0))
        gateway.json = demo
        gateway.seed = BackupChecksum.of(demo)
        val remote = backup(item(id = 1, quantity = 7.0))
        remoteFound()
        remoteContent(remote)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.DOWNLOADED, outcome)
        assertEquals(remote, gateway.restored)
    }

    @Test
    fun `uzak yedek bosaldiginda yerel veri indirilip silinmez`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0))
        gateway.json = base
        store.write(account, baseState(BackupChecksum.of(base)))
        val emptied = """
            {"schemaVersion":1,"createdAt":2,
             "products":[],
             "stores":[{"id":1,"name":"Rewe","colorHex":"#E2001A","aisleOrderJson":"[]"}],
             "categories":[],"listItems":[],"pantryItems":[],"purchaseHistory":[],
             "purchaseHistoryItems":[],"pfandEntries":[],"flyerListItems":[]}
        """.trimIndent()
        remoteFound()
        remoteContent(emptied)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.CONFLICT, outcome)
        assertNull(gateway.restored)
        assertEquals(base, gateway.json)
    }

    @Test
    fun `hesap anahtari yoksa metadata yazilmaz`() = runBlocking {
        remoteMissing()
        uploadResponse()

        val outcome = manager.syncNow("token").getOrThrow()

        assertEquals(SyncOutcome.FIRST_UPLOAD, outcome)
        assertNull(store.read(account))
    }

    @Test
    fun `uzak dosya degismediyse icerik indirilmeden guncel donulur`() = runBlocking {
        val same = backup(item(id = 1, quantity = 2.0))
        store.write(account, baseState(BackupChecksum.of(same), modified = remoteModified))
        remoteFound() // aynı modifiedTime
        // İndirme denenirse bu yanıt yedek olarak yorumlanır ve sonuç değişir.
        remoteContent("""{"files":[]}""")

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.UP_TO_DATE, outcome)
        assertEquals("Yalnızca bul; indirme yok", 1, server.requestCount)
        assertNull(gateway.restored)
    }

    @Test
    fun `uzak dosya degismemisken yerel degisiklik dogrudan yuklenir`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0))
        val local = backup(item(id = 1, quantity = 2.0), item(id = 2, quantity = 1.0))
        gateway.json = local
        store.write(account, baseState(BackupChecksum.of(base), modified = remoteModified))
        remoteFound()
        uploadResponse()

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.UPLOADED, outcome)
        assertEquals("Bul + yama; indirme yok", 2, server.requestCount)
        assertEquals("GET", server.takeRequest().method)
        val patch = server.takeRequest()
        assertEquals("PATCH", patch.method)
        assertEquals(local, patch.body.readUtf8())
    }

    @Test
    fun `eski formatli yedek indirildikten sonra ikinci senkronizasyon donguye girmez`() = runBlocking {
        val local = backup(item(id = 1, quantity = 2.0))
        gateway.json = local
        // Gerçek geri yükleme eksik alanları tamamlar: yeniden dışa aktarılan
        // yerel veri, Drive'daki ham içerikten farklı bir parmak izi taşır.
        gateway.normalizeOnRestore = { raw ->
            raw.replace("\"pfandAmount\":0.0", "\"pfandAmount\":0.0,\"avatarKey\":null")
        }
        val olderRemote = backup(item(id = 1, quantity = 2.0), item(id = 2, quantity = 1.0))
        store.write(account, baseState(BackupChecksum.of(local), remote = "previous-remote"))
        remoteFound()
        remoteContent(olderRemote)

        assertEquals(SyncOutcome.DOWNLOADED, manager.syncNow("token", account).getOrThrow())
        assertEquals(1, gateway.restores)

        // Aynı uzak dosya, farklı modifiedTime: hızlı yol atlanır ve iki taban
        // karşılaştırılır. Tek taban olsaydı yedek yeniden inerdi.
        remoteFound(modified = "2026-03-03T00:00:00.000Z")
        remoteContent(olderRemote)
        val second = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.UP_TO_DATE, second)
        assertEquals("Yedek yeniden indirilmemeli", 1, gateway.restores)
    }

    @Test
    fun `cakisma kullanici secimiyle cozulur`() = runBlocking {
        val local = backup(item(id = 1, quantity = 5.0))
        gateway.json = local
        store.write(account, baseState("eski-yerel", remote = "eski-uzak"))

        remoteFound()
        uploadResponse()
        assertEquals(
            SyncOutcome.UPLOADED,
            manager.resolveConflict("token", account, ConflictChoice.KEEP_LOCAL).getOrThrow()
        )
        assertEquals(BackupChecksum.of(local), store.read(account)?.localChecksum)
        assertEquals(BackupChecksum.of(local), store.read(account)?.remoteChecksum)

        val remote = backup(item(id = 1, quantity = 9.0))
        remoteFound()
        remoteContent(remote)
        assertEquals(
            SyncOutcome.DOWNLOADED,
            manager.resolveConflict("token", account, ConflictChoice.KEEP_REMOTE).getOrThrow()
        )
        assertEquals(remote, gateway.restored)
        assertEquals(BackupChecksum.of(remote), store.read(account)?.localChecksum)
        assertEquals(BackupChecksum.of(remote), store.read(account)?.remoteChecksum)
    }

    @Test
    fun `bos yerel veri dolu Drive yedeğini kendiliginden ezmez`() = runBlocking {
        val remote = backup(item(id = 1, quantity = 2.0))
        gateway.json = """
            {"schemaVersion":1,"createdAt":2,
             "products":[],
             "stores":[{"id":1,"name":"Rewe","colorHex":"#E2001A","aisleOrderJson":"[]"}],
             "categories":[],"listItems":[],"pantryItems":[],"purchaseHistory":[],
             "purchaseHistoryItems":[],"pfandEntries":[],"flyerListItems":[]}
        """.trimIndent()
        store.write(
            account,
            baseState(local = "eski-yerel", remote = BackupChecksum.of(remote))
        )
        remoteFound()
        remoteContent(remote)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.CONFLICT, outcome)
        assertEquals("Yazma isteği olmamalı", 2, server.requestCount)
        assertEquals(BackupChecksum.of(remote), store.read(account)?.remoteChecksum)
    }

    @Test
    fun `geri yuklenemeyecek yerel veri Drive'a yazilmaz`() = runBlocking {
        gateway.json = """{"schemaVersion":1,"products":[],"stores":[],"categories":[]}"""
        remoteMissing()

        val result = manager.syncNow("token", account)

        assertTrue("Geçersiz yerel yedek yüklenmemeli", result.isFailure)
        assertEquals("Yalnızca bul isteği", 1, server.requestCount)
        assertNull(store.read(account))
    }

    @Test
    fun `baska hesabin Drive dosyasi onceki tabanla karsilastirilmaz`() = runBlocking {
        val base = backup(item(id = 1, quantity = 2.0))
        gateway.json = base
        store.write(
            account,
            baseState(BackupChecksum.of(base), fileId = "a-hesabinin-dosyasi")
        )
        val other = backup(item(id = 1, quantity = 9.0))
        remoteFound(id = "b-hesabinin-dosyasi")
        remoteContent(other)

        val outcome = manager.syncNow("token", account).getOrThrow()

        assertEquals(SyncOutcome.CONFLICT, outcome)
        assertNull("Yanlış hesabın verisi indirilmemeli", gateway.restored)
    }

    @Test
    fun `bos Drive yedegi kullanici secimiyle de yerel veriyi silmez`() = runBlocking {
        val local = backup(item(id = 1, quantity = 2.0))
        gateway.json = local
        val emptied = """
            {"schemaVersion":1,"createdAt":2,
             "products":[],
             "stores":[{"id":1,"name":"Rewe","colorHex":"#E2001A","aisleOrderJson":"[]"}],
             "categories":[],"listItems":[],"pantryItems":[],"purchaseHistory":[],
             "purchaseHistoryItems":[],"pfandEntries":[],"flyerListItems":[]}
        """.trimIndent()
        remoteFound()
        remoteContent(emptied)

        val result = manager.resolveConflict("token", account, ConflictChoice.KEEP_REMOTE)

        assertTrue("Boş yedek geri yüklenmemeli", result.isFailure)
        assertNull(gateway.restored)
        assertEquals(local, gateway.json)
    }

    @Test
    fun `bos yerel liste kullanici secimiyle de Drive yedegini ezmez`() = runBlocking {
        gateway.json = """
            {"schemaVersion":1,"createdAt":2,
             "products":[],
             "stores":[{"id":1,"name":"Rewe","colorHex":"#E2001A","aisleOrderJson":"[]"}],
             "categories":[],"listItems":[],"pantryItems":[],"purchaseHistory":[],
             "purchaseHistoryItems":[],"pfandEntries":[],"flyerListItems":[]}
        """.trimIndent()
        remoteFound()
        uploadResponse()

        val result = manager.resolveConflict("token", account, ConflictChoice.KEEP_LOCAL)

        assertTrue("Boş liste yüklenmemeli", result.isFailure)
        assertEquals("Yalnızca bul isteği", 1, server.requestCount)
    }

    // ---- Yardımcılar ----

    private fun baseState(
        local: String,
        remote: String = local,
        modified: String? = null,
        fileId: String? = "remote-1"
    ) = SyncState(
        localChecksum = local,
        remoteChecksum = remote,
        remoteModifiedTime = modified,
        remoteFileId = fileId
    )

    private fun item(id: Long, quantity: Double) =
        """{"id":$id,"productId":1,"storeId":1,"quantity":$quantity,""" +
            """"isPurchased":false,"addedAt":100,"updatedAt":100}"""

    private fun backup(
        vararg items: String,
        createdAt: Long = 1L,
        appVersion: String = "3.17"
    ) = """
        {"schemaVersion":1,"appVersion":"$appVersion","createdAt":$createdAt,
         "products":[{"id":1,"name":"Süt","barcode":"1","categoryId":2,"unit":"L","pfandAmount":0.0,"priceEuro":1.0}],
         "stores":[{"id":1,"name":"Rewe","colorHex":"#E2001A","aisleOrderJson":"[1,2]"}],
         "categories":[],
         "listItems":[${items.joinToString(",")}],
         "pantryItems":[],"purchaseHistory":[],"purchaseHistoryItems":[],"pfandEntries":[],"flyerListItems":[]}
    """.trimIndent()

    private fun remoteMissing() {
        server.enqueue(MockResponse().setBody("""{"files":[]}"""))
    }

    private fun remoteFound(id: String = "remote-1", modified: String = remoteModified) {
        server.enqueue(
            MockResponse().setBody(
                """{"files":[{"id":"$id","name":"korb-backup.json","modifiedTime":"$modified"}]}"""
            )
        )
    }

    private fun remoteContent(json: String) {
        server.enqueue(MockResponse().setBody(json))
    }

    private fun uploadResponse(modified: String = uploadedModified) {
        server.enqueue(
            MockResponse().setBody("""{"id":"remote-1","modifiedTime":"$modified"}""")
        )
    }

    private class FakeGateway(var json: String) : LocalBackupGateway {
        var restored: String? = null
        var restores = 0
        var seed: String? = null
        var normalizeOnRestore: (String) -> String = { it }

        override suspend fun exportJson(): String = json

        override suspend fun restore(json: String) {
            restored = json
            restores += 1
            this.json = normalizeOnRestore(json)
        }

        override fun seedChecksum(): String? = seed
    }
}
