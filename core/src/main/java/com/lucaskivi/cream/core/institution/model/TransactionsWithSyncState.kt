package com.lucaskivi.cream.core.institution.model

/**
 * An account's cached transactions with the transaction sync state of its institution.
 *
 * @param syncState The transaction sync state of the account's institution.
 * @param transactions The account's transactions, newest first.
 */
data class TransactionsWithSyncState(
    val syncState: TransactionSyncState,
    val transactions: List<Transaction>,
)
