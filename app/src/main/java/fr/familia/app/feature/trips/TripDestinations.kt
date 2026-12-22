package fr.familia.app.feature.trips

import kotlinx.serialization.Serializable

/*
 * Routes of the trip screens (PRD, V3). Trips have no tab (carte DESIGN-4): they open from the
 * planning, and later from the « En voyage » card of the Accueil tab, with a back arrow.
 */

/** The trips the member follows, with « Nouveau voyage ». */
@Serializable
data object TripsDestination

/**
 * One trip: its steps and « bien arrivé ». [open]: the part to show first, the name of a
 * TripPart (« Étapes » or « À prévoir » from the list, récit 80); null: the top. [readStep]: the
 * transport to read over the trip, from its « rappel du départ » (AUDIT-31).
 */
@Serializable
data class TripDetailDestination(val tripId: String, val open: String? = null, val readStep: String? = null)

/** Trip form: a new trip when [tripId] is null. */
@Serializable
data class TripEditDestination(val tripId: String? = null)

/** Step form: a new step of [tripId] when [stepId] is null. */
@Serializable
data class TripStepEditDestination(
    val tripId: String,
    val stepId: String? = null,
    val place: String? = null,
    /** A new step from a « + » of « Le trajet » (DESIGN-99 A): « Destination » or « Transport » (StepAddKind), and its day (ISO). */
    val kind: String? = null,
    val day: String? = null,
)

/** « Ajouter une destination » (fiche F2 §3): a place added to [tripId] from [day] (ISO), one night. */
@Serializable
data class TripAddDestinationDestination(val tripId: String, val day: String)

/**
 * « Phrases utiles » of [tripId] (récit 105): ten phrases of the language of each country abroad, or
 * of [country] only when opened from the page of a step (récit 112, règle 44).
 */
@Serializable
data class TripPhrasesDestination(val tripId: String, val country: String? = null)


/** « Monnaie » (récit 105, règle 42). */
@Serializable
data class TripMoneyDestination(val tripId: String, val currency: String? = null)

/** « Documents » (récit 105, règle 41). */
@Serializable
data class TripDocumentsDestination(val tripId: String)

/** « À savoir » of a trip: urgences, anecdote, language and currency of each destination. */
@Serializable
data class TripAboutDestination(val tripId: String)

/** « Enrichir avec une IA » (récit 106). */
@Serializable
data class TripEnrichDestination(val tripId: String)

/** The map of [tripId]: its steps joined in order on the landscape (récit 87). */
@Serializable
data class TripMapDestination(val tripId: String)

/** « Lancer le voyage » (récit 94): the globe of [tripId], from the map. */
@Serializable
data class TripGlobeDestination(val tripId: String)

/** « Le mot de l'étape » of [stepId] in [tripId] (récit 88): written by a participant, read by the followers. */
@Serializable
data class TripWordDestination(val tripId: String, val stepId: String)

/** All the photos of [tripId] (récit 15). */
@Serializable
data class TripPhotosDestination(val tripId: String, val photoId: String? = null)

/**
 * « Valise » of [tripId] (récit 98): « Pour tout le monde », « Ma valise » and one bag per child who
 * goes, a chip each. [open]: « everyone » or the id of the owner of the bag to show first; null: the
 * list that needs something.
 */
@Serializable
data class TripPackingDestination(val tripId: String, val open: String? = null)

/** « Stories » of [tripId] (récit 142): one card per day; [share] opens « Ma story » at once. */
@Serializable
data class TripStoriesDestination(val tripId: String, val share: Boolean = false)

/** « Mon tracé » of [day] (« yyyy-MM-dd ») in [tripId] (récit 151, écran E): the line, the steps, « Partager ». */
@Serializable
data class TripTraceDestination(val tripId: String, val day: String)

/** The page of the place [placeId] of [tripId] (récit 103): an accommodation, a restaurant or a spot. */
@Serializable
data class TripPlaceDestination(val tripId: String, val placeId: String)

/**
 * A new place under the destination [stepId] of [tripId] (récit 103): [kind] is the name of a
 * TripPlaceKind (« Lodging », « Restaurant », « Spot », « Excursion »); [name], when chosen in a search, fills the page.
 */
@Serializable
data class TripPlaceAddDestination(
    val tripId: String,
    val stepId: String,
    val kind: String,
    val name: String? = null,
    /** Récit 122: the day « ＋ Ajouter » of a day fills in, « yyyy-MM-dd »; null for « À caser ». */
    val day: String? = null,
)
