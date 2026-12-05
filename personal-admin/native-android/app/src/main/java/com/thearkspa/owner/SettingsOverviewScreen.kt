package com.thearkspa.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val SettingsDeep = Color(0xFF073F2D)
private val SettingsGold = Color(0xFFC99A3A)
private val SettingsMuted = Color(0xFF65716B)
private val SettingsCream = Color(0xFFD2C6B3)
private val SettingsPanel = Color(0xFFD9CEBC)
private const val PUBLIC_SITE = "https://the-ark-spa.github.io/the-ark-spa/index.html"
private const val ADMIN_PANEL = "https://the-ark-spa.github.io/the-ark-spa/admin.html"
private const val REPOSITORY = "https://github.com/The-Ark-Spa/the-ark-spa-salon"
private const val PRIVATE_REPOSITORY = "https://github.com/The-Ark-Spa/the-ark-spa-private-data"
private const val ACTIONS = "https://github.com/The-Ark-Spa/the-ark-spa-salon/actions"
private const val OWNER_APP_WORKFLOW = "https://github.com/The-Ark-Spa/the-ark-spa-salon/actions/workflows/personal-admin-android.yml"

private fun probeHttp(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "The-Ark-Spa-Owner-Android-App")
    }
    return try {
        val code = connection.responseCode
        if (code in 200..299) "Connected · HTTP $code"
        else "Warning · HTTP $code"
    } catch (e: Exception) {
        "Error · " + (e.message ?: "Connection failed")
    } finally {
        connection.disconnect()
    }
}


private data class SettingsCounts(
    val therapies: Int = 0,
    val offers: Int = 0,
    val activeOffers: Int = 0,
    val gallery: Int = 0,
    val categories: Int = 0
)

@Composable
private fun SettingsPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SettingsPanel),
        shape = RoundedCornerShape(19.dp),
        border = BorderStroke(1.dp, Color(0x59C99A3A)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, color = SettingsGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            content()
        }
    }
}

@Composable
private fun SettingsLink(label: String, detail: String, url: String) {
    val uriHandler = LocalUriHandler.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = SettingsDeep, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = SettingsMuted, fontSize = 10.sp, lineHeight = 15.sp)
        }
        TextButton(onClick = { uriHandler.openUri(url) }) {
            Text("Open ↗", color = SettingsDeep, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun SettingsOverviewScreen() {
    val context = LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val scope = rememberCoroutineScope()
    var counts by remember { mutableStateOf(SettingsCounts()) }
    var summaryState by remember { mutableStateOf("Waiting for GitHub connection") }
    var githubState by remember { mutableStateOf("Not checked") }
    var websiteState by remember { mutableStateOf("Not checked") }
    var adminState by remember { mutableStateOf("Not checked") }
    var appState by remember { mutableStateOf("Running · screen active") }
    var syncState by remember { mutableStateOf("Not checked") }
    var checkedAt by remember { mutableStateOf("Not checked yet") }
    var checking by remember { mutableStateOf(false) }
    var tokenPresent by remember { mutableStateOf(vault.hasToken()) }

    fun refreshSummary() {
        val token = vault.read()
        checking = true
        scope.launch {
            try {
                val probes = withContext(Dispatchers.IO) {
                    Pair(probeHttp(PUBLIC_SITE), probeHttp(ADMIN_PANEL))
                }
                websiteState = probes.first
                adminState = probes.second
                appState = "Running · Settings screen active"
                checkedAt = java.time.Instant.now().toString()
                if (token.isNullOrBlank()) {
                    tokenPresent = false
                    summaryState = "GitHub token required"
                    githubState = "Not connected"
                    syncState = "Waiting for connection"
                    return@launch
                }
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val privateInbox = withContext(Dispatchers.IO) { GitHubAppointmentsRepository().read(token) }
                val data = JSONObject(snapshot.content)
                val menu = data.optJSONArray("menu")
                val offers = data.optJSONArray("offers")
                val gallery = data.optJSONArray("gallery")
                var active = 0
                if (offers != null) for (i in 0 until offers.length()) {
                    if (offers.optJSONObject(i)?.optBoolean("active", false) == true) active++
                }
                val categories = linkedSetOf<String>()
                if (menu != null) for (i in 0 until menu.length()) {
                    val category = menu.optJSONObject(i)?.optString("category").orEmpty()
                    if (category.isNotBlank()) categories.add(category)
                }
                counts = SettingsCounts(menu?.length() ?: 0, offers?.length() ?: 0, active, gallery?.length() ?: 0, categories.size)
                summaryState = "Live website data loaded"
                githubState = "Connected · private token accepted"
                syncState = "Website " + snapshot.sha.take(7) + " · Private inbox " + privateInbox.sha.take(7)
                tokenPresent = true
                checkedAt = java.time.Instant.now().toString()
            } catch (e: Exception) {
                summaryState = e.message ?: "Could not load live data"
                githubState = "Connection error"
                syncState = "Read failed"
                checkedAt = java.time.Instant.now().toString()
            } finally { checking = false }
        }
    }

    LaunchedEffect(Unit) { refreshSummary() }

    Column(
        Modifier.fillMaxSize().background(SettingsCream).verticalScroll(rememberScrollState()).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Text("OWNER CONTROL", color = SettingsGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Text("Settings & system centre", color = SettingsDeep, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Text("Business overview, system health, secure connection and app resources.", color = SettingsMuted, fontSize = 11.sp)

        SettingsPanel("MANAGEMENT SUMMARY") {
            Text(summaryState, color = if (summaryState == "Live website data loaded") SettingsDeep else SettingsMuted, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryMetric("Therapies", counts.therapies.toString(), Modifier.weight(1f))
                SummaryMetric("Categories", counts.categories.toString(), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryMetric("Offers", counts.offers.toString(), Modifier.weight(1f))
                SummaryMetric("Active offers", counts.activeOffers.toString(), Modifier.weight(1f))
                SummaryMetric("Gallery", counts.gallery.toString(), Modifier.weight(1f))
            }
            Text("Counts are read from the current GitHub website data; they are not editable here.", color = SettingsMuted, fontSize = 10.sp)
            OutlinedButton(onClick = { refreshSummary() }, enabled = !checking) {
                Text(if (checking) "Refreshing…" else "Refresh summary & health")
            }
        }

        SettingsPanel("CONNECTIVITY & SYSTEM HEALTH") {
            HealthLine("Main Website", websiteState, PUBLIC_SITE)
            Divider(color = Color(0x33C99A3A))
            HealthLine("Web Admin Panel", adminState + " · sign-in required to use admin features", ADMIN_PANEL)
            Divider(color = Color(0x33C99A3A))
            HealthLine("GitHub", githubState + " · repository, deployments and Actions", REPOSITORY)
            Text("Actions and deployment history", color = SettingsMuted, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SmallOpenLink("Actions", ACTIONS)
                SmallOpenLink("Android builds", OWNER_APP_WORKFLOW)
                SmallOpenLink("Private data repo", PRIVATE_REPOSITORY)
            }
            Divider(color = Color(0x33C99A3A))
            HealthLine("Owner Android App", appState, OWNER_APP_WORKFLOW)
            Text("GitHub connection: " + if (tokenPresent) "token saved on this device" else "token not configured", color = SettingsMuted, fontSize = 10.sp)
            Text("Last successful data read: " + syncState, color = SettingsMuted, fontSize = 10.sp)
            Text("Last checked: " + checkedAt, color = SettingsMuted, fontSize = 9.sp)
            Text("Website and Web Admin use real HTTP checks. GitHub status requires successful reads of both public website data and the private appointment inbox. App status reflects this running screen.", color = SettingsMuted, fontSize = 10.sp, lineHeight = 15.sp)
        }

        SettingsPanel("QUICK ACCESS · OPEN LINKS") {
            SettingsLink("Public Website", "Open the customer-facing website.", PUBLIC_SITE)
            Divider(color = Color(0x33C99A3A))
            SettingsLink("Web Admin Panel", "Open the existing browser-based owner admin.", ADMIN_PANEL)
            Divider(color = Color(0x33C99A3A))
            SettingsLink("Public GitHub Repository", "Source code, commits and branch history.", REPOSITORY)
            Divider(color = Color(0x33C99A3A))
            SettingsLink("Private Owner Data", "Private repository for owner-only data.", PRIVATE_REPOSITORY)
            Divider(color = Color(0x33C99A3A))
            SettingsLink("GitHub Actions", "Builds, checks and deployment workflows.", ACTIONS)
            Divider(color = Color(0x33C99A3A))
            SettingsLink("Owner App Build Workflow", "Android lint, tests and APK artifacts.", OWNER_APP_WORKFLOW)
        }

        Text("CONNECTION, BACKUP & RESTORE", color = SettingsGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        BackupRestoreScreen()
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = Color(0xFFC8BBA7), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, color = SettingsDeep, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(label, color = SettingsMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun HealthLine(title: String, status: String, url: String) {
    val uriHandler = LocalUriHandler.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = SettingsDeep, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(status, color = SettingsMuted, fontSize = 10.sp, lineHeight = 14.sp)
        }
        TextButton(onClick = { uriHandler.openUri(url) }) { Text("Open ↗", color = SettingsDeep, fontSize = 10.sp) }
    }
}

@Composable
private fun SmallOpenLink(label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    OutlinedButton(onClick = { uriHandler.openUri(url) }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp)) {
        Text(label, fontSize = 9.sp)
    }
}
