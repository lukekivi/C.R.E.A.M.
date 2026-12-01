package com.lucaskivi.cream.ui.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.util.Locale

class CurrencyFormatterTest {

    private val formatter = CurrencyFormatter()

    @Nested
    inner class Format {

        @Test
        fun `falls back to US dollars when the code is null`() {
            // Test
            val formatted = formatter.format(amount = 1234.5, isoCurrencyCode = null, locale = Locale.US)

            // Verify
            assertEquals("$1,234.50", formatted)
        }

        @Test
        fun `falls back to US dollars when the code isn't recognized`() {
            // Test
            val formatted = formatter.format(amount = 1234.5, isoCurrencyCode = "NOT_A_CODE", locale = Locale.US)

            // Verify
            assertEquals("$1,234.50", formatted)
        }

        @Test
        fun `formats US dollars`() {
            // Test
            val formatted = formatter.format(amount = 1234.5, isoCurrencyCode = "USD", locale = Locale.US)

            // Verify
            assertEquals("$1,234.50", formatted)
        }

        @Test
        fun `keeps the sign of a negative amount`() {
            // Test
            val formatted = formatter.format(amount = -42.0, isoCurrencyCode = "USD", locale = Locale.US)

            // Verify
            assertEquals("-$42.00", formatted)
        }

        @Test
        fun `lays the amount out for the locale`() {
            // Test
            val formatted = formatter.format(amount = 1234.5, isoCurrencyCode = "EUR", locale = Locale.GERMANY)
            val normalized = formatted.replace(oldChar = '\u00A0', newChar = ' ')

            // Verify
            assertEquals("1.234,50 €", normalized)
        }

        @Test
        fun `shows a placeholder when the amount is null`() {
            // Test
            val formatted = formatter.format(amount = null, isoCurrencyCode = "USD", locale = Locale.US)

            // Verify
            assertEquals("—", formatted)
        }

        @Test
        fun `uses the currency's own fraction digits`() {
            // Test
            val formatted = formatter.format(amount = 1234.0, isoCurrencyCode = "JPY", locale = Locale.US)

            // Verify
            assertEquals("¥1,234", formatted)
        }

        @Test
        fun `uses the given currency`() {
            // Test
            val formatted = formatter.format(amount = 1234.5, isoCurrencyCode = "EUR", locale = Locale.US)

            // Verify
            assertEquals("€1,234.50", formatted)
        }
    }
}
