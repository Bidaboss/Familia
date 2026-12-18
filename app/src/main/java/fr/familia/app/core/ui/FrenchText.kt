package fr.familia.app.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * « de » before a word that starts with a vowel becomes « d’ » (audit du 18/12, AUDIT-33, FAM-26):
 * « Fiche d’Inès », « Recettes d’Anna », « Photos d’août ». Not before H nor Y (« de Hugo »,
 * « de Yann »), which French leaves as they are.
 */
fun elide(text: String): String = ELISION.replace(text) { "${it.groupValues[1]}’${it.groupValues[2]}" }

/** [stringResource] for a text that puts a name or a place after « de »: the elision is done. */
@Composable
fun elidedStringResource(@StringRes id: Int, vararg formatArgs: Any): String = elide(stringResource(id, *formatArgs))

/** « de » or « De », alone, then a space and a vowel; the vowel is kept, « de␣ » becomes « d’ ». */
private val ELISION = Regex("""(?<![\p{L}’'])([Dd])e ([AEIOUÀÂÄÉÈÊËÎÏÔÖÙÛÜŒaeiouàâäéèêëîïôöùûüœ])""")
