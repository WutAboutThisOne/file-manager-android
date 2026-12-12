package local.files.explorer.install

import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RequestedPermissionsTest {
    private val pm: PackageManager = ApplicationProvider.getApplicationContext<android.app.Application>().packageManager

    @org.junit.Before fun platformPermissions() = PlatformPermissionsFixture.install(pm)

    private fun p(name: String, label: String, kind: PermissionKind) = RequestedPermission(name, label, null, kind)

    @Test fun dangerousComeFirstThenNormalSpecialUnknown() {
        val sorted = RequestedPermissions.sort(
            listOf(
                p("com.example.ZED", "Zed", PermissionKind.UNKNOWN),
                p("android.permission.VIBRATE", "control vibration", PermissionKind.NORMAL),
                p("android.permission.MANAGE_EXTERNAL_STORAGE", "All files access", PermissionKind.SPECIAL),
                p("android.permission.READ_CONTACTS", "read your contacts", PermissionKind.DANGEROUS),
                p("android.permission.INTERNET", "full network access", PermissionKind.NORMAL),
                p("android.permission.CAMERA", "take pictures", PermissionKind.DANGEROUS),
            ),
        )
        assertEquals(
            listOf("read your contacts", "take pictures", "control vibration", "full network access", "All files access", "Zed"),
            sorted.map { it.label },
        )
    }

    @Test fun groupsKeepOrderAndDropEmptyOnes() {
        val groups = RequestedPermissions.grouped(
            listOf(
                p("com.example.A", "A", PermissionKind.UNKNOWN),
                p("android.permission.CAMERA", "Camera", PermissionKind.DANGEROUS),
            ),
        )
        assertEquals(listOf(PermissionKind.DANGEROUS, PermissionKind.UNKNOWN), groups.map { it.first })
    }

    @Test fun classificationFromProtectionLevel() {
        assertEquals(PermissionKind.DANGEROUS, RequestedPermissions.classify("android.permission.CAMERA", PermissionInfo.PROTECTION_DANGEROUS))
        // Dangerous with extra flags still counts as dangerous.
        assertEquals(PermissionKind.DANGEROUS, RequestedPermissions.classify("android.permission.X", PermissionInfo.PROTECTION_DANGEROUS or 0x10))
        assertEquals(PermissionKind.NORMAL, RequestedPermissions.classify("android.permission.INTERNET", PermissionInfo.PROTECTION_NORMAL))
        assertEquals(PermissionKind.NORMAL, RequestedPermissions.classify("android.permission.X", PermissionInfo.PROTECTION_SIGNATURE))
        assertEquals(PermissionKind.SPECIAL, RequestedPermissions.classify("android.permission.MANAGE_EXTERNAL_STORAGE", PermissionInfo.PROTECTION_SIGNATURE))
        assertEquals(PermissionKind.SPECIAL, RequestedPermissions.classify("com.example.APPOP", PermissionInfo.PROTECTION_SIGNATURE or 0x40))
    }

    @Test fun fallbackLabelsAreReadable() {
        assertEquals("My custom perm", RequestedPermissions.fallbackLabel("com.example.MY_CUSTOM_PERM"))
        assertEquals("Camera", RequestedPermissions.fallbackLabel("android.permission.CAMERA"))
        assertEquals("Weird", RequestedPermissions.fallbackLabel("Weird"))
        assertEquals("A..", RequestedPermissions.fallbackLabel("a.."))
    }

    @Test fun resolvesKnownPermissionsFromThePhone() {
        val list = RequestedPermissions.resolve(
            pm,
            listOf(
                "android.permission.VIBRATE",
                "android.permission.CAMERA",
                "android.permission.CAMERA", // duplicate dropped
                "com.example.NOT_A_REAL_PERMISSION",
                " ",
            ),
        )
        assertEquals(3, list.size)
        val camera = list.first()
        assertEquals("android.permission.CAMERA", camera.name)
        assertTrue("camera: $camera", camera.dangerous)
        assertFalse(camera.label == camera.name || camera.label.isBlank())
        assertEquals(PermissionKind.NORMAL, list[1].kind)
        assertEquals("android.permission.VIBRATE", list[1].name)
        val custom = list[2]
        assertEquals(PermissionKind.UNKNOWN, custom.kind)
        assertEquals("Not a real permission", custom.label)
        assertNull(custom.description)
    }

    @Test fun inspectKeepsTheRequestedPermissionNames() = kotlinx.coroutines.runBlocking {
        val src = listOf(File("src/test/resources/apk/folio-0.3.0.apk"), File("app/src/test/resources/apk/folio-0.3.0.apk")).first { it.exists() }
        val info = ApkInstaller.inspect(ApplicationProvider.getApplicationContext(), src, bundle = false)
        assertEquals(info.permissionCount, info.permissions.size)
        assertTrue(info.permissions.contains("android.permission.MANAGE_EXTERNAL_STORAGE"))
        assertTrue(info.permissions.contains("android.permission.POST_NOTIFICATIONS"))
        val resolved = RequestedPermissions.resolve(pm, info.permissions)
        assertEquals(info.permissions.size, resolved.size)
        assertTrue(resolved.any { it.kind == PermissionKind.UNKNOWN && it.name.endsWith("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION") })
    }
}
