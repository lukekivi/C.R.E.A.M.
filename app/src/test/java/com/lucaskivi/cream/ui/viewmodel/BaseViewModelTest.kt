package com.lucaskivi.cream.ui.viewmodel

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class BaseViewModelTest {

    private val viewModel = TestViewModel()

    @Nested
    inner class SendEvent {

        @Test
        fun `delivers an event sent before anything collects`() = runTest {
            // Test
            viewModel.send("open")
            val event = viewModel.events.first()

            // Verify
            assertEquals("open", event)
        }

        @Test
        fun `delivers events in the order they were sent`() = runTest {
            // Setup
            val expected = listOf(
                "first",
                "second",
            )

            // Test
            viewModel.send("first")
            viewModel.send("second")
            val events = viewModel.events
                .take(2)
                .toList()

            // Verify
            assertEquals(expected, events)
        }

        @Test
        fun `delivers each event only once`() = runTest {
            // Setup
            viewModel.send("open")
            viewModel.events.first()

            // Test
            val redelivered = withTimeoutOrNull(1_000) { viewModel.events.first() }

            // Verify
            assertNull(redelivered)
        }
    }

    @Nested
    inner class UiState {

        @Test
        fun `starts as the initial UI state`() {
            // Verify
            assertEquals(INITIAL_UI_STATE, viewModel.uiState.value)
        }
    }

    @Nested
    inner class UpdateUiState {

        @Test
        fun `replaces the UI state with the transformed current value`() {
            // Test
            viewModel.update { it + 1 }
            viewModel.update { it * 10 }

            // Verify
            assertEquals(420, viewModel.uiState.value)
        }
    }

    private class TestViewModel : BaseViewModel<Unit, Int, String>(
        container = Unit,
        initialUiState = INITIAL_UI_STATE,
    ) {
        fun send(
            event: String,
        ) =
            sendEvent(event)

        fun update(
            transform: (Int) -> Int,
        ) =
            updateUiState(transform)
    }

    companion object {
        private const val INITIAL_UI_STATE = 41
    }
}
