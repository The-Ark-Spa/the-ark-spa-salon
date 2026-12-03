package com.thearkspa.owner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BackupCream = Color(0xFFFBF6E9)
private val BackupGold = Color(0xFFE7C66B)
private val BackupMuted = Color(0xFFB8C9BE)
private val BackupPanel = Color(0xFF0A3023)
private const val BackupRepository = "The-Ark-Spa/the-ark-spa-salon"
private const val BackupPath = "data/site-content.json"

@Composable
internal fun BackupRestoreScreen() {
    val context = LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Connect using the saved GitHub token to check the live website and create a backup.") }
    var health by remember { mutableStateOf("NOT CHECKED") }
    var checkedAt by remember { mutableStateOf("Not checked yet") }
    var remoteSha by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<JSONObject?>(null) }
    var pendingBackupDate by remember { mutableStateOf("") }

    fun stamp(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val token = vault.read() ?: error("Save the GitHub token in Manage first.")
                    val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                    val backup = JSONObject()
                        .put("format", "the-ark-spa-owner-backup")
                        .put("schemaVersion", 1)
                        .put("createdAt", stamp())
                        .put("repository", BackupRepository)
                        .put("path", BackupPath)
                        .put("sourceSha", snapshot.sha)
                        .put("websiteContent", JSONObject(snapshot.content))
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(backup.toString(2).toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open the selected backup destination.")
                    }
                    status = "Backup saved. It contains the website content JSON only; no token or app credentials."
                } catch (e: Exception) {
                    status = e.message ?: "Backup could not be completed."
                } finally { busy = false }
            }
        }
    }

    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Could not read the selected backup file.")
                    }
                    val backup = JSONObject(raw)
                    require(backup.optString("format") == "the-ark-spa-owner-backup") { "This is not a The Ark Spa owner backup." }
                    require(backup.optInt("schemaVersion") == 1) { "Unsupported backup version." }
                    require(backup.optString("repository") == BackupRepository && backup.optString("path") == BackupPath) {
                        "Backup belongs to a different repository or file."
                    }
                    val data = backup.optJSONObject("websiteContent") ?: error("Backup does not contain website content.")
                    listOf("menu", "offers", "gallery", "brand", "hero", "bookingMode").forEach {
                        require(data.has(it)) { "Backup is missing required field: $it" }
                    }
                    pendingRestore = data
                    pendingBackupDate = backup.optString("createdAt", "Date unavailable")
                    status = "Backup validated. Review and confirm restore before any GitHub write."
                } catch (e: Exception) {
                    pendingRestore = null
                    status = e.message ?: "Backup could not be validated."
                } finally { busy = false }
            }
        }
    }

    if (pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore this website backup?") },
            text = {
                Text("Backup date: $pendingBackupDate\n\nThe app will fetch the latest live file first, preserve its current booking safety settings, then publish the restored website content to $BackupPath. This creates a new GitHub commit. No other repository file is changed.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val backupData = pendingRestore
                    pendingRestore = null
                    val token = vault.read()
                    if (backupData == null || token.isNullOrBlank()) {
                        status = "Restore cancelled: save the GitHub token and select the backup again."
                    } else {
                        busy = true
                        scope.launch {
                            try {
                                val latest = withContext(Dispatchers.IO) { repository.read(token) }
                                val restored = JSONObject(backupData.toString())
                                val current = JSONObject(latest.content)
                                listOf("bookingMode", "bookingEnabled", "websiteAppointmentsEnabled", "websiteBookingEnabled").forEach { key ->
                                    if (current.has(key)) restored.put(key, current.get(key)) else restored.remove(key)
                                }
                                val result = withContext(Dispatchers.IO) {
                                    repository.publish(token, restored.toString(2), latest.sha)
                                }
                                remoteSha = result.sha
                                health = "HEALTHY · RESTORE COMMITTED"
                                checkedAt = stamp()
                                status = "Restore committed to GitHub: " + (result.commit?.take(7) ?: "commit confirmed") + ". Protected booking settings were kept from the live website."
                            } catch (e: Exception) {
                                status = e.message ?: "Restore failed. No success was reported."
                            } finally { busy = false }
                        }
                    }
                }) { Text("Confirm restore") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancel") } }
        )
    }

    fun checkHealth() {
        val token = vault.read()
        if (token.isNullOrBlank()) { status = "Save the GitHub token in Manage first."; health = "TOKEN REQUIRED"; return }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val data = JSONObject(snapshot.content)
                require(data.optJSONArray("menu") != null && data.optJSONArray("offers") != null && data.optJSONArray("gallery") != null) {
                    "Live website content schema check failed."
                }
                remoteSha = snapshot.sha
                health = "HEALTHY"
                checkedAt = stamp()
                status = "GitHub API reachable. Live website JSON parsed and required arrays verified."
            } catch (e: Exception) {
                health = "CHECK FAILED"
                checkedAt = stamp()
                status = e.message ?: "Live health check failed."
            } finally { busy = false }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("STEP 8 · BACKUP & MONITORING", color = BackupGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Protect your website data", color = BackupCream, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("Owner-controlled backups and on-demand live checks. No extra server, database, Cloudflare or Supabase.", color = BackupMuted, fontSize = 12.sp)

        Card(colors = CardDefaults.cardColors(containerColor = BackupPanel)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("LIVE CONNECTION MONITOR", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(health, color = if (health.startsWith("HEALTHY")) Color(0xFF9FE0B4) else BackupCream, fontWeight = FontWeight.Bold)
                Text("Last check: $checkedAt", color = BackupMuted, fontSize = 11.sp)
                Text(if (remoteSha.isBlank()) "Remote content SHA: not loaded" else "Remote content SHA: " + remoteSha.take(12), color = BackupMuted, fontSize = 10.sp)
                Button(onClick = { checkHealth() }, enabled = !busy) { Text(if (busy) "Checking…" else "Check GitHub & website data") }
                Text("Checks authenticated GitHub access, reads the live JSON and validates its core data arrays. This is an on-demand check, not an always-on uptime monitor.", color = BackupMuted, fontSize = 10.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = BackupPanel)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CREATE BACKUP", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Fetches the latest live data and saves a versioned JSON backup to a location you choose on your phone (Downloads, Drive, or another document provider).", color = BackupMuted, fontSize = 11.sp)
                Button(onClick = { exportPicker.launch("the-ark-spa-backup.json") }, enabled = !busy && vault.hasToken()) {
                    Text("Create website backup")
                }
                Text("Backup includes data/site-content.json only. It excludes GitHub tokens, device keys and private app credentials.", color = BackupMuted, fontSize = 10.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = BackupPanel)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RESTORE BACKUP", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Select a previously created Ark Spa backup. The file is validated first. Restore then fetches the current GitHub version and asks for confirmation before publishing.", color = BackupMuted, fontSize = 11.sp)
                OutlinedButton(onClick = { importPicker.launch(arrayOf("application/json", "text/json", "text/plain")) }, enabled = !busy) {
                    Text("Choose backup file")
                }
                Text("Restore keeps the current live bookingMode, bookingEnabled and website appointment safety flags. SHA protection prevents overwriting a version that changed during the operation.", color = BackupMuted, fontSize = 10.sp)
            }
        }

        Surface(color = Color(0xFF092D20), shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = BackupCream, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}
