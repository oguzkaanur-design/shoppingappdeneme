package com.shoppingapp.sync

/** İki tarafın karşılaştırılmasından çıkan tek karar. */
enum class SyncPlan {
    /** Yerel veri Drive'a yazılır. */
    UPLOAD,

    /** Drive'daki veri cihaza geri yüklenir. */
    DOWNLOAD,

    /** İki taraf da aynı; hiçbir aktarım yapılmaz. */
    IN_SYNC,

    /** İki taraf da değişmiş; hiçbiri ezilmez, kullanıcıya sorulur. */
    CONFLICT
}

/**
 * Senkronizasyon kararı. Yalnızca içerik parmak izleri ve son başarılı ortak
 * senkronizasyondan kalan **iki ayrı taban** kullanılır: yerelin o günkü
 * parmak izi ve Drive dosyasının ham parmak izi.
 *
 * İki taban gerekir çünkü geri yükleme sırasında doğrulama eksik alanları
 * tamamlar: eski bir yedeğin ham içeriği ile cihaza yazıldıktan sonra yeniden
 * dışa aktarılan hali aynı parmak izine sahip olmayabilir.
 *
 * `createdAt` gibi dışa aktarma zamanları **kullanılmaz**: her yedeklemede
 * değiştikleri için "yerel her zaman daha yeni" yanılgısını üretiyorlardı.
 */
object SyncPlanner {

    data class Comparison(
        val localChecksum: String,
        val remoteChecksum: String,
        /** Son başarılı senkronizasyondaki yerel parmak izi; yoksa ilk senkronizasyon. */
        val baseLocalChecksum: String?,
        /** Aynı andaki Drive dosyasının ham parmak izi. */
        val baseRemoteChecksum: String?,
        val localHasUserData: Boolean,
        val remoteHasUserData: Boolean
    )

    fun decide(comparison: Comparison): SyncPlan {
        val local = comparison.localChecksum
        val remote = comparison.remoteChecksum

        // İçerik aynıysa taban ne olursa olsun aktarım gerekmez.
        if (local == remote) return SyncPlan.IN_SYNC

        val baseLocal = comparison.baseLocalChecksum
        val baseRemote = comparison.baseRemoteChecksum
        val plan = if (baseLocal == null || baseRemote == null) {
            // İlk senkronizasyon: iki tarafta da kullanıcı verisi varsa
            // otomatik ve yıkıcı bir seçim yapılmaz.
            when {
                !comparison.remoteHasUserData -> SyncPlan.UPLOAD
                !comparison.localHasUserData -> SyncPlan.DOWNLOAD
                else -> SyncPlan.CONFLICT
            }
        } else {
            val localChanged = local != baseLocal
            val remoteChanged = remote != baseRemote
            when {
                localChanged && !remoteChanged -> SyncPlan.UPLOAD
                !localChanged && remoteChanged -> SyncPlan.DOWNLOAD
                !localChanged && !remoteChanged -> SyncPlan.IN_SYNC
                else -> SyncPlan.CONFLICT
            }
        }

        // Drive'daki usersiz/boş bir dosya başka bir cihazda "tüm veriler
        // silindi" anlamına gelebilir. Yerelde veri varken onu indirip silmek
        // yıkıcı olur; bu durumda iki taraf da korunur.
        if (plan == SyncPlan.DOWNLOAD && comparison.localHasUserData && !comparison.remoteHasUserData) {
            return SyncPlan.CONFLICT
        }

        // Simetrik koruma: yerel veri boşaldıysa (ör. "tüm verileri sil") dolu
        // bir Drive yedeği kendiliğinden ezilmez. Yükleme ancak kullanıcı
        // "bu cihazdaki sürümü kullan" derse yapılır.
        if (plan == SyncPlan.UPLOAD && !comparison.localHasUserData && comparison.remoteHasUserData) {
            return SyncPlan.CONFLICT
        }
        return plan
    }
}
