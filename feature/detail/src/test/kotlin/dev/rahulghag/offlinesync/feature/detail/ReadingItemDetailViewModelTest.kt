package dev.rahulghag.offlinesync.feature.detail

import dev.rahulghag.offlinesync.core.model.FakeReadingListRepository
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingItemDetailViewModelTest {

    private val item = ReadingItem(ReadingItemId("1"), url = "https://example.com/a", title = "A")
    private val repository = FakeReadingListRepository(listOf(item))

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the item from the repository`() = runTest {
        val viewModel = ReadingItemDetailViewModel(item.id, repository)
        assertEquals(ReadingItemDetailState.Loading, viewModel.state.value)

        subscribed(viewModel)

        assertEquals(ReadingItemDetailState.Loaded(item), viewModel.state.value)
    }

    @Test
    fun `toggle read flips the stored flag both ways`() = runTest {
        val viewModel = subscribed(ReadingItemDetailViewModel(item.id, repository))

        viewModel.onIntent(ReadingItemDetailIntent.ToggleRead)
        assertTrue(repository.current.single().isRead)
        viewModel.onIntent(ReadingItemDetailIntent.ToggleRead)

        assertEquals(ReadingItemDetailState.Loaded(item.copy(isRead = false)), viewModel.state.value)
    }

    @Test
    fun `delete makes the item gone`() = runTest {
        val viewModel = subscribed(ReadingItemDetailViewModel(item.id, repository))

        viewModel.onIntent(ReadingItemDetailIntent.Delete)

        assertEquals(ReadingItemDetailState.Gone, viewModel.state.value)
        assertEquals(emptyList<ReadingItem>(), repository.current)
    }

    @Test
    fun `unknown id is gone, and toggling it does nothing`() = runTest {
        val viewModel = subscribed(ReadingItemDetailViewModel(ReadingItemId("missing"), repository))

        viewModel.onIntent(ReadingItemDetailIntent.ToggleRead)

        assertEquals(ReadingItemDetailState.Gone, viewModel.state.value)
        assertEquals(listOf(item), repository.current)
    }

    private fun TestScope.subscribed(viewModel: ReadingItemDetailViewModel): ReadingItemDetailViewModel =
        viewModel.also { backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { it.state.collect {} } }
}
