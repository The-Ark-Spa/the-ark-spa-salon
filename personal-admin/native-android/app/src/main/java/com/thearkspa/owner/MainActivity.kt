package com.thearkspa.owner

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import java.util.concurrent.Executor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val ArkDeep = Color(0xFF073F2D)
private val ArkGreen = Color(0xFF0D5A41)
private val ArkGold = Color(0xFFC99A3A)
private val ArkLightGold = Color(0xFFE7C66B)
private val ArkCream = Color(0xFFFBF6E9)
private val ArkMuted = Color(0xFFB8C9BE)
private val ArkColorScheme = lightColorScheme(
    primary = ArkGreen,
    onPrimary = ArkCream,
    secondary = ArkGold,
    onSecondary = Color(0xFF17251D),
    tertiary = ArkLightGold,
    background = ArkCream,
    onBackground = ArkDeep,
    surface = Color(0xFFFFFDF7),
    onSurface = ArkDeep,
    surfaceVariant = Color(0xFFF4EBD8),
    onSurfaceVariant = Color(0xFF65716B),
    outline = Color(0x59C99A3A)
)

private const val ArkLogoUrl =
    "https://raw.githubusercontent.com/The-Ark-Spa/the-ark-spa-salon/main/assets/ark-logo-reference.png"
private const val ArkBuddhaHeroUrl =
    "https://raw.githubusercontent.com/The-Ark-Spa/the-ark-spa-salon/main/assets/file_00000000ea10820ebfc1debc0d55e022.png"

class MainActivity : FragmentActivity() {
    private lateinit var bindingStore: DeviceBindingStore
    private lateinit var biometricPrompt: BiometricPrompt
    private var isUnlocked by mutableStateOf(false)
    private var securityMessage by mutableStateOf("Authenticate to open your private owner app.")
    private var securityReady = false
    private var authenticationInProgress = false
    private var firstEnrollment = false
    private var supportedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        bindingStore = DeviceBindingStore(applicationContext)
        firstEnrollment = !bindingStore.isBound()

        val executor: Executor = ContextCompat.getMainExecutor(this)
        biometricPrompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    authenticationInProgress = false
                    try {
                        if (firstEnrollment) {
                            bindingStore.bindThisInstall()
                            firstEnrollment = false
                        } else if (!bindingStore.verifyThisInstall()) {
                            securityMessage =
                                "This device authorization could not be verified. Access remains locked. Reinstall the app to enroll this device again."
                            isUnlocked = false
                            return
                        }
                        isUnlocked = true
                        securityMessage = "This device is authorized for the owner app."
                    } catch (_: Exception) {
                        isUnlocked = false
                        securityMessage =
                            "Secure device enrollment failed. Check device security settings and try again."
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authenticationInProgress = false
                    isUnlocked = false
                    securityMessage = "Authentication not completed. $errString"
                }

                override fun onAuthenticationFailed() {
                    securityMessage = "Not recognized. Try again."
                }
            }
        )

        setContent {
            MaterialTheme(colorScheme = ArkColorScheme) {
                if (isUnlocked) {
                    ArkOwnerApp()
                } else {
                    OwnerLockScreen(
                        isFirstEnrollment = firstEnrollment,
                        message = securityMessage,
                        onAuthenticate = ::authenticateOwner,
                        onOpenSecuritySettings = {
                            startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                        }
                    )
                }
            }
        }
        securityReady = true
    }

    override fun onStart() {
        super.onStart()
        if (securityReady && !isUnlocked) authenticateOwner()
    }

    override fun onStop() {
        if (isUnlocked) {
            isUnlocked = false
            securityMessage = "App locked because it moved to the background."
        }
        authenticationInProgress = false
        super.onStop()
    }

    private fun authenticateOwner() {
        if (!securityReady || authenticationInProgress || isUnlocked) return

        supportedAuthenticators =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            }

        val biometricManager = BiometricManager.from(this)
        when (biometricManager.canAuthenticate(supportedAuthenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                val promptBuilder = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("The Ark Spa — Owner Access")
                    .setSubtitle(
                        if (firstEnrollment) {
                            "Verify to register this device as the owner's device."
                        } else {
                            "Verify your identity to unlock the owner app."
                        }
                    )
                    .setAllowedAuthenticators(supportedAuthenticators)

                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    promptBuilder.setNegativeButtonText("Cancel")
                }

                authenticationInProgress = true
                biometricPrompt.authenticate(promptBuilder.build())
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                securityMessage =
                    "No supported screen-lock or biometric credential is enrolled. Set up device security, then return here."
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                securityMessage =
                    "This device has no supported biometric hardware. Owner access stays locked."
            }
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                securityMessage =
                    "Device authentication is temporarily unavailable. Try again shortly."
            }
            else -> {
                securityMessage =
                    "A secure device credential is required before this app can be opened."
            }
        }
    }
}

private data class ModuleCard(val title: String, val subtitle: String, val icon: ImageVector)

@Composable
private fun OwnerLockScreen(
    isFirstEnrollment: Boolean,
    message: String,
    onAuthenticate: () -> Unit,
    onOpenSecuritySettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFBF6E9), Color(0xFFFFFDF7), Color(0xFFF4EBD8))
                )
            )
            .padding(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(25.dp),
                color = ArkCream,
                modifier = Modifier.size(76.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = ArkLogoUrl,
                        contentDescription = "The Ark Spa logo",
                        modifier = Modifier.padding(7.dp).fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "THE ARK SPA & SALON",
                color = ArkLightGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (isFirstEnrollment) "Secure this device" else "Owner access locked",
                color = ArkCream,
                fontSize = 25.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Icon(
                if (isFirstEnrollment) Icons.Rounded.Fingerprint else Icons.Rounded.Lock,
                contentDescription = null,
                tint = ArkLightGold,
                modifier = Modifier.size(42.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (isFirstEnrollment) {
                    "Use your phone's biometric or secure screen credential to bind this app installation to this device."
                } else {
                    "Authenticate with your phone's secure screen credential to continue. The app locks again when sent to the background."
                },
                color = ArkMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(18.dp))
            Surface(
                color = Color(0xFF092D20),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = ArkLightGold)
                    Text(message, color = ArkCream, fontSize = 11.sp, lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAuthenticate,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArkGold,
                    contentColor = Color(0xFF17251D)
                )
            ) {
                Text(
                    if (isFirstEnrollment) "Register This Device" else "Unlock Owner App",
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = onOpenSecuritySettings) {
                Text("Open phone security settings", color = ArkLightGold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "OWNER ONLY · DEVICE-BOUND ACCESS",
                color = ArkMuted,
                fontSize = 9.sp,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable
private fun ArkOwnerApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showWebsitePreview by rememberSaveable { mutableStateOf(false) }
    val stateHolder = rememberSaveableStateHolder()
    val tabs = listOf("Home", "Manage", "Booking", "Settings")
    val icons = listOf(
        Icons.Rounded.Dashboard,
        Icons.Rounded.Language,
        Icons.Rounded.CalendarMonth,
        Icons.Rounded.Settings
    )
    MaterialTheme(colorScheme = ArkColorScheme) {
        Scaffold(
            containerColor = ArkCream,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF05291E), contentColor = ArkCream) {
                    tabs.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icons[index], contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { insets ->
            Surface(
                modifier = Modifier.fillMaxSize().padding(insets),
                color = ArkCream
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    stateHolder.SaveableStateProvider("home-tab") {
                        if (selectedTab == 0) {
                            if (showWebsitePreview) WebsitePreviewScreen(onBack = { showWebsitePreview = false })
                            else HomeScreen { module ->
                                when (module) {
                                    "Website Preview" -> showWebsitePreview = true
                                    "Manage" -> selectedTab = 1
                                    "Appointments" -> selectedTab = 2
                                    "Settings" -> selectedTab = 3
                                }
                            }
                        }
                    }
                    stateHolder.SaveableStateProvider("manage-tab") {
                        if (selectedTab == 1) WebsiteIntegrationScreen()
                    }
                    stateHolder.SaveableStateProvider("booking-tab") {
                        if (selectedTab == 2) BookingManagementScreen()
                    }
                    stateHolder.SaveableStateProvider("settings-tab") {
                        if (selectedTab == 3) SettingsOverviewScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF4EBD8))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, color = ArkGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Color(0xFF65716B), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
        }
    }
}

@Composable
private fun HomeScreen(onModuleClick: (String) -> Unit) {
    val context = LocalContext.current
    var summaryValues by remember { mutableStateOf(listOf("—", "—", "—", "—")) }
    var summaryStatus by remember { mutableStateOf("Connect GitHub in Settings to load live counts.") }
    LaunchedEffect(Unit) {
        val token = GitHubTokenVault(context.applicationContext).read()
        if (!token.isNullOrBlank()) {
            try {
                val website = withContext(Dispatchers.IO) { GitHubWebsiteRepository().read(token) }
                val privateData = withContext(Dispatchers.IO) { GitHubPrivateDataRepository().readAppointments(token) }
                val content = JSONObject(website.content)
                summaryValues = listOf(
                    (content.optJSONArray("menu")?.length() ?: 0).toString(),
                    (content.optJSONArray("offers")?.length() ?: 0).toString(),
                    (content.optJSONArray("gallery")?.length() ?: 0).toString(),
                    privateData.appointments.size.toString()
                )
                summaryStatus = "Live counts · synced from both GitHub repositories"
            } catch (error: Exception) {
                summaryStatus = error.message ?: "Live summary could not be refreshed."
            }
        }
    }
    val modules = listOf(
        ModuleCard("Website Preview", "View the live public website", Icons.Rounded.Language),
        ModuleCard("Manage", "Rates, offers & website content", Icons.Rounded.Dashboard),
        ModuleCard("Appointments", "Booking controls & private inbox", Icons.Rounded.CalendarMonth),
        ModuleCard("Settings", "Backup & system health", Icons.Rounded.Settings)
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C563D), ArkDeep, Color(0xFF03170F))
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(ArkCream),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ArkLogoUrl,
                    contentDescription = "The Ark Spa logo",
                    modifier = Modifier.size(48.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "THE ARK SPA & SALON",
                    color = ArkDeep,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp
                )
                Text(
                    "Owner Control Centre",
                    color = ArkDeep,
                    fontSize = 20.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold
                )
                Text("Your private business companion", color = Color(0xFF65716B), fontSize = 10.sp)
            }
            Surface(shape = CircleShape, color = ArkGreen) {
                Text(
                    "OWNER",
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    color = ArkLightGold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth().height(204.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF104B36))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = ArkBuddhaHeroUrl,
                    contentDescription = "The Ark Spa website Buddha hero artwork",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x1203170F),
                                0.42f to Color(0x2203170F),
                                1.0f to Color(0xE603170F)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Text(
                        "THE ARK SPA",
                        color = ArkLightGold,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "A space to relax.",
                        color = ArkCream,
                        fontSize = 23.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Your business, in the palm of your hand.",
                        color = Color(0xFFE4EAE5),
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7))
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("MANAGEMENT SUMMARY", color = ArkDeep, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryMetricCard("THERAPIES", summaryValues[0], Modifier.weight(1f))
                    SummaryMetricCard("OFFERS", summaryValues[1], Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryMetricCard("GALLERY", summaryValues[2], Modifier.weight(1f))
                    SummaryMetricCard("APPOINTMENTS", summaryValues[3], Modifier.weight(1f))
                }
                Text(summaryStatus, color = Color(0xFF65716B), fontSize = 9.sp)
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "QUICK ACCESS",
                color = ArkDeep,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.7.sp
            )
            Text("OWNER ONLY", color = ArkMuted, fontSize = 9.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(10.dp))

        modules.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { module ->
                    Card(
                        modifier = Modifier.weight(1f).height(112.dp).clickable { onModuleClick(module.title) },
                        shape = RoundedCornerShape(17.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                module.icon,
                                contentDescription = null,
                                tint = ArkLightGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(9.dp))
                            Text(
                                module.title,
                                color = ArkDeep,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(module.subtitle, color = Color(0xFF65716B), fontSize = 9.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFFFFDF7),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Surface(color = ArkGold, shape = CircleShape, modifier = Modifier.size(7.dp)) {}
                Text(
                    "Private owner app · Device protected",
                    color = Color(0xFF65716B),
                    fontSize = 10.sp
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OverviewScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(ArkCream).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("← Back to Home", color = ArkGreen) }
        Text("BUSINESS OVERVIEW", color = ArkGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Text("The Ark Spa at a glance", color = ArkDeep, fontSize = 24.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
        listOf(
            "Website content" to "Edit services, rates, gallery, brand and contact details in Manage",
            "Offers" to "Manage discounts and special promotions in Manage",
            "Appointments" to "WhatsApp booking remains active; website appointment submission stays OFF",
            "Connection & backups" to "GitHub connection, live check, backup and restore are in Settings"
        ).forEach { (heading, detail) ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7))) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(heading, color = ArkGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(detail, color = Color(0xFF65716B), fontSize = 11.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, description: String) {
    Column(
        modifier = Modifier.fillMaxSize().background(ArkCream).padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            title,
            color = ArkDeep,
            fontSize = 23.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        Text(description, color = ArkDeep, fontSize = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            "FEATURE INTEGRATION PENDING",
            color = ArkGold,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}
