package com.thearkspa.owner

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

private val BookingBg = Color(0xFFFBF6E9)
private val BookingGreen = Color(0xFF073F2D)
private val BookingGold = Color(0xFFC99A3A)
private val BookingMuted = Color(0xFF65716B)
private val BookingCard = Color(0xFFFFFDF7)

@Composable
internal fun BookingManagementScreen() {
    val context = LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val websiteRepository = remember { GitHubWebsiteRepository() }
    val privateRepository = remember { GitHubPrivateDataRepository() }
    val scope = rememberCoroutineScope()

    var whatsappEnabled by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var websiteEnabled by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var appEnabled by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var savedWhatsApp by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var savedWebsite by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var savedApp by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var appointments by remember { mutableStateOf(emptyList<PrivateAppointment>()) }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("Connect both repositories using the GitHub token in Settings.") }
    var inboxStatus by rememberSaveable { mutableStateOf("Private appointment inbox not checked yet.") }
    var pendingDelete by remember { mutableStateOf<PrivateAppointment?>(null) }
    var expandedBookingId by rememberSaveable { mutableStateOf<String?>(null) }
    var bookingFilter by rememberSaveable { mutableStateOf("All") }
    var showBookingControl by rememberSaveable { mutableStateOf(false) }
    var showBookingInbox by rememberSaveable { mutableStateOf(false) }

    val xlsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.ms-excel")) { uri ->
        if (uri != null) scope.launch {
            try {
                val rows = buildList {
                    add(listOf("ID", "Customer Name", "Mobile", "Date", "Time", "People", "Therapy", "Duration", "Offer", "Price", "Channel", "Status", "Created At"))
                    appointments.forEach { add(listOf(it.id, it.name, it.phone, it.date, it.time, it.peopleCount.toString(), it.service, it.duration, it.offer, it.price, it.channel, it.status, it.createdAt)) }
                }
                val xml = buildString {
                    append("<?xml version=\"1.0\"?><?mso-application progid=\"Excel.Sheet\"?>")
                    append("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\"><Worksheet ss:Name=\"Bookings\"><Table>")
                    rows.forEach { row ->
                        append("<Row>")
                        row.forEach { value -> append("<Cell><Data ss:Type=\"String\">").append(value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;")).append("</Data></Cell>") }
                        append("</Row>")
                    }
                    append("</Table></Worksheet></Workbook>")
                }
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(xml.toByteArray(Charsets.UTF_8)) } ?: error("Could not open export destination.") }
                inboxStatus = "Excel-compatible workbook exported."
            } catch (e: Exception) { inboxStatus = e.message ?: "Excel export failed." }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val document = PdfDocument()
                    val paint = Paint().apply { textSize = 10f; isAntiAlias = true }
                    val rows = buildList {
                        add("ID | Customer | Mobile | Date | Time | People | Therapy | Duration | Offer | Price | Channel | Status")
                        appointments.forEach { add(listOf(it.id,it.name,it.phone,it.date,it.time,it.peopleCount.toString(),it.service,it.duration,it.offer,it.price,it.channel,it.status).joinToString(" | ")) }
                    }
                    var pageNumber = 1
                    var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                    var y = 42f
                    paint.textSize = 16f; paint.isFakeBoldText = true
                    page.canvas.drawText("The Ark Spa — Booking Export", 32f, y, paint)
                    paint.textSize = 9f; paint.isFakeBoldText = false
                    y += 24f
                    rows.forEach { line ->
                        val wrapped = line.chunked(92)
                        wrapped.forEach { part ->
                            if (y > 810f) {
                                document.finishPage(page)
                                pageNumber++
                                page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                                y = 40f
                            }
                            page.canvas.drawText(part, 32f, y, paint)
                            y += 15f
                        }
                    }
                    document.finishPage(page)
                    context.contentResolver.openOutputStream(uri)?.use { document.writeTo(it) } ?: error("Could not open export destination.")
                    document.close()
                }
                inboxStatus = "PDF exported."
            } catch (e: Exception) { inboxStatus = e.message ?: "PDF export failed." }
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
                whatsappEnabled = if (data.has("whatsappBookingEnabled")) data.optBoolean("whatsappBookingEnabled") else null
                websiteEnabled = if (data.has("websiteAppointmentsEnabled")) data.optBoolean("websiteAppointmentsEnabled") else null
                appEnabled = if (data.has("appBookingEnabled")) data.optBoolean("appBookingEnabled") else null
                savedWhatsApp = whatsappEnabled
                savedWebsite = websiteEnabled
                savedApp = appEnabled
                status = "Booking Control settings loaded from GitHub."
            } catch (e: Exception) {
                status = e.message ?: "Could not load booking settings."
            }
            try {
                val snapshot = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                appointments = snapshot.appointments
                inboxStatus = "Connected · ${appointments.size} appointment(s) · ${snapshot.sha.take(10)}"
            } catch (e: Exception) {
                appointments = emptyList()
                inboxStatus = e.message ?: "Private appointment inbox could not be loaded."
            } finally { busy = false }
        }
    }

    fun saveBookingSettings() {
        val wa = whatsappEnabled
        val web = websiteEnabled
        val app = appEnabled
        if (wa == null || web == null || app == null) {
            status = "Choose all three Booking Control switches before saving."
            return
        }
        val token = vault.read() ?: run { status = "GitHub token is not configured."; return }
        busy = true
        scope.launch {
            try {
                val latest = withContext(Dispatchers.IO) { websiteRepository.read(token) }
                val data = JSONObject(latest.content)
                val legacyMode = when {
                    wa && web -> "both"
                    wa -> "whatsapp"
                    web -> "website"
                    else -> "none"
                }
                data.put("bookingMode", legacyMode)
                    .put("bookingEnabled", wa || web || app)
                    .put("whatsappBookingEnabled", wa)
                    .put("websiteBookingEnabled", web)
                    .put("websiteAppointmentsEnabled", web)
                    .put("appBookingEnabled", app)
                withContext(Dispatchers.IO) { websiteRepository.publish(token, data.toString(2), latest.sha) }
                savedWhatsApp = wa; savedWebsite = web; savedApp = app
                status = "All three Booking Control settings saved to GitHub."
            } catch (e: Exception) { status = e.message ?: "Booking settings could not be saved." }
            finally { busy = false }
        }
    }

    fun deleteAppointment(item: PrivateAppointment) {
        val token = vault.read() ?: run { inboxStatus = "GitHub token is not configured."; return }
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { privateRepository.deleteAppointment(token, item.id) }
                val latest = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                appointments = latest.appointments
                inboxStatus = "Appointment deleted · ${latest.sha.take(10)}"
            } catch (e: Exception) { inboxStatus = e.message ?: "Appointment could not be deleted." }
            finally { busy = false }
        }
    }

    fun updateStatus(item: PrivateAppointment, next: String) {
        val token = vault.read() ?: run { inboxStatus = "GitHub token is not configured."; return }
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { privateRepository.updateStatus(token, item.id, next) }
                val latest = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                appointments = latest.appointments
                inboxStatus = "Booking status saved · ${latest.sha.take(10)}"
            } catch (e: Exception) { inboxStatus = e.message ?: "Appointment status update failed." }
            finally { busy = false }
        }
    }

    val changed = whatsappEnabled != savedWhatsApp || websiteEnabled != savedWebsite || appEnabled != savedApp
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().background(BookingBg).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("BOOKINGS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Booking management", color = BookingGreen, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)

        if (!showBookingInbox && showBookingControl) {
            Card(colors = CardDefaults.cardColors(containerColor = BookingCard), shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, Color(0x59C99A3A))) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("BOOKING CONTROL", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showBookingControl = false }) { Text("Back") }
                    }
                    Text("Manage each booking channel independently.", color = BookingMuted, fontSize = 11.sp)
                    BookingChannelSwitch("WhatsApp Booking", whatsappEnabled, { whatsappEnabled = it }, !busy)
                    Divider(color = Color(0x33C99A3A))
                    BookingChannelSwitch("Website Appointment", websiteEnabled, { websiteEnabled = it }, !busy)
                    Divider(color = Color(0x33C99A3A))
                    BookingChannelSwitch("App Booking", appEnabled, { appEnabled = it }, !busy)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(if (changed) "UNSAVED CHANGES" else "SAVED", color = if (changed) BookingGold else BookingMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Button(onClick = { saveBookingSettings() }, enabled = changed && !busy && whatsappEnabled != null && websiteEnabled != null && appEnabled != null) { Text("Save") }
                    }
                    Text(status, color = BookingMuted, fontSize = 10.sp)
                }
            }
        } else if (!showBookingInbox) {
            Card(
                modifier = Modifier.fillMaxWidth().clickable { showBookingControl = true },
                colors = CardDefaults.cardColors(containerColor = BookingCard),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, Color(0x59C99A3A))
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Booking Control", color = BookingGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("WhatsApp · Website · App", color = BookingMuted, fontSize = 10.sp)
                    }
                    Text("OPEN  ›", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showBookingInbox) {
            Card(colors = CardDefaults.cardColors(containerColor = BookingCard), shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, Color(0x59C99A3A))) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("BOOKING INBOX", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showBookingInbox = false; expandedBookingId = null }) { Text("Back") }
                    }
                Text(inboxStatus, color = BookingMuted, fontSize = 11.sp)
                if (appointments.isEmpty()) Text("No appointments are stored in the private repository.", color = BookingMuted, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("All", "New", "Pending", "Confirmed", "Cancelled").forEach { filter ->
                        FilterChip(selected = bookingFilter == filter, onClick = { bookingFilter = filter }, label = { Text(filter, fontSize = 9.sp) })
                    }
                }
                val visibleAppointments = appointments.filter { item ->
                    when (bookingFilter) {
                        "New" -> item.status.equals("new", true)
                        "Pending" -> item.status.equals("pending", true)
                        "Confirmed" -> item.status.equals("confirmed", true)
                        "Cancelled" -> item.status.equals("cancelled", true)
                        else -> true
                    }
                }
                if (visibleAppointments.isEmpty()) Text("No bookings in this filter.", color = BookingMuted, fontSize = 12.sp)
                visibleAppointments.forEach { item ->
                    val expanded = expandedBookingId == item.id
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { expandedBookingId = if (expanded) null else item.id },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F0E2)),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.name.ifBlank { "Appointment" }, color = BookingGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text(item.status.uppercase(), color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(item.phone + "  ·  " + item.date + "  ·  " + item.time, color = BookingMuted, fontSize = 10.sp)
                            Text(item.service + "  ·  " + item.peopleCount + " people", color = BookingMuted, fontSize = 11.sp)
                            if (expanded) {
                                Divider(color = Color(0x33C99A3A))
                                Text("CUSTOMER & APPOINTMENT DETAILS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("Customer: " + item.name, color = BookingGreen, fontSize = 11.sp)
                                Text("Mobile: " + item.phone, color = BookingGreen, fontSize = 11.sp)
                                Text("Date / Time: " + item.date + " · " + item.time, color = BookingGreen, fontSize = 11.sp)
                                Text("Therapy: " + item.service, color = BookingGreen, fontSize = 11.sp)
                                Text("People: " + item.peopleCount, color = BookingGreen, fontSize = 11.sp)
                                if (item.duration.isNotBlank()) Text("Duration: " + item.duration, color = BookingGreen, fontSize = 11.sp)
                                if (item.offer.isNotBlank()) Text("Offer / Discount: " + item.offer, color = BookingGreen, fontSize = 11.sp)
                                if (item.price.isNotBlank()) Text("Quoted Price: ₹" + item.price, color = BookingGreen, fontSize = 11.sp)
                                if (item.channel.isNotBlank()) Text("Channel: " + item.channel, color = BookingGreen, fontSize = 11.sp)
                                if (item.fullDetails.isNotBlank()) Text(item.fullDetails, color = BookingMuted, fontSize = 10.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("Customer details", listOf(item.name, item.phone, item.date, item.time, item.service).joinToString("\n")))
                                        inboxStatus = "Customer details copied."
                                    }) { Text("Copy Details") }
                                    TextButton(onClick = {
                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("Customer phone", item.phone))
                                        inboxStatus = "Phone number copied."
                                    }) { Text("Copy Phone") }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    OutlinedButton(onClick = { updateStatus(item, "confirmed") }, enabled = !busy && item.status != "confirmed") { Text("Confirm") }
                                    OutlinedButton(onClick = { updateStatus(item, "completed") }, enabled = !busy && item.status != "completed") { Text("Complete") }
                                    OutlinedButton(onClick = { updateStatus(item, "no_show") }, enabled = !busy && item.status != "no_show") { Text("No Show") }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    OutlinedButton(onClick = { updateStatus(item, "cancelled") }, enabled = !busy && item.status != "cancelled") { Text("Cancel") }
                                    OutlinedButton(onClick = { pendingDelete = item }, enabled = !busy) { Text("Delete") }
                                }
                            } else {
                                Text("Tap to view details and actions", color = BookingMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { xlsLauncher.launch("ark-bookings.xls") }, enabled = appointments.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("Export Excel") }
                    OutlinedButton(onClick = { pdfLauncher.launch("ark-bookings.pdf") }, enabled = appointments.isNotEmpty() && !busy, modifier = Modifier.weight(1f)) { Text("Export PDF") }
                }
                Button(onClick = { refresh() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Refreshing…" else "Refresh inbox") }
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth().clickable { showBookingInbox = true },
                colors = CardDefaults.cardColors(containerColor = BookingCard),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, Color(0x59C99A3A))
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Booking Inbox", color = BookingGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Appointments · Filters · Export · Status updates", color = BookingMuted, fontSize = 10.sp)
                    }
                    Text("OPEN  ›", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        pendingDelete?.let { item ->
            AlertDialog(onDismissRequest = { pendingDelete = null }, title = { Text("Delete appointment?") },
                text = { Text("This permanently removes " + item.name.ifBlank { "this appointment" } + " from the private appointment inbox.") },
                confirmButton = { TextButton(onClick = { val selected = item; pendingDelete = null; deleteAppointment(selected) }, enabled = !busy) { Text("Delete") } },
                dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Keep") } })
        }
        Surface(color = BookingGreen, shape = MaterialTheme.shapes.medium) { Text(status, Modifier.padding(13.dp), color = BookingBg, fontSize = 11.sp) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun BookingChannelSwitch(label: String, value: Boolean?, onChange: (Boolean) -> Unit, enabled: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = BookingGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(if (value == null) "Not configured — choose a state" else if (value) "ON" else "OFF", color = if (value == true) BookingGold else BookingMuted, fontSize = 10.sp)
        }
        Switch(checked = value == true, onCheckedChange = onChange, enabled = enabled)
    }
}
