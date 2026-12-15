package local.files.explorer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import local.files.explorer.install.ApkInfo
import local.files.explorer.install.InstallStatus
import local.files.explorer.ui.install.ApkInstallContent
import local.files.explorer.ui.install.ExternalInstallActions
import local.files.explorer.ui.install.ExternalInstallContent
import local.files.explorer.ui.install.ExternalInstallUi
import local.files.explorer.ui.theme.FileManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.5.2: after "App installed" the sheet offers "Open" when the app has a launcher screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h816dp-xhdpi")
class ApkOpenButtonUiTest {
    @get:Rule val compose = createComposeRule()

    private val info = ApkInfo(
        fileName = "fixture.apk", filePath = "/tmp/fixture.apk", label = "Fixture", packageName = "com.example.fixture",
        versionName = "1.2.3", versionCode = 42, minSdk = 26, targetSdk = 34, sizeBytes = 1024,
    )

    @Test fun openAppearsAfterInstallAndLaunchesTheApp() {
        var status by mutableStateOf<InstallStatus>(InstallStatus.Idle)
        var opened = 0
        compose.setContent {
            FileManagerTheme {
                ApkInstallContent(
                    info, loading = false, error = null, status = status, canInstallUnknown = true, rootAvailable = false,
                    onInstall = {}, onInstallRoot = {}, onOpenUnknownSources = {}, onDismiss = {},
                    canOpen = status is InstallStatus.Success, onOpen = { opened++ },
                )
            }
        }
        compose.onNodeWithTag("apkOpenInstalled").assertDoesNotExist() // before installing
        status = InstallStatus.Success("App installed")
        compose.waitForIdle()
        compose.onNodeWithText("App installed").assertIsDisplayed()
        compose.onNodeWithTag("apkOpenInstalled").assertIsDisplayed().performClick()
        assertEquals(1, opened)
    }

    @Test fun openIsHiddenWhenTheInstalledAppHasNoLauncherScreen() {
        compose.setContent {
            FileManagerTheme {
                ApkInstallContent(
                    info, loading = false, error = null, status = InstallStatus.Success("App installed"), canInstallUnknown = true,
                    rootAvailable = false, onInstall = {}, onInstallRoot = {}, onOpenUnknownSources = {}, onDismiss = {},
                    canOpen = false,
                )
            }
        }
        compose.onNodeWithText("App installed").assertIsDisplayed()
        compose.onNodeWithTag("apkOpenInstalled").assertDoesNotExist()
    }

    @Test fun openWithSheetFromAnotherAppAlsoOffersOpen() {
        var opened = 0
        val actions = object : ExternalInstallActions { override fun openInstalled() { opened++ } }
        compose.setContent {
            FileManagerTheme {
                ExternalInstallContent(
                    ExternalInstallUi(
                        fileName = "fixture.apk", info = info, loading = false, status = InstallStatus.Success("App installed"),
                        canInstallUnknown = true, canOpen = true,
                    ),
                    actions,
                )
            }
        }
        compose.onNodeWithTag("apkOpenInstalled").assertIsDisplayed().performClick()
        assertEquals(1, opened)
    }
}
