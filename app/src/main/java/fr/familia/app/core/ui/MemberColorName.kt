package fr.familia.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import fr.familia.app.R

/**
 * The name of the color [index] of MemberColors (« Bleu roi »), for TalkBack: a color chosen in a
 * row of rounds is said by its name, not « 1 », « 2 » (audit design du 11/12).
 */
@Composable
fun memberColorName(index: Int): String {
    val names = stringArrayResource(R.array.member_color_names)
    return names.getOrNull(index) ?: stringResource(R.string.member_color_n, index + 1)
}
