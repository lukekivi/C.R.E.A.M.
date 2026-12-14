package com.lucaskivi.cream.institution

import com.google.android.gms.tasks.Task
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.HttpsCallableReference
import com.google.firebase.functions.HttpsCallableResult
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.CREATE_LINK_TOKEN
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.DISCONNECT_INSTITUTION
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.EXCHANGE_PUBLIC_TOKEN
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.LIST_INSTITUTIONS
import com.lucaskivi.cream.institution.InstitutionRemoteDataSourceImpl.Companion.SYNC_TRANSACTIONS
import com.lucaskivi.cream.institution.model.TransactionDelta
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class InstitutionRemoteDataSourceImplTest {

    private val functions: FirebaseFunctions = mockk()
    private val response = mapOf<String, Any?>("key" to "value")
    private val transformer: InstitutionTransformer = mockk()
    private val sut = InstitutionRemoteDataSourceImpl(
        functions = functions,
        transformer = transformer,
    )

    @AfterEach
    fun tearDown() {
        confirmVerified(
            functions,
            transformer,
        )
    }

    @Nested
    inner class CreateLinkToken {

        @Test
        fun `returns failure when the response can't be transformed`() = runTest {
            // Setup
            val callable = setupCallable(name = CREATE_LINK_TOKEN, responseData = response)
            every { transformer.toLinkToken(response) } throws ClassCastException()

            // Test
            val result = sut.createLinkToken()

            // Verify
            assertTrue(result is NetworkResult.Failure)
            verify {
                functions.getHttpsCallable(CREATE_LINK_TOKEN)
                callable.call()
                transformer.toLinkToken(response)
            }
            confirmVerified(
                callable,
            )
        }

        @Test
        fun `returns the transformed link token`() = runTest {
            // Setup
            val callable = setupCallable(name = CREATE_LINK_TOKEN, responseData = response)
            every { transformer.toLinkToken(response) } returns "lt-abc"
            val expected = NetworkResult.Success("lt-abc")

            // Test
            val result = sut.createLinkToken()

            // Verify
            assertEquals(expected, result)
            verify {
                functions.getHttpsCallable(CREATE_LINK_TOKEN)
                callable.call()
                transformer.toLinkToken(response)
            }
            confirmVerified(
                callable,
            )
        }

        @Test
        fun `wraps exception in failure`() = runTest {
            // Setup
            val callable = setupFailingCallable(name = CREATE_LINK_TOKEN, error = RuntimeException("timeout"))

            // Test
            val result = sut.createLinkToken()

            // Verify
            assertTrue(result is NetworkResult.Failure)
            verify {
                functions.getHttpsCallable(CREATE_LINK_TOKEN)
                callable.call()
            }
            confirmVerified(
                callable,
            )
        }
    }

    @Nested
    inner class DisconnectInstitution {

        @Test
        fun `passes itemId and returns success`() = runTest {
            // Setup
            val callable = setupCallable(name = DISCONNECT_INSTITUTION, responseData = null)
            val expectedRequest = mapOf("itemId" to "item-1")

            // Test
            val result = sut.disconnectInstitution(itemId = "item-1")

            // Verify
            assertTrue(result is NetworkResult.Success)
            verify {
                functions.getHttpsCallable(DISCONNECT_INSTITUTION)
                callable.call(expectedRequest)
            }
            confirmVerified(
                callable,
            )
        }

        @Test
        fun `wraps exception in failure`() = runTest {
            // Setup
            val callable = setupFailingCallable(name = DISCONNECT_INSTITUTION, error = RuntimeException("server error"))

            // Test
            val result = sut.disconnectInstitution(itemId = "item-1")

            // Verify
            assertTrue(result is NetworkResult.Failure)
            verify {
                functions.getHttpsCallable(DISCONNECT_INSTITUTION)
                callable.call(any())
            }
            confirmVerified(
                callable,
            )
        }
    }

    @Nested
    inner class ExchangePublicToken {

        @Test
        fun `passes correct arguments`() = runTest {
            // Setup
            val callable = setupCallable(name = EXCHANGE_PUBLIC_TOKEN, responseData = response)
            every { transformer.toLinkedInstitution(response = any(), institutionId = any()) } returns
                LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item-1")
            val expectedRequest = mapOf(
                "publicToken" to "pt-abc",
                "institutionId" to "ins_3",
                "institutionName" to "Chase",
            )

            // Test
            sut.exchangePublicToken(
                publicToken = "pt-abc",
                institutionId = "ins_3",
                institutionName = "Chase",
            )

            // Verify
            verify {
                functions.getHttpsCallable(EXCHANGE_PUBLIC_TOKEN)
                callable.call(expectedRequest)
                transformer.toLinkedInstitution(response = response, institutionId = "ins_3")
            }
            confirmVerified(
                callable,
            )
        }

        @Test
        fun `returns the transformed institution`() = runTest {
            // Setup
            val callable = setupCallable(name = EXCHANGE_PUBLIC_TOKEN, responseData = response)
            val institution = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item-1")
            every { transformer.toLinkedInstitution(response = response, institutionId = "ins_3") } returns institution
            val expected = NetworkResult.Success(institution)

            // Test
            val result = sut.exchangePublicToken(
                publicToken = "pt-abc",
                institutionId = "ins_3",
                institutionName = "Chase",
            )

            // Verify
            assertEquals(expected, result)
            verify {
                functions.getHttpsCallable(EXCHANGE_PUBLIC_TOKEN)
                callable.call(any())
                transformer.toLinkedInstitution(response = response, institutionId = "ins_3")
            }
            confirmVerified(
                callable,
            )
        }
    }

    @Nested
    inner class ListInstitutions {

        @Test
        fun `returns the transformed institution list`() = runTest {
            // Setup
            val callable = setupCallable(name = LIST_INSTITUTIONS, responseData = response)
            val institution = LinkedInstitutionWithAccounts(
                accounts = emptyList(),
                institution = LinkedInstitution(institutionId = "ins_3", institutionName = "Chase", itemId = "item-1"),
            )
            val institutions = listOf(institution)
            every { transformer.toLinkedInstitutionsWithAccounts(response) } returns institutions
            val expected = NetworkResult.Success(institutions)

            // Test
            val result = sut.listInstitutions()

            // Verify
            assertEquals(expected, result)
            verify {
                functions.getHttpsCallable(LIST_INSTITUTIONS)
                callable.call()
                transformer.toLinkedInstitutionsWithAccounts(response)
            }
            confirmVerified(
                callable,
            )
        }
    }

    @Nested
    inner class SyncTransactions {

        private val delta = TransactionDelta(
            added = emptyList(),
            modified = emptyList(),
            nextCursor = "cursor-next",
            removedIds = emptyList(),
        )

        @Test
        fun `passes itemId and cursor`() = runTest {
            // Setup
            val callable = setupCallable(name = SYNC_TRANSACTIONS, responseData = response)
            every { transformer.toTransactionDelta(response) } returns delta
            val expectedRequest = mapOf("itemId" to "item-1", "cursor" to "cursor-prev")

            // Test
            sut.syncTransactions(itemId = "item-1", cursor = "cursor-prev")

            // Verify
            verify {
                functions.getHttpsCallable(SYNC_TRANSACTIONS)
                callable.call(expectedRequest)
                transformer.toTransactionDelta(response)
            }
            confirmVerified(
                callable,
            )
        }

        @Test
        fun `passes null cursor for initial sync`() = runTest {
            // Setup
            val callable = setupCallable(name = SYNC_TRANSACTIONS, responseData = response)
            every { transformer.toTransactionDelta(response) } returns delta
            val expectedRequest = mapOf("itemId" to "item-1", "cursor" to null)

            // Test
            sut.syncTransactions(itemId = "item-1", cursor = null)

            // Verify
            verify {
                functions.getHttpsCallable(SYNC_TRANSACTIONS)
                callable.call(expectedRequest)
                transformer.toTransactionDelta(response)
            }
            confirmVerified(
                callable,
            )
        }

        @Test
        fun `returns failure when the response can't be transformed`() = runTest {
            // Setup
            val callable = setupCallable(name = SYNC_TRANSACTIONS, responseData = response)
            every { transformer.toTransactionDelta(response) } throws NullPointerException()

            // Test
            val result = sut.syncTransactions(itemId = "item-1", cursor = null)

            // Verify
            assertTrue(result is NetworkResult.Failure)
            verify {
                functions.getHttpsCallable(SYNC_TRANSACTIONS)
                callable.call(any())
                transformer.toTransactionDelta(response)
            }
            confirmVerified(
                callable,
            )
        }

        @Test
        fun `returns the transformed delta`() = runTest {
            // Setup
            val callable = setupCallable(name = SYNC_TRANSACTIONS, responseData = response)
            every { transformer.toTransactionDelta(response) } returns delta
            val expected = NetworkResult.Success(delta)

            // Test
            val result = sut.syncTransactions(itemId = "item-1", cursor = null)

            // Verify
            assertEquals(expected, result)
            verify {
                functions.getHttpsCallable(SYNC_TRANSACTIONS)
                callable.call(any())
                transformer.toTransactionDelta(response)
            }
            confirmVerified(
                callable,
            )
        }
    }

    private fun setupCallable(
        name: String,
        responseData: Any?,
    ): HttpsCallableReference {
        val callable = mockk<HttpsCallableReference>()
        val task = mockk<Task<HttpsCallableResult>>()
        val result = mockk<HttpsCallableResult>()
        every { functions.getHttpsCallable(name) } returns callable
        every { callable.call() } returns task
        every { callable.call(any()) } returns task
        every { task.isComplete } returns true
        every { task.isCanceled } returns false
        every { task.exception } returns null
        every { task.result } returns result
        every { result.getData() } returns responseData
        return callable
    }

    private fun setupFailingCallable(
        name: String,
        error: Exception,
    ): HttpsCallableReference {
        val callable = mockk<HttpsCallableReference>()
        every { functions.getHttpsCallable(name) } returns callable
        every { callable.call() } throws error
        every { callable.call(any()) } throws error
        return callable
    }
}
