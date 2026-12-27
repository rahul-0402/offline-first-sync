package dev.rahulghag.offlinesync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.rahulghag.designsystem.theme.AppTheme
import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.feature.detail.ReadingItemDetailScreen
import dev.rahulghag.offlinesync.feature.list.ReadingListScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                ReadingListApp(items = emptyList())
            }
        }
    }
}

// Two screens don't justify a navigation library yet. Items come from Room once :core:database exists.
@Composable
private fun ReadingListApp(items: List<ReadingItem>) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = items.firstOrNull { it.id.value == selectedId }
    if (selected == null) {
        ReadingListScreen(items = items, onItemClick = { selectedId = it.value })
    } else {
        BackHandler { selectedId = null }
        ReadingItemDetailScreen(item = selected, onBack = { selectedId = null }, onToggleRead = {})
    }
}
