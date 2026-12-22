package com.thearkspa.owner

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.Executor

private val ArkDeep = Color(0xFF073F2D)
private val ArkGreen = Color(0xFF0D5A41)
private val ArkGold = Color(0xFFC99A3A)
private val ArkLightGold = Color(0xFFE7C66B)
private val ArkCream = Color(0xFFFBF6E9)
private val ArkInk = Color(0xFF30271F)
private val ArkMuted = Color(0xFF786C5D)

class MainActivity : FragmentActivity() {
    private lateinit var deviceBinding: DeviceBindingStore
    private var unlocked by mutableStateOf(false)
    private var lockMessage by mutableStateOf("Authenticate to open your private owner app.")
    private var ready = false
    private var authenticating = false
    private var firstEnrollment = false
    private lateinit var prompt: BiometricPrompt
    private var authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        deviceBinding = DeviceBindingStore(applicationContext)
        firstEnrollment = !deviceBinding.isBound()
        val executor: Executor = ContextCompat.getMainExecutor(this)
        prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authenticating = false
                try {
                    if (firstEnrollment) {
                        deviceBinding.bindThisInstall()
                        firstEnrollment = false
                    } else if (!deviceBinding.verifyThisInstall()) {
                        lockMessage = "This device authorization could not be verified."
                        unlocked = false
                        return
                    }
                    lockMessage = "This device is authorized."
                    unlocked = true
                } catch (_: Exception) {
                    unlocked = false
                    lockMessage = "Secure device enrollment failed. Check device security settings."
                }
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                authenticating = false
                unlocked = false
                lockMessage = "Authentication not completed. $errString"
            }
            override fun onAuthenticationFailed() { lockMessage = "Not recognized. Try again." }
        })
        setContent {
            ArkTheme {
                if (unlocked) OwnerRoot(onLock = { unlocked = false }) else LockScreen(
                    message = lockMessage,
                    onUnlock = ::authenticateOwner,
                    onSecuritySettings = { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                )
            }
        }
        ready = true
    }

    override fun onStart() {
        super.onStart()
        if (ready && !unlocked) authenticateOwner()
    }

    override fun onStop() {
        if (unlocked) {
            unlocked = false
            lockMessage = "App locked because it moved to the background."
        }
        authenticating = false
        super.onStop()
    }

    private fun authenticateOwner() {
        if (!ready || authenticating || unlocked) return
        authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else BiometricManager.Authenticators.BIOMETRIC_STRONG
        when (BiometricManager.from(this).canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                val builder = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("The Ark Spa — Owner Access")
                    .setSubtitle(if (firstEnrollment) "Verify to register this device." else "Verify to unlock the owner app.")
                    .setAllowedAuthenticators(authenticators)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) builder.setNegativeButtonText("Cancel")
                authenticating = true
                prompt.authenticate(builder.build())
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> lockMessage = "Set a screen lock or strong biometric before using the owner app."
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> lockMessage = "This device has no supported biometric hardware."
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> lockMessage = "Device authentication is temporarily unavailable."
            else -> lockMessage = "A secure device credential is required."
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArkTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = ArkDeep, onPrimary = Color.White, secondary = ArkGold,
        onSecondary = ArkInk, background = ArkCream, surface = Color.White, onSurface = ArkInk
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun LockScreen(message: String, onUnlock: () -> Unit, onSecuritySettings: () -> Unit) {
    Surface(color = ArkDeep, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("THE ARK SPA & SALON", color = ArkLightGold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Text("Owner Access", color = ArkCream, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text(message, color = ArkCream, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onUnlock, colors = ButtonDefaults.buttonColors(containerColor = ArkGold)) { Text("Unlock securely", color = ArkDeep) }
            TextButton(onClick = onSecuritySettings) { Text("Device security settings", color = ArkLightGold) }
        }
    }
}

@Composable
private fun OwnerRoot(onLock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { ArkApiClient() }
    val sessionStore = remember { SecureSessionStore(context.applicationContext) }
    var token by remember { mutableStateOf<String?>(null) }
    var checkingSession by remember { mutableStateOf(true) }
    var loginError by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<ArkUpdate?>(null) }
    var updateMessage by remember { mutableStateOf("") }
    var updateDialogDismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val saved = sessionStore.read()
        if (!saved.isNullOrBlank() && api.verify(saved)) token = saved else sessionStore.clear()
        checkingSession = false
    }
    LaunchedEffect(Unit) {
        try { update = UpdateManager.checkAvailable() } catch (_: Exception) { /* Update check must not block app startup. */ }
    }

    if (checkingSession) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ArkGold) }
    } else if (token.isNullOrBlank()) {
        LoginScreen(error = loginError, onLogin = { id, password ->
            loginError = ""
            try {
                val newToken = api.login(id, password)
                sessionStore.save(newToken)
                token = newToken
            } catch (e: Exception) { loginError = e.message ?: "Login failed." }
        })
    } else {
        MainShell(
            token = token!!, api = api, update = update, updateMessage = updateMessage,
            onUpdateMessage = { updateMessage = it },
            onCheckUpdate = {
                scope.launch {
                    try {
                        update = UpdateManager.checkAvailable()
                        updateMessage = if (update == null) "The app is up to date." else "Version ${update!!.versionName} is ready."
                    } catch (e: Exception) { updateMessage = e.message ?: "Update check failed." }
                }
            },
            onInstallUpdate = {
                val available = update
                if (available != null) scope.launch {
                    try { updateMessage = UpdateManager.downloadAndInstall(context, available) }
                    catch (e: Exception) { updateMessage = e.message ?: "Update could not be installed." }
                }
            },
            onLogout = { sessionStore.clear(); token = null },
            onLock = onLock
        )
    }

    // Keep update discovery independent of owner login so the in-app update prompt
    // can appear as soon as the secure app shell is opened.
    if (update != null && !updateDialogDismissed) {
        AlertDialog(
            onDismissRequest = { updateDialogDismissed = true },
            title = { Text("The Ark Spa app update is available") },
            text = { Text("Version ${update!!.versionName} is ready. Update inside the app.") },
            confirmButton = {
                TextButton(onClick = {
                    val available = update
                    if (available != null) scope.launch {
                        try { updateMessage = UpdateManager.downloadAndInstall(context, available) }
                        catch (e: Exception) { updateMessage = e.message ?: "Update could not be installed." }
                    }
                    updateDialogDismissed = true
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { updateDialogDismissed = true }) { Text("Later") } }
        )
    }
}

@Composable
private fun LoginScreen(error: String, onLogin: suspend (String, String) -> Unit) {
    var id by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Surface(color = ArkDeep, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).wrapContentHeight(Alignment.CenterVertically), verticalArrangement = Arrangement.Center) {
            Text("THE ARK SPA & SALON", color = ArkLightGold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("Owner App", color = ArkCream, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Text("Sign in with your existing Server Admin account.", color = ArkCream.copy(alpha = .8f))
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(id, { id = it }, label = { Text("Server Admin ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
            if (error.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(error, color = Color(0xFFFFB4AB), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(18.dp))
            Button(
                enabled = !busy && id.isNotBlank() && password.isNotBlank(),
                onClick = {
                    busy = true
                    scope.launch { try { onLogin(id, password); password = "" } finally { busy = false } }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ArkGold)
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = ArkDeep)
                else Text("Secure Login", color = ArkDeep, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private enum class OwnerTab(val label: String) { HOME("Home"), MANAGE("Manage"), BOOKINGS("Bookings"), SETTINGS("Settings") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(
    token: String, api: ArkApiClient, update: ArkUpdate?, updateMessage: String,
    onUpdateMessage: (String) -> Unit, onCheckUpdate: () -> Unit, onInstallUpdate: () -> Unit,
    onLogout: () -> Unit, onLock: () -> Unit
) {
    var selected by remember { mutableStateOf(OwnerTab.HOME) }
    BackHandler(enabled = selected != OwnerTab.HOME) { selected = OwnerTab.HOME }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column {
                    Text("THE ARK SPA & SALON", style = MaterialTheme.typography.labelSmall, color = ArkGold)
                    Text(selected.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ArkDeep, titleContentColor = ArkCream)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = ArkDeep, contentColor = ArkCream) {
                OwnerTab.values().forEach { tab ->
                    val icon = when (tab) {
                        OwnerTab.HOME -> Icons.Rounded.Home
                        OwnerTab.MANAGE -> Icons.Rounded.EditNote
                        OwnerTab.BOOKINGS -> Icons.Rounded.CalendarMonth
                        OwnerTab.SETTINGS -> Icons.Rounded.Settings
                    }
                    NavigationBarItem(
                        selected = selected == tab, onClick = { selected = tab },
                        icon = { Icon(icon, contentDescription = tab.label) }, label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ArkDeep, selectedTextColor = ArkLightGold, indicatorColor = ArkGold,
                            unselectedIconColor = ArkCream.copy(alpha = .75f), unselectedTextColor = ArkCream.copy(alpha = .75f)
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(ArkCream)) {
            when (selected) {
                OwnerTab.HOME -> HomeWebsiteScreen()
                OwnerTab.MANAGE -> ManageScreen(api, token)
                OwnerTab.BOOKINGS -> BookingsScreen(api, token)
                OwnerTab.SETTINGS -> SettingsScreen(api, token, update, updateMessage, onCheckUpdate, onInstallUpdate, onLogout, onLock)
            }
        }
    }
}

@Composable
private fun HomeWebsiteScreen() {
    AndroidView(factory = { context ->
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val uri = request.url
                    if (uri.host == "the-ark-spa.github.io") return false
                    return try { view.context.startActivity(Intent(Intent.ACTION_VIEW, uri)); true } catch (_: Exception) { true }
                }
            }
            loadUrl(ArkApiClient.WEBSITE_URL)
        }
    }, modifier = Modifier.fillMaxSize())
}

@Composable
private fun ManageScreen(api: ArkApiClient, token: String) {
    val scope = rememberCoroutineScope()
    var document by remember { mutableStateOf<JSONObject?>(null) }
    var sha by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var brandName by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("") }
    var rates by remember { mutableStateOf(listOf<String>()) }
    var offerActive by remember { mutableStateOf(listOf<Boolean>()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Loading live website content…") }

    suspend fun load() {
        busy = true
        try {
            val snapshot = api.loadPublicContent(token)
            val d = snapshot.document
            document = d; sha = snapshot.sha
            phone = d.optString("phone"); whatsapp = d.optString("whatsapp"); address = d.optString("address")
            val brand = d.optJSONObject("brand") ?: JSONObject()
            brandName = brand.optString("name"); tagline = brand.optString("tagline")
            val menu = d.optJSONArray("menu") ?: JSONArray()
            rates = (0 until menu.length()).map { menu.optJSONObject(it)?.optString("rate").orEmpty() }
            val offers = d.optJSONArray("offers") ?: JSONArray()
            offerActive = (0 until offers.length()).map { offers.optJSONObject(it)?.optBoolean("active", true) ?: true }
            message = "Loaded from the live website repository."
        } catch (e: Exception) { message = e.message ?: "Website data could not be loaded." }
        finally { busy = false }
    }
    LaunchedEffect(token) { load() }

    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text("Website content", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ArkDeep)
        Text("Changes save through the existing website API.", style = MaterialTheme.typography.bodySmall, color = ArkMuted)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodySmall, color = ArkGreen)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Business information", fontWeight = FontWeight.Bold, color = ArkDeep)
                        OutlinedTextField(phone, { phone = it }, label = { Text("Business phone") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(whatsapp, { whatsapp = it }, label = { Text("WhatsApp number") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(address, { address = it }, label = { Text("Business address") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(brandName, { brandName = it }, label = { Text("Brand name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(tagline, { tagline = it }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item { Text("Therapies & rates", style = MaterialTheme.typography.titleMedium, color = ArkDeep, fontWeight = FontWeight.Bold) }
            val menu = document?.optJSONArray("menu") ?: JSONArray()
            itemsIndexed(rates) { index, rate ->
                val name = menu.optJSONObject(index)?.optString("name").orEmpty()
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(name, color = ArkDeep, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(rate, { next -> rates = rates.toMutableList().also { it[index] = next } }, label = { Text("Rate") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Offers & discounts", fontWeight = FontWeight.Bold, color = ArkDeep)
                        val offers = document?.optJSONArray("offers") ?: JSONArray()
                        for (i in 0 until offers.length()) {
                            val title = offers.optJSONObject(i)?.optString("title").orEmpty().ifBlank { "Offer ${i + 1}" }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = offerActive.getOrNull(i) ?: true, onCheckedChange = { checked ->
                                    offerActive = offerActive.toMutableList().also { if (i < it.size) it[i] = checked }
                                })
                                Text(title, color = ArkInk)
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { scope.launch { load() } }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Refresh") }
                    Button(
                        onClick = {
                            val current = document ?: return@Button
                            scope.launch {
                                busy = true
                                try {
                                    val next = JSONObject(current.toString())
                                    next.put("phone", phone).put("whatsapp", whatsapp).put("address", address)
                                    val brand = next.optJSONObject("brand") ?: JSONObject()
                                    brand.put("name", brandName).put("tagline", tagline); next.put("brand", brand)
                                    val nextMenu = next.optJSONArray("menu") ?: JSONArray()
                                    for (i in 0 until minOf(nextMenu.length(), rates.size)) nextMenu.optJSONObject(i)?.put("rate", rates[i])
                                    val nextOffers = next.optJSONArray("offers") ?: JSONArray()
                                    for (i in 0 until minOf(nextOffers.length(), offerActive.size)) nextOffers.optJSONObject(i)?.put("active", offerActive[i])
                                    val saved = api.savePublicContent(token, next, sha)
                                    document = saved.document; sha = saved.sha
                                    message = "Saved and confirmed by GitHub."
                                } catch (e: Exception) { message = e.message ?: "Save failed." }
                                finally { busy = false }
                            }
                        },
                        enabled = !busy && document != null, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = ArkDeep)
                    ) { Text(if (busy) "Please wait…" else "Save website") }
                }
            }
        }
    }
}

@Composable
private fun BookingsScreen(api: ArkApiClient, token: String) {
    val scope = rememberCoroutineScope()
    var document by remember { mutableStateOf<JSONObject?>(null) }
    var sha by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var service by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Loading private appointments…") }

    suspend fun load() {
        busy = true
        try {
            val snapshot = api.loadAppointments(token)
            document = snapshot.document; sha = snapshot.sha
            message = "Private booking records are synced."
        } catch (e: Exception) { message = e.message ?: "Private bookings could not be loaded." }
        finally { busy = false }
    }
    suspend fun save(next: JSONObject) {
        val result = api.saveAppointments(token, next, sha)
        document = result.document; sha = result.sha
        message = "Booking changes saved to the private repository."
    }
    LaunchedEffect(token) { load() }

    val appointments = document?.optJSONArray("appointments") ?: JSONArray()
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text("Appointment management", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ArkDeep)
        Text(message, style = MaterialTheme.typography.bodySmall, color = ArkMuted)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(13.dp)) {
                        Text("Add appointment", color = ArkDeep, fontWeight = FontWeight.Bold)
                        OutlinedTextField(name, { name = it }, label = { Text("Customer name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(phone, { phone = it }, label = { Text("Mobile number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(service, { service = it }, label = { Text("Service") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(time, { time = it }, label = { Text("Time (HH:MM)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(
                            enabled = !busy && name.isNotBlank() && BookingValidation.validPhone(phone) && service.isNotBlank() &&
                                BookingValidation.validDate(date) && BookingValidation.validTime(time) && document != null,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val next = JSONObject(document!!.toString())
                                        val list = next.optJSONArray("appointments") ?: JSONArray()
                                        val record = JSONObject()
                                            .put("id", java.util.UUID.randomUUID().toString())
                                            .put("createdAt", Instant.now().toString())
                                            .put("status", "new")
                                            .put("customer", JSONObject().put("name", name.trim()).put("phone", phone.trim()))
                                            .put("service", JSONObject().put("name", service.trim()))
                                            .put("booking", JSONObject().put("date", date).put("time", time).put("channel", "app"))
                                        list.put(record); next.put("appointments", list).put("updatedAt", Instant.now().toString())
                                        save(next)
                                        name = ""; phone = ""; service = ""; date = ""; time = ""
                                    } catch (e: Exception) { message = e.message ?: "Appointment could not be saved." }
                                    finally { busy = false }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ArkDeep), modifier = Modifier.fillMaxWidth()
                        ) { Text("Save appointment") }
                    }
                }
            }
            item { Text("Booking records (${appointments.length()})", color = ArkDeep, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
            itemsIndexed((0 until appointments.length()).mapNotNull { appointments.optJSONObject(it) }.reversed()) { _, item ->
                val id = item.optString("id")
                val customer = item.optJSONObject("customer") ?: JSONObject()
                val booking = item.optJSONObject("booking") ?: JSONObject()
                val serviceData = item.optJSONObject("service") ?: JSONObject()
                val status = item.optString("status")
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(customer.optString("name"), color = ArkDeep, fontWeight = FontWeight.Bold)
                        Text("${serviceData.optString("name")} · ${booking.optString("date")} · ${booking.optString("time")}", color = ArkMuted)
                        Text(customer.optString("phone"), color = ArkInk)
                        Text("Status: $status", color = ArkGreen, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("confirmed", "completed", "cancelled", "no_show").forEach { nextStatus ->
                                TextButton(enabled = !busy && status != nextStatus, onClick = {
                                    scope.launch {
                                        busy = true
                                        try {
                                            val next = JSONObject(document!!.toString())
                                            val list = next.getJSONArray("appointments")
                                            for (i in 0 until list.length()) {
                                                val candidate = list.optJSONObject(i)
                                                if (candidate?.optString("id") == id) candidate.put("status", nextStatus)
                                            }
                                            next.put("updatedAt", Instant.now().toString()); save(next)
                                        } catch (e: Exception) { message = e.message ?: "Status update failed." }
                                        finally { busy = false }
                                    }
                                }) { Text(nextStatus.replace('_', ' ').replaceFirstChar { it.uppercase() }) }
                            }
                        }
                    }
                }
            }
            item { OutlinedButton(onClick = { scope.launch { load() } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Refresh bookings") } }
        }
    }
}

@Composable
private fun SettingsScreen(
    api: ArkApiClient, token: String, update: ArkUpdate?, updateMessage: String,
    onCheckUpdate: () -> Unit, onInstallUpdate: () -> Unit, onLogout: () -> Unit, onLock: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var health by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Connectivity has not been checked yet.") }

    suspend fun check() {
        busy = true
        try { health = api.healthCheck(); message = "Gateway health check completed." }
        catch (e: Exception) { message = e.message ?: "Gateway health check failed." }
        finally { busy = false }
    }
    LaunchedEffect(token) { check() }

    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text("System settings", style = MaterialTheme.typography.titleLarge, color = ArkDeep, fontWeight = FontWeight.Bold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Connectivity & system health", color = ArkDeep, fontWeight = FontWeight.Bold)
                        Text(message, color = ArkMuted, style = MaterialTheme.typography.bodySmall)
                        listOf("worker", "githubTokenConfigured", "privateRepo", "bookingRead", "bookingWrite").forEach { key ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(key, color = ArkInk)
                                Text(health?.opt(key)?.toString() ?: "—", color = ArkGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(onClick = { scope.launch { check() } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Check connection") }
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Backup & recovery", color = ArkDeep, fontWeight = FontWeight.Bold)
                        Text("Back up website content, appointments and owner settings together.", color = ArkMuted, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val result = api.createFullBackup(token)
                                    message = "Backup saved: ${result.optString("path")}"
                                } catch (e: Exception) { message = e.message ?: "Backup failed." }
                                finally { busy = false }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ArkDeep)) {
                            Text("Create full backup")
                        }
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("App updates", color = ArkDeep, fontWeight = FontWeight.Bold)
                        Text(if (update == null) "Current version: ${BuildConfig.VERSION_NAME}" else "Available: ${update.versionName} (build ${update.versionCode})", color = ArkMuted)
                        if (update != null) Button(onClick = onInstallUpdate, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ArkGold)) {
                            Text("Update The Ark App", color = ArkDeep)
                        }
                        OutlinedButton(onClick = onCheckUpdate, modifier = Modifier.fillMaxWidth()) { Text("Check for updates") }
                        if (updateMessage.isNotBlank()) Text(updateMessage, color = ArkGreen, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Security", color = ArkDeep, fontWeight = FontWeight.Bold)
                        Text("Device authentication is required when the app opens. Session tokens are encrypted with Android Keystore.", color = ArkMuted, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = onLock, modifier = Modifier.fillMaxWidth()) { Text("Lock app") }
                        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
                    }
                }
            }
        }
    }
}
