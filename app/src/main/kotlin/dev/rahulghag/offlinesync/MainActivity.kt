package dev.rahulghag.offlinesync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.rahulghag.designsystem.theme.AppTheme
import dev.rahulghag.offlinesync.core.model.ReadingItemId
import dev.rahulghag.offlinesync.core.model.ReadingListRepository
import dev.rahulghag.offlinesync.core.model.SyncTrigger
import dev.rahulghag.offlinesync.debug.NetworkDebugOverlay
import dev.rahulghag.offlinesync.debug.NetworkDebugViewModel
import dev.rahulghag.offlinesync.feature.detail.ReadingItemDetailRoute
import dev.rahulghag.offlinesync.feature.detail.ReadingItemDetailViewModel
import dev.rahulghag.offlinesync.feature.list.ReadingListRoute
import dev.rahulghag.offlinesync.feature.list.ReadingListViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as ReadingListApplication
        setContent {
            AppTheme {
                Box {
                    ReadingListApp(app.repository, app.syncTrigger)
                    NetworkDebugOverlay(
                        viewModel = viewModel {
                            NetworkDebugViewModel(app.fakeServer, app.syncTrigger)
                        },
                    )
                }
            }
        }
    }
}

// Two screens don't justify a navigation library yet.
@Composable
private fun ReadingListApp(repository: ReadingListRepository, sync: SyncTrigger) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val listViewModel = viewModel { ReadingListViewModel(repository, sync) }
    when (val id = selectedId) {
        null -> ReadingListRoute(viewModel = listViewModel, onItemClick = { selectedId = it.value })

        else -> {
            BackHandler { selectedId = null }
            ReadingItemDetailRoute(
                // Keyed by id so each item gets its own; they live as long as the activity (no nav back stack yet).
                viewModel = viewModel(key = "detail-$id") { ReadingItemDetailViewModel(ReadingItemId(id), repository) },
                onBack = { selectedId = null },
            )
        }
    }
}
