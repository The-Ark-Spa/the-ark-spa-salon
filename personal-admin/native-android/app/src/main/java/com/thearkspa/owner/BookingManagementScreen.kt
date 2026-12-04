package com.thearkspa.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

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
    BookingModeOption("both", "Both — Website Form + WhatsApp", "Website form plus WhatsApp fallback. The current live form still does not submit to this private inbox.", true, true),
    BookingModeOption("whatsapp", "WhatsApp Only", "Open WhatsApp directly.", true, false),
    BookingModeOption("website", "Website Only", "Not enabled: the public website has no secure private-inbox submission integration yet.", false, true),
    BookingModeOption("none", "Off", "Hide online booking actions.", false, false)
)

private val appointmentFilters = listOf("All", "New", "Confirmed", "Completed", "Cancelled")

/** Owner-facing view model mapped from the private repository's versioned appointment record. */
internal data class OwnerAppointment(
    val id: String,
    val customerName: String,
    val mobileNumber: String,
    val preferredDate: String,
    val preferredTime: String,
    val peopleCount: Int,
    val status: String,
    val totalAmount: String,
    val people: List<OwnerAppointmentPerson>,
    val channel: String = "",
    val notes: String = ""
)

internal data class OwnerAppointmentPerson(
    val therapy: String,
    val duration: String,
    val offer: String,
    val regularRate: String,
    val finalRate: String
)

private fun appointmentFromJson(item: JSONObject): OwnerAppointment {
    val customer = item.optJSONObject("customer") ?: JSONObject()
    val booking = item.optJSONObject("booking") ?: JSONObject()
    val service = item.optJSONObject("service") ?: JSONObject()
    val legacyPeople = item.optJSONArray("people")
    val people = if (legacyPeople != null) {
        (0 until legacyPeople.length()).mapNotNull { index ->
            val person = legacyPeople.optJSONObject(index) ?: return@mapNotNull null
            OwnerAppointmentPerson(
                therapy = person.optString("therapy", person.optString("name")),
                duration = person.optString("duration", person.optString("durationMinutes")),
                offer = person.optString("offer"),
                regularRate = person.optString("regularRate"),
                finalRate = person.optString("finalRate", person.optString("quotedPrice"))
            )
        }
    } else {
        listOf(OwnerAppointmentPerson(
            therapy = service.optString("name", "Service not specified"),
            duration = service.opt("durationMinutes")?.toString()?.takeUnless { it == "null" } ?: "",
            offer = "",
            regularRate = "",
            finalRate = service.opt("quotedPrice")?.toString()?.takeUnless { it == "null" } ?: ""
        ))
    }
    val status = item.optString("status", "new").lowercase()
    return OwnerAppointment(
        id = item.optString("id"),
        customerName = customer.optString("name", item.optString("customerName")),
        mobileNumber = customer.optString("phone", item.optString("mobileNumber")),
        preferredDate = booking.optString("date", item.optString("preferredDate")),
        preferredTime = booking.optString("time", item.optString("preferredTime")),
        peopleCount = (legacyPeople?.length() ?: 1).coerceAtLeast(1),
        status = when (status) {
            "pending" -> "New"
            "confirmed" -> "Confirmed"
            "completed" -> "Completed"
            "cancelled" -> "Cancelled"
            "no_show" -> "No-show"
            else -> "New"
        },
        totalAmount = service.opt("quotedPrice")?.toString()?.takeUnless { it == "null" }
            ?: item.optString("totalAmount"),
        people = people,
        channel = booking.optString("channel"),
        notes = customer.optString("notes").ifBlank { item.optString("ownerNotes") }
    )
}

private fun normalizeFilterStatus(status: String): String = when (status.lowercase()) {
    "new", "pending" -> "New"
    "confirmed" -> "Confirmed"
    "completed" -> "Completed"
    "cancelled" -> "Cancelled"
    else -> status
}

@Composable
internal fun BookingManagementScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val websiteRepository = remember { GitHubWebsiteRepository() }
    val privateRepository = remember { GitHubPrivateDataRepository() }
    val scope = rememberCoroutineScope()
    var selectedMode by rememberSaveable { mutableStateOf("whatsapp") }
    var savedMode by rememberSaveable { mutableStateOf("whatsapp") }
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmSave by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    var expandedAppointmentId by rememberSaveable { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var status by rememberSaveable { mutableStateOf("Connecting to GitHub…") }
    var loadedWebsiteSha by rememberSaveable { mutableStateOf("") }
    var loadedWebsiteContent by rememberSaveable { mutableStateOf("") }
    var loadedPrivateSha by rememberSaveable { mutableStateOf("") }
    var appointments by remember { mutableStateOf(emptyList<OwnerAppointment>()) }
    var inboxLoaded by rememberSaveable { mutableStateOf(false) }

    fun loadAll() {
        val token = vault.read()
        if (token.isNullOrBlank()) {
            status = "GitHub token is not configured. Open Settings and save a token with Contents read/write access to both approved repositories."
            inboxLoaded = false
            return
        }
        busy = true
        scope.launch {
            try {
                val websiteSnapshot = withContext(Dispatchers.IO) { websiteRepository.read(token) }
                val privateSnapshot = withContext(Dispatchers.IO) { privateRepository.read(token) }
                val data = JSONObject(websiteSnapshot.content)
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
                val inbox = JSONObject(privateSnapshot.content).getJSONArray("appointments")
                selectedMode = mode
                savedMode = mode
                loadedWebsiteSha = websiteSnapshot.sha
                loadedWebsiteContent = websiteSnapshot.content
                loadedPrivateSha = privateSnapshot.sha
                appointments = (0 until inbox.length()).mapNotNull { index ->
                    val item = inbox.optJSONObject(index) ?: return@mapNotNull null
                    appointmentFromJson(item)
                }
                inboxLoaded = true
                status = "Connected: booking settings and private appointment inbox loaded. ${appointments.size} record(s)."
            } catch (e: Exception) {
                inboxLoaded = false
                status = e.message ?: "Could not load booking data. Check the saved token and repository permissions."
            } finally {
                busy = false
            }
        }
    }

    fun saveBookingAction(appointmentId: String?, delete: Boolean, nextStatus: String? = null) {
        val token = vault.read()
        if (token.isNullOrBlank()) {
            status = "GitHub token is missing. Reconnect in Settings."
            return
        }
        busy = true
        scope.launch {
            try {
                // Always fetch the latest file first; Git blob SHA prevents stale overwrites.
                val latest = withContext(Dispatchers.IO) { privateRepository.read(token) }
                val root = JSONObject(latest.content)
                val source = root.getJSONArray("appointments")
                val updated = JSONArray()
                var found = false
                for (index in 0 until source.length()) {
                    val record = source.getJSONObject(index)
                    if (record.optString("id") == appointmentId) {
                        found = true
                        if (!delete && nextStatus != null) {
                            record.put("status", nextStatus)
                            record.put("updatedAt", Instant.now().toString())
                            updated.put(record)
                        }
                    } else {
                        updated.put(record)
                    }
                }
                if (!found) throw IllegalStateException("This appointment no longer exists. Refresh the inbox.")
                root.put("appointments", updated)
                root.put("updatedAt", Instant.now().toString())
                val saved = withContext(Dispatchers.IO) {
                    privateRepository.save(token, root.toString(2), latest.sha)
                }
                loadedPrivateSha = saved.sha
                appointments = (0 until updated.length()).mapNotNull { index ->
                    updated.optJSONObject(index)?.let(::appointmentFromJson)
                }
                status = if (delete) "Appointment deleted from the private repository." else "Appointment status saved as ${nextStatus?.replaceFirstChar { it.uppercase() }}."
            } catch (e: Exception) {
                status = e.message ?: "Could not save appointment change. Refresh and retry."
            } finally {
                busy = false
            }
        }
    }

    fun saveSettings() {
        val token = vault.read()
        if (token.isNullOrBlank() || loadedWebsiteSha.isBlank() || loadedWebsiteContent.isBlank()) {
            status = "Load the latest booking settings before saving."
            return
        }
        if (selectedMode == "both" || selectedMode == "website") {
            status = "Website appointment mode stays inactive until the public site has a secure inbox submission path."
            return
        }
        val option = bookingModeOptions.first { it.id == selectedMode }
        busy = true
        scope.launch {
            try {
                val data = JSONObject(loadedWebsiteContent)
                    .put("bookingMode", option.id)
                    .put("bookingEnabled", option.whatsapp)
                    .put("whatsappBookingEnabled", option.whatsapp)
                    .put("websiteAppointmentsEnabled", option.website)
                    .put("websiteBookingEnabled", option.website)
                val result = withContext(Dispatchers.IO) {
                    websiteRepository.publish(token, data.toString(2), loadedWebsiteSha)
                }
                loadedWebsiteContent = result.content
                loadedWebsiteSha = result.sha
                savedMode = option.id
                status = "Booking mode saved to the app development branch. Commit: ${result.commit?.take(7) ?: "confirmed"}."
            } catch (e: Exception) {
                status = e.message ?: "Booking mode save failed. Refresh before retrying."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) { loadAll() }

    if (confirmSave) {
        AlertDialog(
            onDismissRequest = { confirmSave = false },
            title = { Text("Save booking mode?") },
            text = { Text("This saves booking flags to the app development branch only. It does not publish changes to the live website. Website form submissions are not yet connected to the private inbox.") },
            confirmButton = {
                TextButton(onClick = { confirmSave = false; saveSettings() }) { Text("Save settings") }
            },
            dismissButton = { TextButton(onClick = { confirmSave = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete appointment?") },
            text = { Text("This permanently removes this record from the private appointment repository.") },
            confirmButton = {
                TextButton(onClick = { deleteTarget = null; saveBookingAction(id, delete = true) }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Keep") } }
        )
    }

    val selected = bookingModeOptions.first { it.id == selectedMode }
    val visibleAppointments = appointments.filter {
        selectedFilter == "All" || normalizeFilterStatus(it.status) == selectedFilter
    }
    Column(
        Modifier.fillMaxSize().then(rememberArkPremiumBackdrop())
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("BOOKING CONTROL", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Appointments", color = BookingGreen, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("Booking settings and customer appointment records are managed here. Inbox data is read from the private GitHub repository.", color = BookingMuted, fontSize = 12.sp)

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
                                enabled = option.id != "both" && option.id != "website",
                                text = {
                                    Column {
                                        Text(option.title, fontWeight = FontWeight.SemiBold)
                                        Text(option.description, color = BookingMuted, fontSize = 10.sp)
                                    }
                                },
                                onClick = { if (option.id != "both" && option.id != "website") selectedMode = option.id; menuExpanded = false }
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
                    Text(when (selectedMode) { "both" -> "FORM → WHATSAPP"; "website" -> "NOT CONNECTED"; else -> "OFF" }, color = if (selectedMode == "website") BookingGold else BookingGreen, fontWeight = FontWeight.Bold)
                }
                Button(onClick = { confirmSave = true }, enabled = !busy && selectedMode != savedMode && loadedWebsiteSha.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Saving…" else "Save booking mode")
                }
                OutlinedButton(onClick = { loadAll() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Please wait…" else "Refresh settings + private inbox")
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
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PRIVATE APPOINTMENT INBOX", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Customer requests", color = BookingGreen, fontWeight = FontWeight.SemiBold)
                    Text("${appointments.size} TOTAL", color = BookingMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                if (!inboxLoaded) {
                    Text("Private inbox is not connected. Check the token and Contents read/write access to the private data repository.", color = BookingMuted, fontSize = 11.sp)
                } else {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        appointmentFilters.forEach { filter ->
                            Surface(
                                color = if (selectedFilter == filter) BookingGreen else Color(0xFFF3EBDD),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.clickable { selectedFilter = filter }
                            ) {
                                Text(filter, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    color = if (selectedFilter == filter) Color.White else BookingGreen,
                                    fontSize = 11.sp, fontWeight = if (selectedFilter == filter) FontWeight.SemiBold else FontWeight.Normal)
                            }
                        }
                    }
                    if (visibleAppointments.isEmpty()) {
                        Surface(color = Color(0xFFF3EBDD), shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("NO SAVED APPOINTMENTS", color = BookingGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("The private repository inbox is connected and currently contains no appointment records. No demo or invented customer records are shown.", color = BookingMuted, fontSize = 11.sp, lineHeight = 16.sp)
                            }
                        }
                    } else {
                        visibleAppointments.forEach { appointment ->
                            CompactAppointmentCard(
                                appointment = appointment,
                                expanded = expandedAppointmentId == appointment.id,
                                onToggle = { expandedAppointmentId = if (expandedAppointmentId == appointment.id) "" else appointment.id },
                                onConfirm = { saveBookingAction(appointment.id, delete = false, nextStatus = "confirmed") },
                                onCancel = { saveBookingAction(appointment.id, delete = false, nextStatus = "cancelled") },
                                onDelete = { deleteTarget = appointment.id }
                            )
                        }
                    }
                }
            }
        }

        Surface(color = BookingGreen, shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = Color(0xFFFBF6E9), fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CompactAppointmentCard(
    appointment: OwnerAppointment,
    expanded: Boolean,
    onToggle: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onToggle() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFEFA)),
        border = BorderStroke(1.dp, Color(0x339B7A3D)),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(appointment.customerName.ifBlank { "Name not provided" }, color = BookingGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(appointment.status.uppercase(), color = BookingGold, fontWeight = FontWeight.Bold, fontSize = 9.sp)
            }
            Text("${appointment.mobileNumber}  ·  ${appointment.preferredDate}  ·  ${appointment.preferredTime}", color = BookingMuted, fontSize = 10.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${appointment.peopleCount} person(s)", color = BookingGreen, fontSize = 10.sp)
                Text(if (expanded) "Hide details  ⌃" else "View details  ⌄", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (expanded) {
                appointment.people.forEachIndexed { index, person ->
                    Surface(color = Color(0xFFF7F0E3), shape = MaterialTheme.shapes.small) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("SERVICE ${index + 1}", color = BookingGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(person.therapy, color = BookingGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            if (person.duration.isNotBlank()) Text("Duration: ${person.duration}", color = BookingMuted, fontSize = 10.sp)
                            if (person.offer.isNotBlank()) Text("Offer: ${person.offer}", color = BookingMuted, fontSize = 10.sp)
                            if (person.regularRate.isNotBlank() || person.finalRate.isNotBlank()) Text("Regular: ${person.regularRate}  ·  Final: ${person.finalRate}", color = BookingMuted, fontSize = 10.sp)
                        }
                    }
                }
                Text("Channel: ${appointment.channel.ifBlank { "Not specified" }}", color = BookingMuted, fontSize = 10.sp)
                if (appointment.notes.isNotBlank()) Text("Notes: ${appointment.notes}", color = BookingMuted, fontSize = 10.sp)
                if (appointment.totalAmount.isNotBlank()) Text("Total amount: ${appointment.totalAmount}", color = BookingGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TextButton(onClick = onConfirm, enabled = appointment.status != "Confirmed" && appointment.status != "Completed") { Text("Confirm", color = BookingGreen, fontSize = 11.sp) }
                    TextButton(onClick = onCancel, enabled = appointment.status != "Cancelled") { Text("Cancel", color = BookingGold, fontSize = 11.sp) }
                    TextButton(onClick = onDelete) { Text("Delete", color = Color(0xFF9A3F35), fontSize = 11.sp) }
                }
            }
        }
    }
}
