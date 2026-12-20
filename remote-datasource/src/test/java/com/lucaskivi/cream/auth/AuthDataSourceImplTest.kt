package com.lucaskivi.cream.auth

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.model.User
import io.mockk.CapturingSlot
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class AuthDataSourceImplTest {

    private val firebaseAuth: FirebaseAuth = mockk()
    private val transformer: AuthTransformer = mockk()
    private val firebaseUser: FirebaseUser = mockk()
    private val user = User(
        displayName = "Ada",
        email = "ada@example.com",
        uid = "uid-ada",
    )
    private val sut = AuthDataSourceImpl(
        firebaseAuth = firebaseAuth,
        transformer = transformer,
    )

    @AfterEach
    fun tearDown() {
        confirmVerified(
            firebaseAuth,
            transformer,
        )
    }

    @Nested
    inner class AuthStateFlow {

        @Test
        fun `emits null when signed out`() = runTest {
            // Setup
            val listener = setupAuthStateListener()
            every { firebaseAuth.currentUser } returns null

            // Test
            val result = sut.authStateFlow.first()

            // Verify
            assertNull(result)
            verify {
                firebaseAuth.addAuthStateListener(listener.captured)
                firebaseAuth.currentUser
                firebaseAuth.removeAuthStateListener(listener.captured)
            }
        }

        @Test
        fun `emits the transformed user and removes the listener`() = runTest {
            // Setup
            val listener = setupAuthStateListener()
            every { firebaseAuth.currentUser } returns firebaseUser
            every { transformer.toUser(firebaseUser) } returns user

            // Test
            val result = sut.authStateFlow.first()

            // Verify
            assertEquals(user, result)
            verify {
                firebaseAuth.addAuthStateListener(listener.captured)
                firebaseAuth.currentUser
                transformer.toUser(firebaseUser)
                firebaseAuth.removeAuthStateListener(listener.captured)
            }
        }
    }

    @Nested
    inner class CreateUserWithEmail {

        @Test
        fun `returns the transformed user`() = runTest {
            // Setup
            val task = completedTask(firebaseUser)
            every {
                firebaseAuth.createUserWithEmailAndPassword(
                    "ada@example.com",
                    "pw",
                )
            } returns task
            every { transformer.toUser(firebaseUser) } returns user
            val expected = NetworkResult.Success(user)

            // Test
            val result = sut.createUserWithEmail(
                email = "ada@example.com",
                password = "pw",
            )

            // Verify
            assertEquals(expected, result)
            verify {
                firebaseAuth.createUserWithEmailAndPassword(
                    "ada@example.com",
                    "pw",
                )
                transformer.toUser(firebaseUser)
            }
        }

        @Test
        fun `wraps exception in failure`() = runTest {
            // Setup
            every {
                firebaseAuth.createUserWithEmailAndPassword(
                    any(),
                    any(),
                )
            } throws RuntimeException("email taken")

            // Test
            val result = sut.createUserWithEmail(
                email = "ada@example.com",
                password = "pw",
            )

            // Verify
            assertTrue(result is NetworkResult.Failure)
            verify {
                firebaseAuth.createUserWithEmailAndPassword(
                    "ada@example.com",
                    "pw",
                )
            }
        }
    }

    @Nested
    inner class CurrentUser {

        @Test
        fun `is null when signed out`() {
            // Setup
            every { firebaseAuth.currentUser } returns null

            // Test
            val result = sut.currentUser

            // Verify
            assertNull(result)
            verify { firebaseAuth.currentUser }
        }

        @Test
        fun `is the transformed user when signed in`() {
            // Setup
            every { firebaseAuth.currentUser } returns firebaseUser
            every { transformer.toUser(firebaseUser) } returns user

            // Test
            val result = sut.currentUser

            // Verify
            assertEquals(user, result)
            verify {
                firebaseAuth.currentUser
                transformer.toUser(firebaseUser)
            }
        }
    }

    @Nested
    inner class SignInWithEmail {

        @Test
        fun `returns the transformed user`() = runTest {
            // Setup
            val task = completedTask(firebaseUser)
            every {
                firebaseAuth.signInWithEmailAndPassword(
                    "ada@example.com",
                    "pw",
                )
            } returns task
            every { transformer.toUser(firebaseUser) } returns user
            val expected = NetworkResult.Success(user)

            // Test
            val result = sut.signInWithEmail(
                email = "ada@example.com",
                password = "pw",
            )

            // Verify
            assertEquals(expected, result)
            verify {
                firebaseAuth.signInWithEmailAndPassword(
                    "ada@example.com",
                    "pw",
                )
                transformer.toUser(firebaseUser)
            }
        }

        @Test
        fun `wraps exception in failure`() = runTest {
            // Setup
            every {
                firebaseAuth.signInWithEmailAndPassword(
                    any(),
                    any(),
                )
            } throws RuntimeException("bad password")

            // Test
            val result = sut.signInWithEmail(
                email = "ada@example.com",
                password = "pw",
            )

            // Verify
            assertTrue(result is NetworkResult.Failure)
            verify {
                firebaseAuth.signInWithEmailAndPassword(
                    "ada@example.com",
                    "pw",
                )
            }
        }
    }

    @Nested
    inner class SignInWithGoogle {

        private val credential: AuthCredential = mockk()

        @AfterEach
        fun tearDown() {
            unmockkStatic(GoogleAuthProvider::class)
        }

        @Test
        fun `returns the transformed user`() = runTest {
            // Setup
            setupGoogleCredential()
            val task = completedTask(firebaseUser)
            every { firebaseAuth.signInWithCredential(credential) } returns task
            every { transformer.toUser(firebaseUser) } returns user
            val expected = NetworkResult.Success(user)

            // Test
            val result = sut.signInWithGoogle(idToken = "id-token")

            // Verify
            assertEquals(expected, result)
            verify {
                firebaseAuth.signInWithCredential(credential)
                transformer.toUser(firebaseUser)
            }
        }

        @Test
        fun `wraps exception in failure`() = runTest {
            // Setup
            setupGoogleCredential()
            every { firebaseAuth.signInWithCredential(credential) } throws RuntimeException("revoked")

            // Test
            val result = sut.signInWithGoogle(idToken = "id-token")

            // Verify
            assertTrue(result is NetworkResult.Failure)
            verify { firebaseAuth.signInWithCredential(credential) }
        }

        private fun setupGoogleCredential() {
            mockkStatic(GoogleAuthProvider::class)
            every {
                GoogleAuthProvider.getCredential(
                    "id-token",
                    null,
                )
            } returns credential
        }
    }

    @Nested
    inner class SignOut {

        @Test
        fun `signs out of Firebase Auth`() {
            // Setup
            every { firebaseAuth.signOut() } just runs

            // Test
            sut.signOut()

            // Verify
            verify { firebaseAuth.signOut() }
        }
    }

    private fun completedTask(
        user: FirebaseUser,
    ): Task<AuthResult> {
        val task = mockk<Task<AuthResult>>()
        val authResult = mockk<AuthResult>()
        every { task.isComplete } returns true
        every { task.isCanceled } returns false
        every { task.exception } returns null
        every { task.result } returns authResult
        every { authResult.user } returns user
        return task
    }

    private fun setupAuthStateListener(): CapturingSlot<FirebaseAuth.AuthStateListener> {
        val listener = slot<FirebaseAuth.AuthStateListener>()
        every { firebaseAuth.addAuthStateListener(capture(listener)) } answers {
            listener.captured.onAuthStateChanged(firebaseAuth)
        }
        every { firebaseAuth.removeAuthStateListener(any()) } just runs
        return listener
    }
}
