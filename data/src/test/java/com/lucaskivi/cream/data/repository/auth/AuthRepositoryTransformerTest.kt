package com.lucaskivi.cream.data.repository.auth

import com.lucaskivi.cream.data.model.User
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import com.lucaskivi.cream.model.User as DataSourceUser

class AuthRepositoryTransformerTest {

    private val transformer = AuthRepositoryTransformer()

    @Nested
    inner class ToUser {

        @Test
        fun `keeps a null display name and email`() {
            // Setup
            val user = DataSourceUser(displayName = null, email = null, uid = "uid-ada")
            val expected = User(displayName = null, email = null, uid = "uid-ada")

            // Test
            val result = transformer.toUser(user)

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `maps every field`() {
            // Setup
            val user = DataSourceUser(displayName = "Ada", email = "ada@example.com", uid = "uid-ada")
            val expected = User(displayName = "Ada", email = "ada@example.com", uid = "uid-ada")

            // Test
            val result = transformer.toUser(user)

            // Verify
            assertEquals(expected, result)
        }
    }
}
