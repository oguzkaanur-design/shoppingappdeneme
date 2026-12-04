package com.shoppingapp.sync

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Karar tablosu: `createdAt` yerine içerik parmak izleri ve son başarılı
 * senkronizasyondan kalan iki taban karşılaştırılır.
 */
class SyncPlannerTest {

    private fun decide(
        local: String = "local",
        remote: String = "remote",
        baseLocal: String? = null,
        baseRemote: String? = null,
        localHasUserData: Boolean = true,
        remoteHasUserData: Boolean = true
    ) = SyncPlanner.decide(
        SyncPlanner.Comparison(
            localChecksum = local,
            remoteChecksum = remote,
            baseLocalChecksum = baseLocal,
            baseRemoteChecksum = baseRemote,
            localHasUserData = localHasUserData,
            remoteHasUserData = remoteHasUserData
        )
    )

    @Test
    fun `ilk senkronizasyonda uzak bos ise yukler`() {
        assertEquals(SyncPlan.UPLOAD, decide(remoteHasUserData = false))
    }

    @Test
    fun `ilk senkronizasyonda yerel bos ise indirir`() {
        assertEquals(SyncPlan.DOWNLOAD, decide(localHasUserData = false))
    }

    @Test
    fun `ilk senkronizasyonda iki tarafta da veri varsa cakisma`() {
        assertEquals(SyncPlan.CONFLICT, decide())
    }

    @Test
    fun `ilk senkronizasyonda icerik ayniysa aktarim yok`() {
        assertEquals(SyncPlan.IN_SYNC, decide(local = "same", remote = "same"))
    }

    @Test
    fun `taban varken hicbir taraf degismediyse aktarim yok`() {
        assertEquals(
            SyncPlan.IN_SYNC,
            decide(local = "base", remote = "base", baseLocal = "base", baseRemote = "base")
        )
    }

    @Test
    fun `taban varken yalnizca yerel degistiyse yukler`() {
        assertEquals(
            SyncPlan.UPLOAD,
            decide(local = "new", remote = "base", baseLocal = "base", baseRemote = "base")
        )
    }

    @Test
    fun `taban varken yalnizca uzak degistiyse indirir`() {
        assertEquals(
            SyncPlan.DOWNLOAD,
            decide(local = "base", remote = "new", baseLocal = "base", baseRemote = "base")
        )
    }

    @Test
    fun `taban varken iki taraf da degistiyse cakisma`() {
        assertEquals(
            SyncPlan.CONFLICT,
            decide(local = "a", remote = "b", baseLocal = "base", baseRemote = "base")
        )
    }

    @Test
    fun `iki taraf ayni yeni icerige ulastiysa cakisma yok`() {
        assertEquals(
            SyncPlan.IN_SYNC,
            decide(local = "new", remote = "new", baseLocal = "base", baseRemote = "base")
        )
    }

    /**
     * Yerel ve uzak taban farklı olabilir: geri yükleme sırasında eksik alanlar
     * tamamlandığı için Drive'daki ham içerik ile cihazdaki hali farklı parmak
     * izleri taşır. İki taban ayrı karşılaştırılmalı.
     */
    @Test
    fun `iki taban ayri ayri karsilastirilir`() {
        assertEquals(
            SyncPlan.IN_SYNC,
            decide(
                local = "restored-local",
                remote = "raw-remote",
                baseLocal = "restored-local",
                baseRemote = "raw-remote"
            )
        )
    }

    @Test
    fun `bos yerel veri dolu uzak veriyi kendiliginden ezmez`() {
        assertEquals(
            SyncPlan.CONFLICT,
            decide(
                local = "empty-local",
                remote = "base",
                baseLocal = "base",
                baseRemote = "base",
                localHasUserData = false
            )
        )
    }

    @Test
    fun `uzak yedek bosaldiysa yerel veri indirilip ezilmez`() {
        assertEquals(
            SyncPlan.CONFLICT,
            decide(
                local = "base",
                remote = "empty",
                baseLocal = "base",
                baseRemote = "base",
                remoteHasUserData = false
            )
        )
    }

    @Test
    fun `uzak bos ve yerel de bossa indirme zararsizdir`() {
        assertEquals(
            SyncPlan.DOWNLOAD,
            decide(
                local = "base",
                remote = "empty",
                baseLocal = "base",
                baseRemote = "base",
                localHasUserData = false,
                remoteHasUserData = false
            )
        )
    }
}
