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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the Account detail screen.
 *
 * Shows one account's balance and its cached transactions grouped by date, reflects its
 * institution's transaction sync state, and refreshes the balance and transactions on demand.
 * Shows an error if the account stops existing.
 *
 * @param accountId The account to show.
 * @param institutionRepository Source of the account, its transactions, and their refresh.
 * @param uiTransformer Converts the account and its transactions into what the screen shows.
 */
class AccountDetailViewModel(
    private val accountId: String,
    private val institutionRepository: InstitutionRepository,
    private val uiTransformer: AccountDetailUiTransformer,
) : ViewModel() {

    /**
     * Mutable backing flow for [uiState].
     */
    private val mutableUiState = MutableStateFlow(AccountDetailUiState())

    /**
     * Observable UI state of the Account detail screen.
     */
    val uiState: StateFlow<AccountDetailUiState> = mutableUiState.asStateFlow()

    init {
        combine(
            flow = institutionRepository.observeAccount(accountId),
            flow2 = institutionRepository.observeTransactions(accountId),
            transform = ::handleAccount,
        ).launchIn(viewModelScope)
    }

    /**
     * Closes the error dialog.
     */
    fun dismissError() =
        mutableUiState.update {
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
            mutableUiState.update {
                it.copy(
                    content = AccountDetailContentData.Error(ACCOUNT_MISSING_MESSAGE),
                )
            }
        } else {
            val title = uiTransformer.toTitle(account)
            val content = uiTransformer.toLoaded(
                account = account,
                transactions = transactions.transactions,
                syncState = transactions.syncState,
            )
            mutableUiState.update {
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
        mutableUiState.update {
            it.copy(
                isRefreshing = true,
            )
        }
        viewModelScope.launch {
            val errorMessage = when (institutionRepository.refreshInstitutions()) {
                is NetworkResult.Success -> null
                is NetworkResult.Failure -> REFRESH_FAILED_MESSAGE
            }
            mutableUiState.update {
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
                    val container = AccountDetailContainer()
                    return AccountDetailViewModel(
                        accountId = accountId,
                        institutionRepository = dataContainer.institutionRepository,
                        uiTransformer = container.uiTransformer,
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

