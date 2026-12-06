package com.thearkspa.owner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    var bookingMode by rememberSaveable { mutableStateOf("whatsapp") }
    var savedBookingMode by rememberSaveable { mutableStateOf("") }
    var appointments by remember { mutableStateOf(emptyList<PrivateAppointment>()) }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("Connect both repositories using the GitHub token in Settings.") }
    var inboxStatus by rememberSaveable { mutableStateOf("Private appointment inbox not checked yet.") }
    var pendingDelete by remember { mutableStateOf<PrivateAppointment?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val columns = listOf("ID", "Name", "Phone", "Date", "Time", "Service", "Status", "Created At")
                fun csv(value: String) = "\"" + value.replace("\"", "\"\"") + "\""
                val rows = buildList {
                    add(columns.joinToString(","))
                    appointments.forEach { item ->
                        add(listOf(item.id, item.name, item.phone, item.date, item.time, item.service, item.status, item.createdAt).joinToString(",") { csv(it) })
                    }
                }
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write((rows.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8))
                } ?: error("Could not open the selected export destination.")
                inboxStatus = "Exported " + appointments.size + " private appointment(s) to CSV."
            } catch (e: Exception) {
                inboxStatus = e.message ?: "Appointment export failed."
            }
        }
    }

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
                val whatsapp = data.optBoolean("whatsappBookingEnabled", data.optBoolean("bookingEnabled", true))
                val websiteEnabled = data.optBoolean("websiteAppointmentsEnabled", data.optBoolean("websiteBookingEnabled", false)) || data.optBoolean("appBookingEnabled", false)
                bookingMode = when {
                    whatsapp && websiteEnabled -> "both"
                    whatsapp -> "whatsapp"
                    websiteEnabled -> "website"
                    else -> "off"
                }
                savedBookingMode = bookingMode
                status = "Booking mode loaded from the shared website data."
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
                val whatsapp = bookingMode == "whatsapp" || bookingMode == "both"
                val website = bookingMode == "website" || bookingMode == "both"
                data.put("bookingMode", bookingMode)
                    .put("bookingEnabled", whatsapp || website)
                    .put("whatsappBookingEnabled", whatsapp)
                    .put("websiteBookingEnabled", website)
                    .put("websiteAppointmentsEnabled", website)
                    .put("appBookingEnabled", website)
                withContext(Dispatchers.IO) {
                    websiteRepository.publish(token, data.toString(2), latest.sha)
                }
                savedBookingMode = bookingMode
                status = "Booking settings saved to the public website data in GitHub."
            } catch (e: Exception) {
                status = e.message ?: "Booking settings could not be saved."
            } finally {
                busy = false
            }
        }
    }

    fun deleteAppointment(appointment: PrivateAppointment) {
        val token = vault.read() ?: run {
            inboxStatus = "GitHub token is not configured."
            return
        }
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { privateRepository.deleteAppointment(token, appointment.id) }
                val latest = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                appointments = latest.appointments
                inboxStatus = "Appointment deleted from private repository · " + latest.sha.take(10)
            } catch (e: Exception) {
                inboxStatus = e.message ?: "Appointment could not be deleted."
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
                Text("BOOKING MODE", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Choose exactly how customers can book. WhatsApp remains the default; Website stays OFF until you enable it.", color = BookingMuted, fontSize = 11.sp)
                val choices = listOf(
                    "whatsapp" to "WhatsApp",
                    "website" to "Website",
                    "both" to "Both",
                    "off" to "Off"
                )
                choices.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (value, label) ->
                            val selected = bookingMode == value
                            OutlinedButton(
                                onClick = { bookingMode = value },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) BookingGreen else BookingCard,
                                    contentColor = if (selected) BookingBg else BookingGreen
                                )
                            ) { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(if (bookingMode == savedBookingMode) "SAVED" else "UNSAVED CHANGES", color = if (bookingMode == savedBookingMode) BookingMuted else BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Button(onClick = { saveBookingSettings() }, enabled = bookingMode != savedBookingMode && !busy) {
                        Text("Save Booking Settings")
                    }
                }
                Divider(color = Color(0x33C99A3A))
                Text("RECEIVER READINESS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WhatsApp", color = BookingMuted, fontSize = 11.sp)
                    Text("Customer sends message", color = BookingGreen, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Website Appointment", color = BookingMuted, fontSize = 11.sp)
                    Text("Owner App receiver enabled · external browser submissions are not saved", color = BookingGold, fontSize = 10.sp)
                }
                Text("The selected mode is saved to the same public website settings used by the Web Admin. The private appointment inbox confirms a booking only after the trusted Owner App receiver commits it to the private GitHub repository.", color = BookingMuted, fontSize = 11.sp)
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
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { updateStatus(appointment, "confirmed") }, enabled = !busy && appointment.status != "confirmed") { Text("Confirm") }
                                    OutlinedButton(onClick = { updateStatus(appointment, "completed") }, enabled = !busy && appointment.status != "completed") { Text("Complete") }
                                    OutlinedButton(onClick = { updateStatus(appointment, "no_show") }, enabled = !busy && appointment.status != "no_show") { Text("No Show") }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { updateStatus(appointment, "cancelled") }, enabled = !busy && appointment.status != "cancelled") { Text("Cancel") }
                                    OutlinedButton(onClick = { pendingDelete = appointment }, enabled = !busy) { Text("Delete") }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { exportLauncher.launch("ark-appointments.csv") }, enabled = appointments.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) {
                        Text("Export CSV")
                    }
                    Button(onClick = { refresh() }, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Text(if (busy) "Syncing…" else "Refresh inbox")
                    }
                }
            }
        }

        pendingDelete?.let { appointment ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text("Delete appointment?") },
                text = { Text("This permanently removes " + appointment.name.ifBlank { "this appointment" } + " from the private appointment inbox.") },
                confirmButton = {
                    TextButton(onClick = {
                        val selected = appointment
                        pendingDelete = null
                        deleteAppointment(selected)
                    }, enabled = !busy) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) { Text("Keep") }
                }
            )
        }
        Surface(color = BookingGreen, shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = BookingBg, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}
