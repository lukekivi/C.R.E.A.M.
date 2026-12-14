package com.lucaskivi.cream.screens.accountdetail

import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.core.institution.model.TransactionsWithSyncState
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailContentData
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailListItem
import com.lucaskivi.cream.screens.accountdetail.components.BalanceHeaderData
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class AccountDetailViewModelTest {

    private val account = FinancialAccount(
        accountId = ACCOUNT_ID,
        balanceAvailable = 90.0,
        balanceCurrent = 100.0,
        displayName = "Total Checking",
        isoCurrencyCode = "USD",
        itemId = ITEM_ID,
        mask = "1234",
        subtype = "checking",
        type = FinancialAccountType.DEPOSITORY,
    )
    private val accountFlow = MutableStateFlow<FinancialAccount?>(account)
    private val institutionRepository: InstitutionRepository = mockk()
    private val loadedEmpty = loadedWith(TransactionSyncState.Idle)
    private val syncFailure = TransactionSyncState.Failed(RuntimeException("sync error"))
    private val transactionsFlow = MutableStateFlow(
        TransactionsWithSyncState(syncState = TransactionSyncState.Idle, transactions = emptyList()),
    )
    private val uiTransformer: AccountDetailUiTransformer = mockk()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { uiTransformer.toTitle(any()) } returns "Total Checking"
        every {
            uiTransformer.toLoaded(account = any(), transactions = emptyList(), syncState = any())
        } answers { loadedWith(thirdArg()) }
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(
            institutionRepository,
            uiTransformer,
        )
        Dispatchers.resetMain()
    }

    @Nested
    inner class DismissError {

        @Test
        fun `closes the error dialog`() {
            // Setup
            stubObservers()
            coEvery {
                institutionRepository.refreshInstitutions()
            } returns NetworkResult.Failure(RuntimeException("network"))
            val viewModel = createViewModel()
            viewModel.refresh()
            val errorBeforeDismiss = viewModel.uiState.value.errorMessage

            // Test
            viewModel.dismissError()

            // Verify
            assertEquals("Couldn't refresh your balance.", errorBeforeDismiss)
            assertNull(viewModel.uiState.value.errorMessage)
            coVerify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = emptyList(),
                    syncState = TransactionSyncState.Idle,
                )
                institutionRepository.refreshInstitutions()
            }
        }
    }

    @Nested
    inner class Init {

        @Test
        fun `shows an error, and still allows refreshing, when the account stops existing`() {
            // Setup
            stubObservers()
            val viewModel = createViewModel()
            val expected = AccountDetailContentData.Error("This account is no longer linked.")

            // Test
            accountFlow.value = null

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            assertTrue(viewModel.uiState.value.isRefreshEnabled)
            verify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = emptyList(),
                    syncState = TransactionSyncState.Idle,
                )
            }
        }

        @Test
        fun `shows syncing while the account's institution syncs`() {
            // Setup
            transactionsFlow.value = TransactionsWithSyncState(
                syncState = TransactionSyncState.Syncing,
                transactions = emptyList(),
            )
            stubObservers()

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(loadedWith(TransactionSyncState.Syncing), viewModel.uiState.value.content)
            verify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = emptyList(),
                    syncState = TransactionSyncState.Syncing,
                )
            }
        }

        @Test
        fun `shows the account and its transactions as transformed`() {
            // Setup
            val transactions = listOf(transaction("t1"), transaction("t2"))
            transactionsFlow.value = TransactionsWithSyncState(
                syncState = TransactionSyncState.Idle,
                transactions = transactions,
            )
            stubObservers()
            val expected = loaded("two transactions")
            every {
                uiTransformer.toLoaded(
                    account = account,
                    transactions = transactions,
                    syncState = TransactionSyncState.Idle,
                )
            } returns expected

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals("Total Checking", viewModel.uiState.value.title)
            assertEquals(expected, viewModel.uiState.value.content)
            assertTrue(viewModel.uiState.value.isRefreshEnabled)
            verify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = transactions,
                    syncState = TransactionSyncState.Idle,
                )
            }
        }

        @Test
        fun `shows the inline error after a sync fails`() {
            // Setup
            transactionsFlow.value = TransactionsWithSyncState(syncState = syncFailure, transactions = emptyList())
            stubObservers()

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(loadedWith(syncFailure), viewModel.uiState.value.content)
            verify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(account = account, transactions = emptyList(), syncState = syncFailure)
            }
        }

        @Test
        fun `shows transactions as they arrive`() {
            // Setup
            stubObservers()
            val arrived = listOf(transaction("t1"))
            val expected = loaded("one transaction")
            every {
                uiTransformer.toLoaded(account = account, transactions = arrived, syncState = TransactionSyncState.Idle)
            } returns expected
            val viewModel = createViewModel()

            // Test
            transactionsFlow.value = TransactionsWithSyncState(
                syncState = TransactionSyncState.Idle,
                transactions = arrived,
            )

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            verify(exactly = 2) { uiTransformer.toTitle(account) }
            verify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = emptyList(),
                    syncState = TransactionSyncState.Idle,
                )
                uiTransformer.toLoaded(account = account, transactions = arrived, syncState = TransactionSyncState.Idle)
            }
        }

        @Test
        fun `stays loading until the account emits`() {
            // Setup
            every { institutionRepository.observeAccount(ACCOUNT_ID) } returns MutableSharedFlow()
            every { institutionRepository.observeTransactions(ACCOUNT_ID) } returns transactionsFlow

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(AccountDetailContentData.Loading, viewModel.uiState.value.content)
            assertFalse(viewModel.uiState.value.isRefreshEnabled)
            verify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
            }
        }
    }

    @Nested
    inner class Refresh {

        @Test
        fun `refreshes the balance`() {
            // Setup
            stubObservers()
            coEvery { institutionRepository.refreshInstitutions() } returns NetworkResult.Success(Unit)
            val viewModel = createViewModel()

            // Test
            viewModel.refresh()

            // Verify
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertNull(viewModel.uiState.value.errorMessage)
            coVerify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = emptyList(),
                    syncState = TransactionSyncState.Idle,
                )
                institutionRepository.refreshInstitutions()
            }
        }

        @Test
        fun `shows an error when the balance refresh fails`() {
            // Setup
            stubObservers()
            coEvery {
                institutionRepository.refreshInstitutions()
            } returns NetworkResult.Failure(RuntimeException("network"))
            val viewModel = createViewModel()

            // Test
            viewModel.refresh()

            // Verify
            assertEquals("Couldn't refresh your balance.", viewModel.uiState.value.errorMessage)
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertEquals(loadedEmpty, viewModel.uiState.value.content)
            coVerify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = emptyList(),
                    syncState = TransactionSyncState.Idle,
                )
                institutionRepository.refreshInstitutions()
            }
        }

        @Test
        fun `shows refreshing until the refresh finishes`() {
            // Setup
            val refreshResult = CompletableDeferred<NetworkResult<Unit>>()
            stubObservers()
            coEvery { institutionRepository.refreshInstitutions() } coAnswers { refreshResult.await() }
            val viewModel = createViewModel()
            val expectedResult = NetworkResult.Success(Unit)

            // Test
            viewModel.refresh()
            val isRefreshingInFlight = viewModel.uiState.value.isRefreshing
            refreshResult.complete(expectedResult)

            // Verify
            assertTrue(isRefreshingInFlight)
            assertFalse(viewModel.uiState.value.isRefreshing)
            coVerify {
                institutionRepository.observeAccount(ACCOUNT_ID)
                institutionRepository.observeTransactions(ACCOUNT_ID)
                uiTransformer.toTitle(account)
                uiTransformer.toLoaded(
                    account = account,
                    transactions = emptyList(),
                    syncState = TransactionSyncState.Idle,
                )
                institutionRepository.refreshInstitutions()
            }
        }
    }

    private fun createViewModel(): AccountDetailViewModel {
        val container = AccountDetailContainer(
            accountId = ACCOUNT_ID,
            uiTransformer = uiTransformer,
        )
        return AccountDetailViewModel(
            container = container,
            institutionRepository = institutionRepository,
        )
    }

    private fun loaded(
        balance: String,
    ): AccountDetailContentData.Loaded =
        AccountDetailContentData.Loaded(
            items = listOf(
                AccountDetailListItem.Balance(
                    BalanceHeaderData(
                        balance = balance,
                        details = "•••• 1234 · Depository",
                        name = "Total Checking",
                    ),
                ),
            ),
        )

    private fun loadedWith(
        syncState: TransactionSyncState,
    ): AccountDetailContentData.Loaded {
        val notice = when (syncState) {
            TransactionSyncState.Idle -> AccountDetailListItem.NoTransactions
            TransactionSyncState.Syncing -> AccountDetailListItem.Syncing
            is TransactionSyncState.Failed -> AccountDetailListItem.SyncFailed
        }
        return AccountDetailContentData.Loaded(listOf(notice))
    }

    private fun stubObservers() {
        every { institutionRepository.observeAccount(ACCOUNT_ID) } returns accountFlow
        every { institutionRepository.observeTransactions(ACCOUNT_ID) } returns transactionsFlow
    }

    private fun transaction(
        transactionId: String,
    ): Transaction =
        Transaction(
            accountId = ACCOUNT_ID,
            amount = 12.5,
            category = null,
            date = LocalDate.of(2026, 11, 9),
            isoCurrencyCode = "USD",
            merchantName = "Coffee Shop",
            name = "COFFEE SHOP 123",
            pending = false,
            transactionId = transactionId,
        )

    private companion object {
        const val ACCOUNT_ID = "acc1"
        const val ITEM_ID = "item1"
    }
}
