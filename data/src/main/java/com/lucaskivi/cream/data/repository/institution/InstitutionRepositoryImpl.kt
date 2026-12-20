package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.CreamDispatchers
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.catching
import com.lucaskivi.cream.core.flatMap
import com.lucaskivi.cream.core.onSuccess
import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.InstitutionWithSyncState
import com.lucaskivi.cream.core.institution.model.InstitutionsLoadState
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.core.institution.model.TransactionsWithSyncState
import com.lucaskivi.cream.institution.InstitutionLocalDataSource
import com.lucaskivi.cream.institution.InstitutionRemoteDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job

/**
 * Production implementation of [InstitutionRepository].
 *
 * @param dispatchers Dispatchers to run transaction syncs on.
 * @param localDataSource Source for on-device cached institution data.
 * @param remoteDataSource Source for network-fetched institution data.
 * @param transformer Combines cached institution data with sync state into the models this
 *   repository exposes.
 */
class InstitutionRepositoryImpl internal constructor(
    dispatchers: CreamDispatchers,
    private val localDataSource: InstitutionLocalDataSource,
    private val remoteDataSource: InstitutionRemoteDataSource,
    private val transformer: InstitutionRepositoryTransformer,
) : InstitutionRepository {

    /**
     * The refresh currently running, or null if none is. At most one runs at a time, so an older
     * list can't prune an institution a newer refresh just wrote. Guarded by [refreshLock].
     */
    private var inFlightRefresh: Deferred<NetworkResult<Unit>>? = null

    /**
     * The sync currently running for each item id. At most one runs per item, so two
     * read-cursor → apply → save-cursor sequences never interleave. Guarded by its own lock.
     */
    private val inFlightSyncs = HashMap<String, Deferred<NetworkResult<Unit>>>()

    /**
     * Runs every transaction sync, so a sync outlives the screen that started it. A supervisor,
     * so one failed sync doesn't cancel the others.
     */
    private val coroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /**
     * Guards [inFlightRefresh].
     */
    private val refreshLock = Any()

    /**
     * Where the latest refresh stands, whoever started it. [RefreshStatus.Loading] only while one
     * runs.
     */
    private val refreshStatus = MutableStateFlow<RefreshStatus>(RefreshStatus.Loaded)

    /**
     * Sync state per item id. An absent item is [TransactionSyncState.Idle], so idle items are
     * removed rather than stored.
     */
    private val syncStates = MutableStateFlow<Map<String, TransactionSyncState>>(emptyMap())

    override suspend fun clearLocalCache(): NetworkResult<Unit> {
        // Cancel before deleting, so a refresh or sync finishing late can't write the previous
        // user's data back. The refresh goes first, so it can't start a sync after the rest are
        // cancelled.
        synchronized(refreshLock) { inFlightRefresh }?.cancelAndJoin()
        coroutineScope.coroutineContext.job.children
            .toList()
            .forEach { it.cancelAndJoin() }
        syncStates.value = emptyMap()
        refreshStatus.value = RefreshStatus.Loaded
        return catching { localDataSource.deleteAllInstitutions() }
    }

    override suspend fun createLinkToken(): NetworkResult<String> =
        remoteDataSource.createLinkToken()

    override suspend fun disconnectInstitution(
        itemId: String,
    ): NetworkResult<Unit> =
        remoteDataSource
            .disconnectInstitution(itemId)
            .onSuccess { localDataSource.deleteInstitution(itemId) }

    /**
     * Fetches the institution list and makes the local cache match it, then starts a sync of
     * every listed institution. Never throws except on cancellation, so a failed write reaches
     * every caller sharing the refresh as a failure.
     */
    private suspend fun fetchAndApplyInstitutions(): NetworkResult<Unit> =
        remoteDataSource
            .listInstitutions()
            .flatMap { institutions ->
                catching {
                    val linked = institutions.map { it.institution }
                    val accounts = institutions.flatMap { it.accounts }
                    localDataSource.deleteInstitutionsExcept(linked.map { it.itemId })
                    localDataSource.upsertInstitutions(linked)
                    localDataSource.deleteAccountsExcept(accounts.map { it.accountId })
                    localDataSource.upsertAccounts(accounts)
                    // Transactions reference accounts, so syncs start only once the accounts are
                    // written.
                    institutions.forEach { startSync(it.institution.itemId) }
                }
            }

    /**
     * Fetches the transaction delta since the stored cursor and applies it locally. Never throws
     * except on cancellation: syncs run in the background, where an uncaught throw would
     * crash the app.
     *
     * @param itemId Identifier of the institution to sync.
     */
    private suspend fun fetchAndApplyTransactions(
        itemId: String,
    ): NetworkResult<Unit> =
        catching { localDataSource.getTransactionCursor(itemId) }
            .flatMap { cursor ->
                remoteDataSource.syncTransactions(
                    itemId = itemId,
                    cursor = cursor,
                )
            }
            .flatMap { delta ->
                catching {
                    localDataSource.upsertTransactions(delta.added + delta.modified)
                    localDataSource.deleteTransactions(delta.removedIds)
                    localDataSource.saveTransactionCursor(
                        itemId = itemId,
                        cursor = delta.nextCursor,
                    )
                }
            }

    /**
     * Records [refresh] ending: the next call starts a fresh refresh, and the status becomes
     * [RefreshStatus.Loaded] on success or cancellation, or [RefreshStatus.Failed] on a failed
     * result or an unexpected throw.
     *
     * @param refresh The refresh that ended.
     * @param cause Why the refresh was cancelled or threw, or null if it completed normally.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun finishRefresh(
        refresh: Deferred<NetworkResult<Unit>>,
        cause: Throwable?,
    ) {
        synchronized(refreshLock) {
            inFlightRefresh = null
            refreshStatus.value = when (cause) {
                null -> {
                    refresh
                        .getCompleted()
                        .toRefreshStatus()
                }
                is CancellationException -> RefreshStatus.Loaded
                else -> RefreshStatus.Failed(cause)
            }
        }
    }

    /**
     * Records [sync] of [itemId] ending: the next call starts a fresh sync, and the item becomes
     * [TransactionSyncState.Idle] on success or cancellation, or [TransactionSyncState.Failed]
     * on a failed result or an unexpected throw.
     *
     * @param itemId Identifier of the institution whose sync ended.
     * @param sync The sync that ended.
     * @param cause Why the sync was cancelled or threw, or null if it completed normally.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun finishSync(
        itemId: String,
        sync: Deferred<NetworkResult<Unit>>,
        cause: Throwable?,
    ) {
        synchronized(inFlightSyncs) {
            inFlightSyncs.remove(itemId)
            val outcome = when (cause) {
                null -> {
                    sync
                        .getCompleted()
                        .toSyncOutcome()
                }
                is CancellationException -> TransactionSyncState.Idle
                else -> TransactionSyncState.Failed(cause)
            }
            syncStates.update { states ->
                if (outcome == TransactionSyncState.Idle) {
                    states - itemId
                } else {
                    states + (itemId to outcome)
                }
            }
        }
    }

    override suspend fun linkInstitution(
        publicToken: String,
        institutionId: String,
        institutionName: String,
    ): NetworkResult<Unit> =
        remoteDataSource
            .exchangePublicToken(
                publicToken = publicToken,
                institutionId = institutionId,
                institutionName = institutionName,
            )
            .flatMap { refreshInstitutions() }

    override fun observeAccount(
        accountId: String,
    ): Flow<FinancialAccount?> =
        localDataSource.observeAccount(accountId)

    override fun observeInstitutionsWithAccounts(): Flow<InstitutionsLoadState> =
        combine(
            flow = localDataSource.observeInstitutionsWithAccounts(),
            flow2 = syncStates,
            flow3 = refreshStatus,
        ) { institutions, states, status ->
            val withSyncStates = institutions.map { linked ->
                transformer.toInstitutionWithSyncState(
                    linked = linked,
                    syncState = states.syncStateOf(linked.institution.itemId),
                )
            }
            status.toLoadState(withSyncStates)
        }.distinctUntilChanged()

    override fun observeTransactions(
        accountId: String,
    ): Flow<TransactionsWithSyncState> =
        flow {
            // An account never moves to another institution, so its item id is read once.
            val itemId = localDataSource
                .observeAccount(accountId)
                .first()
                ?.itemId
            val syncState = if (itemId == null) {
                flowOf(TransactionSyncState.Idle)
            } else {
                syncStates.map { states -> states.syncStateOf(itemId) }
            }
            val updates = combine(
                flow = localDataSource.observeTransactions(accountId),
                flow2 = syncState,
            ) { transactions, state ->
                transformer.toTransactionsWithSyncState(
                    transactions = transactions,
                    syncState = state,
                )
            }
            emitAll(updates)
        }.distinctUntilChanged()

    override suspend fun refreshInstitutions(): NetworkResult<Unit> {
        val refresh = runningRefresh()
        // Awaited, not owned: cancelling this caller leaves the refresh running for the others.
        return try {
            refresh.await()
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            NetworkResult.Failure(e)
        }
    }

    override fun refreshInstitutionsAsync() {
        runningRefresh()
    }

    /**
     * Returns the refresh currently running, starting one if none is.
     */
    private fun runningRefresh(): Deferred<NetworkResult<Unit>> {
        val refresh = synchronized(refreshLock) {
            inFlightRefresh ?: startRefresh()
        }
        refresh.start()
        return refresh
    }

    /**
     * Registers a new refresh as the running one and returns it, not yet started. Called only
     * while holding [refreshLock].
     */
    private fun startRefresh(): Deferred<NetworkResult<Unit>> {
        // Lazy, so it's registered before it can run, and its completion handler always finds it.
        val refresh = coroutineScope.async(start = CoroutineStart.LAZY) {
            fetchAndApplyInstitutions()
        }
        refresh.invokeOnCompletion { cause ->
            finishRefresh(
                refresh = refresh,
                cause = cause,
            )
        }
        inFlightRefresh = refresh
        refreshStatus.value = RefreshStatus.Loading
        return refresh
    }

    /**
     * Starts syncing [itemId]'s transactions unless a sync of it is already running, marking it
     * [TransactionSyncState.Syncing].
     *
     * @param itemId Identifier of the institution to sync.
     */
    private fun startSync(
        itemId: String,
    ) {
        val sync = synchronized(inFlightSyncs) {
            inFlightSyncs.getOrPut(itemId) {
                // Lazy, so it's registered before it can run, and its completion handler always
                // finds it.
                val started = coroutineScope.async(start = CoroutineStart.LAZY) {
                    fetchAndApplyTransactions(itemId)
                }
                started.invokeOnCompletion { cause ->
                    finishSync(
                        itemId = itemId,
                        sync = started,
                        cause = cause,
                    )
                }
                syncStates.update { states -> states + (itemId to TransactionSyncState.Syncing) }
                started
            }
        }
        sync.start()
    }

    /**
     * Returns the sync state of [itemId]: [TransactionSyncState.Idle] if it has no entry.
     *
     * @param itemId Identifier of the institution.
     */
    private fun Map<String, TransactionSyncState>.syncStateOf(
        itemId: String,
    ): TransactionSyncState =
        this[itemId] ?: TransactionSyncState.Idle

    /**
     * Returns the load state this status gives [institutions].
     *
     * @param institutions The cached institutions, each with its sync state.
     */
    private fun RefreshStatus.toLoadState(
        institutions: List<InstitutionWithSyncState>,
    ): InstitutionsLoadState =
        when (this) {
            is RefreshStatus.Failed -> {
                InstitutionsLoadState.Failed(
                    cause = this.cause,
                    institutions = institutions,
                )
            }
            RefreshStatus.Loaded -> InstitutionsLoadState.Loaded(institutions)
            RefreshStatus.Loading -> InstitutionsLoadState.Loading(institutions)
        }

    /**
     * Returns the status this refresh result leaves the institutions in.
     */
    private fun NetworkResult<Unit>.toRefreshStatus(): RefreshStatus =
        when (this) {
            is NetworkResult.Success -> RefreshStatus.Loaded
            is NetworkResult.Failure -> RefreshStatus.Failed(this.cause)
        }

    /**
     * Returns the sync state this sync result leaves an item in.
     */
    private fun NetworkResult<Unit>.toSyncOutcome(): TransactionSyncState =
        when (this) {
            is NetworkResult.Success -> TransactionSyncState.Idle
            is NetworkResult.Failure -> TransactionSyncState.Failed(this.cause)
        }

    /**
     * Where the latest refresh stands, without the institutions it applies to.
     */
    private sealed interface RefreshStatus {

        /**
         * No refresh is running, and the last one failed.
         *
         * @param cause Why the last refresh failed.
         */
        data class Failed(
            val cause: Throwable,
        ) : RefreshStatus

        /**
         * No refresh is running, and the last one didn't fail.
         */
        data object Loaded : RefreshStatus

        /**
         * A refresh is running.
         */
        data object Loading : RefreshStatus
    }
}
