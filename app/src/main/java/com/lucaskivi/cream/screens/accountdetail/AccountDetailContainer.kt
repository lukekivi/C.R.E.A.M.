package com.lucaskivi.cream.screens.accountdetail

import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.DateFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter

/**
 * The consumer-scoped dependencies and runtime arguments of the Account detail screen.
 *
 * @property accountId The account the screen shows.
 * @property uiTransformer Converts the account and its transactions into what the screen shows.
 */
class AccountDetailContainer(
    val accountId: String,
    val uiTransformer: AccountDetailUiTransformer = AccountDetailUiTransformer(
        currencyFormatter = CurrencyFormatter(),
        dateFormatter = DateFormatter(),
        financialAccountFormatter = FinancialAccountFormatter(),
    ),
)
