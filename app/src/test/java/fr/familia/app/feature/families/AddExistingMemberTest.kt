package fr.familia.app.feature.families

import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class AddExistingMemberTest {
    private fun member(
        id: String,
        firstName: String,
        email: String?,
        profile: MemberProfile = MemberProfile.Adult,
        parentIds: List<String> = emptyList(),
    ) = Member(id, firstName, email, null, "h1", profile, isAdmin = false, parentIds = parentIds, uid = null)

    @Test
    fun `the members of the other families not yet in the target, children included, each once, by family`() {
        val others = listOf(
            ExistingCandidate("racine", "Famille Un", member("a", "Sam", "sam@example.com")),
            ExistingCandidate("racine", "Famille Un", member("b", "Noé", null, MemberProfile.ChildWithoutApp, listOf("a"))),
            ExistingCandidate("f3", "Famille Trois", member("a", "Sam", "sam@example.com")),
            ExistingCandidate("f3", "Famille Trois", member("d", "Zoé", "zoe@example.com")),
            ExistingCandidate("racine", "Famille Un", member("e", "Ali", "ali@example.com")),
            ExistingCandidate("racine", "Famille Un", member("g", "Max", "max@example.com")),
        )
        val shown = existingCandidates(others, targetIds = setOf("e"), targetEmails = setOf("max@example.com"))
        assertEquals(listOf("Zoé", "Noé", "Sam"), shown.map { it.member.firstName })
    }

    @Test
    fun `a child starts with its parents already in the target family`() {
        val child = member("b", "Noé", null, MemberProfile.ChildWithoutApp, listOf("a", "z"))
        val adults = listOf(member("a", "Sam", "sam@example.com"), member("c", "Lou", "lou@example.com"))
        assertEquals(listOf("a"), parentsAlreadyThere(child, adults))
    }
}
