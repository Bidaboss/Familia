package fr.familia.app.feature.trips.step

import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.TripKind

/** What a « + » of « Le trajet » adds (DESIGN-99 A): a destination (a stay), or a transport. */
enum class StepAddKind { Destination, Transport }

/** The ways to travel between two destinations. */
val TRANSPORT_TYPES: List<StepType> = listOf(StepType.Flight, StepType.Train, StepType.Bus, StepType.Car, StepType.Boat)

/**
 * The types the form offers (E-17: no « Quel type d'étape ? » where the « + » already said it).
 * A destination has none to choose; a transport chooses its way; an old « Activité » can still
 * become a destination; a form opened without a kind keeps all of them, as before.
 */
fun stepTypeOptions(kind: StepAddKind?, existing: StepType?): List<StepType> = when {
    existing == StepType.Lodging -> emptyList()
    existing in TRANSPORT_TYPES -> TRANSPORT_TYPES
    existing != null -> StepType.entries
    kind == StepAddKind.Destination -> emptyList()
    kind == StepAddKind.Transport -> TRANSPORT_TYPES
    else -> StepType.entries
}

/** The type a new step starts with: a transport of a cruise goes by boat (récit 125), any other by car. */
fun presetStepType(kind: StepAddKind?, tripKind: TripKind? = null): StepType? = when (kind) {
    StepAddKind.Destination -> StepType.Lodging
    StepAddKind.Transport -> if (tripKind == TripKind.Cruise) StepType.Boat else StepType.Car
    null -> null
}

/**
 * What the step form is about (règle des titres, vague 2): its title, its button and its delete say
 * « transport » or « destination », never « élément »; an old « Activité » stays an « étape ».
 */
enum class StepSubject { Transport, Destination, Step }

fun stepSubject(type: StepType): StepSubject = when (type) {
    in TRANSPORT_TYPES -> StepSubject.Transport
    StepType.Lodging -> StepSubject.Destination
    else -> StepSubject.Step
}

/**
 * The button of the form (style D of vague 2): « Ajouter le … » grey while the place or the day
 * is missing, « Enregistrer » grey while nothing changed. The other errors still show after a tap.
 */
fun stepActionEnabled(form: StepForm, isNew: Boolean, hasChanges: Boolean): Boolean =
    if (isNew) validate(form).none { it == StepFormError.PlaceMissing || it == StepFormError.DepartMissing } else hasChanges
