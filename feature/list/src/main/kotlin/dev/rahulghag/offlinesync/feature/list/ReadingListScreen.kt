package dev.rahulghag.offlinesync.feature.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.rahulghag.designsystem.components.DsEmptyState
import dev.rahulghag.designsystem.components.DsListItem
import dev.rahulghag.designsystem.components.DsTopAppBar
import dev.rahulghag.designsystem.theme.AppTheme
import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.core.model.ReadingItemId

// Stateless for now; the MVI store that feeds it from Room comes with the data layer.
@Composable
fun ReadingListScreen(items: List<ReadingItem>, onItemClick: (ReadingItemId) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(AppTheme.colors.background)) {
        DsTopAppBar(title = stringResource(R.string.feature_list_title))
        if (items.isEmpty()) {
            DsEmptyState(
                title = stringResource(R.string.feature_list_empty_title),
                message = stringResource(R.string.feature_list_empty_message),
            )
        } else {
            LazyColumn {
                items(items, key = { it.id.value }) { item ->
                    DsListItem(
                        headline = item.displayTitle,
                        supporting = item.url,
                        onClick = { onItemClick(item.id) },
                    )
                }
            }
        }
    }
}
