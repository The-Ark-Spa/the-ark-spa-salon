package com.thearkspa.owner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
private val IntegrationCream = Color(0xFFD6CBB9)
private val IntegrationGold = Color(0xFF9A7022)
private val IntegrationMuted = Color(0xFF65716B)
private val IntegrationPanel = Color(0xFFD9CEBC)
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

@Composable
internal fun WebsiteIntegrationScreen(initialSection: String? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vault = remember { GitHubTokenVault(context.applicationContext) }
    val repository = remember { GitHubWebsiteRepository() }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var hasToken by remember { mutableStateOf(vault.hasToken()) }
    var root by remember { mutableStateOf<JSONObject?>(null) }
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
                val normalized = JSONObject(snapshot.content)
                val hours = normalized.optJSONObject("hours") ?: JSONObject()
                if (hours.optString("open").isBlank()) hours.put("open", "11:00 AM")
                if (hours.optString("close").isBlank()) hours.put("close", "9:00 PM")
                normalized.put("hours", hours)
                val services = normalized.optJSONArray("menu") ?: JSONArray()
                for (i in 0 until services.length()) {
                    val service = services.optJSONObject(i) ?: continue
                    val currentRate = service.optString("rate")
                    if (!service.has("defaultRate") || service.optString("defaultRate").isBlank()) {
                        service.put("defaultRate", currentRate)
                    }
                    if (!service.has("manualRate")) service.put("manualRate", "")
                    if (!service.has("manualEnabled")) service.put("manualEnabled", false)
                    if (service.optBoolean("manualEnabled", false) && service.optString("manualRate").isNotBlank()) {
                        service.put("rate", service.optString("manualRate"))
                    } else {
                        service.put("rate", service.optString("defaultRate"))
                    }
                }
                root = normalized
                original = normalized.toString()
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
    val dirty = data != null && data.toString() != original

    Column(
        Modifier.fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFFD2C6B3), Color(0xFFD9CEBC), Color(0xFFC7BAA6))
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
                Text("Choose one section to edit", color = Color(0xFF073F2D), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                val modules = listOf(
                    "rates" to ("Rates & Services" to "Edit service rates and durations"),
                    "offers" to ("Offers & Discounts" to "Create and manage promotions"),
                    "gallery" to ("Gallery" to "Manage website gallery image paths"),
                    "hero" to ("Hero Image & Layout" to "Adjust the Buddha hero image and responsive positioning"),
                    "brand" to ("Logo & Brand Identity" to "Edit logo reference, business name and tagline"),
                    "footer" to ("Footer Content" to "Edit the website footer description and copyright line"),
                    "contact" to ("Contact & Social" to "Update phone, WhatsApp, address and social links"),
                    "hours" to ("Opening & Closing Hours" to "Set the public website opening and closing time")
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

            if (selectedSection == "rates") ArkEditorCard("RATES & PRICING", "Edit the permanent Default Rate or enable a temporary Manual Rate. Turning Manual off always restores the currently saved Default Rate. Service names and descriptions remain unchanged.") {
                val groupedServices = (0 until menu.length()).mapNotNull { index ->
                    menu.optJSONObject(index)?.let { index to it }
                }.groupBy { it.second.optString("category", "Other").ifBlank { "Other" } }

                groupedServices.forEach { (category, services) ->
                    Text(category.uppercase(), color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    services.forEach { (index, item) ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFCFC3B1)),
                            shape = MaterialTheme.shapes.medium,
                            border = androidx.compose.foundation.BorderStroke(1.dp, IntegrationBorder)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(item.optString("name"), color = Color(0xFF073F2D), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(item.optString("description"), color = IntegrationMuted, fontSize = 10.sp, lineHeight = 15.sp)
                                val baselineRate = item.optString("defaultRate").ifBlank { item.optString("rate") }
                                val manualRate = item.optString("manualRate")
                                val manualEnabled = item.optBoolean("manualEnabled", false)
                                ArkEditorField("PERMANENT DEFAULT RATE", baselineRate, { value ->
                                    edit {
                                        val service = it.optJSONArray("menu")?.optJSONObject(index) ?: return@edit
                                        service.put("defaultRate", value.trim())
                                        if (!service.optBoolean("manualEnabled", false)) service.put("rate", value.trim())
                                    }
                                })
                                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("MANUAL RATE OVERRIDE", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text("Temporary price only. Turning it off restores the saved Default Rate.", color = IntegrationMuted, fontSize = 10.sp)
                                    }
                                    Switch(
                                        checked = manualEnabled,
                                        onCheckedChange = { enabled ->
                                            edit {
                                                val service = it.optJSONArray("menu")?.optJSONObject(index) ?: return@edit
                                                val savedDefault = service.optString("defaultRate").ifBlank { service.optString("rate") }
                                                val savedManual = service.optString("manualRate").ifBlank { savedDefault }
                                                service.put("manualEnabled", enabled)
                                                if (enabled) {
                                                    service.put("manualRate", savedManual)
                                                    service.put("rate", savedManual)
                                                } else {
                                                    service.put("rate", savedDefault)
                                                }
                                            }
                                        }
                                    )
                                }
                                if (manualEnabled) {
                                    ArkEditorField("TEMPORARY MANUAL RATE", manualRate, { value ->
                                        edit {
                                            val service = it.optJSONArray("menu")?.optJSONObject(index) ?: return@edit
                                            service.put("manualRate", value.trim())
                                            if (service.optBoolean("manualEnabled", false)) service.put("rate", value.trim())
                                        }
                                    })
                                }
                                Text("CURRENT WEBSITE RATE: " + item.optString("rate"), color = IntegrationMuted, fontSize = 10.sp)
                                ArkEditorField("DURATION", item.optString("duration"), { value ->
                                    edit { it.optJSONArray("menu")?.optJSONObject(index)?.put("duration", value.trim()) }
                                })
                            }
                        }
                    }
                }
            }

            if (selectedSection == "offers") ArkEditorCard("OFFERS & DISCOUNTS", "Discount and Special Offer are independent. Choose a category, then select the exact therapies that should receive the offer. Saving edits keeps the current live state; Apply and Deactivate control visibility.") {
                val categoryNames = (0 until menu.length()).mapNotNull { index ->
                    menu.optJSONObject(index)?.optString("category")?.takeIf { it.isNotBlank() }
                }.distinct()
                for (i in 0 until offers.length()) {
                    val offer = offers.optJSONObject(i) ?: continue
                    val type = offer.optString("type")
                    Text(if (type == "percentage") "DISCOUNT" else "SPECIAL OFFER", color = IntegrationGold, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    if (type == "percentage") {
                        val selectedPercent = offer.optInt("percent", 10).coerceIn(1, 100)
                        var percentMenuExpanded by remember(i) { mutableStateOf(false) }
                        Text("DISCOUNT PERCENTAGE", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Box {
                            OutlinedButton(onClick = { percentMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("$selectedPercent%")
                            }
                            DropdownMenu(expanded = percentMenuExpanded, onDismissRequest = { percentMenuExpanded = false },
                                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                                (1..100).forEach { percent ->
                                    DropdownMenuItem(text = { Text("$percent%") }, onClick = {
                                        edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("percent", percent) }
                                        percentMenuExpanded = false
                                    })
                                }
                            }
                        }
                    } else {
                        ArkEditorField("OFFER NAME", offer.optString("title"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("title", v) } })
                        ArkEditorField("PRICE (₹)", offer.optString("rate"), { v -> edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("rate", v.toDoubleOrNull() ?: 0.0) } })
                        val durations = listOf("45 Minutes", "60 Minutes", "90 Minutes", "120 Minutes")
                        var duration by remember(offer.optString("duration")) { mutableStateOf(offer.optString("duration", "60 Minutes")) }
                        Text("DURATION", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            durations.forEach { option ->
                                FilterChip(selected = duration == option, onClick = {
                                    duration = option
                                    edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("duration", option) }
                                }, label = { Text(option) })
                            }
                        }
                    }
                    Text("APPLIES TO", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    val scopeType = offer.optString("scopeType", "all")
                    val savedCategory = offer.optString("category")
                    val selectedCategory = if (scopeType == "all") "__all__" else savedCategory
                    var categoryMenuExpanded by remember(i) { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { categoryMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (selectedCategory == "__all__") "All Categories" else selectedCategory.ifBlank { "Choose Category" })
                        }
                        DropdownMenu(expanded = categoryMenuExpanded, onDismissRequest = { categoryMenuExpanded = false }) {
                            DropdownMenuItem(text = { Text("All Categories") }, onClick = {
                                edit {
                                    val target = it.optJSONArray("offers")?.optJSONObject(i) ?: return@edit
                                    target.put("scopeType", "all").put("category", "").put("serviceNames", JSONArray())
                                }
                                categoryMenuExpanded = false
                            })
                            categoryNames.forEach { category ->
                                DropdownMenuItem(text = { Text(category) }, onClick = {
                                    edit {
                                        val target = it.optJSONArray("offers")?.optJSONObject(i) ?: return@edit
                                        target.put("scopeType", "category").put("category", category).put("serviceNames", JSONArray())
                                    }
                                    categoryMenuExpanded = false
                                })
                            }
                        }
                    }
                    if (selectedCategory != "__all__" && selectedCategory.isNotBlank()) {
                        val categoryServices = (0 until menu.length()).mapNotNull { index ->
                            menu.optJSONObject(index)?.takeIf { it.optString("category") == selectedCategory }
                        }
                        val savedNames = offer.optJSONArray("serviceNames") ?: JSONArray()
                        val savedSet = (0 until savedNames.length()).map { savedNames.optString(it) }.toSet()
                        val allInCategory = scopeType == "category"
                        Text("THERAPIES IN $selectedCategory", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Select individual services, or keep all services in this category selected.", color = IntegrationMuted, fontSize = 10.sp)
                        categoryServices.forEach { service ->
                            val serviceName = service.optString("name")
                            val checked = allInCategory || serviceName in savedSet
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    edit {
                                        val target = it.optJSONArray("offers")?.optJSONObject(i) ?: return@edit
                                        val currentNames = if (target.optString("scopeType") == "category") {
                                            categoryServices.map { item -> item.optString("name") }.toMutableSet()
                                        } else {
                                            val arr = target.optJSONArray("serviceNames") ?: JSONArray()
                                            (0 until arr.length()).map { arr.optString(it) }.toMutableSet()
                                        }
                                        if (checked) currentNames.remove(serviceName) else currentNames.add(serviceName)
                                        if (currentNames.isEmpty() || currentNames.size == categoryServices.size) {
                                            target.put("scopeType", "category").put("serviceNames", JSONArray())
                                        } else {
                                            val arr = JSONArray()
                                            currentNames.forEach { name -> arr.put(name) }
                                            target.put("scopeType", "services").put("serviceNames", arr)
                                        }
                                        target.put("category", selectedCategory)
                                    }.also { }
                                }.padding(vertical = 3.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = {
                                    edit {
                                        val target = it.optJSONArray("offers")?.optJSONObject(i) ?: return@edit
                                        val currentNames = if (target.optString("scopeType") == "category") {
                                            categoryServices.map { item -> item.optString("name") }.toMutableSet()
                                        } else {
                                            val arr = target.optJSONArray("serviceNames") ?: JSONArray()
                                            (0 until arr.length()).map { arr.optString(it) }.toMutableSet()
                                        }
                                        if (it == null) return@edit
                                        if (checked) currentNames.remove(serviceName) else currentNames.add(serviceName)
                                        if (currentNames.isEmpty() || currentNames.size == categoryServices.size) {
                                            target.put("scopeType", "category").put("serviceNames", JSONArray())
                                        } else {
                                            val arr = JSONArray()
                                            currentNames.forEach { name -> arr.put(name) }
                                            target.put("scopeType", "services").put("serviceNames", arr)
                                        }
                                        target.put("category", selectedCategory)
                                    }
                                })
                                Text(serviceName, color = Color(0xFF073F2D), fontSize = 12.sp)
                            }
                        }
                    } else {
                        Text("All services across all categories will receive this offer.", color = IntegrationMuted, fontSize = 10.sp)
                    }
                    Text(if (offer.optBoolean("active")) "LIVE ON WEBSITE" else "SAVED · NOT ACTIVE", color = if (offer.optBoolean("active")) Color(0xFF26734D) else IntegrationMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("active", true) } }) { Text("Apply") }
                        OutlinedButton(onClick = { edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("active", false) } }) { Text("Deactivate") }
                        TextButton(onClick = { edit { d ->
                            val arr = d.optJSONArray("offers") ?: JSONArray()
                            val next = JSONArray()
                            for (n in 0 until arr.length()) if (n != i) next.put(arr.get(n))
                            d.put("offers", next)
                        } }) { Text("Remove", color = Color(0xFFB24A3B)) }
                    }
                    Divider(color = IntegrationBorder)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { addOffer("percentage") }) { Text("Add discount") }
                    Button(onClick = { addOffer("special") }) { Text("Add special offer") }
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

            if (selectedSection == "brand") ArkEditorCard("BRAND IDENTITY", "Edit the public business name and tagline. The existing logo asset is preserved; custom image upload remains managed by the hosted Web Admin.") {
                ArkEditorField("BUSINESS NAME", brand.optString("name", "The Ark Spa & Salon"), { value -> setChild("brand", "name", value) })
                ArkEditorField("BRAND TAGLINE", brand.optString("tagline", "Reducing Stress · Increasing Relaxation"), { value -> setChild("brand", "tagline", value) })
                ArkEditorField("LOGO IMAGE PATH / URL", brand.optString("logoUrl"), { value -> setChild("brand", "logoUrl", value.trim()) })
                Text("Use an existing repository asset path or hosted image URL. Persistent file upload remains in the hosted Web Admin.", color = IntegrationMuted, fontSize = 10.sp)
                Text("Current logo reference", color = IntegrationMuted, fontSize = 11.sp)
                Text(brand.optString("logoUrl").ifBlank { "Permanent default Ark logo" }, color = Color(0xFF073F2D), fontSize = 12.sp)
                OutlinedButton(onClick = { setChild("brand", "logoUrl", "") }) { Text("Remove custom logo / Restore default") }
            }

            if (selectedSection == "hours") ArkEditorCard("OPENING & CLOSING HOURS", "These times are shown on the public website. Changes remain a draft until you publish.") {
                val hours = data.optJSONObject("hours") ?: JSONObject()
                ArkEditorField("OPENING TIME", hours.optString("open", "11:00 AM"), { value ->
                    setChild("hours", "open", value.trim())
                })
                ArkEditorField("CLOSING TIME", hours.optString("close", "9:00 PM"), { value ->
                    setChild("hours", "close", value.trim())
                })
                Text("Example: 11:00 AM and 9:00 PM. Keep AM/PM in the values so customers can read them clearly.", color = IntegrationMuted, fontSize = 10.sp)
            }

            if (selectedSection == "footer") ArkEditorCard("FOOTER CONTENT", "These fields update the public footer across the website pages.") {
                val footer = data.optJSONObject("footer") ?: JSONObject()
                ArkEditorField("FOOTER DESCRIPTION", footer.optString("about", "Reducing Stress · Increasing Relaxation"), { value ->
                    setChild("footer", "about", value)
                }, true)
                ArkEditorField("COPYRIGHT LINE", footer.optString("copyright", "© 2026 The Ark Spa & Salon. All Rights Reserved."), { value ->
                    setChild("footer", "copyright", value)
                })
            }

            if (selectedSection == "contact") ArkEditorCard("CONTACT & SOCIAL", "Updates the existing hosted phone, WhatsApp, address and social-link fields.") {
                ArkEditorField("PHONE (10 DIGITS)", data.optString("phone"), { setTop("phone", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("WHATSAPP (10 DIGITS)", data.optString("whatsapp"), { setTop("whatsapp", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("ADDRESS", data.optString("address"), { setTop("address", it) }, true)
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
                Text("This editor publishes the shared website-content JSON only. Booking switches are saved from Booking; private appointment records stay in the private data repository.", color = IntegrationMuted, fontSize = 10.sp)
            }
        }

        Surface(color = Color(0xFF092D20), shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = IntegrationCream, fontSize = 11.sp)
        }
    }
}
