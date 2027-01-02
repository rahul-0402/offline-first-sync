package dev.rahulghag.offlinesync.feature.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rahulghag.designsystem.components.ButtonVariant
import dev.rahulghag.designsystem.components.DsButton
import dev.rahulghag.designsystem.components.DsDialog
import dev.rahulghag.designsystem.components.DsEmptyState
import dev.rahulghag.designsystem.components.DsListItem
import dev.rahulghag.designsystem.components.DsTextField
import dev.rahulghag.designsystem.components.DsTopAppBar
import dev.rahulghag.designsystem.theme.AppTheme
import dev.rahulghag.offlinesync.core.model.ReadingItemId

@Composable
fun ReadingListRoute(
    viewModel: ReadingListViewModel,
    onItemClick: (ReadingItemId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReadingListScreen(state = state, onIntent = viewModel::onIntent, onItemClick = onItemClick, modifier = modifier)
}

@Composable
fun ReadingListScreen(
    state: ReadingListState,
    onIntent: (ReadingListIntent) -> Unit,
    onItemClick: (ReadingItemId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(AppTheme.colors.background)) {
        DsTopAppBar(
            title = stringResource(R.string.feature_list_title),
            actions = {
                DsButton(
                    text = stringResource(R.string.feature_list_add),
                    onClick = { onIntent(ReadingListIntent.OpenAddDialog) },
                    variant = ButtonVariant.Tertiary,
                )
            },
        )
        // Room answers in milliseconds; showing nothing beats flashing a spinner.
        if (!state.isLoading) {
            RefreshableContent(isRefreshing = state.isRefreshing, onRefresh = { onIntent(ReadingListIntent.Refresh) }) {
                if (state.items.isEmpty()) {
                    // Pull-to-refresh only sees scroll gestures, so the empty state has to be scrollable too.
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        DsEmptyState(
                            title = stringResource(R.string.feature_list_empty_title),
                            message = stringResource(R.string.feature_list_empty_message),
                        )
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(state.items, key = { it.id.value }) { item ->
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
    }
    state.addDialog?.let { dialog -> AddLinkDialog(dialog, onIntent) }
}

// The design system has no pull-to-refresh yet; Material's, coloured from the tokens.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshableContent(isRefreshing: Boolean, onRefresh: () -> Unit, content: @Composable () -> Unit) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = AppTheme.colors.surface,
                color = AppTheme.colors.primary,
            )
        },
    ) {
        content()
    }
}

@Composable
private fun AddLinkDialog(dialog: AddDialog, onIntent: (ReadingListIntent) -> Unit) {
    val link = rememberTextFieldState()
    DsDialog(
        title = stringResource(R.string.feature_list_add_title),
        confirmLabel = stringResource(R.string.feature_list_add_confirm),
        onConfirm = { onIntent(ReadingListIntent.AddLink(link.text.toString())) },
        onDismissRequest = { onIntent(ReadingListIntent.DismissAddDialog) },
        dismissLabel = stringResource(R.string.feature_list_add_cancel),
    ) {
        DsTextField(
            state = link,
            label = stringResource(R.string.feature_list_add_link_label),
            errorText = if (dialog.showInvalidLink) stringResource(R.string.feature_list_add_link_invalid) else null,
        )
    }
}
