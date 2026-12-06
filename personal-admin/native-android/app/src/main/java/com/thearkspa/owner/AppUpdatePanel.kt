package com.thearkspa.owner

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val ARK_LATEST_RELEASE =
    "https://api.github.com/repos/The-Ark-Spa/the-ark-spa-salon/releases/latest"

internal object ArkAppUpdateState {
    var latestVersion by mutableStateOf<String?>(null)
        private set
    var status by mutableStateOf("Update check not run yet.")
        private set
    var checking by mutableStateOf(false)
        private set
    var downloading by mutableStateOf(false)
        private set
    var downloadedApk by mutableStateOf<File?>(null)
        private set
    private var latestApkUrl: String? = null
    private var lastCheckAt: Long = 0L

    suspend fun check(force: Boolean = false) {
        if (checking || (!force && System.currentTimeMillis() - lastCheckAt < 5 * 60 * 1000L)) return
        checking = true
        try {
            val release = withContext(Dispatchers.IO) {
                val connection = URL(ARK_LATEST_RELEASE).openConnection() as HttpURLConnection
                connection.connectTimeout = 12000
                connection.readTimeout = 12000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                try {
                    if (connection.responseCode !in 200..299) {
                        error("GitHub update check failed (HTTP ${connection.responseCode}).")
                    }
                    val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val version = json.optString("tag_name")
                        .removePrefix("ark-v").removePrefix("v").trim()
                    val assets = json.optJSONArray("assets") ?: error("Latest release has no APK asset.")
                    var apkUrl = ""
                    for (index in 0 until assets.length()) {
                        val asset = assets.optJSONObject(index) ?: continue
                        if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url")
                            break
                        }
                    }
                    if (version.isBlank() || apkUrl.isBlank()) error("Latest release does not contain a versioned APK.")
                    version to apkUrl
                } finally {
                    connection.disconnect()
                }
            }
            latestApkUrl = release.second
            lastCheckAt = System.currentTimeMillis()
            if (compareArkVersions(release.first, BuildConfig.VERSION_NAME) > 0) {
                latestVersion = release.first
                status = "Update available · v${release.first} (installed v${BuildConfig.VERSION_NAME})."
            } else {
                latestVersion = null
                downloadedApk = null
                status = "ARK is up to date · v${BuildConfig.VERSION_NAME}."
            }
        } catch (error: Exception) {
            status = error.message ?: "Could not check GitHub Releases."
        } finally {
            checking = false
        }
    }

    suspend fun download(context: android.content.Context) {
        val url = latestApkUrl ?: return
        downloading = true
        status = "Downloading ARK v${latestVersion.orEmpty()}…"
        try {
            val file = withContext(Dispatchers.IO) {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 45000
                try {
                    if (connection.responseCode !in 200..299) error("APK download failed (HTTP ${connection.responseCode}).")
                    val directory = File(context.cacheDir, "app-updates").apply { mkdirs() }
                    val target = File(directory, "ark-owner-update.apk")
                    connection.inputStream.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (target.length() < 1024) error("Downloaded APK is incomplete.")
                    target
                } finally {
                    connection.disconnect()
                }
            }
            downloadedApk = file
            status = "Download complete. Ready to install v${latestVersion.orEmpty()}."
        } catch (error: Exception) {
            status = error.message ?: "APK download failed."
        } finally {
            downloading = false
        }
    }

    fun install(context: android.content.Context) {
        val file = downloadedApk ?: return
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            status = "Allow installs for ARK, return here, then tap Install update."
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (error: Exception) {
            status = error.message ?: "Could not open Android installer."
        }
    }
}

@Composable
internal fun AppUpdatePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = ArkAppUpdateState.latestVersion
    val downloaded = ArkAppUpdateState.downloadedApk
    val busy = ArkAppUpdateState.checking || ArkAppUpdateState.downloading

    LaunchedEffect(Unit) { ArkAppUpdateState.check() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Installed version · v${BuildConfig.VERSION_NAME}", fontSize = 11.sp)
        Text(ArkAppUpdateState.status, fontSize = 11.sp)
        OutlinedButton(
            onClick = { scope.launch { ArkAppUpdateState.check(force = true) } },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (ArkAppUpdateState.checking) "Checking…" else "Check for updates")
        }
        if (version != null && downloaded == null) {
            Button(
                onClick = { scope.launch { ArkAppUpdateState.download(context) } },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (ArkAppUpdateState.downloading) "Downloading…" else "Download update · v$version")
            }
        }
        if (downloaded != null) {
            Button(onClick = { ArkAppUpdateState.install(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Install update")
            }
        }
    }
}

private fun compareArkVersions(left: String, right: String): Int {
    val a = left.split(".").map { it.toIntOrNull() ?: 0 }
    val b = right.split(".").map { it.toIntOrNull() ?: 0 }
    for (index in 0 until maxOf(a.size, b.size)) {
        val difference = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
        if (difference != 0) return difference
    }
    return 0
}
