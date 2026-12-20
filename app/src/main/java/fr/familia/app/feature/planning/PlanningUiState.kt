package fr.familia.app.feature.planning

import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.events.edit.TargetChoice
import java.time.LocalDate

/** One row of the planning, with what the screen needs to show it. */
data class PlanningItem(
    val event: Event,
    val target: TargetChoice,
    val authorName: String,
    /** The author, for their avatar; null once they have left the family (the name is then shown). */
    val author: Member? = null,
    /** True when this member may edit or delete it (the event view then shows "Modifier"). */
    val canManage: Boolean,
    /** "Qui vient": members of the family who answered yes, and maybe. */
    val coming: Int = 0,
    val maybe: Int = 0,
    /** Those who said yes, for their small avatars in the week of the R1 bis presentation. */
    val comers: List<Member> = emptyList(),
    /** Plusieurs familles (récit 145): its family, for a member of several only; null otherwise. */
    val family: FamilyTag? = null,
)

/** The birthdays and events of one day. Birthdays come first: they last the whole day. */
data class PlanningDay(
    val date: LocalDate,
    val items: List<PlanningItem>,
    val birthdays: List<Birthday> = emptyList(),
    /** Trips (V3) shown on every day they cover. */
    val trips: List<PlanningTrip> = emptyList(),
)

/** A trip the member follows, in the planning (PRD, récit 11). */
data class PlanningTrip(
    val trip: Trip,
    val participants: List<String>,
    val ongoing: Boolean,
    /** Plusieurs familles (récit 145): its family, for a member of several; null otherwise. */
    val family: FamilyTag? = null,
    /** Its followers other than the one who looks, by their accounts, to tell which families it concerns (DESIGN-2). */
    val followers: Set<String> = emptySet(),
    /** DESIGN-2 (17/12): the trip concerns every family of the one who looks, so its mark is not shown. */
    val sharedByAllMyFamilies: Boolean = false,
    /** DEV-9: a trip of a family the member is not in, shared with their account; it opens as a guest there. */
    val guestFamilyId: String? = null,
) {
    /** The mark shown on its card, as in the list « Voyages ». */
    val shownFamily: FamilyTag? get() = family.takeUnless { sharedByAllMyFamilies }
}

sealed interface PlanningUiState {
    data object Loading : PlanningUiState
    /** [today] lets the screen write "Aujourd'hui" and "Demain" in the day headers. */
    data class Success(
        val days: List<PlanningDay>,
        val today: LocalDate,
        val scope: PlanningScope = PlanningScope.Family,
        /** Every day of the trips to come, marked in the month view (PRD, récit 11). */
        val tripDays: Set<LocalDate> = emptySet(),
        /** Plusieurs familles (récit 145): the member's families (empty for a member of one) and the one chosen (null: all). */
        val families: List<FamilyTag> = emptyList(),
        val familyFilter: String? = null,
        /** The accounts of the open family's members other than the one who looks (DESIGN-2: which families a trip concerns). */
        val memberAccounts: Set<String> = emptySet(),
    ) : PlanningUiState
    data object Error : PlanningUiState
}
