package dev.rahulghag.offlinesync.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import java.time.Duration

/** Asks WorkManager for a sync. What triggers it (app start, connectivity, pull-to-refresh) is the caller's call. */
class SyncScheduler(private val workManager: WorkManager) {

    /**
     * KEEP, so repeated requests while one is queued or running collapse into it. A request made mid-run isn't lost:
     * [SyncEngine] keeps draining the outbox until nothing new is left.
     */
    fun requestSync() {
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, syncRequest())
    }

    companion object {
        const val WORK_NAME = "reading-list-sync"

        // WorkManager's minimum is 10 seconds. 30 keeps a flaky connection from being hit every few seconds.
        private val INITIAL_BACKOFF = Duration.ofSeconds(30)

        internal fun syncRequest(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, INITIAL_BACKOFF)
            .build()
    }
}

/**
 * Builds [SyncWorker] with its engine. Returns null for other workers so WorkManager falls back to its default
 * reflection-based factory for them.
 */
class SyncWorkerFactory(private val engine: () -> SyncEngine) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        SyncWorker::class.java.name -> SyncWorker(appContext, workerParameters, engine())
        else -> null
    }
}
