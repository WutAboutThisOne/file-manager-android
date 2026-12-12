package local.files.explorer.install

import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import org.robolectric.Shadows

/**
 * Robolectric's PackageManager doesn't know the platform's permission definitions, so tests register a few,
 * the way a real phone's framework provides them (label, description, protection level).
 */
object PlatformPermissionsFixture {
    fun install(pm: PackageManager) {
        fun add(name: String, label: String, description: String?, level: Int) {
            Shadows.shadowOf(pm).addPermissionInfo(
                PermissionInfo().apply {
                    this.name = name
                    packageName = "android"
                    protectionLevel = level
                    nonLocalizedLabel = label
                    nonLocalizedDescription = description
                },
            )
        }
        add("android.permission.CAMERA", "take pictures and videos", "Allows the app to take pictures and videos with the camera.", PermissionInfo.PROTECTION_DANGEROUS)
        add("android.permission.VIBRATE", "control vibration", null, PermissionInfo.PROTECTION_NORMAL)
        add("android.permission.POST_NOTIFICATIONS", "show notifications", "Allows the app to show notifications.", PermissionInfo.PROTECTION_DANGEROUS)
        add("android.permission.MANAGE_EXTERNAL_STORAGE", "All files access", null, PermissionInfo.PROTECTION_SIGNATURE or 0x4)
    }
}
