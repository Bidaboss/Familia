package fr.familia.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.form.ChoiceTile
import fr.familia.app.core.ui.form.ChoiceTiles
import fr.familia.app.core.ui.form.FormTile
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.feature.help.ScreenHelp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.NotificationFamily
import fr.familia.app.core.model.NotificationLevel
import fr.familia.app.core.model.NotificationPrefs
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamiliaPreviews

/**
 * Notifications, opened from the Famille tab. [notificationsAllowed] is false when Android blocks
 * them for the app (Android 13 and later ask first); the button then asks again.
 */
@Composable
fun NotificationSettingsScreen(
    state: NotificationSettingsUiState,
    notificationsAllowed: Boolean,
    onAllowNotifications: () -> Unit,
    onDayBeforeReminderChange: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSouvenirsChange: (Boolean) -> Unit = {},
    onTreeChange: (Boolean) -> Unit = {},
    onRecapChange: (Boolean) -> Unit = {},
    onBirthdayWishesChange: (Boolean) -> Unit = {},
    onPackingReminderChange: (Boolean) -> Unit = {},
    onLevelChange: (NotificationLevel) -> Unit = {},
    onFamilyChange: (NotificationFamily, Boolean) -> Unit = { _, _ -> },
    onQuietHoursChange: (Boolean) -> Unit = {},
    /** « Nouvelles publications » (récit 153): true for « Une fois par jour ». */
    onDailyPostsChange: (Boolean) -> Unit = {},
    /** Résumé du soir (récit 70): a kind in the 19 h résumé (true) or at once (false). */
    /** « Rappels quand je viens » (récit 56), shown only with its switch on. */
    defaultReminders: (@Composable () -> Unit)? = null,
) {
    // Habillage « photo + verre » (brief du 01/12, lot 4): the photo of the theme, « ← » and « ? » in
    // cream rounds, the glass FormTiles. No rule and no text changes.
    GlassPage(
        title = stringResource(R.string.notifications_title),
        onBack = onBack,
        modifier = modifier,
        actions = { HelpButton(ScreenHelp.Notifications) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                NotificationSettingsUiState.Loading ->
                    LoadingState(Modifier.align(Alignment.Center))
                NotificationSettingsUiState.Error -> ErrorState(onRetry = onRetry, title = stringResource(R.string.notifications_error_title))
                is NotificationSettingsUiState.Ready -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ClaySpacing.screen, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!notificationsAllowed) BlockedCard(onAllowNotifications)
                    // Récit 6 quinquies: a level sets every family at once; the switches stay free.
                    FormTile(icon = Icons.Outlined.Tune, title = stringResource(R.string.notifications_level_title)) {
                        ChoiceTiles(NotificationLevel.entries, columns = 1) { level, tileModifier ->
                            val (title, help) = levelTexts(level)
                            ChoiceTile(
                                title = stringResource(title),
                                selected = state.prefs.level == level,
                                onClick = { onLevelChange(level) },
                                modifier = tileModifier,
                                subtitle = stringResource(help),
                            )
                        }
                    }
                    FormTile(icon = Icons.Outlined.Checklist, title = stringResource(R.string.notifications_families_title)) {
                        NotificationFamily.entries.forEach { family ->
                            SettingSwitch(
                                title = stringResource(familyTitle(family)),
                                help = stringResource(familyHelp(family)),
                                checked = state.prefs.isOn(family),
                                onChange = { onFamilyChange(family, it) },
                                enabled = notificationsAllowed,
                            )
                        }
                        SettingSwitch(
                            title = stringResource(R.string.notifications_quiet_hours),
                            help = stringResource(R.string.notifications_quiet_hours_help),
                            checked = state.prefs.quietHours,
                            onChange = onQuietHoursChange,
                            enabled = notificationsAllowed,
                        )
                    }
                    // Récit 153: the new publications of the gazette, apart from the comments.
                    FormTile(icon = Icons.AutoMirrored.Outlined.Article, title = stringResource(R.string.notifications_new_posts_title)) {
                        ChoiceTiles(listOf(false, true), columns = 1) { daily, tileModifier ->
                            ChoiceTile(
                                title = stringResource(if (daily) R.string.notifications_new_posts_daily else R.string.notifications_new_posts_all),
                                selected = state.prefs.dailyPosts == daily,
                                onClick = { onDailyPostsChange(daily) },
                                modifier = tileModifier,
                                subtitle = stringResource(if (daily) R.string.notifications_new_posts_daily_help else R.string.notifications_new_posts_all_help),
                            )
                        }
                    }
                    if (defaultReminders != null) {
                        // The section draws no card of its own (it has its padding): on the cream glass here.
                        Box(Modifier.fillMaxWidth().creamGlass(22.dp).padding(vertical = 14.dp)) { GlassInk { defaultReminders() } }
                    }
                    FormTile(icon = Icons.Outlined.Settings, title = stringResource(R.string.notifications_details_title)) {
                        // The finer switches inside a family, as before.
                        if (state.prefs.isOn(NotificationFamily.Reminders)) {
                            SettingSwitch(
                                title = stringResource(R.string.notifications_reminder),
                                help = stringResource(R.string.notifications_reminder_help),
                                checked = state.dayBeforeReminder,
                                onChange = onDayBeforeReminderChange,
                                enabled = notificationsAllowed,
                            )
                        }
                        if (state.prefs.isOn(NotificationFamily.Weekly)) {
                            SettingSwitch(
                                title = stringResource(R.string.notifications_souvenirs),
                                help = stringResource(R.string.notifications_souvenirs_help),
                                checked = state.souvenirs,
                                onChange = onSouvenirsChange,
                                enabled = notificationsAllowed,
                            )
                            SettingSwitch(
                                title = stringResource(R.string.notifications_tree),
                                help = stringResource(R.string.notifications_tree_help),
                                checked = state.tree,
                                onChange = onTreeChange,
                                enabled = notificationsAllowed,
                            )
                            SettingSwitch(
                                title = stringResource(R.string.notifications_recap),
                                help = stringResource(R.string.notifications_recap_help),
                                checked = state.recap,
                                onChange = onRecapChange,
                                enabled = notificationsAllowed,
                            )
                            SettingSwitch(
                                title = stringResource(R.string.notifications_birthday_wishes),
                                help = stringResource(R.string.notifications_birthday_wishes_help),
                                checked = state.birthdayWishes,
                                onChange = onBirthdayWishesChange,
                                enabled = notificationsAllowed,
                            )
                        }
                        // « Ma valise » (récit 62): a trips notice, so it follows the switch of the trips.
                        if (state.prefs.isOn(NotificationFamily.Trips)) {
                            SettingSwitch(
                                title = stringResource(R.string.notifications_packing),
                                help = stringResource(R.string.notifications_packing_help),
                                checked = state.packingReminder,
                                onChange = onPackingReminderChange,
                                enabled = notificationsAllowed,
                            )
                        }
                        GlassButton(
                            stringResource(R.string.notifications_system_settings),
                            onClick = onOpenSystemSettings,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.saveFailed) {
                        GlassCard {
                            Text(
                                stringResource(R.string.notifications_save_failed),
                                color = GlassColors.Danger,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun familyTitle(family: NotificationFamily): Int = when (family) {
    NotificationFamily.Planning -> R.string.notifications_family_planning
    NotificationFamily.Reminders -> R.string.notifications_family_reminders
    NotificationFamily.Gifts -> R.string.notifications_family_gifts
    NotificationFamily.GoodNews -> R.string.notifications_good_news
    NotificationFamily.Comments -> R.string.notifications_family_comments
    NotificationFamily.HelpRequests -> R.string.notifications_family_help
    NotificationFamily.Trips -> R.string.notifications_family_trips
    NotificationFamily.Weekly -> R.string.notifications_family_weekly
}

private fun familyHelp(family: NotificationFamily): Int = when (family) {
    NotificationFamily.Planning -> R.string.notifications_family_planning_help
    NotificationFamily.Reminders -> R.string.notifications_family_reminders_help
    NotificationFamily.Gifts -> R.string.notifications_family_gifts_help
    NotificationFamily.GoodNews -> R.string.notifications_good_news_help
    NotificationFamily.Comments -> R.string.notifications_family_comments_help
    NotificationFamily.HelpRequests -> R.string.notifications_family_help_help
    NotificationFamily.Trips -> R.string.notifications_family_trips_help
    NotificationFamily.Weekly -> R.string.notifications_family_weekly_help
}

private fun levelTexts(level: NotificationLevel): Pair<Int, Int> = when (level) {
    NotificationLevel.All -> R.string.notifications_level_all to R.string.notifications_level_all_help
    NotificationLevel.Essential -> R.string.notifications_level_essential to R.string.notifications_level_essential_help
    NotificationLevel.Minimal -> R.string.notifications_level_minimal to R.string.notifications_level_minimal_help
}

/** Nothing gets through while Android blocks them: said in the red of an alert (REG-05), with the way out. */
@Composable
private fun BlockedCard(onAllow: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .creamGlass(22.dp)
            .background(Fam.Danger.copy(alpha = 0.12f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.NotificationsOff, contentDescription = null, tint = Fam.Danger, modifier = Modifier.size(28.dp)) // The title says it.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.notifications_blocked_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Fam.Ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.notifications_blocked_body), style = MaterialTheme.typography.bodyLarge, color = Fam.Ink)
            }
        }
        FamButton(stringResource(R.string.notifications_blocked_action), onClick = onAllow, modifier = Modifier.fillMaxWidth())
    }
}

/** [enabled] false: the phone blocks every notification, so the switch cannot do anything and says why. */
@Composable
private fun SettingSwitch(title: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                if (enabled) help else stringResource(R.string.notifications_blocked_switch),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@FamiliaPreviews
@Composable
private fun NotificationSettingsPreview() {
    FamiliaTheme {
        Surface {
            NotificationSettingsScreen(
                state = NotificationSettingsUiState.Ready(dayBeforeReminder = true),
                notificationsAllowed = false,
                onAllowNotifications = {},
                onDayBeforeReminderChange = {},
                onOpenSystemSettings = {},
                onRetry = {},
                onBack = {},
            )
        }
    }
}
