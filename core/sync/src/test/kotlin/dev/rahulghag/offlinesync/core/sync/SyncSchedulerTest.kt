package dev.rahulghag.offlinesync.core.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Nothing here satisfies the network constraint, so an enqueued request stays ENQUEUED: the state it is in while
// the device is offline or the request is backing off.
@RunWith(RobolectricTestRunner::class)
class SyncSchedulerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: SyncScheduler

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        workManager = WorkManager.getInstance(context)
        scheduler = SyncScheduler(workManager)
    }

    @Test
    fun `a write joins the request already waiting`() = runTest {
        scheduler.requestSync()
        val waiting = queuedId()

        scheduler.requestSync()

        assertEquals(waiting, queuedId())
    }

    @Test
    fun `sync now replaces a waiting request so its backoff starts over`() = runTest {
        scheduler.requestSync()
        val waiting = queuedId()

        scheduler.syncNow()

        // REPLACE removes the old request outright, so one new request is all that's left under the name.
        assertNotEquals(waiting, infos().single().id)
    }

    @Test
    fun `sync now with nothing queued enqueues a request`() = runTest {
        scheduler.syncNow()

        assertEquals(WorkInfo.State.ENQUEUED, infos().single().state)
    }

    @Test
    fun `nothing is syncing while the request waits for the network`() = runTest {
        scheduler.requestSync()

        assertEquals(false, scheduler.isSyncing.first())
    }

    @Test
    fun `sync now leaves a running request alone and replaces only waiting ones`() {
        assertEquals(ExistingWorkPolicy.KEEP, SyncScheduler.syncNowPolicy(WorkInfo.State.RUNNING))
        assertEquals(ExistingWorkPolicy.REPLACE, SyncScheduler.syncNowPolicy(WorkInfo.State.ENQUEUED))
        assertEquals(ExistingWorkPolicy.KEEP, SyncScheduler.syncNowPolicy(null))
    }

    private suspend fun infos(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWorkFlow(SyncScheduler.WORK_NAME).first()

    private suspend fun queuedId(): UUID = infos().single { it.state == WorkInfo.State.ENQUEUED }.id
}
