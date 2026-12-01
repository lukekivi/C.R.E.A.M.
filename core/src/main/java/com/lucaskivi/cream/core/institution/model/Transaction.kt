package com.lucaskivi.cream.core.institution.model

import java.time.LocalDate

/**
 * A single financial transaction on a [FinancialAccount].
 *
 * Amounts follow the sign convention where positive values represent debits (money leaving the
 * account) and negative values represent credits (money entering). For example, a $10 purchase
 * has [amount] = 10.0 and a $25 refund has [amount] = -25.0.
 *
 * @param accountId Identifier of the [FinancialAccount] this transaction belongs to.
 * @param amount Transaction amount in the account's currency. Positive = debit; negative = credit.
 * @param category Primary category label (e.g. "Food and Drink"), or null if not returned.
 * @param date Date the transaction posted, or the expected post date if still pending.
 * @param isoCurrencyCode ISO 4217 currency code (e.g. "USD"), or null if not returned.
 * @param merchantName Cleaned merchant name, or null if unavailable.
 * @param name Raw transaction name as provided by the institution.
 * @param pending True if the transaction has not yet settled.
 * @param transactionId Stable identifier for this transaction. Used as the primary key in local
 *   storage and for deduplication during delta sync.
 */
data class Transaction(
    val accountId: String,
    val amount: Double,
    val category: String?,
    val date: LocalDate,
    val isoCurrencyCode: String?,
    val merchantName: String?,
    val name: String,
    val pending: Boolean,
    val transactionId: String,
)
