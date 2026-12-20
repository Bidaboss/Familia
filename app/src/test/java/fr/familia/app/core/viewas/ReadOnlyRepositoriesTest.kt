package fr.familia.app.core.viewas

import fr.familia.app.core.data.GenealogyRepository
import fr.familia.app.core.data.KinPhotoChange
import fr.familia.app.core.data.NotificationRepository
import fr.familia.app.core.model.GiftList
import fr.familia.app.core.model.GiftListKind
import fr.familia.app.core.model.Kin
import fr.familia.app.core.model.KinLink
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.feature.events.FakeEvents
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.FakeRsvps
import fr.familia.app.feature.events.TestFamily
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** « Voir comme » (PRD, rôles): reads pass, writes never reach the real repository. */
class ReadOnlyRepositoriesTest {

    private var refused = 0
    private val guard = ViewAsGuard { refused++ }

    private suspend fun assertRefused(write: suspend () -> Unit) {
        try {
            write()
            fail("the write should have been refused")
        } catch (e: ReadOnlyViewException) {
            // Expected: nothing written.
        }
    }

    @Test
    fun `« Non concerné » is read as the member sees it, never written`() = runTest {
        val real = fr.familia.app.feature.events.bring.FakeBring()
        real.outs.value = setOf("adult1")
        val bring = ReadOnlyBringRepository(real, guard)
        assertEquals(setOf("adult1"), bring.observeOut("e1").first())
        assertRefused { bring.setOut("e1", "adult1", "adult1", out = false) }
        assertEquals(setOf("adult1"), real.outs.value)
        assertEquals(1, refused)
    }

    @Test
    fun `an event is read, never saved nor deleted`() = runTest {
        val event = TestFamily.event("e1", TestFamily.adult)
        val real = FakeEvents(listOf(event))
        val events = ReadOnlyEventRepository(real, guard)
        assertEquals(event, events.observeEvent("e1").first())
        assertEquals(event, events.getEvent("e1"))
        assertRefused { events.saveEvent(event.copy(title = "Autre"), isNew = false) }
        assertRefused { events.deleteEvent("e1") }
        assertTrue(real.saved.isEmpty())
        assertTrue(real.deleted.isEmpty())
        assertEquals(2, refused)
    }

    @Test
    fun `no answer is given for anyone`() = runTest {
        val real = FakeRsvps()
        val rsvps = ReadOnlyRsvpRepository(real, guard)
        assertRefused { rsvps.setRsvp("e1", "adult1", RsvpStatus.Yes, "adult1") }
        assertTrue(real.answers.value.isEmpty())
        assertTrue(rsvps.observeRsvps("e1").first().isEmpty())
    }

    @Test
    fun `the family is read, no member is changed`() = runTest {
        val members = ReadOnlyMemberRepository(FakeMembers(), guard)
        assertEquals(TestFamily.family, members.observeFamily().first())
        assertRefused { members.saveMember(TestFamily.adult.copy(firstName = "Autre"), null) }
        assertRefused { members.removeMember(TestFamily.adult, emptyList()) }
        assertRefused { members.linkAccount("adult1", "uid") }
        assertEquals(3, refused)
    }

    @Test
    fun `the phone is never registered for the member looked at`() = runTest {
        var registered = false
        val real = object : NotificationRepository {
            override suspend fun registerThisDevice(memberId: String) { registered = true }
            override fun observeDayBeforeReminder(memberId: String): Flow<Boolean> = flowOf(false)
            override suspend fun setDayBeforeReminder(memberId: String, enabled: Boolean) = fail("written")
        }
        val notifications = ReadOnlyNotificationRepository(real, guard)
        // The app does not even try (FamiliaApp skips it in « Voir comme »); a call would be refused.
        assertRefused { notifications.registerThisDevice("adult1") }
        assertFalse(registered)
        assertFalse(notifications.observeDayBeforeReminder("adult1").first())
        assertRefused { notifications.setDayBeforeReminder("adult1", true) }
        assertEquals(2, refused)
    }

    @Test
    fun `the member's lists are those the admin may also read, by the same rule`() {
        fun list(id: String, kind: GiftListKind, beneficiary: String, viewers: List<String>, revealed: Boolean = false) =
            GiftList(id, kind, "Liste $id", null, null, beneficiary, viewers, "adult2", "Adult2", revealed)
        // The admin reads these (their own query); the member looked at is adult1.
        val adminLists = listOf(
            list("wishes-adult2", GiftListKind.Wishes, "adult2", emptyList()),
            list("noel", GiftListKind.Own, "kid1", listOf("admin1", "adult1")),
            list("admin-only", GiftListKind.Own, "kid2", listOf("admin1")),
            list("revealed", GiftListKind.Surprise, "adult1", listOf("admin1"), revealed = true),
            list("not-yet", GiftListKind.Surprise, "adult1", listOf("admin1")),
            // The ideas of the family (récit 9 ter): those for someone else, never those for the member.
            list("ideas-adult2", GiftListKind.Ideas, "adult2", emptyList()),
            list("ideas-adult1", GiftListKind.Ideas, "adult1", emptyList()),
        )
        assertEquals(listOf("wishes-adult2", "noel", "revealed", "ideas-adult2"), listsSeenBy(adminLists, "adult1").map { it.id })
    }

    @Test
    fun `a list opened by its id stays hidden from the one it is a surprise for`() {
        fun list(id: String, kind: GiftListKind, beneficiary: String, viewers: List<String>, revealed: Boolean = false) =
            GiftList(id, kind, "Liste $id", null, null, beneficiary, viewers, "adult2", "Adult2", revealed)
        val surprise = list("anniv", GiftListKind.Surprise, "adult1", listOf("admin1", "adult2"))
        assertNull(listSeenBy(surprise, "adult1"))
        assertEquals("anniv", listSeenBy(surprise, "adult2")?.id)
        assertEquals("anniv", listSeenBy(surprise.copy(revealed = true), "adult1")?.id)
        assertNull(listSeenBy(list("ideas-adult1", GiftListKind.Ideas, "adult1", emptyList()), "adult1"))
        assertNull(listSeenBy(null, "adult1"))
    }

    @Test
    fun `the family tree is read, nobody is added, joined or renamed`() = runTest {
        val jeanne = Kin("k1", "Jeanne", living = false, householdId = "h1")
        val inner = object : GenealogyRepository {
            override fun observeKin(): Flow<List<Kin>> = flowOf(listOf(jeanne))
            override fun observeLinks(): Flow<List<KinLink>> = flowOf(emptyList())
            override fun observeWords(memberId: String): Flow<Map<String, String>> = flowOf(emptyMap())
            override fun newKinId(): String = "k2"
            override suspend fun saveKin(kin: Kin, byMemberId: String, firstLink: KinLink?, photo: KinPhotoChange?) = fail("written")
            override suspend fun deleteKin(id: String) = fail("written")
            override suspend fun addLink(link: KinLink, byMemberId: String) = fail("written")
            override suspend fun removeLink(link: KinLink) = fail("written")
            override suspend fun saveWords(memberId: String, words: Map<String, String>) = fail("written")
        }
        val tree = ReadOnlyGenealogyRepository(inner, guard)
        assertEquals(listOf(jeanne), tree.observeKin().first())
        assertRefused { tree.saveKin(jeanne, "admin1") }
        assertRefused { tree.deleteKin("k1") }
        assertRefused { tree.addLink(KinLink.parent("k1", "adult1"), "admin1") }
        assertRefused { tree.removeLink(KinLink.parent("k1", "adult1")) }
        assertRefused { tree.saveWords("adult1", mapOf("k1" to "Mamie")) }
        assertEquals(5, refused)
    }

    @Test
    fun `signing out in « Voir comme » is refused without an exception`() {
        var signedOut = false
        val inner = object : fr.familia.app.feature.auth.AuthRepository {
            override fun currentUser(): fr.familia.app.feature.auth.AuthUser? = null
            override suspend fun signInWithGoogleIdToken(idToken: String): fr.familia.app.feature.auth.AuthUser = error("unused")
            override fun signOut() {
                signedOut = true
            }
        }
        ReadOnlyAuthRepository(inner, guard).signOut()
        assertFalse(signedOut)
        assertEquals(1, refused)
    }
}
