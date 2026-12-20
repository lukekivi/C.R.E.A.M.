package com.lucaskivi.cream.institution

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.CREATE_LINK_TOKEN
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.EXCHANGE_PUBLIC_TOKEN
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.LIST_INSTITUTIONS
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.SYNC_TRANSACTIONS
import com.lucaskivi.cream.institution.model.TransactionDelta
import com.lucaskivi.cream.remote.asMap
import com.lucaskivi.cream.remote.asMapList
import com.lucaskivi.cream.remote.contractFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate

class InstitutionTransformerTest {

    private val listInstitutions = contractFixture(LIST_INSTITUTIONS)
    private val institution = listInstitutions["institutions"].asMapList()[0]
    private val account = institution["accounts"].asMapList()[0]
    private val syncTransactions = contractFixture(SYNC_TRANSACTIONS)
    private val transaction = syncTransactions["added"].asMapList()[0]
    private val transformer = InstitutionTransformer()

    @Nested
    inner class ToLinkedInstitution {

        @Test
        fun `combines response fields with the selected institution id`() {
            // Setup
            val response = contractFixture(EXCHANGE_PUBLIC_TOKEN)
            val expected = LinkedInstitution(
                institutionId = "ins_3",
                institutionName = "First Platypus Bank",
                itemId = "item-1",
            )

            // Test
            val institution = transformer.toLinkedInstitution(
                response = response,
                institutionId = "ins_3",
            )

            // Verify
            assertEquals(expected, institution)
        }
    }

    @Nested
    inner class ToLinkedInstitutionsWithAccounts {

        @Test
        fun `handles null optional account fields`() {
            // Setup
            val balance = account["balance"]
                .asMap()
                .with(key = "available", value = null)
                .with(key = "current", value = null)
                .with(key = "isoCurrencyCode", value = null)
            val nullAccount = account
                .with(key = "balance", value = balance)
                .with(key = "mask", value = null)
                .with(key = "subtype", value = null)
                .with(key = "type", value = null)
            val response = institutionsResponse(nullAccount)
            val expected = FinancialAccount(
                accountId = "acc-1",
                balanceAvailable = null,
                balanceCurrent = null,
                displayName = "Plaid Checking",
                isoCurrencyCode = null,
                itemId = "item-1",
                mask = null,
                subtype = null,
                type = FinancialAccountType.OTHER,
            )

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)[0].accounts[0]

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `maps account types case-insensitively`() {
            // Setup
            val response = institutionsResponse(
                account.with(key = "type", value = "depository"),
                account.with(key = "type", value = "Credit"),
                account.with(key = "type", value = "LOAN"),
                account.with(key = "type", value = "investment"),
            )
            val expected = listOf(
                FinancialAccountType.DEPOSITORY,
                FinancialAccountType.CREDIT,
                FinancialAccountType.LOAN,
                FinancialAccountType.INVESTMENT,
            )

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)

            // Verify
            assertEquals(expected, result[0].accounts.map { it.type })
        }

        @Test
        fun `maps an unknown account type to OTHER`() {
            // Setup
            val response = institutionsResponse(account.with(key = "type", value = "brokerage"))

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)

            // Verify
            assertEquals(FinancialAccountType.OTHER, result[0].accounts[0].type)
        }

        @Test
        fun `maps each institution and every account field`() {
            // Setup
            val expectedAccount = FinancialAccount(
                accountId = "acc-1",
                balanceAvailable = 100.5,
                balanceCurrent = 110.25,
                displayName = "Plaid Checking",
                isoCurrencyCode = "USD",
                itemId = "item-1",
                mask = "0000",
                subtype = "checking",
                type = FinancialAccountType.DEPOSITORY,
            )
            val expectedInstitution = LinkedInstitution(
                institutionId = "ins_109508",
                institutionName = "First Platypus Bank",
                itemId = "item-1",
            )
            val expectedGroup = LinkedInstitutionWithAccounts(
                accounts = listOf(expectedAccount),
                institution = expectedInstitution,
            )
            val expected = listOf(expectedGroup)

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(listInstitutions)

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `maps every institution in the response`() {
            // Setup
            val institutions = listOf(
                institution.with(key = "itemId", value = "item1"),
                institution.with(key = "itemId", value = "item2"),
            )
            val response = listInstitutions.with(key = "institutions", value = institutions)
            val expected = listOf("item1", "item2")

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)

            // Verify
            assertEquals(expected, result.map { it.institution.itemId })
        }

        @Test
        fun `returns empty list when nothing is linked`() {
            // Setup
            val response = listInstitutions.with(
                key = "institutions",
                value = emptyList<Map<String, Any?>>(),
            )
            val expected = emptyList<Any>()

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)

            // Verify
            assertEquals(expected, result)
        }
    }

    @Nested
    inner class ToLinkToken {

        @Test
        fun `returns the link token`() {
            // Setup
            val response = contractFixture(CREATE_LINK_TOKEN)

            // Test
            val linkToken = transformer.toLinkToken(response)

            // Verify
            assertEquals("link-sandbox-1", linkToken)
        }
    }

    @Nested
    inner class ToTransactionDelta {

        @Test
        fun `handles absent nullable transaction fields`() {
            // Setup
            val nullTransaction = transaction
                .with(key = "amount", value = 5L)
                .with(key = "category", value = null)
                .with(key = "isoCurrencyCode", value = null)
                .with(key = "merchantName", value = null)
            val response = syncTransactions.with(key = "added", value = listOf(nullTransaction))

            // Test
            val tx = transformer.toTransactionDelta(response).added[0]

            // Verify
            assertNull(tx.isoCurrencyCode)
            assertNull(tx.merchantName)
            assertNull(tx.category)
            assertEquals(5.0, tx.amount, 0.0)
        }

        @Test
        fun `handles empty buckets`() {
            // Setup
            val response = syncTransactions
                .with(key = "added", value = emptyList<Map<String, Any?>>())
                .with(key = "modified", value = emptyList<Map<String, Any?>>())
                .with(key = "removed", value = emptyList<Map<String, Any?>>())
            val expected = TransactionDelta(
                added = emptyList(),
                modified = emptyList(),
                nextCursor = "cursor-1",
                removedIds = emptyList(),
            )

            // Test
            val delta = transformer.toTransactionDelta(response)

            // Verify
            assertEquals(expected, delta)
        }

        @Test
        fun `maps added, modified, removed, and cursor`() {
            // Setup
            val expectedRemovedIds = listOf("tx-removed")

            // Test
            val delta = transformer.toTransactionDelta(syncTransactions)

            // Verify
            assertEquals(1, delta.added.size)
            assertEquals("tx-added", delta.added[0].transactionId)
            assertEquals(1, delta.modified.size)
            assertEquals("tx-modified", delta.modified[0].transactionId)
            assertEquals(expectedRemovedIds, delta.removedIds)
            assertEquals("cursor-1", delta.nextCursor)
        }

        @Test
        fun `maps every transaction field`() {
            // Setup
            val expected = Transaction(
                accountId = "acc-1",
                amount = 12.5,
                category = "Food and Drink",
                date = LocalDate.of(2024, 3, 15),
                isoCurrencyCode = "USD",
                merchantName = "Blue Bottle",
                name = "Blue Bottle Coffee",
                pending = false,
                transactionId = "tx-added",
            )

            // Test
            val tx = transformer.toTransactionDelta(syncTransactions).added[0]

            // Verify
            assertEquals(expected, tx)
        }

        @Test
        fun `throws when a removed entry lacks transactionId`() {
            // Setup
            val map = mapOf(
                "added" to emptyList<Map<String, Any?>>(),
                "modified" to emptyList<Map<String, Any?>>(),
                "removed" to listOf(mapOf("id" to "r1")),
                "cursor" to "cursor-abc",
            )

            // Verify
            assertThrows<NullPointerException> { transformer.toTransactionDelta(map) }
        }
    }

    private fun institutionsResponse(
        vararg accounts: Map<String, Any?>,
    ): Map<String, Any?> {
        val institutions = listOf(institution.with(key = "accounts", value = accounts.toList()))
        return listInstitutions.with(key = "institutions", value = institutions)
    }

    /**
     * Returns a copy of this fixture map with [key]'s value replaced. Fails if the fixture has no
     * such key: variants change values and list contents, never keys, so the `contracts/` fixture
     * stays the only source of the response shape.
     *
     * @param key Fixture key whose value to replace.
     * @param value Replacement value.
     */
    private fun Map<String, Any?>.with(
        key: String,
        value: Any?,
    ): Map<String, Any?> {
        require(key in this) { "Fixture has no \"$key\" key; variants may change values only" }
        return this + (key to value)
    }
}
