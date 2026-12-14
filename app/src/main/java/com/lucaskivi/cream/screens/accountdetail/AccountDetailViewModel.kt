package com.lucaskivi.cream.screens.accountdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.TransactionsWithSyncState
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailContentData
import com.lucaskivi.cream.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the Account detail screen.
 *
 * Shows one account's balance and its cached transactions grouped by date, reflects its
 * institution's transaction sync state, and refreshes the balance and transactions on demand.
 * Shows an error if the account stops existing.
 *
 * @param container The account to show and the screen's consumer-scoped dependencies.
 * @param institutionRepository Source of the account, its transactions, and their refresh.
 */
class AccountDetailViewModel(
    container: AccountDetailContainer,
    private val institutionRepository: InstitutionRepository,
) : BaseViewModel<AccountDetailContainer, AccountDetailUiState, AccountDetailEvent>(
    container = container,
    initialUiState = AccountDetailUiState(),
) {

    init {
        combine(
            flow = institutionRepository.observeAccount(container.accountId),
            flow2 = institutionRepository.observeTransactions(container.accountId),
            transform = ::handleAccount,
        ).launchIn(viewModelScope)
    }

    /**
     * Closes the error dialog.
     */
    fun dismissError() =
        updateUiState {
            it.copy(
                errorMessage = null,
            )
        }

    /**
     * Shows [account] with its [transactions] and their sync state, or an error if [account] is
     * null.
     *
     * @param account The account, or null if it no longer exists.
     * @param transactions The account's transactions and its institution's sync state.
     */
    private fun handleAccount(
        account: FinancialAccount?,
        transactions: TransactionsWithSyncState,
    ) {
        if (account == null) {
            updateUiState {
                it.copy(
                    content = AccountDetailContentData.Error(ACCOUNT_MISSING_MESSAGE),
                )
            }
        } else {
            val title = container.uiTransformer.toTitle(account)
            val content = container.uiTransformer.toLoaded(
                account = account,
                transactions = transactions.transactions,
                syncState = transactions.syncState,
            )
            updateUiState {
                it.copy(
                    title = title,
                    content = content,
                    isRefreshEnabled = true,
                )
            }
        }
    }

    /**
     * Refreshes the account's balance, showing an error dialog if it fails. Transactions sync in
     * the background, and their progress shows through the sync state.
     */
    fun refresh() {
        updateUiState {
            it.copy(
                isRefreshing = true,
            )
        }
        viewModelScope.launch {
            val errorMessage = when (institutionRepository.refreshInstitutions()) {
                is NetworkResult.Success -> null
                is NetworkResult.Failure -> REFRESH_FAILED_MESSAGE
            }
            updateUiState {
                val shownErrorMessage = errorMessage ?: it.errorMessage
                it.copy(
                    isRefreshing = false,
                    errorMessage = shownErrorMessage,
                )
            }
        }
    }

    companion object {
        /**
         * Message shown when the account no longer exists.
         */
        private const val ACCOUNT_MISSING_MESSAGE = "This account is no longer linked."

        /**
         * Message shown when refreshing the balance fails.
         */
        private const val REFRESH_FAILED_MESSAGE = "Couldn't refresh your balance."

        /**
         * Returns a [ViewModelProvider.Factory] that constructs [AccountDetailViewModel] for
         * [accountId] from the repositories on [dataContainer] and the dependencies on a new
         * [AccountDetailContainer].
         *
         * @param dataContainer Source of the repositories the ViewModel requires.
         * @param accountId The account the ViewModel shows.
         */
        fun factory(
            dataContainer: DataContainer,
            accountId: String,
        ) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>,
                ): T {
                    val container = AccountDetailContainer(accountId = accountId)
                    return AccountDetailViewModel(
                        container = container,
                        institutionRepository = dataContainer.institutionRepository,
                    ) as T
                }
            }
    }
}

/**
 * UI state for the Account detail screen.
 *
 * @property content What the screen's body shows.
 * @property errorMessage Error shown in a dialog until the user dismisses it, or null if none.
 * @property isRefreshEnabled Whether the user can pull to refresh; false until the account first
 *   loads.
 * @property isRefreshing Whether a pull to refresh is in progress.
 * @property title The account's name, shown in the top bar, or empty until the account loads.
 */
data class AccountDetailUiState(
    val content: AccountDetailContentData = AccountDetailContentData.Loading,
    val errorMessage: String? = null,
    val isRefreshEnabled: Boolean = false,
    val isRefreshing: Boolean = false,
    val title: String = "",
)

/**
 * One-time events the Account detail screen acts on.
 */
sealed interface AccountDetailEvent
