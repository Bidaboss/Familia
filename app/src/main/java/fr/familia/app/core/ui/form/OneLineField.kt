package fr.familia.app.core.ui.form

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import fr.familia.app.core.ui.isLargeText

/*
 * A field of a few words (a name, a title, a link) at large text (TRA-103, AUDIT-36): on one line it
 * hid what was typed (« Gâteau aux pomm »). It grows to 3 lines there and stays on one line at the
 * normal size. A number, a year or a search keeps `singleLine = true`.
 *
 *     singleLine = oneLineField(),
 *     maxLines = oneLineFieldMaxLines(),
 *     keyboardOptions = KeyboardOptions(imeAction = oneLineFieldAction()),   // when it has no action of its own
 */

/** For `singleLine`: false in large text. */
@Composable
fun oneLineField(): Boolean = !isLargeText()

/** For `maxLines`: 3 in large text, 1 otherwise. */
@Composable
fun oneLineFieldMaxLines(): Int = if (isLargeText()) 3 else 1

/** For `imeAction`: on several lines, the key of the keyboard still ends the field instead of adding a line. */
@Composable
fun oneLineFieldAction(): ImeAction = if (isLargeText()) ImeAction.Done else ImeAction.Unspecified

/** For a field shared by several forms: its words grow in large text, its numbers stay on one line. */
@Composable
fun oneLineField(keyboard: KeyboardType): Boolean =
    oneLineField() || keyboard in listOf(KeyboardType.Number, KeyboardType.NumberPassword, KeyboardType.Decimal, KeyboardType.Phone)

/** The same options, with a key that ends the field in large text when they name no key of their own. */
@Composable
fun KeyboardOptions.endingOneLineField(): KeyboardOptions =
    if (imeAction == ImeAction.Unspecified || imeAction == ImeAction.Default) copy(imeAction = oneLineFieldAction()) else this

/** For `onValueChange`: in large text the field has several lines, but a pasted line break stays out of a name or an address. */
fun String.onOneLine(): String = replace('\n', ' ').replace('\r', ' ')
