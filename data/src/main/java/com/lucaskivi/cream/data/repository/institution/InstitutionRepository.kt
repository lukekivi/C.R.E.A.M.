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
     * Clears all locally cached institution data. The backend is untouched: linked
     * institutions stay linked and repopulate on the next refresh.
     *
     * A running refresh and every running transaction sync are cancelled first, so none can write
     * data back afterwards. Then every institution's sync state resets to
     * [TransactionSyncState.Idle], and the load state [observeInstitutionsWithAccounts] emits
     * resets to [InstitutionsLoadState.Loading] until the next refresh ends.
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
     * Emits the load state of the linked institutions, carrying the full cached list, each with
     * its financial accounts and transaction sync state. Re-emits whenever any institution or
     * account row changes locally, any institution's sync state changes, or the load state
     * changes.
     *
     * The state is [InstitutionsLoadState.Loading] while a [refreshInstitutions] runs, whoever
     * started it, and before the first one ends, since one starts as soon as a user signs in. When
     * it ends the state becomes [InstitutionsLoadState.Loaded] on success or cancellation, or
     * [InstitutionsLoadState.Failed] on failure. The cached institutions stay in every state.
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
     * Fetches the full institution and account list from the backend and makes the local cache
     * match it, then syncs every institution's transactions in the background. Institutions and
     * accounts the backend no longer returns are removed from the cache with everything they own.
     *
     * The syncs outlive the caller and aren't awaited. Their progress and outcome are reported
     * only through the sync state that [observeInstitutionsWithAccounts] and
     * [observeTransactions] emit. At most one sync runs per institution: an institution already
     * syncing isn't synced again.
     *
     * At most one refresh runs at a time. A call made while one is running waits for it and
     * returns its result instead of starting another. Cancelling a caller only stops its wait:
     * the refresh carries on for everyone else.
     *
     * @return [NetworkResult.Success] once the list is written, or [NetworkResult.Failure] if
     *   the remote call or a local write fails, or the refresh is cancelled by [clearLocalCache].
     */
    suspend fun refreshInstitutions(): NetworkResult<Unit>
}
