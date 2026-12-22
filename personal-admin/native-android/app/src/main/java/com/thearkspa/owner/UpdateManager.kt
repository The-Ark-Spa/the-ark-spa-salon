package com.thearkspa.owner

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal data class ArkUpdate(val versionCode: Int, val versionName: String, val apkUrl: String, val sha256: String)

internal object UpdateManager {
    private const val RELEASE_API = "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-salon/releases/latest"

    suspend fun checkAvailable(): ArkUpdate? = withContext(Dispatchers.IO) {
        val release = JSONObject(readUrl(RELEASE_API))
        val assets = release.optJSONArray("assets") ?: return@withContext null
        var manifestUrl = ""
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name") == "update.json") manifestUrl = asset.optString("browser_download_url")
        }
        if (manifestUrl.isBlank()) return@withContext null
        val manifest = JSONObject(readUrl(manifestUrl))
        val versionCode = manifest.optInt("versionCode")
        if (versionCode <= BuildConfig.VERSION_CODE) return@withContext null
        val apkUrl = manifest.optString("apkUrl")
        val sha = manifest.optString("sha256").lowercase()
        if (apkUrl.isBlank() || !sha.matches(Regex("^[a-f0-9]{64}$"))) throw IOException("The latest app update manifest is incomplete.")
        ArkUpdate(versionCode, manifest.optString("versionName"), apkUrl, sha)
    }

    suspend fun downloadAndInstall(context: Context, update: ArkUpdate): String = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(folder, "ark-owner-update.apk")
        URL(update.apkUrl).openConnection().apply {
            connectTimeout = 20_000
            readTimeout = 60_000
        }.getInputStream().use { input -> apk.outputStream().use { output -> input.copyTo(output) } }
        val actual = MessageDigest.getInstance("SHA-256").digest(apk.readBytes()).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        if (!actual.equals(update.sha256, ignoreCase = true)) {
            apk.delete()
            throw IOException("Downloaded update checksum does not match. Installation was stopped.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            withContext(Dispatchers.Main) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return@withContext "Allow app installs for The Ark Spa, then return and tap Update again."
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        withContext(Dispatchers.Main) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        "Update package opened. Confirm installation in Android's installer."
    }

    private fun readUrl(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "The-Ark-Spa-Owner-App")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IOException("GitHub update check failed (HTTP $status).")
            return text
        } finally { connection.disconnect() }
    }
}
