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
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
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

    @BeforeEach
    fun setUp() {
        every { authDataSource.authStateFlow } returns emptyFlow()
        excludeRecords { authDataSource.authStateFlow }
        every { institutionRepository.refreshInstitutionsAsync() } just runs
        repo = AuthRepositoryImpl(
            authDataSource = authDataSource,
            institutionRepository = institutionRepository,
        )
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(
            authDataSource,
            institutionRepository,
        )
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
            verify(exactly = 0) { institutionRepository.refreshInstitutionsAsync() }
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
            verify { institutionRepository.refreshInstitutionsAsync() }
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
            verify { institutionRepository.refreshInstitutionsAsync() }
        }
    }
}
