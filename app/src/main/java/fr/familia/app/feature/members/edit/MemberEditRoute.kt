package fr.familia.app.feature.members.edit

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.share.installedApkUri
import fr.familia.app.core.share.sendWithApk

/** Connects « Ajouter un membre » to its ViewModel and sends invitations. */
@Composable
fun MemberEditRoute(
    container: AppContainer?,
    currentMember: Member,
    onBack: () -> Unit,
) {
    val viewModel: MemberEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                MemberEditViewModel(container?.memberRepository, currentMember, savedState = createSavedStateHandle())
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    MemberEditScreen(
        state = state,
        onChange = viewModel::update,
        onAddHousehold = viewModel::addHousehold,
        onSave = viewModel::save,
        onBack = onBack,
        onInvite = { firstName, email -> shareInvitation(context, firstName, email) },
    )
}

/**
 * Opens the Android share sheet (WhatsApp, mail…) with the invitation and the file of the app itself
 * (CADRAGE-1: no more Drive link). Only the family's app attaches its file: a test APK never does.
 */
internal fun shareInvitation(context: Context, firstName: String, email: String) {
    val apk = if (BuildConfig.FAMILY_RELEASE) installedApkUri(context) else null
    val send = sendWithApk(context.getString(R.string.invite_message, firstName, email), apk)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.invite_chooser)))
}
