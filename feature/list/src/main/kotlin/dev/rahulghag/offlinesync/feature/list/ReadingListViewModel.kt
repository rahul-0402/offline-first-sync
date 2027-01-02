package dev.rahulghag.offlinesync.feature.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.core.model.ReadingListRepository
import dev.rahulghag.offlinesync.core.model.SyncTrigger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReadingListState(
    val items: List<ReadingItem> = emptyList(),
    /** True only until Room's first emission, which is local and fast; never while waiting on the network. */
    val isLoading: Boolean = true,
    val addDialog: AddDialog? = null,
    /** A sync is running, whoever started it. Not while one waits for the network; see ADR 0008. */
    val isRefreshing: Boolean = false,
)

data class AddDialog(val showInvalidLink: Boolean = false)

sealed interface ReadingListIntent {
    data object OpenAddDialog : ReadingListIntent
    data object DismissAddDialog : ReadingListIntent
    data class AddLink(val input: String) : ReadingListIntent
    data object Refresh : ReadingListIntent
}

class ReadingListViewModel(private val repository: ReadingListRepository, private val sync: SyncTrigger) :
    ViewModel() {

    private val addDialog = MutableStateFlow<AddDialog?>(null)

    val state: StateFlow<ReadingListState> =
        combine(repository.observeItems(), addDialog, sync.isSyncing) { items, dialog, syncing ->
            ReadingListState(items = items, isLoading = false, addDialog = dialog, isRefreshing = syncing)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ReadingListState())

    fun onIntent(intent: ReadingListIntent) {
        when (intent) {
            ReadingListIntent.OpenAddDialog -> addDialog.value = AddDialog()
            ReadingListIntent.DismissAddDialog -> addDialog.value = null
            is ReadingListIntent.AddLink -> addLink(intent.input)
            ReadingListIntent.Refresh -> viewModelScope.launch { sync.syncNow() }
        }
    }

    private fun addLink(input: String) {
        val url = normalizeLink(input)
        if (url == null) {
            addDialog.update { it?.copy(showInvalidLink = true) }
            return
        }
        addDialog.value = null
        viewModelScope.launch { repository.add(url) }
    }

    private companion object {
        // Survives a configuration change without restarting the Room query.
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * Accepts what people paste: surrounding spaces, no scheme. Returns null for anything that can't be a web link.
 * Deliberately loose; the server is the one that will fetch it.
 */
internal fun normalizeLink(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty() || trimmed.any(Char::isWhitespace)) return null
    val withScheme = when {
        trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true) -> trimmed
        "://" in trimmed -> return null
        else -> "https://$trimmed"
    }
    val host = withScheme.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
    return withScheme.takeIf { '.' in host && !host.startsWith('.') && !host.endsWith('.') }
}
