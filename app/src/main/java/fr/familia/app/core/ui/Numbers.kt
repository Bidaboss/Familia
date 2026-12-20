package fr.familia.app.core.ui

import java.text.NumberFormat
import java.util.Locale

/**
 * « 1 000 »: a whole number in French, whatever the language of the phone, its thousands kept together
 * by U+00A0. Java writes U+202F (or a comma in English), which no font of the app has (audit design 20/12).
 */
fun frenchCount(value: Int): String = withFontSpaces(NumberFormat.getIntegerInstance(Locale.FRANCE).format(value))

/** The spaces of a number formatted in French, made U+00A0, the one our fonts draw. */
fun withFontSpaces(number: String): String = number.replace('\u202F', '\u00A0').replace(' ', '\u00A0')
