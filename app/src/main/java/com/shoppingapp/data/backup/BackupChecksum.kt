package com.shoppingapp.data.backup

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.math.BigDecimal
import java.security.MessageDigest

/** SHA-256, küçük harfli hex. Senkronizasyon parmak izleri ve metadata anahtarları için. */
internal fun sha256Hex(value: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
}

/**
 * Yedeğin **içeriğinin** parmak izi.
 *
 * `createdAt`, `appVersion` ve `schemaVersion` dışa aktarma anında üretilen
 * metadata'dır: veri hiç değişmese de her yedekte farklıdır. Bu yüzden parmak
 * izine girmezler; yalnızca gerçek kullanıcı verisi ([BackupValidator.tables])
 * hesaba katılır.
 *
 * Sonuç aynı veri için her zaman aynıdır: tablo satırları `id`ye göre sıralanır,
 * nesne anahtarları alfabetik yazılır ve sayılar kanonik biçime çevrilir
 * (`1`, `1.0` ve `1.00` aynı sayılır). Böylece SQLite'ın döndürdüğü satır sırası
 * veya JSON alan sırası değişince yedek "değişmiş" görünmez.
 */
object BackupChecksum {

    /** Tek geçişte parmak izi ve "kullanıcı verisi var mı" bilgisi. */
    data class Snapshot(val checksum: String, val hasUserData: Boolean)

    /** Kullanıcı içeriği değil, her kurulumda aynı olan yapılandırma tabloları. */
    private val configTables = setOf("stores", "categories")

    /**
     * Yedeğin veri parmak izi (SHA-256, hex).
     * @throws IllegalArgumentException JSON okunamıyorsa; çağıran senkronizasyonu
     * güvenli biçimde durdurmalıdır (hiçbir taraf yazılmaz).
     */
    fun of(json: String): String = snapshot(json).checksum

    /**
     * Yedekte kullanıcının oluşturduğu veri var mı? Market/kategori gibi
     * yapılandırma tabloları sayılmaz.
     */
    fun hasUserData(json: String): Boolean = hasUserData(parse(json))

    /**
     * Yedek, geri yükleme doğrulamasından geçiyor mu? Boş veya bozuk bir yerel
     * veri Drive'a yazılırsa uygulama onu bir daha geri yükleyemez; bu yüzden
     * yükleme öncesi bu kontrol yapılır.
     */
    fun isRestorable(json: String): Boolean =
        runCatching { BackupValidator.normalize(json) }.isSuccess

    fun snapshot(json: String): Snapshot {
        val root = parse(json)
        val canonical = StringBuilder(2_048)
        BackupValidator.tables.forEach { table ->
            canonical.append(table).append('=')
            appendValue(canonical, root.get(table))
            canonical.append('\n')
        }
        return Snapshot(
            checksum = sha256Hex(canonical.toString()),
            hasUserData = hasUserData(root)
        )
    }

    private fun hasUserData(root: JsonObject): Boolean =
        BackupValidator.tables.any { table ->
            if (table in configTables) return@any false
            val rows = root.get(table) as? JsonArray ?: return@any false
            rows.size() > 0
        }

    // ---- Kanonik JSON ----

    private fun appendValue(out: StringBuilder, element: JsonElement?) {
        when {
            element == null || element.isJsonNull -> out.append("null")
            element.isJsonObject -> appendObject(out, element.asJsonObject)
            element.isJsonArray -> appendArray(out, element.asJsonArray)
            else -> appendPrimitive(out, element.asJsonPrimitive)
        }
    }

    private fun appendObject(out: StringBuilder, value: JsonObject) {
        out.append('{')
        value.entrySet().sortedBy { it.key }.forEachIndexed { index, entry ->
            if (index > 0) out.append(',')
            out.append(JsonPrimitive(entry.key)).append(':')
            appendValue(out, entry.value)
        }
        out.append('}')
    }

    private fun appendArray(out: StringBuilder, value: JsonArray) {
        val rows = value.toList()
        // Satır sırası verinin parçası değildir; kimliği olan tablolar sıralanır.
        val ordered = if (rows.all(::hasId)) {
            rows.sortedBy { it.asJsonObject.get("id").asLong }
        } else {
            rows
        }
        out.append('[')
        ordered.forEachIndexed { index, row ->
            if (index > 0) out.append(',')
            appendValue(out, row)
        }
        out.append(']')
    }

    private fun hasId(element: JsonElement): Boolean {
        val id = (element as? JsonObject)?.get("id") as? JsonPrimitive ?: return false
        return id.isNumber
    }

    private fun appendPrimitive(out: StringBuilder, value: JsonPrimitive) {
        when {
            value.isNumber -> out.append(canonicalNumber(value.asString))
            value.isBoolean -> out.append(value.asBoolean)
            else -> out.append(JsonPrimitive(value.asString))
        }
    }

    private fun canonicalNumber(raw: String): String =
        runCatching { BigDecimal(raw).stripTrailingZeros().toPlainString() }.getOrDefault(raw)

    private fun parse(json: String): JsonObject {
        require(json.isNotBlank()) { "Yedek boş." }
        val parsed = runCatching { JsonParser.parseString(json) }.getOrElse { error ->
            throw IllegalArgumentException("Yedek geçerli bir JSON değil.", error)
        }
        require(parsed.isJsonObject) { "Yedek bir Korb yedeği değil." }
        return parsed.asJsonObject
    }
}
