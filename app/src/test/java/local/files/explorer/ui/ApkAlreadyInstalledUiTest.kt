package local.files.explorer.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import local.files.explorer.install.ApkInfo
import local.files.explorer.install.InstallRelation
import local.files.explorer.install.InstallStatus
import local.files.explorer.install.InstalledCheck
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

/** 0.5.2: already-installed versions are explained instead of offering an install that goes nowhere. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h816dp-xhdpi")
class ApkAlreadyInstalledUiTest {
    @get:Rule val compose = createComposeRule()

    private val info = ApkInfo(
        fileName = "file-manager-0.5.2.apk", filePath = "/tmp/fm.apk", label = "File Manager", packageName = "local.files.explorer",
        versionName = "0.5.2", versionCode = 13, minSdk = 26, targetSdk = 36, sizeBytes = 1024,
    )

    private fun sheet(check: InstalledCheck?, canOpen: Boolean = true, status: InstallStatus = InstallStatus.Idle, onOpen: () -> Unit = {}) {
        compose.setContent {
            FileManagerTheme {
                ApkInstallContent(
                    info, loading = false, error = null, status = status, canInstallUnknown = true, rootAvailable = false,
                    onInstall = {}, onInstallRoot = {}, onOpenUnknownSources = {}, onDismiss = {},
                    onOpen = onOpen, installed = check, canOpenInstalled = canOpen,
                )
            }
        }
    }

    @Test fun sameVersionShowsMessageAndOpenInsteadOfInstall() {
        var opened = 0
        sheet(InstalledCheck(InstallRelation.SAME_VERSION, "0.5.2", 13, self = true), onOpen = { opened++ })
        compose.onNodeWithText("This version is already installed").assertIsDisplayed()
        compose.onNodeWithText("Installed: 0.5.2 (13)").assertIsDisplayed()
        compose.onNodeWithText("Install").assertDoesNotExist()
        compose.onNodeWithText("Close").assertIsDisplayed()
        compose.onNodeWithTag("apkOpenInstalled").assertIsDisplayed().performClick()
        assertEquals(1, opened)
    }

    @Test fun newerInstalledVersionIsNamed() {
        sheet(InstalledCheck(InstallRelation.NEWER_INSTALLED, "0.6.0", 15))
        compose.onNodeWithText("A newer version (0.6.0 (15)) is already installed").assertIsDisplayed()
        compose.onNodeWithText("Install").assertDoesNotExist()
        compose.onNodeWithTag("apkOpenInstalled").assertIsDisplayed()
    }

    @Test fun openIsHiddenWhenTheInstalledAppHasNoLauncherScreen() {
        sheet(InstalledCheck(InstallRelation.SAME_VERSION, "0.5.2", 13), canOpen = false)
        compose.onNodeWithText("This version is already installed").assertIsDisplayed()
        compose.onNodeWithTag("apkOpenInstalled").assertDoesNotExist()
        compose.onNodeWithText("Close").assertIsDisplayed()
    }

    @Test fun olderInstalledVersionShowsUpdateFrom() {
        sheet(InstalledCheck(InstallRelation.UPDATE, "0.5.1", 12))
        compose.onNodeWithText("Update from 0.5.1 (12)").assertIsDisplayed()
        compose.onNodeWithText("Update").assertIsDisplayed()
        compose.onNodeWithTag("apkSelfUpdateNote").assertDoesNotExist()
    }

    @Test fun selfUpdateWarnsThatFileManagerWillRestart() {
        sheet(InstalledCheck(InstallRelation.UPDATE, "0.5.1", 12, self = true))
        compose.onNodeWithTag("apkSelfUpdateNote").assertIsDisplayed()
        compose.onNodeWithText("Update").assertIsDisplayed()
    }

    @Test fun notInstalledStillShowsInstall() {
        sheet(InstalledCheck(InstallRelation.NOT_INSTALLED))
        compose.onNodeWithText("Install").assertIsDisplayed()
        compose.onNodeWithTag("apkAlreadyInstalled").assertDoesNotExist()
    }

    @Test fun cancelledInstallKeepsTheSheetWithAMessage() {
        sheet(InstalledCheck(InstallRelation.NOT_INSTALLED), status = InstallStatus.Failure("Install was cancelled"))
        compose.onNodeWithText("Install was cancelled").assertIsDisplayed()
        compose.onNodeWithText("Install").assertIsDisplayed()
    }

    @Test fun externalSheetAlsoReportsAnAlreadyInstalledVersion() {
        var opened = 0
        compose.setContent {
            FileManagerTheme {
                ExternalInstallContent(
                    ExternalInstallUi(
                        fileName = info.fileName, info = info, loading = false, canInstallUnknown = true,
                        installed = InstalledCheck(InstallRelation.SAME_VERSION, "0.5.2", 13, self = true), canOpenInstalled = true,
                    ),
                    object : ExternalInstallActions { override fun openInstalled() { opened++ } },
                )
            }
        }
        compose.onNodeWithText("Opened from another app", substring = true).assertIsDisplayed()
        compose.onNodeWithText("This version is already installed").assertIsDisplayed()
        compose.onNodeWithText("Install").assertDoesNotExist()
        compose.onNodeWithTag("apkOpenInstalled").performClick()
        assertEquals(1, opened)
    }
}
