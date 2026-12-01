package com.lucaskivi.cream.screens.accountdetail.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The Account detail screen's list, each entry shown by its own composable.
 *
 * @param items The entries, top to bottom.
 */
@Composable
fun AccountDetailList(
    items: List<AccountDetailListItem>,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(
            items = items,
            key = { item -> item.key },
        ) { item ->
            when (item) {
                is AccountDetailListItem.Balance -> BalanceHeader(item.data)
                AccountDetailListItem.Syncing -> Syncing()
                AccountDetailListItem.SyncFailed -> SyncFailed()
                AccountDetailListItem.NoTransactions -> NoTransactions()
                is AccountDetailListItem.DateHeader -> DateHeader(item.date)
                is AccountDetailListItem.Transaction -> TransactionItem(item.data)
            }
        }
    }
}

/**
 * One entry in an [AccountDetailList]. Each wraps what one composable shows.
 */
sealed interface AccountDetailListItem {

    /**
     * Stable identifier of the entry within the list.
     */
    val key: String

    /**
     * The account's balance header.
     *
     * @property data What the header shows.
     */
    data class Balance(
        val data: BalanceHeaderData,
    ) : AccountDetailListItem {
        override val key: String = "balance"
    }

    /**
     * The header above one date's transactions.
     *
     * @property date The date, formatted for display.
     * @property key Stable identifier of the date.
     */
    data class DateHeader(
        val date: String,
        override val key: String,
    ) : AccountDetailListItem

    /**
     * Stands in for the transactions when the account has none and none are syncing.
     */
    data object NoTransactions : AccountDetailListItem {
        override val key: String = "no-transactions"
    }

    /**
     * Says a background sync of the account's transactions failed.
     */
    data object SyncFailed : AccountDetailListItem {
        override val key: String = "sync-failed"
    }

    /**
     * Says the account's transactions are syncing.
     */
    data object Syncing : AccountDetailListItem {
        override val key: String = "syncing"
    }

    /**
     * One transaction.
     *
     * @property data What the transaction shows.
     */
    data class Transaction(
        val data: TransactionItemData,
    ) : AccountDetailListItem {
        override val key: String = data.transactionId
    }
}

/**
 * The account's current balance, large, above its name, masked number and type.
 *
 * @param data What the header shows.
 */
@Composable
private fun BalanceHeader(
    data: BalanceHeaderData,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 24.dp,
            ),
    ) {
        Text(
            text = data.balance,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = data.name,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = data.details,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider()
}

/**
 * What a [BalanceHeader] shows.
 *
 * @property balance Current balance in the account's currency, or "—" if unknown.
 * @property details Masked number and type (e.g. "•••• 1234 · Depository").
 * @property name Account name (e.g. "Total Checking").
 */
data class BalanceHeaderData(
    val balance: String,
    val details: String,
    val name: String,
)

/**
 * The header above one date's transactions.
 *
 * @param date The date, formatted for display.
 */
@Composable
private fun DateHeader(
    date: String,
) {
    Text(
        text = date,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 4.dp,
        ),
    )
}

/**
 * Shown in place of transactions when the account has none and none are syncing.
 */
@Composable
private fun NoTransactions() {
    Text(
        text = "No transactions yet",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}

/**
 * A small inline error shown after a background transaction sync fails.
 */
@Composable
private fun SyncFailed() {
    Text(
        text = "Couldn't load transactions. Pull to refresh.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(
            horizontal = 16.dp,
            vertical = 12.dp,
        ),
    )
}

/**
 * A small status row shown while the account's transactions are syncing.
 */
@Composable
private fun Syncing() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(
            horizontal = 16.dp,
            vertical = 12.dp,
        ),
    ) {
        CircularProgressIndicator(
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Syncing transactions…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One transaction: its name, a pending marker, and its signed amount, with inflows highlighted.
 *
 * @param data What the transaction shows.
 */
@Composable
private fun TransactionItem(
    data: TransactionItemData,
) {
    val amountColor = if (data.isInflow) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val amountWeight = if (data.isInflow) FontWeight.SemiBold else null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 8.dp,
            ),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = data.name,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (data.isPending) {
                Text(
                    text = "Pending",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = data.amount,
            style = MaterialTheme.typography.bodyLarge,
            color = amountColor,
            fontWeight = amountWeight,
        )
    }
}

/**
 * What a [TransactionItem] shows.
 *
 * @property amount Amount signed from the account holder's view (e.g. "-$4.50" or "+$20.00").
 * @property isInflow Whether the transaction brings money into the account.
 * @property isPending Whether the transaction hasn't posted yet.
 * @property name Merchant name, or the transaction's name when the merchant is unknown.
 * @property transactionId Stable identifier of the transaction.
 */
data class TransactionItemData(
    val amount: String,
    val isInflow: Boolean,
    val isPending: Boolean,
    val name: String,
    val transactionId: String,
)
