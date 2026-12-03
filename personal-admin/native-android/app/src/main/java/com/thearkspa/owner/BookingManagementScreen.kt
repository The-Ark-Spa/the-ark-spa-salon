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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

private val BookingBg = Color(0xFFFBF6E9)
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
    var bookingMode by rememberSaveable { mutableStateOf("Not loaded") }
    var whatsappEnabled by rememberSaveable { mutableStateOf(false) }
    var websiteAppointmentsEnabled by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("Load the latest booking settings from the repository.") }

    fun refresh() {
        val token = vault.read()
        if (token.isNullOrBlank()) {
            status = "GitHub token is not configured. Save it in Settings first."
            return
        }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val data = JSONObject(snapshot.content)
                bookingMode = data.optString("bookingMode", "whatsapp")
                whatsappEnabled = data.optBoolean("bookingEnabled", bookingMode == "whatsapp")
                websiteAppointmentsEnabled = data.optBoolean("websiteAppointmentsEnabled", false) ||
                    data.optBoolean("websiteBookingEnabled", false)
                status = "Latest booking settings loaded from GitHub."
            } catch (e: Exception) {
                status = e.message ?: "Could not load booking settings."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        Modifier.fillMaxSize()
            .then(rememberArkPremiumBackdrop())
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("APPOINTMENTS", color = BookingGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Booking management", color = BookingGreen, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("Booking controls and appointment tools will be managed here, separately from website content editing.", color = BookingMuted, fontSize = 12.sp)

        Card(
            colors = CardDefaults.cardColors(containerColor = BookingCard),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CURRENT BOOKING MODE", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(bookingMode.uppercase(), color = BookingGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WhatsApp booking", color = BookingMuted, fontSize = 12.sp)
                    Text(if (whatsappEnabled) "ON" else "OFF", color = BookingGreen, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Website appointments", color = BookingMuted, fontSize = 12.sp)
                    Text(if (websiteAppointmentsEnabled) "ON" else "OFF", color = if (websiteAppointmentsEnabled) BookingGreen else BookingGold, fontWeight = FontWeight.Bold)
                }
                Text("The existing Web Admin currently exposes WhatsApp Only as active. Website appointment submission is locked/OFF; this app does not change that protected production setting.", color = BookingMuted, fontSize = 11.sp)
                Button(onClick = { refresh() }, enabled = !busy) {
                    Text(if (busy) "Refreshing…" else "Refresh booking settings")
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = BookingCard),
            shape = MaterialTheme.shapes.large,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x59C99A3A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("APPOINTMENT INBOX", color = BookingGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Appointment list, status updates, viewing, copy and export", color = BookingGreen, fontWeight = FontWeight.SemiBold)
                Text("The current website Admin Panel marks its appointment inbox as retained but OFF in GitHub-only mode. No live appointment records or submission endpoint are currently available to this app, so this screen does not show invented bookings or pretend that status/export actions work.", color = BookingMuted, fontSize = 11.sp)
                Surface(color = Color(0xFFF3EBDD), shape = MaterialTheme.shapes.medium) {
                    Text("INBOX STATUS: NOT CONNECTED", modifier = Modifier.padding(12.dp), color = BookingGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Surface(color = BookingGreen, shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = BookingBg, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}
