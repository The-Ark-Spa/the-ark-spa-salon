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

private data class ArkRelease(val version: String, val apkUrl: String)

@Composable
internal fun AppUpdatePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Checking GitHub Releases…") }
    var latest by remember { mutableStateOf<ArkRelease?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }

    suspend fun check() {
        busy = true
        latest = null
        apk = null
        status = "Checking for a new ARK version…"
        try {
            val found = withContext(Dispatchers.IO) {
                val c = URL(ARK_LATEST_RELEASE).openConnection() as HttpURLConnection
                c.connectTimeout = 12000
                c.readTimeout = 12000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                try {
                    if (c.responseCode !in 200..299) error("GitHub Releases check failed (HTTP ${c.responseCode}).")
                    val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                    val version = json.optString("tag_name").removePrefix("ark-v").removePrefix("v")
                    val assets = json.optJSONArray("assets") ?: error("The latest release has no APK.")
                    var link = ""
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        if (asset.optString("name").endsWith(".apk", true)) {
                            link = asset.optString("browser_download_url")
                            break
                        }
                    }
                    if (version.isBlank() || link.isBlank()) error("No versioned APK was found in the latest release.")
                    ArkRelease(version, link)
                } finally { c.disconnect() }
            }
            if (compareArkVersions(found.version, BuildConfig.VERSION_NAME) > 0) {
                latest = found
                status = "Update available: v${found.version} (installed v${BuildConfig.VERSION_NAME})."
            } else {
                status = "ARK is up to date · v${BuildConfig.VERSION_NAME}."
            }
        } catch (e: Exception) {
            status = e.message ?: "Could not check for updates."
        } finally { busy = false }
    }

    suspend fun download() {
        val update = latest ?: return
        busy = true
        status = "Downloading ARK v${update.version}…"
        try {
            val file = withContext(Dispatchers.IO) {
                val c = URL(update.apkUrl).openConnection() as HttpURLConnection
                c.connectTimeout = 15000
                c.readTimeout = 30000
                try {
                    if (c.responseCode !in 200..299) error("APK download failed (HTTP ${c.responseCode}).")
                    val dir = File(context.cacheDir, "app-updates").apply { mkdirs() }
                    val target = File(dir, "ark-update.apk")
                    c.inputStream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
                    if (target.length() < 1024) error("Downloaded APK is incomplete.")
                    target
                } finally { c.disconnect() }
            }
            apk = file
            status = "Download complete. Ready to install v${update.version}."
        } catch (e: Exception) {
            status = e.message ?: "APK download failed."
        } finally { busy = false }
    }

    fun install() {
        val file = apk ?: return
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
        } catch (e: Exception) {
            status = e.message ?: "Could not open Android installer."
        }
    }

    LaunchedEffect(Unit) { check() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Installed version · v${BuildConfig.VERSION_NAME}", fontSize = 11.sp)
        Text(status, fontSize = 11.sp)
        OutlinedButton(onClick = { scope.launch { check() } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (busy) "Please wait…" else "Check for updates")
        }
        if (latest != null && apk == null) {
            Button(onClick = { scope.launch { download() } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Download update · v${latest!!.version}")
            }
        }
        if (apk != null) {
            Button(onClick = { install() }, modifier = Modifier.fillMaxWidth()) { Text("Install update") }
        }
    }
}

private fun compareArkVersions(left: String, right: String): Int {
    val a = left.split(".").map { it.toIntOrNull() ?: 0 }
    val b = right.split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val diff = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
        if (diff != 0) return diff
    }
    return 0
}
