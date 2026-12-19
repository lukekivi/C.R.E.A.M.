package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.CreamDispatchers
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.data.model.User
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InstitutionSignInRefresherTest {

    private val ada = User(displayName = "Ada", email = "ada@example.com", uid = "uid-ada")
    private val authRepository: AuthRepository = mockk()
    private val authState = MutableSharedFlow<User?>()
    private val grace = User(displayName = "Grace", email = "grace@example.com", uid = "uid-grace")
    private val institutionRepository: InstitutionRepository = mockk()
    private val testScope = TestScope(UnconfinedTestDispatcher())

    @BeforeEach
    fun setUp() {
        every { authRepository.authStateFlow } returns authState
        coEvery { institutionRepository.refreshInstitutions() } returns NetworkResult.Success(Unit)
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(
            authRepository,
            institutionRepository,
        )
    }

    @Nested
    inner class Init {

        @Test
        fun `doesn't refresh again when the signed-in user is emitted again`() = testScope.runTest {
            // Setup
            val renamedAda = ada.copy(
                displayName = "Ada Lovelace",
            )

            // Test
            createRefresher()
            authState.emit(ada)
            authState.emit(ada)
            authState.emit(renamedAda)

            // Verify
            verify { authRepository.authStateFlow }
            coVerify(exactly = 1) { institutionRepository.refreshInstitutions() }
        }

        @Test
        fun `doesn't refresh while signed out`() = testScope.runTest {
            // Test
            createRefresher()
            authState.emit(null)

            // Verify
            verify { authRepository.authStateFlow }
            coVerify(exactly = 0) { institutionRepository.refreshInstitutions() }
        }

        @Test
        fun `refreshes each time a user signs in`() = testScope.runTest {
            // Test
            createRefresher()
            authState.emit(null)
            authState.emit(ada)
            authState.emit(null)
            authState.emit(ada)
            authState.emit(grace)

            // Verify
            verify { authRepository.authStateFlow }
            coVerify(exactly = 3) { institutionRepository.refreshInstitutions() }
        }
    }

    private fun createRefresher() =
        InstitutionSignInRefresher(
            authRepository = authRepository,
            dispatchers = CreamDispatchers(
                default = UnconfinedTestDispatcher(testScope.testScheduler),
            ),
            institutionRepository = institutionRepository,
        )
}
