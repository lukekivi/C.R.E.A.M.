package com.lucaskivi.cream.link

import com.lucaskivi.cream.link.model.InstitutionLinkResult
import com.plaid.link.result.LinkError
import com.plaid.link.result.LinkExit
import com.plaid.link.result.LinkInstitution as PlaidLinkInstitution
import com.plaid.link.result.LinkSuccess
import com.plaid.link.result.LinkSuccessMetadata
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class LinkInstitutionTest {

    @Nested
    inner class ToInstitutionLinkResult {

        @Test
        fun `falls back to the error message when the display message is blank`() {
            // Setup
            val linkResult = linkExit(errorMessage = "internal failure", displayMessage = "  ")
            val expected = InstitutionLinkResult.Error("internal failure")

            // Test
            val result = linkResult.toInstitutionLinkResult()

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `falls back to the error message when the display message is null`() {
            // Setup
            val linkResult = linkExit(errorMessage = "internal failure", displayMessage = null)
            val expected = InstitutionLinkResult.Error("internal failure")

            // Test
            val result = linkResult.toInstitutionLinkResult()

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `falls back to the generic message when both messages are blank`() {
            // Setup
            val linkResult = linkExit(errorMessage = "  ", displayMessage = null)
            val expected = InstitutionLinkResult.Error(LinkInstitution.FALLBACK_ERROR_MESSAGE)

            // Test
            val result = linkResult.toInstitutionLinkResult()

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `maps a success with an institution to Success`() {
            // Setup
            val institution: PlaidLinkInstitution = mockk {
                every { id } returns "ins_3"
                every { name } returns "Chase"
            }
            val linkResult = linkSuccess(institution)
            val expected = InstitutionLinkResult.Success(
                institutionId = "ins_3",
                institutionName = "Chase",
                publicToken = "public-sandbox-123",
            )

            // Test
            val result = linkResult.toInstitutionLinkResult()

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `maps a success without an institution to the fallback Error`() {
            // Setup
            val linkResult = linkSuccess(institution = null)
            val expected = InstitutionLinkResult.Error(LinkInstitution.FALLBACK_ERROR_MESSAGE)

            // Test
            val result = linkResult.toInstitutionLinkResult()

            // Verify
            assertEquals(expected, result)
        }

        @Test
        fun `maps an exit without an error to Cancelled`() {
            // Setup
            val linkResult: LinkExit = mockk {
                every { error } returns null
            }

            // Test
            val result = linkResult.toInstitutionLinkResult()

            // Verify
            assertEquals(InstitutionLinkResult.Cancelled, result)
        }

        @Test
        fun `uses the display message when present`() {
            // Setup
            val linkResult = linkExit(errorMessage = "internal failure", displayMessage = "Try again later")
            val expected = InstitutionLinkResult.Error("Try again later")

            // Test
            val result = linkResult.toInstitutionLinkResult()

            // Verify
            assertEquals(expected, result)
        }
    }

    private fun linkExit(
        errorMessage: String,
        displayMessage: String?,
    ): LinkExit {
        val error: LinkError = mockk {
            every { this@mockk.errorMessage } returns errorMessage
            every { this@mockk.displayMessage } returns displayMessage
        }
        return mockk {
            every { this@mockk.error } returns error
        }
    }

    private fun linkSuccess(
        institution: PlaidLinkInstitution?,
    ): LinkSuccess {
        val metadata: LinkSuccessMetadata = mockk {
            every { this@mockk.institution } returns institution
        }
        return mockk {
            every { publicToken } returns "public-sandbox-123"
            every { this@mockk.metadata } returns metadata
        }
    }
}
