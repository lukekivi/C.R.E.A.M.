package com.lucaskivi.cream.screens.fixture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.ui.viewmodel.BaseViewModel

/**
 * Drives the fixture screen.
 *
 * @param authRepository Source of the signed-in user.
 * @param container The fixture screen's consumer-scoped dependencies.
 */
class FixtureViewModel(
    private val authRepository: AuthRepository,
    container: FixtureContainer,
) : BaseViewModel<FixtureContainer, FixtureUiState, FixtureEvent>(
    container = container,
    initialUiState = FixtureUiState(),
) {

    /**
     * Whether a user is currently signed in.
     */
    fun hasUser(): Boolean =
        authRepository.currentUser != null

    /**
     * Joins [first] and [second] into one label.
     *
     * @param first Label that comes first.
     * @param second Label appended after [first].
     */
    fun join(
        first: String,
        second: String,
    ): String =
        first + second

    /**
     * Marks a request as in flight.
     */
    fun startLoading() =
        updateUiState {
            it.copy(
                isLoading = true,
            )
        }

    companion object {
        /**
         * Returns a [ViewModelProvider.Factory] that constructs [FixtureViewModel] from the
         * repositories on [dataContainer] and a new [FixtureContainer].
         *
         * @param dataContainer Source of the repositories the ViewModel requires.
         */
        fun factory(
            dataContainer: DataContainer,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>,
                ): T {
                    val container = FixtureContainer()
                    return FixtureViewModel(
                        authRepository = dataContainer.authRepository,
                        container = container,
                    ) as T
                }
            }
    }
}

/**
 * UI state for the fixture screen.
 *
 * @param isLoading Whether a request is in flight.
 */
data class FixtureUiState(
    val isLoading: Boolean = false,
)

/**
 * One-time events the fixture screen acts on.
 */
sealed interface FixtureEvent
