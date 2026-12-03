package fr.familia.app.core.model

import java.time.LocalDate

/** One line of « Ce jour-là »: a year and what happened (Wikipédia en français). */
data class ThisDayEvent(val year: Int, val text: String)

/**
 * « L'image du jour » and « Ce jour-là » of [day] (récit 139), written by the server from the feed
 * of Wikipédia (thisDay/{AAAA-MM-JJ}). The image stays on Wikimedia: only its address is kept.
 * [caption] is never empty when there is an image; the credit ([author], [license]) always shows.
 */
data class ThisDay(
    val day: LocalDate,
    val imageUrl: String?,
    val imageWidth: Int?,
    val imageHeight: Int?,
    val caption: String?,
    val author: String?,
    val license: String?,
    val pageUrl: String?,
    val events: List<ThisDayEvent>,
    val eventsUrl: String?,
)

/** A document of thisDay read back; null when it has neither image nor event. */
fun thisDayOf(day: LocalDate, data: Map<String, Any?>): ThisDay? {
    fun text(key: String) = (data[key] as? String)?.trim()?.takeIf { it.isNotEmpty() }
    fun size(key: String) = (data[key] as? Number)?.toInt()?.takeIf { it > 0 }
    val image = text("imageUrl")?.takeIf { it.startsWith("https://upload.wikimedia.org/") }
    val events = (data["events"] as? List<*>).orEmpty().mapNotNull { e ->
        val m = e as? Map<*, *> ?: return@mapNotNull null
        val year = (m["year"] as? Number)?.toInt() ?: return@mapNotNull null
        val what = (m["text"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        ThisDayEvent(year, what)
    }
    if (image == null && events.isEmpty()) return null
    return ThisDay(
        day = day,
        imageUrl = image,
        imageWidth = size("imageWidth"),
        imageHeight = size("imageHeight"),
        caption = text("caption"),
        author = text("author"),
        license = text("license"),
        pageUrl = text("pageUrl")?.takeIf { it.startsWith("https://commons.wikimedia.org/") },
        events = events,
        eventsUrl = text("eventsUrl")?.takeIf { it.startsWith("https://fr.wikipedia.org/") },
    )
}
