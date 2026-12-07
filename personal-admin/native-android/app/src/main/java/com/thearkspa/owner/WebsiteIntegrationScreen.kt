package com.thearkspa.owner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import coil.compose.AsyncImage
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

@Composable
private fun ManageOverviewEditor(data: JSONObject, dirty: Boolean, sha: String?) {
    val menu = data.optJSONArray("menu") ?: JSONArray()
    val offers = data.optJSONArray("offers") ?: JSONArray()
    val gallery = data.optJSONArray("gallery") ?: JSONArray()
    val activeOffers = (0 until offers.length()).count { offers.optJSONObject(it)?.optBoolean("active", false) == true }
    ArkEditorCard("MANAGEMENT SUMMARY", "Live counts from the public website content document. Connectivity and System Health remain in Settings.") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("SERVICES" to menu.length().toString(), "OFFERS" to activeOffers.toString(), "GALLERY" to gallery.length().toString()).forEach { item ->
                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFFF4EBD8))) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.first, color = IntegrationMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(item.second, color = Color(0xFF073F2D), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    ArkEditorCard("RECENT CHANGES", "The most recently loaded public content revision.") {
        Text("DATA BRANCH · " + BuildConfig.DATA_BRANCH, color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(if (sha.isNullOrBlank()) "No GitHub revision loaded." else "Loaded revision · " + sha.take(12), color = IntegrationMuted, fontSize = 11.sp)
    }
    ArkEditorCard("PENDING CHANGES", "Drafts are not published until you explicitly review and publish them.") {
        Text(if (dirty) "Changes are waiting to be published." else "No pending content changes.", color = if (dirty) IntegrationGold else IntegrationMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ServicesManagementEditor(data: JSONObject, onSave: (JSONArray) -> Unit) {
    val menu = data.optJSONArray("menu") ?: JSONArray()
    ArkEditorCard("THERAPIES & SERVICES", "Edit the original service details. The Rates & Pricing page is separate; this page contains no price controls.") {
        Text(menu.length().toString() + " services in the website menu", color = IntegrationMuted, fontSize = 11.sp)
    }
    for (index in 0 until menu.length()) {
        val item = menu.optJSONObject(index) ?: continue
        Card(colors = CardDefaults.cardColors(containerColor = IntegrationPanel), border = androidx.compose.foundation.BorderStroke(1.dp, IntegrationBorder)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(item.optString("name", "Service " + (index + 1)), color = Color(0xFF073F2D), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                ArkEditorField("SERVICE NAME", item.optString("name"), { value ->
                    val copy = JSONArray(menu.toString()); copy.optJSONObject(index)?.put("name", value); onSave(copy)
                })
                ArkEditorField("CATEGORY", item.optString("category"), { value ->
                    val copy = JSONArray(menu.toString()); copy.optJSONObject(index)?.put("category", value); onSave(copy)
                })
                ArkEditorField("DESCRIPTION", item.optString("description"), { value ->
                    val copy = JSONArray(menu.toString()); copy.optJSONObject(index)?.put("description", value); onSave(copy)
                }, true)
                ArkEditorField("BENEFITS", item.optString("benefits"), { value ->
                    val copy = JSONArray(menu.toString()); copy.optJSONObject(index)?.put("benefits", value); onSave(copy)
                }, true)
                ArkEditorField("DURATION", item.optString("duration"), { value ->
                    val copy = JSONArray(menu.toString()); copy.optJSONObject(index)?.put("duration", value); onSave(copy)
                })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("ACTIVE ON WEBSITE", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Turn off to hide this service from public service and appointment lists.", color = IntegrationMuted, fontSize = 10.sp)
                    }
                    Switch(
                        checked = item.optBoolean("active", true),
                        onCheckedChange = { enabled ->
                            val copy = JSONArray(menu.toString()); copy.optJSONObject(index)?.put("active", enabled); onSave(copy)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WebsiteContentManagementEditor(data: JSONObject, onUploadImage: (String) -> Unit, onSave: (JSONObject) -> Unit) {
    val pageOptions = listOf("Home", "About Us", "Therapies", "Services", "Offers", "Contact", "Other")
    var selectedPage by rememberSaveable { mutableStateOf("Home") }
    var pageMenuOpen by remember { mutableStateOf(false) }
    val pageKey = selectedPage.lowercase().replace(" ", "")
    val allPages = data.optJSONObject("websiteContent") ?: JSONObject()
    val saved = allPages.optJSONObject(pageKey) ?: JSONObject()
    var heading by remember(selectedPage, saved.toString()) { mutableStateOf(saved.optString("heading")) }
    var subheading by remember(selectedPage, saved.toString()) { mutableStateOf(saved.optString("subheading")) }
    var description by remember(selectedPage, saved.toString()) { mutableStateOf(saved.optString("description")) }
    var paragraphs by remember(selectedPage, saved.toString()) { mutableStateOf(saved.optString("paragraphs")) }
    var buttonText by remember(selectedPage, saved.toString()) { mutableStateOf(saved.optString("buttonText")) }
    var buttonLink by remember(selectedPage, saved.toString()) { mutableStateOf(saved.optString("buttonLink")) }
    var imageUrl by remember(selectedPage, saved.toString()) { mutableStateOf(saved.optString("imageUrl")) }
    var preview by remember { mutableStateOf(false) }
    ArkEditorCard("WEBSITE CONTENT", "Select an existing website section, edit its copy and media reference, preview the draft, then save it to the content draft.") {
        Box {
            OutlinedButton(onClick = { pageMenuOpen = true }) { Text("SECTION · " + selectedPage) }
            DropdownMenu(expanded = pageMenuOpen, onDismissRequest = { pageMenuOpen = false }) {
                pageOptions.forEach { page ->
                    DropdownMenuItem(text = { Text(page) }, onClick = { selectedPage = page; pageMenuOpen = false })
                }
            }
        }
        ArkEditorField("HEADING", heading, { heading = it })
        ArkEditorField("SUBHEADING", subheading, { subheading = it })
        ArkEditorField("DESCRIPTION", description, { description = it }, true)
        ArkEditorField("PARAGRAPHS (ONE PER LINE)", paragraphs, { paragraphs = it }, true)
        ArkEditorField("BUTTON TEXT", buttonText, { buttonText = it })
        ArkEditorField("BUTTON LINK", buttonLink, { buttonLink = it })
        ArkEditorField("SECTION IMAGE PATH / URL", imageUrl, { imageUrl = it })
        if (imageUrl.isNotBlank()) {
            val previewUrl = if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) imageUrl else "https://raw.githubusercontent.com/The-Ark-Spa/the-ark-spa-salon/" + BuildConfig.DATA_BRANCH + "/" + imageUrl.trimStart('/')
            AsyncImage(model = previewUrl, contentDescription = selectedPage + " section image", modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
        }
        OutlinedButton(onClick = { onUploadImage(pageKey) }) { Text("Upload Section Image") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { preview = true }) { Text("Preview") }
            OutlinedButton(onClick = {
                heading = ""; subheading = ""; description = ""; paragraphs = ""; buttonText = ""; buttonLink = ""; imageUrl = ""
                val next = JSONObject(allPages.toString()); next.remove(pageKey); onSave(next)
            }) { Text("Reset") }
            Button(onClick = {
                val nextPage = JSONObject()
                    .put("heading", heading).put("subheading", subheading).put("description", description)
                    .put("paragraphs", paragraphs).put("buttonText", buttonText).put("buttonLink", buttonLink).put("imageUrl", imageUrl)
                val next = JSONObject(allPages.toString()).put(pageKey, nextPage)
                onSave(next)
            }) { Text("Save Content") }
        }
    }
    if (preview) AlertDialog(
        onDismissRequest = { preview = false },
        title = { Text(selectedPage + " · Preview") },
        text = { Text(listOf(heading, subheading, description, paragraphs, buttonText, buttonLink, imageUrl).filter { it.isNotBlank() }.joinToString("\n\n")) },
        confirmButton = { TextButton(onClick = { preview = false }) { Text("Close") } }
    )
}

@Composable
private fun FormsManagementEditor(data: JSONObject, onSave: (JSONObject) -> Unit) {
    val forms = data.optJSONObject("forms") ?: JSONObject()
    val appointment = forms.optJSONObject("appointment") ?: JSONObject()
    val labels = appointment.optJSONObject("labels") ?: JSONObject()
    val placeholders = appointment.optJSONObject("placeholders") ?: JSONObject()
    val required = appointment.optJSONObject("required") ?: JSONObject()
    val options = appointment.optJSONObject("options") ?: JSONObject()
    var title by remember(appointment.toString()) { mutableStateOf(appointment.optString("title", "Book Your Appointment")) }
    var instructions by remember(appointment.toString()) { mutableStateOf(appointment.optString("instructions", "Choose your service and preferred appointment slot.")) }
    var nameLabel by remember(appointment.toString()) { mutableStateOf(labels.optString("name", "Full Name")) }
    var phoneLabel by remember(appointment.toString()) { mutableStateOf(labels.optString("phone", "Mobile Number")) }
    var guestLabel by remember(appointment.toString()) { mutableStateOf(labels.optString("guestCount", "Number of Guests")) }
    var dateLabel by remember(appointment.toString()) { mutableStateOf(labels.optString("date", "Preferred Date")) }
    var timeLabel by remember(appointment.toString()) { mutableStateOf(labels.optString("time", "Preferred Time")) }
    var serviceLabel by remember(appointment.toString()) { mutableStateOf(labels.optString("service", "Therapy")) }
    var durationLabel by remember(appointment.toString()) { mutableStateOf(labels.optString("duration", "Duration")) }
    var namePlaceholder by remember(appointment.toString()) { mutableStateOf(placeholders.optString("name", "Enter your full name")) }
    var phonePlaceholder by remember(appointment.toString()) { mutableStateOf(placeholders.optString("phone", "10-digit mobile number")) }
    var guestOptions by remember(appointment.toString()) { mutableStateOf((0 until (options.optJSONArray("guestCount")?.length() ?: 0)).joinToString("\n") { options.getJSONArray("guestCount").optString(it) }.ifBlank { "1\n2\n3\n4" }) }
    var submitText by remember(appointment.toString()) { mutableStateOf(appointment.optString("submitText", "Submit Appointment")) }
    var successMessage by remember(appointment.toString()) { mutableStateOf(appointment.optString("successMessage", "Your appointment request has been received.")) }
    var errorMessage by remember(appointment.toString()) { mutableStateOf(appointment.optString("errorMessage", "We could not submit your appointment. Please try again.")) }
    var requiredName by remember(appointment.toString()) { mutableStateOf(required.optBoolean("name", false)) }
    var preview by remember { mutableStateOf(false) }
    ArkEditorCard("FORMS MANAGEMENT", "Only the Website Appointment Form exists in the current website source. No Contact Form is present to edit.") {
        Text("FORM · WEBSITE APPOINTMENT", color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        ArkEditorField("FORM TITLE", title, { title = it })
        ArkEditorField("INSTRUCTIONS", instructions, { instructions = it }, true)
        ArkEditorField("NAME FIELD LABEL", nameLabel, { nameLabel = it })
        ArkEditorField("NAME PLACEHOLDER", namePlaceholder, { namePlaceholder = it })
        ArkEditorField("PHONE FIELD LABEL", phoneLabel, { phoneLabel = it })
        ArkEditorField("PHONE PLACEHOLDER", phonePlaceholder, { phonePlaceholder = it })
        ArkEditorField("GUEST COUNT LABEL", guestLabel, { guestLabel = it })
        ArkEditorField("GUEST COUNT OPTIONS (1–4, ONE PER LINE)", guestOptions, { guestOptions = it })
        ArkEditorField("DATE FIELD LABEL", dateLabel, { dateLabel = it })
        ArkEditorField("TIME FIELD LABEL", timeLabel, { timeLabel = it })
        ArkEditorField("SERVICE FIELD LABEL", serviceLabel, { serviceLabel = it })
        ArkEditorField("DURATION FIELD LABEL", durationLabel, { durationLabel = it })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NAME FIELD REQUIRED", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Name may remain optional. Phone, guest count, date, time, service and duration stay required by the booking safety rules.", color = IntegrationMuted, fontSize = 10.sp)
            }
            Switch(checked = requiredName, onCheckedChange = { requiredName = it })
        }
        ArkEditorField("SUBMIT BUTTON TEXT", submitText, { submitText = it })
        ArkEditorField("SUCCESS MESSAGE", successMessage, { successMessage = it }, true)
        ArkEditorField("ERROR MESSAGE", errorMessage, { errorMessage = it }, true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { preview = true }) { Text("Preview") }
            OutlinedButton(onClick = {
                val reset = JSONObject().put("appointment", JSONObject())
                onSave(reset)
            }) { Text("Reset") }
            Button(onClick = {
                val safeOptions = JSONArray()
                guestOptions.lines().map { it.trim() }.filter { it in listOf("1", "2", "3", "4") }.distinct().forEach { safeOptions.put(it) }
                val config = JSONObject()
                    .put("title", title).put("instructions", instructions)
                    .put("labels", JSONObject().put("name", nameLabel).put("phone", phoneLabel).put("guestCount", guestLabel).put("date", dateLabel).put("time", timeLabel).put("service", serviceLabel).put("duration", durationLabel))
                    .put("placeholders", JSONObject().put("name", namePlaceholder).put("phone", phonePlaceholder))
                    .put("options", JSONObject().put("guestCount", safeOptions))
                    .put("required", JSONObject().put("name", requiredName).put("phone", true).put("guestCount", true).put("date", true).put("time", true).put("service", true).put("duration", true))
                    .put("submitText", submitText).put("successMessage", successMessage).put("errorMessage", errorMessage)
                onSave(JSONObject(forms.toString()).put("appointment", config))
            }) { Text("Save Form") }
        }
    }
    if (preview) AlertDialog(
        onDismissRequest = { preview = false },
        title = { Text(title) },
        text = { Text(listOf(instructions, nameLabel, phoneLabel, guestLabel, dateLabel, timeLabel, serviceLabel, durationLabel, submitText, successMessage).joinToString("\n")) },
        confirmButton = { TextButton(onClick = { preview = false }) { Text("Close") } }
    )
}

@Composable
internal fun WebsiteIntegrationScreen(initialSection: String? = null, onOpenSettings: () -> Unit = {}) {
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
    var uploadTarget by rememberSaveable { mutableStateOf("gallery") }
    var uploadPageKey by rememberSaveable { mutableStateOf("home") }
    var pendingDeletePath by rememberSaveable { mutableStateOf<String?>(null) }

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
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val credential = vault.read()
            if (credential.isNullOrBlank()) {
                status = "Save and verify the GitHub token before uploading images."
            } else if (busy) {
                status = "Wait for the current GitHub operation to finish."
            } else if (uploadTarget == "gallery" && (root?.optJSONArray("gallery")?.length() ?: 0) >= 20) {
                status = "Gallery limit reached. Remove an image or restore the original gallery before adding another."
            } else {
                busy = true
                scope.launch {
                    try {
                        val mime = context.contentResolver.getType(uri)?.lowercase()
                        val extension = when (mime) {
                            "image/jpeg" -> "jpg"
                            "image/png" -> "png"
                            "image/webp" -> "webp"
                            else -> throw IllegalArgumentException("Choose a JPG, PNG or WebP image.")
                        }
                        val bytes = withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                ?: throw IOException("The selected image could not be opened.")
                        }
                        if (bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) {
                            throw IllegalArgumentException("Choose an image smaller than 5 MB.")
                        }
                        val folder = when (uploadTarget) {
                            "logo" -> "assets/brand"
                            "hero" -> "assets/hero"
                            "section" -> "assets/sections"
                            else -> "assets/gallery"
                        }
                        val fileName = "owner-" + uploadTarget + "-" + System.currentTimeMillis() + "." + extension
                        val path = folder + "/" + fileName
                        val uploadedPath = withContext(Dispatchers.IO) { repository.uploadAsset(credential, path, bytes) }
                        when (uploadTarget) {
                            "logo" -> setChild("brand", "logoUrl", uploadedPath)
                            "hero" -> edit { data ->
                                val heroData = data.optJSONObject("hero") ?: JSONObject()
                                heroData.put("imageUrl", uploadedPath).put("customImage", true)
                                data.put("hero", heroData)
                            }
                            "section" -> edit { data ->
                                val pages = data.optJSONObject("websiteContent") ?: JSONObject()
                                val page = pages.optJSONObject(uploadPageKey) ?: JSONObject()
                                page.put("imageUrl", uploadedPath)
                                pages.put(uploadPageKey, page)
                                data.put("websiteContent", pages)
                            }
                            else -> edit { data ->
                                val galleryData = data.optJSONArray("gallery") ?: JSONArray()
                                galleryData.put(uploadedPath)
                                data.put("gallery", galleryData)
                                val library = data.optJSONObject("galleryLibrary") ?: JSONObject()
                                val images = library.optJSONArray("images") ?: JSONArray()
                                if ((0 until images.length()).none { images.optString(it) == uploadedPath }) images.put(uploadedPath)
                                library.put("version", 1).put("maxImages", 20).put("images", images)
                                data.put("galleryLibrary", library)
                            }
                        }
                        status = "Image uploaded to " + uploadedPath + " on " + BuildConfig.DATA_BRANCH + ". Review and save the content draft to activate it."
                    } catch (e: Exception) {
                        status = e.message ?: "Image upload failed."
                    } finally {
                        busy = false
                    }
                }
            }
        }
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
                status = "Loaded latest website data from " + BuildConfig.DATA_BRANCH + ". Edits remain drafts until saved to this branch."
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
        title = { Text(if (BuildConfig.DATA_BRANCH == "main") "Publish website changes?" else "Save website changes to test branch?") },
        text = { Text(if (BuildConfig.DATA_BRANCH == "main") "This publishes only data/site-content.json to the live main branch." else "This saves only data/site-content.json to the isolated test branch " + BuildConfig.DATA_BRANCH + ". The live website and Web Admin data remain unchanged.") },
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
                        status = "GitHub confirmed commit " + (result.commit?.take(7) ?: "created") + " on " + BuildConfig.DATA_BRANCH + "."
                    } catch (e: Exception) {
                        status = e.message ?: "Publish failed; no success was reported."
                    } finally { busy = false }
                }
            }) { Text(if (BuildConfig.DATA_BRANCH == "main") "Confirm publish" else "Save to test branch") }
        },
        dismissButton = { TextButton(onClick = { confirmPublish = false }) { Text("Cancel") } }
    )

    LaunchedEffect(hasToken) { if (hasToken && root == null && !busy) load() }
    LaunchedEffect(selectedSection) { if (selectedSection in setOf("overview", "hero", "brand")) selectedSection = null }

    val data = root
    val menu = data?.optJSONArray("menu") ?: JSONArray()
    val offers = data?.optJSONArray("offers") ?: JSONArray()
    val gallery = data?.optJSONArray("gallery") ?: JSONArray()
    val galleryLibraryImages = data?.optJSONObject("galleryLibrary")?.optJSONArray("images") ?: JSONArray()
    val galleryDefaults = data?.optJSONArray("galleryDefaults") ?: JSONArray()
    fun assetPreviewUrl(path: String): String = if (path.startsWith("http://") || path.startsWith("https://")) path else "https://raw.githubusercontent.com/The-Ark-Spa/the-ark-spa-salon/" + BuildConfig.DATA_BRANCH + "/" + path.trimStart('/')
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
            if (selectedSection == null) {
                ArkEditorCard(if (hasToken) "WEBSITE DATA NOT LOADED" else "CONNECT GITHUB ONCE", if (hasToken) "The saved GitHub connection could not load website data. Retry the read below; your selected management options remain available." else "Connect GitHub once in Settings. After verification, all eight Manage sections will load the same website data without repeating this connection prompt.") {
                    Text(if (busy) "Loading website data…" else status, color = IntegrationMuted, fontSize = 12.sp)
                    Button(onClick = { if (hasToken) load() else onOpenSettings() }, enabled = !busy) { Text(if (hasToken) "Retry website data" else "Open Settings") }
                }
                Text("WEBSITE MANAGEMENT", color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Choose a section", color = Color(0xFF073F2D), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                val modules = listOf(
                    "services" to ("Services & Therapies" to "Edit service names, descriptions, benefits, durations and visibility"),
                    "rates" to ("Rates & Pricing" to "Manage permanent default and temporary manual prices"),
                    "offers" to ("Offers & Discounts" to "Create and manage promotions"),
                    "gallery" to ("Gallery & Media" to "Manage website gallery images"),
                    "website" to ("Website Content" to "Edit page headings, copy, buttons and section images"),
                    "hours" to ("Business Hours" to "Opening/closing time, open status and special hours"),
                    "contact" to ("Contact & Social" to "Phone, WhatsApp, email, address, Maps and social links"),
                    "forms" to ("Forms Management" to "Edit existing website appointment form fields and messages")
                )
                modules.forEach { (key, details) ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedSection = key },
                        colors = CardDefaults.cardColors(containerColor = IntegrationPanel),
                        shape = MaterialTheme.shapes.large,
                        border = androidx.compose.foundation.BorderStroke(1.dp, IntegrationBorder)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(details.first, color = Color(0xFF073F2D), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(details.second, color = IntegrationMuted, fontSize = 11.sp)
                        }
                    }
                }
            } else {
                TextButton(onClick = { selectedSection = null }) { Text("← All management sections", color = IntegrationGold) }
                ArkEditorCard(if (hasToken) "WEBSITE DATA NOT LOADED" else "CONNECT GITHUB ONCE", if (hasToken) "The selected section is ready, but the latest website data has not loaded. Retry the authenticated read." else "The " + selectedSection + " editor needs the verified GitHub connection. Connect once in Settings; this same connection unlocks every Manage section.") {
                    Text(if (busy) "Loading website data…" else status, color = IntegrationMuted, fontSize = 12.sp)
                    Button(onClick = { if (hasToken) load() else onOpenSettings() }, enabled = !busy) { Text(if (hasToken) "Load this section" else "Open Settings") }
                }
            }
        } else {
            if (selectedSection == null) {
                Text("WEBSITE MANAGEMENT", color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Choose one section to edit", color = Color(0xFF073F2D), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                val modules = listOf(
                    "services" to ("Services & Therapies" to "Edit service names, descriptions, benefits, durations and visibility"),
                    "rates" to ("Rates & Pricing" to "Manage permanent default and temporary manual prices"),
                    "offers" to ("Offers & Discounts" to "Create and manage promotions"),
                    "gallery" to ("Gallery & Media" to "Manage website gallery images"),
                    "website" to ("Website Content" to "Edit page headings, copy, buttons and section images"),
                    "hours" to ("Business Hours" to "Opening/closing time, open status and special hours"),
                    "contact" to ("Contact & Social" to "Phone, WhatsApp, email, address, Maps and social links"),
                    "forms" to ("Forms Management" to "Edit existing website appointment form fields and messages")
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

            if (selectedSection == "overview") ManageOverviewEditor(data, dirty, sha)
            if (selectedSection == "services") ServicesManagementEditor(data) { updatedMenu ->
                edit { root ->
                    val oldMenu = root.optJSONArray("menu") ?: JSONArray()
                    val offers = root.optJSONArray("offers") ?: JSONArray()
                    for (index in 0 until minOf(oldMenu.length(), updatedMenu.length())) {
                        val oldItem = oldMenu.optJSONObject(index) ?: continue
                        val newItem = updatedMenu.optJSONObject(index) ?: continue
                        val oldName = oldItem.optString("name")
                        val newName = newItem.optString("name")
                        val oldCategory = oldItem.optString("category")
                        val newCategory = newItem.optString("category")
                        for (offerIndex in 0 until offers.length()) {
                            val offer = offers.optJSONObject(offerIndex) ?: continue
                            val names = offer.optJSONArray("serviceNames") ?: continue
                            for (nameIndex in 0 until names.length()) {
                                if (names.optString(nameIndex) == oldName && oldName != newName) names.put(nameIndex, newName)
                            }
                            if (offer.optString("category") == oldCategory && oldCategory != newCategory && offer.optString("scopeType") == "category") {
                                offer.put("category", newCategory)
                            }
                        }
                    }
                    root.put("menu", updatedMenu)
                }
            }
            if (selectedSection == "website") WebsiteContentManagementEditor(data, onUploadImage = { pageKey ->
                uploadTarget = "section"
                uploadPageKey = pageKey
                imagePicker.launch("image/*")
            }) { updatedPages ->
                edit { it.put("websiteContent", updatedPages) }
            }
            if (selectedSection == "forms") FormsManagementEditor(data) { updatedForms ->
                edit { it.put("forms", updatedForms) }
            }
            if (selectedSection == "hours") ArkEditorCard("BUSINESS HOURS", "Set the public opening schedule and temporary closure/special-hours information.") {
                val hours = data.optJSONObject("businessHours") ?: JSONObject()
                var isOpen by remember(hours.toString()) { mutableStateOf(hours.optBoolean("isOpen", true)) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (isOpen) "OPEN" else "CLOSED", color = IntegrationGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Show the current public business status.", color = IntegrationMuted, fontSize = 10.sp)
                    }
                    Switch(checked = isOpen, onCheckedChange = { value -> isOpen = value; edit { root -> val hoursCopy = root.optJSONObject("businessHours") ?: JSONObject(); hoursCopy.put("isOpen", value); root.put("businessHours", hoursCopy) } })
                }
                ArkEditorField("OPENING DAYS", hours.optString("days", "Daily"), { setChild("businessHours", "days", it) })
                ArkEditorField("OPENING TIME", hours.optString("openingTime", "11:00 AM"), { setChild("businessHours", "openingTime", it) })
                ArkEditorField("CLOSING TIME", hours.optString("closingTime", "9:00 PM"), { setChild("businessHours", "closingTime", it) })
                ArkEditorField("SPECIAL HOURS / HOLIDAY NOTICE", hours.optString("specialHours"), { setChild("businessHours", "specialHours", it) }, true)
                Text("Changes remain a draft until you publish the shared website content.", color = IntegrationMuted, fontSize = 10.sp)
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
                    val scopeType = offer.optString("scopeType", "all")
                    val categories = (0 until menu.length()).mapNotNull { menu.optJSONObject(it)?.optString("category")?.trim()?.takeIf { value -> value.isNotBlank() } }.distinct().sorted()
                    var scopeExpanded by remember(offer.toString()) { mutableStateOf(false) }
                    var categoryExpanded by remember(offer.toString()) { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("APPLIES TO", color = IntegrationMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Box {
                            TextButton(onClick = { scopeExpanded = true }) {
                                Text(when (scopeType) { "category" -> "Specific Category"; "services" -> "Selected Services"; else -> "All Categories" })
                            }
                            DropdownMenu(expanded = scopeExpanded, onDismissRequest = { scopeExpanded = false }) {
                                DropdownMenuItem(text = { Text("All Categories") }, onClick = {
                                    scopeExpanded = false
                                    edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("scopeType", "all") }
                                })
                                DropdownMenuItem(text = { Text("Specific Category") }, onClick = {
                                    scopeExpanded = false
                                    edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("scopeType", "category") }
                                })
                                DropdownMenuItem(text = { Text("Selected Services") }, onClick = {
                                    scopeExpanded = false
                                    edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("scopeType", "services") }
                                })
                            }
                        }
                    }
                    if (scopeType == "category") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text("CATEGORY", color = IntegrationMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Box {
                                TextButton(onClick = { categoryExpanded = true }) {
                                    Text(offer.optString("category").ifBlank { "Choose Category" })
                                }
                                DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                                    categories.forEach { category ->
                                        DropdownMenuItem(text = { Text(category) }, onClick = {
                                            categoryExpanded = false
                                            edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("category", category) }
                                        })
                                    }
                                }
                            }
                        }
                    }
                    if (scopeType == "services") {
                        val names = offer.optJSONArray("serviceNames") ?: JSONArray()
                        ArkEditorField("SERVICE NAMES (comma-separated)", (0 until names.length()).joinToString(", ") { names.optString(it) }, { v ->
                            val a = JSONArray()
                            v.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { a.put(it) }
                            edit { it.optJSONArray("offers")?.optJSONObject(i)?.put("serviceNames", a) }
                        })
                    }
                    Row {
                        Text("Active on website", color = Color(0xFF073F2D), fontSize = 11.sp)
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

            if (selectedSection == "gallery") ArkEditorCard("3 · GALLERY & MEDIA", "Upload JPG, PNG or WebP images, preview the library, add/remove active images, delete uploaded files and restore the original five-image gallery.") {
                val lines = (0 until gallery.length()).joinToString("\n") { gallery.optString(it) }
                var galleryDraft by remember(data.toString()) { mutableStateOf(lines) }
                ArkEditorField("GALLERY IMAGE PATHS", galleryDraft, { galleryDraft = it }, true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { uploadTarget = "gallery"; imagePicker.launch("image/*") }, enabled = !busy) { Text("Upload image") }
                    Button(onClick = {
                        val a = JSONArray()
                        galleryDraft.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { a.put(it) }
                        if (a.length() > 20) {
                            status = "Gallery supports up to 20 active images."
                        } else {
                            edit { it.put("gallery", a) }
                        }
                    }, enabled = !busy) { Text("Apply gallery draft") }
                }
                Button(onClick = {
                    val defaults = data.optJSONArray("galleryDefaults") ?: JSONArray()
                    edit { it.put("gallery", JSONArray(defaults.toString())) }
                }, enabled = !busy) { Text("Restore original gallery") }
                Text("Active gallery images: " + gallery.length() + " / 20", color = IntegrationMuted, fontSize = 10.sp)
                Text("IMAGE LIBRARY", color = IntegrationGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                for (libraryIndex in 0 until galleryLibraryImages.length()) {
                    val libraryPath = galleryLibraryImages.optString(libraryIndex)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        AsyncImage(
                            model = assetPreviewUrl(libraryPath),
                            contentDescription = libraryPath,
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Text(libraryPath.substringAfterLast('/'), color = IntegrationMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                        val isActive = (0 until gallery.length()).any { gallery.optString(it) == libraryPath }
                        val isDefault = (0 until galleryDefaults.length()).any { galleryDefaults.optString(it) == libraryPath }
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            TextButton(onClick = {
                                val current = data.optJSONArray("gallery") ?: JSONArray()
                                if (isActive) {
                                    val updated = JSONArray()
                                    for (n in 0 until current.length()) if (current.optString(n) != libraryPath) updated.put(current.optString(n))
                                    edit { it.put("gallery", updated) }
                                } else if (current.length() >= 20) status = "Gallery limit reached."
                                else edit { root ->
                                    val updated = root.optJSONArray("gallery") ?: JSONArray()
                                    updated.put(libraryPath); root.put("gallery", updated)
                                }
                            }, enabled = !busy) { Text(if (isActive) "Remove" else "Add") }
                            if (!isDefault && !isActive) TextButton(onClick = { pendingDeletePath = libraryPath }, enabled = !busy) { Text("Delete") }
                        }
                    }
                }
            }

            if (selectedSection == "hero") ArkEditorCard("HERO IMAGE & LAYOUT", "Existing hosted controls: image reference, desktop/mobile crop, and positioning for each hero text/button element.") {
                if (hero.optString("imageUrl").isNotBlank()) AsyncImage(
                    model = assetPreviewUrl(hero.optString("imageUrl")),
                    contentDescription = "Current Buddha hero image",
                    modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                ArkEditorField("HERO IMAGE PATH / URL", hero.optString("imageUrl"), { value -> edit {
                    val h = it.optJSONObject("hero") ?: JSONObject()
                    h.put("imageUrl", value.trim()).put("customImage", value.isNotBlank())
                    it.put("hero", h)
                } })
                Button(onClick = { uploadTarget = "hero"; imagePicker.launch("image/*") }, enabled = !busy) { Text("Upload Hero Image") }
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

            if (selectedSection == "brand") ArkEditorCard("BRANDING & FOOTER", "Upload or replace the logo, edit brand identity, and manage footer copy and links.") {
                if (brand.optString("logoUrl").isNotBlank()) AsyncImage(
                    model = assetPreviewUrl(brand.optString("logoUrl")),
                    contentDescription = "Current Ark Spa logo",
                    modifier = Modifier.size(82.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Fit
                )
                ArkEditorField("LOGO PATH / URL", brand.optString("logoUrl"), { setChild("brand", "logoUrl", it) })
                Button(onClick = { uploadTarget = "logo"; imagePicker.launch("image/*") }, enabled = !busy) { Text("Upload Logo") }
                ArkEditorField("BUSINESS NAME", brand.optString("name"), { setChild("brand", "name", it) })
                ArkEditorField("TAGLINE", brand.optString("tagline"), { setChild("brand", "tagline", it) })
                val footer = data.optJSONObject("footer") ?: JSONObject()
                ArkEditorField("FOOTER HEADING", footer.optString("heading", "The Ark Spa & Salon"), { setChild("footer", "heading", it) })
                ArkEditorField("FOOTER DESCRIPTION", footer.optString("about", "Reducing Stress · Increasing Relaxation"), { setChild("footer", "about", it) }, true)
                ArkEditorField("FOOTER CONTACT INFORMATION", footer.optString("contactInfo"), { setChild("footer", "contactInfo", it) }, true)
                ArkEditorField("FOOTER LINKS (LABEL | URL, ONE PER LINE)", footer.optString("linksText"), { setChild("footer", "linksText", it) }, true)
                ArkEditorField("COPYRIGHT LINE", footer.optString("copyright", "© 2026 The Ark Spa & Salon. All Rights Reserved."), { setChild("footer", "copyright", it) })
            }

            if (selectedSection == "contact") ArkEditorCard("CONTACT & SOCIAL", "Updates the matching contact and social fields consumed by the public website.") {
                ArkEditorField("PHONE (10 DIGITS)", data.optString("phone"), { setTop("phone", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("WHATSAPP (10 DIGITS)", data.optString("whatsapp"), { setTop("whatsapp", it.filter(Char::isDigit).take(10)) })
                ArkEditorField("EMAIL", data.optString("email"), { setTop("email", it) })
                ArkEditorField("ADDRESS", data.optString("address"), { setTop("address", it) }, true)
                ArkEditorField("GOOGLE MAPS LINK", data.optString("mapUrl"), { setTop("mapUrl", it) })
                for (key in listOf("instagram", "facebook", "youtube", "x")) {
                    ArkEditorField(key.uppercase() + " URL", social.optString(key), { setChild("social", key, it) })
                }
            }

            ArkEditorCard(if (BuildConfig.DATA_BRANCH == "main") "PUBLISH CHANGES" else "TEST BRANCH CHANGES", "Writes data/site-content.json and explicitly selected image assets to the configured branch. Debug saves do not touch production main.") {
                Text(if (dirty) "UNPUBLISHED DRAFT CHANGES" else "NO UNSAVED CHANGES", color = if (dirty) IntegrationGold else IntegrationMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Button(onClick = { confirmPublish = true }, enabled = connected && dirty && !busy && sha != null,
                    colors = ButtonDefaults.buttonColors(containerColor = IntegrationGold, contentColor = Color(0xFF17251D))) {
                    Text(if (BuildConfig.DATA_BRANCH == "main") "Review & publish website" else "Review & save test draft")
                }
                Text("Website HTML, CSS, JavaScript, Web Admin, appointment settings and other files are not written by this app.", color = IntegrationMuted, fontSize = 10.sp)
            }
        }

        Surface(color = Color(0xFF092D20), shape = MaterialTheme.shapes.medium) {
            Text(status, modifier = Modifier.padding(13.dp), color = IntegrationCream, fontSize = 11.sp)
        }
        if (pendingDeletePath != null) {
            AlertDialog(
                onDismissRequest = { if (!busy) pendingDeletePath = null },
                title = { Text("Delete image from library?") },
                text = { Text("This permanently deletes the uploaded image file from " + BuildConfig.DATA_BRANCH + ". Original default images cannot be deleted, and active images must first be removed from the gallery.") },
                confirmButton = {
                    Button(onClick = {
                        val target = pendingDeletePath
                        val credential = vault.read()
                        pendingDeletePath = null
                        if (target == null) return@Button
                        if (credential.isNullOrBlank()) {
                            status = "Save and verify the GitHub token before deleting images."
                        } else {
                            busy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { repository.deleteGalleryAsset(credential, target) }
                                    edit { root ->
                                        val library = root.optJSONObject("galleryLibrary") ?: JSONObject()
                                        val current = library.optJSONArray("images") ?: JSONArray()
                                        val updated = JSONArray()
                                        for (index in 0 until current.length()) if (current.optString(index) != target) updated.put(current.optString(index))
                                        library.put("images", updated)
                                        root.put("galleryLibrary", library)
                                    }
                                    status = "Deleted " + target + " from the GitHub image library."
                                } catch (e: Exception) {
                                    status = e.message ?: "Image deletion failed."
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    }, enabled = !busy) { Text("Delete image") }
                },
                dismissButton = { TextButton(onClick = { pendingDeletePath = null }, enabled = !busy) { Text("Keep image") } }
            )
        }

    }
}
