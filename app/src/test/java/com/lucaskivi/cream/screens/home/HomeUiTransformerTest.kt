package com.lucaskivi.cream.screens.home

import com.lucaskivi.cream.data.model.User
import com.lucaskivi.cream.screens.home.components.ProfileSectionData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class HomeUiTransformerTest {

    private val transformer = HomeUiTransformer()

    @Nested
    inner class ToProfileSectionData {

        @Test
        fun `falls back to placeholders without a user`() {
            // Setup
            val expected = ProfileSectionData(initial = "?", name = "there")

            // Test
            val result = transformer.toProfileSectionData(null)

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `falls back to the email without a display name`() {
            // Setup
            val user = User(displayName = null, email = "jane@example.com", uid = "uid")
            val expected = ProfileSectionData(initial = "J", name = "jane@example.com")

            // Test
            val result = transformer.toProfileSectionData(user)

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `uses the display name`() {
            // Setup
            val user = User(displayName = "jane", email = "jane@example.com", uid = "uid")
            val expected = ProfileSectionData(initial = "J", name = "jane")

            // Test
            val result = transformer.toProfileSectionData(user)

            // Verify
            assertEquals(expected, result)
        }
    }
}
