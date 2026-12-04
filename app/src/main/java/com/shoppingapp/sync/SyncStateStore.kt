package com.shoppingapp.sync

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.shoppingapp.data.backup.sha256Hex
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Son başarılı ortak senkronizasyonun iki tabanı. Bir sonraki karşılaştırma
 * yereli [localChecksum] ile, Drive dosyasını da [remoteChecksum] ile kıyaslar;
 * böylece "değişti mi?" sorusu dışa aktarma zamanına değil, gerçek içeriğe göre
 * yanıtlanır.
 *
 * İki taban ayrı tutulur: geri yükleme sırasında doğrulama eksik alanları
 * tamamladığı için Drive'daki ham içerik ile cihaza yazılan hali farklı parmak
 * izlerine sahip olabilir. Tek bir taban, indirilen eski bir yedeğin her
 * senkronizasyonda yeniden inmesine veya kalıcı çakışmaya yol açardı.
 */
data class SyncState(
    val localChecksum: String,
    val remoteChecksum: String,
    /**
     * Drive'ın bildirdiği son değişiklik zamanı. Yalnızca **gereksiz indirmeyi
     * atlamak** için kullanılır; hangi tarafın kazanacağına karar vermez.
     */
    val remoteModifiedTime: String? = null,
    /**
     * Tabanın ait olduğu Drive dosyası. Dosya kimliği hesap başına farklıdır;
     * yetkilendirme farklı bir Google hesabıyla yapıldıysa eski taban yok sayılır.
     */
    val remoteFileId: String? = null
)

/**
 * Hesap başına senkronizasyon tabanı. Anahtar Google hesabının kimliğidir:
 * hesap değişince önceki hesabın tabanı **okunmaz**, böylece yeni hesabın Drive
 * dosyası eski bir parmak iziyle karşılaştırılmaz.
 */
interface SyncStateStore {
    fun read(accountKey: String): SyncState?
    fun write(accountKey: String, state: SyncState)
}

/**
 * Tabanı `filesDir/sync/state.json` içinde tutar. Uygulama kapanıp açılsa da
 * kalır ve yedek JSON'una girmez (yedek yalnızca kullanıcı tablolarını taşır).
 *
 * Yazma atomiktir: önce geçici dosya, sonra yerine taşıma. Bozuk/eski bir dosya
 * senkronizasyonu kilitlemez; okunamazsa "taban yok" sayılır ve ilk senkronizasyon
 * kuralları uygulanır (yani yine hiçbir taraf sessizce ezilmez).
 */
class FileSyncStateStore(private val file: File) : SyncStateStore {

    private val gson = Gson()
    private val lock = Any()

    override fun read(accountKey: String): SyncState? = synchronized(lock) {
        val entry = readAll().get(keyOf(accountKey)) as? JsonObject ?: return null
        val local = entry.string("localChecksum") ?: return null
        val remote = entry.string("remoteChecksum") ?: return null
        val modified = entry.string("remoteModifiedTime")
        val fileId = entry.string("remoteFileId")
        SyncState(
            localChecksum = local,
            remoteChecksum = remote,
            remoteModifiedTime = modified,
            remoteFileId = fileId
        )
    }

    override fun write(accountKey: String, state: SyncState) = synchronized(lock) {
        val all = readAll()
        all.add(
            keyOf(accountKey),
            JsonObject().apply {
                addProperty("localChecksum", state.localChecksum)
                addProperty("remoteChecksum", state.remoteChecksum)
                addProperty("remoteModifiedTime", state.remoteModifiedTime)
                addProperty("remoteFileId", state.remoteFileId)
            }
        )
        persist(all)
        Unit
    }

    private fun JsonObject.string(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

    private fun readAll(): JsonObject {
        if (!file.isFile) return JsonObject()
        return runCatching {
            val parsed = JsonParser.parseString(file.readText())
            parsed.takeIf { it.isJsonObject }?.asJsonObject
        }.getOrNull() ?: JsonObject()
    }

    private fun persist(all: JsonObject) {
        val json = gson.toJson(all)
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val temp = File(parent, "${file.name}.tmp")
        temp.writeText(json)
        val moved = runCatching {
            Files.move(
                temp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        }.isSuccess || runCatching {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.isSuccess
        if (!moved) {
            // Son çare: doğrudan yaz. Çökme riski yalnızca bu dalda vardır.
            file.writeText(json)
            temp.delete()
        }
    }

    /** Hesap kimliği dosya anahtarı olarak kullanılmaz; sabit uzunlukta özet tutulur. */
    private fun keyOf(accountKey: String): String =
        "account_" + sha256Hex(accountKey.trim().lowercase())
}
