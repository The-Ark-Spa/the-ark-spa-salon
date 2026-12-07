package com.thearkspa.owner

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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

@Composable
internal fun BookingManagementScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val scope = rememberCoroutineScope()
    var whatsapp by rememberSaveable { mutableStateOf(false) }
    var website by rememberSaveable { mutableStateOf(false) }
    var app by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var sha by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("Connect to GitHub to load the saved booking controls.") }

    fun refresh() {
        val token = vault.read()
        if (token.isNullOrBlank()) {
            status = "GitHub token not configured. Save it in Settings first."
            return
        }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val data = JSONObject(snapshot.content)
                val mode = data.optString("bookingMode", "")
                whatsapp = if (data.has("whatsappBookingEnabled")) data.optBoolean("whatsappBookingEnabled")
                    else data.optBoolean("bookingEnabled", mode == "both" || mode == "whatsapp")
                website = if (data.has("websiteAppointmentsEnabled")) data.optBoolean("websiteAppointmentsEnabled")
                    else data.optBoolean("websiteBookingEnabled", mode == "both" || mode == "website")
                app = if (data.has("appBookingEnabled")) data.optBoolean("appBookingEnabled") else null
                content = snapshot.content
                sha = snapshot.sha
                loaded = true
                dirty = false
                status = "Latest booking controls loaded from GitHub."
            } catch (e: Exception) {
                status = e.message ?: "Could not load booking controls."
            } finally { busy = false }
        }
    }

    fun save() {
        val token = vault.read()
        if (token.isNullOrBlank() || sha.isBlank() || content.isBlank()) {
            status = "Load the latest settings before saving."
            return
        }
        busy = true
        scope.launch {
            try {
                val data = JSONObject(content)
                    .put("whatsappBookingEnabled", whatsapp)
                    .put("bookingEnabled", whatsapp)
                    .put("websiteAppointmentsEnabled", website)
                    .put("websiteBookingEnabled", website)
                    .put("bookingMode", when {
                        whatsapp && website -> "both"
                        whatsapp -> "whatsapp"
                        website -> "website"
                        else -> "none"
                    })
                if (app != null) data.put("appBookingEnabled", app)
                val result = withContext(Dispatchers.IO) {
                    repository.publish(token, data.toString(2), sha)
                }
                content = result.content
                sha = result.sha
                dirty = false
                status = "Booking controls saved to GitHub. Commit: " + (result.commit?.take(7) ?: "confirmed") + "."
            } catch (e: Exception) {
                status = e.message ?: "Save failed. Refresh before trying again."
            } finally { busy = false }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        Modifier.fillMaxSize().then(rememberArkPremiumBackdrop())
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("BOOKINGS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Booking Control", color = BookingGreen, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Text("Each booking channel has its own independent ON/OFF control.", color = BookingMuted, fontSize = 12.sp)
        Card(
            colors = CardDefaults.cardColors(containerColor = BookingCard),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BookingToggleRow("WhatsApp Booking", "Customer contacts the spa through WhatsApp.", whatsapp, loaded && !busy) {
                    whatsapp = it; dirty = true
                }
                BookingToggleRow("Website Appointment", "Website appointment option; actual submission depends on the website's supported flow.", website, loaded && !busy) {
                    website = it; dirty = true
                }
                BookingToggleRow("App Booking", if (app == null) "Not set yet — choose ON or OFF." else "Booking channel inside the owner app.", app == true, loaded && !busy) {
                    app = it; dirty = true
                }
                Button(onClick = { save() }, enabled = loaded && dirty && !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Please wait…" else "Save")
                }
                OutlinedButton(onClick = { refresh() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Refresh from GitHub")
                }
            }
        }
        Surface(color = BookingGreen, shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = Color(0xFFFFFDF7), fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun BookingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = BookingGreen, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(description, color = BookingMuted, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
