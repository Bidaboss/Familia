package fr.familia.app.feature.members.admin

import fr.familia.app.core.data.AppVersionSeen
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class AppVersionRowsTest {

    private fun member(id: String, profile: MemberProfile = MemberProfile.Adult) =
        Member(id, "Prénom $id", null, null, "h1", profile, isAdmin = false, parentIds = emptyList(), uid = null)

    private fun seen(id: String, code: Long) = AppVersionSeen(id, code, "1.0.$code", Instant.EPOCH)

    @Test
    fun `each member with the app gets a line, never a child without it`() {
        val rows = appVersionRows(
            listOf(member("a"), member("k", MemberProfile.ChildWithApp), member("b", MemberProfile.ChildWithoutApp)),
            emptyList(),
            latestVersionCode = 42,
        )
        assertEquals(listOf("a", "k"), rows.map { it.member.id })
    }

    @Test
    fun `at or above the version announced is up to date, below is behind, never seen is unknown`() {
        val rows = appVersionRows(
            listOf(member("a"), member("b"), member("c"), member("d")),
            listOf(seen("a", 42), seen("b", 43), seen("c", 41)),
            latestVersionCode = 42,
        )
        assertEquals(
            listOf(VersionStatus.UpToDate, VersionStatus.UpToDate, VersionStatus.Behind, VersionStatus.Unknown),
            rows.map { it.status },
        )
    }

    @Test
    fun `without a version announced, the newest version seen is the reference`() {
        val rows = appVersionRows(
            listOf(member("a"), member("b"), member("c")),
            listOf(seen("a", 43), seen("b", 41)),
            latestVersionCode = null,
        )
        assertEquals(listOf(VersionStatus.UpToDate, VersionStatus.Behind, VersionStatus.Unknown), rows.map { it.status })
    }

    @Test
    fun `without a version announced, someone who left does not raise the reference`() {
        val rows = appVersionRows(listOf(member("a")), listOf(seen("a", 41), seen("gone", 50)), latestVersionCode = null)
        assertEquals(listOf(VersionStatus.UpToDate), rows.map { it.status })
    }

    @Test
    fun `a version written by someone no longer in the family is left out`() {
        val rows = appVersionRows(listOf(member("a")), listOf(seen("a", 42), seen("gone", 42)), latestVersionCode = 42)
        assertEquals(listOf("a"), rows.map { it.member.id })
    }

    private fun family(vararg members: Member) = Family(households = emptyList(), members = members.toList())

    @Test
    fun `every family at once, each person with the version seen last wherever it was written`() {
        // Plusieurs familles (l'admin, 20/12): a is in both; their phone wrote 41 in Un, then 42 in Deux.
        val un = FamilyVersions("Un", family(member("a"), member("b")), listOf(AppVersionSeen("a", 41, "1.0.41", Instant.ofEpochSecond(10)), seen("b", 40)))
        val deux = FamilyVersions("Deux", family(member("a"), member("c")), listOf(AppVersionSeen("a", 42, "1.0.42", Instant.ofEpochSecond(20))))
        val all = allAppVersionRows(listOf(un, deux), latestVersionCode = 42)
        assertEquals(listOf("Un", "Deux"), all.families.map { it.first.name })
        assertEquals(VersionStatus.UpToDate, all.families[0].second.first { it.member.id == "a" }.status)
        assertEquals(VersionStatus.UpToDate, all.families[1].second.first { it.member.id == "a" }.status)
        // b is behind, c never seen; a counts once.
        assertEquals(2, all.behind)
    }

    @Test
    fun `without a version announced, the newest seen in any family is the reference`() {
        val un = FamilyVersions("Un", family(member("a")), listOf(seen("a", 41)))
        val deux = FamilyVersions("Deux", family(member("c")), listOf(seen("c", 43)))
        val all = allAppVersionRows(listOf(un, deux), latestVersionCode = null)
        assertEquals(VersionStatus.Behind, all.families[0].second.single().status)
        assertEquals(1, all.behind)
    }
}
