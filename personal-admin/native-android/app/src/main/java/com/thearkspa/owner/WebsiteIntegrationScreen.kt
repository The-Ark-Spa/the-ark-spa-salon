package com.thearkspa.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val IntegrationCream = Color(0xFFFBF6E9)
private val IntegrationGold = Color(0xFFE7C66B)
private val IntegrationMuted = Color(0xFFB8C9BE)
private val IntegrationPanel = Color(0xFF0A3023)

@Composable
internal fun WebsiteIntegrationScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var hasSavedToken by remember { mutableStateOf(vault.hasToken()) }
    var draft by remember { mutableStateOf("") }
    var original by remember { mutableStateOf("") }
    var fileSha by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("Connect to the existing website repository to load its published content.") }
    var busy by remember { mutableStateOf(false) }
    var confirmPublish by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }

    fun loadLatest() {
        val credential = vault.read()
        if (credential.isNullOrBlank()) { message = "Save your GitHub token first."; return }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(credential) }
                draft = snapshot.content
                original = snapshot.content
                fileSha = snapshot.sha
                connected = true
                message = "Connected. Latest website content loaded from main."
            } catch (error: Exception) {
                connected = false
                message = error.message ?: "Could not read the website repository."
            } finally { busy = false }
        }
    }

    if (confirmPublish) {
        AlertDialog(
            onDismissRequest = { confirmPublish = false },
            title = { Text("Publish website content?") },
            text = {
                Text("This creates one GitHub commit changing only data/site-content.json on main. " +
                    "GitHub Pages may publish it automatically. No website HTML, CSS, Admin Panel or other files will be changed.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmPublish = false
                    val credential = vault.read()
                    val sha = fileSha
                    if (credential.isNullOrBlank() || sha.isNullOrBlank()) {
                        message = "Reload the website content before publishing."
                        return@TextButton
                    }
                    busy = true
                    scope.launch {
                        try {
                            val snapshot = withContext(Dispatchers.IO) {
                                repository.publish(credential, draft, sha)
                            }
                            draft = snapshot.content
                            original = snapshot.content
                            fileSha = snapshot.sha
                            message = "GitHub confirmed the update. Commit: " +
                                (snapshot.commit?.take(7) ?: "created")
                        } catch (error: Exception) {
                            message = error.message ?: "Publish failed. No success was reported."
                        } finally { busy = false }
                    }
                }) { Text("Publish this file") }
            },
            dismissButton = { TextButton(onClick = { confirmPublish = false }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("WEBSITE INTEGRATION", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text("GitHub connection", color = IntegrationCream, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Direct connection to The-Ark-Spa/the-ark-spa-salon. No Cloudflare, Supabase, Worker, database or separate server.",
            color = IntegrationMuted, fontSize = 12.sp, lineHeight = 18.sp
        )
        Card(colors = CardDefaults.cardColors(containerColor = IntegrationPanel)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("OWNER GITHUB TOKEN", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = token, onValueChange = { token = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Fine-grained personal access token") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                Text(
                    "Create a fine-grained token for this repository only, with Contents: Read and write. " +
                        "It is encrypted with Android Keystore on this phone and is not committed to GitHub.",
                    color = IntegrationMuted, fontSize = 11.sp, lineHeight = 16.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            try {
                                vault.save(token.trim())
                                token = ""
                                hasSavedToken = true
                                message = "GitHub token encrypted and saved on this device."
                            } catch (error: Exception) { message = error.message ?: "Could not save the token." }
                        },
                        enabled = token.isNotBlank() && !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = IntegrationGold, contentColor = Color(0xFF17251D))
                    ) { Text("Save securely") }
                    TextButton(onClick = {
                        vault.clear()
                        hasSavedToken = false
                        connected = false
                        fileSha = null
                        token = ""
                        message = "Saved GitHub token removed from this device."
                    }, enabled = hasSavedToken && !busy) { Text("Forget token", color = IntegrationGold) }
                }
                Text(if (hasSavedToken) "TOKEN SAVED · ENCRYPTED ON DEVICE" else "TOKEN NOT CONFIGURED", color = IntegrationMuted, fontSize = 9.sp)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = IntegrationPanel)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("WEBSITE CONTENT", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Repository: The-Ark-Spa/the-ark-spa-salon", color = IntegrationCream, fontSize = 12.sp)
                Text("File: data/site-content.json · Branch: main", color = IntegrationMuted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { loadLatest() }, enabled = hasSavedToken && !busy) {
                        Text(if (busy) "Please wait…" else "Load latest")
                    }
                    TextButton(
                        onClick = { confirmPublish = true },
                        enabled = connected && !busy && fileSha != null && draft.isNotBlank() && draft != original
                    ) { Text("Review & publish", color = IntegrationGold) }
                }
                if (draft.isNotBlank()) {
                    Text("CONTENT PREVIEW / ADVANCED EDITOR", color = IntegrationGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    BasicTextField(
                        value = draft, onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth().height(300.dp).padding(10.dp),
                        textStyle = TextStyle(color = IntegrationCream, fontSize = 11.sp, lineHeight = 16.sp)
                    )
                } else {
                    Text("Load the latest published JSON to view it here.", color = IntegrationMuted, fontSize = 11.sp)
                }
            }
        }
        Surface(color = Color(0xFF092D20), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
            Text(message, modifier = Modifier.padding(13.dp), color = IntegrationCream, fontSize = 11.sp, lineHeight = 17.sp)
        }
        Text(
            "SAFETY: Publishing is explicit and limited to the single website data file. The app checks the current GitHub file SHA; if another edit happened first, GitHub rejects the stale update and you must reload.",
            color = IntegrationMuted, fontSize = 10.sp, lineHeight = 15.sp
        )
    }
}
