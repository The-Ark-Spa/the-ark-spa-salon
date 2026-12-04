package com.thearkspa.owner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import coil.compose.AsyncImage
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Match the live Ark website and Web Admin: warm ivory surfaces, deep-forest text,
 // restrained antique-gold accents, and no full-screen green fill.
private val IntegrationCream = Color(0xFF173D32)
private val IntegrationGold = Color(0xFF9A7022)
private val IntegrationMuted = Color(0xFF65716B)
private val IntegrationPanel = Color(0xFFFFFDF7)
private val IntegrationBorder = Color(0x59C99A3A)

@Composable
private fun ArkEditorField(label: String, value: String, onValueChange: (String) -> Unit, multiline: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(),
            minLines = if (multiline) 3 else 1, maxLines = if (multiline) 5 else 1, singleLine = !multiline)
    }
}

@Composable
private fun ArkEditorCard(title: String, subtitle: String = "", content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = IntegrationPanel),
        shape = MaterialTheme.shapes.large,
        border = androidx.compose.foundation.BorderStroke(1.dp, IntegrationBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, color = IntegrationGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, color = IntegrationMuted, fontSize = 11.sp)
            content()
        }
    }
}

private fun arkWebsiteAssetUrl(path: String): String {
    if (path.startsWith("https://") || path.startsWith("http://")) return path
    return "https://raw.githubusercontent.com/The-Ark-Spa/the-ark-spa-salon/main/" + path.removePrefix("/")
}

private val WebsiteJsonSaver = Saver<JSONObject?, String>(
    save = { value -> value?.toString() ?: "" },
    restore = { value -> value.takeIf { it.isNotBlank() }?.let { JSONObject(it) } }
)

private data class ArkSystemHealth(val name: String, val state: String, val detail: String, val lastSuccessfulSync: String? = null)

private val ArkSystemHealthSaver = Saver<List<ArkSystemHealth>, String>(
    save = { rows ->
        JSONArray().apply {
            rows.forEach { row ->
                put(JSONObject().put("name", row.name).put("state", row.state)
                    .put("detail", row.detail).put("lastSuccessfulSync", row.lastSuccessfulSync ?: ""))
            }
        }.toString()
    },
    restore = { raw ->
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { row ->
                ArkSystemHealth(row.optString("name"), row.optString("state"), row.optString("detail"),
                    row.optString("lastSuccessfulSync").takeIf { it.isNotBlank() })
            }
        }
    }
)

private const val ArkPublicWebsiteUrl = "https://the-ark-spa.github.io/the-ark-spa-salon/"
private const val ArkWebAdminUrl = "https://the-ark-spa.github.io/the-ark-spa-salon/admin.html"

@Throws(Exception::class)
private fun checkArkEndpoint(url: String): ArkSystemHealth {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        instanceFollowRedirects = true
        setRequestProperty("Cache-Control", "no-cache")
    }
    return try {
        val code = connection.responseCode
        if (code in 200..399) ArkSystemHealth(url, "Connected", "HTTP $code")
        else ArkSystemHealth(url, "Error", "HTTP $code")
    } finally {
        connection.disconnect()
    }
}

@Composable
internal fun WebsiteIntegrationScreen(initialSection: String? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var hasToken by remember { mutableStateOf(vault.hasToken()) }
    var root by rememberSaveable(stateSaver = WebsiteJsonSaver) { mutableStateOf<JSONObject?>(null) }
    var original by rememberSaveable { mutableStateOf("") }
    var sha by rememberSaveable { mutableStateOf<String?>(null) }
    var status by rememberSaveable { mutableStateOf("Connect to GitHub and load the real website data to begin.") }
    var busy by remember { mutableStateOf(false) }
    var connected by rememberSaveable { mutableStateOf(false) }
    var confirmPublish by remember { mutableStateOf(false) }
    var selectedSection by rememberSaveable { mutableStateOf(initialSection) }
    var healthRows by rememberSaveable(stateSaver = ArkSystemHealthSaver) { mutableStateOf(listOf(
        ArkSystemHealth("Main Website", "Not checked", "Tap Check systems to verify the live page."),
        ArkSystemHealth("Web Admin Panel", "Not checked", "Tap Check systems to verify the admin page."),
        ArkSystemHealth("GitHub", "Not checked", "Requires the saved repository token."),
        ArkSystemHealth("Owner Android App", "Connected", "This app screen is active on this device.")
    )) }
    var healthCheckedAt by rememberSaveable { mutableStateOf("Not checked yet") }
    var healthChecking by remember { mutableStateOf(false) }

    fun edit(block: (JSONObject) -> Unit) {
        val current = root ?: return
        val copy = JSONObject(current.toString())
        block(copy)
        root = copy
    }
    fun setTop(key: String, value: String) = edit { it.put(key, value) }
    fun setChild(parent: String, key: String, value: String) = edit {
        val child = it.optJSONObject(parent) ?: JSONObject()
        child.put(key, value)
        it.put(parent, child)
    }
    fun load() {
        val credential = vault.read()
        if (credential.isNullOrBlank()) { status = "Save the GitHub token first."; return }
        busy = true
        scope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) { repository.read(credential) }
                root = JSONObject(snapshot.content)
                original = JSONObject(snapshot.content).toString()
                sha = snapshot.sha
                connected = true
                status = "Loaded latest website data from main. Edits are drafts until published."
            } catch (e: Exception) {
                connected = false
                status = e.message ?: "Could not load website data."
            } finally { busy = false }
        }
    }
    fun checkSystems() {
        if (healthChecking) return
        healthChecking = true
        scope.launch {
            val results = withContext(Dispatchers.IO) {
                val website = runCatching { checkArkEndpoint(ArkPublicWebsiteUrl) }
                    .getOrElse { ArkSystemHealth("Main Website", "Error", it.message ?: "Connection failed") }
                val admin = runCatching { checkArkEndpoint(ArkWebAdminUrl) }
                    .getOrElse { ArkSystemHealth("Web Admin Panel", "Error", it.message ?: "Connection failed") }
                val credential = vault.read()
                val github = if (credential.isNullOrBlank()) {
                    ArkSystemHealth("GitHub", "Warning", "No GitHub token saved in Settings.")
                } else {
                    runCatching {
                        repository.read(credential)
                        ArkSystemHealth("GitHub", "Connected", "Authenticated repository read succeeded.")
                    }.getOrElse {
                        ArkSystemHealth("GitHub", "Error", it.message ?: "Repository check failed")
                    }
                }
                listOf(
                    website.copy(name = "Main Website"),
                    admin.copy(name = "Web Admin Panel"),
                    github,
                    ArkSystemHealth("Owner Android App", "Connected", "App is active · version " + runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
                    }.getOrDefault("unknown"))
                )
            }
            val checkedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            val previousSuccess = healthRows.associate { it.name to it.lastSuccessfulSync }
            healthRows = results.map { row ->
                row.copy(lastSuccessfulSync = if (row.state == "Connected") checkedAt else previousSuccess[row.name])
            }
            healthCheckedAt = checkedAt
            healthChecking = false
        }
    }

    fun addOffer(type: String) {
        edit { data ->
            val old = data.optJSONArray("offers") ?: JSONArray()
            val next = JSONArray()
            for (i in 0 until old.length()) if (old.optJSONObject(i)?.optString("type") != type) next.put(old.get(i))
            val item = JSONObject().put("type", type).put("title", if (type == "percentage") "Discount" else "Special Offer")
                .put("description", "").put("active", false).put("scopeType", "all").put("category", "")
                .put("serviceNames", JSONArray())
            if (type == "percentage") item.put("percent", 10) else item.put("rate", 999).put("duration", "60 Minutes")
            next.put(item)
            data.put("offers", next)
        }
    }

    if (confirmPublish) AlertDialog(
        onDismissRequest = { confirmPublish = false },
        title = { Text("Publish website changes?") },
        text = { Text("This publishes only data/site-content.json to main. Website HTML, CSS, JavaScript and the existing Web Admin are not changed.") },
        confirmButton = {
            TextButton(onClick = {
                confirmPublish = false
                val credential = vault.read()
                val current = root
                val currentSha = sha
                if (credential.isNullOrBlank() || current == null || currentSha.isNullOrBlank()) {
                    status = "Reload the website data before publishing."
                    return@TextButton
                }
                busy = true
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) { repository.publish(credential, current.toString(2), currentSha) }
                        root = JSONObject(result.content)
                        original = JSONObject(result.content).toString()
                        sha = result.sha
                        status = "GitHub confirmed commit " + (result.commit?.take(7) ?: "created") + "."
                    } catch (e: Exception) {
                        status = e.message ?: "Publish failed; no success was reported."
                    } finally { busy = false }
                }
            }) { Text("Confirm publish") }
        },
        dismissButton = { TextButton(onClick = { confirmPublish = false }) { Text("Cancel") } }
    )

    LaunchedEffect(hasToken) { if (hasToken && root == null && !busy) load() }

    val data = root
    val menu = data?.optJSONArray("menu") ?: JSONArray()
    val offers = data?.optJSONArray("offers") ?: JSONArray()
    val gallery = data?.optJSONArray("gallery") ?: JSONArray()
    val brand = data?.optJSONObject("brand") ?: JSONObject()
    val hero = data?.optJSONObject("hero") ?: JSONObject()
    val social = data?.optJSONObject("social") ?: JSONObject()
    val footer = data?.optJSONObject("footer") ?: JSONObject()
    val dirty = data != null && data.toString() != original

    Column(
        Modifier.fillMaxSize()
            .then(rememberArkPremiumBackdrop())
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (data == null) {
            ArkEditorCard("GITHUB CONNECTION REQUIRED", "Save the GitHub token once in Settings. This screen will load the latest website data automatically.") {
                Text(if (busy) "Loading website data…" else status, color = IntegrationMuted, fontSize = 12.sp)
                Button(onClick = { load() }, enabled = hasToken && !busy) { Text("Refresh website data") }
            }
        } else {
            if (selectedSection == null) {
                Text("MANAGEMENT OVERVIEW", color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Your business at a glance", color = IntegrationCream, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                ArkEditorCard("MANAGEMENT SUMMARY", "Live counts from the latest data loaded from the authorized GitHub repository.") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("THERAPIES & SERVICES", color = IntegrationGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(menu.length().toString(), color = IntegrationCream, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("OFFERS", color = IntegrationGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(offers.length().toString(), color = IntegrationCream, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("GALLERY", color = IntegrationGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(gallery.length().toString(), color = IntegrationCream, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Active offers: " + (0 until offers.length()).count { offers.optJSONObject(it)?.optBoolean("active") == true },
                        color = IntegrationMuted, fontSize = 11.sp)
                }
                ArkEditorCard("CONNECTIVITY & SYSTEM HEALTH", "On-demand checks for the public website, Web Admin, GitHub and this owner app.") {
                    Text("Last checked: $healthCheckedAt", color = IntegrationMuted, fontSize = 10.sp)
                    healthRows.forEach { row ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(row.name, color = IntegrationCream, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text(row.state.uppercase(), color = when (row.state) {
                                    "Connected", "Running" -> Color(0xFF4C9B69)
                                    "Error" -> Color(0xFFD46A55)
                                    else -> IntegrationGold
                                }, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                            Text(row.detail, color = IntegrationMuted, fontSize = 10.sp)
                            Text("Last successful: " + (row.lastSuccessfulSync ?: "Not yet"), color = IntegrationMuted, fontSize = 9.sp)
                        }
                        Divider(color = IntegrationBorder)
                    }
                    Button(onClick = { checkSystems() }, enabled = !healthChecking) {
                        Text(if (healthChecking) "Checking systems…" else "Check systems")
                    }
                }
                Text("WEBSITE MANAGEMENT", color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Choose one section to edit", color = IntegrationCream, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                val modules = listOf(
                    "rates" to ("Rates & Services" to "Edit service rates and durations"),
                    "offers" to ("Offers & Discounts" to "Create and manage promotions"),
                    "gallery" to ("Gallery & Media" to "Manage website gallery images"),
                    "hero" to ("Hero Image & Layout" to "Adjust the Buddha hero image and responsive positioning"),
                    "brand" to ("Logo & Brand Identity" to "Edit logo reference, business name and tagline"),
                    "contact" to ("Contact, Social & Footer" to "Update contact details, social links and footer text"),
                    "content" to ("Website Content" to "Manage website content and opening / closing hours"),
                    "forms" to ("Forms Management" to "Manage the existing Contact and Booking form settings")
                )
                modules.forEach { (key, details) ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedSection = key },
                        colors = CardDefaults.cardColors(containerColor = IntegrationPanel),
                        shape = MaterialTheme.shapes.large,
                        border = androidx.compose.foundation.BorderStroke(1.dp, IntegrationBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(details.first, color = IntegrationGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(details.second, color = IntegrationMuted, fontSize = 11.sp)
                        }
                    }
                }
            } else {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    TextButton(onClick = { selectedSection = null }) { Text("← All management sections", color = IntegrationGold) }
                    Spacer(Modifier.weight(1f))
                    Text(if (dirty) "DRAFT" else "SAVED", color = if (dirty) IntegrationGold else IntegrationMuted, fontSize = 10.sp)
                }
            }

            if (selectedSection == "rates") ArkEditorCard("1 · RATES & SERVICES", "Permanent Default Rate and temporary Manual override are separate. Switching back to Default restores the currently saved permanent rate.") {
                for (i in 0 until menu.length()) {
                    val item = menu.optJSONObject(i) ?: continue
                    val permanentRate = item.optString("defaultRate").ifBlank { item.optString("rate") }
                    val manualRate = item.optString("manualRate")
                    val rateMode = item.optString("rateMode", "Default")
                    Text(item.optString("name") + " · " + item.optString("category"), color = IntegrationCream, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text("CURRENT MODE: " + rateMode.uppercase(), color = IntegrationGold, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    ArkEditorField("THERAPY / SERVICE NAME", item.optString("name"), { v -> edit { it.optJSONArray("menu")?.optJSONObject(i)?.put("name", v) } })
                    ArkEditorField("CATEGORY", item.optString("category"), { v -> edit { it.optJSONArray("menu")?.optJSONObject(i)?.put("category", v) } })
                    ArkEditorField("DESCRIPTION / DETAILS", item.optString("description"), { v -> edit { it.optJSONArray("menu")?.optJSONObject(i)?.put("description", v) } }, true)
                    ArkEditorField("PERMANENT DEFAULT RATE (₹)", permanentRate, { v ->
                        edit { data ->
                            val service = data.optJSONArray("menu")?.optJSONObject(i) ?: return@edit
                            savePermanentDefault(service, v)
                        }
                    })
                    ArkEditorField("TEMPORARY MANUAL RATE (₹)", manualRate, { v ->
                        edit { data ->
                            val service = data.optJSONArray("menu")?.optJSONObject(i) ?: return@edit
                            saveManualRate(service, v)
                        }
                    })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                edit { data ->
                                    val service = data.optJSONArray("menu")?.optJSONObject(i) ?: return@edit
                                    setRateMode(service, manual = false)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D5A41), contentColor = Color(0xFFFFFDF7))
                        ) { Text("Default", fontSize = 11.sp) }
                        Button(
                            onClick = {
                                if (manualRate.isNotBlank()) edit { data ->
                                    val service = data.optJSONArray("menu")?.optJSONObject(i) ?: return@edit
                                    setRateMode(service, manual = true)
                                }
                            },
                            enabled = manualRate.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D5A41), contentColor = Color(0xFFFFFDF7))
                        ) { Text("Manual", fontSize = 11.sp) }
                    }
                    ArkEditorField("DURATION", item.optString("duration"), { v -> edit { it.optJSONArray("menu")?.optJSONObject(i)?.put("duration", v) } })
                    Divider(color = IntegrationBorder)
                }
            }

            if (selectedSection == "offers") ArkEditorCard("2 · OFFERS & DISCOUNTS", "Existing website offer types, scopes and activation behaviour are preserved.") {
                for (i in 0 until offers.length()) {
                    val offer = offers.optJSONObject(i) ?: continue
                    val type = offer.optString("type")
                    Text(if (type == "percentage") "PERCENTAGE DISCOUNT" else "SPECIAL OFFER", color = IntegrationGold, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    ArkEditorField("TITLE", offer.optString("title"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("title", v) } })
                    ArkEditorField("DESCRIPTION", offer.optString("description"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("description", v) } }, true)
                    if (type == "percentage") {
                        ArkEditorField("PERCENT (1–100)", offer.optString("percent", "10"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("percent", v.toIntOrNull()?.coerceIn(1,100) ?: 10) } })
                    } else {
                        ArkEditorField("PRICE (₹)", offer.optString("rate"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("rate", v.toDoubleOrNull() ?: 0.0) } })
                        ArkEditorField("DURATION", offer.optString("duration"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("duration", v) } })
                    }
                    ArkEditorField("SCOPE (all / category / services)", offer.optString("scopeType", "all"), { v ->
                        val safe = if (v in listOf("all", "category", "services")) v else "all"
                        edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("scopeType", safe) }
                    })
                    ArkEditorField("CATEGORY", offer.optString("category"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("category", v) } })
                    val names = offer.optJSONArray("serviceNames") ?: JSONArray()
                    ArkEditorField("SERVICE NAMES (comma-separated)", (0 until names.length()).joinToString(", ") { names.optString(it) }, { v ->
                        val a = JSONArray()
                        v.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { a.put(it) }
                        edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("serviceNames", a) }
                    })
                    Row {
                        Text("Active on website", color = IntegrationCream, fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        Switch(checked = offer.optBoolean("active"), onCheckedChange = { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("active", v) } })
                    }
                    TextButton(onClick = { edit { d ->
                        val a = d.optJSONArray("offers") ?: JSONArray()
                        val b = JSONArray()
                        for (n in 0 until a.length()) if (n != i) b.put(a.get(n))
                        d.put("offers", b)
                    } }) { Text("Remove offer", color = Color(0xFFFFA7A7)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { addOffer("percentage") }) { Text("Add discount") }
                    Button(onClick = { addOffer("special") }) { Text("Add special") }
                }
            }

            if (selectedSection == "gallery") ArkEditorCard("3 · GALLERY & MEDIA", "Manage the existing website gallery image paths and preserve the original defaults.") {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (i in 0 until minOf(gallery.length(), 5)) {
                        AsyncImage(
                            model = arkWebsiteAssetUrl(gallery.optString(i)),
                            contentDescription = "Gallery image ${i + 1}",
                            modifier = Modifier.size(58.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                val lines = (0 until gallery.length()).joinToString("\n") { gallery.optString(it) }
                var galleryDraft by remember(data.toString()) { mutableStateOf(lines) }
                ArkEditorField("GALLERY IMAGE PATHS", galleryDraft, { galleryDraft = it }, true)
                Button(onClick = {
                    val a = JSONArray()
                    galleryDraft.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { a.put(it) }
                    edit {
                        val savedDefaults = it.optJSONArray("galleryDefaults")
                            ?: JSONArray((it.optJSONArray("gallery") ?: JSONArray()).toString())
                        it.put("galleryDefaults", savedDefaults)
                        it.put("gallery", a)
                        val lib = it.optJSONObject("galleryLibrary") ?: JSONObject()
                        lib.put("version", 1).put("maxImages", 20)
                        if (!lib.has("defaults")) lib.put("defaults", JSONArray(savedDefaults.toString()))
                        if (!lib.has("images")) lib.put("images", JSONArray())
                        it.put("galleryLibrary", lib)
                    }
                }) { Text("Save Gallery") }
                OutlinedButton(onClick = {
                    val defaults = data.optJSONArray("galleryDefaults") ?: JSONArray()
                    edit { it.put("gallery", JSONArray(defaults.toString())) }
                }) { Text("Restore Original Gallery") }
                Text("Existing gallery images: " + gallery.length(), color = IntegrationMuted, fontSize = 10.sp)
            }

            if (selectedSection == "hero") ArkEditorCard("4 · HERO IMAGE & LAYOUT", "Edit the existing Buddha hero image reference and responsive crop settings. Binary image upload is not available in this server-free GitHub-only build.") {
                AsyncImage(
                    model = arkWebsiteAssetUrl(hero.optString("imageUrl")),
                    contentDescription = "Current Buddha hero image",
                    modifier = Modifier.fillMaxWidth().height(154.dp),
                    contentScale = ContentScale.Crop
                )
                ArkEditorField("HERO IMAGE PATH / URL", hero.optString("imageUrl"), { v -> edit {
                    val h = it.optJSONObject("hero") ?: JSONObject()
                    h.put("imageUrl", v).put("customImage", v.isNotBlank())
                    it.put("hero", h)
                } })
                val desk = hero.optJSONObject("desktop") ?: JSONObject()
                val mob = hero.optJSONObject("mobile") ?: JSONObject()
                ArkEditorField("DESKTOP X POSITION (0–100)", desk.optString("x", "50"), { v -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val d=h.optJSONObject("desktop")?:JSONObject(); d.put("x",v.toIntOrNull()?.coerceIn(0,100)?:50); h.put("desktop",d); it.put("hero",h) } })
                ArkEditorField("DESKTOP Y POSITION (0–100)", desk.optString("y", "50"), { v -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val d=h.optJSONObject("desktop")?:JSONObject(); d.put("y",v.toIntOrNull()?.coerceIn(0,100)?:50); h.put("desktop",d); it.put("hero",h) } })
                ArkEditorField("DESKTOP ZOOM (100–180)", desk.optString("zoom", "100"), { v -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val d=h.optJSONObject("desktop")?:JSONObject(); d.put("zoom",v.toIntOrNull()?.coerceIn(100,180)?:100); h.put("desktop",d); it.put("hero",h) } })
                ArkEditorField("MOBILE X POSITION (0–100)", mob.optString("x", "72"), { v -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val m=h.optJSONObject("mobile")?:JSONObject(); m.put("x",v.toIntOrNull()?.coerceIn(0,100)?:72); h.put("mobile",m); it.put("hero",h) } })
                ArkEditorField("MOBILE Y POSITION (0–100)", mob.optString("y", "50"), { v -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val m=h.optJSONObject("mobile")?:JSONObject(); m.put("y",v.toIntOrNull()?.coerceIn(0,100)?:50); h.put("mobile",m); it.put("hero",h) } })
                ArkEditorField("MOBILE ZOOM (100–180)", mob.optString("zoom", "100"), { v -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val m=h.optJSONObject("mobile")?:JSONObject(); m.put("zoom",v.toIntOrNull()?.coerceIn(100,180)?:100); h.put("mobile",m); it.put("hero",h) } })
            }

            if (selectedSection == "brand") ArkEditorCard("5 · LOGO & BRAND IDENTITY", "Edit the existing logo asset reference and the brand text used by the live website. Uploading binary files directly from the app is not available in this GitHub-only workflow.") {
                AsyncImage(
                    model = arkWebsiteAssetUrl(brand.optString("logoUrl")),
                    contentDescription = "Current Ark Spa logo",
                    modifier = Modifier.size(112.dp),
                    contentScale = ContentScale.Fit
                )
                ArkEditorField("LOGO PATH / URL", brand.optString("logoUrl"), { setChild("brand", "logoUrl", it) })
                ArkEditorField("BUSINESS NAME", brand.optString("name"), { setChild("brand", "name", it) })
                ArkEditorField("TAGLINE", brand.optString("tagline"), { setChild("brand", "tagline", it) })
            }

            if (selectedSection == "contact") ArkEditorCard("6 · CONTACT, SOCIAL & FOOTER", "Updates the matching fields consumed by the existing public website.") {
                ArkEditorField("PHONE (10 DIGITS)", data.optString("phone"), { setTop("phone", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("WHATSAPP (10 DIGITS)", data.optString("whatsapp"), { setTop("whatsapp", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("ADDRESS", data.optString("address"), { setTop("address", it) }, true)
                for (key in listOf("instagram", "facebook", "youtube", "x")) {
                    ArkEditorField(key.uppercase() + " URL", social.optString(key), { setChild("social", key, it) })
                }
                ArkEditorField("FOOTER ABOUT", footer.optString("about"), { setChild("footer", "about", it) }, true)
                ArkEditorField("FOOTER COPYRIGHT", footer.optString("copyright"), { setChild("footer", "copyright", it) })
            }

            if (selectedSection == "content") ArkEditorCard("7 · WEBSITE CONTENT", "Edit the existing website text and the business opening / closing times.") {
                val footerData = data.optJSONObject("footer") ?: JSONObject()
                ArkEditorField("ABOUT US / FOOTER INTRO", footerData.optString("about"), { setChild("footer", "about", it) }, true)
                ArkEditorField("OPENING TIME", data.optString("openingTime"), { setTop("openingTime", it) })
                ArkEditorField("CLOSING TIME", data.optString("closingTime"), { setTop("closingTime", it) })
                ArkEditorField("FOOTER COPYRIGHT", footerData.optString("copyright"), { setChild("footer", "copyright", it) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val base = runCatching { JSONObject(original) }.getOrNull()
                        edit { d ->
                            val oldFooter = base?.optJSONObject("footer")
                            if (oldFooter != null) d.put("footer", JSONObject(oldFooter.toString())) else d.remove("footer")
                            listOf("openingTime", "closingTime").forEach { key ->
                                if (base?.has(key) == true) d.put(key, base.get(key)) else d.remove(key)
                            }
                        }
                    }) { Text("Reset") }
                    Button(onClick = { status = "Website content saved as an app draft. Publish to write the GitHub content file." }) { Text("Save Content") }
                }
            }

            if (selectedSection == "forms") ArkEditorCard("8 · FORMS MANAGEMENT", "Manage the existing Contact Form and Booking Form settings. Booking mode itself remains only in the Booking tab.") {
                val forms = data.optJSONObject("forms") ?: JSONObject()
                val contactForm = forms.optJSONObject("contact") ?: JSONObject()
                val bookingForm = forms.optJSONObject("booking") ?: JSONObject()
                Text("CONTACT FORM", color = IntegrationGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                ArkEditorField("FORM TITLE", contactForm.optString("title", "Get in Touch"), { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val c=f.optJSONObject("contact")?:JSONObject(); c.put("title",v); f.put("contact",c); d.put("forms",f) } })
                ArkEditorField("FIELD LABELS (one per line)", (contactForm.optJSONArray("fields") ?: JSONArray(listOf("Name *","Email *","Message *"))).let { a -> (0 until a.length()).joinToString("\n") { a.optString(it) } }, { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val c=f.optJSONObject("contact")?:JSONObject(); c.put("fields", JSONArray().also { a -> v.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { a.put(it) } }); f.put("contact",c); d.put("forms",f) } }, true)
                ArkEditorField("SUBMIT BUTTON TEXT", contactForm.optString("submitText", "Send Message"), { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val c=f.optJSONObject("contact")?:JSONObject(); c.put("submitText",v); f.put("contact",c); d.put("forms",f) } })
                ArkEditorField("SUCCESS MESSAGE", contactForm.optString("successMessage", "Thank you! We will contact you soon."), { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val c=f.optJSONObject("contact")?:JSONObject(); c.put("successMessage",v); f.put("contact",c); d.put("forms",f) } }, true)
                Divider(color = IntegrationBorder)
                Text("BOOKING FORM", color = IntegrationGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                ArkEditorField("FORM TITLE", bookingForm.optString("title", "Book an Appointment"), { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val b=f.optJSONObject("booking")?:JSONObject(); b.put("title",v); f.put("booking",b); d.put("forms",f) } })
                ArkEditorField("FIELD LABELS (one per line)", (bookingForm.optJSONArray("fields") ?: JSONArray(listOf("Name *","Phone *","Therapy *","Date *","Time *"))).let { a -> (0 until a.length()).joinToString("\n") { a.optString(it) } }, { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val b=f.optJSONObject("booking")?:JSONObject(); b.put("fields", JSONArray().also { a -> v.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { a.put(it) } }); f.put("booking",b); d.put("forms",f) } }, true)
                ArkEditorField("SUBMIT BUTTON TEXT", bookingForm.optString("submitText", "Send Booking Request"), { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val b=f.optJSONObject("booking")?:JSONObject(); b.put("submitText",v); f.put("booking",b); d.put("forms",f) } })
                ArkEditorField("SUCCESS MESSAGE", bookingForm.optString("successMessage", "Your request will be sent via WhatsApp."), { v -> edit { d -> val f=d.optJSONObject("forms")?:JSONObject(); val b=f.optJSONObject("booking")?:JSONObject(); b.put("successMessage",v); f.put("booking",b); d.put("forms",f) } }, true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val base = runCatching { JSONObject(original) }.getOrNull()
                        edit { d ->
                            val oldForms = base?.optJSONObject("forms")
                            if (oldForms != null) d.put("forms", JSONObject(oldForms.toString())) else d.remove("forms")
                        }
                    }) { Text("Reset") }
                    Button(onClick = { status = "Form settings saved as an app draft. Publish to write the GitHub content file." }) { Text("Save Form") }
                }
            }

            ArkEditorCard("PUBLISH CHANGES", "Only the single content JSON file is in scope for this app.") {
                Text(if (dirty) "UNPUBLISHED DRAFT CHANGES" else "NO UNSAVED CHANGES", color = if (dirty) IntegrationGold else IntegrationMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Button(onClick = { confirmPublish = true }, enabled = connected && dirty && !busy && sha != null,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D5A41), contentColor = Color(0xFFFFFDF7))) {
                    Text("Review & publish website")
                }
                Text("Website HTML, CSS, JavaScript, Web Admin, appointment settings and other files are not written by this app.", color = IntegrationMuted, fontSize = 10.sp)
            }
        }

        Surface(color = Color(0xFF092D20), shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = Color(0xFFFFFDF7), fontSize = 11.sp)
        }
    }
}
