package com.lucaskivi.cream.institution

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Contract for local financial-institution data operations.
 */
interface InstitutionLocalDataSource {

    /**
     * Deletes every account whose ID isn't in [accountIds], along with its transactions.
     *
     * @param accountIds IDs of the accounts to keep.
     */
    suspend fun deleteAccountsExcept(
        accountIds: List<String>,
    )

    /**
     * Deletes every institution along with all of their accounts, transactions, and stored
     * transaction cursors, leaving the local cache empty.
     */
    suspend fun deleteAllInstitutions()

    /**
     * Deletes the institution identified by [itemId] and, via cascade, all of its accounts and
     * their transactions.
     *
     * @param itemId The institution to delete.
     */
    suspend fun deleteInstitution(
        itemId: String,
    )

    /**
     * Deletes every institution whose item ID isn't in [itemIds], along with all of its accounts
     * and their transactions.
     *
     * @param itemIds Item IDs of the institutions to keep.
     */
    suspend fun deleteInstitutionsExcept(
        itemIds: List<String>,
    )

    /**
     * Deletes every transaction whose ID appears in [transactionIds].
     *
     * @param transactionIds IDs of the transactions to delete.
     */
    suspend fun deleteTransactions(
        transactionIds: List<String>,
    )

    /**
     * Returns the stored transaction sync cursor for [itemId], or null if transactions have
     * never been synced for that institution.
     *
     * @param itemId The institution whose cursor to retrieve.
     */
    suspend fun getTransactionCursor(
        itemId: String,
    ): String?

    /**
     * Emits the financial account with the given [accountId], or null if none exists.
     *
     * @param accountId The account to observe.
     */
    fun observeAccount(
        accountId: String,
    ): Flow<FinancialAccount?>

    /**
     * Emits the full list of linked institutions, each paired with its financial accounts.
     */
    fun observeInstitutionsWithAccounts(): Flow<List<LinkedInstitutionWithAccounts>>

    /**
     * Emits all transactions for [accountId], ordered newest-first.
     *
     * @param accountId The account whose transactions to observe.
     */
    fun observeTransactions(
        accountId: String,
    ): Flow<List<Transaction>>

    /**
     * Persists [cursor] as the transaction sync cursor for the institution identified by [itemId].
     *
     * @param itemId The institution whose cursor to update.
     * @param cursor Opaque cursor string from the last successful sync.
     */
    suspend fun saveTransactionCursor(
        itemId: String,
        cursor: String,
    )

    /**
     * Inserts or replaces each account in [accounts].
     *
     * @param accounts Accounts to upsert.
     */
    suspend fun upsertAccounts(
        accounts: List<FinancialAccount>,
    )

    /**
     * Inserts or updates each institution in [institutions] without touching the stored
     * transaction cursor. New rows receive a null cursor; existing rows keep their cursor.
     *
     * @param institutions Institutions to upsert.
     */
    suspend fun upsertInstitutions(
        institutions: List<LinkedInstitution>,
    )

    /**
     * Inserts or replaces each transaction in [transactions].
     *
     * @param transactions Transactions to upsert.
     */
    suspend fun upsertTransactions(
        transactions: List<Transaction>,
    )
}
