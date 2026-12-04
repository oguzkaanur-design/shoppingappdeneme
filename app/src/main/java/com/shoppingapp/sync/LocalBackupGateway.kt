package com.shoppingapp.sync

import android.content.Context
import com.shoppingapp.data.backup.BackupFile
import com.shoppingapp.data.backup.BackupManager
import com.shoppingapp.data.local.SeedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Senkronizasyonun cihaz tarafı. [SyncManager] böylece Android'e bağlı olmadan
 * (gerçek veritabanı ve dosya sistemi olmadan) test edilebilir.
 */
interface LocalBackupGateway {
    suspend fun exportJson(): String

    /** Drive'dan inen JSON'u doğrulayıp cihaza yazar; hata durumunda veri silinmez. */
    suspend fun restore(json: String)

    /**
     * İlk kurulumda eklenen demo verisinin parmak izi. Buna eşit yerel veri
     * "kullanıcı verisi" sayılmaz; yeni telefonda Drive yedeği çakışma
     * üretmeden indirilebilir.
     */
    fun seedChecksum(): String?
}

/** Üretim uygulaması: [BackupManager] ve cihazdaki demo işareti. */
class BackupGateway(
    private val context: Context,
    private val backupManager: BackupManager,
    private val seedState: SeedState
) : LocalBackupGateway {

    override suspend fun exportJson(): String = backupManager.exportJson()

    override suspend fun restore(json: String) {
        withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "drive-restore-${System.currentTimeMillis()}.json")
            try {
                file.writeText(json)
                backupManager.restoreLocal(
                    BackupFile(
                        path = file.absolutePath,
                        name = DriveBackupClient.FILE_NAME,
                        createdAt = System.currentTimeMillis(),
                        sizeBytes = file.length(),
                        isAuto = false
                    )
                ).getOrThrow()
            } finally {
                file.delete()
            }
        }
    }

    override fun seedChecksum(): String? = seedState.seededChecksum
}
