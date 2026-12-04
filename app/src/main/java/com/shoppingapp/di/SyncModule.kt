package com.shoppingapp.di

import android.content.Context
import com.shoppingapp.data.backup.BackupManager
import com.shoppingapp.data.local.SeedState
import com.shoppingapp.sync.BackupGateway
import com.shoppingapp.sync.FileSyncStateStore
import com.shoppingapp.sync.LocalBackupGateway
import com.shoppingapp.sync.SyncStateStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/**
 * Senkronizasyonun Android'e bağlı parçaları. Karar mantığı (parmak izi,
 * [com.shoppingapp.sync.SyncPlanner]) saf Kotlin'de kalır ve testlerde
 * gerçek veritabanı gerektirmez.
 */
@Module
@InstallIn(SingletonComponent::class)
object SyncModule {

    @Provides
    @Singleton
    fun provideSyncStateStore(@ApplicationContext context: Context): SyncStateStore =
        FileSyncStateStore(File(File(context.filesDir, "sync"), "state.json"))

    @Provides
    @Singleton
    fun provideLocalBackupGateway(
        @ApplicationContext context: Context,
        backupManager: BackupManager,
        seedState: SeedState
    ): LocalBackupGateway = BackupGateway(context, backupManager, seedState)
}
