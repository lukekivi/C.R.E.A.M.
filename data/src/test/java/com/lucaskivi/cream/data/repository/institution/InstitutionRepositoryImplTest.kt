package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.CreamDispatchers
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.InstitutionWithSyncState
import com.lucaskivi.cream.core.institution.model.InstitutionsLoadState
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.core.institution.model.TransactionsWithSyncState
import com.lucaskivi.cream.institution.InstitutionLocalDataSource
import com.lucaskivi.cream.institution.InstitutionRemoteDataSource
import com.lucaskivi.cream.institution.model.TransactionDelta
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.excludeRecords
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class InstitutionRepositoryImplTest {

    private val chase = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1")
    private val chaseWithAccounts = LinkedInstitutionWithAccounts(accounts = emptyList(), institution = chase)
    private val cachedChase = listOf(chaseWithAccounts)
    private val idleChase = listOf(
        transformedInstitution(linked = chaseWithAccounts, syncState = TransactionSyncState.Idle),
    )
    private val local: InstitutionLocalDataSource = mockk(relaxed = true)
    private val remote: InstitutionRemoteDataSource = mockk()
    private val testScope = TestScope()
    private val transformer: InstitutionRepositoryTransformer = mockk()
    private val repo = InstitutionRepositoryImpl(
        dispatchers = CreamDispatchers(
            default = StandardTestDispatcher(testScope.testScheduler),
        ),
        localDataSource = local,
        remoteDataSource = remote,
        transformer = transformer,
    )

    @BeforeEach
    fun setUp() {
        every {
            transformer.toInstitutionWithSyncState(linked = any(), syncState = any())
        } answers { transformedInstitution(linked = firstArg(), syncState = secondArg()) }
        every {
            transformer.toTransactionsWithSyncState(transactions = any(), syncState = any())
        } answers { transformedTransactions(transactions = firstArg(), syncState = secondArg()) }
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(
            remote,
            local,
            transformer,
        )
    }

    @Nested
    inner class ClearLocalCache {

        @Test
        fun `cancels a running refresh, which then writes nothing`() = testScope.runTest {
            // Setup
            val gate = CompletableDeferred<NetworkResult<List<LinkedInstitutionWithAccounts>>>()
            coEvery { remote.listInstitutions() } coAnswers { gate.await() }
            val refresh = async { repo.refreshInstitutions() }
            runCurrent()

            // Test
            repo.clearLocalCache()
            gate.complete(NetworkResult.Success(cachedChase))
            runCurrent()
            val result = refresh.await()

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            assertInstanceOf(CancellationException::class.java, (result as NetworkResult.Failure).cause)
            coVerify(exactly = 0) {
                local.deleteInstitutionsExcept(any())
                local.upsertInstitutions(any())
                local.deleteAccountsExcept(any())
                local.upsertAccounts(any())
            }
            coVerify {
                remote.listInstitutions()
                local.deleteAllInstitutions()
            }
        }

        @Test
        fun `cancels a running sync before deleting`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val gate = CompletableDeferred<NetworkResult<TransactionDelta>>()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } coAnswers { gate.await() }
            val expected = NetworkResult.Success(Unit)

            // Test
            refreshAndSync()
            val result = repo.clearLocalCache()
            gate.complete(NetworkResult.Success(transactionDelta()))
            runCurrent()
            val state = syncStateOf("item1")

            // Verify
            assertEquals(expected, result)
            assertEquals(TransactionSyncState.Idle, state)
            verifyRefreshed(institutions)
            coVerify(exactly = 0) {
                local.upsertTransactions(any())
                local.deleteTransactions(any())
                local.saveTransactionCursor(itemId = any(), cursor = any())
            }
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.deleteAllInstitutions()
            }
        }

        @Test
        fun `deletes all institutions locally without calling remote`() = testScope.runTest {
            // Setup
            val expected = NetworkResult.Success(Unit)

            // Test
            val result = repo.clearLocalCache()

            // Verify
            assertEquals(expected, result)
            coVerify { local.deleteAllInstitutions() }
        }

        @Test
        fun `ends a sync Idle, not Failed, when it's cancelled during a local write`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Success(delta)
            coEvery { local.upsertTransactions(any()) } coAnswers { awaitCancellation() }

            // Test
            refreshAndSync()
            repo.clearLocalCache()
            val state = syncStateOf("item1")

            // Verify
            assertEquals(TransactionSyncState.Idle, state)
            verifyRefreshed(institutions)
            coVerify(exactly = 0) { local.saveTransactionCursor(itemId = any(), cursor = any()) }
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteAllInstitutions()
            }
        }

        @Test
        fun `resets a Failed item to Idle`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val error = RuntimeException("remote error")
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Failure(error)
            val expectedBeforeClear = TransactionSyncState.Failed(error)

            // Test
            refreshAndSync()
            val stateBeforeClear = syncStateOf("item1")
            repo.clearLocalCache()
            val stateAfterClear = syncStateOf("item1")

            // Verify
            assertEquals(expectedBeforeClear, stateBeforeClear)
            assertEquals(TransactionSyncState.Idle, stateAfterClear)
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.deleteAllInstitutions()
            }
        }

        @Test
        fun `resets the load state to Loaded`() = testScope.runTest {
            // Setup
            val states = collectLoadStates()
            val error = RuntimeException("remote error")
            coEvery { remote.listInstitutions() } returns NetworkResult.Failure(error)
            val expected = listOf(
                InstitutionsLoadState.Loaded(idleChase),
                InstitutionsLoadState.Loading(idleChase),
                InstitutionsLoadState.Failed(cause = error, institutions = idleChase),
                InstitutionsLoadState.Loaded(idleChase),
            )

            // Test
            repo.refreshInstitutions()
            repo.clearLocalCache()

            // Verify
            assertEquals(expected, states)
            verify {
                local.observeInstitutionsWithAccounts()
                transformer.toInstitutionWithSyncState(
                    linked = chaseWithAccounts,
                    syncState = TransactionSyncState.Idle,
                )
            }
            coVerify {
                remote.listInstitutions()
                local.deleteAllInstitutions()
            }
        }

        @Test
        fun `returns failure when the local delete throws`() = testScope.runTest {
            // Setup
            val error = RuntimeException("disk error")
            coEvery { local.deleteAllInstitutions() } throws error
            val expected = NetworkResult.Failure(error)

            // Test
            val result = repo.clearLocalCache()

            // Verify
            assertEquals(expected, result)
            coVerify { local.deleteAllInstitutions() }
        }
    }

    @Nested
    inner class CreateLinkToken {

        @Test
        fun `delegates to remote`() = testScope.runTest {
            // Setup
            val expected = NetworkResult.Success("lt-abc")
            coEvery { remote.createLinkToken() } returns expected

            // Test
            val result = repo.createLinkToken()

            // Verify
            assertEquals(expected, result)
            coVerify { remote.createLinkToken() }
        }
    }

    @Nested
    inner class DisconnectInstitution {

        @Test
        fun `calls remote then deletes locally`() = testScope.runTest {
            // Setup
            coEvery { remote.disconnectInstitution("item1") } returns NetworkResult.Success(Unit)

            // Test
            val result = repo.disconnectInstitution("item1")

            // Verify
            assertInstanceOf(NetworkResult.Success::class.java, result)
            coVerify {
                remote.disconnectInstitution("item1")
                local.deleteInstitution("item1")
            }
        }

        @Test
        fun `returns failure and skips local delete when remote fails`() = testScope.runTest {
            // Setup
            val error = RuntimeException("remote error")
            coEvery { remote.disconnectInstitution("item1") } returns NetworkResult.Failure(error)

            // Test
            val result = repo.disconnectInstitution("item1")

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            coVerify(exactly = 0) { local.deleteInstitution(any()) }
            coVerify { remote.disconnectInstitution("item1") }
        }
    }

    @Nested
    inner class LinkInstitution {

        @Test
        fun `refreshes once the public token is exchanged`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            coEvery {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            } returns NetworkResult.Success(institutions[0])
            coEvery {
                remote.syncTransactions(itemId = "item1", cursor = null)
            } returns NetworkResult.Success(transactionDelta())
            val expected = NetworkResult.Success(Unit)

            // Test
            val result = repo.linkInstitution(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            runCurrent()

            // Verify
            assertEquals(expected, result)
            coVerify {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            }
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(any())
                local.deleteTransactions(any())
                local.saveTransactionCursor(itemId = "item1", cursor = any())
            }
        }

        @Test
        fun `returns failure and doesn't refresh when exchangePublicToken fails`() = testScope.runTest {
            // Setup
            val error = RuntimeException("network error")
            coEvery {
                remote.exchangePublicToken(publicToken = any(), institutionId = any(), institutionName = any())
            } returns NetworkResult.Failure(error)
            val expected = NetworkResult.Failure(error)

            // Test
            val result = repo.linkInstitution(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            runCurrent()

            // Verify
            assertEquals(expected, result)
            coVerify(exactly = 0) { remote.listInstitutions() }
            coVerify {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            }
        }

        @Test
        fun `returns failure when the refresh fails`() = testScope.runTest {
            // Setup
            coEvery {
                remote.exchangePublicToken(publicToken = any(), institutionId = any(), institutionName = any())
            } returns NetworkResult.Success(
                LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1"),
            )
            val error = RuntimeException("server error")
            coEvery { remote.listInstitutions() } returns NetworkResult.Failure(error)
            val expected = NetworkResult.Failure(error)

            // Test
            val result = repo.linkInstitution(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            runCurrent()

            // Verify
            assertEquals(expected, result)
            coVerify {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
                remote.listInstitutions()
            }
        }
    }

    @Nested
    inner class ObserveAccount {

        @Test
        fun `delegates to local`() = testScope.runTest {
            // Setup
            val account = financialAccount()
            every { local.observeAccount("acc1") } returns flowOf(account)

            // Test
            val observed = repo
                .observeAccount("acc1")
                .first()

            // Verify
            assertEquals(account, observed)
            verify { local.observeAccount("acc1") }
        }
    }

    @Nested
    inner class ObserveInstitutionsWithAccounts {

        @Test
        fun `is Failed with the cached institutions when a refresh fails`() = testScope.runTest {
            // Setup
            val states = collectLoadStates()
            val error = RuntimeException("remote error")
            coEvery { remote.listInstitutions() } returns NetworkResult.Failure(error)
            val expected = listOf(
                InstitutionsLoadState.Loaded(idleChase),
                InstitutionsLoadState.Loading(idleChase),
                InstitutionsLoadState.Failed(cause = error, institutions = idleChase),
            )

            // Test
            repo.refreshInstitutions()

            // Verify
            assertEquals(expected, states)
            verify {
                local.observeInstitutionsWithAccounts()
                transformer.toInstitutionWithSyncState(
                    linked = chaseWithAccounts,
                    syncState = TransactionSyncState.Idle,
                )
            }
            coVerify { remote.listInstitutions() }
        }

        @Test
        fun `is Loaded with the cached institutions before any refresh`() = testScope.runTest {
            // Setup
            val expected = listOf(InstitutionsLoadState.Loaded(idleChase))

            // Test
            val states = collectLoadStates()

            // Verify
            assertEquals(expected, states)
            verify {
                local.observeInstitutionsWithAccounts()
                transformer.toInstitutionWithSyncState(
                    linked = chaseWithAccounts,
                    syncState = TransactionSyncState.Idle,
                )
            }
        }

        @Test
        fun `is Loading while a refresh runs, then Loaded once it succeeds`() = testScope.runTest {
            // Setup
            val states = collectLoadStates()
            val gate = CompletableDeferred<NetworkResult<List<LinkedInstitutionWithAccounts>>>()
            coEvery { remote.listInstitutions() } coAnswers { gate.await() }
            val expectedWhileRefreshing = listOf(
                InstitutionsLoadState.Loaded(idleChase),
                InstitutionsLoadState.Loading(idleChase),
            )
            val expected = expectedWhileRefreshing + InstitutionsLoadState.Loaded(idleChase)

            // Test
            val refresh = async { repo.refreshInstitutions() }
            runCurrent()
            val statesWhileRefreshing = states.toList()
            gate.complete(NetworkResult.Success(emptyList()))
            refresh.await()

            // Verify
            assertEquals(expectedWhileRefreshing, statesWhileRefreshing)
            assertEquals(expected, states)
            verify {
                local.observeInstitutionsWithAccounts()
                transformer.toInstitutionWithSyncState(
                    linked = chaseWithAccounts,
                    syncState = TransactionSyncState.Idle,
                )
            }
            verifyRefreshed(emptyList())
        }

        @Test
        fun `pairs each institution with its live sync state`() = testScope.runTest {
            // Setup
            val amex = LinkedInstitution(institutionId = "ins_10", institutionName = "Amex", itemId = "item2")
            val linkedChase = LinkedInstitutionWithAccounts(accounts = listOf(financialAccount()), institution = chase)
            val linkedAmex = LinkedInstitutionWithAccounts(accounts = emptyList(), institution = amex)
            every { local.observeInstitutionsWithAccounts() } returns flowOf(listOf(linkedChase, linkedAmex))
            val emissions = mutableListOf<List<InstitutionWithSyncState>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                repo
                    .observeInstitutionsWithAccounts()
                    .map { it.institutions }
                    .distinctUntilChanged()
                    .toList(emissions)
            }
            val institutions = stubInstitutions("item1")
            val gate = CompletableDeferred<NetworkResult<TransactionDelta>>()
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } coAnswers { gate.await() }
            val expected = listOf(
                TransactionSyncState.Idle,
                TransactionSyncState.Syncing,
                TransactionSyncState.Idle,
            ).map { chaseState ->
                listOf(
                    transformedInstitution(linked = linkedChase, syncState = chaseState),
                    transformedInstitution(linked = linkedAmex, syncState = TransactionSyncState.Idle),
                )
            }

            // Test
            refreshAndSync()
            gate.complete(NetworkResult.Success(delta))
            runCurrent()

            // Verify
            assertEquals(expected, emissions)
            verify {
                local.observeInstitutionsWithAccounts()
                transformer.toInstitutionWithSyncState(linked = linkedChase, syncState = TransactionSyncState.Idle)
                transformer.toInstitutionWithSyncState(linked = linkedAmex, syncState = TransactionSyncState.Idle)
                transformer.toInstitutionWithSyncState(
                    linked = linkedChase,
                    syncState = TransactionSyncState.Syncing,
                )
            }
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = delta.nextCursor)
            }
        }
    }

    @Nested
    inner class ObserveTransactions {

        @Test
        fun `is Idle when the account doesn't exist`() = testScope.runTest {
            // Setup
            val transactions = listOf(transaction())
            every { local.observeAccount("acc1") } returns flowOf(null)
            every { local.observeTransactions("acc1") } returns flowOf(transactions)
            val expected = transformedTransactions(transactions = transactions, syncState = TransactionSyncState.Idle)

            // Test
            val observed = repo
                .observeTransactions("acc1")
                .first()

            // Verify
            assertEquals(expected, observed)
            verify {
                local.observeAccount("acc1")
                local.observeTransactions("acc1")
                transformer.toTransactionsWithSyncState(
                    transactions = transactions,
                    syncState = TransactionSyncState.Idle,
                )
            }
        }

        @Test
        fun `pairs the transactions with the account's institution's live sync state`() = testScope.runTest {
            // Setup
            val transactions = listOf(transaction())
            every { local.observeAccount("acc1") } returns flowOf(financialAccount())
            every { local.observeTransactions("acc1") } returns flowOf(transactions)
            val emissions = mutableListOf<TransactionsWithSyncState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                repo
                    .observeTransactions("acc1")
                    .toList(emissions)
            }
            val institutions = stubInstitutions("item1")
            val error = RuntimeException("remote error")
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Failure(error)
            val expected = listOf(
                TransactionSyncState.Idle,
                TransactionSyncState.Syncing,
                TransactionSyncState.Failed(error),
            ).map { syncState -> transformedTransactions(transactions = transactions, syncState = syncState) }

            // Test
            refreshAndSync()

            // Verify
            assertEquals(expected, emissions)
            verify {
                local.observeAccount("acc1")
                local.observeTransactions("acc1")
                transformer.toTransactionsWithSyncState(
                    transactions = transactions,
                    syncState = TransactionSyncState.Idle,
                )
                transformer.toTransactionsWithSyncState(
                    transactions = transactions,
                    syncState = TransactionSyncState.Syncing,
                )
                transformer.toTransactionsWithSyncState(
                    transactions = transactions,
                    syncState = TransactionSyncState.Failed(error),
                )
            }
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
        }
    }

    @Nested
    inner class RefreshInstitutions {

        @Test
        fun `doesn't start a second sync of an institution that's still syncing`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val gate = CompletableDeferred<NetworkResult<TransactionDelta>>()
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } coAnswers { gate.await() }

            // Test
            refreshAndSync()
            refreshAndSync()
            gate.complete(NetworkResult.Success(delta))
            runCurrent()

            // Verify
            verifyRefreshed(
                institutions = institutions,
                times = 2,
            )
            coVerify(exactly = 1) {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = delta.nextCursor)
            }
        }

        @Test
        fun `keeps running for the other callers when one is cancelled`() = testScope.runTest {
            // Setup
            val gate = CompletableDeferred<NetworkResult<List<LinkedInstitutionWithAccounts>>>()
            coEvery { remote.listInstitutions() } coAnswers { gate.await() }
            val expected = NetworkResult.Failure(RuntimeException("remote error"))

            // Test
            val cancelled = async { repo.refreshInstitutions() }
            val remaining = async { repo.refreshInstitutions() }
            runCurrent()
            cancelled.cancel()
            gate.complete(expected)
            val result = remaining.await()

            // Verify
            assertTrue(cancelled.isCancelled)
            assertEquals(expected, result)
            coVerify(exactly = 1) { remote.listInstitutions() }
        }

        @Test
        fun `leaves the item Failed and skips local writes when the remote sync fails`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val error = RuntimeException("remote error")
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Failure(error)
            val expected = TransactionSyncState.Failed(error)

            // Test
            refreshAndSync()
            val state = syncStateOf("item1")

            // Verify
            assertEquals(expected, state)
            verifyRefreshed(institutions)
            coVerify(exactly = 0) {
                local.upsertTransactions(any())
                local.deleteTransactions(any())
                local.saveTransactionCursor(itemId = any(), cursor = any())
            }
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
        }

        @Test
        fun `leaves the item Failed when a local write throws`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val error = IllegalStateException("constraint failed")
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Success(delta)
            coEvery { local.upsertTransactions(any()) } throws error
            val expected = TransactionSyncState.Failed(error)

            // Test
            refreshAndSync()
            val state = syncStateOf("item1")

            // Verify
            assertEquals(expected, state)
            verifyRefreshed(institutions)
            coVerify(exactly = 0) { local.saveTransactionCursor(itemId = any(), cursor = any()) }
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
            }
        }

        @Test
        fun `leaves the item Failed when saving the cursor throws`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val error = IllegalStateException("disk full")
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Success(delta)
            coEvery { local.saveTransactionCursor(itemId = any(), cursor = any()) } throws error
            val expected = TransactionSyncState.Failed(error)

            // Test
            refreshAndSync()
            val state = syncStateOf("item1")

            // Verify
            assertEquals(expected, state)
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = delta.nextCursor)
            }
        }

        @Test
        fun `leaves the item Failed without a remote sync when the cursor read throws`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val error = IllegalStateException("disk error")
            coEvery { local.getTransactionCursor("item1") } throws error
            val expected = TransactionSyncState.Failed(error)

            // Test
            refreshAndSync()
            val state = syncStateOf("item1")

            // Verify
            assertEquals(expected, state)
            verifyRefreshed(institutions)
            coVerify(exactly = 0) { remote.syncTransactions(itemId = any(), cursor = any()) }
            coVerify { local.getTransactionCursor("item1") }
        }

        @Test
        fun `passes a null cursor on an institution's first sync`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val delta = TransactionDelta(
                added = emptyList(),
                modified = emptyList(),
                nextCursor = "cursor-first",
                removedIds = emptyList(),
            )
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Success(delta)

            // Test
            refreshAndSync()

            // Verify
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = "cursor-first")
            }
        }

        @Test
        fun `reads the cursor, applies the delta, and saves the new cursor`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            coEvery { local.getTransactionCursor("item1") } returns "cursor-old"
            val delta = TransactionDelta(
                added = listOf(transaction(id = "tx1")),
                modified = listOf(transaction(id = "tx2")),
                nextCursor = "cursor-new",
                removedIds = listOf("tx3"),
            )
            coEvery {
                remote.syncTransactions(itemId = "item1", cursor = "cursor-old")
            } returns NetworkResult.Success(delta)

            // Test
            refreshAndSync()

            // Verify
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = "cursor-old")
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = "cursor-new")
            }
        }

        @Test
        fun `replaces the cached institutions and accounts with the remote ones`() = testScope.runTest {
            // Setup
            val institution = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1")
            val accounts = listOf(financialAccount())
            val institutions = listOf(LinkedInstitutionWithAccounts(accounts = accounts, institution = institution))
            coEvery { remote.listInstitutions() } returns NetworkResult.Success(institutions)
            coEvery { local.getTransactionCursor("item1") } returns null
            coEvery {
                remote.syncTransactions(itemId = "item1", cursor = null)
            } returns NetworkResult.Failure(RuntimeException())

            // Test
            val result = refreshAndSync()

            // Verify
            assertInstanceOf(NetworkResult.Success::class.java, result)
            coVerify {
                remote.listInstitutions()
                local.deleteInstitutionsExcept(listOf("item1"))
                local.upsertInstitutions(listOf(institution))
                local.deleteAccountsExcept(accounts.map { it.accountId })
                local.upsertAccounts(accounts)
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
        }

        @Test
        fun `returns failure and doesn't sync when remote fails`() = testScope.runTest {
            // Setup
            val error = RuntimeException("remote error")
            coEvery { remote.listInstitutions() } returns NetworkResult.Failure(error)

            // Test
            val result = refreshAndSync()

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            coVerify(exactly = 0) {
                local.deleteInstitutionsExcept(any())
                local.upsertInstitutions(any())
                remote.syncTransactions(itemId = any(), cursor = any())
            }
            coVerify { remote.listInstitutions() }
        }

        @Test
        fun `returns failure when a local write throws`() = testScope.runTest {
            // Setup
            stubInstitutions("item1")
            val error = IllegalStateException("disk full")
            coEvery { local.upsertInstitutions(any()) } throws error
            val expected = NetworkResult.Failure(error)

            // Test
            val result = refreshAndSync()

            // Verify
            assertEquals(expected, result)
            coVerify(exactly = 0) { remote.syncTransactions(itemId = any(), cursor = any()) }
            coVerify {
                remote.listInstitutions()
                local.deleteInstitutionsExcept(listOf("item1"))
                local.upsertInstitutions(any())
            }
        }

        @Test
        fun `returns success while the syncs it started are still running`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val gate = CompletableDeferred<NetworkResult<TransactionDelta>>()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } coAnswers { gate.await() }
            val expected = NetworkResult.Success(Unit)

            // Test
            val result = refreshAndSync()
            val state = syncStateOf("item1")

            // Verify
            assertEquals(expected, result)
            assertEquals(TransactionSyncState.Syncing, state)
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
        }

        @Test
        fun `shares a running refresh with calls made while it runs`() = testScope.runTest {
            // Setup
            val gate = CompletableDeferred<NetworkResult<List<LinkedInstitutionWithAccounts>>>()
            coEvery { remote.listInstitutions() } coAnswers { gate.await() }
            val expected = NetworkResult.Failure(RuntimeException("remote error"))

            // Test
            val first = async { repo.refreshInstitutions() }
            val second = async { repo.refreshInstitutions() }
            runCurrent()
            gate.complete(expected)
            val results = awaitAll(first, second)

            // Verify
            assertEquals(listOf(expected, expected), results)
            coVerify(exactly = 1) { remote.listInstitutions() }
        }

        @Test
        fun `starts a fresh refresh once the previous one has ended`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val listed = institutions.map { LinkedInstitutionWithAccounts(accounts = emptyList(), institution = it) }
            val error = RuntimeException("remote error")
            coEvery {
                remote.listInstitutions()
            } returns NetworkResult.Failure(error) andThen NetworkResult.Success(listed)
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Failure(error)
            val expected = listOf(NetworkResult.Failure(error), NetworkResult.Success(Unit))

            // Test
            val results = listOf(refreshAndSync(), refreshAndSync())

            // Verify
            assertEquals(expected, results)
            coVerify(exactly = 2) { remote.listInstitutions() }
            coVerify {
                local.deleteInstitutionsExcept(listOf("item1"))
                local.upsertInstitutions(institutions)
                local.deleteAccountsExcept(emptyList())
                local.upsertAccounts(emptyList())
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
        }

        @Test
        fun `starts a fresh sync once the previous one has ended`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1")
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Success(delta)

            // Test
            refreshAndSync()
            refreshAndSync()

            // Verify
            verifyRefreshed(
                institutions = institutions,
                times = 2,
            )
            coVerify(exactly = 2) {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = delta.nextCursor)
            }
        }

        @Test
        fun `syncs every listed institution`() = testScope.runTest {
            // Setup
            val institutions = stubInstitutions("item1", "item2")
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = any(), cursor = null) } returns NetworkResult.Success(delta)

            // Test
            refreshAndSync()

            // Verify
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.saveTransactionCursor(itemId = "item1", cursor = delta.nextCursor)
                local.getTransactionCursor("item2")
                remote.syncTransactions(itemId = "item2", cursor = null)
                local.saveTransactionCursor(itemId = "item2", cursor = delta.nextCursor)
            }
            coVerify(exactly = 2) {
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
            }
        }
    }

    @Nested
    inner class RefreshInstitutionsAsync {

        @Test
        fun `is shared by a refresh started while it runs`() = testScope.runTest {
            // Setup
            val gate = CompletableDeferred<NetworkResult<List<LinkedInstitutionWithAccounts>>>()
            coEvery { remote.listInstitutions() } coAnswers { gate.await() }
            val expected = NetworkResult.Failure(RuntimeException("remote error"))

            // Test
            repo.refreshInstitutionsAsync()
            val shared = async { repo.refreshInstitutions() }
            runCurrent()
            gate.complete(expected)
            val result = shared.await()

            // Verify
            assertEquals(expected, result)
            coVerify(exactly = 1) { remote.listInstitutions() }
        }

        @Test
        fun `returns before the refresh it starts ends`() = testScope.runTest {
            // Setup
            val states = collectLoadStates()
            val gate = CompletableDeferred<NetworkResult<List<LinkedInstitutionWithAccounts>>>()
            coEvery { remote.listInstitutions() } coAnswers { gate.await() }
            val expectedWhileRefreshing = listOf(
                InstitutionsLoadState.Loaded(idleChase),
                InstitutionsLoadState.Loading(idleChase),
            )
            val expected = expectedWhileRefreshing + InstitutionsLoadState.Loaded(idleChase)

            // Test
            repo.refreshInstitutionsAsync()
            runCurrent()
            val statesWhileRefreshing = states.toList()
            gate.complete(NetworkResult.Success(emptyList()))
            runCurrent()

            // Verify
            assertEquals(expectedWhileRefreshing, statesWhileRefreshing)
            assertEquals(expected, states)
            verify {
                local.observeInstitutionsWithAccounts()
                transformer.toInstitutionWithSyncState(
                    linked = chaseWithAccounts,
                    syncState = TransactionSyncState.Idle,
                )
            }
            verifyRefreshed(emptyList())
        }

        @Test
        fun `shares a refresh already running`() = testScope.runTest {
            // Setup
            val gate = CompletableDeferred<NetworkResult<List<LinkedInstitutionWithAccounts>>>()
            coEvery { remote.listInstitutions() } coAnswers { gate.await() }
            val expected = NetworkResult.Failure(RuntimeException("remote error"))

            // Test
            val running = async { repo.refreshInstitutions() }
            runCurrent()
            repo.refreshInstitutionsAsync()
            runCurrent()
            gate.complete(expected)
            val result = running.await()

            // Verify
            assertEquals(expected, result)
            coVerify(exactly = 1) { remote.listInstitutions() }
        }
    }

    @Nested
    inner class TransactionSyncStates {

        @Test
        fun `emits Idle for an item that hasn't synced`() = testScope.runTest {
            // Test
            val state = syncStateOf("unknown")

            // Verify
            assertEquals(TransactionSyncState.Idle, state)
        }

        @Test
        fun `is Failed with the remote's cause after a sync fails`() = testScope.runTest {
            // Setup
            val states = collectSyncStates("item1")
            val institutions = stubInstitutions("item1")
            val error = RuntimeException("remote error")
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Failure(error)
            val expected = listOf(
                TransactionSyncState.Idle,
                TransactionSyncState.Syncing,
                TransactionSyncState.Failed(error),
            )

            // Test
            refreshAndSync()

            // Verify
            assertEquals(expected, states)
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
        }

        @Test
        fun `is Syncing while a sync runs, then Idle after it succeeds`() = testScope.runTest {
            // Setup
            val states = collectSyncStates("item1")
            val institutions = stubInstitutions("item1")
            val gate = CompletableDeferred<NetworkResult<TransactionDelta>>()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } coAnswers { gate.await() }
            val delta = transactionDelta()
            val expectedWhileSyncing = listOf(TransactionSyncState.Idle, TransactionSyncState.Syncing)
            val expected = expectedWhileSyncing + TransactionSyncState.Idle

            // Test
            refreshAndSync()
            val statesWhileSyncing = states.toList()
            gate.complete(NetworkResult.Success(delta))
            runCurrent()

            // Verify
            assertEquals(expectedWhileSyncing, statesWhileSyncing)
            assertEquals(expected, states)
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = delta.nextCursor)
            }
        }

        @Test
        fun `reports each item's state independently`() = testScope.runTest {
            // Setup
            val itemTwoStates = collectSyncStates("item2")
            val institutions = stubInstitutions("item1", "item2")
            val gate = CompletableDeferred<NetworkResult<TransactionDelta>>()
            val delta = transactionDelta()
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } coAnswers { gate.await() }
            coEvery { remote.syncTransactions(itemId = "item2", cursor = null) } returns NetworkResult.Success(delta)
            val expectedItemTwoStates = listOf(
                TransactionSyncState.Idle,
                TransactionSyncState.Syncing,
                TransactionSyncState.Idle,
            )

            // Test
            refreshAndSync()
            val itemOneState = syncStateOf("item1")

            // Verify
            assertEquals(TransactionSyncState.Syncing, itemOneState)
            assertEquals(expectedItemTwoStates, itemTwoStates)
            verifyRefreshed(institutions)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.getTransactionCursor("item2")
                remote.syncTransactions(itemId = "item2", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item2", cursor = delta.nextCursor)
            }
        }

        @Test
        fun `resets from Failed to Syncing when a new sync starts`() = testScope.runTest {
            // Setup
            val states = collectSyncStates("item1")
            val institutions = stubInstitutions("item1")
            val error = RuntimeException("remote error")
            val gate = CompletableDeferred<NetworkResult<TransactionDelta>>()
            coEvery {
                remote.syncTransactions(itemId = "item1", cursor = null)
            } returns NetworkResult.Failure(error) coAndThen { gate.await() }
            val expected = listOf(
                TransactionSyncState.Idle,
                TransactionSyncState.Syncing,
                TransactionSyncState.Failed(error),
                TransactionSyncState.Syncing,
            )

            // Test
            refreshAndSync()
            refreshAndSync()

            // Verify
            assertEquals(expected, states)
            verifyRefreshed(
                institutions = institutions,
                times = 2,
            )
            coVerify(exactly = 2) {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
        }
    }

    /**
     * Collects the load states [InstitutionRepositoryImpl.observeInstitutionsWithAccounts] emits,
     * with Chase cached and not syncing.
     */
    private fun TestScope.collectLoadStates(): List<InstitutionsLoadState> {
        every { local.observeInstitutionsWithAccounts() } returns flowOf(cachedChase)
        val states = mutableListOf<InstitutionsLoadState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repo
                .observeInstitutionsWithAccounts()
                .toList(states)
        }
        return states
    }

    private fun TestScope.collectSyncStates(
        itemId: String,
    ): List<TransactionSyncState> {
        val states = mutableListOf<TransactionSyncState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            observeSyncState(itemId).toList(states)
        }
        return states
    }

    private fun financialAccount(
        id: String = "acc1",
        itemId: String = "item1",
    ): FinancialAccount =
        FinancialAccount(
            accountId = id,
            balanceAvailable = null,
            balanceCurrent = null,
            displayName = "Checking",
            isoCurrencyCode = null,
            itemId = itemId,
            mask = null,
            subtype = null,
            type = FinancialAccountType.DEPOSITORY,
        )

    /**
     * Returns the sync state of [itemId] as [InstitutionRepositoryImpl.observeTransactions] emits
     * it for an account of that institution. The local reads this stubs, and the transformer calls
     * they cause, are left out of verification.
     */
    private fun observeSyncState(
        itemId: String,
    ): Flow<TransactionSyncState> {
        val account = financialAccount(
            id = "acc-$itemId",
            itemId = itemId,
        )
        every { local.observeAccount(account.accountId) } returns flowOf(account)
        every { local.observeTransactions(account.accountId) } returns flowOf(emptyList())
        excludeRecords {
            local.observeAccount(any())
            local.observeTransactions(any())
            transformer.toTransactionsWithSyncState(transactions = any(), syncState = any())
        }
        return repo
            .observeTransactions(account.accountId)
            .map { it.syncState }
    }

    /**
     * Refreshes the institutions, then runs the syncs that starts until they finish or suspend.
     */
    private suspend fun TestScope.refreshAndSync(): NetworkResult<Unit> {
        val result = repo.refreshInstitutions()
        runCurrent()
        return result
    }

    /**
     * Stubs the remote institution list with an account-less institution for each of
     * [itemIds], none of which has synced before.
     */
    private fun stubInstitutions(
        vararg itemIds: String,
    ): List<LinkedInstitution> {
        val institutions = itemIds.map { itemId ->
            LinkedInstitution(
                institutionId = "ins-$itemId",
                institutionName = "Bank",
                itemId = itemId,
            )
        }
        val withAccounts = institutions.map { institution ->
            LinkedInstitutionWithAccounts(
                accounts = emptyList(),
                institution = institution,
            )
        }
        coEvery { remote.listInstitutions() } returns NetworkResult.Success(withAccounts)
        coEvery { local.getTransactionCursor(any()) } returns null
        return institutions
    }

    private suspend fun syncStateOf(
        itemId: String,
    ): TransactionSyncState =
        observeSyncState(itemId).first()

    private fun transaction(
        id: String = "tx1",
    ): Transaction =
        Transaction(
            accountId = "acc1",
            amount = 10.0,
            category = null,
            date = LocalDate.of(2024, 1, 1),
            isoCurrencyCode = null,
            merchantName = null,
            name = "Store",
            pending = false,
            transactionId = id,
        )

    private fun transactionDelta(): TransactionDelta =
        TransactionDelta(
            added = listOf(transaction(id = "tx1")),
            modified = listOf(transaction(id = "tx2")),
            nextCursor = "cursor-new",
            removedIds = listOf("tx3"),
        )

    /**
     * Stands in for [InstitutionRepositoryTransformer.toInstitutionWithSyncState]. Tags the
     * institution's name, so a result only matches if it came from the transformer.
     */
    private fun transformedInstitution(
        linked: LinkedInstitutionWithAccounts,
        syncState: TransactionSyncState,
    ): InstitutionWithSyncState {
        val institutionName = "transformed ${linked.institution.institutionName}"
        val tagged = linked.institution.copy(
            institutionName = institutionName,
        )
        return InstitutionWithSyncState(accounts = linked.accounts, institution = tagged, syncState = syncState)
    }

    /**
     * Stands in for [InstitutionRepositoryTransformer.toTransactionsWithSyncState]. Tags each
     * transaction's name, so a result only matches if it came from the transformer.
     */
    private fun transformedTransactions(
        transactions: List<Transaction>,
        syncState: TransactionSyncState,
    ): TransactionsWithSyncState {
        val tagged = transactions.map { transaction ->
            val name = "transformed ${transaction.name}"
            transaction.copy(
                name = name,
            )
        }
        return TransactionsWithSyncState(syncState = syncState, transactions = tagged)
    }

    /**
     * Verifies [institutions] were fetched and written [times] times.
     */
    private fun verifyRefreshed(
        institutions: List<LinkedInstitution>,
        times: Int = 1,
    ) {
        coVerify(exactly = times) {
            remote.listInstitutions()
            local.deleteInstitutionsExcept(institutions.map { it.itemId })
            local.upsertInstitutions(institutions)
            local.deleteAccountsExcept(emptyList())
            local.upsertAccounts(emptyList())
        }
    }
}
