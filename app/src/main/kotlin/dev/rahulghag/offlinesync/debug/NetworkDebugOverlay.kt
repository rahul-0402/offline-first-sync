package dev.rahulghag.offlinesync.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rahulghag.designsystem.components.DsFilterChip
import dev.rahulghag.designsystem.components.DsModalBottomSheet
import dev.rahulghag.designsystem.theme.AppTheme
import dev.rahulghag.offlinesync.R
import dev.rahulghag.offlinesync.core.network.fake.NetworkProfile

/**
 * A chip in the bottom corner that names the fake server's current network and opens a sheet to change it. It sits
 * over the app rather than in a screen's top bar so the feature modules never learn the network exists.
 */
@Composable
fun NetworkDebugOverlay(viewModel: NetworkDebugViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NetworkDebugOverlay(state = state, onIntent = viewModel::onIntent, modifier = modifier)
}

@Composable
fun NetworkDebugOverlay(
    state: NetworkDebugState,
    onIntent: (NetworkDebugIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AppTheme.spacing
    Box(modifier.fillMaxSize()) {
        DsFilterChip(
            label = stringResource(R.string.debug_network_chip, profileLabel(state.profile)),
            // Highlighted whenever the network is anything but healthy, so a degraded demo is obvious on screen.
            selected = state.profile != NetworkProfile.HEALTHY,
            onSelectedChange = { onIntent(NetworkDebugIntent.OpenMenu) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(spacing.lg),
        )
    }
    DsModalBottomSheet(
        visible = state.isMenuOpen,
        onDismissRequest = { onIntent(NetworkDebugIntent.DismissMenu) },
        title = stringResource(R.string.debug_network_title),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            NetworkProfile.entries.forEach { profile ->
                DsFilterChip(
                    label = profileLabel(profile),
                    selected = profile == state.profile,
                    onSelectedChange = { onIntent(NetworkDebugIntent.SelectProfile(profile)) },
                )
            }
        }
        Text(
            text = stringResource(R.string.debug_network_explainer),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.lg, bottom = spacing.xl),
        )
    }
}

@Composable
private fun profileLabel(profile: NetworkProfile?): String = stringResource(
    when (profile) {
        NetworkProfile.HEALTHY -> R.string.debug_network_healthy
        NetworkProfile.FLAKY -> R.string.debug_network_flaky
        NetworkProfile.OFFLINE -> R.string.debug_network_offline
        null -> R.string.debug_network_custom
    },
)
