package fr.familia.app.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** « Verrouiller les inscriptions » (AUDIT-7): reading the refusal of the server function. */
class FirebaseAuthRepositoryTest {

    @Test
    fun `the refusal of the server function is recognised inside Google's message`() {
        val message = "An internal error has occurred. [ BLOCKING_FUNCTION_ERROR_RESPONSE:" +
            "HTTP Cloud Function returned an error: {\"error\":{\"message\":\"FAMILIA_NOT_IN_FAMILY\",\"status\":\"PERMISSION_DENIED\"}} ]"
        assertTrue(FirebaseAuthRepository.isNotInFamily(message))
    }

    @Test
    fun `any other failure is not taken for a refusal`() {
        assertFalse(FirebaseAuthRepository.isNotInFamily("An internal error has occurred."))
        assertFalse(FirebaseAuthRepository.isNotInFamily(null))
    }

    @Test
    fun `the address is read from the Google token`() {
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"iss":"https://accounts.google.com","email":"stranger@example.com","email_verified":true}""".toByteArray())
        assertEquals("stranger@example.com", FirebaseAuthRepository.emailOf("header.$payload.signature"))
    }

    @Test
    fun `a token that cannot be read gives no address`() {
        assertNull(FirebaseAuthRepository.emailOf("token"))
        assertNull(FirebaseAuthRepository.emailOf("a.%%%.c"))
    }
}
