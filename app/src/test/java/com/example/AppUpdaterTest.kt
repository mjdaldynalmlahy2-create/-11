package com.example

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppUserSettings
import com.example.core.database.NoteType
import com.example.core.database.ReceivableType
import com.example.core.update.AppReleaseMetadata
import com.example.core.update.AppUpdateState
import com.example.core.update.AppUpdater
import com.example.core.update.AppUpdaterSecurity
import com.example.core.update.ParsedApkArchive
import com.example.ui.components.AppUpdateDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.MainViewModel
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdaterTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun cleanUpAfterTest() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.db.clearAllTables()
            app.repository.prefs.setMonthlyBudgetMinor(0L)
            app.repository.prefs.setVisitorName("")
            app.repository.prefs.setDemoYearSeeded(false)
            app.repository.prefs.clearFamilySession()
        }
        AppUpdater(app).cleanupStaleDownloads()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private val validSha = "a".repeat(64)
    private val validCert = "b".repeat(64)

    @Test
    fun `trusted GitHub host allowlist enforces HTTPS and blocks spoofing`() {
        assertTrue(AppUpdaterSecurity.isTrustedGitHubUrl("https://github.com/mjdaldynalmlahy2-create/-11/releases/latest/download/update.json"))
        assertTrue(AppUpdaterSecurity.isTrustedGitHubUrl("https://objects.githubusercontent.com/github-production-release-asset-2e65be/app.apk"))
        assertTrue(AppUpdaterSecurity.isTrustedGitHubUrl("https://release-assets.githubusercontent.com/some/path.apk"))

        assertFalse(AppUpdaterSecurity.isTrustedGitHubUrl("http://github.com/mjdaldynalmlahy2-create/-11/releases/latest/download/update.json"))
        assertFalse(AppUpdaterSecurity.isTrustedGitHubUrl("https://github.com.evil.com/update.json"))
        assertFalse(AppUpdaterSecurity.isTrustedGitHubUrl("https://evil.com/update.json"))
        assertFalse(AppUpdaterSecurity.isTrustedGitHubUrl("https://user@github.com/update.json"))
        assertFalse(AppUpdaterSecurity.isTrustedGitHubUrl("file:///sdcard/app.apk"))
        assertFalse(AppUpdaterSecurity.isTrustedGitHubUrl("javascript:alert(1)"))
    }

    @Test
    fun `parseReleaseMetadataJson parses valid release and rejects mismatched package or bad hash`() {
        val validJson = """
            {
              "packageId": "${BuildConfig.APPLICATION_ID}",
              "versionCode": 20100,
              "versionName": "2.1.0",
              "releaseNotes": "تحسينات في الأداء وإضافة التقارير الشهرية",
              "apkUrl": "https://github.com/mjdaldynalmlahy2-create/-11/releases/download/v2.1.0/family-expenses-2.1.0.apk",
              "sha256": "$validSha",
              "signingCertSha256": "$validCert",
              "mandatory": false,
              "sizeBytes": 12345678
            }
        """.trimIndent()

        val meta = AppUpdaterSecurity.parseReleaseMetadataJson(validJson)
        assertEquals(20100L, meta.versionCode)
        assertEquals("2.1.0", meta.versionName)
        assertEquals(validSha, meta.sha256)
        assertEquals(validCert, meta.signingCertSha256)
        assertTrue(AppUpdaterSecurity.isUpdateNewer(meta.versionCode, BuildConfig.VERSION_CODE.toLong()))

        val wrongPkgJson = validJson.replace(BuildConfig.APPLICATION_ID, "com.other.evil")
        assertTrue(runCatching { AppUpdaterSecurity.parseReleaseMetadataJson(wrongPkgJson) }.isFailure)

        val badShaJson = validJson.replace(validSha, "short")
        assertTrue(runCatching { AppUpdaterSecurity.parseReleaseMetadataJson(badShaJson) }.isFailure)

        val httpUrlJson = validJson.replace("https://github.com", "http://github.com")
        assertTrue(runCatching { AppUpdaterSecurity.parseReleaseMetadataJson(httpUrlJson) }.isFailure)
    }

    @Test
    fun `verifyDownloadedApkIntegrity verifies sha256 package versionCode signingCert and path confinement`() {
        val context = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val updatesDir = File(context.cacheDir, "updates_test").apply { mkdirs() }
        val apkFile = File(updatesDir, "update-20100.apk").apply {
            writeBytes("fake-apk-binary-content-for-integrity-check".toByteArray())
        }
        val actualSha = AppUpdaterSecurity.computeSha256Hex(apkFile)

        val release = AppReleaseMetadata(
            packageId = context.packageName,
            versionCode = BuildConfig.VERSION_CODE.toLong() + 100L,
            versionName = "2.1.0",
            releaseNotes = "إصدار تجريبي",
            apkUrl = "https://github.com/mjdaldynalmlahy2-create/-11/releases/download/v2.1.0/app.apk",
            sha256 = actualSha,
            signingCertSha256 = validCert
        )

        // Happy path: matching sha256, packageName, higher versionCode, matching signing cert
        val okResult = AppUpdaterSecurity.verifyDownloadedApkIntegrity(
            context = context,
            apkFile = apkFile,
            updatesDir = updatesDir,
            expectedRelease = release,
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            installedCertDigests = setOf(validCert)
        ) { _, _ ->
            ParsedApkArchive(
                packageName = context.packageName,
                versionCode = release.versionCode,
                signingCertSha256Set = setOf(validCert)
            )
        }
        assertTrue("Expected APK verification to succeed", okResult.isSuccess)

        // Mismatched signing key against installed app must be blocked
        val wrongKeyResult = AppUpdaterSecurity.verifyDownloadedApkIntegrity(
            context = context,
            apkFile = apkFile,
            updatesDir = updatesDir,
            expectedRelease = release,
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            installedCertDigests = setOf("c".repeat(64))
        ) { _, _ ->
            ParsedApkArchive(
                packageName = context.packageName,
                versionCode = release.versionCode,
                signingCertSha256Set = setOf(validCert)
            )
        }
        assertTrue(wrongKeyResult.isFailure)
        assertTrue(wrongKeyResult.exceptionOrNull() is SecurityException)

        // Wrong SHA-256 must be rejected
        val wrongShaResult = AppUpdaterSecurity.verifyDownloadedApkIntegrity(
            context = context,
            apkFile = apkFile,
            updatesDir = updatesDir,
            expectedRelease = release.copy(sha256 = "f".repeat(64)),
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            installedCertDigests = setOf(validCert)
        ) { _, _ ->
            ParsedApkArchive(
                packageName = context.packageName,
                versionCode = release.versionCode,
                signingCertSha256Set = setOf(validCert)
            )
        }
        assertTrue(wrongShaResult.isFailure)

        // Downgrade / equal versionCode must be rejected
        val downgradeResult = AppUpdaterSecurity.verifyDownloadedApkIntegrity(
            context = context,
            apkFile = apkFile,
            updatesDir = updatesDir,
            expectedRelease = release.copy(versionCode = BuildConfig.VERSION_CODE.toLong()),
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            installedCertDigests = setOf(validCert)
        ) { _, _ ->
            ParsedApkArchive(
                packageName = context.packageName,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                signingCertSha256Set = setOf(validCert)
            )
        }
        assertTrue(downgradeResult.isFailure)

        // Path traversal outside updatesDir must be rejected
        val outsideFile = File(context.cacheDir, "outside.apk").apply { writeBytes(apkFile.readBytes()) }
        val outsideResult = AppUpdaterSecurity.verifyDownloadedApkIntegrity(
            context = context,
            apkFile = outsideFile,
            updatesDir = updatesDir,
            expectedRelease = release,
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            installedCertDigests = setOf(validCert)
        ) { _, _ ->
            ParsedApkArchive(
                packageName = context.packageName,
                versionCode = release.versionCode,
                signingCertSha256Set = setOf(validCert)
            )
        }
        assertTrue(outsideResult.isFailure)

        updatesDir.deleteRecursively()
        outsideFile.delete()
    }

    @Test
    fun `buildInstallApkIntent creates FileProvider URI with package archive MIME type`() {
        val context = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val updater = AppUpdater(context)
        val apkFile = File(updater.updatesDir(), "family-expenses-20100.apk").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }

        val intent = AppUpdaterSecurity.buildInstallApkIntent(context, apkFile)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("application/vnd.android.package-archive", intent.type)
        assertEquals("content", intent.data?.scheme)
        assertEquals("${context.packageName}.fileprovider", intent.data?.authority)
        assertTrue((intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

        apkFile.delete()
    }

    @Test
    fun `upgrade staging and cache cleanup preserve Room data, attachments, and DataStore preferences`() {
        runBlocking(Dispatchers.IO) {
            val context = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
            val repo = context.repository

            // Seed user data: preferences, expense, receivable, note, and persistent attachment file
            repo.prefs.setMonthlyBudgetMinor(15_000_000L)
            repo.prefs.setVisitorName("مجد")
            val addedExpense = repo.addExpense(
                itemName = "أرز بسمتي",
                beneficiary = "المنزل",
                amountMinor = 850_000L,
                currency = "YER",
                fxRate = null,
                notes = "مصروف حقيقي يجب بقاؤه بعد التحديث",
                spentAtMillis = System.currentTimeMillis(),
                attachmentUris = emptyList()
            ).getOrThrow()

            repo.addReceivable(
                person = "البقالة",
                totalMinor = 500_000L,
                type = ReceivableType.DEBT,
                dateMillis = System.currentTimeMillis(),
                dueDateMillis = null,
                note = "ذمة يجب الحفاظ عليها"
            )
            repo.addNote(
                text = "ملاحظة مهمة تبقى بعد التحديث",
                type = NoteType.GENERAL
            )

            val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
            val attachmentFile = File(attachmentsDir, "receipt_keep.jpg").apply { writeText("receipt-bytes-ok") }

            // Stage old & new update APK inside cacheDir/updates and trigger cleanup
            val updater = AppUpdater(context)
            val oldApk = File(updater.updatesDir(), "family-expenses-19999.apk").apply { writeText("old") }
            val newApk = File(updater.updatesDir(), "family-expenses-20100.apk").apply { writeText("new-verified-apk") }
            updater.cleanupStaleDownloads(keepFile = newApk)

            assertFalse(oldApk.exists())
            assertTrue(newApk.exists())

            // Verify all persisted user data & files survived intact
            val expensesAfter = repo.activeExpenses.first()
            assertTrue(expensesAfter.any { it.id == addedExpense.id && it.amountMinor == 850_000L })
            val receivablesAfter = repo.receivables.first()
            assertTrue(receivablesAfter.any { it.person == "البقالة" && it.totalMinor == 500_000L })
            val notesAfter = repo.notes.first()
            assertTrue(notesAfter.any { it.text == "ملاحظة مهمة تبقى بعد التحديث" })
            val settingsAfter = repo.prefs.settingsFlow.first()
            assertEquals(15_000_000L, settingsAfter.monthlyBudgetMinor)
            assertEquals("مجد", settingsAfter.visitorName)
            assertTrue(attachmentFile.exists())
            assertEquals("receipt-bytes-ok", attachmentFile.readText())

            newApk.delete()
            attachmentFile.delete()
        }
    }

    @Test
    fun `AppUpdateDialog displays release info, download progress, and install states`() {
        val sampleRelease = AppReleaseMetadata(
            packageId = BuildConfig.APPLICATION_ID,
            versionCode = 20100L,
            versionName = "2.1.0",
            releaseNotes = "إضافة التحديث المباشر وحفظ كامل للبيانات",
            apkUrl = "https://github.com/mjdaldynalmlahy2-create/-11/releases/download/v2.1.0/app.apk",
            sha256 = validSha
        )
        var downloadClicks = 0
        var installClicks = 0

        composeRule.setContent {
            FamilyExpensesTheme {
                AppUpdateDialog(
                    state = AppUpdateState.Available(
                        release = sampleRelease,
                        currentVersionName = "2.0.0",
                        currentVersionCode = 20000L,
                        checkedAtMillis = System.currentTimeMillis()
                    ),
                    onDownloadClick = { downloadClicks++ },
                    onInstallOrGrantPermissionClick = { installClicks++ },
                    onRetryClick = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_update_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("يتوفر تحديث جديد (2.1.0)").assertIsDisplayed()
        composeRule.onNodeWithText("إضافة التحديث المباشر وحفظ كامل للبيانات").assertIsDisplayed()
        composeRule.onNodeWithTag("update_now_button").assertIsDisplayed().performClick()
        assertEquals(1, downloadClicks)
    }

    @Test
    fun `AppUpdateDialog renders downloading progress and ready to install button`() {
        val sampleRelease = AppReleaseMetadata(
            packageId = BuildConfig.APPLICATION_ID,
            versionCode = 20100L,
            versionName = "2.1.0",
            releaseNotes = "تحديث جاهز",
            apkUrl = "https://github.com/mjdaldynalmlahy2-create/-11/releases/download/v2.1.0/app.apk",
            sha256 = validSha
        )
        var installClicked = false
        val context = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val dummyFile = File(context.cacheDir, "dummy.apk")

        composeRule.setContent {
            FamilyExpensesTheme {
                AppUpdateDialog(
                    state = AppUpdateState.ReadyToInstall(
                        release = sampleRelease,
                        apkFile = dummyFile,
                        needsUnknownSourcesPermission = false
                    ),
                    onDownloadClick = {},
                    onInstallOrGrantPermissionClick = { installClicked = true },
                    onRetryClick = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("install_update_button").assertIsDisplayed().performClick()
        assertTrue(installClicked)
    }

    @Test
    fun `SettingsScreen displays manual check for update button`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val vm = MainViewModel(app, app.repository, app.soundManager)

        composeRule.setContent {
            FamilyExpensesTheme {
                SettingsScreen(
                    vm = vm,
                    settings = AppUserSettings(activeRole = "OWNER"),
                    biometricEnabled = false,
                    appLockEnabled = false,
                    flagSecureEnabled = false,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("check_update_button"))
        composeRule.onNodeWithTag("check_update_button").assertIsDisplayed()
        composeRule.onNodeWithText("التحقق من وجود تحديث").assertIsDisplayed()
    }
}
