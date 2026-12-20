package com.lucaskivi.cream.auth

import com.google.firebase.auth.FirebaseUser
import com.lucaskivi.cream.model.User
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class AuthTransformerTest {

    private val transformer = AuthTransformer()

    @Nested
    inner class ToUser {

        @Test
        fun `keeps a null display name and email`() {
            // Setup
            val firebaseUser = firebaseUser(
                displayName = null,
                email = null,
                uid = "uid-ada",
            )
            val expected = User(
                displayName = null,
                email = null,
                uid = "uid-ada",
            )

            // Test
            val result = transformer.toUser(firebaseUser)

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `maps display name, email, and uid`() {
            // Setup
            val firebaseUser = firebaseUser(
                displayName = "Ada",
                email = "ada@example.com",
                uid = "uid-ada",
            )
            val expected = User(
                displayName = "Ada",
                email = "ada@example.com",
                uid = "uid-ada",
            )

            // Test
            val result = transformer.toUser(firebaseUser)

            // Verify
            assertEquals(expected, result)
        }
    }

    private fun firebaseUser(
        displayName: String?,
        email: String?,
        uid: String,
    ): FirebaseUser =
        mockk {
            every { this@mockk.displayName } returns displayName
            every { this@mockk.email } returns email
            every { this@mockk.uid } returns uid
        }
}
