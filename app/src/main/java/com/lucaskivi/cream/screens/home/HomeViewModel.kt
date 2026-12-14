package com.lucaskivi.cream.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import com.lucaskivi.cream.screens.home.components.ProfileSectionData
import com.lucaskivi.cream.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.launch

/**
 * ViewModel for the home screen.
 *
 * Tracks the currently signed-in user so the UI can render a welcome/profile
 * section, and exposes [signOut] to terminate the session and clear the user's cached data.
 *
 * @param authRepository Source of the signed-in user and the sign-out action.
 * @param container The home screen's consumer-scoped dependencies.
 * @param institutionRepository Owner of the cached institution data cleared on sign-out.
 */
class HomeViewModel(
    private val authRepository: AuthRepository,
    container: HomeContainer,
    private val institutionRepository: InstitutionRepository,
) : BaseViewModel<HomeContainer, HomeUiState, HomeEvent>(
    container = container,
    initialUiState = HomeUiState(
        profile = container.uiTransformer.toProfileSectionData(authRepository.currentUser),
    ),
) {

    init {
        viewModelScope.launch {
            authRepository.authStateFlow.collect { user ->
                val profile = container.uiTransformer.toProfileSectionData(user)
                updateUiState {
                    it.copy(
                        profile = profile,
                    )
                }
            }
        }
    }

    /**
     * Clears the cached institution data, then signs the current user out so the next user
     * never sees it. Sign-out proceeds even if clearing fails.
     */
    fun signOut() {
        viewModelScope.launch {
            institutionRepository.clearLocalCache()
            authRepository.signOut()
        }
    }

    companion object {
        /**
         * Returns a [ViewModelProvider.Factory] that constructs [HomeViewModel] from the
         * repositories on [dataContainer] and the dependencies on a new [HomeContainer].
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
                    val container = HomeContainer()
                    return HomeViewModel(
                        authRepository = dataContainer.authRepository,
                        container = container,
                        institutionRepository = dataContainer.institutionRepository,
                    ) as T
                }
            }
    }
}

/**
 * UI state for the home screen.
 *
 * @property profile What the profile section shows.
 */
data class HomeUiState(
    val profile: ProfileSectionData,
)

/**
 * One-time events the home screen acts on.
 */
sealed interface HomeEvent
