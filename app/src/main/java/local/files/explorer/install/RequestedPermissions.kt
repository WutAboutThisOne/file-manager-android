package local.files.explorer.install

import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import java.util.Locale

/** How a requested permission is classified, which also decides the order on the permission list. */
enum class PermissionKind {
    /** Runtime ("dangerous") permissions: Android asks the user before the app can use them. */
    DANGEROUS,
    /** Granted automatically at install (normal), or only to apps signed like the one that defined it. */
    NORMAL,
    /** Special access such as "All files access", granted from a Settings screen. */
    SPECIAL,
    /** Not known to this phone: defined by the app itself, by another app, or by a newer Android version. */
    UNKNOWN,
}

/** One permission an APK asks for, ready to show. */
data class RequestedPermission(
    val name: String,
    /** Friendly name from Android, or a readable name made from the permission's own name. */
    val label: String,
    /** Android's description, or null when it has none. */
    val description: String?,
    val kind: PermissionKind,
    /** The app or Android component that defines it, when known. */
    val definedBy: String? = null,
) {
    val dangerous: Boolean get() = kind == PermissionKind.DANGEROUS
}

object RequestedPermissions {
    // PermissionInfo.PROTECTION_FLAG_APPOP; hidden constant, stable since API 23.
    private const val FLAG_APPOP = 0x40

    /** Permissions that open a special-access Settings screen rather than a runtime prompt. */
    private val specialAccess = setOf(
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.WRITE_SETTINGS",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.PACKAGE_USAGE_STATS",
        "android.permission.MANAGE_MEDIA",
        "android.permission.SCHEDULE_EXACT_ALARM",
        "android.permission.USE_FULL_SCREEN_INTENT",
        "android.permission.ACCESS_NOTIFICATION_POLICY",
        "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
    )

    /**
     * Looks every requested permission up on this phone and returns them sorted: dangerous (runtime)
     * permissions first, then normal, special access and unknown/custom ones, alphabetically by label
     * within each group. Duplicates are dropped.
     */
    fun resolve(pm: PackageManager, names: List<String>): List<RequestedPermission> =
        sort(names.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { lookup(pm, it) })

    private fun lookup(pm: PackageManager, name: String): RequestedPermission {
        val info = try { pm.getPermissionInfo(name, 0) } catch (_: Exception) { null }
            ?: return RequestedPermission(name, fallbackLabel(name), null, PermissionKind.UNKNOWN)
        val label = runCatching { info.loadLabel(pm).toString().trim() }.getOrDefault("")
            .takeIf { it.isNotEmpty() && it != name } ?: fallbackLabel(name)
        val description = runCatching { info.loadDescription(pm)?.toString()?.trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
        return RequestedPermission(name, label, description, classify(name, protectionLevel(info)), info.packageName)
    }

    @Suppress("DEPRECATION")
    private fun protectionLevel(info: PermissionInfo): Int =
        if (Build.VERSION.SDK_INT >= 28) info.protection else info.protectionLevel

    /** Pure classification from a permission name and its [PermissionInfo] protection level. */
    fun classify(name: String, protectionLevel: Int): PermissionKind {
        val base = protectionLevel and 0xF
        return when {
            base == PermissionInfo.PROTECTION_DANGEROUS -> PermissionKind.DANGEROUS
            name in specialAccess || (protectionLevel and FLAG_APPOP) != 0 -> PermissionKind.SPECIAL
            else -> PermissionKind.NORMAL
        }
    }

    /** "com.example.MY_CUSTOM_PERM" -> "My custom perm"; keeps odd names as they are. */
    fun fallbackLabel(name: String): String {
        val tail = name.substringAfterLast('.').ifBlank { name }
        val words = tail.split('_', '-').filter { it.isNotBlank() }
        if (words.isEmpty()) return name
        return words.joinToString(" ") { it.lowercase(Locale.ROOT) }.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    fun sort(list: List<RequestedPermission>): List<RequestedPermission> =
        list.sortedWith(
            compareBy<RequestedPermission> { it.kind.ordinal }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                .thenBy { it.name },
        )

    /** Sections in display order, empty ones left out. */
    fun grouped(list: List<RequestedPermission>): List<Pair<PermissionKind, List<RequestedPermission>>> =
        PermissionKind.entries.mapNotNull { k -> sort(list).filter { it.kind == k }.takeIf { it.isNotEmpty() }?.let { k to it } }
}
