package com.shoppingapp.sync

import com.shoppingapp.data.backup.BackupChecksum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Senkronizasyon sonucu. Arayüz bunu tek satırlık bir mesaja çevirir.
 */
enum class SyncOutcome {
    /** Yerel veri değişti; Drive'daki aynı dosya güncellendi. */
    UPLOADED,

    /** Drive'daki yedek değişti; cihaza geri yüklendi. */
    DOWNLOADED,

    /** Drive'da yedek yoktu; ilk yükleme yapıldı. */
    FIRST_UPLOAD,

    /** İki taraf da aynı; hiçbir şey aktarılmadı. */
    UP_TO_DATE,

    /** İki taraf da değişti; iki kopya da korundu, hiçbiri ezilmedi. */
    CONFLICT
}

/** Çakışmada kullanıcının açıkça seçtiği taraf. */
enum class ConflictChoice {
    KEEP_LOCAL,
    KEEP_REMOTE
}

/**
 * Cihazdaki veri ile Drive'daki yedeği **içerik parmak izi** üzerinden karşılaştırır.
 *
 * Eski akış yerel yedeğin `createdAt` alanını "veri değişikliği zamanı" sanıyordu;
 * oysa o alan her dışa aktarmada yeniden üretilir. Sonuç: yerel veri her zaman
 * daha yeni görünüyor ve Drive'daki daha güncel yedek sessizce eziliyordu.
 *
 * Yeni kural: son başarılı senkronizasyondaki iki taban ([SyncState]) ile yerel
 * ve uzak parmak izi ayrı ayrı karşılaştırılır. İki taraf da değişmişse hiçbir
 * taraf yazılmaz; [SyncOutcome.CONFLICT] döner ve seçimi kullanıcı yapar.
 */
@Singleton
class SyncManager @Inject constructor(
    private val backup: LocalBackupGateway,
    private val drive: DriveBackupClient,
    private val stateStore: SyncStateStore
) {

    /** Aynı anda iki senkronizasyon aynı tabanı okuyup birbirini ezmesin. */
    private val mutex = Mutex()

    /**
     * @param accountKey Drive dosyasının ait olduğu hesap kimliği.
     * `null` ise taban okunmaz/yazılmaz: hesap kimliği bilinmiyorsa başka bir
     * hesabın metadata'sı yanlışlıkla kullanılmaz.
     */
    suspend fun syncNow(token: String, accountKey: String? = null): Result<SyncOutcome> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching { sync(token, accountKey) }
            }
        }

    /**
     * Çakışmayı kullanıcının seçimiyle çözer. Yalnızca kullanıcı açıkça
     * istediğinde çağrılır; hiçbir taraf kendiliğinden ezilmez.
     */
    suspend fun resolveConflict(
        token: String,
        accountKey: String?,
        choice: ConflictChoice
    ): Result<SyncOutcome> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { applyChoice(token, accountKey, choice) }
        }
    }

    private suspend fun sync(token: String, accountKey: String?): SyncOutcome {
        val localJson = backup.exportJson()
        val local = BackupChecksum.snapshot(localJson)
        val localHasUserData = local.hasUserData && !isPristineSeed(local.checksum)

        val remoteFile = drive.find(token)
        val stored = storedState(accountKey, remoteFile?.id)

        if (remoteFile == null) {
            upload(token, localJson, existingId = null, accountKey = accountKey, checksum = local.checksum)
            return if (stored == null) SyncOutcome.FIRST_UPLOAD else SyncOutcome.UPLOADED
        }

        // Hızlı yol: Drive dosyası son başarılı senkronizasyondan beri hiç
        // değişmediyse içeriği indirmeye gerek yok. modifiedTime burada yalnızca
        // **indirmeyi atlamak** için kullanılır; kazanan tarafı yine içerik
        // parmak izi belirler.
        val remoteUntouched = stored != null &&
            remoteFile.modifiedTime != null &&
            remoteFile.modifiedTime == stored.remoteModifiedTime
        if (remoteUntouched) {
            if (stored?.localChecksum == local.checksum) return SyncOutcome.UP_TO_DATE
            upload(token, localJson, remoteFile.id, accountKey, local.checksum)
            return SyncOutcome.UPLOADED
        }

        val remoteJson = drive.download(token, remoteFile.id)
        val remote = BackupChecksum.snapshot(remoteJson)

        val plan = SyncPlanner.decide(
            SyncPlanner.Comparison(
                localChecksum = local.checksum,
                remoteChecksum = remote.checksum,
                baseLocalChecksum = stored?.localChecksum,
                baseRemoteChecksum = stored?.remoteChecksum,
                localHasUserData = localHasUserData,
                remoteHasUserData = remote.hasUserData
            )
        )

        return when (plan) {
            SyncPlan.UPLOAD -> {
                upload(token, localJson, remoteFile.id, accountKey, local.checksum)
                SyncOutcome.UPLOADED
            }

            SyncPlan.DOWNLOAD -> {
                restore(remoteJson, remoteFile, remote.checksum, accountKey)
                SyncOutcome.DOWNLOADED
            }

            SyncPlan.IN_SYNC -> {
                remember(
                    accountKey,
                    localChecksum = local.checksum,
                    remoteChecksum = remote.checksum,
                    remoteModifiedTime = remoteFile.modifiedTime,
                    remoteFileId = remoteFile.id
                )
                SyncOutcome.UP_TO_DATE
            }

            SyncPlan.CONFLICT -> SyncOutcome.CONFLICT
        }
    }

    private suspend fun applyChoice(
        token: String,
        accountKey: String?,
        choice: ConflictChoice
    ): SyncOutcome {
        val remoteFile = drive.find(token)
        return when (choice) {
            ConflictChoice.KEEP_LOCAL -> {
                val localJson = backup.exportJson()
                val local = BackupChecksum.snapshot(localJson)
                // Boş bir liste, dolu bir Drive yedeğinin üzerine yazılmaz; bu
                // seçim "tüm verileri sil" sonrası kazara yapılabilir.
                require(local.hasUserData && !isPristineSeed(local.checksum)) {
                    "Bu cihazdaki liste boş görünüyor. Drive'daki yedeğin üzerine " +
                        "yazmamak için yükleme yapılmadı."
                }
                // Yükleme sonrası Drive'ın içeriği yerelin aynısıdır.
                upload(token, localJson, remoteFile?.id, accountKey, local.checksum)
                SyncOutcome.UPLOADED
            }

            ConflictChoice.KEEP_REMOTE -> {
                val file = remoteFile ?: error("Drive'da geri yüklenecek yedek yok.")
                val remoteJson = drive.download(token, file.id)
                val remote = BackupChecksum.snapshot(remoteJson)
                val local = BackupChecksum.snapshot(backup.exportJson())
                // Boş bir Drive yedeği, cihazdaki dolu listeyi silmemeli.
                require(remote.hasUserData || !(local.hasUserData && !isPristineSeed(local.checksum))) {
                    "Drive'daki yedek boş görünüyor. Bu cihazdaki verilerin üzerine " +
                        "yazmamak için geri yükleme yapılmadı."
                }
                restore(remoteJson, file, remote.checksum, accountKey)
                SyncOutcome.DOWNLOADED
            }
        }
    }

    /**
     * Tabanı döndürür; Drive dosyası değiştiyse (başka hesap veya yeni dosya)
     * eski taban **kullanılmaz**. Böylece bir hesabın parmak izi başka bir
     * hesabın Drive içeriğiyle karşılaştırılmaz.
     */
    private fun storedState(accountKey: String?, remoteFileId: String?): SyncState? {
        if (accountKey == null) return null
        val state = stateStore.read(accountKey) ?: return null
        if (remoteFileId == null || state.remoteFileId == null) return state
        return state.takeIf { it.remoteFileId == remoteFileId }
    }

    private suspend fun upload(
        token: String,
        json: String,
        existingId: String?,
        accountKey: String?,
        checksum: String
    ) {
        // Uygulamanın geri yükleyemeyeceği bir yedek Drive'a yazılmamalı.
        require(BackupChecksum.isRestorable(json)) {
            "Yerel veri eksik: market ve kategori bilgisi olmadan yedek oluşturulamaz. " +
                "Uygulamayı yeniden açıp tekrar dene."
        }
        val uploaded = drive.upload(token, json, existingId)
        remember(accountKey, checksum, checksum, uploaded.modifiedTime, uploaded.id)
    }

    private suspend fun restore(
        json: String,
        file: DriveBackupFile,
        remoteChecksum: String,
        accountKey: String?
    ) {
        backup.restore(json)
        // Geri yükleme eksik alanları tamamlar; tabanı gerçekten yazılan yerel
        // veriden hesapla, ham uzaktan değil.
        val restored = runCatching { BackupChecksum.of(backup.exportJson()) }
            .getOrDefault(remoteChecksum)
        remember(accountKey, restored, remoteChecksum, file.modifiedTime, file.id)
    }

    /**
     * Bu cihazdaki veri kullanıcıya mı ait? Yeni kurulumdaki demo liste hiç
     * dokunulmadıysa kullanıcı verisi sayılmaz; böylece yeni telefonda Drive
     * yedeği çakışma üretmeden indirilebilir.
     */
    private fun isPristineSeed(checksum: String): Boolean {
        val seed = backup.seedChecksum() ?: return false
        return checksum == seed
    }

    private fun remember(
        accountKey: String?,
        localChecksum: String,
        remoteChecksum: String,
        remoteModifiedTime: String?,
        remoteFileId: String?
    ) {
        if (accountKey == null) return
        stateStore.write(
            accountKey,
            SyncState(
                localChecksum = localChecksum,
                remoteChecksum = remoteChecksum,
                remoteModifiedTime = remoteModifiedTime,
                remoteFileId = remoteFileId
            )
        )
    }
}
