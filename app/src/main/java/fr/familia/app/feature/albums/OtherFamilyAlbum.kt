package fr.familia.app.feature.albums

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.FamilyPhotos
import fr.familia.app.core.family.OtherFamily
import fr.familia.app.core.family.openInFamily
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.mention.LocalMentionFamily
import fr.familia.app.core.mention.LocalOpenMember
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.memberInitials
import fr.familia.app.core.notifications.FamiliaMessagingService
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.LocalMemberInitials
import fr.familia.app.core.ui.LocalMemberPhotos
import fr.familia.app.core.ui.SkeletonGrid
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.rememberMemberPhotos
import fr.familia.app.feature.feed.publish.LocalAddGrimaces
import fr.familia.app.feature.photothrow.LocalPhotoThrow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

/**
 * Plusieurs familles (récit 145): an album of another family of the member, looked at without
 * leaving the open family (retour d'essai du 23/12: the app used to restart on the other family, on
 * its Accueil for « Moments » and the albums made by hand). Photos, J'aime and comments are read and
 * written in the album's own family, as the member they are there. « Lancer » finds only the phones
 * open on that same family; the grimaces, which would bring a photo to the open family, are not
 * offered. The trip or the event itself still opens its family.
 */
@Composable
fun OtherFamilyAlbumRoute(container: AppContainer?, currentMember: Member, familyId: String, albumKey: String, onBack: () -> Unit) {
    var tries by remember { mutableIntStateOf(0) }
    var found by remember(familyId) { mutableStateOf<Pair<OtherFamily, Member>?>(null) }
    var failed by remember(familyId) { mutableStateOf(false) }
    LaunchedEffect(container, familyId, tries) {
        if (found != null) return@LaunchedEffect
        failed = false
        found = otherFamilyMember(container, currentMember, familyId)
        failed = found == null
    }
    val (other, me) = found ?: run {
        GlassPage(title = stringResource(R.string.albums_title), onBack = onBack, fullWidth = true) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                if (failed) {
                    ErrorState(onRetry = { tries++ }, modifier = Modifier.padding(16.dp).creamGlass(), title = stringResource(R.string.albums_error_title))
                } else {
                    SkeletonGrid(Modifier.fillMaxSize().padding(4.dp))
                }
            }
        }
        return
    }
    val context = LocalContext.current
    val familyFlow = remember(other) { other.container.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by familyFlow.collectAsStateWithLifecycle(initialValue = null)
    val faces by rememberMemberPhotos(other.container.memberPhotoRepository)
    // Null while « Voir comme » shows the app as another member, as in the open family.
    val thrownHere = LocalPhotoThrow.current
    val thrownThere = remember(thrownHere, familyId, me, family) { thrownHere?.elsewhere(familyId, me, family?.members.orEmpty()) }
    FamilyPhotos(familyId) {
        CompositionLocalProvider(
            LocalMemberPhotos provides faces,
            LocalMemberInitials provides remember(family?.members) { memberInitials(family?.members.orEmpty()) },
            LocalMentionFamily provides family,
            // The card of a member opens in the open family only.
            LocalOpenMember provides null,
            LocalAddGrimaces provides null,
            LocalPhotoThrow provides thrownThere,
        ) {
            AlbumGridRoute(
                container = other.container,
                currentMember = me,
                albumKey = albumKey,
                onBack = onBack,
                onOpenRef = { album ->
                    val key = if (album.kind == AlbumKind.Trip) FamiliaMessagingService.EXTRA_TRIP_ID else FamiliaMessagingService.EXTRA_EVENT_ID
                    openInFamily(context, container, familyId, bundleOf(key to album.refId))
                },
                onAdd = null,
                elsewhere = other.tag,
            )
        }
    }
}

/** The family [familyId] of [me], and who they are there; null when it is not theirs or cannot be read. */
internal suspend fun otherFamilyMember(container: AppContainer?, me: Member, familyId: String): Pair<OtherFamily, Member>? {
    val other = otherFamiliesOf(container, me)?.second?.firstOrNull { it.tag.id == familyId } ?: return null
    return try {
        other.container.memberRepository?.observeFamily()?.first()?.members?.firstOrNull { it.id == other.meId }?.let { other to it }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
