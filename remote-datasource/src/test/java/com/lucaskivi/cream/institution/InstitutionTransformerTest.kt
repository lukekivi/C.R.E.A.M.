package com.lucaskivi.cream.institution

import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate

class InstitutionTransformerTest {

    private val transformer = InstitutionTransformer()

    @Nested
    inner class ToLinkedInstitution {

        @Test
        fun `combines response fields with the selected institution id`() {
            // Test
            val institution = transformer.toLinkedInstitution(
                response = mapOf("itemId" to "item-1", "institutionName" to "Chase"),
                institutionId = "ins_3",
            )

            // Verify
            assertEquals("item-1", institution.itemId)
            assertEquals("ins_3", institution.institutionId)
            assertEquals("Chase", institution.institutionName)
        }
    }

    @Nested
    inner class ToLinkedInstitutionsWithAccounts {

        @Test
        fun `handles null optional account fields`() {
            // Setup
            val response = institutionsResponse(account(type = null))

            // Test
            val account = transformer.toLinkedInstitutionsWithAccounts(response)[0].accounts[0]

            // Verify
            assertNull(account.mask)
            assertEquals(FinancialAccountType.OTHER, account.type)
            assertNull(account.subtype)
            assertNull(account.balanceCurrent)
            assertNull(account.balanceAvailable)
            assertNull(account.isoCurrencyCode)
        }

        @Test
        fun `maps account types case-insensitively`() {
            // Setup
            val response = institutionsResponse(
                account(type = "depository"),
                account(type = "Credit"),
                account(type = "LOAN"),
                account(type = "investment"),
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
            val response = institutionsResponse(account(type = "brokerage"))

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)

            // Verify
            assertEquals(FinancialAccountType.OTHER, result[0].accounts[0].type)
        }

        @Test
        fun `maps each institution and every account field`() {
            // Setup
            val balance = mapOf(
                "current" to 1000.0,
                "available" to 950.0,
                "isoCurrencyCode" to "USD",
            )
            val account = mapOf(
                "accountId" to "acc1",
                "name" to "Total Checking",
                "mask" to "1234",
                "type" to "depository",
                "subtype" to "checking",
                "balance" to balance,
            )
            val response = institutionsResponse(account)

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)[0]

            // Verify
            assertEquals("item1", result.institution.itemId)
            assertEquals("ins_3", result.institution.institutionId)
            assertEquals("Chase", result.institution.institutionName)
            assertEquals(1, result.accounts.size)
            val mapped = result.accounts[0]
            assertEquals("acc1", mapped.accountId)
            assertEquals("item1", mapped.itemId)
            assertEquals("Total Checking", mapped.displayName)
            assertEquals("1234", mapped.mask)
            assertEquals(FinancialAccountType.DEPOSITORY, mapped.type)
            assertEquals("checking", mapped.subtype)
            assertEquals(1000.0, mapped.balanceCurrent!!, 0.0)
            assertEquals(950.0, mapped.balanceAvailable!!, 0.0)
            assertEquals("USD", mapped.isoCurrencyCode)
        }

        @Test
        fun `maps every institution in the response`() {
            // Setup
            fun institution(
                itemId: String,
            ) = mapOf(
                "itemId" to itemId,
                "institutionId" to "ins_3",
                "institutionName" to "Chase",
                "accounts" to emptyList<Map<String, Any?>>(),
            )
            val response = mapOf("institutions" to listOf(institution("item1"), institution("item2")))
            val expected = listOf("item1", "item2")

            // Test
            val result = transformer.toLinkedInstitutionsWithAccounts(response)

            // Verify
            assertEquals(expected, result.map { it.institution.itemId })
        }

        @Test
        fun `returns empty list when nothing is linked`() {
            // Setup
            val response = mapOf("institutions" to emptyList<Map<String, Any?>>())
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
            // Test
            val linkToken = transformer.toLinkToken(mapOf("linkToken" to "lt-abc"))

            // Verify
            assertEquals("lt-abc", linkToken)
        }
    }

    @Nested
    inner class ToTransactionDelta {

        @Test
        fun `handles absent nullable transaction fields`() {
            // Setup
            val transaction = mapOf(
                "transactionId" to "tx2",
                "accountId" to "acc2",
                "amount" to 5L,
                "isoCurrencyCode" to null,
                "date" to "2024-01-01",
                "name" to "Unknown",
                "merchantName" to null,
                "pending" to true,
                "category" to null,
            )

            // Test
            val tx = transformer.toTransactionDelta(deltaResponse(transaction)).added[0]

            // Verify
            assertNull(tx.isoCurrencyCode)
            assertNull(tx.merchantName)
            assertNull(tx.category)
            assertEquals(5.0, tx.amount, 0.0)
        }

        @Test
        fun `handles empty buckets`() {
            // Setup
            val map = mapOf(
                "added" to emptyList<Map<String, Any?>>(),
                "modified" to emptyList<Map<String, Any?>>(),
                "removed" to emptyList<Map<String, Any?>>(),
                "cursor" to "cursor-abc",
            )

            // Test
            val delta = transformer.toTransactionDelta(map)

            // Verify
            assertEquals(0, delta.added.size)
            assertEquals(0, delta.modified.size)
            assertEquals(0, delta.removedIds.size)
            assertEquals("cursor-abc", delta.nextCursor)
        }

        @Test
        fun `maps added, modified, removed, and cursor`() {
            // Setup
            fun txMap(
                id: String,
            ) = mapOf(
                "transactionId" to id,
                "accountId" to "acc1",
                "amount" to 1.0,
                "isoCurrencyCode" to null,
                "date" to "2024-06-01",
                "name" to "Store",
                "merchantName" to null,
                "pending" to false,
                "category" to null,
            )
            val map = mapOf(
                "added" to listOf(txMap("a1")),
                "modified" to listOf(txMap("m1")),
                "removed" to listOf(mapOf("transactionId" to "r1")),
                "cursor" to "cursor-xyz",
            )
            val expectedRemovedIds = listOf("r1")

            // Test
            val delta = transformer.toTransactionDelta(map)

            // Verify
            assertEquals(1, delta.added.size)
            assertEquals("a1", delta.added[0].transactionId)
            assertEquals(1, delta.modified.size)
            assertEquals("m1", delta.modified[0].transactionId)
            assertEquals(expectedRemovedIds, delta.removedIds)
            assertEquals("cursor-xyz", delta.nextCursor)
        }

        @Test
        fun `maps every transaction field`() {
            // Setup
            val transaction = mapOf(
                "transactionId" to "tx1",
                "accountId" to "acc1",
                "amount" to 12.50,
                "isoCurrencyCode" to "USD",
                "date" to "2024-03-15",
                "name" to "Coffee Shop",
                "merchantName" to "Blue Bottle",
                "pending" to false,
                "category" to "Food and Drink",
            )
            val expectedDate = LocalDate.of(2024, 3, 15)

            // Test
            val tx = transformer.toTransactionDelta(deltaResponse(transaction)).added[0]

            // Verify
            assertEquals("tx1", tx.transactionId)
            assertEquals("acc1", tx.accountId)
            assertEquals(12.50, tx.amount, 0.0)
            assertEquals("USD", tx.isoCurrencyCode)
            assertEquals(expectedDate, tx.date)
            assertEquals("Coffee Shop", tx.name)
            assertEquals("Blue Bottle", tx.merchantName)
            assertEquals(false, tx.pending)
            assertEquals("Food and Drink", tx.category)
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

    private fun account(
        type: String?,
    ): Map<String, Any?> {
        val balance = mapOf<String, Any?>(
            "current" to null,
            "available" to null,
            "isoCurrencyCode" to null,
        )
        return mapOf(
            "accountId" to "acc1",
            "name" to "Checking",
            "mask" to null,
            "type" to type,
            "subtype" to null,
            "balance" to balance,
        )
    }

    private fun deltaResponse(
        added: Map<String, Any?>,
    ): Map<String, Any?> =
        mapOf(
            "added" to listOf(added),
            "modified" to emptyList<Map<String, Any?>>(),
            "removed" to emptyList<Map<String, Any?>>(),
            "cursor" to "cursor-abc",
        )

    private fun institutionsResponse(
        vararg accounts: Map<String, Any?>,
    ): Map<String, Any?> {
        val institution = mapOf(
            "itemId" to "item1",
            "institutionId" to "ins_3",
            "institutionName" to "Chase",
            "accounts" to accounts.toList(),
        )
        return mapOf("institutions" to listOf(institution))
    }
}
