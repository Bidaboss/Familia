package fr.familia.app.feature.planning

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate

/**
 * Opens the Planning on a day (idée de l'admin du 29/11 : toucher une pastille de date de la gazette
 * ouvre le Planning sur ce jour) : the week of that day, that day touched. A day before [planningStart] (three
 * months back, the Planning showing what was too) opens on that first day. Null where the app gives no way (previews, tests).
 */
val LocalOpenPlanningOn = staticCompositionLocalOf<((LocalDate) -> Unit)?> { null }

/** The day the Planning opens on: [asked], never before [planningStart]. */
internal fun planningStartDay(asked: LocalDate, today: LocalDate): LocalDate = maxOf(asked, planningStart(today))
