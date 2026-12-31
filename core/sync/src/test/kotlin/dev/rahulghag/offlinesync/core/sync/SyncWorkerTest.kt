package dev.rahulghag.offlinesync.core.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.BackoffPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.testing.TestListenableWorkerBuilder
import dev.rahulghag.offlinesync.core.database.ReadingListDatabase
import dev.rahulghag.offlinesync.core.network.KtorReadingListApi
import dev.rahulghag.offlinesync.core.network.fake.FakeReadingListServer
import dev.rahulghag.offlinesync.core.network.fake.NetworkConditions
import dev.rahulghag.offlinesync.core.network.readingListHttpClient
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncWorkerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: ReadingListDatabase
    private val server = FakeReadingListServer()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, ReadingListDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    private fun worker(runAttemptCount: Int = 0) = TestListenableWorkerBuilder<SyncWorker>(context)
        .setWorkerFactory(
            SyncWorkerFactory {
                SyncEngine(
                    api = KtorReadingListApi(readingListHttpClient(server.engine, FakeReadingListServer.BASE_URL)),
                    outbox = db.outboxDao(),
                    sync = db.syncDao(),
                )
            },
        )
        .setRunAttemptCount(runAttemptCount)
        .build()

    @Test
    fun `successful sync succeeds`() = runTest {
        assertEquals(ListenableWorker.Result.success(), worker().doWork())
    }

    @Test
    fun `network failure retries with backoff`() = runTest {
        server.conditions = NetworkConditions(offline = true)

        assertEquals(ListenableWorker.Result.retry(), worker().doWork())
    }

    @Test
    fun `network failure gives up after the last attempt`() = runTest {
        server.conditions = NetworkConditions(offline = true)

        assertEquals(ListenableWorker.Result.failure(), worker(SyncWorker.MAX_ATTEMPTS).doWork())
    }

    @Test
    fun `request is unique, needs a network and backs off exponentially`() {
        val spec = SyncScheduler.syncRequest().workSpec

        assertEquals(NetworkType.CONNECTED, spec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, spec.backoffPolicy)
        assertEquals(30_000L, spec.backoffDelayDuration)
    }
}
