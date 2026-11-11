package com.lucaskivi.cream.screens.accountdetail

import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.DateFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter

/**
 * The consumer-scoped dependencies of the Account detail screen. Built by
 * [AccountDetailViewModel.factory], so it lives as long as the [AccountDetailViewModel] it builds.
 */
class AccountDetailContainer {
    /**
     * Converts the account and its transactions into what the screen shows.
     */
    val uiTransformer = AccountDetailUiTransformer(
        currencyFormatter = CurrencyFormatter(),
        dateFormatter = DateFormatter(),
        financialAccountFormatter = FinancialAccountFormatter(),
    )
}
