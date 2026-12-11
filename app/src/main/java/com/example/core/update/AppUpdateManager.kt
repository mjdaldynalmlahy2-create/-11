package com.example.core.update

import android.content.Context
import android.os.Build
import android.content.pm.PackageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String
)

/**
 * Reads the latest public GitHub Release and downloads only an APK published by this repository.
 * Android's Package Installer remains responsible for confirming the package signature and install.
 */
object AppUpdateManager {
    private const val RELEASE_API =
        "https://api.github.com/repos/mjdaldynalmlahy2-create/-11/releases/latest"
    private const val RELEASE_ASSET_PREFIX =
        "/mjdaldynalmlahy2-create/-11/releases/download/"
    private const val MAX_METADATA_BYTES = 1024 * 1024
    private const val MAX_APK_BYTES = 200L * 1024L * 1024L

    suspend fun checkForUpdate(context: Context): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val release = JSONObject(
            readHttpsText(RELEASE_API, allowedHost = "api.github.com", maxBytes = MAX_METADATA_BYTES)
        )
        if (release.optBoolean("draft") || release.optBoolean("prerelease")) return@withContext null

        val assets = release.optJSONArray("assets") ?: return@withContext null
        val manifestAsset = (0 until assets.length())
            .asSequence()
            .mapNotNull { assets.optJSONObject(it) }
            .firstOrNull { it.optString("name") == "update.json" }
            ?: return@withContext null

        val manifestUrl = manifestAsset.optString("browser_download_url")
        require(isReleaseAssetUrl(manifestUrl, "update.json")) {
            "رابط بيانات التحديث غير موثوق"
        }

        val manifest = JSONObject(
            readHttpsText(manifestUrl, allowedHost = "github.com", maxBytes = MAX_METADATA_BYTES)
        )
        val versionCode = manifest.optLong("versionCode", 0L)
        val versionName = manifest.optString("versionName").trim()
        val apkUrl = manifest.optString("apkUrl").trim()
        val sha256 = manifest.optString("sha256").trim().lowercase()
        require(versionCode > 0L && versionName.isNotBlank()) { "بيانات الإصدار غير مكتملة" }
        require(isReleaseAssetUrl(apkUrl, "app-release.apk")) { "رابط APK غير موثوق" }
        require(sha256.matches(Regex("[0-9a-f]{64}"))) { "بصمة APK غير صالحة" }

        val installed = context.packageManager.getPackageInfo(context.packageName, 0)
        val installedVersionCode = installed.appVersionCode()
        if (versionCode <= installedVersionCode) return@withContext null

        AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            sha256 = sha256,
            releaseNotes = manifest.optString("releaseNotes").trim().take(1200)
        )
    }

    suspend fun downloadUpdate(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        require(isReleaseAssetUrl(update.apkUrl, "app-release.apk")) {
            "رابط ملف التحديث غير صالح"
        }

        val updateDirectory = File(context.cacheDir, "app_updates").apply {
            check(exists() || mkdirs()) { "تعذر إنشاء مجلد التحديث" }
        }
        val temporaryFile = File(updateDirectory, "update-${update.versionCode}.apk.part")
        val apkFile = File(updateDirectory, "update-${update.versionCode}.apk")
        temporaryFile.delete()

        val connection = (URL(update.apkUrl).openConnection() as HttpsURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "FamilyExpenses-Android")
            setRequestProperty("Accept", "application/octet-stream")
        }

        try {
            val responseCode = connection.responseCode
            check(responseCode == HttpURLConnection.HTTP_OK) {
                "تعذر تنزيل التحديث (HTTP $responseCode)"
            }
            val contentLength = connection.contentLengthLong
            require(contentLength <= MAX_APK_BYTES) { "حجم ملف التحديث أكبر من الحد المسموح" }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L
            var lastProgress = -1
            connection.inputStream.use { input ->
                FileOutputStream(temporaryFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        downloadedBytes += count
                        require(downloadedBytes <= MAX_APK_BYTES) {
                            "حجم ملف التحديث تجاوز الحد المسموح"
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)

                        if (contentLength > 0L) {
                            val percent = ((downloadedBytes * 100L) / contentLength)
                                .toInt().coerceIn(0, 100)
                            if (percent != lastProgress) {
                                lastProgress = percent
                                onProgress(percent)
                            }
                        }
                    }
                    output.fd.sync()
                }
            }

            val actualSha256 = digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
            require(actualSha256.equals(update.sha256, ignoreCase = true)) {
                "فشل التحقق من سلامة ملف التحديث"
            }

            val packageInfo = context.packageManager.getPackageArchiveInfo(
                temporaryFile.absolutePath,
                0
            ) ?: error("ملف APK غير صالح")
            require(packageInfo.packageName == context.packageName) {
                "ملف التحديث لا يخص هذا التطبيق"
            }
            require(packageInfo.appVersionCode() == update.versionCode) {
                "رقم إصدار ملف APK لا يطابق بيانات التحديث"
            }

            apkFile.delete()
            check(temporaryFile.renameTo(apkFile)) { "تعذر حفظ ملف التحديث" }
            onProgress(100)
            apkFile
        } catch (error: Exception) {
            temporaryFile.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun PackageInfo.appVersionCode(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong()

    private fun isReleaseAssetUrl(value: String, expectedName: String): Boolean = runCatching {
        val url = URL(value)
        url.protocol.equals("https", ignoreCase = true) &&
            url.host.equals("github.com", ignoreCase = true) &&
            url.path.startsWith(RELEASE_ASSET_PREFIX) &&
            url.path.substringAfterLast('/') == expectedName
    }.getOrDefault(false)

    private fun readHttpsText(value: String, allowedHost: String, maxBytes: Int): String {
        val url = URL(value)
        require(url.protocol.equals("https", ignoreCase = true) &&
            url.host.equals(allowedHost, ignoreCase = true)) {
            "مصدر بيانات التحديث غير مسموح"
        }

        val connection = (url.openConnection() as HttpsURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "FamilyExpenses-Android")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            val responseCode = connection.responseCode
            check(responseCode == HttpURLConnection.HTTP_OK) {
                "تعذر فحص التحديث (HTTP $responseCode)"
            }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= maxBytes) { "بيانات التحديث أكبر من الحد المسموح" }
                    output.write(buffer, 0, count)
                }
            }
            return output.toString(Charsets.UTF_8.name())
        } finally {
            connection.disconnect()
        }
    }
}
