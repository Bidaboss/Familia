package fr.familia.app.core.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether the member signed in is the owner of the family (the admin principal), provided by
 * FamiliaApp. Previews and tests see a member who is not, unless they provide their own.
 */
val LocalIsOwner = staticCompositionLocalOf { false }
