package com.shoppingapp.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Taban metadata'sı süreç kapansa da korunmalı ve hesaplar birbirine
 * karışmamalı; bozuk bir dosya senkronizasyonu kilitlememeli.
 */
class FileSyncStateStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun stateFile() = File(temp.root, "sync/state.json")

    private fun store() = FileSyncStateStore(stateFile())

    @Test
    fun `yazilan taban yeni bir ornekte okunur`() {
        store().write(
            "google:user@example.com",
            SyncState("yerel", "uzak", "2026-01-01T00:00:00.000Z", "dosya-1")
        )

        val reopened = store().read("google:user@example.com")

        assertEquals("yerel", reopened?.localChecksum)
        assertEquals("uzak", reopened?.remoteChecksum)
        assertEquals("2026-01-01T00:00:00.000Z", reopened?.remoteModifiedTime)
        assertEquals("dosya-1", reopened?.remoteFileId)
    }

    @Test
    fun `hesaplar birbirinin tabanini ezmez`() {
        val store = store()
        store.write("google:a@example.com", SyncState("a-local", "a-remote"))
        store.write("google:b@example.com", SyncState("b-local", "b-remote"))

        assertEquals("a-local", store.read("google:a@example.com")?.localChecksum)
        assertEquals("b-remote", store.read("google:b@example.com")?.remoteChecksum)
        assertNull(store.read("google:c@example.com"))
    }

    @Test
    fun `ayni hesap icin son taban gecerlidir`() {
        val store = store()
        store.write("google:a@example.com", SyncState("old", "old"))
        store.write("google:a@example.com", SyncState("new", "new"))

        assertEquals("new", store.read("google:a@example.com")?.localChecksum)
    }

    @Test
    fun `bozuk dosya senkronizasyonu kilitlemez`() {
        val file = stateFile()
        file.parentFile?.mkdirs()
        file.writeText("{bozuk")

        val store = FileSyncStateStore(file)
        assertNull(store.read("google:a@example.com"))

        store.write("google:a@example.com", SyncState("ok", "ok"))
        assertEquals("ok", FileSyncStateStore(file).read("google:a@example.com")?.localChecksum)
    }
}
