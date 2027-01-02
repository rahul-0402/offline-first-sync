package dev.rahulghag.offlinesync.feature.list

import dev.rahulghag.offlinesync.core.model.FakeReadingListRepository
import dev.rahulghag.offlinesync.core.model.FakeSyncTrigger
import dev.rahulghag.offlinesync.core.model.ReadingItem
import dev.rahulghag.offlinesync.core.model.ReadingItemId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingListViewModelTest {

    private val saved = ReadingItem(ReadingItemId("1"), url = "https://example.com/a", title = "A")
    private val repository = FakeReadingListRepository(listOf(saved))
    private val sync = FakeSyncTrigger()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loading until the first local emission, then the stored items`() = runTest {
        val viewModel = ReadingListViewModel(repository, sync)
        assertTrue(viewModel.state.value.isLoading)

        subscribed(viewModel)

        assertFalse(viewModel.state.value.isLoading)
        assertEquals(listOf(saved), viewModel.state.value.items)
    }

    @Test
    fun `adding a link closes the dialog and stores it`() = runTest {
        val viewModel = subscribed(ReadingListViewModel(repository, sync))

        viewModel.onIntent(ReadingListIntent.OpenAddDialog)
        assertEquals(AddDialog(), viewModel.state.value.addDialog)
        viewModel.onIntent(ReadingListIntent.AddLink("  developer.android.com/topic  "))

        assertNull(viewModel.state.value.addDialog)
        assertEquals("https://developer.android.com/topic", viewModel.state.value.items.first().url)
    }

    @Test
    fun `invalid link keeps the dialog open with an error and stores nothing`() = runTest {
        val viewModel = subscribed(ReadingListViewModel(repository, sync))

        viewModel.onIntent(ReadingListIntent.OpenAddDialog)
        viewModel.onIntent(ReadingListIntent.AddLink("not a link"))

        assertEquals(AddDialog(showInvalidLink = true), viewModel.state.value.addDialog)
        assertEquals(listOf(saved), repository.current)
    }

    @Test
    fun `dismissing drops the dialog`() = runTest {
        val viewModel = subscribed(ReadingListViewModel(repository, sync))

        viewModel.onIntent(ReadingListIntent.OpenAddDialog)
        viewModel.onIntent(ReadingListIntent.DismissAddDialog)

        assertNull(viewModel.state.value.addDialog)
    }

    @Test
    fun `pull to refresh asks for a sync now`() = runTest {
        val viewModel = subscribed(ReadingListViewModel(repository, sync))

        viewModel.onIntent(ReadingListIntent.Refresh)

        assertEquals(1, sync.syncedNow)
    }

    @Test
    fun `refresh indicator follows the running sync, whoever started it`() = runTest {
        val viewModel = subscribed(ReadingListViewModel(repository, sync))
        assertFalse(viewModel.state.value.isRefreshing)

        sync.isSyncing.value = true
        assertTrue(viewModel.state.value.isRefreshing)

        sync.isSyncing.value = false
        assertFalse(viewModel.state.value.isRefreshing)
    }

    // A screen collecting the state is what starts the upstream (WhileSubscribed).
    private fun TestScope.subscribed(viewModel: ReadingListViewModel): ReadingListViewModel = viewModel.also {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { it.state.collect {} }
    }
}
