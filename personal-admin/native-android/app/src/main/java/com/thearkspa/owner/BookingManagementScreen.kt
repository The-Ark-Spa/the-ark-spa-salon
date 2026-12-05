package com.thearkspa.owner

import androidx.compose.foundation.background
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
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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

private val BookingBg = Color(0xFFFBF6E9)
private val BookingGreen = Color(0xFF073F2D)
private val BookingGold = Color(0xFFC99A3A)
private val BookingMuted = Color(0xFF65716B)
private val BookingCard = Color(0xFFFFFDF7)

@Composable
internal fun BookingManagementScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val websiteRepository = remember { GitHubWebsiteRepository() }
    val privateRepository = remember { GitHubPrivateDataRepository() }
    val scope = rememberCoroutineScope()
    var bookingMode by rememberSaveable { mutableStateOf("Not loaded") }
    var whatsappEnabled by rememberSaveable { mutableStateOf(false) }
    var websiteAppointmentsEnabled by rememberSaveable { mutableStateOf(false) }
    var appBookingEnabled by rememberSaveable { mutableStateOf(false) }
    var savedBookingMode by rememberSaveable { mutableStateOf("") }
    var appointments by remember { mutableStateOf(emptyList<PrivateAppointment>()) }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("Connect both repositories using the GitHub token in Settings.") }
    var inboxStatus by rememberSaveable { mutableStateOf("Private appointment inbox not checked yet.") }

    fun refresh() {
        val token = vault.read()
        if (token.isNullOrBlank()) {
            status = "GitHub token is not configured. Save a token with access to both Ark repositories in Settings first."
            inboxStatus = "Not connected"
            return
        }
        busy = true
        scope.launch {
            try {
                val website = withContext(Dispatchers.IO) { websiteRepository.read(token) }
                val data = JSONObject(website.content)
                bookingMode = data.optString("bookingMode", "whatsapp")
                whatsappEnabled = data.optBoolean("whatsappBookingEnabled", data.optBoolean("bookingEnabled", bookingMode == "whatsapp"))
                websiteAppointmentsEnabled = data.optBoolean("websiteAppointmentsEnabled", data.optBoolean("websiteBookingEnabled", false))
                appBookingEnabled = data.optBoolean("appBookingEnabled", false)
                savedBookingMode = whatsappEnabled.toString() + "|" + websiteAppointmentsEnabled + "|" + appBookingEnabled
                status = "Independent booking settings loaded from the website data."
            } catch (e: Exception) {
                status = e.message ?: "Could not load website booking settings."
            }
            try {
                val privateSnapshot = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                appointments = privateSnapshot.appointments
                inboxStatus = "Connected · " + appointments.size + " private appointment(s) · " + privateSnapshot.sha.take(10)
            } catch (e: Exception) {
                appointments = emptyList()
                inboxStatus = e.message ?: "Private appointment inbox could not be loaded."
            } finally {
                busy = false
            }
        }
    }

    fun saveBookingSettings() {
        val token = vault.read() ?: run {
            status = "GitHub token is not configured."
            return
        }
        busy = true
        scope.launch {
            try {
                val latest = withContext(Dispatchers.IO) { websiteRepository.read(token) }
                val data = JSONObject(latest.content)
                val formEnabled = websiteAppointmentsEnabled || appBookingEnabled
                val mode = when {
                    whatsappEnabled && formEnabled -> "both"
                    whatsappEnabled -> "whatsapp"
                    formEnabled -> "website"
                    else -> "none"
                }
                data.put("bookingMode", mode)
                    .put("bookingEnabled", whatsappEnabled || formEnabled)
                    .put("whatsappBookingEnabled", whatsappEnabled)
                    .put("websiteBookingEnabled", formEnabled)
                    .put("websiteAppointmentsEnabled", websiteAppointmentsEnabled)
                    .put("appBookingEnabled", appBookingEnabled)
                withContext(Dispatchers.IO) {
                    websiteRepository.publish(token, data.toString(2), latest.sha)
                }
                savedBookingMode = whatsappEnabled.toString() + "|" + websiteAppointmentsEnabled + "|" + appBookingEnabled
                status = "Booking settings saved to the public website data in GitHub."
            } catch (e: Exception) {
                status = e.message ?: "Booking settings could not be saved."
            } finally {
                busy = false
            }
        }
    }

    fun updateStatus(appointment: PrivateAppointment, nextStatus: String) {
        val token = vault.read() ?: run {
            inboxStatus = "GitHub token is not configured."
            return
        }
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { privateRepository.updateStatus(token, appointment.id, nextStatus) }
                val latest = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                appointments = latest.appointments
                inboxStatus = "Status saved to private repository · " + latest.sha.take(10)
            } catch (e: Exception) {
                inboxStatus = e.message ?: "Appointment status update failed."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        Modifier.fillMaxSize().background(BookingBg).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("APPOINTMENTS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Booking management", color = BookingGreen, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("The Owner App and Browser Admin read the same private appointment file in GitHub.", color = BookingMuted, fontSize = 12.sp)

        Card(
            colors = CardDefaults.cardColors(containerColor = BookingCard),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("INDEPENDENT BOOKING CHANNELS", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("WhatsApp Booking", color = BookingMuted, fontSize = 12.sp)
                        Text("Existing WhatsApp customer flow", color = BookingMuted, fontSize = 10.sp)
                    }
                    Text(if (whatsappEnabled) "ON" else "OFF", color = BookingGreen, fontWeight = FontWeight.Bold)
                    Switch(checked = whatsappEnabled, onCheckedChange = { whatsappEnabled = it }, enabled = !busy)
                }
                Divider(color = Color(0x3359C99A))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Website Appointment", color = BookingMuted, fontSize = 12.sp)
                        Text("Website form destination", color = BookingMuted, fontSize = 10.sp)
                    }
                    Text(if (websiteAppointmentsEnabled) "ON" else "OFF", color = if (websiteAppointmentsEnabled) BookingGreen else BookingGold, fontWeight = FontWeight.Bold)
                    Switch(checked = websiteAppointmentsEnabled, onCheckedChange = { websiteAppointmentsEnabled = it }, enabled = !busy)
                }
                Divider(color = Color(0x3359C99A))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("App Booking", color = BookingMuted, fontSize = 12.sp)
                        Text("Owner app destination for the same booking form", color = BookingMuted, fontSize = 10.sp)
                    }
                    Text(if (appBookingEnabled) "ON" else "OFF", color = if (appBookingEnabled) BookingGreen else BookingGold, fontWeight = FontWeight.Bold)
                    Switch(checked = appBookingEnabled, onCheckedChange = { appBookingEnabled = it }, enabled = !busy)
                }
                val currentBookingMode = whatsappEnabled.toString() + "|" + websiteAppointmentsEnabled + "|" + appBookingEnabled
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(if (currentBookingMode == savedBookingMode) "SAVED" else "UNSAVED CHANGES", color = if (currentBookingMode == savedBookingMode) BookingMuted else BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Button(onClick = { saveBookingSettings() }, enabled = currentBookingMode != savedBookingMode && !busy) {
                        Text("Save Booking Settings")
                    }
                }
                androidx.compose.material3.Divider(color = Color(0x33C99A3A))
                Text("RECEIVER READINESS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WhatsApp", color = BookingMuted, fontSize = 11.sp)
                    Text("Customer sends message", color = BookingGreen, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Website Appointment", color = BookingMuted, fontSize = 11.sp)
                    Text("External receiver pending", color = BookingGold, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("App Booking", color = BookingMuted, fontSize = 11.sp)
                    Text("Owner App WebView connected", color = BookingGreen, fontSize = 11.sp)
                }
                Text("The three switches are saved to the same website settings used by the Web Admin. App Booking is written to the private inbox when the form is opened in this Owner App’s Website Preview. Website and App destinations start OFF.", color = BookingMuted, fontSize = 11.sp)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BookingCard),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("PRIVATE APPOINTMENT INBOX", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(inboxStatus, color = BookingMuted, fontSize = 11.sp)
                if (appointments.isEmpty()) {
                    Text("No appointments are stored in the private repository.", color = BookingMuted, fontSize = 12.sp)
                }
                appointments.forEach { appointment ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F0E2)),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(appointment.name.ifBlank { "Appointment" }, color = BookingGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(listOf(appointment.date, appointment.time).filter { it.isNotBlank() }.joinToString(" · "), color = BookingMuted, fontSize = 11.sp)
                            Text(appointment.service, color = BookingMuted, fontSize = 11.sp)
                            Text(appointment.phone, color = BookingMuted, fontSize = 11.sp)
                            Text("STATUS · " + appointment.status.uppercase(), color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedButton(onClick = { updateStatus(appointment, "confirmed") }, enabled = !busy && appointment.status != "confirmed") { Text("Confirm") }
                                OutlinedButton(onClick = { updateStatus(appointment, "completed") }, enabled = !busy && appointment.status != "completed") { Text("Complete") }
                                OutlinedButton(onClick = { updateStatus(appointment, "cancelled") }, enabled = !busy && appointment.status != "cancelled") { Text("Cancel") }
                            }
                        }
                    }
                }
                Button(onClick = { refresh() }, enabled = !busy) {
                    Text(if (busy) "Syncing…" else "Refresh private inbox")
                }
            }
        }

        Surface(color = BookingGreen, shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = BookingBg, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}
