package fr.familia.app.feature.trips.word

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.place.PlaceArticle
import fr.familia.app.core.place.PlaceArticles
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.feature.trips.TripTile

/** What is shown while it asks the web. */
private sealed interface ArticleState {
    data object Loading : ArticleState
    data object None : ArticleState
    data class Found(val article: PlaceArticle) : ArticleState
}

/** Asks for the article of [place] once shown; [ArticleState.None] without one, or without network. */
@Composable
private fun rememberArticle(place: String, articles: PlaceArticles?): ArticleState {
    var state by remember(place) { mutableStateOf<ArticleState>(if (articles == null) ArticleState.None else ArticleState.Loading) }
    LaunchedEffect(place, articles) {
        if (articles == null) return@LaunchedEffect
        state = articles.about(place)?.let { ArticleState.Found(it) } ?: ArticleState.None
    }
    return state
}

/**
 * « Le saviez-vous ? » (récit 105, règle 45) on the page of a destination: a few lines of Wikipédia, with
 * its source and licence. Hidden without an article, and nothing while it looks (VOB-36): grey bars that go
 * away when there is no article made the page jump.
 */
@Composable
fun PlaceAnecdoteTile(place: String, anecdotes: PlaceArticles?) {
    val state = rememberArticle(place, anecdotes)
    if (state is ArticleState.Found) {
        TripTile(Icons.Outlined.Place, stringResource(R.string.place_anecdote_title)) { Article(state.article, stringResource(R.string.place_anecdote_source)) }
    }
}

/**
 * What unfolds under « À savoir sur… » (récit 96) and « Le saviez-vous ? » on the page of a step: the few
 * lines of the article, or what to do when there is none to show. Nothing is stored.
 */
@Composable
internal fun ArticleContent(place: String, articles: PlaceArticles, source: String) {
    when (val state = rememberArticle(place, articles)) {
        ArticleState.Loading -> FormHint(stringResource(R.string.step_discover_loading))
        ArticleState.None -> FormHint(stringResource(R.string.step_discover_none, place.trim()))
        is ArticleState.Found -> Article(state.article, source)
    }
}

/** The lines of [article], « Lire la suite » in the browser, and its [source]. */
@Composable
private fun Article(article: PlaceArticle, source: String) {
    val uri = LocalUriHandler.current
    Text(article.extract, style = MaterialTheme.typography.bodyLarge)
    FamTextButton(stringResource(R.string.place_article_more), onClick = { runCatching { uri.openUri(article.url) } })
    FormHint(source)
}
