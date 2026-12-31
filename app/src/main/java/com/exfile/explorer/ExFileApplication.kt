package com.exfile.explorer

import android.app.Application
import com.exfile.explorer.data.db.ExFileDatabase
import com.exfile.explorer.data.provider.LocalFileProvider
import com.exfile.explorer.data.repository.LibraryRepository
import com.exfile.explorer.sync.SyncEngine
import com.exfile.explorer.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ExFileApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { ExFileDatabase.getInstance(this) }
    val localProvider by lazy { LocalFileProvider(this, database.recycleBinDao()) }
    val libraryRepository by lazy { LibraryRepository(this, localProvider) }
    val syncEngine by lazy { SyncEngine(database) }

    override fun onCreate() {
        super.onCreate()
        com.exfile.explorer.network.ExFilePing.start(this, appScope)
        appScope.launch {
            database.syncPairDao().getEnabled().forEach { pair ->
                SyncScheduler.schedulePair(
                    context = this@ExFileApplication,
                    pairId = pair.id,
                    intervalMinutes = pair.intervalMinutes,
                    wifiOnly = pair.wifiOnly,
                    enabled = pair.enabled
                )
            }
        }
    }
}
