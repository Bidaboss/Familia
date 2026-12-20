package fr.familia.app.feature.feed

import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.canSee
import fr.familia.app.core.model.Member
import fr.familia.app.feature.yearago.YearAgoMemory
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Every module of the fil (récit 67), each under its own switch: only a module that shows has its
 * cards. One line per module; the fil coups de main adds the bonnes nouvelles, the coups de main and
 * the question of the week, the fil voyage the photos of the albums and trips and the recipes.
 * Never the Cadeaux, the surprises nor the capsules. Built by [FeedViewModel], outside the screen:
 * leaving the Accueil for a moment keeps every source open (AUDIT-5).
 */
fun feedSources(
    container: AppContainer?,
    me: Member,
    family: Family?,
    today: LocalDate,
    yearAgo: Flow<YearAgoMemory?>?,
    reviewYear: Int?,
): List<FeedSource> =
    buildList {
        // Publications (récit 117): no switch, the gazette is the Accueil (règle du 25/11).
        container?.gazettePostRepository?.let { add(PostFeedSource(it, container.defiRepository)) }
        // Le défi du mois (récit 35 ter): its ticket, on top of the day it was launched.
        container?.defiRepository?.let { add(DefiFeedSource(it, me.id)) }
        // L'image du jour et Ce jour-là (récit 139): one ticket a day, after the cards of the family.
        container?.thisDayRepository?.let { add(ThisDayFeedSource(it, today)) }
        // Planning (fil principal): the events put in the Planning, with « Je viens » and their last comment.
        container?.eventRepository?.let { events ->
            add(EventFeedSource(events, container.rsvpRepository, container.eventCommentRepository, me.id) { event ->
                family == null || canSee(event, me, family)
            })
        }
        // « À apporter » (récit 155): one card per event that has a list, for those the event concerns.
        val bring = container?.bringRepository
        val bringEvents = container?.eventRepository
        if (bring != null && bringEvents != null) {
            add(BringFeedSource(bring, bringEvents, container.rsvpRepository, me.id) { event -> family == null || canSee(event, me, family) })
        }
        // Anniversaires du jour (fil principal).
        if (family != null) add(BirthdayFeedSource(family.members, today, true))
        // Bonnes nouvelles, with their comments (fil coups de main).
        container?.goodNewsRepository?.let { add(GoodNewsFeedSource(it, container.goodNewsCommentRepository, me.id)) }
        // No coups de main nor bons plans of Entraide any more (l'admin, 30/11): their data is gone.
        // Coups de main demandés par sondage (récit 129 bis): « Je peux » / « Je ne peux pas ».
        container?.pollRepository?.let { add(HelpPollFeedSource(it, me.id)) }
        // No question of the week any more (l'admin, 30/11).
        // Photos des albums des événements et des voyages (fil voyage): never a surprise trip.
        val events = container?.eventRepository
        val albums = container?.albumPhotoRepository
        if (family != null && events != null && albums != null) {
            add(AlbumFeedSource(container.tripRepository, events, albums, family, me.id, today, true, true))
        }
        // Le mot de l'étape (fil voyage): never a trip hidden from someone.
        if (family != null) add(WordFeedSource(container?.tripRepository, container?.tripWordRepository, family, me.id, today))
        // La story du jour (récit 142): one card per trip and per day, for those who follow the trip.
        add(StoryFeedSource(container?.tripRepository, container?.tripStoryRepository, container?.albumPhotoRepository, me.id, today))
        // Film du jour (récit 108, PRD 156): the same trips as the words.
        if (family != null) add(FilmFeedSource(container?.tripRepository, container?.tripFilmRepository, family, me.id, today))
        // Le film du voyage (récit 142), published by its creator once the trip is over.
        if (family != null) add(EndFilmFeedSource(container?.tripRepository, container?.tripEndFilmRepository, family, me.id, today))
        // Recettes ajoutées (fil voyage), with their last comment.
        container?.recipeRepository?.let { add(RecipeFeedSource(it, container.albumPhotoRepository)) }
        // Envies (récit 116): one card per person and per day, never the person's own.
        container?.giftRepository?.let { add(WishesFeedSource(it, me.id)) }
        // Capsule ouverte, Il y a un an, Notre année (récit 71). « La semaine de la famille » n'a plus de carte (retour du 29/11).
        container?.capsuleRepository?.let { add(CapsuleFeedSource(it, me.id)) }
        yearAgo?.let { add(YearAgoFeedSource(it, today)) }
        // « Qui est-ce ? » (l'admin, 29/11): a card for each new photo to guess.
        container?.whoIsItRepository?.let { add(WhoIsItFeedSource(it)) }
        // « L'histoire sans fin » (récit 158): the story being written, then revealed.
        container?.taleRepository?.let { add(TaleFeedSource(it, me.id)) }
        // « Notre année » (récit 154): the tile of the 31/12 written by the server, while the year can be opened.
        container?.yearTileRepository?.let { add(YearTileFeedSource(it, reviewYear)) }
    }
