package local.files.explorer.install

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** 0.5.2: "Open" on the install sheet, which launches the app that was just installed (or is already installed). */
object InstalledAppLauncher {
    /**
     * The launch intent for [packageName] with FLAG_ACTIVITY_NEW_TASK, or null when the app isn't installed
     * or has no launcher screen (e.g. a service-only app). Needs the MAIN/LAUNCHER <queries> entry on Android 11+.
     */
    fun launchIntent(pm: PackageManager, packageName: String): Intent? =
        runCatching { pm.getLaunchIntentForPackage(packageName) }.getOrNull()?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Starts the installed app. Returns false when it can't be launched (the sheet then just stays open). */
    fun open(context: Context, packageName: String): Boolean {
        val intent = launchIntent(context.packageManager, packageName) ?: return false
        return try { context.startActivity(intent); true } catch (_: Exception) { false }
    }
}
