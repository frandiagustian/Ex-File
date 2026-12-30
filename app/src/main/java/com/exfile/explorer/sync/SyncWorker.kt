package com.exfile.explorer.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.exfile.explorer.ExFileApplication
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as ExFileApplication
        val pairId = inputData.getString(KEY_PAIR_ID)
        return if (pairId != null) {
            val res = app.syncEngine.runSync(pairId)
            if (res.isSuccess) Result.success() else Result.retry()
        } else {
            val enabledPairs = app.database.syncPairDao().getEnabled()
            var anyFailed = false
            for (pair in enabledPairs) {
                val res = app.syncEngine.runSync(pair.id)
                if (res.isFailure) anyFailed = true
            }
            if (anyFailed) Result.retry() else Result.success()
        }
    }

    companion object {
        const val KEY_PAIR_ID = "pair_id"
    }
}

object SyncScheduler {
    fun schedulePair(context: Context, pairId: String, intervalMinutes: Int, wifiOnly: Boolean, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        val workName = "sync_pair_$pairId"
        if (!enabled) {
            wm.cancelUniqueWork(workName)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            intervalMinutes.coerceAtLeast(15).toLong(),
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setInputData(Data.Builder().putString(SyncWorker.KEY_PAIR_ID, pairId).build())
            .build()

        wm.enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun triggerNow(context: Context, pairId: String) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInputData(Data.Builder().putString(SyncWorker.KEY_PAIR_ID, pairId).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("sync_now_$pairId", ExistingWorkPolicy.REPLACE, request)
    }
}
