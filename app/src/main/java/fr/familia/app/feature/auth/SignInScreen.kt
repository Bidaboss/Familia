package fr.familia.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassBackdrop
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassColors
import androidx.compose.foundation.layout.safeDrawingPadding

/** Sign-in screen (PRD, récit 1). Stateless: it shows [state] and reports clicks. */
@Composable
fun SignInScreen(
    state: SessionUiState,
    onSignInClick: () -> Unit,
    onUseAnotherAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The photo of the theme behind and one glass card, with the button style D (brief habillage verre, 01/12).
    GlassBackdrop(modifier) {
        // The version, discreet at the bottom, also while the session loads (just after the tree of the start screen).
        Text(
            text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelMedium,
            color = GlassColors.Soft,
            modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 12.dp),
        )
        if (state is SessionUiState.Loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@GlassBackdrop
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 48.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            GlassCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Home,
                        contentDescription = null, // Decorative: the app name is written below.
                        modifier = Modifier.size(64.dp),
                        tint = GlassColors.Lilac,
                    )
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = stringResource(R.string.sign_in_intro),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    when (state) {
                        is SessionUiState.NotAMember -> {
                            // A title, the address alone on its line, then what to do, on the left (AUDIT-25, REG-23).
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    stringResource(R.string.sign_in_not_a_member_title),
                                    fontSize = FamSize.Title,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GlassColors.Danger,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(state.email, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = GlassColors.Brown)
                                Text(stringResource(R.string.sign_in_not_a_member), style = MaterialTheme.typography.bodyLarge, color = GlassColors.Brown)
                            }
                            GlassButton(
                                stringResource(R.string.sign_in_use_another_account),
                                onClick = onUseAnotherAccountClick,
                                modifier = Modifier.fillMaxWidth(),
                                strong = true,
                            )
                        }
                        SessionUiState.FirebaseNotConfigured ->
                            Message(stringResource(R.string.sign_in_firebase_missing), isError = true)
                        else -> {
                            val error = (state as? SessionUiState.SignedOut)?.error
                            if (error != null) Message(stringResource(error.messageRes()), isError = true)
                            val busy = state is SessionUiState.SigningIn
                            val signingIn = stringResource(R.string.sign_in_in_progress)
                            FormSubmitButton(
                                text = stringResource(if (error != null) R.string.sign_in_retry else R.string.sign_in_with_google),
                                onClick = onSignInClick,
                                busy = busy,
                                modifier = if (busy) Modifier.semantics { contentDescription = signingIn } else Modifier,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) GlassColors.Danger else GlassColors.Soft,
        textAlign = TextAlign.Center,
    )
}

private fun SignInError.messageRes(): Int = when (this) {
    SignInError.NoGoogleAccount -> R.string.sign_in_error_no_account
    SignInError.Network -> R.string.sign_in_error_network
    SignInError.Unknown -> R.string.sign_in_error_unknown
}

@FamiliaPreviews
@Composable
private fun SignInScreenPreview() {
    FamiliaTheme { Surface { SignInScreen(SessionUiState.SignedOut(), {}, {}) } }
}

@FamiliaPreviews
@Composable
private fun SignInScreenNotAMemberPreview() {
    FamiliaTheme {
        Surface { SignInScreen(SessionUiState.NotAMember("prenom.nom@gmail.com"), {}, {}) }
    }
}
