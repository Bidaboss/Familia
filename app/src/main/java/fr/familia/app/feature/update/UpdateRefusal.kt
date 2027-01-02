package fr.familia.app.feature.update

import android.content.Context
import android.content.pm.PackageInstaller
import fr.familia.app.BuildConfig
import fr.familia.app.core.crash.PendingCrashStore
import fr.familia.app.core.crash.PendingCrash
import fr.familia.app.core.crash.pendingCrash
import fr.familia.app.core.crash.shortDigest
import fr.familia.app.core.model.CrashReport
import java.io.IOException

/**
 * Why Android did not install a downloaded APK (retour du 26/12: a phone said « la connexion a
 * peut-être coupé » after a complete download). [status] is PackageInstaller.STATUS_*, or null when
 * the install could not even start; [message] is Android's own text (« INSTALL_FAILED_… »).
 */
data class UpdateRefusal(val kind: Kind, val status: Int? = null, val message: String? = null) {

    /**
     * [Unverified]: the phone's check of the apps (Play Protect) said no. Android files it under
     * STATUS_FAILURE_ABORTED too, but nobody cancelled anything (Pixel, 02/01).
     */
    enum class Kind { Cancelled, NoSpace, Blocked, Unverified, Other }

    /** « INSTALL_FAILED_INSUFFICIENT_STORAGE », the name Android gives to the refusal, when it gives one. */
    val code: String? get() = message?.let { CODE.find(it)?.value }

    /**
     * The phone's maker refused the session before Android could ask anything (« INSTALL_FAILED_ABORTED:
     * Permission denied », Xiaomi, 30/12). A member who says no gives « User rejected permissions ».
     */
    val byMaker: Boolean get() = refusedByMaker(status, message)

    companion object {
        private fun refusedByMaker(status: Int?, message: String?) =
            status == PackageInstaller.STATUS_FAILURE_ABORTED && message.orEmpty().contains("Permission denied", ignoreCase = true)

        private val CODE = Regex("INSTALL_[A-Z_]+")

        fun of(status: Int, message: String?): UpdateRefusal = UpdateRefusal(
            when (status) {
                PackageInstaller.STATUS_FAILURE_ABORTED -> when {
                    refusedByMaker(status, message) -> Kind.Blocked
                    message.orEmpty().contains("INSTALL_FAILED_VERIFICATION_FAILURE") -> Kind.Unverified
                    else -> Kind.Cancelled
                }
                PackageInstaller.STATUS_FAILURE_STORAGE -> Kind.NoSpace
                PackageInstaller.STATUS_FAILURE_BLOCKED -> Kind.Blocked
                else -> if (message.orEmpty().contains("INSUFFICIENT_STORAGE")) Kind.NoSpace else Kind.Other
            },
            status,
            message,
        )

        /** The install session could not be opened or filled: no room left, or a refusal of the phone. */
        fun of(error: Exception): UpdateRefusal {
            val text = "${error.javaClass.simpleName} ${error.message.orEmpty()}".trim()
            return UpdateRefusal(if (isPhoneFull(error)) Kind.NoSpace else Kind.Other, message = text)
        }
    }
}

private val NO_SPACE = listOf("ENOSPC", "No space", "not enough space")

/** True when [error] says there is no room left on the phone, whether it was downloading or installing. */
internal fun isPhoneFull(error: Exception): Boolean =
    error is IOException && NO_SPACE.any { error.message.orEmpty().contains(it, ignoreCase = true) }

/** The kinds of the reports of a failed update in « Plantages »: the app did not close. */
class UpdateInstallRefused : Exception()
class UpdateDownloadRefused : Exception()

/**
 * Every refused update goes with the crashes kept on the phone and reaches « Plantages » at the next
 * launch (l'admin, 26/12): the words of Android, the versions and the free space. Nothing of the member.
 */
internal object UpdateReports {

    fun installRefused(context: Context, refusal: UpdateRefusal, versionCode: Long, silent: Boolean) = add(context) {
        updateReport(
            UpdateInstallRefused(),
            key = "${refusal.status}|${refusal.code}",
            lines = listOf(
                "Statut Android : ${refusal.status ?: "installation non commencée"}",
                "Message : ${refusal.message?.take(MESSAGE_MAX) ?: "aucun"}",
                versions(versionCode),
                if (silent) "Installation silencieuse" else "Installation demandée",
                freeSpace(context),
            ),
        )
    }

    /** Only what is not the network: a refused or different file. A cut connection says nothing. */
    fun downloadFailed(context: Context, error: Exception, versionCode: Long) {
        if (error !is ApkDownloadException || error.network) return
        add(context) {
            updateReport(
                UpdateDownloadRefused(),
                key = error.message.orEmpty(),
                lines = listOf("Message : ${error.message}", versions(versionCode), freeSpace(context)),
            )
        }
    }

    private fun versions(target: Long) = "De la version ${BuildConfig.VERSION_CODE} à la $target"

    private fun freeSpace(context: Context) = "Place libre : ${context.cacheDir.usableSpace / (1024 * 1024)} Mo"

    private fun add(context: Context, report: () -> PendingCrash) {
        // Never let the report hide the failure itself.
        runCatching { PendingCrashStore(context.applicationContext).add(report()) }
    }

    private const val MESSAGE_MAX = 300
}

/** One kind in « Plantages » per reason ([key]), so a new reason is told to the admin as new. */
internal fun updateReport(error: Exception, key: String, lines: List<String>): PendingCrash {
    val name = error.javaClass.name
    return pendingCrash(error, "Mise à jour", System.currentTimeMillis()).copy(
        trace = (listOf(name) + lines.map { "\t$it" }).joinToString("\n").take(CrashReport.TRACE_MAX),
        signature = shortDigest("$name|$key"),
    )
}
