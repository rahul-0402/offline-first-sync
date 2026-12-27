package dev.rahulghag.offlinesync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.rahulghag.designsystem.components.DsEmptyState
import dev.rahulghag.designsystem.components.DsTopAppBar
import dev.rahulghag.designsystem.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                ReadingListPlaceholder()
            }
        }
    }
}

// Stand-in until :feature:list exists; proves the theme and components resolve from the published artifact.
@Composable
private fun ReadingListPlaceholder() {
    Column(Modifier.fillMaxSize().background(AppTheme.colors.background)) {
        DsTopAppBar(title = stringResource(R.string.app_name))
        DsEmptyState(
            title = stringResource(R.string.empty_title),
            message = stringResource(R.string.empty_message),
        )
    }
}
