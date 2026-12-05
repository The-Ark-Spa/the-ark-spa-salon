package com.thearkspa.owner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// Match the live Ark website and Web Admin: warm ivory surfaces, deep-forest text,
 // restrained antique-gold accents, and no full-screen green fill.
private val IntegrationCream = Color(0xFFFBF6E9)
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

private val WebsiteJsonSaver = Saver<JSONObject?, String>(
    save = { value -> value?.toString() ?: "" },
    restore = { value -> value.takeIf { it.isNotBlank() }?.let { JSONObject(it) } }
)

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
    val businessHours = data?.optJSONObject("businessHours") ?: JSONObject()
    val dirty = data != null && data.toString() != original

    Column(
        Modifier.fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFFFBF6E9), Color(0xFFFFFDF7), Color(0xFFF4EBD8))
                )
            )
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
                Text("WEBSITE MANAGEMENT", color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Choose one section to edit", color = IntegrationCream, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                val modules = listOf(
                    "rates" to ("Rates & Services" to "Edit service rates and durations"),
                    "offers" to ("Offers & Discounts" to "Create and manage promotions"),
                    "gallery" to ("Gallery" to "Manage website gallery image paths"),
                    "hero" to ("Hero Image & Layout" to "Adjust the Buddha hero image and responsive positioning"),
                    "brand" to ("Logo & Brand Identity" to "Edit logo reference, business name and tagline"),
                    "contact" to ("Contact, Social & Footer" to "Update contact details, social links and footer text")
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

            if (selectedSection == "rates") ArkEditorCard("RATES & PRICING", "Permanent Default Rate and temporary Manual override are separate. Switching back to Default restores the currently saved permanent rate.") {
                val groupedServices = (0 until menu.length()).mapNotNull { index ->
                    menu.optJSONObject(index)?.let { index to it }
                }.groupBy { it.second.optString("category", "Other").ifBlank { "Other" } }

                groupedServices.forEach { (category, services) ->
                    Text(category.uppercase(), color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    services.forEach { (index, item) ->
                        val permanentRate = item.optString("defaultRate").ifBlank { item.optString("rate") }
                        val manualRate = item.optString("manualRate")
                        val rateMode = item.optString("rateMode", "Default")
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F0E2)),
                            shape = MaterialTheme.shapes.medium,
                            border = androidx.compose.foundation.BorderStroke(1.dp, IntegrationBorder)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(item.optString("name"), color = Color(0xFF073F2D), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("CURRENT MODE: " + rateMode.uppercase(), color = IntegrationGold, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Text(item.optString("description"), color = IntegrationMuted, fontSize = 10.sp, lineHeight = 15.sp)
                                ArkEditorField("PERMANENT DEFAULT RATE (₹)", permanentRate, { value ->
                                    edit { data ->
                                        val service = data.optJSONArray("menu")?.optJSONObject(index) ?: return@edit
                                        savePermanentDefault(service, value.trim())
                                    }
                                })
                                ArkEditorField("TEMPORARY MANUAL RATE (₹)", manualRate, { value ->
                                    edit { data ->
                                        val service = data.optJSONArray("menu")?.optJSONObject(index) ?: return@edit
                                        saveManualRate(service, value.trim())
                                    }
                                })
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            edit { data ->
                                                val service = data.optJSONArray("menu")?.optJSONObject(index) ?: return@edit
                                                setRateMode(service, manual = false)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D5A41), contentColor = Color(0xFFFFFDF7))
                                    ) { Text("Default", fontSize = 11.sp) }
                                    Button(
                                        onClick = {
                                            if (manualRate.isNotBlank()) edit { data ->
                                                val service = data.optJSONArray("menu")?.optJSONObject(index) ?: return@edit
                                                setRateMode(service, manual = true)
                                            }
                                        },
                                        enabled = manualRate.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D5A41), contentColor = Color(0xFFFFFDF7))
                                    ) { Text("Manual", fontSize = 11.sp) }
                                }
                                ArkEditorField("DURATION", item.optString("duration"), { value ->
                                    edit { it.optJSONArray("menu")?.optJSONObject(index)?.put("duration", value.trim()) }
                                })
                            }
                        }
                    }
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

            if (selectedSection == "gallery") ArkEditorCard("3 · GALLERY", "One valid existing repository asset path or hosted image URL per line.") {
                val lines = (0 until gallery.length()).joinToString("\n") { gallery.optString(it) }
                var galleryDraft by remember(data.toString()) { mutableStateOf(lines) }
                ArkEditorField("GALLERY IMAGE PATHS", galleryDraft, { galleryDraft = it }, true)
                Button(onClick = {
                    val a = JSONArray()
                    galleryDraft.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { a.put(it) }
                    edit {
                        it.put("gallery", a)
                        it.put("galleryDefaults", JSONArray(a.toString()))
                        val lib = it.optJSONObject("galleryLibrary") ?: JSONObject()
                        lib.put("version", 1).put("maxImages", 20).put("defaults", JSONArray(a.toString()))
                        if (!lib.has("images")) lib.put("images", JSONArray())
                        it.put("galleryLibrary", lib)
                    }
                }) { Text("Apply gallery draft") }
                Text("Existing gallery images: " + gallery.length(), color = IntegrationMuted, fontSize = 10.sp)
            }

            if (selectedSection == "hero") ArkEditorCard("HERO IMAGE & LAYOUT", "Existing hosted controls: image reference, desktop/mobile crop, and positioning for each hero text/button element.") {
                ArkEditorField("HERO IMAGE PATH / URL", hero.optString("imageUrl"), { value -> edit {
                    val h = it.optJSONObject("hero") ?: JSONObject()
                    h.put("imageUrl", value.trim()).put("customImage", value.isNotBlank())
                    it.put("hero", h)
                } })
                val desk = hero.optJSONObject("desktop") ?: JSONObject()
                val mob = hero.optJSONObject("mobile") ?: JSONObject()
                ArkEditorField("DESKTOP X POSITION (0–100)", desk.optString("x", "50"), { value -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val d=h.optJSONObject("desktop")?:JSONObject(); d.put("x",value.toIntOrNull()?.coerceIn(0,100)?:50); h.put("desktop",d); it.put("hero",h) } })
                ArkEditorField("DESKTOP Y POSITION (0–100)", desk.optString("y", "50"), { value -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val d=h.optJSONObject("desktop")?:JSONObject(); d.put("y",value.toIntOrNull()?.coerceIn(0,100)?:50); h.put("desktop",d); it.put("hero",h) } })
                ArkEditorField("DESKTOP ZOOM (100–180)", desk.optString("zoom", "100"), { value -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val d=h.optJSONObject("desktop")?:JSONObject(); d.put("zoom",value.toIntOrNull()?.coerceIn(100,180)?:100); h.put("desktop",d); it.put("hero",h) } })
                ArkEditorField("MOBILE X POSITION (0–100)", mob.optString("x", "72"), { value -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val m=h.optJSONObject("mobile")?:JSONObject(); m.put("x",value.toIntOrNull()?.coerceIn(0,100)?:72); h.put("mobile",m); it.put("hero",h) } })
                ArkEditorField("MOBILE Y POSITION (0–100)", mob.optString("y", "50"), { value -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val m=h.optJSONObject("mobile")?:JSONObject(); m.put("y",value.toIntOrNull()?.coerceIn(0,100)?:50); h.put("mobile",m); it.put("hero",h) } })
                ArkEditorField("MOBILE ZOOM (100–180)", mob.optString("zoom", "100"), { value -> edit { val h=it.optJSONObject("hero")?:JSONObject(); val m=h.optJSONObject("mobile")?:JSONObject(); m.put("zoom",value.toIntOrNull()?.coerceIn(100,180)?:100); h.put("mobile",m); it.put("hero",h) } })

                val elements = hero.optJSONObject("elements") ?: JSONObject()
                val elementLabels = listOf(
                    "welcome" to "WELCOME TEXT",
                    "title" to "MAIN TITLE",
                    "tagline" to "TAGLINE",
                    "desc" to "DESCRIPTION",
                    "buttons" to "HERO BUTTONS"
                )
                elementLabels.forEach { (key, label) ->
                    val element = elements.optJSONObject(key) ?: JSONObject()
                    val desktop = element.optJSONObject("desktop") ?: JSONObject()
                    val mobile = element.optJSONObject("mobile") ?: JSONObject()
                    Text(label, color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    listOf("desktop" to desktop, "mobile" to mobile).forEach { (device, values) ->
                        Text(device.uppercase(), color = IntegrationMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        ArkEditorField("X POSITION", values.optString("x", "0"), { value -> edit {
                            val h=it.optJSONObject("hero")?:JSONObject()
                            val all=h.optJSONObject("elements")?:JSONObject()
                            val e=all.optJSONObject(key)?:JSONObject()
                            val target=e.optJSONObject(device)?:JSONObject()
                            target.put("x",value.toIntOrNull()?.coerceIn(-500,500)?:0)
                            e.put(device,target); all.put(key,e); h.put("elements",all); it.put("hero",h)
                        } })
                        ArkEditorField("Y POSITION", values.optString("y", "0"), { value -> edit {
                            val h=it.optJSONObject("hero")?:JSONObject()
                            val all=h.optJSONObject("elements")?:JSONObject()
                            val e=all.optJSONObject(key)?:JSONObject()
                            val target=e.optJSONObject(device)?:JSONObject()
                            target.put("y",value.toIntOrNull()?.coerceIn(-500,500)?:0)
                            e.put(device,target); all.put(key,e); h.put("elements",all); it.put("hero",h)
                        } })
                        ArkEditorField("SCALE (0.55–1.8)", values.optString("scale", "1"), { value -> edit {
                            val h=it.optJSONObject("hero")?:JSONObject()
                            val all=h.optJSONObject("elements")?:JSONObject()
                            val e=all.optJSONObject(key)?:JSONObject()
                            val target=e.optJSONObject(device)?:JSONObject()
                            target.put("scale",value.toDoubleOrNull()?.coerceIn(0.55,1.8)?:1.0)
                            e.put(device,target); all.put(key,e); h.put("elements",all); it.put("hero",h)
                        } })
                    }
                }
            }

            if (selectedSection == "brand") ArkEditorCard("5 · LOGO & BRAND IDENTITY", "Edit the existing logo asset reference and the brand text used by the live website. Uploading binary files directly from the app is not available in this GitHub-only workflow.") {
                ArkEditorField("LOGO PATH / URL", brand.optString("logoUrl"), { setChild("brand", "logoUrl", it) })
                ArkEditorField("BUSINESS NAME", brand.optString("name"), { setChild("brand", "name", it) })
                ArkEditorField("TAGLINE", brand.optString("tagline"), { setChild("brand", "tagline", it) })
            }

            if (selectedSection == "contact") ArkEditorCard("6 · CONTACT, SOCIAL & FOOTER", "Updates the matching fields consumed by the existing public website.") {
                ArkEditorField("PHONE (10 DIGITS)", data.optString("phone"), { setTop("phone", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("WHATSAPP (10 DIGITS)", data.optString("whatsapp"), { setTop("whatsapp", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("ADDRESS", data.optString("address"), { setTop("address", it) }, true)
                ArkEditorField("OPENING DAYS", businessHours.optString("days", "Daily"), { setChild("businessHours", "days", it) })
                ArkEditorField("OPENING TIME", businessHours.optString("openingTime", "11:00 AM"), { setChild("businessHours", "openingTime", it) })
                ArkEditorField("CLOSING TIME", businessHours.optString("closingTime", "9:00 PM"), { setChild("businessHours", "closingTime", it) })
                for (key in listOf("instagram", "facebook", "youtube", "x")) {
                    ArkEditorField(key.uppercase() + " URL", social.optString(key), { setChild("social", key, it) })
                }
            }

            ArkEditorCard("PUBLISH CHANGES", "Only the single content JSON file is in scope for this app.") {
                Text(if (dirty) "UNPUBLISHED DRAFT CHANGES" else "NO UNSAVED CHANGES", color = if (dirty) IntegrationGold else IntegrationMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Button(onClick = { confirmPublish = true }, enabled = connected && dirty && !busy && sha != null,
                    colors = ButtonDefaults.buttonColors(containerColor = IntegrationGold, contentColor = Color(0xFF17251D))) {
                    Text("Review & publish website")
                }
                Text("Website HTML, CSS, JavaScript, Web Admin, appointment settings and other files are not written by this app.", color = IntegrationMuted, fontSize = 10.sp)
            }
        }

        Surface(color = Color(0xFF092D20), shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = IntegrationCream, fontSize = 11.sp)
        }
    }
}
