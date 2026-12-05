package com.thearkspa.owner

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val BookingBg = Color(0xFFEAE1D2)
private val BookingGreen = Color(0xFF073F2D)
private val BookingGold = Color(0xFFC99A3A)
private val BookingMuted = Color(0xFF65716B)
private val BookingPanel = Color(0xFFF0E8DA)
private val BookingBorder = Color(0x59C99A3A)

private fun statusLabel(s: String) = when (s) {
    "new" -> "Pending"
    "confirmed" -> "Confirmed"
    "cancelled" -> "Cancelled"
    "completed" -> "Completed"
    "no_show" -> "No-show"
    else -> s
}
private fun xmlEscape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

private fun excelXml(data: JSONArray): String {
    val rows = mutableListOf(listOf("Customer", "Phone", "Date", "Time", "People", "Service", "Price", "Status", "Channel"))
    for (i in 0 until data.length()) {
        val a = data.optJSONObject(i) ?: continue
        val c = a.optJSONObject("customer") ?: JSONObject()
        val s = a.optJSONObject("service") ?: JSONObject()
        val b = a.optJSONObject("booking") ?: JSONObject()
        rows.add(listOf(c.optString("name"), c.optString("phone"), b.optString("date"), b.optString("time"),
            a.optString("people"), s.optString("name"), s.optString("quotedPrice"), statusLabel(a.optString("status")), b.optString("channel")))
    }
    val xmlRows = rows.joinToString("") { row ->
        "<Row>" + row.joinToString("") { cell -> "<Cell><Data ss:Type=\"String\">" + xmlEscape(cell) + "</Data></Cell>" } + "</Row>"
    }
    return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\"><Worksheet ss:Name=\"Appointments\"><Table>" + xmlRows + "</Table></Worksheet></Workbook>"
}

private fun makePdf(context: Context, data: JSONArray, uri: android.net.Uri) {
    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(7, 63, 45); textSize = 10f }
    var y = 48f
    fun line(value: String, size: Float = 10f) {
        paint.textSize = size
        page.canvas.drawText(if (value.length > 88) value.take(85) + "..." else value, 40f, y, paint)
        y += if (size > 14f) 28f else 19f
    }
    line("THE ARK SPA & SALON", 18f)
    line("APPOINTMENT REPORT | " + LocalDate.now())
    line("Total appointments: " + data.length())
    y += 8f
    for (i in 0 until data.length()) {
        val a = data.optJSONObject(i) ?: continue
        val c = a.optJSONObject("customer") ?: JSONObject()
        val s = a.optJSONObject("service") ?: JSONObject()
        val b = a.optJSONObject("booking") ?: JSONObject()
        line((i + 1).toString() + ". " + c.optString("name") + " | " + statusLabel(a.optString("status")))
        line("Phone: " + c.optString("phone") + " | Date: " + b.optString("date") + " " + b.optString("time"))
        line("Service: " + s.optString("name") + " | Price: " + s.optString("quotedPrice"))
        line("Channel: " + b.optString("channel") + " | People: " + a.optString("people"))
        y += 7f
    }
    pdf.finishPage(page)
    try { context.contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) } ?: error("Could not open PDF destination.") }
    finally { pdf.close() }
}

@Composable
private fun BookingCard(title: String, subtitle: String, body: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = BookingPanel), shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, BookingBorder), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = BookingMuted, fontSize = 11.sp, lineHeight = 16.sp)
            body()
        }
    }
}

@Composable
internal fun BookingManagementScreen() {
    val context = LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val websiteRepo = remember { GitHubWebsiteRepository() }
    val inboxRepo = remember { GitHubAppointmentsRepository() }
    val scope = rememberCoroutineScope()
    var whatsapp by rememberSaveable { mutableStateOf(false) }
    var website by rememberSaveable { mutableStateOf(false) }
    var app by rememberSaveable { mutableStateOf(false) }
    var savedMode by rememberSaveable { mutableStateOf("") }
    var recordsJson by rememberSaveable { mutableStateOf("[]") }
    var connected by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("Loading booking data…") }
    var selected by remember { mutableStateOf<JSONObject?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    val records = remember(recordsJson) { JSONArray(recordsJson) }
    val currentMode = whatsapp.toString() + "|" + website + "|" + app
    val dirty = currentMode != savedMode

    val excelLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.ms-excel")) { uri ->
        if (uri != null) try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(excelXml(records).toByteArray(Charsets.UTF_8)) } ?: error("Could not open Excel destination.")
            message = "Excel report exported."
        } catch (e: Exception) { message = e.message ?: "Excel export failed." }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) try { makePdf(context, records, uri); message = "PDF report exported." }
        catch (e: Exception) { message = e.message ?: "PDF export failed." }
    }

    fun refresh() {
        val token = vault.read()
        if (token.isNullOrBlank()) { message = "Save the GitHub token in Settings first."; return }
        busy = true
        scope.launch {
            try {
                val site = withContext(Dispatchers.IO) { websiteRepo.read(token) }
                val data = JSONObject(site.content)
                whatsapp = data.optBoolean("whatsappBookingEnabled", data.optString("bookingMode", "whatsapp") in listOf("both", "whatsapp", "whatsapp_app"))
                val liveWebsiteEnabled = data.optBoolean("websiteAppointmentsEnabled", data.optBoolean("websiteBookingEnabled", false))
                val liveAppEnabled = data.optBoolean("appBookingEnabled", false)
                // The agreed launch state keeps form-based destinations OFF. Preserve the live values
                // as the saved baseline so the owner sees an explicit pending correction, not a fake save.
                website = false
                app = false
                savedMode = whatsapp.toString() + "|" + liveWebsiteEnabled + "|" + liveAppEnabled
                val privateFile = withContext(Dispatchers.IO) { inboxRepo.read(token) }
                recordsJson = (JSONObject(privateFile.content).optJSONArray("appointments") ?: JSONArray()).toString()
                connected = true
                message = if (liveWebsiteEnabled || liveAppEnabled) "WhatsApp remains available. Website Appointment and App Booking are held OFF as agreed; save the OFF settings to update the live content." else "WhatsApp remains available. Website Appointment and App Booking are OFF."
            } catch (e: Exception) {
                connected = false
                message = e.message ?: "Could not load booking data."
            } finally { busy = false }
        }
    }

    fun saveBooking() {
        val token = vault.read()
        if (token.isNullOrBlank()) { message = "GitHub token is not configured."; return }
        busy = true
        scope.launch {
            try {
                val latest = withContext(Dispatchers.IO) { websiteRepo.read(token) }
                val data = JSONObject(latest.content)
                val form = website || app
                val mode = when { whatsapp && form -> "both"; whatsapp -> "whatsapp"; form -> "website"; else -> "none" }
                data.put("bookingMode", mode).put("bookingEnabled", whatsapp || form)
                    .put("whatsappBookingEnabled", whatsapp).put("websiteBookingEnabled", form)
                    .put("websiteAppointmentsEnabled", website).put("appBookingEnabled", app)
                withContext(Dispatchers.IO) { websiteRepo.publish(token, data.toString(2), latest.sha) }
                savedMode = whatsapp.toString() + "|" + website + "|" + app
                message = "Booking settings saved to GitHub website data."
            } catch (e: Exception) { message = e.message ?: "Booking settings could not be saved." }
            finally { busy = false }
        }
    }

    fun updateRecord(id: String, newStatus: String? = null, delete: Boolean = false) {
        val token = vault.read()
        if (token.isNullOrBlank()) { message = "GitHub token is not configured."; return }
        busy = true
        scope.launch {
            try {
                val latest = withContext(Dispatchers.IO) { inboxRepo.read(token) }
                val root = JSONObject(latest.content)
                val old = root.optJSONArray("appointments") ?: JSONArray()
                val next = JSONArray()
                var found = false
                for (i in 0 until old.length()) {
                    val item = old.optJSONObject(i) ?: continue
                    if (item.optString("id") == id) {
                        found = true
                        if (!delete) {
                            if (newStatus != null) item.put("status", newStatus)
                            item.put("updatedAt", java.time.Instant.now().toString())
                            next.put(item)
                        }
                    } else next.put(item)
                }
                if (!found) error("Appointment not found. Refresh the inbox.")
                root.put("appointments", next).put("updatedAt", java.time.Instant.now().toString())
                val saved = withContext(Dispatchers.IO) { inboxRepo.publish(token, root.toString(2), latest.sha) }
                recordsJson = (JSONObject(saved.content).optJSONArray("appointments") ?: JSONArray()).toString()
                message = if (delete) "Appointment deleted from private inbox." else "Appointment status updated."
            } catch (e: Exception) { message = e.message ?: "Appointment update failed." }
            finally { busy = false; deleteId = null }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    if (selected != null) {
        val a = selected!!
        val c = a.optJSONObject("customer") ?: JSONObject()
        val s = a.optJSONObject("service") ?: JSONObject()
        val b = a.optJSONObject("booking") ?: JSONObject()
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("Appointment details", color = BookingGreen) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.optString("name"), fontWeight = FontWeight.Bold)
                Text("Phone: " + c.optString("phone"))
                Text("Date: " + b.optString("date") + " | Time: " + b.optString("time"))
                Text("People: " + a.optString("people", "—"))
                Text("Services: " + s.optString("name"))
                Text("Duration: " + s.optString("durationMinutes", "—") + " minutes")
                Text("Price: ₹" + s.optString("quotedPrice", "—"))
                Text("Status: " + statusLabel(a.optString("status")))
                Text("Channel: " + b.optString("channel"))
                if (b.optString("message").isNotBlank()) Text("Message: " + b.optString("message"))
                if (c.optString("notes").isNotBlank()) Text("Customer notes: " + c.optString("notes"))
                if (a.optString("ownerNotes").isNotBlank()) Text("Owner notes: " + a.optString("ownerNotes"))
            } }, confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } })
    }
    if (deleteId != null) AlertDialog(onDismissRequest = { deleteId = null }, title = { Text("Delete appointment?") },
        text = { Text("This permanently removes the record from the private inbox.") },
        confirmButton = { TextButton(onClick = { updateRecord(deleteId!!, delete = true) }) { Text("Delete", color = Color(0xFFB33A32)) } },
        dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Keep") } })

    Column(Modifier.fillMaxSize().background(BookingBg).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text("APPOINTMENTS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Text("Booking management", color = BookingGreen, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Text("Manage booking destinations and owner-only appointment records.", color = BookingMuted, fontSize = 12.sp)

        BookingCard("BOOKING SETTINGS", "Matches the three switches in the hosted Web Admin. Website Appointment and App Booking use the same Main Website Appointment Form.") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("WhatsApp Booking", color = BookingGreen, fontWeight = FontWeight.SemiBold); Text("Existing WhatsApp booking flow", color = BookingMuted, fontSize = 10.sp) }
                Text(if (whatsapp) "ON" else "OFF", color = BookingGold, fontSize = 10.sp)
                Switch(whatsapp, { whatsapp = it })
            }
            Divider(color = BookingBorder)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Website Appointment", color = BookingGreen, fontWeight = FontWeight.SemiBold); Text("Website appointment form", color = BookingMuted, fontSize = 10.sp) }
                Text(if (website) "ON" else "OFF", color = BookingGold, fontSize = 10.sp)
                Switch(website, { website = it })
            }
            Divider(color = BookingBorder)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("App Booking", color = BookingGreen, fontWeight = FontWeight.SemiBold); Text("Owner App destination for the same appointment form", color = BookingMuted, fontSize = 10.sp) }
                Text(if (app) "ON" else "OFF", color = BookingGold, fontSize = 10.sp)
                Switch(app, { app = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (dirty) "UNSAVED CHANGES" else "SAVED", color = if (dirty) BookingGold else BookingMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Button(onClick = { saveBooking() }, enabled = dirty && !busy) { Text("Save Booking Settings") }
            }
        }

        BookingCard("APPOINTMENT INBOX · PRIVATE", "Records are in the private owner-data repository. Public website and Web Admin submissions are not yet securely connected to this inbox.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(if (connected) "CONNECTED" else "NOT CONNECTED", color = if (connected) BookingGreen else BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(records.length().toString() + " appointments", color = BookingMuted, fontSize = 12.sp)
                }
                OutlinedButton(onClick = { refresh() }, enabled = !busy) { Text(if (busy) "Refreshing…" else "Refresh") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { excelLauncher.launch("The-Ark-Appointments.xls") }, enabled = records.length() > 0 && !busy) { Text("Export Excel") }
                OutlinedButton(onClick = { pdfLauncher.launch("The-Ark-Appointments.pdf") }, enabled = records.length() > 0 && !busy) { Text("Export PDF") }
            }
            if (records.length() == 0) {
                Surface(color = Color(0xFFE4D9C8), shape = RoundedCornerShape(13.dp)) {
                    Text("No appointment records are stored yet. No sample bookings are displayed.", Modifier.padding(13.dp), color = BookingMuted, fontSize = 11.sp)
                }
            } else {
                for (i in 0 until records.length()) {
                    val a = records.optJSONObject(i) ?: continue
                    val id = a.optString("id")
                    val c = a.optJSONObject("customer") ?: JSONObject()
                    val s = a.optJSONObject("service") ?: JSONObject()
                    val b = a.optJSONObject("booking") ?: JSONObject()
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.optString("name"), color = BookingGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(b.optString("date") + " · " + b.optString("time") + " · " + s.optString("name"), color = BookingMuted, fontSize = 10.sp)
                                Text(c.optString("phone") + " · " + statusLabel(a.optString("status")), color = BookingGold, fontSize = 10.sp)
                            }
                            TextButton(onClick = { selected = JSONObject(a.toString()) }) { Text("View") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Customer phone", c.optString("phone")))
                                message = "Customer phone copied."
                            }) { Text("Copy Phone") }
                            var menuOpen by remember(id) { mutableStateOf(false) }
                            Box {
                                OutlinedButton(onClick = { menuOpen = true }) { Text("Status") }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    listOf("new" to "Pending", "confirmed" to "Confirmed", "cancelled" to "Cancelled").forEach { pair ->
                                        DropdownMenuItem(text = { Text(pair.second) }, onClick = { menuOpen = false; updateRecord(id, newStatus = pair.first) })
                                    }
                                }
                            }
                            TextButton(onClick = { deleteId = id }) { Text("Delete", color = Color(0xFFB33A32)) }
                        }
                    }
                    Divider(color = BookingBorder)
                }
            }
        }
        Surface(color = BookingGreen, shape = RoundedCornerShape(14.dp)) {
            Text(message, Modifier.padding(13.dp), color = BookingBg, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}
