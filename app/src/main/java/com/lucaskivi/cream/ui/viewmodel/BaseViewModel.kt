package com.lucaskivi.cream.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

/**
 * Base for every screen's ViewModel. Holds the screen's UI state and its one-time events.
 *
 * @param C The screen's container type.
 * @param S The screen's UI state type.
 * @param E The screen's event type.
 * @param container The screen's consumer-scoped dependencies and runtime arguments.
 * @param initialUiState What [uiState] holds until it is first updated.
 */
abstract class BaseViewModel<C : Any, S, E>(
    protected val container: C,
    initialUiState: S,
) : ViewModel() {

    /**
     * Backing channel for [events].
     */
    private val eventChannel = Channel<E>(Channel.UNLIMITED)

    /**
     * One-time events for the screen to act on. Each event is delivered to one collector, once;
     * an event sent while nothing collects waits for the next collector.
     */
    val events: Flow<E> = eventChannel.receiveAsFlow()

    /**
     * Mutable backing flow for [uiState].
     */
    private val mutableUiState = MutableStateFlow(initialUiState)

    /**
     * Observable UI state of the screen.
     */
    val uiState: StateFlow<S> = mutableUiState.asStateFlow()

    /**
     * Sends [event] to the screen through [events].
     *
     * @param event The event for the screen to act on.
     */
    protected fun sendEvent(
        event: E,
    ) {
        eventChannel.trySend(event)
    }

    /**
     * Replaces [uiState] with the result of [transform] applied to its current value. Safe to call
     * concurrently.
     *
     * @param transform Returns the new UI state from the current one.
     */
    protected fun updateUiState(
        transform: (S) -> S,
    ) =
        mutableUiState.update(transform)
}
