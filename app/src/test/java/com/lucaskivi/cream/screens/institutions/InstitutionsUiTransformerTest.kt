package com.lucaskivi.cream.screens.institutions

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.screens.institutions.components.AccountItemData
import com.lucaskivi.cream.screens.institutions.components.InstitutionHeaderData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsContentData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsDialogData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsListItem
import com.lucaskivi.cream.ui.format.CurrencyFormatter
import com.lucaskivi.cream.ui.format.FinancialAccountFormatter
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class InstitutionsUiTransformerTest {

    private val currencyFormatter: CurrencyFormatter = mockk()
    private val financialAccountFormatter: FinancialAccountFormatter = mockk()
    private val transformer = InstitutionsUiTransformer(
        currencyFormatter = currencyFormatter,
        financialAccountFormatter = financialAccountFormatter,
    )
    private val chase = LinkedInstitution("item1", "ins_1", "Chase")
    private val checking = FinancialAccount(
        accountId = "acc1",
        itemId = "item1",
        displayName = "Total Checking",
        mask = "1234",
        type = FinancialAccountType.DEPOSITORY,
        subtype = "checking",
        balanceCurrent = 1234.5,
        balanceAvailable = null,
        isoCurrencyCode = "USD",
    )

    private val chaseHeader = InstitutionHeaderData("item1", "Chase", chase)
    private val checkingItem = AccountItemData("acc1", "Total Checking", "•••• 1234 · Depository", "$1,234.50")

    @AfterEach
    fun tearDown() {
        confirmVerified(currencyFormatter, financialAccountFormatter)
    }

    @Nested
    inner class ToContent {

        @Test
        fun `shows the institutions' list`() {
            // Setup
            every { currencyFormatter.format(1234.5, "USD", any()) } returns "$1,234.50"
            every { financialAccountFormatter.formatDetails(checking) } returns "•••• 1234 · Depository"
            val institutionWithAccounts = LinkedInstitutionWithAccounts(chase, listOf(checking))
            val expected = InstitutionsContentData.Loaded(
                listOf(
                    InstitutionsListItem.Header(chaseHeader),
                    InstitutionsListItem.Account(checkingItem),
                    InstitutionsListItem.Divider("item1-divider"),
                ),
            )

            // Test
            val result = transformer.toContent(listOf(institutionWithAccounts))

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(1234.5, "USD", any())
                financialAccountFormatter.formatDetails(checking)
            }
        }

        @Test
        fun `shows the empty state when no institutions are linked`() {
            // Test
            val result = transformer.toContent(emptyList())

            // Verify
            assertEquals(InstitutionsContentData.Empty, result)
        }
    }

    @Nested
    inner class ToListItems {

        @Test
        fun `shows each institution's header, accounts, and divider in order`() {
            // Setup
            every { currencyFormatter.format(1234.5, "USD", any()) } returns "$1,234.50"
            every { financialAccountFormatter.formatDetails(checking) } returns "•••• 1234 · Depository"
            val amex = LinkedInstitution("item2", "ins_2", "Amex")
            val amexHeader = InstitutionHeaderData("item2", "Amex", amex)
            val institutions = listOf(
                LinkedInstitutionWithAccounts(chase, listOf(checking)),
                LinkedInstitutionWithAccounts(amex, emptyList()),
            )
            val expected = listOf(
                InstitutionsListItem.Header(chaseHeader),
                InstitutionsListItem.Account(checkingItem),
                InstitutionsListItem.Divider("item1-divider"),
                InstitutionsListItem.Header(amexHeader),
                InstitutionsListItem.Divider("item2-divider"),
            )

            // Test
            val result = transformer.toListItems(institutions)

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(1234.5, "USD", any())
                financialAccountFormatter.formatDetails(checking)
            }
        }
    }

    @Nested
    inner class ToInstitutionHeaderData {

        @Test
        fun `shows the institution's name and carries it as the payload`() {
            // Test
            val result = transformer.toInstitutionHeaderData(chase)

            // Verify
            assertEquals(chaseHeader, result)
        }
    }

    @Nested
    inner class ToAccountItemData {

        @Test
        fun `shows the name, details, and formatted balance`() {
            // Setup
            every { currencyFormatter.format(1234.5, "USD", any()) } returns "$1,234.50"
            every { financialAccountFormatter.formatDetails(checking) } returns "•••• 1234 · Depository"
            val expected = AccountItemData("acc1", "Total Checking", "•••• 1234 · Depository", "$1,234.50")

            // Test
            val result = transformer.toAccountItemData(checking)

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(1234.5, "USD", any())
                financialAccountFormatter.formatDetails(checking)
            }
        }

    }

    @Nested
    inner class ToConfirmDisconnect {

        @Test
        fun `names the institution and carries it as the payload`() {
            // Setup
            val expected = InstitutionsDialogData.ConfirmDisconnect("Chase", chase)

            // Test
            val result = transformer.toConfirmDisconnect(chase)

            // Verify
            assertEquals(expected, result)
        }
    }

    @Nested
    inner class ToDisconnectFailedMessage {

        @Test
        fun `names the institution`() {
            // Test
            val result = transformer.toDisconnectFailedMessage(chase)

            // Verify
            assertEquals("Couldn't disconnect Chase. Please try again.", result)
        }
    }
}
