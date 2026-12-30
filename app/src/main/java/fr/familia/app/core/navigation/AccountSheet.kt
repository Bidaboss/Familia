package fr.familia.app.core.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.calendar.CalendarPromptSettings
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.photo.GalleryCopies
import fr.familia.app.core.photo.GalleryCopySettings
import fr.familia.app.core.photo.canCopyToGallery
import fr.familia.app.core.share.canShareApp
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.SectionLabel
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.core.whatsnew.WhatsNew
import fr.familia.app.core.whatsnew.WhatsNewPreferences
import fr.familia.app.feature.families.FamilySwitch
import fr.familia.app.feature.families.familyColor
import fr.familia.app.feature.update.AccountUpdateRow
import fr.familia.app.feature.update.LocalInAppUpdater
import fr.familia.app.feature.update.LocalUpdateOffer
import fr.familia.app.feature.update.UpdateDot
import fr.familia.app.feature.update.UpdateRing
import fr.familia.app.feature.update.UpdateStep
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf

/**
 * What the sheet of the avatar opens (DESIGN-12). A null entry does not show: its module is off,
 * or it is not for this member (Administration for the admin principal only).
 * « Vérifier les mises à jour » is no longer here: it heads « Quoi de neuf ? » (menu compte v1, 01/12).
 */
class AccountActions(
    val onOpenProfile: (() -> Unit)?,
    val onOpenAppearance: (() -> Unit)?,
    val onOpenNotifications: () -> Unit,
    val onOpenHelp: () -> Unit,
    val onOpenWhatsNew: (() -> Unit)? = null,
    val onOpenFeedback: (() -> Unit)?,
    /** « Partager Familia », given the first name of the admin principal; null in « Voir comme ». */
    val onShareApp: ((ownerFirstName: String?) -> Unit)?,
    val onOpenChildrenUsage: (() -> Unit)?,
    val onOpenAdministration: (() -> Unit)?,
    /** « Voir dans mon agenda » (récit 49): null while its module is off, or in « Voir comme ». */
    val onOpenCalendarFeed: (() -> Unit)? = null,
    /** « Retélécharger Familia » (30/12): null in a test APK, which never takes the family's one. */
    val onRedownload: (() -> Unit)? = null,
)

/**
 * My photo at the right of the bar of the 5 tabs, 40 dp in a 56 dp target (DESIGN-12). While a
 * version waits, a yellow dot at its top right (maquette mise-a-jour v2, B); the target stays the photo.
 */
@Composable
fun AccountButton(member: Member, onClick: () -> Unit) {
    val update = LocalUpdateOffer.current
    // While the update downloads in the background, a green ring that fills up takes the place of the dot (C bis).
    val updater = LocalInAppUpdater.current
    val downloading = (updater?.step as? UpdateStep.Downloading)?.takeIf { updater?.inBackground == true && !updater.silent }
    val label = when {
        downloading != null -> stringResource(R.string.account_open_downloading, (downloading.progress * 100).toInt())
        update != null -> stringResource(R.string.account_open_update)
        else -> stringResource(R.string.account_open)
    }
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp).semantics { contentDescription = label }) {
        Box(Modifier.size(50.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            MemberAvatar(member, size = 40.dp)
            when {
                downloading != null -> UpdateRing(downloading.progress, size = 50.dp)
                update != null -> UpdateDot(Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp))
            }
        }
    }
}

/**
 * Whether « Quoi de neuf ? » carries « NOUVEAU » in the menu: the latest version that has cards for
 * me has not been opened yet from the menu (or from Aide). Kept on the phone, like the rest of it.
 */
@Composable
fun rememberWhatsNewBadge(container: AppContainer?, member: Member): Boolean {
    val configs = remember(container) { container?.appConfigRepository?.observeAppConfig()?.catch { } ?: flowOf(null) }
    val config by configs.collectAsStateWithLifecycle(initialValue = null)
    val families = remember(container) { container?.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by families.collectAsStateWithLifecycle(initialValue = null)
    // The corrections are for the admin principal only (AUDIT-10).
    val owner = family?.ownerId != null && family?.ownerId == member.id
    val context = LocalContext.current
    val latest = config?.let { WhatsNew.history(it.whatsNew, BuildConfig.VERSION_CODE.toLong(), WhatsNew.isChild(member.profile), owner) }
        ?.firstOrNull()?.first?.id ?: return false
    if (LocalViewAs.current.viewed != null) return false
    return remember(latest, member.id) { WhatsNewPreferences(context.applicationContext).menuSeen(member.id) != latest }
}

/**
 * The sheet of the avatar, maquette design/menu-compte/menu-compte-v1 (validée le 01/12): on cream
 * glass, my card first (it opens my fiche), then three groups of white tiles (Mon espace, Familia,
 * Aide et retours), and Administration alone at the bottom, for the admin principal only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(
    container: AppContainer?,
    member: Member,
    actions: AccountActions,
    onDismiss: () -> Unit,
    whatsNewIsNew: Boolean = rememberWhatsNewBadge(container, member),
    /** « Mes familles » under my card, for a member of several (AUDIT-39); null for one family. */
    familySwitch: FamilySwitch? = null,
) {
    val familyFlow = remember(container) { container?.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by familyFlow.collectAsStateWithLifecycle(initialValue = null)
    val isOwner = family?.ownerId != null && family?.ownerId == member.id
    val hasChildWithApp = family?.members.orEmpty().any { it.profile == MemberProfile.ChildWithApp && member.id in it.parentIds }
    val ownerName = family?.members?.firstOrNull { it.id == family?.ownerId }?.firstName
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val appContext = LocalContext.current.applicationContext
    // Never in « Voir comme »: it is the setting of this phone, for the member signed in.
    val viewingAs = LocalViewAs.current.viewed != null
    val galleryCopy = remember(appContext, viewingAs) {
        GalleryCopySettings(appContext).takeIf { canCopyToGallery() && !viewingAs }
    }
    var galleryOn by remember(galleryCopy) { mutableStateOf(galleryCopy?.enabled ?: false) }
    LaunchedEffect(galleryOn) {
        val settings = galleryCopy ?: return@LaunchedEffect
        if (settings.enabled == galleryOn) return@LaunchedEffect
        settings.enabled = galleryOn
        if (galleryOn) GalleryCopies.schedule(appContext, member.id) else GalleryCopies.stop(appContext)
    }
    // Récit 152: the band after « Je viens », turned back on here after « Ne plus proposer ».
    val calendarPrompt = remember(appContext, viewingAs) { CalendarPromptSettings(appContext).takeIf { !viewingAs } }
    var calendarPromptOn by remember(calendarPrompt) { mutableStateOf(calendarPrompt?.enabled ?: false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = SheetGlass,
        contentColor = GlassColors.Brown,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HandleColor) },
    ) {
        GlassInk {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
            ) {
                fun go(action: () -> Unit): () -> Unit = {
                    onDismiss()
                    action()
                }
                // Maquette mise-a-jour v2 (B bis): a waiting version heads the sheet, above my card.
                val update = LocalUpdateOffer.current
                val updater = LocalInAppUpdater.current
                if (update != null && updater != null) {
                    AccountUpdateRow(
                        update.versionName,
                        onUpdate = go { updater.start(update) },
                        ink = GlassColors.Brown,
                        soft = GlassColors.Soft,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                MeCard(member, actions.onOpenProfile?.let { go(it) })
                familySwitch?.let { switch -> FamiliesGroup(switch, onOpen = { id -> go { switch.onOpen(id) }() }) }

                // Mon espace: what is set for me on this phone.
                val calendarFeed = actions.onOpenCalendarFeed
                val childrenUsage = actions.onOpenChildrenUsage
                AccountGroup(
                    R.string.account_group_mine,
                    buildList {
                        actions.onOpenAppearance?.let { add(AccountItem("🎨", R.string.appearance_title, go(it))) }
                        add(AccountItem("🔔", R.string.notifications_title, go(actions.onOpenNotifications)))
                        // Récit 148: the photos of the others in the gallery, on by default; turned off here.
                        if (galleryCopy != null) {
                            add(AccountItem("🖼️", R.string.gallery_copy_title, { galleryOn = !galleryOn }, checked = galleryOn, subRes = R.string.gallery_copy_keep_private))
                        }
                        if (calendarPrompt != null) {
                            add(
                                AccountItem(fr.familia.app.core.ui.Picto.Calendar.emoji, R.string.calendar_prompt_setting, {
                                    calendarPromptOn = !calendarPromptOn
                                    calendarPrompt.enabled = calendarPromptOn
                                }, checked = calendarPromptOn),
                            )
                        }
                        // A child has no link (récit 49): the rules refuse it too.
                        if (calendarFeed != null && member.profile == MemberProfile.Adult) {
                            add(AccountItem(fr.familia.app.core.ui.Picto.Calendar.emoji, R.string.account_calendar_feed, go(calendarFeed)))
                        }
                        // The admin principal finds everyone's time in Administration instead.
                        if (childrenUsage != null && !isOwner && hasChildWithApp) {
                            add(AccountItem("⏱️", R.string.usage_children_title, go(childrenUsage)))
                        }
                    },
                )

                // Familia: the app itself. Only the admin principal sends the install link (rév. 229).
                val share = actions.onShareApp
                AccountGroup(
                    R.string.account_group_familia,
                    buildList {
                        actions.onOpenWhatsNew?.let { add(AccountItem("✨", R.string.account_whats_new, go(it), badge = whatsNewIsNew)) }
                        if (share != null && canShareApp(member, family?.ownerId)) {
                            add(AccountItem("↗️", R.string.share_app_title, go { share(ownerName) }))
                        }
                    },
                )

                AccountGroup(
                    R.string.account_group_help,
                    buildList {
                        add(AccountItem("❓", R.string.help_title, go(actions.onOpenHelp)))
                        actions.onOpenFeedback?.let { add(AccountItem("💡", R.string.feedback_title, go(it))) }
                        actions.onRedownload?.let { add(AccountItem("🔄", R.string.redownload_title, go(it), subRes = R.string.redownload_sub)) }
                    },
                )

                val administration = actions.onOpenAdministration
                if (administration != null && isOwner) {
                    AccountGroup(null, listOf(AccountItem("🛡️", R.string.administration_title, go(administration))))
                }

                // The version of the app, discreet at the bottom of the list.
                Text(
                    text = if (update != null) {
                        stringResource(R.string.app_version_update_ready, BuildConfig.VERSION_NAME, update.versionName)
                    } else {
                        stringResource(R.string.app_version, BuildConfig.VERSION_NAME)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = GlassColors.Soft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
        }
    }
}

/** A line of the sheet: its emoji, its label, and « NOUVEAU » in place of the chevron when [badge]. */
private class AccountItem(
    val emoji: String,
    @StringRes val labelRes: Int,
    val onClick: () -> Unit,
    val badge: Boolean = false,
    /** A setting turned on and off in place (a switch instead of the chevron); null for a page. */
    val checked: Boolean? = null,
    /** A sentence under the label, for a setting that needs one (récit 148). */
    @StringRes val subRes: Int? = null,
)

/** My photo and first name, « Ma fiche · voir et modifier »: the whole card opens my fiche. */
@Composable
private fun MeCard(member: Member, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Fam.Surface)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { }
            .heightIn(min = 72.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.clearAndSetSemantics { }) { MemberAvatar(member, size = 52.dp) }
        Column(Modifier.weight(1f)) {
            Text(member.firstName, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Lead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.account_profile_sub), color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
        }
        if (onClick != null) Chevron()
    }
}

/** A group: its small label in capitals (none for Administration), then white tiles with a line between two. */
@Composable
private fun AccountGroup(@StringRes titleRes: Int?, items: List<AccountItem>) {
    if (items.isEmpty()) return
    if (titleRes != null) {
        SectionLabel(stringResource(titleRes), Modifier.padding(start = 8.dp, top = 14.dp, bottom = 6.dp), color = GroupLabel)
    } else {
        Spacer(Modifier.height(14.dp))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Fam.Surface)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 4.dp), thickness = 1.dp, color = RowLine)
            AccountRow(item.emoji, item.labelRes, item.onClick, item.badge, item.checked, item.subRes)
        }
    }
}

/** « Mes familles »: one line per family, « ✓ Ouverte » on the one open; a touch opens another. */
@Composable
private fun FamiliesGroup(switch: FamilySwitch, onOpen: (String) -> Unit) {
    SectionLabel(stringResource(R.string.families_mine), Modifier.padding(start = 8.dp, top = 14.dp, bottom = 6.dp), color = GroupLabel)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(FamRadius.CardShape)
            .background(Fam.Surface)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        switch.families.forEachIndexed { index, family ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 4.dp), thickness = 1.dp, color = RowLine)
            val open = family.id == switch.current.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(FamRadius.CardShape)
                    .then(if (open) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.families_open_action)) { onOpen(family.id) })
                    .semantics(mergeDescendants = true) { }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(34.dp).border(2.5.dp, familyColor(family.colorIndex), CircleShape).padding(2.dp).clip(CircleShape)) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.requiredSize(44.dp).align(Alignment.Center))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        family.name.ifBlank { stringResource(R.string.families_unnamed) },
                        fontWeight = FontWeight.Bold,
                        fontSize = FamSize.Body,
                    )
                    // Under the name in very large text: beside it, « Famille » was cut in the middle.
                    if (open && isVeryLargeText()) OpenFamilyPill()
                }
                if (!open) Chevron() else if (!isVeryLargeText()) OpenFamilyPill()
            }
        }
    }
}

/** « ✓ Ouverte », on the family whose gazette is open. */
@Composable
private fun OpenFamilyPill() {
    Row(
        Modifier.clip(FamRadius.Circle).background(Fam.SuccessPale).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = Fam.Success, modifier = Modifier.size(16.dp))
        Text(stringResource(R.string.families_open), color = Fam.Success, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note)
    }
}

@Composable
private fun AccountRow(
    emoji: String,
    @StringRes labelRes: Int,
    onClick: () -> Unit,
    badge: Boolean = false,
    checked: Boolean? = null,
    @StringRes subRes: Int? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (checked != null) {
                    Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { onClick() })
                } else {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                },
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) { ModuleEmoji(emoji, FamSize.Figure) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(labelRes), fontWeight = FontWeight.Bold, fontSize = FamSize.Body)
            subRes?.let { Text(stringResource(it), fontSize = FamSize.Note, color = GlassColors.Soft) }
        }
        if (checked != null) {
            Switch(checked = checked, onCheckedChange = null)
        } else if (badge) {
            Text(
                stringResource(R.string.whats_new_new_tag).uppercase(java.util.Locale.FRANCE),
                color = GlassColors.Brown,
                fontWeight = FontWeight.ExtraBold,
                fontSize = FamSize.Note,
                letterSpacing = 0.5.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(BadgeOrange)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
        } else {
            Chevron()
        }
    }
}

@Composable
private fun Chevron() {
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ChevronColor)
}

/** The cream glass of the sheet (rgba 255, 248, 236, .97). */
private val SheetGlass = Color(0xF7FFF8EC)
private val HandleColor = Fam.Handle
private val GroupLabel = Color(0xFF6E5E4C)
private val RowLine = Color(0xFFF0E6D4)
private val ChevronColor = Color(0xFFB5A590)
private val BadgeOrange = Fam.BadgeOrange
