package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.InstitutionsLoadState
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.core.institution.model.TransactionsWithSyncState
import kotlinx.coroutines.flow.Flow

/**
 * Contract for financial-institution data operations exposed to the UI layer.
 *
 * Observe operations read from the local cache and emit updates in real time. Mutating
 * operations talk to the remote backend and write results into the local cache.
 */
interface InstitutionRepository {

    /**
     * Deletes every cached institution, account and transaction, and stops any background work
     * that could write them back. Every institution's sync state resets to
     * [TransactionSyncState.Idle], and the load state [observeInstitutionsWithAccounts] emits
     * resets to [InstitutionsLoadState.Loaded]. The backend is untouched: linked institutions
     * stay linked and repopulate on the next refresh.
     *
     * @return [NetworkResult.Success] on success, or [NetworkResult.Failure] if the local cache
     *   could not be cleared.
     */
    suspend fun clearLocalCache(): NetworkResult<Unit>

    /**
     * Creates a short-lived token that starts the institution-linking UI flow.
     *
     * @return [NetworkResult.Success] with the link token, or [NetworkResult.Failure] if the
     *   remote call fails.
     */
    suspend fun createLinkToken(): NetworkResult<String>

    /**
     * Unlinks the institution identified by [itemId] on the backend, then removes it — along
     * with all its accounts and transactions — from the local cache.
     *
     * @param itemId Identifier of the institution to disconnect.
     * @return [NetworkResult.Success] on success, or [NetworkResult.Failure] if the remote
     *   call fails. The local cache is only mutated on success.
     */
    suspend fun disconnectInstitution(
        itemId: String,
    ): NetworkResult<Unit>

    /**
     * Completes the institution-linking flow by exchanging [publicToken] with the backend, then
     * calling [refreshInstitutions].
     *
     * @param publicToken One-time token produced at the end of the link UI flow.
     * @param institutionId Provider's identifier for the institution the user selected.
     * @param institutionName Human-readable name of the institution the user selected.
     * @return [NetworkResult.Success] on success, or [NetworkResult.Failure] if either the
     *   token exchange or the refresh fails.
     */
    suspend fun linkInstitution(
        publicToken: String,
        institutionId: String,
        institutionName: String,
    ): NetworkResult<Unit>

    /**
     * Emits the financial account identified by [accountId], or null if none exists.
     * Re-emits whenever that account's row changes locally.
     *
     * @param accountId The account to observe.
     */
    fun observeAccount(
        accountId: String,
    ): Flow<FinancialAccount?>

    /**
     * Emits the load state of the linked institutions, with every cached institution, its
     * accounts and its transaction sync state. Re-emits whenever any of them changes.
     */
    fun observeInstitutionsWithAccounts(): Flow<InstitutionsLoadState>

    /**
     * Emits all transactions for [accountId], ordered newest-first, with the transaction sync
     * state of the account's institution. Re-emits whenever any transaction for that account
     * changes locally, or the institution's sync state changes.
     *
     * The sync state is [TransactionSyncState.Syncing] while a sync of the institution is in
     * flight. When it ends the state becomes [TransactionSyncState.Idle] on success or
     * cancellation, or [TransactionSyncState.Failed] on failure. An institution that hasn't synced since launch
     * is [TransactionSyncState.Idle], and [clearLocalCache] resets every institution to
     * [TransactionSyncState.Idle]. The state is always [TransactionSyncState.Idle] if
     * [accountId] doesn't exist when collection starts.
     *
     * @param accountId The account whose transactions to observe.
     */
    fun observeTransactions(
        accountId: String,
    ): Flow<TransactionsWithSyncState>

    /**
     * Fetches the linked institutions and replaces the cached ones, then syncs each one's
     * transactions in the background. Calls made while one is running share its result.
     *
     * @return [NetworkResult.Success] once cached, [NetworkResult.Failure] otherwise.
     */
    suspend fun refreshInstitutions(): NetworkResult<Unit>

    /**
     * Starts refreshing the linked institutions without waiting for the result. Its progress
     * shows in [observeInstitutionsWithAccounts].
     */
    fun refreshInstitutionsAsync()
}
