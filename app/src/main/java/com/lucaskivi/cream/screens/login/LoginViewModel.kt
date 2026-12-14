package com.lucaskivi.cream.screens.login

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.lucaskivi.cream.R
import com.lucaskivi.cream.core.onFailure
import com.lucaskivi.cream.core.onSuccess
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.launch

/**
 * Handles sign-in via email/password and Google Credential Manager.
 *
 * @param authRepository Performs the underlying auth operations.
 * @param container The login screen's consumer-scoped dependencies.
 */
class LoginViewModel(
    private val authRepository: AuthRepository,
    container: LoginContainer,
) : BaseViewModel<LoginContainer, LoginUiState, LoginEvent>(
    container = container,
    initialUiState = LoginUiState(),
) {

    /**
     * Ends the sign-in request and shows why it failed.
     *
     * @param cause Why the request failed.
     */
    private fun handleFailure(
        cause: Throwable,
    ) {
        val errorMessage = cause.message ?: SIGN_IN_FAILED_MESSAGE
        updateUiState {
            it.copy(
                isLoading = false,
                errorMessage = errorMessage,
            )
        }
    }

    /**
     * Ends the sign-in request after it succeeds.
     */
    private fun handleSignedIn() {
        updateUiState {
            it.copy(
                isLoading = false,
            )
        }
    }

    /**
     * Attempts to sign in with [email] and [password], updating [uiState] with the result.
     *
     * Sets `isLoading` while the request is in flight and surfaces any failure message
     * in `errorMessage` on completion.
     *
     * @param email Email address of an existing account.
     * @param password Password for that account.
     */
    fun signInWithEmail(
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
                .signInWithEmail(
                    email = email,
                    password = password,
                )
                .onSuccess { handleSignedIn() }
                .onFailure(::handleFailure)
        }
    }

    /**
     * Initiates Google Sign-In, prompting the user to select a Google account and
     * exchanging the resulting credential for an authenticated session.
     *
     * [uiState] reflects the in-flight request and surfaces any failure message
     * from the credential picker or sign-in step.
     *
     * @param context Context used to launch the credential picker.
     */
    fun signInWithGoogle(
        context: Context,
    ) {
        viewModelScope.launch {
            updateUiState {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                )
            }
            try {
                val credentialManager = CredentialManager.create(context)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(context.getString(R.string.google_web_client_id))
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val result = credentialManager.getCredential(
                    context = context,
                    request = request,
                )
                val idToken = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
                authRepository
                    .signInWithGoogle(idToken)
                    .onSuccess { handleSignedIn() }
                    .onFailure(::handleFailure)
            } catch (e: GetCredentialException) {
                handleFailure(e)
            }
        }
    }

    companion object {
        /**
         * Message shown when a sign-in failure carries no message of its own.
         */
        private const val SIGN_IN_FAILED_MESSAGE = "Couldn't sign in. Please try again."

        /**
         * Returns a [ViewModelProvider.Factory] that constructs [LoginViewModel] from the
         * repositories on [dataContainer] and a new [LoginContainer].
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
                    val container = LoginContainer()
                    return LoginViewModel(
                        authRepository = dataContainer.authRepository,
                        container = container,
                    ) as T
                }
            }
    }
}

/**
 * UI state for the login screen.
 *
 * @property errorMessage Why the last attempt failed, or null.
 * @property isLoading Whether a sign-in request is in flight.
 */
data class LoginUiState(
    val errorMessage: String? = null,
    val isLoading: Boolean = false,
)

/**
 * One-time events the login screen acts on.
 */
sealed interface LoginEvent
