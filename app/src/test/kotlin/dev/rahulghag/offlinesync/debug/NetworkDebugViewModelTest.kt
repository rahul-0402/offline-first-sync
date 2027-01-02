package dev.rahulghag.offlinesync.debug

import dev.rahulghag.offlinesync.core.model.FakeSyncTrigger
import dev.rahulghag.offlinesync.core.network.fake.FakeReadingListServer
import dev.rahulghag.offlinesync.core.network.fake.NetworkConditions
import dev.rahulghag.offlinesync.core.network.fake.NetworkProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkDebugViewModelTest {

    private val server = FakeReadingListServer(NetworkProfile.HEALTHY.conditions)
    private val sync = FakeSyncTrigger()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts from what the server is doing, menu closed`() {
        assertEquals(NetworkDebugState(NetworkProfile.HEALTHY), NetworkDebugViewModel(server, sync).state.value)
    }

    @Test
    fun `conditions set outside the menu show as no profile`() {
        server.conditions = NetworkConditions(errorRate = 0.5)

        assertNull(NetworkDebugViewModel(server, sync).state.value.profile)
    }

    @Test
    fun `selecting a profile applies it to the server and closes the menu`() {
        val viewModel = NetworkDebugViewModel(server, sync)
        viewModel.onIntent(NetworkDebugIntent.OpenMenu)

        viewModel.onIntent(NetworkDebugIntent.SelectProfile(NetworkProfile.OFFLINE))

        assertEquals(NetworkProfile.OFFLINE.conditions, server.conditions)
        assertEquals(NetworkDebugState(NetworkProfile.OFFLINE, isMenuOpen = false), viewModel.state.value)
    }

    @Test
    fun `dismissing leaves the server alone`() {
        val viewModel = NetworkDebugViewModel(server, sync)
        viewModel.onIntent(NetworkDebugIntent.OpenMenu)
        assertTrue(viewModel.state.value.isMenuOpen)

        viewModel.onIntent(NetworkDebugIntent.DismissMenu)

        assertEquals(NetworkDebugState(NetworkProfile.HEALTHY), viewModel.state.value)
        assertEquals(NetworkProfile.HEALTHY.conditions, server.conditions)
    }

    @Test
    fun `a recreated view model sees the profile chosen earlier`() {
        NetworkDebugViewModel(server, sync).onIntent(NetworkDebugIntent.SelectProfile(NetworkProfile.FLAKY))

        assertEquals(NetworkProfile.FLAKY, NetworkDebugViewModel(server, sync).state.value.profile)
    }

    @Test
    fun `leaving offline syncs now, like the network coming back`() {
        server.conditions = NetworkProfile.OFFLINE.conditions

        NetworkDebugViewModel(server, sync).onIntent(NetworkDebugIntent.SelectProfile(NetworkProfile.FLAKY))

        assertEquals(1, sync.syncedNow)
    }

    @Test
    fun `switching between online profiles or going offline does not sync`() {
        val viewModel = NetworkDebugViewModel(server, sync)

        viewModel.onIntent(NetworkDebugIntent.SelectProfile(NetworkProfile.FLAKY))
        viewModel.onIntent(NetworkDebugIntent.SelectProfile(NetworkProfile.OFFLINE))

        assertEquals(0, sync.syncedNow)
    }
}
