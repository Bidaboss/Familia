package fr.familia.app.feature.members.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.AppVersionSeen
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.pickGroups
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where a member's phone stands: up to date, behind, or never seen (a version from before 20/12). */
enum class VersionStatus { UpToDate, Behind, Unknown }

/** One line of « Versions de l'appli ». */
data class AppVersionRow(val member: Member, val seen: AppVersionSeen?, val status: VersionStatus)

/**
 * The lines of « Versions de l'appli » (l'admin, 20/12): every member who may have the app (not a
 * child without it), with the version their phone last wrote. [latestVersionCode] is the version
 * announced in config/app: at or above it, up to date. Without one (config/app not read yet, or
 * empty), the newest version seen in the family stands in, so a phone left behind still shows as
 * behind (lead test, 20/12): this list decides when the Drive can go. Never seen means a version
 * from before this list existed, so not up to date either.
 */
fun appVersionRows(members: List<Member>, seen: List<AppVersionSeen>, latestVersionCode: Long?): List<AppVersionRow> {
    val byMember = seen.associateBy { it.memberId }
    val withApp = members.filter { it.profile != MemberProfile.ChildWithoutApp }
    val reference = latestVersionCode ?: withApp.mapNotNull { byMember[it.id]?.versionCode }.maxOrNull()
    return withApp.map { member ->
        val mine = byMember[member.id]
        val status = when {
            mine == null -> VersionStatus.Unknown
            reference == null || mine.versionCode >= reference -> VersionStatus.UpToDate
            else -> VersionStatus.Behind
        }
        AppVersionRow(member, mine, status)
    }
}

private val seenDay = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)

/** « Versions de l'appli », in Administration, « Suivi »: by household, as every list of members. */
@Composable
internal fun AppVersionsSection(family: Family, rows: List<AppVersionRow>) {
    val behind = rows.count { it.status != VersionStatus.UpToDate }
    Text(
        if (behind == 0) stringResource(R.string.app_versions_all_up_to_date) else pluralStringResource(R.plurals.app_versions_behind, behind, behind),
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium,
        color = GlassColors.Soft,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
    val byId = rows.associateBy { it.member.id }
    pickGroups(rows.map { it.member }, family).forEach { group ->
        Text(
            group.name,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.labelLarge,
            color = GlassColors.Soft,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
        )
        group.members.forEach { member -> byId[member.id]?.let { VersionLine(it) } }
    }
}

@Composable
private fun VersionLine(row: AppVersionRow) {
    val seen = row.seen
    val detail = when {
        seen == null -> stringResource(R.string.app_versions_unknown)
        else -> stringResource(
            R.string.app_versions_line,
            seen.versionName.ifBlank { seen.versionCode.toString() },
            seen.seenAt?.let { seenDay.format(it.atZone(ZoneId.systemDefault())) } ?: "—",
        )
    }
    val (emoji, round) = when (row.status) {
        VersionStatus.UpToDate -> "✅" to GlassColors.GreenPale
        // Amber: late, it waits for a gesture; sand: nothing known. The lilac left with AUDIT-4 (audit design 20/12).
        VersionStatus.Behind -> "⏳" to Fam.WaitsPale
        VersionStatus.Unknown -> "❔" to Fam.Sand
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiRound(emoji, round, 36)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.member.firstName, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, color = GlassColors.Brown)
            Text(detail, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = GlassColors.Soft)
        }
    }
}
