package com.lucaskivi.cream.screens.institutions

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.InstitutionWithSyncState
import com.lucaskivi.cream.core.institution.model.InstitutionsLoadState
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.screens.institutions.components.AccountItemData
import com.lucaskivi.cream.screens.institutions.components.InstitutionHeaderData
import com.lucaskivi.cream.screens.institutions.components.InstitutionSyncStatus
import com.lucaskivi.cream.screens.institutions.components.InstitutionsContent
import com.lucaskivi.cream.screens.institutions.components.InstitutionsContentData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsDialogData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsListItem
import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter

/**
 * Converts institution domain models into what the Institutions screen shows.
 *
 * @param currencyFormatter Formats account balances for display.
 * @param financialAccountFormatter Formats each account's masked number and type for display.
 */
class InstitutionsUiTransformer(
    private val currencyFormatter: CurrencyFormatter,
    private val financialAccountFormatter: FinancialAccountFormatter,
) {

    /**
     * Returns what an account's entry shows for [account].
     *
     * @param account The account to show.
     */
    private fun toAccountItemData(
        account: FinancialAccount,
    ): AccountItemData {
        val balance = currencyFormatter.format(
            amount = account.balanceCurrent,
            isoCurrencyCode = account.isoCurrencyCode,
        )
        return AccountItemData(
            accountId = account.accountId,
            balance = balance,
            details = financialAccountFormatter.formatDetails(account),
            name = account.displayName,
        )
    }

    /**
     * Returns the dialog asking the user to confirm disconnecting [institution].
     *
     * @param institution The institution to disconnect once confirmed.
     */
    fun toConfirmDisconnect(
        institution: LinkedInstitution,
    ): InstitutionsDialogData.ConfirmDisconnect =
        InstitutionsDialogData.ConfirmDisconnect(
            institution = institution,
            institutionName = institution.institutionName,
        )

    /**
     * Returns what [InstitutionsContent] shows for [loadState]: the list when there are
     * institutions, a progress indicator while the first are loading, and otherwise the empty
     * state. The list and the empty state say so when the last load failed. The list shows that
     * a load is running unless a pull to refresh already shows it.
     *
     * @param loadState Where the linked institutions stand.
     * @param isRefreshing Whether a pull to refresh is in progress.
     */
    fun toContent(
        loadState: InstitutionsLoadState,
        isRefreshing: Boolean,
    ): InstitutionsContentData {
        val isLoadFailed = loadState is InstitutionsLoadState.Failed
        return when {
            loadState.institutions.isNotEmpty() -> {
                val isLoading = loadState is InstitutionsLoadState.Loading && !isRefreshing
                val items = toListItems(
                    institutions = loadState.institutions,
                    isLoadFailed = isLoadFailed,
                )
                InstitutionsContentData.Loaded(
                    isLoading = isLoading,
                    items = items,
                )
            }
            loadState is InstitutionsLoadState.Loading -> InstitutionsContentData.Loading
            else -> InstitutionsContentData.Empty(isLoadFailed)
        }
    }

    /**
     * Returns the message saying [institution] couldn't be disconnected.
     *
     * @param institution The institution that failed to disconnect.
     */
    fun toDisconnectFailedMessage(
        institution: LinkedInstitution,
    ): String =
        "Couldn't disconnect ${institution.institutionName}. Please try again."

    /**
     * Returns what an institution's header shows for [institution] and its [syncState].
     *
     * @param institution The institution to show.
     * @param syncState The institution's transaction sync state.
     */
    private fun toInstitutionHeaderData(
        institution: LinkedInstitution,
        syncState: TransactionSyncState,
    ): InstitutionHeaderData {
        val syncStatus = when (syncState) {
            TransactionSyncState.Idle -> InstitutionSyncStatus.Idle
            TransactionSyncState.Syncing -> InstitutionSyncStatus.Syncing
            is TransactionSyncState.Failed -> InstitutionSyncStatus.Failed
        }
        return InstitutionHeaderData(
            institution = institution,
            itemId = institution.itemId,
            name = institution.institutionName,
            syncStatus = syncStatus,
        )
    }

    /**
     * Returns the screen's list: a notice if the last load failed, then for each institution its
     * header, its accounts, and a divider.
     *
     * @param institutions Every linked institution with its accounts and sync state.
     * @param isLoadFailed Whether the last load failed.
     */
    private fun toListItems(
        institutions: List<InstitutionWithSyncState>,
        isLoadFailed: Boolean,
    ): List<InstitutionsListItem> {
        val notice = if (isLoadFailed) {
            InstitutionsListItem.LoadFailed
        } else {
            null
        }
        val institutionItems = institutions.flatMap { item ->
            val headerData = toInstitutionHeaderData(
                institution = item.institution,
                syncState = item.syncState,
            )
            val header = InstitutionsListItem.Header(headerData)
            val accountItems = item.accounts.map { account ->
                InstitutionsListItem.Account(toAccountItemData(account))
            }
            val divider = InstitutionsListItem.Divider("${item.institution.itemId}-divider")
            listOf(header) + accountItems + divider
        }
        return listOfNotNull(notice) + institutionItems
    }
}
