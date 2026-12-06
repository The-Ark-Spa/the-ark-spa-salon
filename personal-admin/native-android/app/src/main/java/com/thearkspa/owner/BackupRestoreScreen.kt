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
import java.io.IOException
import java.time.Instant

private val BackupCream = Color(0xFF073F2D)
private val BackupGold = Color(0xFFE7C66B)
private val BackupMuted = Color(0xFF65716B)
private val BackupPanel = Color(0xFFFFFDF7)
private const val BackupPath = "data/site-content.json"
private const val MaxBackupBytes = 2 * 1024 * 1024

@Composable
internal fun BackupRestoreScreen() {
    val context = LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val privateRepository = remember { GitHubPrivateDataRepository() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Connect using the saved GitHub token to check the live website and create a backup.") }
    var health by remember { mutableStateOf("NOT CHECKED") }
    var checkedAt by remember { mutableStateOf("Not checked yet") }
    var remoteSha by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<JSONObject?>(null) }
    var pendingPrivateBackup by remember { mutableStateOf<JSONObject?>(null) }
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
                    val privateSnapshot = withContext(Dispatchers.IO) { privateRepository.readAll(token) }
                    val publicVerification = withContext(Dispatchers.IO) { repository.read(token) }
                    if (publicVerification.sha != snapshot.sha) {
                        throw IOException("Website content changed while the backup was being prepared. No private backup commit was created; retry the backup.")
                    }
                    val privateBackupCommit = withContext(Dispatchers.IO) { privateRepository.createBackup(token, privateSnapshot) }
                    val backup = WebsiteSafetyRules.createBackupDocument(
                        JSONObject(snapshot.content),
                        stamp(),
                        snapshot.sha
                    ).put("privateData", JSONObject()
                        .put("format", "the-ark-spa-private-owner-backup")
                        .put("version", 1)
                        .put("createdAt", stamp())
                        .put("source", JSONObject()
                            .put("appointmentsSha", privateSnapshot.appointmentsSha)
                            .put("settingsSha", privateSnapshot.settingsSha))
                        .put("appointments", privateSnapshot.appointmentsDocument)
                        .put("ownerPrivateSettings", privateSnapshot.settingsDocument))
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(backup.toString(2).toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open the selected backup destination.")
                    }
                    status = "Full backup saved locally and committed to the private repository. Includes public website data, private appointments and private settings. Backup commit: " + privateBackupCommit.take(10) + ". No token or device key is included."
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
                    val privateData = backup.optJSONObject("privateData")
                    if (privateData != null) {
                        require(privateData.optString("format") == "the-ark-spa-private-owner-backup" && privateData.optInt("version") == 1) {
                            "Private backup section has an unsupported format."
                        }
                        val appointments = privateData.optJSONObject("appointments")
                            ?: error("Private backup is missing appointments.")
                        val ownerSettings = privateData.optJSONObject("ownerPrivateSettings")
                            ?: error("Private backup is missing owner settings.")
                        require(appointments.optInt("schemaVersion", 0) == 1 && appointments.optJSONArray("appointments") != null) {
                            "Private appointments backup failed validation."
                        }
                        require(ownerSettings.optInt("schemaVersion", 0) == 1 && ownerSettings.optJSONObject("settings") != null) {
                            "Private owner settings backup failed validation."
                        }
                    }
                    pendingRestore = data
                    pendingPrivateBackup = privateData
                    pendingBackupDate = backup.optString("createdAt")
                    status = if (privateData == null) "Website backup validated. It does not contain private appointments/settings." else "Full backup validated, including private appointments and settings. Review before any GitHub write."
                } catch (e: Exception) {
                    pendingRestore = null
                    status = e.message ?: "Backup could not be validated."
                } finally { busy = false }
            }
        }
    }

    if (pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null; pendingPrivateBackup = null },
            title = { Text("Restore this website backup?") },
            text = {
                Text("Backup date: $pendingBackupDate\n\nThe app will fetch the latest live file first, preserve its current booking safety settings, then publish the restored website content to $BackupPath. This creates a new GitHub commit. No other repository file is changed.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val backupData = pendingRestore
                    val privateBackupData = pendingPrivateBackup
                    pendingRestore = null
                    pendingPrivateBackup = null
                    val token = vault.read()
                    if (backupData == null || token.isNullOrBlank()) {
                        status = "Restore cancelled: save the GitHub token and select the backup again."
                    } else {
                        busy = true
                        scope.launch {
                            try {
                                val latest = withContext(Dispatchers.IO) { repository.read(token) }
                                val current = JSONObject(latest.content)
                                val restored = WebsiteSafetyRules.prepareRestore(backupData, current)
                                val result = withContext(Dispatchers.IO) {
                                    repository.publish(token, restored.toString(2), latest.sha)
                                }
                                remoteSha = result.sha
                                health = "HEALTHY · RESTORE COMMITTED"
                                checkedAt = stamp()
                                val privateRestoreMessage = if (privateBackupData != null) {
                                    try {
                                        val currentPrivate = withContext(Dispatchers.IO) { privateRepository.readAll(token) }
                                        val privateCommit = withContext(Dispatchers.IO) {
                                            privateRepository.restoreBackup(token, privateBackupData, currentPrivate.appointmentsSha, currentPrivate.settingsSha)
                                        }
                                        " Private appointments and settings restored (commit " + privateCommit.take(7) + ")."
                                    } catch (privateError: Exception) {
                                        throw IOException("Website restore was committed, but private-data restore did not fully complete: " + (privateError.message ?: "Unknown private restore error"), privateError)
                                    }
                                } else {
                                    " This older backup had no private appointment/settings snapshot; private data was left unchanged."
                                }
                                status = "Website restore committed to GitHub: " + (result.commit?.take(7) ?: "commit confirmed") + ". Protected booking settings were kept from the live website." + privateRestoreMessage
                            } catch (e: Exception) {
                                status = e.message ?: "Restore failed. No success was reported."
                            } finally { busy = false }
                        }
                    }
                }) { Text("Confirm restore") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null; pendingPrivateBackup = null }) { Text("Cancel") } }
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
                WebsiteSafetyRules.validateWebsiteContent(data)
                val privateRepository = GitHubPrivateDataRepository()
                val privateSnapshot = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                withContext(Dispatchers.IO) { privateRepository.readOwnerSettings(token) }
                remoteSha = snapshot.sha
                health = "HEALTHY · BOTH REPOSITORIES"
                checkedAt = stamp()
                status = "Public website content and private owner appointments both read successfully. Private inbox: " + privateSnapshot.appointments.size + " appointment(s).";
            } catch (e: Exception) {
                health = "CHECK FAILED"
                checkedAt = stamp()
                status = e.message ?: "Live health check failed."
            } finally { busy = false }
        }
    }

    Column(
        Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFBF6E9), Color(0xFFFFFDF7), Color(0xFFF4EBD8)))).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("APP SETTINGS", color = BackupGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Connection & protection", color = BackupCream, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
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
                Text("Repositories: the-ark-spa-salon AND the-ark-spa-private-data · Permission: Contents Read and write on both. Token is encrypted using Android Keystore and never uploaded to either repository.", color = BackupMuted, fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val candidate = tokenDraft.trim()
                        val previousToken = vault.read()
                        busy = true
                        status = "Checking token access to both approved GitHub repositories…"
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    repository.verifyAccess(candidate)
                                    privateRepository.verifyAccess(candidate)
                                }
                                vault.save(candidate)
                                check(vault.read() == candidate) {
                                    "The token could not be read back from secure device storage."
                                }
                                tokenDraft = ""
                                hasToken = true
                                health = "HEALTHY · BOTH REPOSITORIES"
                                checkedAt = stamp()
                                status = "SUCCESS — Token verified for both repositories and securely saved on this device."
                            } catch (e: Exception) {
                                // Keep the previously working credential if validation or vault
                                // read-back fails; never report a local-only save as connected.
                                runCatching {
                                    if (previousToken.isNullOrBlank()) vault.clear()
                                    else vault.save(previousToken)
                                }
                                status = "ERROR — Token was not accepted. " + (e.message ?: "GitHub verification failed.")
                            } finally {
                                busy = false
                            }
                        }
                    }, enabled = tokenDraft.isNotBlank() && !busy) { Text(if (busy) "Verifying…" else "Verify & save connection") }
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
                Text("Checks authenticated read access to the public website data and private appointment inbox. This is an on-demand check, not an always-on uptime monitor.", color = BackupMuted, fontSize = 10.sp)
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
                Text("Fetches current public and private data, saves a versioned private backup in GitHub, and exports a full JSON copy to a location you choose on your phone.", color = BackupMuted, fontSize = 11.sp)
                Button(onClick = { exportPicker.launch("the-ark-spa-backup.json") }, enabled = !busy && hasToken) {
                    Text("Create full system backup")
                }
                Text("Includes website content, private appointments and private settings. Excludes GitHub tokens, device keys and app credentials.", color = BackupMuted, fontSize = 10.sp)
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
