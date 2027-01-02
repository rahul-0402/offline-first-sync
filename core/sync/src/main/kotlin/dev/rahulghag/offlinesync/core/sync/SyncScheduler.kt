package dev.rahulghag.offlinesync.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import dev.rahulghag.offlinesync.core.model.SyncTrigger
import java.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Runs [SyncTrigger] on WorkManager: one unique request, so triggers that arrive together collapse into one run. */
class SyncScheduler(private val workManager: WorkManager) : SyncTrigger {

    override val isSyncing: Flow<Boolean> = workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME)
        .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING } }
        .distinctUntilChanged()

    /**
     * KEEP, so repeated requests while one is queued or running collapse into it. A request made mid-run isn't lost:
     * [SyncEngine] keeps draining the outbox until nothing new is left.
     */
    override fun requestSync() {
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, syncRequest())
    }

    override suspend fun syncNow() {
        val state = workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME).first().firstOrNull()?.state
        workManager.enqueueUniqueWork(WORK_NAME, syncNowPolicy(state), syncRequest())
    }

    companion object {
        const val WORK_NAME = "reading-list-sync"

        // WorkManager's minimum is 10 seconds. 30 keeps a flaky connection from being hit every few seconds.
        private val INITIAL_BACKOFF = Duration.ofSeconds(30)

        internal fun syncRequest(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, INITIAL_BACKOFF)
            .build()

        /**
         * Backoff is there for a server that keeps failing. When someone is waiting, a request sitting in ENQUEUED
         * (backing off, or waiting for a network that may just have come back) is replaced so it starts without the
         * delay. A running one is left alone: cancelling it would throw away a push that is halfway through.
         *
         * The state can move between reading it and enqueueing. The worst case is a run that had just started being
         * cancelled and started again, which the engine is built to survive.
         */
        internal fun syncNowPolicy(current: WorkInfo.State?): ExistingWorkPolicy = when (current) {
            WorkInfo.State.ENQUEUED -> ExistingWorkPolicy.REPLACE
            else -> ExistingWorkPolicy.KEEP
        }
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
