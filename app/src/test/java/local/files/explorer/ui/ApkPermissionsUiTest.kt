package local.files.explorer.ui

import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import local.files.explorer.install.ApkInfo
import local.files.explorer.install.ApkInstaller
import local.files.explorer.install.InstallStatus
import local.files.explorer.ui.install.ApkInstallContent
import local.files.explorer.ui.install.ExternalInstallActions
import local.files.explorer.ui.install.ExternalInstallContent
import local.files.explorer.ui.install.ExternalInstallUi
import local.files.explorer.ui.theme.FileManagerTheme
import local.files.explorer.install.PlatformPermissionsFixture
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The permission count on the installer is a link that opens the list of requested permissions. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h816dp-xhdpi")
class ApkPermissionsUiTest {
    @get:Rule val compose = createComposeRule()
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun platformPermissions() = PlatformPermissionsFixture.install(app.packageManager)

    private fun fixtureInfo(name: String): ApkInfo {
        val src = listOf(File("src/test/resources/apk/$name"), File("app/src/test/resources/apk/$name")).first { it.exists() }
        return runBlocking { ApkInstaller.inspect(app, src, bundle = false) }
    }

    private fun sheet(info: ApkInfo) {
        compose.setContent {
            FileManagerTheme {
                ApkInstallContent(
                    info, loading = false, error = null, status = InstallStatus.Idle, canInstallUnknown = true, rootAvailable = false,
                    onInstall = {}, onInstallRoot = {}, onOpenUnknownSources = {}, onDismiss = {},
                )
            }
        }
    }

    @Test fun tappingThePermissionCountOpensTheListAndBackReturns() {
        val info = fixtureInfo("folio-0.3.0.apk")
        sheet(info)
        compose.onNodeWithText("${info.permissionCount} requested").assertIsDisplayed()
        compose.onNodeWithTag("apkPermissionsScreen").assertDoesNotExist()

        compose.onNodeWithTag("apkPermissionsLink").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("apkPermissionsScreen").assertIsDisplayed()
        // The list is resolved on a background thread, so wait for it instead of asserting straight away.
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Dangerous permissions (1)").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Dangerous permissions (1)").assertIsDisplayed() // POST_NOTIFICATIONS is a runtime permission
        compose.onNodeWithText("Special access", substring = true).assertIsDisplayed()
        compose.onNodeWithText("android.permission.MANAGE_EXTERNAL_STORAGE").assertExists()
        compose.onNodeWithText("Unknown or custom permissions", substring = true).assertExists()

        compose.onNodeWithTag("apkPermissionsBack").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("apkPermissionsScreen").assertDoesNotExist()
        compose.onNodeWithTag("apkPermissionsLink").assertIsDisplayed()
    }

    @Test fun dangerousPermissionsAreListedAndFlagged() {
        val info = fixtureInfo("fixture.apk")
        sheet(info)
        compose.onNodeWithTag("apkPermissionsLink").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Dangerous permissions (1)").assertIsDisplayed()
        compose.onNodeWithText("Dangerous").assertIsDisplayed()
        compose.onNodeWithText("android.permission.CAMERA").assertIsDisplayed()
        val camera = app.packageManager.getPermissionInfo("android.permission.CAMERA", PackageManager.GET_META_DATA)
        compose.onNodeWithText(camera.loadLabel(app.packageManager).toString()).assertExists()
    }

    @Test fun noPermissionsMeansNoLink() {
        val info = fixtureInfo("fixture.apk").copy(permissionCount = 0, permissions = emptyList())
        sheet(info)
        compose.onNodeWithText("0 requested").assertIsDisplayed()
        compose.onNodeWithTag("apkPermissionsLink").assertDoesNotExist()
    }

    @Test fun externalInstallerSheetAlsoLinksToTheList() {
        val info = fixtureInfo("fixture.apk")
        compose.setContent {
            FileManagerTheme {
                ExternalInstallContent(
                    ExternalInstallUi(fileName = info.fileName, info = info, loading = false, canInstallUnknown = true),
                    object : ExternalInstallActions {},
                )
            }
        }
        compose.onNodeWithTag("apkPermissionsLink").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("apkPermissionsScreen").assertIsDisplayed()
        compose.onNodeWithText("android.permission.CAMERA").assertIsDisplayed()
    }
}
