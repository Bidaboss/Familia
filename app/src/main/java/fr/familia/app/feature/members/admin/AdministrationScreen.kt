package fr.familia.app.feature.members.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.CapsuleLeftover
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.feature.discover.DiscoverModule
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.members.MembersViewModel.Companion.MAX_HOUSEHOLD_NAME
import fr.familia.app.feature.members.RenameHouseholdDialog
import fr.familia.app.feature.tree.MonthPick
import java.time.YearMonth

/**
 * The Administration menu of the admin principal (PRD, récit 1 ter), v2 (spec
 * design/administration/spec-administration-v2.md, l'admin 30/11 : « un menu plus intuitif »): a
 * home with « Chercher un réglage », the yellow « À traiter » card and 8 tiles, then one glass screen
 * per tile. Only the navigation changed: every section inside is the one of before. Stateless but
 * for the open screen and the search.
 */
@Composable
fun AdministrationScreen(
    state: AdministrationUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSetChef: (Member, Boolean) -> Unit,
    onAddHousehold: (String) -> Unit,
    onDeleteHousehold: (Household) -> Unit,
    onOpenExport: () -> Unit,
    /** « Utilisation » (PRD, récit 1 nonies). */
    onOpenUsage: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actionFailed: Boolean = false,
    onFailureShown: () -> Unit = {},
    /** Renames a household (moved here from the Famille tab, DESIGN-5); hidden when null. */
    onRenameHousehold: ((Household, String) -> Unit)? = null,
    /** « Consommation » (PRD, récit 1 sexies); hidden when null. */
    consumption: ConsumptionCard? = null,
    /** « Défi du mois » (récit 35): this month and the next; hidden when [onPickChallenge] is null. */
    challenges: List<MonthPick> = emptyList(),
    onPickChallenge: ((YearMonth, String) -> Unit)? = null,
    /** Sealed capsules of members who left (PRD rév. 184); hidden when empty. */
    capsuleLeftovers: List<CapsuleLeftover> = emptyList(),
    onDeleteCapsuleLeftovers: (String) -> Unit = {},
    /** « Voir comme » (PRD, rôles): the members to look through the eyes of; hidden when [onViewAs] is null. */
    viewAsMembers: List<Member> = emptyList(),
    onViewAs: ((Member) -> Unit)? = null,
    /** « Partager Familia » (récit 1 bis bis): the install link for the whole family. */
    onShareApp: (() -> Unit)? = null,
    /** « Retours » (récit 6 sexies): the ideas and problems of the family; [feedbackUnseen] are new. */
    onOpenFeedback: (() -> Unit)? = null,
    feedbackUnseen: Int = 0,
    /** « Plantages » (récit 6 sexies, rév. 220): the kinds of crash still to look at. */
    onOpenCrashes: (() -> Unit)? = null,
    crashCount: Int = 0,
    /** « Envoyer une notification » (récit 69): opens the form; hidden when null. */
    onOpenAnnouncements: (() -> Unit)? = null,
    /** « Surprises offertes récemment » (brief cadeaux § 9), admin principal only. */
    onOpenOfferedSurprises: (() -> Unit)? = null,
    /** « Ordre d'À découvrir » (AVIS-19 partie 2): the order in force; hidden when [onSaveDiscoverOrder] is null. */
    discoverOrder: List<DiscoverModule> = DiscoverModule.entries,
    discoverInTutorial: Set<DiscoverModule> = emptySet(),
    onSaveDiscoverOrder: ((List<DiscoverModule>) -> Unit)? = null,
    /** « Liens d'agenda » (audit du 17/11): cut an adult's calendar link; hidden when null. */
    calendarLinks: (@Composable () -> Unit)? = null,
    /** The screen open at first (screenshots of a tile). */
    initialPage: String = AdminPage.Home.name,
) {
    var pageName by rememberSaveable { mutableStateOf(initialPage) }
    val page = AdminPage.entries.firstOrNull { it.name == pageName } ?: AdminPage.Home
    var query by rememberSaveable { mutableStateOf("") }
    var choosingViewAs by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    // « ← » and the back gesture of the phone come back to the home of Administration first.
    BackHandler(enabled = page != AdminPage.Home) { pageName = AdminPage.Home.name }
    val ready = state as? AdministrationUiState.Ready
    val links = AdminLinks(
        onOpenExport, onOpenUsage, consumption, challenges, onPickChallenge, capsuleLeftovers, onDeleteCapsuleLeftovers,
        viewAsMembers.takeIf { onViewAs != null && it.isNotEmpty() }?.let { { choosingViewAs = true } },
        onShareApp, onOpenFeedback, feedbackUnseen, onOpenCrashes, crashCount, onOpenAnnouncements, onOpenOfferedSurprises,
        discoverOrder, discoverInTutorial, onSaveDiscoverOrder, calendarLinks,
    )
    val fab = rememberFabScroll()
    GlassPage(
        title = stringResource(page.title),
        onBack = { if (page == AdminPage.Home) onBack() else pageName = AdminPage.Home.name },
        modifier = modifier,
        // One help sentence on the screen at most (DESIGN-11): the others are in the « ? ».
        actions = { HelpButton(ScreenHelp.Administration) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                AdministrationUiState.Loading -> LoadingState(Modifier.align(Alignment.Center))
                AdministrationUiState.Error -> EmptyState(
                    icon = Icons.Outlined.AdminPanelSettings,
                    title = stringResource(R.string.members_error_title),
                    body = stringResource(R.string.administration_error_body),
                    action = {
                        Button(onClick = onRetry, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.action_retry))
                        }
                    },
                )
                AdministrationUiState.NotAllowed -> EmptyState(
                    icon = Icons.Outlined.AdminPanelSettings,
                    title = stringResource(R.string.administration_not_allowed_title),
                    body = stringResource(R.string.administration_not_allowed_body),
                )
                is AdministrationUiState.Ready -> Column(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(fab.connection)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = ClaySpacing.screen,
                            end = ClaySpacing.screen,
                            top = 8.dp,
                            bottom = if (page == AdminPage.Family) FamiliaFabDefaults.ListBottomSpace else 24.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (page) {
                        AdminPage.Home -> HomePage(query, { query = it }, links) { target -> query = ""; openTile(target, links) { pageName = it.name } }
                        AdminPage.Family -> FamilyPage(state, onSetChef, onRenameHousehold, onDeleteHousehold, onShareApp)
                        AdminPage.Challenges -> ChallengesPage(challenges, onPickChallenge)
                        AdminPage.Announcements -> AnnouncementsPage(links)
                        AdminPage.Feedback -> FeedbackPage(links)
                        AdminPage.Follow -> FollowPage(onOpenUsage, consumption)
                        AdminPage.Data -> DataPage(links)
                        // Opened straight from their tile: never a screen of their own.
                        AdminPage.Surprises, AdminPage.ViewAs -> Unit
                    }
                }
            }
            if (ready != null && page == AdminPage.Family) {
                FamiliaFab(
                    stringResource(R.string.administration_household_add),
                    onClick = { adding = true },
                    expanded = fab.expanded,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
    if (choosingViewAs && onViewAs != null) {
        ViewAsDialog(
            members = viewAsMembers,
            onPick = { member -> choosingViewAs = false; onViewAs(member) },
            onDismiss = { choosingViewAs = false },
        )
    }
    if (adding) {
        NewHouseholdDialog(onConfirm = { name -> onAddHousehold(name); adding = false }, onDismiss = { adding = false })
    }
    if (actionFailed) {
        AlertDialog(
            onDismissRequest = onFailureShown,
            title = { Text(stringResource(R.string.administration_failed_title)) },
            text = { Text(stringResource(R.string.administration_failed_body)) },
            confirmButton = {
                TextButton(onClick = onFailureShown, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }
}

/** Everything a tile can open, gathered so the screens and the search share it. */
private class AdminLinks(
    val onOpenExport: () -> Unit,
    val onOpenUsage: (() -> Unit)?,
    val consumption: ConsumptionCard?,
    val challenges: List<MonthPick>,
    val onPickChallenge: ((YearMonth, String) -> Unit)?,
    val capsuleLeftovers: List<CapsuleLeftover>,
    val onDeleteCapsuleLeftovers: (String) -> Unit,
    val onViewAs: (() -> Unit)?,
    val onShareApp: (() -> Unit)?,
    val onOpenFeedback: (() -> Unit)?,
    val feedbackUnseen: Int,
    val onOpenCrashes: (() -> Unit)?,
    val crashCount: Int,
    val onOpenAnnouncements: (() -> Unit)?,
    val onOpenOfferedSurprises: (() -> Unit)?,
    val discoverOrder: List<DiscoverModule>,
    val discoverInTutorial: Set<DiscoverModule>,
    val onSaveDiscoverOrder: ((List<DiscoverModule>) -> Unit)?,
    val calendarLinks: (@Composable () -> Unit)?,
) {
    /** The tiles of the home, in the order of the maquette; a tile with nothing behind it is not shown. */
    fun tiles(): List<AdminPage> = AdminPage.entries.filter { page ->
        when (page) {
            AdminPage.Home -> false
            AdminPage.Announcements -> onOpenAnnouncements != null || onSaveDiscoverOrder != null
            AdminPage.Surprises -> onOpenOfferedSurprises != null
            AdminPage.Feedback -> onOpenFeedback != null || onOpenCrashes != null
            AdminPage.ViewAs -> onViewAs != null
            else -> true
        }
    }

    /** What waits behind the « Retours et plantages » tile: the new retours and the plantages. */
    val feedbackBadge: Int
        get() = (if (onOpenFeedback != null) feedbackUnseen else 0) + (if (onOpenCrashes != null) crashCount else 0)
}

/** Opens [page]: its screen, or straight the screen or dialog it is the only door to. */
private fun openTile(page: AdminPage, links: AdminLinks, show: (AdminPage) -> Unit) {
    when (page) {
        AdminPage.Surprises -> links.onOpenOfferedSurprises?.invoke()
        AdminPage.ViewAs -> links.onViewAs?.invoke()
        else -> show(page)
    }
}

@Composable
private fun HomePage(query: String, onQuery: (String) -> Unit, links: AdminLinks, onOpen: (AdminPage) -> Unit) {
    AdminSearchField(query, onQuery)
    if (query.isNotBlank()) {
        AdminSearchResults(query, searchEntries(links, onOpen))
        return
    }
    AdminTodoCard(links.feedbackUnseen, links.onOpenFeedback, links.crashCount, links.onOpenCrashes)
    AdminTileGrid(links.tiles(), mapOf(AdminPage.Feedback to links.feedbackBadge), onOpen)
}

/**
 * Every line of every screen, for « Chercher un réglage » (spec § 3): touching one opens its screen,
 * or straight what it opens. The keywords are the words the admin may type besides the name.
 */
@Composable
private fun searchEntries(links: AdminLinks, onOpen: (AdminPage) -> Unit): List<AdminSearchEntry> {
    val uri = LocalUriHandler.current
    val entries = mutableListOf(
        AdminSearchEntry("👤", stringResource(R.string.administration_chefs_title), AdminPage.Family, listOf("chef", "droits", "admin", "parent"), LineEnd.Screen) { onOpen(AdminPage.Family) },
        AdminSearchEntry("🏠", stringResource(R.string.administration_households_title), AdminPage.Family, listOf("foyer", "maison", "renommer", "supprimer", "ajouter"), LineEnd.Screen) { onOpen(AdminPage.Family) },
        AdminSearchEntry("🏆", stringResource(R.string.administration_challenge_title), AdminPage.Challenges, listOf("defi", "jauge", "mois", "liste"), LineEnd.Screen) { onOpen(AdminPage.Challenges) },
        AdminSearchEntry("📈", stringResource(R.string.administration_usage_line), AdminPage.Follow, listOf("utilisation", "temps", "statistiques", "usage"), LineEnd.Screen) { onOpen(AdminPage.Follow) },
        AdminSearchEntry("🔥", stringResource(R.string.administration_consumption_title), AdminPage.Follow, listOf("cout", "budget", "lectures", "ecritures", "photos", "stockage"), LineEnd.Screen) { onOpen(AdminPage.Follow) },
        AdminSearchEntry("💶", stringResource(R.string.administration_firebase_budget), AdminPage.Follow, listOf("budget", "cout", "facture", "alerte", "console", "prix"), LineEnd.Site) { uri.openUri(FIREBASE_BUDGET_URL) },
        AdminSearchEntry("📦", stringResource(R.string.export_title), AdminPage.Data, listOf("export", "sauvegarde", "copie", "telecharger"), LineEnd.Screen, links.onOpenExport),
    )
    links.onShareApp?.let { entries += AdminSearchEntry("📲", stringResource(R.string.administration_invite_title), AdminPage.Family, listOf("partager", "lien", "installer", "inviter", "whatsapp", "sms"), LineEnd.Screen, it) }
    links.onOpenAnnouncements?.let { entries += AdminSearchEntry("📣", stringResource(R.string.announcements_title), AdminPage.Announcements, listOf("annonce", "message", "notification", "prevenir"), LineEnd.Screen, it) }
    if (links.onSaveDiscoverOrder != null) {
        entries += AdminSearchEntry("🧭", stringResource(R.string.administration_discover_title), AdminPage.Announcements, listOf("decouvrir", "ordre", "semaine", "tuto"), LineEnd.Screen) { onOpen(AdminPage.Announcements) }
    }
    links.onOpenOfferedSurprises?.let { entries += AdminSearchEntry("🎁", stringResource(R.string.offered_surprises_title), AdminPage.Surprises, listOf("cadeau", "surprise", "offert", "annuler"), LineEnd.Screen, it) }
    links.onOpenFeedback?.let { entries += AdminSearchEntry("💬", stringResource(R.string.feedback_list_title), AdminPage.Feedback, listOf("idee", "souci", "probleme", "bug", "avis"), LineEnd.Screen, it) }
    links.onOpenCrashes?.let { entries += AdminSearchEntry("⚠️", stringResource(R.string.crashes_title), AdminPage.Feedback, listOf("crash", "erreur", "bug", "plante"), LineEnd.Screen, it) }
    if (links.calendarLinks != null) {
        entries += AdminSearchEntry("📅", stringResource(R.string.calendar_links_title), AdminPage.Data, listOf("agenda", "calendrier", "google", "lien", "couper"), LineEnd.Screen) { onOpen(AdminPage.Data) }
    }
    if (links.capsuleLeftovers.isNotEmpty()) {
        entries += AdminSearchEntry("💌", stringResource(R.string.capsule_leftovers_title), AdminPage.Data, listOf("capsule", "ancien", "parti"), LineEnd.Screen) { onOpen(AdminPage.Data) }
    }
    links.onViewAs?.let { entries += AdminSearchEntry("🎭", stringResource(R.string.view_as_title), AdminPage.ViewAs, listOf("demo", "membre", "essayer", "aider"), LineEnd.Screen, it) }
    return entries
}

/** 👨‍👩‍👧 Famille: the chefs de famille, the foyers, and the invitation to install the app. */
@Composable
private fun FamilyPage(
    state: AdministrationUiState.Ready,
    onSetChef: (Member, Boolean) -> Unit,
    onRenameHousehold: ((Household, String) -> Unit)?,
    onDeleteHousehold: (Household) -> Unit,
    onShareApp: (() -> Unit)?,
) {
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    AdminBlock(stringResource(R.string.administration_chefs_title)) {
        state.adults.forEachIndexed { i, row ->
            if (i > 0) AdminDivider()
            AdultSwitchRow(row, onSetChef)
        }
    }
    AdminBlock(stringResource(R.string.administration_households_title)) {
        state.households.forEachIndexed { i, row ->
            if (i > 0) AdminDivider()
            HouseholdLine(
                row,
                onRename = onRenameHousehold?.let { { renaming = row.household.id } },
                onDelete = { deleting = row.household.id },
            )
        }
    }
    if (onShareApp != null) {
        AdminBlock(null) {
            AdminLine("📲", stringResource(R.string.administration_invite_title), onShareApp, subtitle = stringResource(R.string.share_app_help))
        }
    }
    val toRename = state.households.firstOrNull { it.household.id == renaming }?.household
    if (toRename != null && onRenameHousehold != null) {
        RenameHouseholdDialog(
            household = toRename,
            onConfirm = { name -> onRenameHousehold(toRename, name); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    val toDelete = state.households.firstOrNull { it.household.id == deleting && it.memberCount == 0 }?.household
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.administration_household_delete_title, toDelete.name)) },
            text = { Text(stringResource(R.string.administration_household_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = { onDeleteHousehold(toDelete); deleting = null },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.administration_household_delete_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.action_keep))
                }
            },
        )
    }
}

/** 🏆 Défis: the challenge of this month and the next, until the list of the défis takes its place. */
@Composable
private fun ChallengesPage(challenges: List<MonthPick>, onPickChallenge: ((YearMonth, String) -> Unit)?) {
    if (onPickChallenge != null && challenges.isNotEmpty()) {
        AdminBlock(stringResource(R.string.administration_challenge_title)) { ChallengePickSection(challenges, onPickChallenge) }
    } else {
        AdminNote(stringResource(R.string.administration_challenges_empty))
    }
}

/** 📣 Annonces: send a notification to the family, and the order of « À découvrir ». */
@Composable
private fun AnnouncementsPage(links: AdminLinks) {
    links.onOpenAnnouncements?.let {
        AdminBlock(null) { AdminLine("📣", stringResource(R.string.announcements_title), it, subtitle = stringResource(R.string.announcements_entry_help)) }
    }
    if (links.onSaveDiscoverOrder != null) {
        AdminBlock(stringResource(R.string.administration_discover_title)) {
            DiscoverOrderSection(links.discoverOrder, links.discoverInTutorial, links.onSaveDiscoverOrder)
        }
    }
}

/** 💬 Retours et plantages: the two lists, each with what is new. */
@Composable
private fun FeedbackPage(links: AdminLinks) {
    AdminBlock(null) {
        links.onOpenFeedback?.let {
            AdminLine("💬", stringResource(R.string.feedback_list_title), it, subtitle = stringResource(R.string.feedback_list_help), badge = links.feedbackUnseen)
        }
        if (links.onOpenFeedback != null && links.onOpenCrashes != null) AdminDivider()
        links.onOpenCrashes?.let {
            AdminLine("⚠️", stringResource(R.string.crashes_title), it, subtitle = stringResource(R.string.crashes_help), badge = links.crashCount)
        }
    }
}

/** 📊 Suivi et coûts: the time spent in the app, what Firebase uses, and its budget (a site). */
@Composable
private fun FollowPage(onOpenUsage: (() -> Unit)?, consumption: ConsumptionCard?) {
    val uri = LocalUriHandler.current
    AdminBlock(null) {
        if (onOpenUsage != null) {
            AdminLine("📈", stringResource(R.string.administration_usage_line), onOpenUsage, subtitle = stringResource(R.string.administration_usage_line_help))
            AdminDivider()
        }
        // L'admin le 18/11 : le budget Firebase en un geste, depuis Administration.
        AdminLine(
            "💶",
            stringResource(R.string.administration_firebase_budget),
            { uri.openUri(FIREBASE_BUDGET_URL) },
            subtitle = stringResource(R.string.administration_firebase_budget_help),
            end = LineEnd.Site,
        )
    }
    if (consumption != null) {
        AdminBlock(stringResource(R.string.administration_consumption_title)) { ConsumptionSection(consumption) }
    }
    AdminNote(stringResource(R.string.administration_budget_note))
}

/** 💾 Données: the calendar links, the backup, and the capsules of members who left. */
@Composable
private fun DataPage(links: AdminLinks) {
    AdminBlock(null) {
        AdminLine("📦", stringResource(R.string.export_title), links.onOpenExport, subtitle = stringResource(R.string.administration_export_help))
    }
    links.calendarLinks?.let { AdminBlock(null) { it() } }
    if (links.capsuleLeftovers.isNotEmpty()) {
        AdminBlock(null) { CapsuleLeftoversSection(links.capsuleLeftovers, links.onDeleteCapsuleLeftovers) }
    }
}

/** One adult: the switch makes them chef de famille. The admin principal has every right anyway. */
@Composable
private fun AdultSwitchRow(row: AdultRow, onSetChef: (Member, Boolean) -> Unit) {
    val member = row.member
    val toggle = if (row.isOwner) {
        Modifier
    } else {
        Modifier.toggleable(member.isAdmin, role = Role.Switch) { on -> onSetChef(member, on) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(toggle)
            .heightIn(min = 56.dp)
            .padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberAvatar(member)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(member.firstName, style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    row.isOwner -> stringResource(R.string.administration_owner_row)
                    else -> row.householdName ?: stringResource(R.string.members_other_household)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!row.isOwner) Switch(checked = member.isAdmin, onCheckedChange = null)
    }
}

@Composable
private fun HouseholdLine(row: HouseholdRow, onRename: (() -> Unit)?, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.household.name, style = MaterialTheme.typography.titleMedium)
            Text(
                pluralStringResource(R.plurals.administration_household_members, row.memberCount, row.memberCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onRename != null) {
            IconButton(onClick = onRename, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.household_rename_action, row.household.name))
            }
        }
        // Only an empty household can go: its members would otherwise point to nothing.
        if (row.memberCount == 0) {
            IconButton(onClick = onDelete, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.administration_household_delete_action, row.household.name),
                )
            }
        }
    }
}

@Composable
private fun NewHouseholdDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.administration_household_add)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_HOUSEHOLD_NAME) },
                label = { Text(stringResource(R.string.member_household_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.action_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** Fictional family for previews and screenshots (never real names). */
internal fun previewAdministrationState(): AdministrationUiState.Ready {
    fun m(id: String, name: String, household: String, chef: Boolean = false) =
        Member(id, name, null, null, household, MemberProfile.Adult, chef, emptyList(), null)
    return AdministrationUiState.Ready(
        adults = listOf(
            AdultRow(m("a", "Camille", "h1", chef = true), "Foyer Martin", isOwner = true),
            AdultRow(m("d", "Inès", "h2", chef = true), "Foyer Bernard", isOwner = false),
            AdultRow(m("b", "Sacha", "h1"), "Foyer Martin", isOwner = false),
        ),
        households = listOf(
            HouseholdRow(Household("h2", "Foyer Bernard"), 2),
            HouseholdRow(Household("h1", "Foyer Martin"), 3),
            HouseholdRow(Household("h3", "Foyer Petit"), 0),
        ),
    )
}

@FamiliaPreviews
@Composable
private fun AdministrationScreenPreview() {
    FamiliaTheme {
        Surface {
            AdministrationScreen(
                previewAdministrationState(),
                onBack = {},
                onRetry = {},
                onSetChef = { _, _ -> },
                onAddHousehold = {},
                onDeleteHousehold = {},
                onOpenExport = {},
            )
        }
    }
}

/** « Voir comme… »: one line per member, the app opens as that member sees it. */
@Composable
private fun ViewAsDialog(members: List<Member>, onPick: (Member) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.view_as_title)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(members, key = { "view-as-${it.id}" }) { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = { onPick(member) })
                            .heightIn(min = 56.dp)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MemberAvatar(member)
                        Spacer(Modifier.width(16.dp))
                        Text(member.firstName, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** Utilisation et facturation du projet Firebase : la consommation, le forfait et l'alerte de budget. */
private const val FIREBASE_BUDGET_URL = "https://console.firebase.google.com/project/familia-93286/usage/details"
