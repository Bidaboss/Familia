package fr.familia.app.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassBackdrop
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.isVeryLargeText

/**
 * One screen of the tutorial. Stateless: [index] is the position in [pages]. "Passer" jumps to the
 * last screen, so that the notifications are always explained before the app opens.
 */
@Composable
fun OnboardingScreen(
    pages: List<OnboardingPage>,
    index: Int,
    notificationsAllowed: Boolean,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onAllowNotifications: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    onPrevious: () -> Unit = {},
) {
    val page = pages[index]
    val isLast = index == pages.lastIndex
    // The photo of the theme behind, the page on a glass card and the buttons style D (brief habillage verre, 01/12).
    GlassBackdrop(modifier) {
        // At 200 %, the whole page scrolls, buttons included; up to that, only the card, with a fade at its foot
        // while there is more to read (AUDIT-25, REG-04).
        val wholePage = isVeryLargeText()
        val big = isLargeText()
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().then(if (wholePage) Modifier.verticalScroll(scroll) else Modifier).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // A way back to see: not everyone knows the gesture of the phone (REG-46).
                if (index > 0) {
                    Surface(shape = CircleShape, color = GlassColors.Cream, contentColor = GlassColors.Brown, shadowElevation = 2.dp) {
                        IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.onboarding_previous))
                        }
                    }
                }
                // White on the photo, like the titles of the glass pages.
                val photo = LocalPhotoTheme.current != null
                Text(
                    stringResource(R.string.onboarding_progress, index + 1, pages.size),
                    style = if (photo) MaterialTheme.typography.bodyMedium.copy(shadow = PhotoTitleShadow) else MaterialTheme.typography.bodyMedium,
                    color = if (photo) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (!isLast) {
                    Surface(shape = CircleShape, color = GlassColors.Cream, contentColor = GlassColors.Brown, shadowElevation = 2.dp) {
                        FamTextButton(stringResource(R.string.onboarding_skip), onClick = onSkip)
                    }
                }
            }
            val card = @Composable {
                GlassCard {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = if (big) Alignment.Start else Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            page.icon,
                            contentDescription = null,
                            // The terracotta of Familia, no more the lilac of the mentions (audit design 19/12, AUDIT-4).
                            tint = Fam.Accent,
                            modifier = Modifier.size(if (big) 64.dp else 96.dp).then(if (big) Modifier.align(Alignment.CenterHorizontally) else Modifier),
                        )
                        Text(
                            stringResource(page.titleRes),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = if (big) TextAlign.Start else TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        // Long centred lines are hard to follow in large text: they go to the left.
                        Text(stringResource(page.bodyRes), style = MaterialTheme.typography.bodyLarge, textAlign = if (big) TextAlign.Start else TextAlign.Center)
                    }
                }
            }
            if (wholePage) {
                card()
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(scroll),
                        verticalArrangement = Arrangement.Center,
                    ) { card() }
                    if (scroll.canScrollForward) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(24.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, GlassColors.Cream))),
                        )
                    }
                }
            }
            when {
                !isLast -> FormSubmitButton(stringResource(R.string.onboarding_next), onClick = onNext)
                notificationsAllowed -> FormSubmitButton(stringResource(R.string.onboarding_start), onClick = onFinish)
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormSubmitButton(stringResource(R.string.onboarding_allow_notifications), onClick = onAllowNotifications)
                    GlassInk { GlassButton(stringResource(R.string.onboarding_not_now), onClick = onFinish, modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

@FamiliaPreviews
@Composable
private fun OnboardingScreenPreview() {
    FamiliaTheme {
        OnboardingScreen(onboardingPages(answersForChildren = true), 0, false, {}, {}, {}, {})
    }
}
