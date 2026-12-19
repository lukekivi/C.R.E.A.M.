package com.lucaskivi.cream.screens.institutions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lucaskivi.cream.core.institution.model.InstitutionsLoadState
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.onFailure
import com.lucaskivi.cream.core.onSuccess
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import com.lucaskivi.cream.link.model.InstitutionLinkResult
import com.lucaskivi.cream.screens.institutions.components.InstitutionsContentData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsDialogData
import com.lucaskivi.cream.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the Institutions screen.
 *
 * Lists every linked institution with its accounts and transaction sync state, along with
 * whether they're loading or failed to load, and lets the user link a new institution, pull to
 * refresh all of them, and disconnect one.
 *
 * @param container The Institutions screen's consumer-scoped dependencies.
 * @param institutionRepository Source of linked institutions and the actions on them.
 */
class InstitutionsViewModel(
    container: InstitutionsContainer,
    private val institutionRepository: InstitutionRepository,
) : BaseViewModel<InstitutionsContainer, InstitutionsUiState, InstitutionsEvent>(
    container = container,
    initialUiState = InstitutionsUiState(),
) {

    /**
     * Whether a pull to refresh the user started is in progress.
     */
    private val isPullToRefreshRunning = MutableStateFlow(false)

    init {
        combine(
            flow = institutionRepository.observeInstitutionsWithAccounts(),
            flow2 = isPullToRefreshRunning,
        ) { loadState, isRefreshing ->
            showContent(
                loadState = loadState,
                isRefreshing = isRefreshing,
            )
        }.launchIn(viewModelScope)
    }

    /**
     * Links the institution the user picked in the link flow, ending linking either way and
     * showing an error dialog if it fails.
     *
     * @param result The successful outcome of the link flow.
     */
    private fun completeLink(
        result: InstitutionLinkResult.Success,
    ) {
        viewModelScope.launch {
            institutionRepository
                .linkInstitution(
                    publicToken = result.publicToken,
                    institutionId = result.institutionId,
                    institutionName = result.institutionName,
                )
                .onSuccess { stopLinking(errorMessage = null) }
                .onFailure { _ -> stopLinking(LINK_FAILED_MESSAGE) }
        }
    }

    /**
     * Disconnects the institution awaiting confirmation, showing an error dialog if that fails.
     */
    fun confirmDisconnect() {
        val confirmDisconnect = uiState.value.dialog as? InstitutionsDialogData.ConfirmDisconnect
        val institution = confirmDisconnect?.institution
        dismissDialog()
        if (institution != null) {
            viewModelScope.launch {
                institutionRepository
                    .disconnectInstitution(institution.itemId)
                    .onFailure { _ -> handleDisconnectFailure(institution) }
            }
        }
    }

    /**
     * Closes the dialog currently shown, without acting on it.
     */
    fun dismissDialog() =
        updateUiState {
            it.copy(
                dialog = null,
            )
        }

    /**
     * Shows an error dialog saying [institution] couldn't be disconnected.
     *
     * @param institution The institution that failed to disconnect.
     */
    private fun handleDisconnectFailure(
        institution: LinkedInstitution,
    ) {
        val message = container.uiTransformer.toDisconnectFailedMessage(institution)
        val dialog = InstitutionsDialogData.Error(message)
        updateUiState {
            it.copy(
                dialog = dialog,
            )
        }
    }

    /**
     * Tells the screen to open the link flow with [linkToken].
     *
     * @param linkToken Link token the link flow runs with.
     */
    private fun handleLinkToken(
        linkToken: String,
    ) {
        val event = InstitutionsEvent.OpenLink(linkToken)
        sendEvent(event)
    }

    /**
     * Starts linking a new institution by requesting a link token, then opening the link flow
     * with it. Shows an error dialog if the token can't be fetched. Linking stays in progress
     * until [onLinkResult] handles the outcome.
     */
    fun linkInstitution() {
        viewModelScope.launch {
            updateUiState {
                it.copy(
                    isLinkEnabled = false,
                )
            }
            institutionRepository
                .createLinkToken()
                .onSuccess { linkToken -> handleLinkToken(linkToken) }
                .onFailure { _ -> stopLinking(START_LINK_FAILED_MESSAGE) }
        }
    }

    /**
     * Handles the outcome of the link flow. A success links the institution; a cancellation
     * ends linking quietly; an error is shown as-is.
     *
     * @param result Outcome reported by the link flow.
     */
    fun onLinkResult(
        result: InstitutionLinkResult,
    ) {
        when (result) {
            is InstitutionLinkResult.Success -> completeLink(result)
            InstitutionLinkResult.Cancelled -> stopLinking(errorMessage = null)
            is InstitutionLinkResult.Error -> stopLinking(result.message)
        }
    }

    /**
     * Refreshes every institution's accounts and balances when the user pulls to refresh, showing
     * the pull's own progress until it ends. Its outcome shows through the institutions' load
     * state. Transactions sync in the background, and their progress shows through each
     * institution's sync state.
     */
    fun refresh() {
        isPullToRefreshRunning.value = true
        viewModelScope.launch {
            institutionRepository.refreshInstitutions()
            isPullToRefreshRunning.value = false
        }
    }

    /**
     * Asks the user to confirm disconnecting [institution].
     *
     * @param institution The institution to disconnect once confirmed.
     */
    fun requestDisconnect(
        institution: LinkedInstitution,
    ) {
        val dialog = container.uiTransformer.toConfirmDisconnect(institution)
        updateUiState {
            it.copy(
                dialog = dialog,
            )
        }
    }

    /**
     * Shows the institutions in [loadState], whether they're loading or failed to load, and
     * whether a pull to refresh is in progress.
     *
     * @param loadState Where the linked institutions stand.
     * @param isRefreshing Whether a pull to refresh is in progress.
     */
    private fun showContent(
        loadState: InstitutionsLoadState,
        isRefreshing: Boolean,
    ) {
        val content = container.uiTransformer.toContent(
            loadState = loadState,
            isRefreshing = isRefreshing,
        )
        updateUiState {
            it.copy(
                content = content,
                isRefreshing = isRefreshing,
            )
        }
    }

    /**
     * Ends linking, showing [errorMessage] in an error dialog if present.
     *
     * @param errorMessage Why linking failed, or null if it didn't.
     */
    private fun stopLinking(
        errorMessage: String?,
    ) =
        updateUiState {
            val dialog = errorMessage?.let(InstitutionsDialogData::Error) ?: it.dialog
            it.copy(
                isLinkEnabled = true,
                dialog = dialog,
            )
        }

    companion object {
        /**
         * Message shown when the picked institution can't be linked.
         */
        private const val LINK_FAILED_MESSAGE = "Couldn't link the institution. Please try again."

        /**
         * Message shown when a link token can't be fetched.
         */
        private const val START_LINK_FAILED_MESSAGE = "Couldn't start linking. Please try again."

        /**
         * Returns a [ViewModelProvider.Factory] that constructs [InstitutionsViewModel] from the
         * repositories on [dataContainer] and the dependencies on a new [InstitutionsContainer].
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
                    val container = InstitutionsContainer()
                    return InstitutionsViewModel(
                        container = container,
                        institutionRepository = dataContainer.institutionRepository,
                    ) as T
                }
            }
    }
}

/**
 * UI state for the Institutions screen.
 *
 * @property content What the screen's body shows.
 * @property dialog Dialog shown over the screen, or null if none.
 * @property isLinkEnabled Whether the user can start linking a new institution; false while one
 *   is being linked.
 * @property isRefreshing Whether a pull to refresh is in progress.
 */
data class InstitutionsUiState(
    val content: InstitutionsContentData = InstitutionsContentData.Loading,
    val dialog: InstitutionsDialogData? = null,
    val isLinkEnabled: Boolean = true,
    val isRefreshing: Boolean = false,
)

/**
 * One-time events the Institutions screen acts on.
 */
sealed interface InstitutionsEvent {

    /**
     * Open the link flow.
     *
     * @property linkToken Link token the link flow runs with.
     */
    data class OpenLink(
        val linkToken: String,
    ) : InstitutionsEvent
}
