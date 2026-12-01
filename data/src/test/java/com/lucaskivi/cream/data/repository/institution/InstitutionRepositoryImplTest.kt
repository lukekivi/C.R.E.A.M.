package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction
import com.lucaskivi.cream.institution.InstitutionLocalDataSource
import com.lucaskivi.cream.institution.InstitutionRemoteDataSource
import com.lucaskivi.cream.institution.model.TransactionDelta
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

class InstitutionRepositoryImplTest {

    private val local: InstitutionLocalDataSource = mockk(relaxed = true)
    private val remote: InstitutionRemoteDataSource = mockk()
    private val repo = InstitutionRepositoryImpl(
        localDataSource = local,
        remoteDataSource = remote,
    )

    @Nested
    inner class ClearLocalCache {

        @Test
        fun `deletes all institutions locally without calling remote`() = runTest {
            // Setup
            val expected = NetworkResult.Success(Unit)

            // Test
            val result = repo.clearLocalCache()

            // Verify
            assertEquals(expected, result)
            coVerify { local.deleteAllInstitutions() }
            confirmVerified(remote, local)
        }

        @Test
        fun `returns failure when the local delete throws`() = runTest {
            // Setup
            val error = RuntimeException("disk error")
            coEvery { local.deleteAllInstitutions() } throws error
            val expected = NetworkResult.Failure(error)

            // Test
            val result = repo.clearLocalCache()

            // Verify
            assertEquals(expected, result)
            coVerify { local.deleteAllInstitutions() }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class CreateLinkToken {

        @Test
        fun `delegates to remote`() = runTest {
            // Setup
            val expected = NetworkResult.Success("lt-abc")
            coEvery { remote.createLinkToken() } returns expected

            // Test
            val result = repo.createLinkToken()

            // Verify
            assertEquals(expected, result)
            coVerify { remote.createLinkToken() }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class DisconnectInstitution {

        @Test
        fun `calls remote then deletes locally`() = runTest {
            // Setup
            coEvery { remote.disconnectInstitution("item1") } returns NetworkResult.Success(Unit)

            // Test
            val result = repo.disconnectInstitution("item1")

            // Verify
            assertInstanceOf(NetworkResult.Success::class.java, result)
            coVerify {
                remote.disconnectInstitution("item1")
                local.deleteInstitution("item1")
            }
            confirmVerified(remote, local)
        }

        @Test
        fun `returns failure and skips local delete when remote fails`() = runTest {
            // Setup
            val error = RuntimeException("remote error")
            coEvery { remote.disconnectInstitution("item1") } returns NetworkResult.Failure(error)

            // Test
            val result = repo.disconnectInstitution("item1")

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            coVerify(exactly = 0) { local.deleteInstitution(any()) }
            coVerify { remote.disconnectInstitution("item1") }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class LinkInstitution {

        @Test
        fun `exchanges token then refreshes institutions`() = runTest {
            // Setup
            val institution = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1")
            coEvery {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            } returns NetworkResult.Success(institution)
            coEvery { remote.listInstitutions() } returns NetworkResult.Success(emptyList())

            // Test
            val result = repo.linkInstitution(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")

            // Verify
            assertInstanceOf(NetworkResult.Success::class.java, result)
            coVerify {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
                remote.listInstitutions()
                local.upsertInstitutions(emptyList())
                local.upsertAccounts(emptyList())
            }
            confirmVerified(remote, local)
        }

        @Test
        fun `returns failure when exchangePublicToken fails`() = runTest {
            // Setup
            val error = RuntimeException("network error")
            coEvery {
                remote.exchangePublicToken(publicToken = any(), institutionId = any(), institutionName = any())
            } returns NetworkResult.Failure(error)

            // Test
            val result = repo.linkInstitution(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            assertEquals(error, (result as NetworkResult.Failure).cause)
            coVerify(exactly = 0) { remote.listInstitutions() }
            coVerify {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
            }
            confirmVerified(remote, local)
        }

        @Test
        fun `returns failure when listInstitutions fails`() = runTest {
            // Setup
            coEvery {
                remote.exchangePublicToken(publicToken = any(), institutionId = any(), institutionName = any())
            } returns NetworkResult.Success(
                LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1"),
            )
            val error = RuntimeException("server error")
            coEvery { remote.listInstitutions() } returns NetworkResult.Failure(error)

            // Test
            val result = repo.linkInstitution(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            coVerify {
                remote.exchangePublicToken(publicToken = "tok", institutionId = "ins_3", institutionName = "Chase")
                remote.listInstitutions()
            }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class ObserveAccount {

        @Test
        fun `delegates to local`() = runTest {
            // Setup
            val account = financialAccount()
            every { local.observeAccount("acc1") } returns flowOf(account)

            // Test
            val observed = repo
                .observeAccount("acc1")
                .first()

            // Verify
            assertEquals(account, observed)
            verify { local.observeAccount("acc1") }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class ObserveInstitutionsWithAccounts {

        @Test
        fun `delegates to local`() = runTest {
            // Setup
            val institution = LinkedInstitutionWithAccounts(
                accounts = emptyList(),
                institution = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1"),
            )
            val institutions = listOf(institution)
            every { local.observeInstitutionsWithAccounts() } returns flowOf(institutions)

            // Test
            val observed = repo
                .observeInstitutionsWithAccounts()
                .first()

            // Verify
            assertEquals(institutions, observed)
            verify { local.observeInstitutionsWithAccounts() }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class ObserveTransactions {

        @Test
        fun `delegates to local`() = runTest {
            // Setup
            val transactions = listOf(transaction())
            every { local.observeTransactions("acc1") } returns flowOf(transactions)

            // Test
            val observed = repo
                .observeTransactions("acc1")
                .first()

            // Verify
            assertEquals(transactions, observed)
            verify { local.observeTransactions("acc1") }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class RefreshInstitutions {

        @Test
        fun `returns failure when remote fails`() = runTest {
            // Setup
            val error = RuntimeException("remote error")
            coEvery { remote.listInstitutions() } returns NetworkResult.Failure(error)

            // Test
            val result = repo.refreshInstitutions()

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            coVerify(exactly = 0) { local.upsertInstitutions(any()) }
            coVerify { remote.listInstitutions() }
            confirmVerified(remote, local)
        }

        @Test
        fun `upserts institutions and accounts from remote`() = runTest {
            // Setup
            val institution = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item1")
            val accounts = listOf(financialAccount())
            val institutions = listOf(LinkedInstitutionWithAccounts(accounts = accounts, institution = institution))
            coEvery { remote.listInstitutions() } returns NetworkResult.Success(institutions)

            // Test
            val result = repo.refreshInstitutions()

            // Verify
            assertInstanceOf(NetworkResult.Success::class.java, result)
            coVerify {
                remote.listInstitutions()
                local.upsertInstitutions(listOf(institution))
                local.upsertAccounts(accounts)
            }
            confirmVerified(remote, local)
        }
    }

    @Nested
    inner class SyncTransactions {

        @Test
        fun `passes null cursor on first sync`() = runTest {
            // Setup
            coEvery { local.getTransactionCursor("item1") } returns null
            val delta = TransactionDelta(
                added = emptyList(),
                modified = emptyList(),
                nextCursor = "cursor-first",
                removedIds = emptyList(),
            )
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Success(delta)

            // Test
            repo.syncTransactions("item1")

            // Verify
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = "cursor-first")
            }
            confirmVerified(remote, local)
        }

        @Test
        fun `reads cursor, applies delta, saves new cursor`() = runTest {
            // Setup
            coEvery { local.getTransactionCursor("item1") } returns "cursor-old"
            val delta = TransactionDelta(
                added = listOf(transaction(id = "tx1")),
                modified = listOf(transaction(id = "tx2")),
                nextCursor = "cursor-new",
                removedIds = listOf("tx3"),
            )
            coEvery {
                remote.syncTransactions(itemId = "item1", cursor = "cursor-old")
            } returns NetworkResult.Success(delta)

            // Test
            val result = repo.syncTransactions("item1")

            // Verify
            assertInstanceOf(NetworkResult.Success::class.java, result)
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = "cursor-old")
                local.upsertTransactions(delta.added + delta.modified)
                local.deleteTransactions(delta.removedIds)
                local.saveTransactionCursor(itemId = "item1", cursor = "cursor-new")
            }
            confirmVerified(remote, local)
        }

        @Test
        fun `returns failure and skips local writes when remote fails`() = runTest {
            // Setup
            val error = RuntimeException("remote error")
            coEvery { local.getTransactionCursor("item1") } returns null
            coEvery { remote.syncTransactions(itemId = "item1", cursor = null) } returns NetworkResult.Failure(error)

            // Test
            val result = repo.syncTransactions("item1")

            // Verify
            assertInstanceOf(NetworkResult.Failure::class.java, result)
            coVerify(exactly = 0) {
                local.upsertTransactions(any())
                local.deleteTransactions(any())
                local.saveTransactionCursor(itemId = any(), cursor = any())
            }
            coVerify {
                local.getTransactionCursor("item1")
                remote.syncTransactions(itemId = "item1", cursor = null)
            }
            confirmVerified(remote, local)
        }
    }

    private fun financialAccount(
        id: String = "acc1",
    ): FinancialAccount =
        FinancialAccount(
            accountId = id,
            balanceAvailable = null,
            balanceCurrent = null,
            displayName = "Checking",
            isoCurrencyCode = null,
            itemId = "item1",
            mask = null,
            subtype = null,
            type = FinancialAccountType.DEPOSITORY,
        )

    private fun transaction(
        id: String = "tx1",
    ): Transaction =
        Transaction(
            accountId = "acc1",
            amount = 10.0,
            category = null,
            date = LocalDate.of(2024, 1, 1),
            isoCurrencyCode = null,
            merchantName = null,
            name = "Store",
            pending = false,
            transactionId = id,
        )
}
