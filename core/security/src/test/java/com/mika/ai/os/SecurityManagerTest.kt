package com.mika.ai.os

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityManagerTest {
    @Test
    fun redactSensitive_stripsAllProviderKeys() {
        val raw = "key=AIzaSyAbCdEfGhIjKlMnOpQrStUvWxYz12345 openai=sk-proj1234567890abcdef groq=gsk_1234567890abcdef1234 auth=Bearer eyJhbGciOiJIUzI1NiJ9.abc"
        val cleaned = SecurityManager.redactSensitive(raw)
        assertFalse(cleaned.contains("AIzaSy"))
        assertFalse(cleaned.contains("sk-proj"))
        assertFalse(cleaned.contains("gsk_1234"))
        assertTrue(cleaned.contains("[REDACTED_GEMINI_KEY]"))
        assertTrue(cleaned.contains("[REDACTED_API_KEY]"))
        assertTrue(cleaned.contains("[REDACTED_GROQ_KEY]"))
        assertTrue(cleaned.contains("Bearer [REDACTED]"))
    }
}
