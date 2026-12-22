package fr.familia.app.feature.members.edit

import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member

sealed interface MemberEditUiState {
    data object Loading : MemberEditUiState

    /** The family is not readable, or the reader may not add a member. */
    data object NotFound : MemberEditUiState

    data class Editing(
        val form: MemberForm,
        val households: List<Household>,
        /** Adults who can be responsible for a child. */
        val adults: List<Member>,
        /** Shown once the admin has tried to save, so empty fields are not red from the start. */
        val errors: Set<FormError>,
        /** True once the form differs from what was opened: leaving then asks for confirmation. */
        val hasChanges: Boolean = false,
        val isSaving: Boolean = false,
        val saveFailed: Boolean = false,
    ) : MemberEditUiState

    /**
     * Saved, or queued until the network is back: the screen offers to send the invitation when they
     * have an address. [hasApp] false for a child without the app; an address may still be missing
     * when it is true.
     */
    data class Added(val firstName: String, val email: String?, val hasApp: Boolean = email != null) : MemberEditUiState
}
