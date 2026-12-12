package com.example.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

data class AppUpdateInfo(
    val packageId: String = BuildConfig.APPLICATION_ID,
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String,
    val signingCertSha256: String? = null,
    val mandatory: Boolean = false,
    val publishedAt: String = "",
    val sizeBytes: Long = 0L
)

data class ParsedApkArchive(
    val packageName: String,
    val versionCode: Long,
    val signingCertSha256Set: Set<String>
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data class Checking(val isManual: Boolean) : AppUpdateState
    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Long,
        val checkedAtMillis: Long
    ) : AppUpdateState

    data class Available(
        val release: AppUpdateInfo,
        val currentVersionName: String,
        val currentVersionCode: Long,
        val checkedAtMillis: Long
    ) : AppUpdateState

    data class Downloading(
        val release: AppUpdateInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState

    data class Verifying(val release: AppUpdateInfo) : AppUpdateState

    data class ReadyToInstall(
        val release: AppUpdateInfo,
        val apkFile: File,
        val needsUnknownSourcesPermission: Boolean
    ) : AppUpdateState

    data class Error(
        val message: String,
        val release: AppUpdateInfo? = null,
        val isManual: Boolean = true
    ) : AppUpdateState
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppUpdateInfo) : UpdateCheckResult
    data object AlreadyUpToDate : UpdateCheckResult
    data object NoReleasePublishedYet : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

fun interface ApkArchiveInspector {
    fun inspect(context: Context, apkFile: File): ParsedApkArchive?
}

object DefaultApkArchiveInspector : ApkArchiveInspector {
    override fun inspect(context: Context, apkFile: File): ParsedApkArchive? {
        return AppUpdateSecurity.readPackageArchiveInfo(context, apkFile)?.let { info ->
            ParsedApkArchive(
                packageName = info.packageName.orEmpty(),
                versionCode = PackageInfoCompat.getLongVersionCode(info),
                signingCertSha256Set = AppUpdateSecurity.extractSigningCertSha256Set(info)
            )
        }
    }
}

object AppUpdateSecurity {
    const val GITHUB_OWNER = "mjdaldynalmlahy2-create"
    const val GITHUB_REPO = "-11"
    const val RELEASE_API =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASE_ASSET_PREFIX =
        "/$GITHUB_OWNER/$GITHUB_REPO/releases/download/"

    private val EXACT_TRUSTED_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "raw.githubusercontent.com"
    )

    private val HEX_64_REGEX = Regex("^[0-9a-f]{64}$")

    fun isTrustedGitHubUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.userInfo.isNullOrBlank()) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (host.isBlank()) return false
        if (host in EXACT_TRUSTED_HOSTS) return true
        return host.endsWith(".githubusercontent.com") && host.length > ".githubusercontent.com".length
    }

    fun isReleaseAssetUrl(value: String, expectedName: String): Boolean = runCatching {
        val uri = URI(value.trim())
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.userInfo.isNullOrBlank() &&
            uri.host?.equals("github.com", ignoreCase = true) == true &&
            (uri.path ?: "").startsWith(RELEASE_ASSET_PREFIX) &&
            (uri.path ?: "").substringAfterLast('/') == expectedName
    }.getOrDefault(false)

    fun normalizeSha256(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .replace(":", "")
            .replace(" ", "")
            .replace("-", "")
            .lowercase()
    }

    fun isValidSha256Hex(normalized: String): Boolean = HEX_64_REGEX.matches(normalized)

    fun isUpdateNewer(remoteVersionCode: Long, currentVersionCode: Long): Boolean =
        remoteVersionCode > currentVersionCode

    fun parseReleaseMetadataJson(
        jsonText: String,
        expectedPackageId: String = BuildConfig.APPLICATION_ID
    ): AppUpdateInfo {
        val obj = runCatching { JSONObject(jsonText) }.getOrElse {
            throw IllegalArgumentException("ملف بيانات التحديث غير صالح.")
        }
        val packageId = obj.optString("packageId", expectedPackageId).trim()
            .ifBlank { expectedPackageId }
        if (packageId != expectedPackageId) {
            throw IllegalArgumentException("معرّف الحزمة في التحديث ($packageId) لا يطابق التطبيق.")
        }
        val versionCode = obj.optLong("versionCode", -1L)
        if (versionCode <= 0L) {
            throw IllegalArgumentException("رقم الإصدار (versionCode) غير صالح في ملف التحديث.")
        }
        val versionName = obj.optString("versionName", "").trim()
        if (versionName.isBlank()) {
            throw IllegalArgumentException("اسم الإصدار (versionName) غير موجود في ملف التحديث.")
        }
        val apkUrl = obj.optString("apkUrl", "").trim()
        if (!isReleaseAssetUrl(apkUrl, "app-release.apk")) {
            throw IllegalArgumentException("رابط تنزيل APK غير موثوق أو لا يطابق مستودع التطبيق.")
        }
        val sha256 = normalizeSha256(obj.optString("sha256", ""))
        if (!isValidSha256Hex(sha256)) {
            throw IllegalArgumentException("بصمة التحقق SHA-256 مفقودة أو غير صالحة.")
        }
        val signingCertRaw = obj.optString("signingCertSha256", "").trim()
        val normalizedCert = normalizeSha256(signingCertRaw).takeIf { it.isNotEmpty() }
        if (normalizedCert != null && !isValidSha256Hex(normalizedCert)) {
            throw IllegalArgumentException("بصمة شهادة التوقيع في ملف التحديث غير صالحة.")
        }
        val releaseNotes = obj.optString("releaseNotes", "").trim()
            .take(1200)
            .ifBlank { "يتضمن هذا الإصدار تحسينات عامة وإصلاحات للأداء والاستقرار." }

        return AppUpdateInfo(
            packageId = packageId,
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            sha256 = sha256,
            releaseNotes = releaseNotes,
            signingCertSha256 = normalizedCert,
            mandatory = obj.optBoolean("mandatory", false),
            publishedAt = obj.optString("publishedAt", "").trim(),
            sizeBytes = obj.optLong("sizeBytes", 0L).coerceAtLeast(0L)
        )
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computeSha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    fun getInstalledSigningCertSha256Set(context: Context): Set<String> {
        val pm = context.packageManager
        val pkgName = context.packageName
        val info: PackageInfo = runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    pm.getPackageInfo(
                        pkgName,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                    )
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                    pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                }
                else -> {
                    pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                }
            }
        }.getOrNull() ?: return emptySet()
        return extractSigningCertSha256Set(info)
    }

    @Suppress("DEPRECATION")
    fun readPackageArchiveInfo(context: Context, apkFile: File): PackageInfo? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull()
        info?.applicationInfo?.apply {
            sourceDir = apkFile.absolutePath
            publicSourceDir = apkFile.absolutePath
        }
        return info
    }

    @Suppress("DEPRECATION")
    fun extractSigningCertSha256Set(packageInfo: PackageInfo): Set<String> {
        val digests = linkedSetOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo
            val certs = signingInfo?.apkContentsSigners ?: signingInfo?.signingCertificateHistory
            certs?.forEach { sig ->
                digests += computeSha256Hex(sig.toByteArray())
            }
        }
        if (digests.isEmpty()) {
            packageInfo.signatures?.forEach { sig ->
                digests += computeSha256Hex(sig.toByteArray())
            }
        }
        return digests
    }

    fun isPathStrictlyInsideDir(file: File, dir: File): Boolean {
        val canonicalDir = runCatching { dir.canonicalFile }.getOrNull() ?: return false
        val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: return false
        val dirPath = canonicalDir.path.trimEnd(File.separatorChar) + File.separatorChar
        return canonicalFile.path.startsWith(dirPath)
    }

    fun verifyDownloadedApkIntegrity(
        context: Context,
        apkFile: File,
        updatesDir: File,
        expectedRelease: AppUpdateInfo,
        currentVersionCode: Long,
        installedCertDigests: Set<String> = getInstalledSigningCertSha256Set(context),
        archiveInspector: ApkArchiveInspector = DefaultApkArchiveInspector
    ): Result<Unit> {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return Result.failure(IllegalStateException("ملف التحديث غير موجود أو فارغ."))
        }
        if (!isPathStrictlyInsideDir(apkFile, updatesDir)) {
            return Result.failure(SecurityException("مسار ملف التحديث غير آمن."))
        }
        val actualSha = computeSha256Hex(apkFile)
        if (!actualSha.equals(expectedRelease.sha256, ignoreCase = true)) {
            return Result.failure(
                SecurityException("فشل التحقق من سلامة الملف (SHA-256 غير مطابق). تم إلغاء التثبيت حمايةً لبياناتك.")
            )
        }

        val archive = archiveInspector.inspect(context, apkFile)
            ?: return Result.failure(IllegalStateException("تعذر قراءة حزمة APK المنزّلة أو أن الملف تالف."))

        if (archive.packageName != context.packageName) {
            return Result.failure(
                SecurityException("اسم الحزمة في التحديث (${archive.packageName}) لا يطابق التطبيق المثبت.")
            )
        }
        if (archive.versionCode != expectedRelease.versionCode) {
            return Result.failure(
                SecurityException("رقم الإصدار داخل ملف APK (${archive.versionCode}) لا يطابق الإصدار المعلن (${expectedRelease.versionCode}).")
            )
        }
        if (!isUpdateNewer(archive.versionCode, currentVersionCode)) {
            return Result.failure(
                IllegalStateException("إصدار الملف (${archive.versionCode}) ليس أحدث من الإصدار الحالي ($currentVersionCode).")
            )
        }

        if (archive.signingCertSha256Set.isEmpty()) {
            return Result.failure(
                SecurityException("ملف APK لا يحتوي على شهادة توقيع صالحة.")
            )
        }

        val expectedCert = expectedRelease.signingCertSha256?.let(::normalizeSha256)
        if (!expectedCert.isNullOrBlank() && expectedCert !in archive.signingCertSha256Set) {
            return Result.failure(
                SecurityException("توقيع ملف APK لا يطابق بصمة التوقيع المنشورة في الإصدار.")
            )
        }

        if (installedCertDigests.isNotEmpty() && archive.signingCertSha256Set.none { it in installedCertDigests }) {
            return Result.failure(
                SecurityException(
                    "مفتاح توقيع التحديث لا يطابق النسخة المثبتة على الجهاز. للحفاظ على بياناتك، لا يمكن تثبيت نسخة بتوقيع مختلف."
                )
            )
        }

        return Result.success(Unit)
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun buildManageUnknownSourcesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}

/**
 * Unified auto-updater wired to `.github/workflows/release-android.yml`.
 * Reads `releases/latest`, locates `update.json`, downloads `app-release.apk`,
 * verifies GitHub HTTPS redirects, SHA-256, packageName, versionCode, and
 * installed APK signing certificate before handing off to Android's installer.
 */
class AppUpdateManager(
    private val context: Context,
    private val releaseApiUrl: String = AppUpdateSecurity.RELEASE_API,
    private val currentVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    private val expectedPackageId: String = BuildConfig.APPLICATION_ID,
    private val archiveInspector: ApkArchiveInspector = DefaultApkArchiveInspector
) {
    companion object {
        private const val UPDATES_DIR_NAME = "app_updates"
        private const val MAX_REDIRECT_HOPS = 5
        private const val MAX_METADATA_BYTES = 512L * 1024L
        private const val MAX_APK_BYTES = 200L * 1024L * 1024L
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 30_000
    }

    fun updatesDir(): File {
        val dir = File(context.cacheDir, UPDATES_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun cleanupStaleDownloads(keepFile: File? = null) {
        val dir = updatesDir()
        val keepCanonical = runCatching { keepFile?.canonicalPath }.getOrNull()
        dir.listFiles()?.forEach { child ->
            val path = runCatching { child.canonicalPath }.getOrNull()
            if (path != keepCanonical) {
                runCatching { child.delete() }
            }
        }
    }

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            if (!AppUpdateSecurity.isTrustedGitHubUrl(releaseApiUrl)) {
                return@withContext UpdateCheckResult.Failed("رابط التحقق من التحديثات غير موثوق.")
            }
            val releaseConn = openTrustedConnection(
                initialUrl = releaseApiUrl,
                acceptHeader = "application/vnd.github+json"
            )
            val releaseJsonText = try {
                val code = releaseConn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.NoReleasePublishedYet
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Failed("تعذر الوصول لخادم التحديثات (HTTP $code).")
                }
                readBoundedText(releaseConn, MAX_METADATA_BYTES)
            } finally {
                releaseConn.disconnect()
            }

            val releaseObj = JSONObject(releaseJsonText)
            if (releaseObj.optBoolean("draft") || releaseObj.optBoolean("prerelease")) {
                return@withContext UpdateCheckResult.AlreadyUpToDate
            }
            val assets = releaseObj.optJSONArray("assets")
                ?: return@withContext UpdateCheckResult.NoReleasePublishedYet
            val manifestAsset = (0 until assets.length())
                .asSequence()
                .mapNotNull { assets.optJSONObject(it) }
                .firstOrNull { it.optString("name") == "update.json" }
                ?: return@withContext UpdateCheckResult.NoReleasePublishedYet
            val manifestUrl = manifestAsset.optString("browser_download_url").trim()
            if (!AppUpdateSecurity.isReleaseAssetUrl(manifestUrl, "update.json")) {
                return@withContext UpdateCheckResult.Failed("رابط بيانات التحديث (update.json) غير موثوق.")
            }

            val manifestConn = openTrustedConnection(
                initialUrl = manifestUrl,
                acceptHeader = "application/json"
            )
            val manifestBody = try {
                val code = manifestConn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.NoReleasePublishedYet
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Failed("تعذر تنزيل بيانات التحديث (HTTP $code).")
                }
                readBoundedText(manifestConn, MAX_METADATA_BYTES)
            } finally {
                manifestConn.disconnect()
            }

            val release = AppUpdateSecurity.parseReleaseMetadataJson(
                jsonText = manifestBody,
                expectedPackageId = expectedPackageId
            )
            val installedVersion = runCatching {
                val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                PackageInfoCompat.getLongVersionCode(pkgInfo)
            }.getOrDefault(currentVersionCode)
            val effectiveInstalledVersion = maxOf(currentVersionCode, installedVersion)

            if (AppUpdateSecurity.isUpdateNewer(release.versionCode, effectiveInstalledVersion)) {
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                UpdateCheckResult.AlreadyUpToDate
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            UpdateCheckResult.Failed(e.localizedMessage ?: "تعذر التحقق من التحديثات حالياً.")
        }
    }

    suspend fun downloadAndVerifyUpdate(
        release: AppUpdateInfo,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: () -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = updatesDir()
        val safeVersionTag = release.versionCode.toString()
        val targetApk = File(dir, "update-$safeVersionTag.apk")
        val tempFile = File(dir, "update-$safeVersionTag.apk.part")
        if (!AppUpdateSecurity.isPathStrictlyInsideDir(targetApk, dir) ||
            !AppUpdateSecurity.isPathStrictlyInsideDir(tempFile, dir)
        ) {
            return@withContext Result.failure(SecurityException("مسار حفظ التحديث غير صالح."))
        }

        if (targetApk.exists()) {
            onVerifying()
            val reuseCheck = AppUpdateSecurity.verifyDownloadedApkIntegrity(
                context = context,
                apkFile = targetApk,
                updatesDir = dir,
                expectedRelease = release,
                currentVersionCode = currentVersionCode,
                archiveInspector = archiveInspector
            )
            if (reuseCheck.isSuccess) {
                cleanupStaleDownloads(keepFile = targetApk)
                return@withContext Result.success(targetApk)
            } else {
                runCatching { targetApk.delete() }
            }
        }

        cleanupStaleDownloads()
        var conn: HttpsURLConnection? = null
        try {
            if (!AppUpdateSecurity.isReleaseAssetUrl(release.apkUrl, "app-release.apk")) {
                return@withContext Result.failure(SecurityException("رابط تنزيل APK غير موثوق."))
            }
            conn = openTrustedConnection(
                initialUrl = release.apkUrl,
                acceptHeader = "application/octet-stream"
            )
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IOException("فشل تنزيل التحديث (HTTP $code)."))
            }
            val contentLength = conn.contentLengthLong.takeIf { it > 0L }
                ?: release.sizeBytes.takeIf { it > 0L }
                ?: -1L
            if (contentLength > MAX_APK_BYTES) {
                return@withContext Result.failure(SecurityException("حجم ملف التحديث يتجاوز الحد الآمن."))
            }

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    var lastReportedPct = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw SecurityException("تجاوز حجم التنزيل الحد الأقصى المسموح به.")
                        }
                        output.write(buffer, 0, read)
                        val pct = if (contentLength > 0L) {
                            ((downloaded * 100L) / contentLength).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        if (pct != lastReportedPct || read > 0) {
                            lastReportedPct = pct
                            onProgress(pct, downloaded, contentLength)
                        }
                    }
                    output.flush()
                }
            }

            if (targetApk.exists()) {
                targetApk.delete()
            }
            if (!tempFile.renameTo(targetApk)) {
                tempFile.copyTo(targetApk, overwrite = true)
                tempFile.delete()
            }

            onVerifying()
            val verifyResult = AppUpdateSecurity.verifyDownloadedApkIntegrity(
                context = context,
                apkFile = targetApk,
                updatesDir = dir,
                expectedRelease = release,
                currentVersionCode = currentVersionCode,
                archiveInspector = archiveInspector
            )
            if (verifyResult.isFailure) {
                runCatching { targetApk.delete() }
                return@withContext Result.failure(
                    verifyResult.exceptionOrNull() ?: SecurityException("فشل التحقق من سلامة التحديث.")
                )
            }

            cleanupStaleDownloads(keepFile = targetApk)
            Result.success(targetApk)
        } catch (ce: CancellationException) {
            runCatching { tempFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun openTrustedConnection(
        initialUrl: String,
        acceptHeader: String
    ): HttpsURLConnection {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECT_HOPS) {
            if (!AppUpdateSecurity.isTrustedGitHubUrl(currentUrl)) {
                throw SecurityException("تم حظر توجيه غير موثوق أثناء الاتصال بخادم التحديثات.")
            }
            val url = URL(currentUrl)
            val conn = (url.openConnection() as? HttpsURLConnection)
                ?: throw SecurityException("الاتصال الآمن عبر HTTPS مطلوب للتحديث.")
            conn.apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "FamilyExpenses-Android/${BuildConfig.VERSION_NAME}")
            }
            val status = conn.responseCode
            if (status in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location").orEmpty().trim()
                conn.disconnect()
                if (location.isBlank()) {
                    throw IOException("إعادة توجيه بدون عنوان وجهة.")
                }
                val resolved = URL(url, location).toString()
                if (!AppUpdateSecurity.isTrustedGitHubUrl(resolved)) {
                    throw SecurityException("تم رفض إعادة التوجيه إلى مضيف غير موثوق: $resolved")
                }
                currentUrl = resolved
            } else {
                return conn
            }
        }
        throw IOException("تجاوز الحد الأقصى لإعادة التوجيه أثناء تحميل التحديث.")
    }

    private fun readBoundedText(conn: HttpsURLConnection, maxBytes: Long): String {
        val declared = conn.contentLengthLong
        if (declared > maxBytes) {
            throw SecurityException("ملف بيانات التحديث أكبر من الحد المسموح.")
        }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0L
        conn.inputStream.use { input ->
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw SecurityException("تجاوز حجم استجابة التحديث الحد المسموح.")
                }
                out.write(buf, 0, read)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
