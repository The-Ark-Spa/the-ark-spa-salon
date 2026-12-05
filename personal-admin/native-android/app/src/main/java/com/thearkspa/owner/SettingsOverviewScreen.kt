package com.thearkspa.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val SettingsDeep = Color(0xFF073F2D)
private val SettingsGold = Color(0xFFC99A3A)
private val SettingsMuted = Color(0xFF65716B)
private val SettingsCream = Color(0xFFFBF6E9)
private val SettingsPanelSurface = Color(0xFFFFFDF7)
private const val PUBLIC_SITE = "https://the-ark-spa.github.io/the-ark-spa/index.html"
private const val ADMIN_PANEL = "https://the-ark-spa.github.io/the-ark-spa/admin.html"
private const val REPOSITORY = "https://github.com/The-Ark-Spa/the-ark-spa-salon"
private const val PRIVATE_REPOSITORY = "https://github.com/The-Ark-Spa/the-ark-spa-private-data"
private const val ACTIONS = "https://github.com/The-Ark-Spa/the-ark-spa-salon/actions"
private const val OWNER_APP_WORKFLOW = "https://github.com/The-Ark-Spa/the-ark-spa-salon/actions/workflows/personal-admin-android.yml"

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
        colors = CardDefaults.cardColors(containerColor = SettingsPanelSurface),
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
    val privateRepository = remember { GitHubPrivateDataRepository() }
    val scope = rememberCoroutineScope()
    var counts by remember { mutableStateOf(SettingsCounts()) }
    var summaryState by remember { mutableStateOf("Waiting for GitHub connection") }
    var githubState by remember { mutableStateOf("Not checked") }
    var syncState by remember { mutableStateOf("Not checked") }
    var checkedAt by remember { mutableStateOf("Not checked yet") }
    var checking by remember { mutableStateOf(false) }
    var tokenPresent by remember { mutableStateOf(vault.hasToken()) }
    var tokenDraft by remember { mutableStateOf("") }
    var tokenConnectionStatus by remember { mutableStateOf("Token is encrypted with Android Keystore on this device.") }
    var tokenSaving by remember { mutableStateOf(false) }
    var privateAppointmentsCount by remember { mutableStateOf("Not checked") }
    var privateSettingsJson by rememberSaveable { mutableStateOf("{}") }
    var privateSettingsSha by remember { mutableStateOf("") }
    var privateSettingsStatus by rememberSaveable { mutableStateOf("Private settings not loaded yet.") }
    var websiteHealth by remember { mutableStateOf(SystemHealthSnapshot()) }
    var adminHealth by remember { mutableStateOf(SystemHealthSnapshot()) }
    var githubHealth by remember { mutableStateOf(SystemHealthSnapshot()) }
    var appHealth by remember { mutableStateOf(SystemHealthSnapshot(status = "RUNNING", checkedAt = java.time.Instant.now().toString(), lastSuccessfulAt = java.time.Instant.now().toString(), detail = "Owner app process is active on this device.")) }

    fun connectGitHubToken() {
        val candidate = tokenDraft.trim()
        if (candidate.isBlank()) {
            tokenConnectionStatus = "Enter a GitHub fine-grained personal access token."
            return
        }
        tokenSaving = true
        tokenConnectionStatus = "Checking access to both Ark repositories…"
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.read(candidate)
                    privateRepository.readAppointments(candidate)
                    privateRepository.readOwnerSettingsSnapshot(candidate)
                }
                vault.save(candidate)
                tokenDraft = ""
                tokenPresent = true
                tokenConnectionStatus = "Verified: website and private owner-data access both work. Token encrypted on this device."
                refreshSummary()
            } catch (e: Exception) {
                tokenConnectionStatus = e.message ?: "GitHub token verification failed. Token was not saved."
            } finally {
                tokenSaving = false
            }
        }
    }

    fun removeGitHubToken() {
        vault.clear()
        tokenDraft = ""
        tokenPresent = false
        tokenConnectionStatus = "GitHub token removed from this device."
        privateSettingsJson = "{}"
        privateSettingsSha = ""
        refreshSummary()
    }

    fun refreshSummary() {
        val token = vault.read()
        if (token.isNullOrBlank()) {
            tokenPresent = false
            summaryState = "GitHub token required"
            githubState = "Not connected"
            syncState = "Waiting for connection"
            privateSettingsJson = "{}"
            privateSettingsSha = ""
            privateSettingsStatus = "Connect GitHub to load private owner settings."
            privateAppointmentsCount = "Not checked"
            githubHealth = SystemHealthSnapshot(status = "WARNING", checkedAt = java.time.Instant.now().toString(), detail = "GitHub token is not configured; authenticated repository checks are unavailable.")
            checking = true
            scope.launch {
                try {
                    websiteHealth = withContext(Dispatchers.IO) { SystemHealthProbe.check(PUBLIC_SITE, websiteHealth) }
                    adminHealth = withContext(Dispatchers.IO) { SystemHealthProbe.check(ADMIN_PANEL, adminHealth) }
                    val now = java.time.Instant.now().toString()
                    appHealth = SystemHealthSnapshot("RUNNING", now, now, "Owner app process is active on this device.")
                } finally { checking = false }
            }
            return
        }
        checking = true
        scope.launch {
            try {
                val appNow = java.time.Instant.now().toString()
                appHealth = SystemHealthSnapshot("RUNNING", appNow, appNow, "Owner app process is active on this device.")
                websiteHealth = withContext(Dispatchers.IO) { SystemHealthProbe.check(PUBLIC_SITE, websiteHealth) }
                adminHealth = withContext(Dispatchers.IO) { SystemHealthProbe.check(ADMIN_PANEL, adminHealth) }
                val snapshot = withContext(Dispatchers.IO) { repository.read(token) }
                val privateSnapshot = withContext(Dispatchers.IO) { privateRepository.readAppointments(token) }
                val privateSettings = withContext(Dispatchers.IO) { privateRepository.readOwnerSettingsSnapshot(token) }
                privateSettingsJson = privateSettings.document.optJSONObject("settings")?.toString(2) ?: "{}"
                privateSettingsSha = privateSettings.sha
                privateSettingsStatus = "Private settings loaded · SHA " + privateSettings.sha.take(10)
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
                summaryState = "Live website + private data loaded"
                githubState = "Connected · public + private repositories"
                val githubNow = java.time.Instant.now().toString()
                githubHealth = SystemHealthSnapshot("CONNECTED", githubNow, githubNow, "Authenticated read succeeded for public website content, private appointments and private owner settings.")
                appHealth = SystemHealthSnapshot("RUNNING", githubNow, githubNow, "Owner app process is active; GitHub data refresh completed.")
                syncState = "Both reads successful · " + snapshot.sha.take(10) + " / " + privateSnapshot.sha.take(10)
                privateAppointmentsCount = privateSnapshot.appointments.size.toString()
                tokenPresent = true
                checkedAt = java.time.Instant.now().toString()
            } catch (e: Exception) {
                summaryState = e.message ?: "Could not load live data"
                privateSettingsSha = ""
                privateSettingsStatus = "Private settings could not be loaded. Refresh after fixing the connection."
                githubState = "Connection error"
                syncState = "Read failed"
                val failedAt = java.time.Instant.now().toString()
                githubHealth = SystemHealthSnapshot("ERROR", failedAt, githubHealth.lastSuccessfulAt, e.message ?: "Authenticated GitHub read failed.")
                checkedAt = failedAt
            } finally { checking = false }
        }
    }

    fun savePrivateSettings() {
        val token = vault.read()
        if (token.isNullOrBlank()) { privateSettingsStatus = "GitHub token required."; return }
        val expectedSha = privateSettingsSha
        if (expectedSha.isBlank()) { privateSettingsStatus = "Refresh private settings before saving."; return }
        val parsed = try { JSONObject(privateSettingsJson) } catch (e: Exception) {
            privateSettingsStatus = "Invalid JSON: " + (e.message ?: "Check the format.")
            return
        }
        checking = true
        scope.launch {
            try {
                val commit = withContext(Dispatchers.IO) {
                    privateRepository.updateOwnerSettings(token, parsed, expectedSha)
                }
                val latest = withContext(Dispatchers.IO) { privateRepository.readOwnerSettingsSnapshot(token) }
                privateSettingsJson = latest.document.optJSONObject("settings")?.toString(2) ?: "{}"
                privateSettingsSha = latest.sha
                privateSettingsStatus = "Saved to private repository · commit " + commit.take(10)
            } catch (e: Exception) {
                privateSettingsStatus = e.message ?: "Private settings save failed."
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
            Text(summaryState, color = if (summaryState == "Live website + private data loaded") SettingsDeep else SettingsMuted, fontSize = 11.sp)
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

        SettingsPanel("GITHUB OWNER CONNECTION") {
            Text("Connect one fine-grained GitHub token with Contents: Read and write access to the public website repository and the private owner-data repository. The app tests all three required data reads before saving it.", color = SettingsMuted, fontSize = 10.sp, lineHeight = 15.sp)
            OutlinedTextField(
                value = tokenDraft,
                onValueChange = { tokenDraft = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                label = { Text("GitHub fine-grained token") },
                placeholder = { Text("github_pat_…") },
                enabled = !tokenSaving
            )
            Text(tokenConnectionStatus, color = if (tokenConnectionStatus.startsWith("Verified")) Color(0xFF287A4B) else SettingsMuted, fontSize = 10.sp, lineHeight = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { connectGitHubToken() }, enabled = tokenDraft.isNotBlank() && !tokenSaving) {
                    Text(if (tokenSaving) "Verifying…" else "Verify & securely save")
                }
                if (tokenPresent) {
                    OutlinedButton(onClick = { removeGitHubToken() }, enabled = !tokenSaving) { Text("Remove token") }
                }
            }
            Text("The token is never sent to the website or JavaScript. It is encrypted at rest with an Android Keystore key and used only for GitHub API requests.", color = SettingsMuted, fontSize = 9.sp, lineHeight = 13.sp)
        }

        SettingsPanel("CONNECTIVITY & SYSTEM HEALTH") {
            HealthLine("Main Website", websiteHealth, PUBLIC_SITE)
            Divider(color = Color(0x33C99A3A))
            HealthLine("Web Admin Panel", adminHealth, ADMIN_PANEL)
            Divider(color = Color(0x33C99A3A))
            HealthLine("GitHub", githubHealth, REPOSITORY)
            Text("Actions and deployment history", color = SettingsMuted, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SmallOpenLink("Actions", ACTIONS)
                SmallOpenLink("Android builds", OWNER_APP_WORKFLOW)
                SmallOpenLink("Private data repo", PRIVATE_REPOSITORY)
            }
            Divider(color = Color(0x33C99A3A))
            HealthLine("Owner Android App", appHealth, OWNER_APP_WORKFLOW)
            Text("GitHub connection: " + if (tokenPresent) "token saved on this device" else "token not configured", color = SettingsMuted, fontSize = 10.sp)
            Text("Private appointments: " + privateAppointmentsCount, color = SettingsMuted, fontSize = 10.sp)
            Text("Last successful data sync: " + syncState, color = SettingsMuted, fontSize = 10.sp)
            Text("Latest check: " + checkedAt, color = SettingsMuted, fontSize = 9.sp)
            Text("Website and Admin are probed over HTTPS. GitHub is checked with the saved token. Checks run on demand when this screen refreshes; they are not continuous background monitoring.", color = SettingsMuted, fontSize = 10.sp, lineHeight = 15.sp)
        }

        SettingsPanel("PRIVATE OWNER SETTINGS") {
            Text("Owner-only operational settings are stored in the private repository and shared with the Web Admin. Edit the JSON object only when you know the required setting keys.", color = SettingsMuted, fontSize = 10.sp, lineHeight = 15.sp)
            OutlinedTextField(
                value = privateSettingsJson,
                onValueChange = { privateSettingsJson = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 6,
                maxLines = 12,
                label = { Text("Private settings JSON object") },
                enabled = !checking
            )
            Text(privateSettingsStatus, color = SettingsMuted, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { refreshSummary() }, enabled = !checking) { Text("Refresh") }
                Button(onClick = { savePrivateSettings() }, enabled = !checking && privateSettingsSha.isNotBlank()) { Text(if (checking) "Saving…" else "Save private settings") }
            }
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
    Surface(modifier, color = Color(0xFFF4EBD8), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, color = SettingsDeep, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(label, color = SettingsMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun HealthLine(title: String, snapshot: SystemHealthSnapshot, url: String) {
    val uriHandler = LocalUriHandler.current
    val statusColor = when (snapshot.status) {
        "CONNECTED", "RUNNING" -> Color(0xFF287A4B)
        "WARNING" -> Color(0xFF9A6B16)
        "ERROR" -> Color(0xFFB3261E)
        else -> SettingsMuted
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = SettingsDeep, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(snapshot.status, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("Checked: " + snapshot.checkedAt, color = SettingsMuted, fontSize = 9.sp)
            Text("Last successful: " + snapshot.lastSuccessfulAt, color = SettingsMuted, fontSize = 9.sp)
            Text(snapshot.detail, color = if (snapshot.status == "ERROR") Color(0xFFB3261E) else SettingsMuted, fontSize = 9.sp, lineHeight = 13.sp)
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
