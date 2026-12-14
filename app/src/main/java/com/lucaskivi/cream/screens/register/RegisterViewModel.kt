package com.lucaskivi.cream.screens.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lucaskivi.cream.core.onFailure
import com.lucaskivi.cream.core.onSuccess
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.launch

/**
 * Handles new account creation via email and password.
 *
 * @param authRepository Performs the underlying auth operations.
 * @param container The registration screen's consumer-scoped dependencies.
 */
class RegisterViewModel(
    private val authRepository: AuthRepository,
    container: RegisterContainer,
) : BaseViewModel<RegisterContainer, RegisterUiState, RegisterEvent>(
    container = container,
    initialUiState = RegisterUiState(),
) {

    /**
     * Attempts to create a new account with [email] and [password], updating [uiState] with the result.
     *
     * Sets `isLoading` while the request is in flight and surfaces any failure message
     * in `errorMessage` on completion.
     *
     * @param email Email address to register.
     * @param password Password for the new account.
     */
    fun createAccount(
        email: String,
        password: String,
    ) {
        viewModelScope.launch {
            updateUiState {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                )
            }
            authRepository
                .createUserWithEmail(
                    email = email,
                    password = password,
                )
                .onSuccess { handleAccountCreated() }
                .onFailure(::handleFailure)
        }
    }

    /**
     * Ends the account-creation request after it succeeds.
     */
    private fun handleAccountCreated() {
        updateUiState {
            it.copy(
                isLoading = false,
            )
        }
    }

    /**
     * Ends the account-creation request and shows why it failed.
     *
     * @param cause Why the request failed.
     */
    private fun handleFailure(
        cause: Throwable,
    ) {
        val errorMessage = cause.message ?: CREATE_ACCOUNT_FAILED_MESSAGE
        updateUiState {
            it.copy(
                isLoading = false,
                errorMessage = errorMessage,
            )
        }
    }

    companion object {
        /**
         * Message shown when an account-creation failure carries no message of its own.
         */
        private const val CREATE_ACCOUNT_FAILED_MESSAGE = "Couldn't create your account. Please try again."

        /**
         * Returns a [ViewModelProvider.Factory] that constructs [RegisterViewModel] from the
         * repositories on [dataContainer] and a new [RegisterContainer].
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
                    val container = RegisterContainer()
                    return RegisterViewModel(
                        authRepository = dataContainer.authRepository,
                        container = container,
                    ) as T
                }
            }
    }
}

/**
 * UI state for the registration screen.
 *
 * @property errorMessage Why the last attempt failed, or null.
 * @property isLoading Whether an account-creation request is in flight.
 */
data class RegisterUiState(
    val errorMessage: String? = null,
    val isLoading: Boolean = false,
)

/**
 * One-time events the registration screen acts on.
 */
sealed interface RegisterEvent
