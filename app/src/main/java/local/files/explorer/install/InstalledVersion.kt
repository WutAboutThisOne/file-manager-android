package local.files.explorer.install

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

/** How the APK in the install sheet relates to what's already installed (0.5.2). */
enum class InstallRelation {
    /** Not installed, or the installed app isn't visible to us: offer Install as before. */
    NOT_INSTALLED,
    /** An older version is installed: offer Update. */
    UPDATE,
    /** The same versionCode is installed: no point installing again. */
    SAME_VERSION,
    /** A newer versionCode is installed: installing would be a downgrade, which Android refuses. */
    NEWER_INSTALLED,
    /** Installed, but signed with a different key: an update would fail with a conflict. */
    SIGNATURE_MISMATCH,
}

data class InstalledCheck(
    val relation: InstallRelation,
    val installedVersionName: String? = null,
    val installedVersionCode: Long = 0,
    /** The APK is File Manager itself. */
    val self: Boolean = false,
) {
    /** Same or newer version already installed, or a signature clash: show the message + Open instead of Install. */
    val blocksInstall: Boolean get() = relation == InstallRelation.SAME_VERSION ||
        relation == InstallRelation.NEWER_INSTALLED || relation == InstallRelation.SIGNATURE_MISMATCH

    fun installedLabel(): String = "${installedVersionName ?: "?"} ($installedVersionCode)"
}

object InstalledVersions {
    @Suppress("DEPRECATION")
    private fun installed(pm: PackageManager, pkg: String): PackageInfo? = try {
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getPackageInfo(pkg, flags)
    } catch (_: PackageManager.NameNotFoundException) { null } catch (_: Exception) { null }

    @Suppress("DEPRECATION")
    private fun archive(pm: PackageManager, path: String): PackageInfo? {
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        return try {
            if (Build.VERSION.SDK_INT >= 33) pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            else pm.getPackageArchiveInfo(path, flags)
        } catch (_: Throwable) { null } // unreadable signature: skip the signature comparison
    }

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo?): Set<String>? {
        info ?: return null
        val si = info.signingInfo ?: return null
        val sigs = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory ?: si.apkContentsSigners
        return sigs?.map { it.toCharsString() }?.toSet()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Compares [info] with the installed app of the same package. On Android 11+ other apps are only visible
     * if they have a launcher screen (the MAIN/LAUNCHER <queries> entry) or are File Manager itself; an
     * invisible app is reported as NOT_INSTALLED, and Android's own installer still decides.
     * [apkPath] is the APK file (for bundles, the extracted base APK) used to compare signatures.
     */
    fun check(context: Context, info: ApkInfo, apkPath: String? = null): InstalledCheck {
        val pm = context.packageManager
        val self = info.packageName == context.packageName
        val inst = installed(pm, info.packageName) ?: return InstalledCheck(InstallRelation.NOT_INSTALLED, self = self)
        val code = PackageInfoCompat.getLongVersionCode(inst)
        val base = InstalledCheck(InstallRelation.NOT_INSTALLED, inst.versionName, code, self)
        val path = apkPath ?: info.filePath.takeIf { File(it).isFile && !info.isBundle }
        val a = path?.let { signers(archive(pm, it)) }
        val b = signers(inst)
        val mismatch = a != null && b != null && a.intersect(b).isEmpty()
        val relation = when {
            mismatch -> InstallRelation.SIGNATURE_MISMATCH
            code == info.versionCode -> InstallRelation.SAME_VERSION
            code > info.versionCode -> InstallRelation.NEWER_INSTALLED
            else -> InstallRelation.UPDATE
        }
        return base.copy(relation = relation)
    }
}
