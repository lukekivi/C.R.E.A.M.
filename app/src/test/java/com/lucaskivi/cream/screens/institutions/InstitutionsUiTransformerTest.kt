package com.lucaskivi.cream.screens.institutions

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.InstitutionWithSyncState
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.screens.institutions.components.AccountItemData
import com.lucaskivi.cream.screens.institutions.components.InstitutionHeaderData
import com.lucaskivi.cream.screens.institutions.components.InstitutionSyncStatus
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

    private val chase = LinkedInstitution(institutionId = "ins_1", institutionName = "Chase", itemId = "item1")
    private val chaseHeader = InstitutionHeaderData(
        institution = chase,
        itemId = "item1",
        name = "Chase",
        syncStatus = InstitutionSyncStatus.Idle,
    )
    private val checking = FinancialAccount(
        accountId = "acc1",
        balanceAvailable = null,
        balanceCurrent = 1234.5,
        displayName = "Total Checking",
        isoCurrencyCode = "USD",
        itemId = "item1",
        mask = "1234",
        subtype = "checking",
        type = FinancialAccountType.DEPOSITORY,
    )
    private val checkingItem = AccountItemData(
        accountId = "acc1",
        balance = "$1,234.50",
        details = "•••• 1234 · Depository",
        name = "Total Checking",
    )
    private val currencyFormatter: CurrencyFormatter = mockk()
    private val financialAccountFormatter: FinancialAccountFormatter = mockk()
    private val transformer = InstitutionsUiTransformer(
        currencyFormatter = currencyFormatter,
        financialAccountFormatter = financialAccountFormatter,
    )

    @AfterEach
    fun tearDown() {
        confirmVerified(currencyFormatter, financialAccountFormatter)
    }

    @Nested
    inner class ToAccountItemData {

        @Test
        fun `shows the name, details, and formatted balance`() {
            // Setup
            every {
                currencyFormatter.format(amount = 1234.5, isoCurrencyCode = "USD", locale = any())
            } returns "$1,234.50"
            every { financialAccountFormatter.formatDetails(checking) } returns "•••• 1234 · Depository"
            val expected = AccountItemData(
                accountId = "acc1",
                balance = "$1,234.50",
                details = "•••• 1234 · Depository",
                name = "Total Checking",
            )

            // Test
            val result = transformer.toAccountItemData(checking)

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(amount = 1234.5, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(checking)
            }
        }
    }

    @Nested
    inner class ToConfirmDisconnect {

        @Test
        fun `names the institution and carries it as the payload`() {
            // Setup
            val expected = InstitutionsDialogData.ConfirmDisconnect(institution = chase, institutionName = "Chase")

            // Test
            val result = transformer.toConfirmDisconnect(chase)

            // Verify
            assertEquals(expected, result)
        }
    }

    @Nested
    inner class ToContent {

        @Test
        fun `shows the empty state when no institutions are linked`() {
            // Test
            val result = transformer.toContent(emptyList())

            // Verify
            assertEquals(InstitutionsContentData.Empty, result)
        }

        @Test
        fun `shows the institutions' list`() {
            // Setup
            every {
                currencyFormatter.format(amount = 1234.5, isoCurrencyCode = "USD", locale = any())
            } returns "$1,234.50"
            every { financialAccountFormatter.formatDetails(checking) } returns "•••• 1234 · Depository"
            val institution = InstitutionWithSyncState(
                accounts = listOf(checking),
                institution = chase,
                syncState = TransactionSyncState.Idle,
            )
            val expected = InstitutionsContentData.Loaded(
                listOf(
                    InstitutionsListItem.Header(chaseHeader),
                    InstitutionsListItem.Account(checkingItem),
                    InstitutionsListItem.Divider("item1-divider"),
                ),
            )

            // Test
            val result = transformer.toContent(listOf(institution))

            // Verify
            assertEquals(expected, result)
            verify {
                currencyFormatter.format(amount = 1234.5, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(checking)
            }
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

    @Nested
    inner class ToInstitutionHeaderData {

        @Test
        fun `shows a failed sync as failed`() {
            // Setup
            val failed = TransactionSyncState.Failed(RuntimeException("sync error"))

            // Test
            val result = transformer.toInstitutionHeaderData(institution = chase, syncState = failed)

            // Verify
            assertEquals(InstitutionSyncStatus.Failed, result.syncStatus)
        }

        @Test
        fun `shows a running sync as syncing`() {
            // Test
            val result = transformer.toInstitutionHeaderData(
                institution = chase,
                syncState = TransactionSyncState.Syncing,
            )

            // Verify
            assertEquals(InstitutionSyncStatus.Syncing, result.syncStatus)
        }

        @Test
        fun `shows the institution's name and carries it as the payload`() {
            // Test
            val result = transformer.toInstitutionHeaderData(institution = chase, syncState = TransactionSyncState.Idle)

            // Verify
            assertEquals(chaseHeader, result)
        }
    }

    @Nested
    inner class ToListItems {

        @Test
        fun `shows each institution's header with its sync status, accounts, and divider in order`() {
            // Setup
            every {
                currencyFormatter.format(amount = 1234.5, isoCurrencyCode = "USD", locale = any())
            } returns "$1,234.50"
            every { financialAccountFormatter.formatDetails(checking) } returns "•••• 1234 · Depository"
            val amex = LinkedInstitution(institutionId = "ins_2", institutionName = "Amex", itemId = "item2")
            val amexHeader = InstitutionHeaderData(
                institution = amex,
                itemId = "item2",
                name = "Amex",
                syncStatus = InstitutionSyncStatus.Syncing,
            )
            val institutions = listOf(
                InstitutionWithSyncState(
                    accounts = listOf(checking),
                    institution = chase,
                    syncState = TransactionSyncState.Idle,
                ),
                InstitutionWithSyncState(
                    accounts = emptyList(),
                    institution = amex,
                    syncState = TransactionSyncState.Syncing,
                ),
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
                currencyFormatter.format(amount = 1234.5, isoCurrencyCode = "USD", locale = any())
                financialAccountFormatter.formatDetails(checking)
            }
        }
    }
}
