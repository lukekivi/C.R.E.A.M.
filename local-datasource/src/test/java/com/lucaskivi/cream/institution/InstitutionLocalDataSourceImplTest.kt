package com.lucaskivi.cream.institution

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class InstitutionLocalDataSourceImplTest {

    private val dao: InstitutionDao = mockk()
    private val transformer: InstitutionEntityTransformer = mockk()
    private val dataSource = InstitutionLocalDataSourceImpl(
        dao = dao,
        transformer = transformer,
    )

    @AfterEach
    fun tearDown() {
        confirmVerified(
            dao,
            transformer,
        )
    }

    @Nested
    inner class DeleteAccountsExcept {

        @Test
        fun `deletes the accounts that aren't kept`() = runTest {
            // Setup
            val accountIds = listOf("acc1", "acc2")
            coJustRun { dao.deleteAccountsExcept(any()) }

            // Test
            dataSource.deleteAccountsExcept(accountIds)

            // Verify
            coVerify { dao.deleteAccountsExcept(accountIds) }
        }
    }

    @Nested
    inner class DeleteAllInstitutions {

        @Test
        fun `deletes all institutions`() = runTest {
            // Setup
            coJustRun { dao.deleteAllInstitutions() }

            // Test
            dataSource.deleteAllInstitutions()

            // Verify
            coVerify { dao.deleteAllInstitutions() }
        }
    }

    @Nested
    inner class DeleteInstitution {

        @Test
        fun `deletes the institution`() = runTest {
            // Setup
            coJustRun { dao.deleteInstitution(any()) }

            // Test
            dataSource.deleteInstitution("item1")

            // Verify
            coVerify { dao.deleteInstitution("item1") }
        }
    }

    @Nested
    inner class DeleteInstitutionsExcept {

        @Test
        fun `deletes the institutions that aren't kept`() = runTest {
            // Setup
            val itemIds = listOf("item1", "item2")
            coJustRun { dao.deleteInstitutionsExcept(any()) }

            // Test
            dataSource.deleteInstitutionsExcept(itemIds)

            // Verify
            coVerify { dao.deleteInstitutionsExcept(itemIds) }
        }
    }

    @Nested
    inner class DeleteTransactions {

        @Test
        fun `deletes the transactions`() = runTest {
            // Setup
            val transactionIds = listOf("tx1", "tx2")
            coJustRun { dao.deleteTransactions(any()) }

            // Test
            dataSource.deleteTransactions(transactionIds)

            // Verify
            coVerify { dao.deleteTransactions(transactionIds) }
        }
    }

    @Nested
    inner class GetTransactionCursor {

        @Test
        fun `returns the stored cursor`() = runTest {
            // Setup
            coEvery { dao.getTransactionCursor("item1") } returns "cursor-abc"

            // Test
            val result = dataSource.getTransactionCursor("item1")

            // Verify
            assertEquals("cursor-abc", result)
            coVerify { dao.getTransactionCursor("item1") }
        }
    }

    @Nested
    inner class ObserveAccount {

        @Test
        fun `emits null when the account doesn't exist`() = runTest {
            // Setup
            every { dao.observeAccount("acc1") } returns flowOf(null)

            // Test
            val result = dataSource
                .observeAccount("acc1")
                .first()

            // Verify
            assertNull(result)
            verify { dao.observeAccount("acc1") }
        }

        @Test
        fun `emits the transformed account`() = runTest {
            // Setup
            val entity: FinancialAccountEntity = mockk()
            val domain: FinancialAccount = mockk()
            every { dao.observeAccount("acc1") } returns flowOf(entity)
            every { transformer.toFinancialAccount(entity) } returns domain

            // Test
            val result = dataSource
                .observeAccount("acc1")
                .first()

            // Verify
            assertEquals(domain, result)
            verify {
                dao.observeAccount("acc1")
                transformer.toFinancialAccount(entity)
            }
        }
    }

    @Nested
    inner class ObserveInstitutionsWithAccounts {

        @Test
        fun `emits the transformed institutions`() = runTest {
            // Setup
            val entity: InstitutionWithAccountsEntity = mockk()
            val domain: LinkedInstitutionWithAccounts = mockk()
            every { dao.observeInstitutionsWithAccounts() } returns flowOf(listOf(entity))
            every { transformer.toLinkedInstitutionWithAccounts(entity) } returns domain
            val expected = listOf(domain)

            // Test
            val result = dataSource
                .observeInstitutionsWithAccounts()
                .first()

            // Verify
            assertEquals(expected, result)
            verify {
                dao.observeInstitutionsWithAccounts()
                transformer.toLinkedInstitutionWithAccounts(entity)
            }
        }
    }

    @Nested
    inner class ObserveTransactions {

        @Test
        fun `emits the transformed transactions`() = runTest {
            // Setup
            val entity: TransactionEntity = mockk()
            val domain: Transaction = mockk()
            every { dao.observeTransactions("acc1") } returns flowOf(listOf(entity))
            every { transformer.toTransaction(entity) } returns domain
            val expected = listOf(domain)

            // Test
            val result = dataSource
                .observeTransactions("acc1")
                .first()

            // Verify
            assertEquals(expected, result)
            verify {
                dao.observeTransactions("acc1")
                transformer.toTransaction(entity)
            }
        }
    }

    @Nested
    inner class SaveTransactionCursor {

        @Test
        fun `saves the cursor`() = runTest {
            // Setup
            coJustRun { dao.saveTransactionCursor(itemId = any(), cursor = any()) }

            // Test
            dataSource.saveTransactionCursor(itemId = "item1", cursor = "cursor-abc")

            // Verify
            coVerify { dao.saveTransactionCursor(itemId = "item1", cursor = "cursor-abc") }
        }
    }

    @Nested
    inner class UpsertAccounts {

        @Test
        fun `upserts the transformed accounts`() = runTest {
            // Setup
            val domain: FinancialAccount = mockk()
            val entity: FinancialAccountEntity = mockk()
            every { transformer.toFinancialAccountEntity(domain) } returns entity
            coJustRun { dao.upsertAccounts(any()) }

            // Test
            dataSource.upsertAccounts(listOf(domain))

            // Verify
            coVerify {
                transformer.toFinancialAccountEntity(domain)
                dao.upsertAccounts(listOf(entity))
            }
        }
    }

    @Nested
    inner class UpsertInstitutions {

        @Test
        fun `inserts the transformed institutions if absent then updates each one's info`() = runTest {
            // Setup
            val domain = LinkedInstitution(
                institutionId = "ins_3",
                institutionName = "Chase",
                itemId = "item1",
            )
            val entity: LinkedInstitutionEntity = mockk()
            every { transformer.toLinkedInstitutionEntity(domain) } returns entity
            coJustRun { dao.insertInstitutionsIfAbsent(any()) }
            coJustRun { dao.updateInstitutionInfo(itemId = any(), institutionId = any(), institutionName = any()) }

            // Test
            dataSource.upsertInstitutions(listOf(domain))

            // Verify
            coVerify {
                transformer.toLinkedInstitutionEntity(domain)
                dao.insertInstitutionsIfAbsent(listOf(entity))
                dao.updateInstitutionInfo(
                    itemId = "item1",
                    institutionId = "ins_3",
                    institutionName = "Chase",
                )
            }
        }
    }

    @Nested
    inner class UpsertTransactions {

        @Test
        fun `upserts the transformed transactions`() = runTest {
            // Setup
            val domain: Transaction = mockk()
            val entity: TransactionEntity = mockk()
            every { transformer.toTransactionEntity(domain) } returns entity
            coJustRun { dao.upsertTransactions(any()) }

            // Test
            dataSource.upsertTransactions(listOf(domain))

            // Verify
            coVerify {
                transformer.toTransactionEntity(domain)
                dao.upsertTransactions(listOf(entity))
            }
        }
    }
}
