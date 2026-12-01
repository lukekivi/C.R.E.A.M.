package com.lucaskivi.cream.screens.accountdetail

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailContentData
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailListItem
import com.lucaskivi.cream.screens.accountdetail.components.BalanceHeaderData
import com.lucaskivi.cream.screens.accountdetail.components.TransactionItemData
import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.DateFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

class AccountDetailUiTransformerTest {

    private val account = FinancialAccount(
        accountId = "acc1",
        balanceAvailable = 90.0,
        balanceCurrent = 100.0,
        displayName = "Total Checking",
        isoCurrencyCode = "USD",
        itemId = "item1",
        mask = "1234",
        subtype = "checking",
        type = FinancialAccountType.DEPOSITORY,
    )
    private val balanceHeaderData = BalanceHeaderData(
        balance = "$100.00",
        details = "•••• 1234 · Depository",
        name = "Total Checking",
    )
    private val currencyFormatter: CurrencyFormatter = mockk()
    private val dateFormatter: DateFormatter = mockk()
    private val financialAccountFormatter: FinancialAccountFormatter = mockk()
    private val nov7 = LocalDate.of(2026, 11, 7)
    private val nov9 = LocalDate.of(2026, 11, 9)
    private val transformer = AccountDetailUiTransformer(
        currencyFormatter = currencyFormatter,
        dateFormatter = dateFormatter,
        financialAccountFormatter = financialAccountFormatter,
    )

    @AfterEach
    fun tearDown() {
        confirmVerified(currencyFormatter, dateFormatter, financialAccountFormatter)
    }

    @Nested
    inner class ToBalanceHeaderData {

        @Test
        fun `shows the formatted balance, name, masked number, and type`() {
            // Setup
            every {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
            } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"

            // Test
            val result = transformer.toBalanceHeaderData(account)

            // Verify
            assertEquals(balanceHeaderData, result)
            verify {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(account)
            }
        }
    }

    @Nested
    inner class ToListItems {

        @Test
        fun `shows a syncing item above transactions that arrive mid-sync`() {
            // Setup
            val arrived = transaction(transactionId = "t1", date = nov9, amount = 12.5)
            every {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
            } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            every { currencyFormatter.format(amount = 12.5, isoCurrencyCode = "USD", locale = any()) } returns "$12.50"
            every { dateFormatter.format(date = nov9, locale = any()) } returns "Nov 9, 2026"
            val expected = listOf(
                AccountDetailListItem.Balance(balanceHeaderData),
                AccountDetailListItem.Syncing,
                AccountDetailListItem.DateHeader(date = "Nov 9, 2026", key = "2026-11-09"),
                AccountDetailListItem.Transaction(
                    transactionItemData(transactionId = "t1", amount = "-$12.50", isInflow = false),
                ),
            )

            // Test
            val result = transformer.toListItems(
                account = account,
                transactions = listOf(arrived),
                syncState = TransactionSyncState.Syncing,
            )

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(account)
                dateFormatter.format(date = nov9, locale = any())
                currencyFormatter.format(amount = 12.5, isoCurrencyCode = "USD", locale = any())
            }
        }

        @Test
        fun `shows only a sync-failed item when a sync failed and there are no transactions`() {
            // Setup
            every {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
            } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            val failed = TransactionSyncState.Failed(RuntimeException("sync error"))
            val expected = listOf(
                AccountDetailListItem.Balance(balanceHeaderData),
                AccountDetailListItem.SyncFailed,
            )

            // Test
            val result = transformer.toListItems(account = account, transactions = emptyList(), syncState = failed)

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(account)
            }
        }

        @Test
        fun `shows the balance and a no-transactions item when there are none`() {
            // Setup
            every {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
            } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            val expected = listOf(
                AccountDetailListItem.Balance(balanceHeaderData),
                AccountDetailListItem.NoTransactions,
            )

            // Test
            val result = transformer.toListItems(
                account = account,
                transactions = emptyList(),
                syncState = TransactionSyncState.Idle,
            )

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(account)
            }
        }

        @Test
        fun `shows the balance, then each date's header and transactions in repository order`() {
            // Setup
            val newer = transaction(transactionId = "t1", date = nov9, amount = 12.5)
            val newerSameDay = transaction(transactionId = "t2", date = nov9, amount = -20.0)
            val older = transaction(transactionId = "t3", date = nov7, amount = 3.0)
            every {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
            } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            every { currencyFormatter.format(amount = 12.5, isoCurrencyCode = "USD", locale = any()) } returns "$12.50"
            every { currencyFormatter.format(amount = 20.0, isoCurrencyCode = "USD", locale = any()) } returns "$20.00"
            every { currencyFormatter.format(amount = 3.0, isoCurrencyCode = "USD", locale = any()) } returns "$3.00"
            every { dateFormatter.format(date = nov9, locale = any()) } returns "Nov 9, 2026"
            every { dateFormatter.format(date = nov7, locale = any()) } returns "Nov 7, 2026"
            val expected = listOf(
                AccountDetailListItem.Balance(balanceHeaderData),
                AccountDetailListItem.DateHeader(date = "Nov 9, 2026", key = "2026-11-09"),
                AccountDetailListItem.Transaction(
                    transactionItemData(transactionId = "t1", amount = "-$12.50", isInflow = false),
                ),
                AccountDetailListItem.Transaction(
                    transactionItemData(transactionId = "t2", amount = "+$20.00", isInflow = true),
                ),
                AccountDetailListItem.DateHeader(date = "Nov 7, 2026", key = "2026-11-07"),
                AccountDetailListItem.Transaction(
                    transactionItemData(transactionId = "t3", amount = "-$3.00", isInflow = false),
                ),
            )

            // Test
            val result = transformer.toListItems(
                account = account,
                transactions = listOf(newer, newerSameDay, older),
                syncState = TransactionSyncState.Idle,
            )

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(account)
                dateFormatter.format(date = nov9, locale = any())
                currencyFormatter.format(amount = 12.5, isoCurrencyCode = "USD", locale = any())
                currencyFormatter.format(amount = 20.0, isoCurrencyCode = "USD", locale = any())
                dateFormatter.format(date = nov7, locale = any())
                currencyFormatter.format(amount = 3.0, isoCurrencyCode = "USD", locale = any())
            }
        }
    }

    @Nested
    inner class ToLoaded {

        @Test
        fun `shows the account's list`() {
            // Setup
            every {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
            } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            val expected = AccountDetailContentData.Loaded(
                items = listOf(
                    AccountDetailListItem.Balance(balanceHeaderData),
                    AccountDetailListItem.NoTransactions,
                ),
            )

            // Test
            val result = transformer.toLoaded(
                account = account,
                transactions = emptyList(),
                syncState = TransactionSyncState.Idle,
            )

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(amount = 100.0, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(account)
            }
        }
    }

    @Nested
    inner class ToTitle {

        @Test
        fun `titles the screen with the account's name`() {
            // Test
            val result = transformer.toTitle(account)

            // Verify
            assertEquals("Total Checking", result)
        }
    }

    @Nested
    inner class ToTransactionItemData {

        @Test
        fun `falls back to the account's currency and name, and marks pending`() {
            // Setup
            val pending = transaction(transactionId = "t1", date = nov9, amount = 12.5).copy(
                isoCurrencyCode = null,
                merchantName = null,
                pending = true,
            )
            every {
                currencyFormatter.format(amount = 12.5, isoCurrencyCode = "CAD", locale = any())
            } returns "CA$12.50"
            val expected = transactionItemData(transactionId = "t1", amount = "-CA$12.50", isInflow = false).copy(
                name = "COFFEE SHOP 123",
                isPending = true,
            )

            // Test
            val result = transformer.toTransactionItemData(transaction = pending, accountCurrencyCode = "CAD")

            // Verify
            assertEquals(expected, result)
            verify { currencyFormatter.format(amount = 12.5, isoCurrencyCode = "CAD", locale = any()) }
        }

        @Test
        fun `signs money in with a plus and marks it as an inflow`() {
            // Setup
            every { currencyFormatter.format(amount = 20.0, isoCurrencyCode = "USD", locale = any()) } returns "$20.00"
            val expected = transactionItemData(transactionId = "t1", amount = "+$20.00", isInflow = true)

            // Test
            val result = transformer.toTransactionItemData(
                transaction = transaction(transactionId = "t1", date = nov9, amount = -20.0),
                accountCurrencyCode = "USD",
            )

            // Verify
            assertEquals(expected, result)
            verify { currencyFormatter.format(amount = 20.0, isoCurrencyCode = "USD", locale = any()) }
        }

        @Test
        fun `signs money out with a minus`() {
            // Setup
            every { currencyFormatter.format(amount = 12.5, isoCurrencyCode = "USD", locale = any()) } returns "$12.50"
            val expected = transactionItemData(transactionId = "t1", amount = "-$12.50", isInflow = false)

            // Test
            val result = transformer.toTransactionItemData(
                transaction = transaction(transactionId = "t1", date = nov9, amount = 12.5),
                accountCurrencyCode = "USD",
            )

            // Verify
            assertEquals(expected, result)
            verify { currencyFormatter.format(amount = 12.5, isoCurrencyCode = "USD", locale = any()) }
        }
    }

    private fun transaction(
        transactionId: String,
        date: LocalDate,
        amount: Double,
    ): Transaction =
        Transaction(
            accountId = "acc1",
            amount = amount,
            category = null,
            date = date,
            isoCurrencyCode = "USD",
            merchantName = "Coffee Shop",
            name = "COFFEE SHOP 123",
            pending = false,
            transactionId = transactionId,
        )

    private fun transactionItemData(
        transactionId: String,
        amount: String,
        isInflow: Boolean,
    ): TransactionItemData =
        TransactionItemData(
            amount = amount,
            isInflow = isInflow,
            isPending = false,
            name = "Coffee Shop",
            transactionId = transactionId,
        )
}
