package fr.familia.app.feature.help

import androidx.annotation.StringRes
import fr.familia.app.R
import fr.familia.app.feature.all.plainText

/**
 * The « ? » of a screen (spec « tuto et aide », récit 26): a few sentences on what it does, and a
 * line for each module of the screen ([extras]).
 */
enum class ScreenHelp(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    @StringRes val extras: List<Int> = emptyList(),
) {
    Home(R.string.help_screen_home_title, R.string.help_screen_home_body),
    Planning(R.string.help_screen_planning_title, R.string.help_screen_planning_body),
    EventDetail(R.string.help_screen_event_detail_title, R.string.help_screen_event_detail_body),
    EventEdit(R.string.help_screen_event_edit_title, R.string.help_screen_event_edit_body),
    Family(R.string.help_screen_family_title, R.string.help_screen_family_body),
    Gifts(R.string.help_screen_gifts_title, R.string.help_screen_gifts_body),
    GiftList(R.string.help_screen_gift_list_title, R.string.help_screen_gift_list_body),
    GiftListEdit(R.string.help_screen_gift_list_edit_title, R.string.help_screen_gift_list_edit_body),
    GiftItemEdit(R.string.help_screen_gift_item_edit_title, R.string.help_screen_gift_item_edit_body),
    Notebook(R.string.help_screen_notebook_title, R.string.help_screen_notebook_body),
    Trips(R.string.help_screen_trips_title, R.string.help_screen_trips_body),
    TripDetail(R.string.help_screen_trip_detail_title, R.string.help_screen_trip_detail_body),
    TripEdit(R.string.help_screen_trip_edit_title, R.string.help_screen_trip_edit_body),
    TripStepEdit(R.string.help_screen_trip_step_title, R.string.help_screen_trip_step_body),
    EventAlbum(R.string.help_screen_event_album_title, R.string.help_screen_event_album_body),
    MonthSlideshow(R.string.help_screen_month_title, R.string.help_screen_month_body),
    Polls(R.string.help_topic_polls_title, R.string.help_topic_polls_body),
    Recipes(R.string.help_screen_recipes_title, R.string.help_screen_recipes_body),
    Capsules(R.string.help_screen_capsules_title, R.string.help_screen_capsules_body),
    Genealogy(R.string.help_screen_genealogy_title, R.string.help_screen_genealogy_body),
    JoinMe(R.string.help_topic_joinme_title, R.string.help_topic_joinme_body),
    Defis(R.string.defis_page_title, R.string.help_screen_defis_body),
    Usage(R.string.usage_title, R.string.help_screen_usage_body),
    Administration(R.string.help_screen_administration_title, R.string.help_screen_administration_body),
    Appearance(R.string.help_topic_appearance_title, R.string.help_topic_appearance_body),
    Updates(R.string.help_topic_updates_title, R.string.help_topic_updates_body),
    Export(R.string.export_title, R.string.help_screen_export_body),
    /** The long help of the Notifications moved into their « ? » (refonte, lot 3). */
    Notifications(R.string.notifications_title, R.string.notifications_events_help),
    /** The « ? » of the « Quoi de neuf ? » page (maquette du 01/12). */
    WhatsNew(R.string.whats_new_title, R.string.help_screen_whats_new_body),
}

/** Who sees a topic of the help page: the functions they can use. */
enum class HelpAudience { Everyone, Chefs, Owner }

/** One function of the help page (récit 27). */
enum class HelpTopic(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    val audience: HelpAudience = HelpAudience.Everyone,
) {
    Home(R.string.help_topic_home_title, R.string.help_topic_home_body),
    Planning(R.string.help_topic_planning_title, R.string.help_topic_planning_body),
    AddEvent(R.string.help_topic_add_title, R.string.help_topic_add_body),
    EditEvent(R.string.help_topic_edit_title, R.string.help_topic_edit_body),
    Answers(R.string.help_topic_answers_title, R.string.help_topic_answers_body),
    Calendar(R.string.help_topic_calendar_title, R.string.help_topic_calendar_body),
    Polls(R.string.help_topic_polls_title, R.string.help_topic_polls_body),
    LendAHand(R.string.help_topic_hand_title, R.string.help_topic_hand_body),
    Tale(R.string.help_topic_tale_title, R.string.help_topic_tale_body),
    Grimaces(R.string.help_topic_grimaces_title, R.string.help_topic_grimaces_body),
    Albums(R.string.help_topic_albums_title, R.string.help_topic_albums_body),
    Bring(R.string.help_topic_bring_title, R.string.help_topic_bring_body),
    JoinMe(R.string.help_topic_joinme_title, R.string.help_topic_joinme_body),
    Notifications(R.string.help_topic_notifications_title, R.string.help_topic_notifications_body),
    Family(R.string.help_topic_family_title, R.string.help_topic_family_body),
    /** What the admin principal sees of the time in the app (choix EXPERT-5, audit DESIGN n°4). */
    Usage(R.string.help_topic_usage_title, R.string.help_topic_usage_body),
    Wishes(R.string.help_topic_wishes_title, R.string.help_topic_wishes_body),
    GiftLists(R.string.help_topic_gift_lists_title, R.string.help_topic_gift_lists_body),
    Reserve(R.string.help_topic_reserve_title, R.string.help_topic_reserve_body),
    Updates(R.string.help_topic_updates_title, R.string.help_topic_updates_body),
    Appearance(R.string.help_topic_appearance_title, R.string.help_topic_appearance_body),
    Trips(R.string.help_topic_trips_title, R.string.help_topic_trips_body),
    Souvenirs(R.string.help_topic_souvenirs_title, R.string.help_topic_souvenirs_body),
    Tree(R.string.help_topic_tree_title, R.string.help_topic_tree_body),
    /** « Voir comme » (PRD, rôles): the family knows the admin principal may look, without changing anything. */
    ViewAs(R.string.help_topic_view_as_title, R.string.help_topic_view_as_body),
    /** Adding and inviting a member is the admin principal's alone (Roles.canAddMembers, canEditMember). */
    Invite(R.string.help_topic_invite_title, R.string.help_topic_invite_body, HelpAudience.Owner),
    Export(R.string.help_topic_export_title, R.string.help_topic_export_body, HelpAudience.Owner),
}

/** The headings of the help page (REG-17): 26 questions in one list were long to read. */
enum class HelpGroup(@StringRes val titleRes: Int) {
    Start(R.string.help_group_start),
    Publish(R.string.help_group_publish),
    Planning(R.string.help_group_planning),
    Gifts(R.string.help_group_gifts),
    Family(R.string.help_group_family),
    Phone(R.string.help_group_phone),
}

fun HelpTopic.group(): HelpGroup = when (this) {
    HelpTopic.Home, HelpTopic.Notifications, HelpTopic.ViewAs -> HelpGroup.Start
    HelpTopic.Polls, HelpTopic.LendAHand, HelpTopic.JoinMe, HelpTopic.Tale, HelpTopic.Grimaces, HelpTopic.Albums -> HelpGroup.Publish
    HelpTopic.Planning, HelpTopic.AddEvent, HelpTopic.EditEvent, HelpTopic.Answers, HelpTopic.Calendar, HelpTopic.Bring, HelpTopic.Trips -> HelpGroup.Planning
    HelpTopic.Wishes, HelpTopic.GiftLists, HelpTopic.Reserve -> HelpGroup.Gifts
    HelpTopic.Family, HelpTopic.Tree, HelpTopic.Souvenirs, HelpTopic.Invite -> HelpGroup.Family
    HelpTopic.Appearance, HelpTopic.Updates, HelpTopic.Usage, HelpTopic.Export -> HelpGroup.Phone
}

/** The topics whose title or answer holds every word of [query], accents and capitals aside; all of them when it is blank. */
fun searchHelp(topics: List<HelpTopic>, query: String, text: (Int) -> String): List<HelpTopic> {
    val words = plainText(query).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return topics
    return topics.filter { topic -> plainText(text(topic.titleRes) + " " + text(topic.bodyRes)).let { said -> words.all { it in said } } }
}

/** The topics a member sees: only the functions they can use. The admin principal sees them all. */
fun helpTopics(isChef: Boolean, isOwner: Boolean = false): List<HelpTopic> = HelpTopic.entries.filter {
    when (it.audience) {
        HelpAudience.Everyone -> true
        HelpAudience.Chefs -> isChef || isOwner
        HelpAudience.Owner -> isOwner
    }
}

/** "Camille", "Camille ou Inès", "Camille, Inès ou Sam": who to contact when something goes wrong. */
fun adminNames(names: List<String>): String? = when (names.size) {
    0 -> null
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " ou " + names.last()
}
