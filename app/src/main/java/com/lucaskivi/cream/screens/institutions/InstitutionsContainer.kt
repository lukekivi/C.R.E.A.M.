package com.lucaskivi.cream.screens.institutions

import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter

/**
 * The consumer-scoped dependencies of the Institutions screen.
 *
 * @property uiTransformer Converts institutions into what the screen shows.
 */
class InstitutionsContainer(
    val uiTransformer: InstitutionsUiTransformer = InstitutionsUiTransformer(
        currencyFormatter = CurrencyFormatter(),
        financialAccountFormatter = FinancialAccountFormatter(),
    ),
)
