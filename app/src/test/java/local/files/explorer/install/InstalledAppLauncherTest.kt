package local.files.explorer.install

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** 0.5.2: the install sheet's "Open" button finds (and starts) the installed app's launcher screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InstalledAppLauncherTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val pm get() = app.packageManager

    private fun installLaunchable(pkg: String) {
        val shadow = Shadows.shadowOf(pm)
        shadow.installPackage(PackageInfo().apply {
            packageName = pkg
            applicationInfo = ApplicationInfo().apply { packageName = pkg; enabled = true }
        })
        val component = ComponentName(pkg, "$pkg.MainActivity")
        shadow.addOrUpdateActivity(ActivityInfo().apply {
            packageName = pkg; name = component.className; applicationInfo = ApplicationInfo().apply { packageName = pkg; enabled = true }
            exported = true
        })
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        shadow.addResolveInfoForIntent(launch, ResolveInfo().apply {
            activityInfo = ActivityInfo().apply { packageName = pkg; name = component.className; exported = true; applicationInfo = ApplicationInfo().apply { packageName = pkg } }
        })
    }

    @Test fun launchIntentPointsAtTheLauncherAndAsksForANewTask() {
        installLaunchable("com.example.fixture")
        val i = InstalledAppLauncher.launchIntent(pm, "com.example.fixture")
        assertNotNull(i)
        assertEquals("com.example.fixture", i!!.component?.packageName)
        assertEquals(Intent.ACTION_MAIN, i.action)
        assertTrue(i.categories?.contains(Intent.CATEGORY_LAUNCHER) == true)
        assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun noLauncherScreenMeansNoOpenButton() {
        assertNull(InstalledAppLauncher.launchIntent(pm, "com.example.notinstalled"))
        assertTrue(!InstalledAppLauncher.open(app, "com.example.notinstalled"))
    }

    @Test fun openStartsTheInstalledApp() {
        installLaunchable("com.example.fixture")
        assertTrue(InstalledAppLauncher.open(app, "com.example.fixture"))
        val started = Shadows.shadowOf(app).nextStartedActivity
        assertEquals("com.example.fixture", started.component?.packageName)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun manifestDeclaresTheLauncherQueriesEntryAndNoBroadPackagePermission() {
        val manifest = listOf("src/main/AndroidManifest.xml", "app/src/main/AndroidManifest.xml").map { java.io.File(it) }.first { it.exists() }.readText()
        assertTrue(manifest.contains("<queries>"))
        assertTrue(manifest.contains("android.intent.category.LAUNCHER"))
        assertTrue(Regex("""QUERY_ALL_PACKAGES"\s+tools:node="remove"""").containsMatchIn(manifest))
        assertTrue(Regex("""android.permission.INTERNET"\s+tools:node="remove"""").containsMatchIn(manifest))
    }
}
