package com.lucaskivi.cream.screens.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.data.model.User
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Observes Firebase auth state and exposes it as [uiState].
 *
 * Held at the nav-graph level so the entire app can react to sign-in/sign-out
 * without each screen subscribing independently.
 *
 * @param authRepository Source of auth state.
 * @param container The root auth observer's consumer-scoped dependencies.
 */
class MainViewModel(
    private val authRepository: AuthRepository,
    container: MainContainer,
) : BaseViewModel<MainContainer, MainUiState, MainEvent>(
    container = container,
    initialUiState = MainUiState.Loading,
) {

    init {
        authRepository
            .authStateFlow
            .onEach(::handleUser)
            .launchIn(viewModelScope)
    }

    /**
     * Moves [uiState] to [MainUiState.SignedIn] when [user] is present, otherwise
     * [MainUiState.SignedOut].
     *
     * @param user The signed-in user, or null when signed out.
     */
    private fun handleUser(
        user: User?,
    ) {
        val nextState = if (user == null) MainUiState.SignedOut else MainUiState.SignedIn
        updateUiState { nextState }
    }

    companion object {
        /**
         * Returns a [ViewModelProvider.Factory] that constructs [MainViewModel] from the
         * repositories on [dataContainer] and a new [MainContainer].
         *
         * @param dataContainer Source of the repositories the ViewModel requires.
         */
        fun factory(
            dataContainer: DataContainer,
        ) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>,
                ): T {
                    val container = MainContainer()
                    return MainViewModel(
                        authRepository = dataContainer.authRepository,
                        container = container,
                    ) as T
                }
            }
    }
}

/**
 * UI state for the root auth observer.
 */
sealed interface MainUiState {

    /**
     * The initial auth state hasn't been received yet.
     */
    data object Loading : MainUiState

    /**
     * A user is signed in.
     */
    data object SignedIn : MainUiState

    /**
     * No user is signed in.
     */
    data object SignedOut : MainUiState
}

/**
 * One-time events the root auth observer acts on.
 */
sealed interface MainEvent
