package dev.rahulghag.offlinesync.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.rahulghag.designsystem.components.ButtonVariant
import dev.rahulghag.designsystem.components.DsBackButton
import dev.rahulghag.designsystem.components.DsButton
import dev.rahulghag.designsystem.components.DsTopAppBar
import dev.rahulghag.designsystem.theme.AppTheme
import dev.rahulghag.offlinesync.core.model.ReadingItem

@Composable
fun ReadingItemDetailScreen(
    item: ReadingItem,
    onBack: () -> Unit,
    onToggleRead: () -> Unit,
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
        }
    }
}
