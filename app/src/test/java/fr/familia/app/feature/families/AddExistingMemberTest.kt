package fr.familia.app.feature.families

import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class AddExistingMemberTest {
    private fun member(id: String, firstName: String, email: String?, profile: MemberProfile = MemberProfile.Adult) =
        Member(id, firstName, email, null, "h1", profile, isAdmin = false, parentIds = emptyList(), uid = null)

    @Test
    fun `the adults with an address of the other families, not yet in the target, each once`() {
        val others = listOf(
            ExistingCandidate("racine", "Famille Un", member("a", "Sam", "sam@example.com")),
            ExistingCandidate("racine", "Famille Un", member("b", "Noé", null)),
            ExistingCandidate("racine", "Famille Un", member("c", "Lou", "lou@example.com", MemberProfile.ChildWithApp)),
            ExistingCandidate("f3", "Famille Trois", member("a", "Sam", "sam@example.com")),
            ExistingCandidate("f3", "Famille Trois", member("d", "Zoé", "zoe@example.com")),
            ExistingCandidate("racine", "Famille Un", member("e", "Ali", "ali@example.com")),
        )
        val shown = existingCandidates(others, targetEmails = setOf("ali@example.com"))
        assertEquals(listOf("Sam", "Zoé"), shown.map { it.member.firstName })
    }
}
