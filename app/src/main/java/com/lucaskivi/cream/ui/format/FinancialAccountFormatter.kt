package com.lucaskivi.cream.ui.format

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType

/**
 * Formats financial accounts for display.
 */
class FinancialAccountFormatter {

    /**
     * Formats [account]'s type label, preceded by its masked number when known
     * (e.g. "•••• 1234 · Depository").
     *
     * @param account Account to describe.
     */
    fun formatDetails(
        account: FinancialAccount,
    ): String {
        val maskedNumber = account.mask?.let { "•••• $it" }
        return listOfNotNull(
            maskedNumber,
            toLabel(account.type),
        ).joinToString(" · ")
    }

    /**
     * Returns a human-readable label for [type] (e.g. "Depository").
     *
     * @param type Account type to label.
     */
    private fun toLabel(
        type: FinancialAccountType,
    ): String =
        type.name
            .lowercase()
            .replaceFirstChar { it.titlecase() }
}
