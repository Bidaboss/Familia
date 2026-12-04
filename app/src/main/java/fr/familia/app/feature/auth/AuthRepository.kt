package fr.familia.app.feature.auth

/** The signed-in Google account, as seen by Firebase. */
data class AuthUser(
    val uid: String,
    val email: String?,
    val emailVerified: Boolean,
)

/**
 * Google refused to create the account: the address is not in the family list (the server
 * function beforeFamilySignUp, AUDIT-7). Shown like any address outside the family.
 */
class NotInFamilyException(val email: String?) : Exception("not in the family list")

interface AuthRepository {
    /** The account kept from a previous session, so the app stays signed in. */
    fun currentUser(): AuthUser?

    /** Throws [NotInFamilyException] when the server refuses to create the account. */
    suspend fun signInWithGoogleIdToken(idToken: String): AuthUser

    fun signOut()
}
