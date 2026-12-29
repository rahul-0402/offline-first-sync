package dev.rahulghag.offlinesync.debug

import androidx.lifecycle.ViewModel
import dev.rahulghag.offlinesync.core.network.fake.FakeReadingListServer
import dev.rahulghag.offlinesync.core.network.fake.NetworkProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class NetworkDebugState(
    /** Null when the server's conditions weren't set from a profile. */
    val profile: NetworkProfile?,
    val isMenuOpen: Boolean = false,
)

sealed interface NetworkDebugIntent {
    data object OpenMenu : NetworkDebugIntent
    data object DismissMenu : NetworkDebugIntent
    data class SelectProfile(val profile: NetworkProfile) : NetworkDebugIntent
}

/**
 * Switches the fake server between network profiles. The server's conditions are the source of truth, so a new
 * screen (or a recreated activity) shows whatever the server is actually doing.
 */
class NetworkDebugViewModel(private val server: FakeReadingListServer) : ViewModel() {

    private val _state = MutableStateFlow(NetworkDebugState(profile = NetworkProfile.of(server.conditions)))
    val state: StateFlow<NetworkDebugState> = _state.asStateFlow()

    fun onIntent(intent: NetworkDebugIntent) {
        when (intent) {
            NetworkDebugIntent.OpenMenu -> _state.update { it.copy(isMenuOpen = true) }

            NetworkDebugIntent.DismissMenu -> _state.update { it.copy(isMenuOpen = false) }

            is NetworkDebugIntent.SelectProfile -> {
                server.conditions = intent.profile.conditions
                _state.value = NetworkDebugState(profile = intent.profile, isMenuOpen = false)
            }
        }
    }
}
