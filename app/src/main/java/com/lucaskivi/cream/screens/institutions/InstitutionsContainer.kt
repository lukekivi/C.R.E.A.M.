package com.lucaskivi.cream.screens.institutions

import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter

/**
 * The consumer-scoped dependencies of the Institutions screen. Built by
 * [InstitutionsViewModel.factory], so it lives as long as the [InstitutionsViewModel] it builds.
 */
class InstitutionsContainer {
    /**
     * Converts institutions into what the screen shows.
     */
    val uiTransformer = InstitutionsUiTransformer(
        currencyFormatter = CurrencyFormatter(),
        financialAccountFormatter = FinancialAccountFormatter(),
    )
}
