package com.thearkspa.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val BookingGreen = Color(0xFF073F2D)
private val BookingGold = Color(0xFFC99A3A)
private val BookingMuted = Color(0xFF65716B)
private val BookingCard = Color(0xFFFFFDF7)

private data class BookingModeOption(
    val id: String,
    val title: String,
    val description: String,
    val whatsapp: Boolean,
    val website: Boolean
)

private val bookingModeOptions = listOf(
    BookingModeOption("both", "Both — Website Form + WhatsApp", "Show the website form; submitting it opens WhatsApp. Requests are not stored in an inbox.", true, true),
    BookingModeOption("whatsapp", "WhatsApp Only", "Hide the form and open WhatsApp directly.", true, false),
    BookingModeOption("website", "Website Only", "Not yet a working direct-booking channel: the live page currently falls back to WhatsApp.", false, true),
    BookingModeOption("none", "Off", "Hide online booking actions.", false, false)
)

@Composable
internal fun BookingManagementScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val scope = rememberCoroutineScope()
    var selectedMode by rememberSaveable { mutableStateOf("whatsapp") }
    var savedMode by rememberSaveable { mutableStateOf("whatsapp") }
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmSave by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("Loading the current booking configuration…") }
    var loadedSha by rememberSaveable { mutableStateOf("") }
    var loadedContent by rememberSaveable { mutableStateOf("") }

    fun loadSettings() {
        val token = vault.read()
        if (token.isNullOrBlank()) {
            status = "GitHub connection is not configured. Open Settings and save the repository token."
            return
        }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val data = JSONObject(snapshot.content)
                val storedMode = data.optString("bookingMode")
                val mode = when (storedMode) {
                    "both", "whatsapp", "website", "none" -> storedMode
                    "off" -> "none"
                    else -> when {
                        data.optBoolean("bookingEnabled", false) && (data.optBoolean("websiteAppointmentsEnabled", false) || data.optBoolean("websiteBookingEnabled", false)) -> "both"
                        data.optBoolean("bookingEnabled", false) -> "whatsapp"
                        data.optBoolean("websiteAppointmentsEnabled", false) || data.optBoolean("websiteBookingEnabled", false) -> "website"
                        else -> "none"
                    }
                }
                selectedMode = mode
                savedMode = mode
                loadedSha = snapshot.sha
                loadedContent = snapshot.content
                status = "Booking configuration loaded from GitHub."
            } catch (e: Exception) {
                status = e.message ?: "Could not load booking configuration."
            } finally {
                busy = false
            }
        }
    }

    fun saveSettings() {
        val token = vault.read()
        if (token.isNullOrBlank() || loadedSha.isBlank() || loadedContent.isBlank()) {
            status = "Load the latest settings before saving."
            return
        }
        val option = bookingModeOptions.first { it.id == selectedMode }
        busy = true
        scope.launch {
            try {
                val data = JSONObject(loadedContent)
                    .put("bookingMode", option.id)
                    .put("bookingEnabled", option.whatsapp)
                    .put("whatsappBookingEnabled", option.whatsapp)
                    .put("websiteAppointmentsEnabled", option.website)
                    .put("websiteBookingEnabled", option.website)
                val result = withContext(Dispatchers.IO) {
                    repository.publish(token, data.toString(2), loadedSha)
                }
                loadedContent = result.content
                loadedSha = result.sha
                savedMode = option.id
                status = "Booking settings saved to GitHub. Commit: " + (result.commit?.take(7) ?: "confirmed") + "."
            } catch (e: Exception) {
                status = e.message ?: "Save failed. Reload before trying again."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) { loadSettings() }

    if (confirmSave) {
        AlertDialog(
            onDismissRequest = { confirmSave = false },
            title = { Text("Save booking mode?") },
            text = { Text("This updates the booking flags in data/site-content.json on the repository's main branch. Website booking remains subject to the website's own currently enabled/disabled code path.") },
            confirmButton = {
                TextButton(onClick = { confirmSave = false; saveSettings() }) { Text("Save settings") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSave = false }) { Text("Cancel") }
            }
        )
    }

    val selected = bookingModeOptions.first { it.id == selectedMode }
    Column(
        Modifier.fillMaxSize()
            .then(rememberArkPremiumBackdrop())
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("BOOKING CONTROL", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Appointments", color = BookingGreen, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("All appointment controls live here. Your selected mode is saved to the website content configuration.", color = BookingMuted, fontSize = 12.sp)

        Card(
            colors = CardDefaults.cardColors(containerColor = BookingCard),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("BOOKING MODE", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Box {
                    OutlinedButton(onClick = { menuExpanded = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(selected.title, modifier = Modifier.weight(1f))
                        Text("⌄")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        bookingModeOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(option.title, fontWeight = FontWeight.SemiBold)
                                        Text(option.description, color = BookingMuted, fontSize = 10.sp)
                                    }
                                },
                                onClick = { selectedMode = option.id; menuExpanded = false }
                            )
                        }
                    }
                }
                Text(selected.description, color = BookingMuted, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WhatsApp route", color = BookingMuted, fontSize = 12.sp)
                    Text(if (selectedMode == "none") "OFF" else "AVAILABLE · FALLBACK", color = BookingGreen, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Website appointment submission", color = BookingMuted, fontSize = 12.sp)
                    Text(when (selectedMode) { "both" -> "FORM → WHATSAPP"; "website" -> "NOT IMPLEMENTED"; else -> "OFF" }, color = if (selectedMode == "website") BookingGold else BookingGreen, fontWeight = FontWeight.Bold)
                }
                Button(onClick = { confirmSave = true }, enabled = !busy && selectedMode != savedMode && loadedSha.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Saving…" else "Save booking mode")
                }
                OutlinedButton(onClick = { loadSettings() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Please wait…" else "Refresh from GitHub")
                }
                Text("Saved mode: " + bookingModeOptions.first { it.id == savedMode }.title, color = BookingMuted, fontSize = 10.sp)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BookingCard),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("APPOINTMENT INBOX", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Customer requests, details and appointment actions", color = BookingGreen, fontWeight = FontWeight.SemiBold)
                Text("The current booking form hands the request to WhatsApp and does not create a stored appointment record. The inbox is therefore kept unavailable rather than displaying fabricated records. Once a real submission store exists, this section can list requests and provide status, confirm, cancel, delete and export actions.", color = BookingMuted, fontSize = 11.sp)
                Surface(color = Color(0xFFF3EBDD), shape = MaterialTheme.shapes.medium) {
                    Text("INBOX: NO STORED APPOINTMENT SOURCE", modifier = Modifier.padding(12.dp), color = BookingGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Surface(color = BookingGreen, shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = Color(0xFFFBF6E9), fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}
