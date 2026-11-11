package com.lucaskivi.cream.screens.accountdetail

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.Transaction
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

    private val currencyFormatter: CurrencyFormatter = mockk()
    private val dateFormatter: DateFormatter = mockk()
    private val financialAccountFormatter: FinancialAccountFormatter = mockk()
    private val transformer = AccountDetailUiTransformer(
        currencyFormatter = currencyFormatter,
        dateFormatter = dateFormatter,
        financialAccountFormatter = financialAccountFormatter,
    )
    private val account = FinancialAccount(
        accountId = "acc1",
        itemId = "item1",
        displayName = "Total Checking",
        mask = "1234",
        type = FinancialAccountType.DEPOSITORY,
        subtype = "checking",
        balanceCurrent = 100.0,
        balanceAvailable = 90.0,
        isoCurrencyCode = "USD",
    )
    private val balanceHeaderData = BalanceHeaderData(
        name = "Total Checking",
        details = "•••• 1234 · Depository",
        balance = "$100.00",
    )
    private val nov9 = LocalDate.of(2026, 11, 9)
    private val nov7 = LocalDate.of(2026, 11, 7)

    @AfterEach
    fun tearDown() {
        confirmVerified(currencyFormatter, dateFormatter, financialAccountFormatter)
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
    inner class ToLoaded {

        @Test
        fun `shows the account's list`() {
            // Setup
            every { currencyFormatter.format(100.0, "USD", any()) } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            val expected = AccountDetailContentData.Loaded(
                items = listOf(
                    AccountDetailListItem.Balance(balanceHeaderData),
                    AccountDetailListItem.NoTransactions,
                ),
            )

            // Test
            val result = transformer.toLoaded(account, emptyList())

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(100.0, "USD", any())
                financialAccountFormatter.formatDetails(account)
            }
        }
    }

    @Nested
    inner class ToListItems {

        @Test
        fun `shows the balance, then each date's header and transactions in repository order`() {
            // Setup
            val newer = transaction("t1", nov9, amount = 12.5)
            val newerSameDay = transaction("t2", nov9, amount = -20.0)
            val older = transaction("t3", nov7, amount = 3.0)
            every { currencyFormatter.format(100.0, "USD", any()) } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            every { currencyFormatter.format(12.5, "USD", any()) } returns "$12.50"
            every { currencyFormatter.format(20.0, "USD", any()) } returns "$20.00"
            every { currencyFormatter.format(3.0, "USD", any()) } returns "$3.00"
            every { dateFormatter.format(nov9, any()) } returns "Nov 9, 2026"
            every { dateFormatter.format(nov7, any()) } returns "Nov 7, 2026"
            val expected = listOf(
                AccountDetailListItem.Balance(balanceHeaderData),
                AccountDetailListItem.DateHeader("2026-11-09", "Nov 9, 2026"),
                AccountDetailListItem.Transaction(transactionItemData("t1", "-$12.50", isInflow = false)),
                AccountDetailListItem.Transaction(transactionItemData("t2", "+$20.00", isInflow = true)),
                AccountDetailListItem.DateHeader("2026-11-07", "Nov 7, 2026"),
                AccountDetailListItem.Transaction(transactionItemData("t3", "-$3.00", isInflow = false)),
            )

            // Test
            val result = transformer.toListItems(account, listOf(newer, newerSameDay, older))

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(100.0, "USD", any())
                financialAccountFormatter.formatDetails(account)
                dateFormatter.format(nov9, any())
                currencyFormatter.format(12.5, "USD", any())
                currencyFormatter.format(20.0, "USD", any())
                dateFormatter.format(nov7, any())
                currencyFormatter.format(3.0, "USD", any())
            }
        }

        @Test
        fun `shows the balance and a no-transactions item when there are none`() {
            // Setup
            every { currencyFormatter.format(100.0, "USD", any()) } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"
            val expected = listOf(
                AccountDetailListItem.Balance(balanceHeaderData),
                AccountDetailListItem.NoTransactions,
            )

            // Test
            val result = transformer.toListItems(account, emptyList())

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(100.0, "USD", any())
                financialAccountFormatter.formatDetails(account)
            }
        }
    }

    @Nested
    inner class ToBalanceHeaderData {

        @Test
        fun `shows the formatted balance, name, masked number, and type`() {
            // Setup
            every { currencyFormatter.format(100.0, "USD", any()) } returns "$100.00"
            every { financialAccountFormatter.formatDetails(account) } returns "•••• 1234 · Depository"

            // Test
            val result = transformer.toBalanceHeaderData(account)

            // Verify
            assertEquals(balanceHeaderData, result)
            verify {
                currencyFormatter.format(100.0, "USD", any())
                financialAccountFormatter.formatDetails(account)
            }
        }
    }

    @Nested
    inner class ToTransactionItemData {

        @Test
        fun `signs money out with a minus`() {
            // Setup
            every { currencyFormatter.format(12.5, "USD", any()) } returns "$12.50"
            val expected = transactionItemData("t1", "-$12.50", isInflow = false)

            // Test
            val result = transformer.toTransactionItemData(transaction("t1", nov9, amount = 12.5), "USD")

            // Verify
            assertEquals(expected, result)
            verify { currencyFormatter.format(12.5, "USD", any()) }
        }

        @Test
        fun `signs money in with a plus and marks it as an inflow`() {
            // Setup
            every { currencyFormatter.format(20.0, "USD", any()) } returns "$20.00"
            val expected = transactionItemData("t1", "+$20.00", isInflow = true)

            // Test
            val result = transformer.toTransactionItemData(transaction("t1", nov9, amount = -20.0), "USD")

            // Verify
            assertEquals(expected, result)
            verify { currencyFormatter.format(20.0, "USD", any()) }
        }

        @Test
        fun `falls back to the account's currency and name, and marks pending`() {
            // Setup
            val pending = transaction("t1", nov9, amount = 12.5).copy(
                isoCurrencyCode = null,
                merchantName = null,
                pending = true,
            )
            every { currencyFormatter.format(12.5, "CAD", any()) } returns "CA$12.50"
            val expected = transactionItemData("t1", "-CA$12.50", isInflow = false).copy(
                name = "COFFEE SHOP 123",
                isPending = true,
            )

            // Test
            val result = transformer.toTransactionItemData(pending, "CAD")

            // Verify
            assertEquals(expected, result)
            verify { currencyFormatter.format(12.5, "CAD", any()) }
        }
    }

    private fun transaction(
        transactionId: String,
        date: LocalDate,
        amount: Double,
    ): Transaction =
        Transaction(
            transactionId = transactionId,
            accountId = "acc1",
            amount = amount,
            isoCurrencyCode = "USD",
            date = date,
            name = "COFFEE SHOP 123",
            merchantName = "Coffee Shop",
            pending = false,
            category = null,
        )

    private fun transactionItemData(
        transactionId: String,
        amount: String,
        isInflow: Boolean,
    ): TransactionItemData =
        TransactionItemData(
            transactionId = transactionId,
            name = "Coffee Shop",
            amount = amount,
            isInflow = isInflow,
            isPending = false,
        )
}
