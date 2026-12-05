package com.thearkspa.owner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.Instant

private val BackupDeep = Color(0xFF073F2D)
private val BackupCream = Color(0xFFE7DDCA)
private val BackupGold = Color(0xFFE7C66B)
private val BackupMuted = Color(0xFF65716B)
private val BackupPanel = Color(0xFFD9CEBC)
private const val BackupPath = "data/site-content.json"
private const val MaxBackupBytes = 2 * 1024 * 1024

@Composable
internal fun BackupRestoreScreen() {
    val context = LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val inboxRepository = remember { GitHubAppointmentsRepository() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Connect using the saved GitHub token to check the live website and create a backup.") }
    var health by remember { mutableStateOf("NOT CHECKED") }
    var checkedAt by remember { mutableStateOf("Not checked yet") }
    var remoteSha by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<JSONObject?>(null) }
    var pendingPrivateRestore by remember { mutableStateOf<JSONObject?>(null) }
    var pendingBackupDate by remember { mutableStateOf("") }
    var tokenDraft by remember { mutableStateOf("") }
    var hasToken by remember { mutableStateOf(vault.hasToken()) }

    fun stamp(): String = Instant.now().toString()

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val token = vault.read() ?: error("Save the GitHub token in Settings first.")
                    val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                    val privateSnapshot = withContext(Dispatchers.IO) { inboxRepository.read(token) }
                    val backup = WebsiteSafetyRules.createBackupDocument(
                        JSONObject(snapshot.content),
                        stamp(),
                        snapshot.sha,
                        JSONObject(privateSnapshot.content),
                        privateSnapshot.sha
                    )
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(backup.toString(2).toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open the selected backup destination.")
                    }
                    status = "Full backup saved. It contains public website content and the private appointment inbox; no token or app credentials."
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
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= MaxBackupBytes) { "Backup file is too large (maximum 2 MB)." }
                                output.write(buffer, 0, count)
                            }
                            String(output.toByteArray(), Charsets.UTF_8)
                        } ?: error("Could not read the selected backup file.")
                    }
                    val backup = JSONObject(raw)
                    val data = WebsiteSafetyRules.parseBackupDocument(backup)
                    val privateData = WebsiteSafetyRules.parsePrivateAppointmentsBackup(backup)
                    pendingRestore = data
                    pendingPrivateRestore = privateData
                    pendingBackupDate = backup.optString("createdAt")
                    status = if (privateData != null) {
                        "Website and private inbox backup validated. Review both restore targets before any GitHub write."
                    } else {
                        "Legacy website-only backup validated. Private inbox will remain unchanged."
                    }
                } catch (e: Exception) {
                    pendingRestore = null
                    pendingPrivateRestore = null
                    status = e.message ?: "Backup could not be validated."
                } finally { busy = false }
            }
        }
    }

    if (pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null; pendingPrivateRestore = null },
            title = { Text("Restore this website backup?") },
            text = {
                Text(
                    "Backup date: $pendingBackupDate\n\nThe app will fetch the latest live files, preserve current booking safety settings, then restore website content to $BackupPath" +
                        (if (pendingPrivateRestore != null) " and the private appointment inbox to data/appointments.json in the private owner-data repository." else ". The private inbox will remain unchanged.") +
                        "\n\nEach repository restore creates its own GitHub commit; the two commits cannot be atomic."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val backupData = pendingRestore
                    val privateBackupData = pendingPrivateRestore
                    pendingRestore = null
                    pendingPrivateRestore = null
                    val token = vault.read()
                    if (backupData == null || token.isNullOrBlank()) {
                        status = "Restore cancelled: save the GitHub token and select the backup again."
                    } else {
                        busy = true
                        scope.launch {
                            var privateCommitted = false
                            try {
                                val latest = withContext(Dispatchers.IO) { repository.read(token) }
                                val current = JSONObject(latest.content)
                                val restored = WebsiteSafetyRules.prepareRestore(backupData, current)
                                if (privateBackupData != null) {
                                    val latestPrivate = withContext(Dispatchers.IO) { inboxRepository.read(token) }
                                    withContext(Dispatchers.IO) {
                                        inboxRepository.publish(token, privateBackupData.toString(2), latestPrivate.sha)
                                    }
                                    privateCommitted = true
                                }
                                val result = withContext(Dispatchers.IO) {
                                    repository.publish(token, restored.toString(2), latest.sha)
                                }
                                remoteSha = result.sha
                                health = "HEALTHY · RESTORE COMMITTED"
                                checkedAt = stamp()
                                status = if (privateBackupData != null) {
                                    "Website and private appointment inbox restored in separate GitHub commits. Current live booking safety settings were preserved."
                                } else {
                                    "Website restored. This legacy backup contained no private inbox; current private appointments were left unchanged."
                                }
                            } catch (e: Exception) {
                                status = if (privateCommitted) {
                                    "Private inbox restore committed, but website restore failed: " + (e.message ?: "Unknown error")
                                } else {
                                    e.message ?: "Restore failed. No success was reported."
                                }
                            } finally { busy = false }
                        }
                    }
                }) { Text("Confirm restore") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null; pendingPrivateRestore = null }) { Text("Cancel") } }
        )
    }

    fun checkHealth() {
        val token = vault.read()
        if (token.isNullOrBlank()) { status = "Save the GitHub token in Manage first."; health = "TOKEN REQUIRED"; return }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val privateSnapshot = withContext(Dispatchers.IO) { inboxRepository.read(token) }
                val data = JSONObject(snapshot.content)
                WebsiteSafetyRules.validateWebsiteContent(data)
                WebsiteSafetyRules.parsePrivateAppointmentsBackup(
                    JSONObject().put("privateAppointments", JSONObject(privateSnapshot.content))
                )
                remoteSha = snapshot.sha
                health = "HEALTHY"
                checkedAt = stamp()
                status = "Both public website content and private appointment inbox are reachable and valid."
            } catch (e: Exception) {
                health = "CHECK FAILED"
                checkedAt = stamp()
                status = e.message ?: "Live health check failed."
            } finally { busy = false }
        }
    }

    Column(
        Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFD2C6B3), Color(0xFFD9CEBC), Color(0xFFC7BAA6)))).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("APP SETTINGS", color = BackupGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Connection & protection", color = BackupDeep, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("One secure GitHub connection for the entire owner app.", color = BackupMuted, fontSize = 12.sp)

        Card(
            colors = CardDefaults.cardColors(containerColor = BackupPanel),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GITHUB CONNECTION", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(if (hasToken) "TOKEN SAVED SECURELY ON THIS DEVICE" else "TOKEN NOT CONFIGURED", color = if (hasToken) Color(0xFF9FE0B4) else BackupCream, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                OutlinedTextField(
                    value = tokenDraft,
                    onValueChange = { tokenDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (hasToken) "Enter a new token to replace saved token" else "Fine-grained GitHub token") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                Text("Repositories: The-Ark-Spa/the-ark-spa-salon + The-Ark-Spa/the-ark-spa-private-data · Permission: Contents Read and write on both. Token is encrypted using Android Keystore and never uploaded.", color = BackupMuted, fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        try {
                            vault.save(tokenDraft.trim())
                            tokenDraft = ""
                            hasToken = true
                            status = "GitHub token encrypted and saved. Manage will load website data automatically."
                        } catch (e: Exception) { status = e.message ?: "Token save failed." }
                    }, enabled = tokenDraft.isNotBlank() && !busy) { Text("Save connection") }
                    TextButton(onClick = {
                        vault.clear()
                        hasToken = false
                        tokenDraft = ""
                        health = "TOKEN REQUIRED"
                        status = "GitHub token removed from this device."
                    }, enabled = hasToken && !busy) { Text("Forget token", color = BackupGold) }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BackupPanel),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("LIVE CONNECTION MONITOR", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(health, color = if (health.startsWith("HEALTHY")) Color(0xFF9FE0B4) else BackupCream, fontWeight = FontWeight.Bold)
                Text("Last check: $checkedAt", color = BackupMuted, fontSize = 11.sp)
                Text(if (remoteSha.isBlank()) "Remote content SHA: not loaded" else "Remote content SHA: " + remoteSha.take(12), color = BackupMuted, fontSize = 10.sp)
                Button(onClick = { checkHealth() }, enabled = !busy) { Text(if (busy) "Checking…" else "Check GitHub & website data") }
                Text("Checks authenticated GitHub access, reads the live JSON and validates its core data arrays. This is an on-demand check, not an always-on uptime monitor.", color = BackupMuted, fontSize = 10.sp)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BackupPanel),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CREATE BACKUP", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Fetches the latest public website content and private appointment inbox, then saves both in one versioned JSON backup file to a location you choose.", color = BackupMuted, fontSize = 11.sp)
                Button(onClick = { exportPicker.launch("the-ark-spa-backup.json") }, enabled = !busy && hasToken) {
                    Text("Create full backup")
                }
                Text("Includes data/site-content.json and private data/appointments.json. Excludes GitHub tokens, device keys and private app credentials.", color = BackupMuted, fontSize = 10.sp)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BackupPanel),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RESTORE BACKUP", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Select a full or legacy Ark Spa backup. Both data files are validated first; restore fetches current repository versions and asks for confirmation before either write.", color = BackupMuted, fontSize = 11.sp)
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
