package local.files.explorer.install

import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

/** 0.5.2: the install sheet compares the APK with the installed app before offering Install. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InstalledVersionTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun fixture(name: String): ApkInfo {
        val src = listOf(File("src/test/resources/apk/$name"), File("app/src/test/resources/apk/$name")).first { it.exists() }
        return runBlocking { ApkInstaller.inspect(app, src, bundle = false) }
    }

    private fun install(pkg: String, code: Long, name: String) {
        Shadows.shadowOf(app.packageManager).installPackage(PackageInfo().apply {
            packageName = pkg
            versionName = name
            @Suppress("DEPRECATION") versionCode = code.toInt()
            longVersionCode = code
        })
    }

    @Test fun notInstalledOffersInstall() {
        val info = fixture("fixture.apk") // com.example.fixture 1.2.3 (42)
        val c = InstalledVersions.check(app, info)
        assertEquals(InstallRelation.NOT_INSTALLED, c.relation)
        assertFalse(c.blocksInstall)
    }

    @Test fun sameVersionIsReported() {
        val info = fixture("fixture.apk")
        install(info.packageName, info.versionCode, "1.2.3")
        val c = InstalledVersions.check(app, info)
        assertEquals(InstallRelation.SAME_VERSION, c.relation)
        assertTrue(c.blocksInstall)
        assertEquals("1.2.3 (42)", c.installedLabel())
    }

    @Test fun newerInstalledVersionIsReported() {
        val info = fixture("fixture.apk")
        install(info.packageName, info.versionCode + 1, "1.3.0")
        val c = InstalledVersions.check(app, info)
        assertEquals(InstallRelation.NEWER_INSTALLED, c.relation)
        assertTrue(c.blocksInstall)
        assertEquals("1.3.0 (43)", c.installedLabel())
    }

    @Test fun olderInstalledVersionOffersUpdate() {
        val info = fixture("fixture.apk")
        install(info.packageName, info.versionCode - 1, "1.2.0")
        val c = InstalledVersions.check(app, info)
        assertEquals(InstallRelation.UPDATE, c.relation)
        assertFalse(c.blocksInstall)
    }

    @Test fun fileManagerItselfIsMarkedSelf() {
        // folio-0.3.0.apk is local.files.explorer, the same package as the app (which Robolectric installs).
        val info = fixture("folio-0.3.0.apk")
        assertTrue(InstalledVersions.check(app, info.copy(packageName = app.packageName)).self)
        assertFalse(InstalledVersions.check(app, info.copy(packageName = "com.example.other")).self)
    }
}
