package com.lucaskivi.cream.data.repository.coldstart

import com.lucaskivi.cream.data.model.User
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class ColdStartRepositoryImplTest {

    private val authRepository: AuthRepository = mockk()
    private val institutionRepository: InstitutionRepository = mockk()
    private val repo = ColdStartRepositoryImpl(
        authRepository = authRepository,
        institutionRepository = institutionRepository,
    )

    @BeforeEach
    fun setUp() {
        every { institutionRepository.refreshInstitutionsAsync() } just runs
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(
            authRepository,
            institutionRepository,
        )
    }

    @Nested
    inner class Start {

        @Test
        fun `doesn't refresh institutions while signed out`() {
            // Setup
            every { authRepository.currentUser } returns null

            // Test
            repo.start()

            // Verify
            verify { authRepository.currentUser }
            verify(exactly = 0) { institutionRepository.refreshInstitutionsAsync() }
        }

        @Test
        fun `starts refreshing institutions when a user is signed in`() {
            // Setup
            every { authRepository.currentUser } returns User(displayName = "Ada", email = "ada@example.com", uid = "uid-ada")

            // Test
            repo.start()

            // Verify
            verify {
                authRepository.currentUser
                institutionRepository.refreshInstitutionsAsync()
            }
        }
    }
}
