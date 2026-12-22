package fr.familia.app.feature.members

import fr.familia.app.core.model.Household
import fr.familia.app.core.model.HouseholdGroup
import fr.familia.app.core.model.Member

sealed interface MembersUiState {
    data object Loading : MembersUiState
    /**
     * The rights are read live, so a chef whose role is removed loses the pencil at once
     * (PRD, « Périmètre d'un chef de famille »).
     */
    data class Success(
        val groups: List<HouseholdGroup>,
        val currentMemberId: String,
        /** The admin principal, shown as such in the list. */
        val ownerId: String? = null,
        /** The admin principal: sees the Administration menu. */
        val isOwner: Boolean = false,
        /** Households that get the rename pencil. */
        val renamableHouseholdIds: Set<String> = emptySet(),
    ) : MembersUiState
    data object Error : MembersUiState
}
