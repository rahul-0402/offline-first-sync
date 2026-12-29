package dev.rahulghag.offlinesync.debug

import dev.rahulghag.offlinesync.core.network.fake.FakeReadingListServer
import dev.rahulghag.offlinesync.core.network.fake.NetworkConditions
import dev.rahulghag.offlinesync.core.network.fake.NetworkProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NetworkDebugViewModelTest {

    private val server = FakeReadingListServer(NetworkProfile.HEALTHY.conditions)

    @Test
    fun `starts from what the server is doing, menu closed`() {
        assertEquals(NetworkDebugState(NetworkProfile.HEALTHY), NetworkDebugViewModel(server).state.value)
    }

    @Test
    fun `conditions set outside the menu show as no profile`() {
        server.conditions = NetworkConditions(errorRate = 0.5)

        assertNull(NetworkDebugViewModel(server).state.value.profile)
    }

    @Test
    fun `selecting a profile applies it to the server and closes the menu`() {
        val viewModel = NetworkDebugViewModel(server)
        viewModel.onIntent(NetworkDebugIntent.OpenMenu)

        viewModel.onIntent(NetworkDebugIntent.SelectProfile(NetworkProfile.OFFLINE))

        assertEquals(NetworkProfile.OFFLINE.conditions, server.conditions)
        assertEquals(NetworkDebugState(NetworkProfile.OFFLINE, isMenuOpen = false), viewModel.state.value)
    }

    @Test
    fun `dismissing leaves the server alone`() {
        val viewModel = NetworkDebugViewModel(server)
        viewModel.onIntent(NetworkDebugIntent.OpenMenu)
        assertTrue(viewModel.state.value.isMenuOpen)

        viewModel.onIntent(NetworkDebugIntent.DismissMenu)

        assertEquals(NetworkDebugState(NetworkProfile.HEALTHY), viewModel.state.value)
        assertEquals(NetworkProfile.HEALTHY.conditions, server.conditions)
    }

    @Test
    fun `a recreated view model sees the profile chosen earlier`() {
        NetworkDebugViewModel(server).onIntent(NetworkDebugIntent.SelectProfile(NetworkProfile.FLAKY))

        assertEquals(NetworkProfile.FLAKY, NetworkDebugViewModel(server).state.value.profile)
    }
}
