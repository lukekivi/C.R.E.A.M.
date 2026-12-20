package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.InstitutionWithSyncState
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.core.institution.model.TransactionsWithSyncState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

class InstitutionRepositoryTransformerTest {

    private val transformer = InstitutionRepositoryTransformer()

    @Nested
    inner class ToInstitutionWithSyncState {

        @Test
        fun `pairs the institution and its accounts with the sync state`() {
            // Setup
            val account = FinancialAccount(
                accountId = "acc1",
                balanceAvailable = null,
                balanceCurrent = 100.0,
                displayName = "Checking",
                isoCurrencyCode = "USD",
                itemId = "item1",
                mask = "1234",
                subtype = null,
                type = FinancialAccountType.DEPOSITORY,
            )
            val chase = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1")
            val linked = LinkedInstitutionWithAccounts(accounts = listOf(account), institution = chase)
            val syncState = TransactionSyncState.Failed(RuntimeException("remote error"))
            val expected = InstitutionWithSyncState(
                accounts = listOf(account),
                institution = chase,
                syncState = syncState,
            )

            // Test
            val result = transformer.toInstitutionWithSyncState(
                linked = linked,
                syncState = syncState,
            )

            // Verify
            assertEquals(expected, result)
        }
    }

    @Nested
    inner class ToTransactionsWithSyncState {

        @Test
        fun `pairs the transactions with the sync state`() {
            // Setup
            val transactions = listOf(
                Transaction(
                    accountId = "acc1",
                    amount = 10.0,
                    category = null,
                    date = LocalDate.of(2024, 1, 1),
                    isoCurrencyCode = null,
                    merchantName = null,
                    name = "Store",
                    pending = false,
                    transactionId = "tx1",
                ),
            )
            val expected = TransactionsWithSyncState(
                syncState = TransactionSyncState.Syncing,
                transactions = transactions,
            )

            // Test
            val result = transformer.toTransactionsWithSyncState(
                transactions = transactions,
                syncState = TransactionSyncState.Syncing,
            )

            // Verify
            assertEquals(expected, result)
        }
    }
}
