package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.institution.model.InstitutionWithSyncState
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.core.institution.model.TransactionsWithSyncState

/**
 * Combines cached institution data with sync state into the models [InstitutionRepository]
 * exposes.
 */
internal class InstitutionRepositoryTransformer {

    /**
     * Pairs [linked] and its accounts with [syncState].
     *
     * @param linked A cached institution with its accounts.
     * @param syncState The transaction sync state of [linked].
     */
    fun toInstitutionWithSyncState(
        linked: LinkedInstitutionWithAccounts,
        syncState: TransactionSyncState,
    ): InstitutionWithSyncState =
        InstitutionWithSyncState(
            accounts = linked.accounts,
            institution = linked.institution,
            syncState = syncState,
        )

    /**
     * Pairs [transactions] with [syncState].
     *
     * @param transactions The cached transactions of one account.
     * @param syncState The transaction sync state of that account's institution.
     */
    fun toTransactionsWithSyncState(
        transactions: List<Transaction>,
        syncState: TransactionSyncState,
    ): TransactionsWithSyncState =
        TransactionsWithSyncState(
            syncState = syncState,
            transactions = transactions,
        )
}
