package com.lucaskivi.cream.institution

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.Transaction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

class InstitutionEntityTransformerTest {

    private val transformer = InstitutionEntityTransformer()

    @Nested
    inner class ToFinancialAccount {

        @Test
        fun `handles null optional fields`() {
            // Setup
            val entity = FinancialAccountEntity(
                accountId = "acc2",
                balanceAvailable = null,
                balanceCurrent = null,
                displayName = "Savings",
                isoCurrencyCode = null,
                itemId = "item2",
                mask = null,
                subtype = null,
                type = "OTHER",
            )

            // Test
            val domain = transformer.toFinancialAccount(entity)

            // Verify
            assertNull(domain.mask)
            assertNull(domain.subtype)
            assertNull(domain.balanceCurrent)
            assertNull(domain.balanceAvailable)
            assertNull(domain.isoCurrencyCode)
        }

        @Test
        fun `maps all fields including type`() {
            // Setup
            val entity = FinancialAccountEntity(
                accountId = "acc1",
                balanceAvailable = 950.0,
                balanceCurrent = 1000.0,
                displayName = "Total Checking",
                isoCurrencyCode = "USD",
                itemId = "item1",
                mask = "1234",
                subtype = "checking",
                type = "DEPOSITORY",
            )

            // Test
            val domain = transformer.toFinancialAccount(entity)

            // Verify
            assertEquals("acc1", domain.accountId)
            assertEquals("item1", domain.itemId)
            assertEquals("Total Checking", domain.displayName)
            assertEquals("1234", domain.mask)
            assertEquals(FinancialAccountType.DEPOSITORY, domain.type)
            assertEquals("checking", domain.subtype)
            assertEquals(1000.0, domain.balanceCurrent!!, 0.0)
            assertEquals(950.0, domain.balanceAvailable!!, 0.0)
            assertEquals("USD", domain.isoCurrencyCode)
        }

        @Test
        fun `returns OTHER for unknown type string`() {
            // Setup
            val entity = FinancialAccountEntity(
                accountId = "acc1",
                balanceAvailable = null,
                balanceCurrent = null,
                displayName = "Unknown",
                isoCurrencyCode = null,
                itemId = "item1",
                mask = null,
                subtype = null,
                type = "BROKERAGE",
            )

            // Test
            val domain = transformer.toFinancialAccount(entity)

            // Verify
            assertEquals(FinancialAccountType.OTHER, domain.type)
        }
    }

    @Nested
    inner class ToFinancialAccountEntity {

        @Test
        fun `round-trips through toFinancialAccount for every type`() {
            for (type in FinancialAccountType.entries) {
                // Setup
                val original = FinancialAccount(
                    accountId = "acc",
                    balanceAvailable = null,
                    balanceCurrent = null,
                    displayName = "Acct",
                    isoCurrencyCode = null,
                    itemId = "item",
                    mask = null,
                    subtype = null,
                    type = type,
                )

                // Test
                val entity = transformer.toFinancialAccountEntity(original)
                val roundTripped = transformer.toFinancialAccount(entity)

                // Verify
                assertEquals(original, roundTripped, "Round-trip failed for $type")
            }
        }

        @Test
        fun `stores type as enum name`() {
            // Setup
            val domain = FinancialAccount(
                accountId = "acc1",
                balanceAvailable = null,
                balanceCurrent = null,
                displayName = "Savings",
                isoCurrencyCode = null,
                itemId = "item1",
                mask = null,
                subtype = null,
                type = FinancialAccountType.CREDIT,
            )

            // Test
            val entity = transformer.toFinancialAccountEntity(domain)

            // Verify
            assertEquals("CREDIT", entity.type)
        }
    }

    @Nested
    inner class ToLinkedInstitution {

        @Test
        fun `maps all fields`() {
            // Setup
            val entity = LinkedInstitutionEntity(
                institutionId = "ins_3",
                institutionName = "Chase",
                itemId = "item1",
                transactionCursor = "cursor-abc",
            )

            // Test
            val domain = transformer.toLinkedInstitution(entity)

            // Verify
            assertEquals("item1", domain.itemId)
            assertEquals("ins_3", domain.institutionId)
            assertEquals("Chase", domain.institutionName)
        }
    }

    @Nested
    inner class ToLinkedInstitutionEntity {

        @Test
        fun `maps all fields with a null transaction cursor`() {
            // Setup
            val domain = LinkedInstitution(
                institutionId = "ins_3",
                institutionName = "Chase",
                itemId = "item1",
            )

            // Test
            val entity = transformer.toLinkedInstitutionEntity(domain)

            // Verify
            assertEquals("item1", entity.itemId)
            assertEquals("ins_3", entity.institutionId)
            assertEquals("Chase", entity.institutionName)
            assertNull(entity.transactionCursor)
        }

        @Test
        fun `round-trips through toLinkedInstitution`() {
            // Setup
            val original = LinkedInstitution(
                institutionId = "ins_3",
                institutionName = "Chase",
                itemId = "item1",
            )

            // Test
            val entity = transformer.toLinkedInstitutionEntity(original)
            val roundTripped = transformer.toLinkedInstitution(entity)

            // Verify
            assertEquals(original, roundTripped)
        }
    }

    @Nested
    inner class ToLinkedInstitutionWithAccounts {

        @Test
        fun `handles empty accounts list`() {
            // Setup
            val relation = InstitutionWithAccountsEntity(
                accounts = emptyList(),
                institution = LinkedInstitutionEntity(
                    institutionId = "ins_3",
                    institutionName = "Chase",
                    itemId = "item1",
                    transactionCursor = null,
                ),
            )

            // Test
            val domain = transformer.toLinkedInstitutionWithAccounts(relation)

            // Verify
            assertEquals(0, domain.accounts.size)
        }

        @Test
        fun `maps institution and accounts`() {
            // Setup
            val institutionEntity = LinkedInstitutionEntity(
                institutionId = "ins_3",
                institutionName = "Chase",
                itemId = "item1",
                transactionCursor = null,
            )
            val accountEntity = FinancialAccountEntity(
                accountId = "acc1",
                balanceAvailable = null,
                balanceCurrent = 500.0,
                displayName = "Checking",
                isoCurrencyCode = "USD",
                itemId = "item1",
                mask = null,
                subtype = null,
                type = "DEPOSITORY",
            )
            val relation = InstitutionWithAccountsEntity(
                accounts = listOf(accountEntity),
                institution = institutionEntity,
            )

            // Test
            val domain = transformer.toLinkedInstitutionWithAccounts(relation)

            // Verify
            assertEquals("item1", domain.institution.itemId)
            assertEquals("Chase", domain.institution.institutionName)
            assertEquals(1, domain.accounts.size)
            assertEquals("acc1", domain.accounts[0].accountId)
            assertEquals(FinancialAccountType.DEPOSITORY, domain.accounts[0].type)
        }
    }

    @Nested
    inner class ToTransaction {

        @Test
        fun `handles null optional fields`() {
            // Setup
            val entity = TransactionEntity(
                accountId = "acc1",
                amount = 5.0,
                category = null,
                date = LocalDate.of(2024, 1, 1),
                isoCurrencyCode = null,
                merchantName = null,
                name = "Unknown",
                pending = true,
                transactionId = "tx2",
            )

            // Test
            val domain = transformer.toTransaction(entity)

            // Verify
            assertNull(domain.isoCurrencyCode)
            assertNull(domain.merchantName)
            assertNull(domain.category)
        }

        @Test
        fun `maps all fields`() {
            // Setup
            val date = LocalDate.of(2024, 3, 15)
            val entity = TransactionEntity(
                accountId = "acc1",
                amount = 12.50,
                category = "Food and Drink",
                date = date,
                isoCurrencyCode = "USD",
                merchantName = "Blue Bottle",
                name = "Coffee Shop",
                pending = false,
                transactionId = "tx1",
            )

            // Test
            val domain = transformer.toTransaction(entity)

            // Verify
            assertEquals("tx1", domain.transactionId)
            assertEquals("acc1", domain.accountId)
            assertEquals(12.50, domain.amount, 0.0)
            assertEquals("USD", domain.isoCurrencyCode)
            assertEquals(date, domain.date)
            assertEquals("Coffee Shop", domain.name)
            assertEquals("Blue Bottle", domain.merchantName)
            assertEquals(false, domain.pending)
            assertEquals("Food and Drink", domain.category)
        }
    }

    @Nested
    inner class ToTransactionEntity {

        @Test
        fun `round-trips through toTransaction`() {
            // Setup
            val original = Transaction(
                accountId = "acc1",
                amount = 12.50,
                category = "Food and Drink",
                date = LocalDate.of(2024, 3, 15),
                isoCurrencyCode = "USD",
                merchantName = "Blue Bottle",
                name = "Coffee Shop",
                pending = false,
                transactionId = "tx1",
            )

            // Test
            val entity = transformer.toTransactionEntity(original)
            val roundTripped = transformer.toTransaction(entity)

            // Verify
            assertEquals(original, roundTripped)
        }
    }
}
