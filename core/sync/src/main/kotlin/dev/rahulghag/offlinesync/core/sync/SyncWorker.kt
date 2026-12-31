package dev.rahulghag.offlinesync.core.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Runs one [SyncEngine.sync] and turns the outcome into a WorkManager result. */
class SyncWorker(context: Context, params: WorkerParameters, private val engine: SyncEngine) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = when (engine.sync()) {
        is SyncResult.Synced -> Result.success()

        // Backoff doubles from SyncScheduler's initial delay up to WorkManager's 5 hour cap. After that many tries the
        // problem isn't transient; the next trigger starts a fresh request.
        is SyncResult.RetryLater -> if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()

        is SyncResult.Failed -> Result.failure()
    }

    internal companion object {
        const val MAX_ATTEMPTS = 10
    }
}
