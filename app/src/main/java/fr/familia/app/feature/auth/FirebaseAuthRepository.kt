package fr.familia.app.feature.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.util.Base64

class FirebaseAuthRepository(private val auth: FirebaseAuth) : AuthRepository {

    override fun currentUser(): AuthUser? = auth.currentUser?.toAuthUser()

    override suspend fun signInWithGoogleIdToken(idToken: String): AuthUser {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        // A cut or a dragging network: said as « Pas de réseau », not as an unknown failure.
        val result = try {
            auth.signInWithCredential(credential).await()
        } catch (e: FirebaseNetworkException) {
            throw IOException(e)
        } catch (e: FirebaseAuthException) {
            // The server function beforeFamilySignUp refuses an address outside the family list,
            // and its words come back inside Google's message.
            if (isNotInFamily(e.message)) throw NotInFamilyException(emailOf(idToken))
            throw e
        }
        val user = result.user ?: error("Firebase returned no user after Google sign-in")
        return user.toAuthUser()
    }

    override fun signOut() = auth.signOut()

    private fun FirebaseUser.toAuthUser() = AuthUser(uid = uid, email = email, emailVerified = isEmailVerified)

    internal companion object {
        /** The word of the server function (signupGate.ts, NOT_IN_FAMILY). */
        private const val NOT_IN_FAMILY = "FAMILIA_NOT_IN_FAMILY"

        fun isNotInFamily(message: String?): Boolean = message?.contains(NOT_IN_FAMILY) == true

        /** The address inside the Google token, to name it on the « pas dans la famille » screen. */
        fun emailOf(idToken: String): String? = try {
            val payload = idToken.split('.').getOrNull(1) ?: return null
            val json = String(Base64.getUrlDecoder().decode(payload.trimEnd('=')), Charsets.UTF_8)
            Regex("\"email\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1)
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}
