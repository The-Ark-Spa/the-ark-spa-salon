package com.thearkspa.owner

import android.net.Uri
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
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
    val deviceAuthStatus = remember {
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        }
        when (BiometricManager.from(context).canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> "READY · SECURE DEVICE AUTHENTICATION AVAILABLE"
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "ACTION REQUIRED · SET UP PHONE SCREEN LOCK OR BIOMETRICS"
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "UNAVAILABLE · THIS DEVICE HAS NO SUPPORTED BIOMETRIC HARDWARE"
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "TEMPORARILY UNAVAILABLE · TRY AGAIN LATER"
            else -> "NOT READY · CHECK PHONE SECURITY SETTINGS"
        }
    }
    val appVersion = remember {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"
        }.getOrDefault("Unknown")
    }
    val repository = remember { GitHubWebsiteRepository() }
    val privateRepository = remember { GitHubPrivateDataRepository() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Connect using the saved GitHub token to check the app development-branch content and create a backup.") }
    var health by remember { mutableStateOf("NOT CHECKED") }
    var checkedAt by remember { mutableStateOf("Not checked yet") }
    var remoteSha by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<JSONObject?>(null) }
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
                    val backup = WebsiteSafetyRules.createBackupDocument(
                        JSONObject(snapshot.content),
                        stamp(),
                        snapshot.sha
                    )
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(backup.toString(2).toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open the selected backup destination.")
                    }
                    status = "Backup saved. It contains the development-branch website content JSON only; no token or app credentials."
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
                    pendingRestore = data
                    pendingBackupDate = backup.optString("createdAt")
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
                Text("Backup date: $pendingBackupDate\n\nThe app will fetch the latest file from its isolated development branch, preserve the current booking safety settings, then save the restored content to $BackupPath on that same branch. This creates a GitHub commit but does not publish to the live website. No other repository file is changed.")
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
                                val current = JSONObject(latest.content)
                                val restored = WebsiteSafetyRules.prepareRestore(backupData, current)
                                val result = withContext(Dispatchers.IO) {
                                    repository.publish(token, restored.toString(2), latest.sha)
                                }
                                remoteSha = result.sha
                                health = "HEALTHY · RESTORE COMMITTED"
                                checkedAt = stamp()
                                status = "Restore saved to the app development branch: " + (result.commit?.take(7) ?: "commit confirmed") + ". Booking settings from the latest development-branch version were preserved."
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
        if (token.isNullOrBlank()) { status = "Save the GitHub token in Settings first."; health = "TOKEN REQUIRED"; return }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val data = JSONObject(snapshot.content)
                WebsiteSafetyRules.validateWebsiteContent(data)
                val privateSnapshot = withContext(Dispatchers.IO) { privateRepository.read(token) }
                remoteSha = snapshot.sha
                health = "HEALTHY · BOTH REPOSITORIES"
                checkedAt = stamp()
                status = "Owner App repository and private appointment repository are reachable. Website JSON and private inbox schema validated."
            } catch (e: Exception) {
                health = "CHECK FAILED"
                checkedAt = stamp()
                status = e.message ?: "Development-branch check failed."
            } finally { busy = false }
        }
    }

    Column(
        Modifier.fillMaxSize().then(rememberArkPremiumBackdrop()).verticalScroll(rememberScrollState()).padding(16.dp),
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
                Text("Repositories: The-Ark-Spa/the-ark-spa-salon + The-Ark-Spa/the-ark-spa-private-data · Permission: Contents Read and write on both selected repositories. Token is encrypted using Android Keystore and never uploaded.", color = BackupMuted, fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val candidate = tokenDraft.trim()
                        busy = true
                        status = "Checking token access to both approved GitHub repositories…"
                        scope.launch {
                            try {
                                // Verify real read access to both repositories before replacing
                                // the currently saved credential. A local vault write alone
                                // must never be reported as a working GitHub connection.
                                withContext(Dispatchers.IO) {
                                    repository.read(candidate)
                                    privateRepository.read(candidate)
                                }
                                vault.save(candidate)
                                val stored = vault.read()
                                check(stored == candidate) { "The token could not be read back from secure device storage." }
                                tokenDraft = ""
                                hasToken = true
                                health = "HEALTHY · BOTH REPOSITORIES"
                                checkedAt = stamp()
                                status = "SUCCESS — GitHub token verified for both repositories and securely saved on this device. Manage and Booking can now use this connection."
                            } catch (e: Exception) {
                                status = "ERROR — Token was not saved. " + (e.message ?: "GitHub verification failed.")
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
                Surface(
                    color = when {
                        busy -> Color(0xFFFFF2D6)
                        status.startsWith("SUCCESS") -> Color(0xFFE5F4E8)
                        status.startsWith("ERROR") || status.contains("failed", ignoreCase = true) || status.contains("could not", ignoreCase = true) -> Color(0xFFFFE8E5)
                        else -> Color(0xFFF3EBD9)
                    },
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        status,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        color = when {
                            busy -> Color(0xFF79551A)
                            status.startsWith("SUCCESS") -> Color(0xFF17633A)
                            status.startsWith("ERROR") || status.contains("failed", ignoreCase = true) || status.contains("could not", ignoreCase = true) -> Color(0xFF9B3028)
                            else -> BackupCream
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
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
                Text("OWNER SECURITY & DEVICE LOCK", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(deviceAuthStatus, color = if (deviceAuthStatus.startsWith("READY")) Color(0xFF23834A) else Color(0xFF9A6A19), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                Text("Owner access is protected by Android biometric or secure device credentials. This app installation is bound to the enrolled device and automatically locks when the app moves to the background.", color = BackupMuted, fontSize = 11.sp)
                Text("Security is mandatory for this owner-only app and cannot be switched off here.", color = BackupMuted, fontSize = 10.sp)
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                    }.onFailure {
                        status = "Could not open phone security settings."
                    }
                }) { Text("Open phone security settings") }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BackupPanel),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GITHUB CONNECTION MONITOR", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(health, color = if (health.startsWith("HEALTHY")) Color(0xFF9FE0B4) else BackupCream, fontWeight = FontWeight.Bold)
                Text("Last check: $checkedAt", color = BackupMuted, fontSize = 11.sp)
                Text(if (remoteSha.isBlank()) "Remote content SHA: not loaded" else "Remote content SHA: " + remoteSha.take(12), color = BackupMuted, fontSize = 10.sp)
                Button(onClick = { checkHealth() }, enabled = !busy) { Text(if (busy) "Checking…" else "Check GitHub & website data") }
                Text("Checks authenticated access to both approved repositories, validates website JSON and the private appointment inbox. This is an on-demand check, not an always-on uptime monitor.", color = BackupMuted, fontSize = 10.sp)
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
                Text("Fetches the latest saved development-branch content and saves a versioned JSON backup to a location you choose on your phone (Downloads, Drive, or another document provider).", color = BackupMuted, fontSize = 11.sp)
                Button(onClick = { exportPicker.launch("the-ark-spa-backup.json") }, enabled = !busy && hasToken) {
                    Text("Create website backup")
                }
                Text("Backup includes data/site-content.json only. It excludes GitHub tokens, device keys and private app credentials.", color = BackupMuted, fontSize = 10.sp)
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
                Text("Select a previously created Ark Spa backup. The file is validated first. Restore then fetches the latest development-branch version and asks for confirmation before saving.", color = BackupMuted, fontSize = 11.sp)
                OutlinedButton(onClick = { importPicker.launch(arrayOf("application/json", "text/json", "text/plain")) }, enabled = !busy) {
                    Text("Choose backup file")
                }
                Text("Restore keeps the latest development-branch bookingMode, bookingEnabled and website appointment safety flags. SHA protection prevents overwriting a version that changed during the operation.", color = BackupMuted, fontSize = 10.sp)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BackupPanel),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("APP INFORMATION", color = BackupGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("The Ark Spa Owner App", color = BackupCream, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Version: $appVersion", color = BackupMuted, fontSize = 11.sp)
                Text("Repository: The-Ark-Spa/the-ark-spa-salon", color = BackupMuted, fontSize = 11.sp)
                Text("Owner-only · Device-bound access · GitHub development-branch data", color = BackupMuted, fontSize = 10.sp)
                Text("No Supabase, Cloudflare, or external website-data server is used by this app.", color = BackupMuted, fontSize = 10.sp)
            }
        }

        Surface(color = Color(0xFF092D20), shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = BackupCream, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}
