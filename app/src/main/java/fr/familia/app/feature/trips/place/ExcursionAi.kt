package fr.familia.app.feature.trips.place

import fr.familia.app.feature.trips.enrich.EnrichReading
import fr.familia.app.feature.trips.enrich.cleanText
import fr.familia.app.feature.trips.enrich.hasLink
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalTime

/**
 * Récit 138, « ✨ Remplir avec une IA » on a new excursion: the same way as « Enrichir avec une IA ».
 * The family pastes the link of the page of the excursion, copies a prompt that carries it into the
 * AI of their choice, and pastes the answer back. There is no AI in the app, and the link is never
 * opened nor kept: it lives only in the prompt. The answer is UNTRUSTED text, read as strict JSON:
 * only the six keys of the prompt, every text cut and cleaned, nothing with a link. The day, who
 * organises it (⚓ / 🏠) and the number of the booking are never filled.
 */
object ExcursionAi {
    /** The longest link taken: a page of a cruise line is far shorter. */
    const val MAX_LINK = 500
    /** The longest answer read: six short values. */
    const val MAX_ANSWER = 6_000
}

/** A field of the form filled by the AI, marked « ✨ IA » until it is changed. */
enum class AiField { Name, Departure, Duration, Cost, MeetingPoint, Presentation }

/** What the answer gives, cleaned; null for what it did not give or gave wrongly. */
data class ExcursionFill(
    val name: String? = null,
    val departure: LocalTime? = null,
    val durationMinutes: Int? = null,
    val cost: Double? = null,
    val meetingPoint: String? = null,
    val presentation: String? = null,
) {
    val fields: Set<AiField>
        get() = buildSet {
            if (name != null) add(AiField.Name)
            if (departure != null) add(AiField.Departure)
            if (durationMinutes != null) add(AiField.Duration)
            if (cost != null) add(AiField.Cost)
            if (meetingPoint != null) add(AiField.MeetingPoint)
            if (presentation != null) add(AiField.Presentation)
        }
}

/** The answer once read: what fills the form, or why nothing does (the messages of « Enrichir »). */
sealed interface ExcursionReading {
    data class Read(val fill: ExcursionFill) : ExcursionReading
    data class Refused(val why: EnrichReading.Refused) : ExcursionReading
}

/** The link typed, trimmed, when it is a web page (http or https, no space); null otherwise. */
fun excursionLink(text: String): String? {
    val link = text.trim()
    if (link.length > ExcursionAi.MAX_LINK || link.any { it.isWhitespace() || it.isISOControl() }) return null
    return link.takeIf { Regex("^https?://[^/?#]+\\.[^/?#]+.*$", RegexOption.IGNORE_CASE).matches(it) }
}

/**
 * The prompt to copy (maquette excursions-ia-v1, écran 2): the link, the six values asked, in JSON.
 * Nothing about the family, the trip or the cruise is in it.
 */
fun excursionPrompt(link: String, currency: String?): String {
    val money = currency ?: "EUR"
    return """
        |Ouvre ce lien et résume l'excursion : nom, heure de départ, durée, prix, point de rencontre et une présentation en 2 phrases.
        |Lien : $link
        |
        |Format attendu :
        |{"nom": "…", "depart": "HH:MM" ou null, "duree": "3 h" ou "2 h 30" ou null, "prix": nombre en $money ou null, "rencontre": "…" ou null, "presentation": "2 phrases"}
        |
        |Règles de la réponse :
        |- Si tu ne peux pas ouvrir le lien, dis-le et n'invente rien.
        |- Un objet JSON valide, sans texte avant ni après, sans Markdown, dans un bloc prévu à copier par l'utilisateur via un bouton copier.
        |- Aucun lien, aucune adresse web, aucun code dans les valeurs.
        |- Une valeur inconnue vaut null.
        |- « presentation » : 300 caractères au plus, en français.
    """.trimMargin()
}

/** Reads the pasted [answer]. Only the six keys of the prompt are read; anything else is ignored. */
fun readExcursionAnswer(answer: String): ExcursionReading {
    val text = answer.trim()
    if (text.isEmpty()) return ExcursionReading.Refused(EnrichReading.Refused.Empty)
    if (text.length > ExcursionAi.MAX_ANSWER) return ExcursionReading.Refused(EnrichReading.Refused.TooLong)
    // An AI often wraps the object in a code block or a sentence: only the object is read.
    val start = text.indexOf('{')
    val end = text.lastIndexOf('}')
    if (start < 0 || end <= start) return ExcursionReading.Refused(EnrichReading.Refused.NotJson)
    val root = try {
        Json.parseToJsonElement(text.substring(start, end + 1)) as? JsonObject
    } catch (e: IllegalArgumentException) {
        null
    } ?: return ExcursionReading.Refused(EnrichReading.Refused.NotJson)

    val fill = ExcursionFill(
        name = root.cleanValue("nom", MAX_PLACE_NAME),
        departure = hour(root.value("depart")),
        durationMinutes = root.value("duree")?.let(::parseDuration),
        cost = root.value("prix")?.let(::parseCost),
        meetingPoint = root.cleanValue("rencontre", MAX_EXCURSION_MEETING),
        presentation = root.cleanValue("presentation", MAX_EXCURSION_PRESENTATION),
    )
    if (fill.fields.isEmpty()) return ExcursionReading.Refused(EnrichReading.Refused.NothingToAdd)
    return ExcursionReading.Read(fill)
}

/** The form with what [fill] gives; what it does not give stays as typed. */
fun PlaceForm.fill(fill: ExcursionFill): PlaceForm = copy(
    name = fill.name ?: name,
    arriveTime = fill.departure ?: arriveTime,
    duration = fill.durationMinutes?.let(::durationText) ?: duration,
    cost = fill.cost?.let(::costText) ?: cost,
    meetingPoint = fill.meetingPoint ?: meetingPoint,
    presentation = fill.presentation ?: presentation,
)

/** The marks « ✨ IA » still true after [before] became [after]: a field changed by hand loses its mark. */
fun keptAiMarks(marks: Set<AiField>, before: PlaceForm, after: PlaceForm): Set<AiField> = marks.filterTo(mutableSetOf()) { field ->
    when (field) {
        AiField.Name -> before.name == after.name
        AiField.Departure -> before.arriveTime == after.arriveTime
        AiField.Duration -> before.duration == after.duration
        AiField.Cost -> before.cost == after.cost
        AiField.MeetingPoint -> before.meetingPoint == after.meetingPoint
        AiField.Presentation -> before.presentation == after.presentation
    }
}

/** The value of [key] as text: a string, or a number written plainly (« 79 », « 3 »). */
private fun JsonObject.value(key: String): String? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    if (!primitive.isString && primitive.content == "null") return null
    return primitive.content
}

/** A text value cleaned and cut to [max], dropped when it carries a link (règle 29). */
private fun JsonObject.cleanValue(key: String, max: Int): String? =
    cleanText((this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content, max)?.takeUnless(::hasLink)

private fun hour(text: String?): LocalTime? {
    val match = Regex("^([01]?[0-9]|2[0-3])\\s*[:h]\\s*([0-5][0-9])?$", RegexOption.IGNORE_CASE).matchEntire(text?.trim().orEmpty()) ?: return null
    return LocalTime.of(match.groupValues[1].toInt(), match.groupValues[2].ifEmpty { "0" }.toInt())
}
