package com.lucaskivi.cream.screens.accountdetail

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailContent
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailContentData
import com.lucaskivi.cream.screens.accountdetail.components.AccountDetailListItem
import com.lucaskivi.cream.screens.accountdetail.components.BalanceHeaderData
import com.lucaskivi.cream.screens.accountdetail.components.TransactionItemData
import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.DateFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter
import kotlin.math.abs

/**
 * Converts an account and its transactions into what the Account detail screen shows.
 *
 * @param currencyFormatter Formats the balance and transaction amounts for display.
 * @param dateFormatter Formats transaction dates for display.
 * @param financialAccountFormatter Formats the account's masked number and type for display.
 */
class AccountDetailUiTransformer(
    private val currencyFormatter: CurrencyFormatter,
    private val dateFormatter: DateFormatter,
    private val financialAccountFormatter: FinancialAccountFormatter,
) {

    /**
     * Returns what the balance header shows for [account].
     *
     * @param account The account to show.
     */
    fun toBalanceHeaderData(
        account: FinancialAccount,
    ): BalanceHeaderData {
        val balance = currencyFormatter.format(
            amount = account.balanceCurrent,
            isoCurrencyCode = account.isoCurrencyCode,
        )
        return BalanceHeaderData(
            balance = balance,
            details = financialAccountFormatter.formatDetails(account),
            name = account.displayName,
        )
    }

    /**
     * Returns the screen's list: the balance header, then each date's header followed by its
     * transactions, newest first, or a no-transactions item if there are none.
     *
     * @param account The account to show.
     * @param transactions The account's transactions, newest first.
     */
    fun toListItems(
        account: FinancialAccount,
        transactions: List<Transaction>,
    ): List<AccountDetailListItem> {
        val balance = AccountDetailListItem.Balance(toBalanceHeaderData(account))
        val transactionItems = if (transactions.isEmpty()) {
            listOf(AccountDetailListItem.NoTransactions)
        } else {
            transactions
                .groupBy { transaction -> transaction.date }
                .flatMap { (date, transactionsOnDate) ->
                    val header = AccountDetailListItem.DateHeader(
                        date = dateFormatter.format(date),
                        key = date.toString(),
                    )
                    val rows = transactionsOnDate.map { transaction ->
                        val data = toTransactionItemData(
                            transaction = transaction,
                            accountCurrencyCode = account.isoCurrencyCode,
                        )
                        AccountDetailListItem.Transaction(data)
                    }
                    listOf(header) + rows
                }
        }
        return listOf(balance) + transactionItems
    }

    /**
     * Returns what [AccountDetailContent] shows for [account] and its [transactions].
     *
     * @param account The account to show.
     * @param transactions The account's transactions, newest first.
     */
    fun toLoaded(
        account: FinancialAccount,
        transactions: List<Transaction>,
    ): AccountDetailContentData.Loaded {
        val items = toListItems(
            account = account,
            transactions = transactions,
        )
        return AccountDetailContentData.Loaded(items)
    }

    /**
     * Returns the top bar's title for [account].
     *
     * @param account The account to show.
     */
    fun toTitle(
        account: FinancialAccount,
    ): String =
        account.displayName

    /**
     * Returns what a transaction's entry shows for [transaction], with its amount signed from the
     * account holder's view: "-$x" for money out and "+$x" for money in.
     *
     * @param transaction The transaction to show.
     * @param accountCurrencyCode Currency used when the transaction doesn't name one.
     */
    fun toTransactionItemData(
        transaction: Transaction,
        accountCurrencyCode: String?,
    ): TransactionItemData {
        // A negative amount is money in.
        val isInflow = transaction.amount < 0
        val sign = if (isInflow) "+" else "-"
        // The magnitude is formatted on its own, since the formatter would add its own minus sign.
        val magnitude = currencyFormatter.format(
            amount = abs(transaction.amount),
            isoCurrencyCode = transaction.isoCurrencyCode ?: accountCurrencyCode,
        )
        return TransactionItemData(
            amount = sign + magnitude,
            isInflow = isInflow,
            isPending = transaction.pending,
            name = transaction.merchantName ?: transaction.name,
            transactionId = transaction.transactionId,
        )
    }
}
