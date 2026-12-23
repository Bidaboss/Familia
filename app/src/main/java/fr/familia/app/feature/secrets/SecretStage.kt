package fr.familia.app.feature.secrets

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import fr.familia.app.feature.defis.tree.DefiAnimal

/** One little show over the Accueil (récit 159 ter): at most 5 s, never in a loop. */
sealed interface SecretShow {
    /** How long it plays, animations on. */
    val durationMs: Int

    /** After a shake: the rain of the season, and an animal of the challenge tree bouncing across. */
    data class Rain(val kind: RainKind, val animal: DefiAnimal, val seed: Int) : SecretShow {
        override val durationMs = 4_500
    }

    /** After a shake, when the admin chose it: Santa Claus on his unicorn comes up from the bottom. */
    data object Santa : SecretShow {
        override val durationMs = 4_200
    }

    /** 5 touches on « Bonjour 👋 »: the leaves fall, then everything blooms again. */
    data class Bloom(val seed: Int) : SecretShow {
        override val durationMs = 4_000
    }

    /** The 3rd shake in a row: « Arrête, j'ai le tournis ! ». */
    data object Dizzy : SecretShow {
        override val durationMs = 2_500
    }

    /** The gazette pulled past its very end: an animal asleep snores « Tu as tout lu ». */
    data object Snore : SecretShow {
        override val durationMs = 4_000
    }
}

/**
 * The stage of the Accueil: one show at a time, and where the leaves fall from.
 * Provided by the Accueil only: nothing plays anywhere else.
 */
@Stable
class SecretStage {
    var show by mutableStateOf<SecretShow?>(null)
        private set

    /** Grows at each show started: the same show asked again plays from its start. */
    var run by mutableIntStateOf(0)
        private set

    /** Where the leaves of [SecretShow.Bloom] fall from (the 👋 of « Bonjour »), in the coordinates of the root. */
    var bloomFrom by mutableStateOf<Offset?>(null)

    /** Where the 👋 of « Bonjour » is touched, in the coordinates of the root; null while it is not on screen. */
    var hand by mutableStateOf<Rect?>(null)

    /** Plays [next] unless a show is already playing; true when it starts. */
    fun play(next: SecretShow): Boolean {
        if (show != null) return false
        replace(next)
        return true
    }

    /** Plays [next] at once, in place of the show playing: a shake counts every 3 s, a show lasts longer. */
    fun replace(next: SecretShow) {
        show = next
        run++
    }

    fun end() {
        show = null
    }
}

/** The stage of the Accueil; null everywhere else. */
val LocalSecretStage = compositionLocalOf<SecretStage?> { null }

/** The animals that can bounce after a shake: the guests of the challenge tree, the nest apart. */
val BouncingAnimals: List<DefiAnimal> = DefiAnimal.entries.filter { it != DefiAnimal.NEST }
