package dev.rahulghag.offlinesync.core.sync

import dev.rahulghag.offlinesync.core.model.FakeSyncTrigger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForegroundSyncTriggersTest {

    private val sync = FakeSyncTrigger()
    private val online = MutableStateFlow(true)

    private fun TestScope.startTriggers() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            ForegroundSyncTriggers(sync) { online }.run()
        }
    }

    @Test
    fun `coming to the foreground syncs once`() = runTest {
        startTriggers()

        assertEquals(1, sync.syncedNow)
    }

    @Test
    fun `network coming back syncs again`() = runTest {
        online.value = false
        startTriggers()

        online.value = true

        assertEquals(2, sync.syncedNow)
    }

    @Test
    fun `losing the network does not sync`() = runTest {
        startTriggers()

        online.value = false

        assertEquals(1, sync.syncedNow)
    }

    @Test
    fun `every return of the network counts`() = runTest {
        startTriggers()

        repeat(3) {
            online.value = false
            online.value = true
        }

        assertEquals(4, sync.syncedNow)
    }

    @Test
    fun `nothing runs once the app leaves the foreground`() = runTest {
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            ForegroundSyncTriggers(sync) { online }.run()
        }
        job.cancel()

        online.value = false
        online.value = true

        assertEquals(1, sync.syncedNow)
    }
}
