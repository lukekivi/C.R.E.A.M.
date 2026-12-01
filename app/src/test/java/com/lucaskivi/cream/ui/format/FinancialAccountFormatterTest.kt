package com.lucaskivi.cream.ui.format

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class FinancialAccountFormatterTest {

    private val formatter = FinancialAccountFormatter()

    @Nested
    inner class FormatDetails {

        @Test
        fun `puts the masked number before the type`() {
            // Test
            val details = formatter.formatDetails(account(mask = "1234"))

            // Verify
            assertEquals("•••• 1234 · Credit", details)
        }

        @Test
        fun `shows only the type when the mask is unknown`() {
            // Test
            val details = formatter.formatDetails(account(mask = null))

            // Verify
            assertEquals("Credit", details)
        }
    }

    private fun account(
        mask: String?,
    ): FinancialAccount =
        FinancialAccount(
            accountId = "acc1",
            balanceAvailable = null,
            balanceCurrent = null,
            displayName = "Sapphire",
            isoCurrencyCode = "USD",
            itemId = "item1",
            mask = mask,
            subtype = "credit card",
            type = FinancialAccountType.CREDIT,
        )
}
