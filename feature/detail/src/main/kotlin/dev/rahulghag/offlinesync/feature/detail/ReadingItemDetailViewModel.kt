package dev.rahulghag.offlinesync.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.core.model.ReadingItemId
import dev.rahulghag.offlinesync.core.model.ReadingListRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ReadingItemDetailState {
    data object Loading : ReadingItemDetailState
    data class Loaded(val item: ReadingItem) : ReadingItemDetailState

    /** Deleted here, deleted by sync, or never existed. The screen leaves when it sees this. */
    data object Gone : ReadingItemDetailState
}

sealed interface ReadingItemDetailIntent {
    data object ToggleRead : ReadingItemDetailIntent
    data object Delete : ReadingItemDetailIntent
}

class ReadingItemDetailViewModel(private val id: ReadingItemId, private val repository: ReadingListRepository) :
    ViewModel() {

    val state: StateFlow<ReadingItemDetailState> =
        repository.observeItem(id)
            .map { item -> if (item == null) ReadingItemDetailState.Gone else ReadingItemDetailState.Loaded(item) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                ReadingItemDetailState.Loading,
            )

    fun onIntent(intent: ReadingItemDetailIntent) {
        when (intent) {
            ReadingItemDetailIntent.ToggleRead -> {
                val loaded = state.value as? ReadingItemDetailState.Loaded ?: return
                viewModelScope.launch { repository.setRead(id, !loaded.item.isRead) }
            }

            // No navigation event: the delete makes the item Gone, and the screen reacts to that state.
            ReadingItemDetailIntent.Delete -> viewModelScope.launch { repository.delete(id) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
