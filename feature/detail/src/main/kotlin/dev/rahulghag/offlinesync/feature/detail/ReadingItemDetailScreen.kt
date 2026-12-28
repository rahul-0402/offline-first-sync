package dev.rahulghag.offlinesync.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rahulghag.designsystem.components.ButtonVariant
import dev.rahulghag.designsystem.components.DsBackButton
import dev.rahulghag.designsystem.components.DsButton
import dev.rahulghag.designsystem.components.DsTopAppBar
import dev.rahulghag.designsystem.theme.AppTheme
import dev.rahulghag.offlinesync.core.model.ReadingItem

@Composable
fun ReadingItemDetailRoute(viewModel: ReadingItemDetailViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    val gone = state is ReadingItemDetailState.Gone
    LaunchedEffect(gone) { if (gone) currentOnBack() }

    (state as? ReadingItemDetailState.Loaded)?.let { loaded ->
        ReadingItemDetailScreen(
            item = loaded.item,
            onBack = onBack,
            onToggleRead = { viewModel.onIntent(ReadingItemDetailIntent.ToggleRead) },
            onDelete = { viewModel.onIntent(ReadingItemDetailIntent.Delete) },
            modifier = modifier,
        )
    }
}

@Composable
fun ReadingItemDetailScreen(
    item: ReadingItem,
    onBack: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AppTheme.spacing
    Column(modifier.fillMaxSize().background(AppTheme.colors.background)) {
        DsTopAppBar(title = item.displayTitle, navigationIcon = { DsBackButton(onClick = onBack) })
        Column(Modifier.padding(spacing.lg)) {
            Text(text = item.url, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.onSurfaceVariant)
            if (item.note.isNotBlank()) {
                Text(
                    text = item.note,
                    style = AppTheme.typography.bodyLarge,
                    color = AppTheme.colors.onSurface,
                    modifier = Modifier.padding(top = spacing.md),
                )
            }
            DsButton(
                text = stringResource(
                    if (item.isRead) R.string.feature_detail_mark_unread else R.string.feature_detail_mark_read,
                ),
                onClick = onToggleRead,
                variant = ButtonVariant.Secondary,
                modifier = Modifier.padding(top = spacing.lg),
            )
            DsButton(
                text = stringResource(R.string.feature_detail_delete),
                onClick = onDelete,
                variant = ButtonVariant.Destructive,
                modifier = Modifier.padding(top = spacing.sm),
            )
        }
    }
}
