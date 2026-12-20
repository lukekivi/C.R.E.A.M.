package com.lucaskivi.cream.data.repository.auth

import com.lucaskivi.cream.auth.AuthDataSource
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.data.model.User
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.excludeRecords
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import com.lucaskivi.cream.model.User as DataSourceUser

class AuthRepositoryImplTest {

    private val ada = User(displayName = "Ada", email = "ada@example.com", uid = "uid-ada")
    private val adaFromDataSource = DataSourceUser(displayName = "Ada", email = "ada@example.com", uid = "uid-ada")
    private val authDataSource: AuthDataSource = mockk()
    private val error = RuntimeException("network")
    private val institutionRepository: InstitutionRepository = mockk()
    private lateinit var repo: AuthRepositoryImpl
    private val transformer: AuthRepositoryTransformer = mockk()

    @BeforeEach
    fun setUp() {
        every { authDataSource.authStateFlow } returns emptyFlow()
        excludeRecords { authDataSource.authStateFlow }
        every { institutionRepository.refreshInstitutionsAsync() } just runs
        every { transformer.toUser(adaFromDataSource) } returns ada
        repo = AuthRepositoryImpl(
            authDataSource = authDataSource,
            institutionRepository = institutionRepository,
            transformer = transformer,
        )
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(
            authDataSource,
            institutionRepository,
            transformer,
        )
    }

    @Nested
    inner class AuthStateFlow {

        @Test
        fun `emits the transformed user, then null once signed out`() = runTest {
            // Setup
            every { authDataSource.authStateFlow } returns flowOf(adaFromDataSource, null)
            val expected = listOf(ada, null)

            // Test
            val observedRepo = AuthRepositoryImpl(
                authDataSource = authDataSource,
                institutionRepository = institutionRepository,
                transformer = transformer,
            )
            val emitted = observedRepo.authStateFlow.toList()

            // Verify
            assertEquals(expected, emitted)
            verify { transformer.toUser(adaFromDataSource) }
        }
    }

    @Nested
    inner class CreateUserWithEmail {

        @Test
        fun `returns the new user without refreshing institutions`() = runTest {
            // Setup
            coEvery {
                authDataSource.createUserWithEmail(email = "ada@example.com", password = "pw")
            } returns NetworkResult.Success(adaFromDataSource)
            val expected = NetworkResult.Success(ada)

            // Test
            val result = repo.createUserWithEmail(email = "ada@example.com", password = "pw")

            // Verify
            assertEquals(expected, result)
            coVerify { authDataSource.createUserWithEmail(email = "ada@example.com", password = "pw") }
            verify { transformer.toUser(adaFromDataSource) }
            verify(exactly = 0) { institutionRepository.refreshInstitutionsAsync() }
        }
    }

    @Nested
    inner class CurrentUser {

        @Test
        fun `is null when no one is signed in`() {
            // Setup
            every { authDataSource.currentUser } returns null

            // Test
            val user = repo.currentUser

            // Verify
            assertNull(user)
            verify { authDataSource.currentUser }
        }

        @Test
        fun `is the transformed signed-in user`() {
            // Setup
            every { authDataSource.currentUser } returns adaFromDataSource

            // Test
            val user = repo.currentUser

            // Verify
            assertEquals(ada, user)
            verify {
                authDataSource.currentUser
                transformer.toUser(adaFromDataSource)
            }
        }
    }

    @Nested
    inner class SignInWithEmail {

        @Test
        fun `returns the failure without refreshing institutions`() = runTest {
            // Setup
            coEvery {
                authDataSource.signInWithEmail(email = "ada@example.com", password = "pw")
            } returns NetworkResult.Failure(error)
            val expected = NetworkResult.Failure(error)

            // Test
            val result = repo.signInWithEmail(email = "ada@example.com", password = "pw")

            // Verify
            assertEquals(expected, result)
            coVerify { authDataSource.signInWithEmail(email = "ada@example.com", password = "pw") }
            verify(exactly = 0) { institutionRepository.refreshInstitutionsAsync() }
        }

        @Test
        fun `returns the signed-in user and starts refreshing institutions`() = runTest {
            // Setup
            coEvery {
                authDataSource.signInWithEmail(email = "ada@example.com", password = "pw")
            } returns NetworkResult.Success(adaFromDataSource)
            val expected = NetworkResult.Success(ada)

            // Test
            val result = repo.signInWithEmail(email = "ada@example.com", password = "pw")

            // Verify
            assertEquals(expected, result)
            coVerify { authDataSource.signInWithEmail(email = "ada@example.com", password = "pw") }
            verify {
                transformer.toUser(adaFromDataSource)
                institutionRepository.refreshInstitutionsAsync()
            }
        }
    }

    @Nested
    inner class SignInWithGoogle {

        @Test
        fun `returns the failure without refreshing institutions`() = runTest {
            // Setup
            coEvery { authDataSource.signInWithGoogle("id-token") } returns NetworkResult.Failure(error)
            val expected = NetworkResult.Failure(error)

            // Test
            val result = repo.signInWithGoogle("id-token")

            // Verify
            assertEquals(expected, result)
            coVerify { authDataSource.signInWithGoogle("id-token") }
            verify(exactly = 0) { institutionRepository.refreshInstitutionsAsync() }
        }

        @Test
        fun `returns the signed-in user and starts refreshing institutions`() = runTest {
            // Setup
            coEvery { authDataSource.signInWithGoogle("id-token") } returns NetworkResult.Success(adaFromDataSource)
            val expected = NetworkResult.Success(ada)

            // Test
            val result = repo.signInWithGoogle("id-token")

            // Verify
            assertEquals(expected, result)
            coVerify { authDataSource.signInWithGoogle("id-token") }
            verify {
                transformer.toUser(adaFromDataSource)
                institutionRepository.refreshInstitutionsAsync()
            }
        }
    }
}
