package com.example

import com.example.domain.License
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sample was made by tools/license.py for an app ID that no phone has asked for. */
class LicenseTest {
    private val key = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAErftNlDmkQNw3SZ/OK8vogf4yjFYGQbzR8IFBSU1cRiG/JkK5CUsxY9Q7M7knsc6wLw1osc/tLvIvpNd3F0XOsw=="
    private val code = "VF1.MEUCIQCvkg3x3fwTGj2ROPbVjqodZo0FB7gSjMKJqkOoL8ojJAIgJfTaHt7CZEGjV1hV9nrd5NJ4yELg7m5P7rno3an-5KM"

    @Test fun acceptsTheCodeForItsOwnPhoneOnly() {
        assertTrue(License.isValid(code, "K7QP-2MXA", key))
        assertFalse(License.isValid(code, "K7QP-2MXB", key))
    }

    @Test fun survivesBeingWrappedByAChatApp() = assertTrue(License.isValid(" " + code.chunked(20).joinToString("\n") + " ", "k7qp-2mxa", key))

    @Test fun findsTheCodeInTheSellersMessage() {
        assertTrue(License.isValid("شكراً إلك! هذا كود VaultFlow Pro مالتك:\n\n$code\n\nانسخه والصقه بخانة الكود داخل التطبيق.", "K7QP-2MXA", key))
        assertTrue(License.isValid("Your code: $code Paste it into the app.", "K7QP-2MXA", key))
    }

    @Test fun rejectsRubbishWithoutCrashing() {
        listOf("", "VF1.", "VF1.abc", "hello", code.dropLast(4), code + "A").forEach { assertFalse(it, License.isValid(it, "K7QP-2MXA", key)) }
        assertFalse(License.isValid(code, "K7QP-2MXA", ""))
    }

    @Test fun appIdIsStableAndReadable() {
        val id = License.appId("device")
        assertEquals(id, License.appId("device"))
        assertTrue(id, Regex("[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}").matches(id))
    }
}
