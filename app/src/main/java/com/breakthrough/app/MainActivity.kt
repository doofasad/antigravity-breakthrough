package com.breakthrough.app

import android.Manifest
import android.app.role.RoleManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.breakthrough.app.service.PermissionHelper
import com.breakthrough.app.ui.BreakthroughViewModel
import com.breakthrough.app.ui.screens.DigestLogScreen
import com.breakthrough.app.ui.screens.HomeScreen
import com.breakthrough.app.ui.screens.PermissionsScreen
import com.breakthrough.app.ui.screens.RulesScreen
import com.breakthrough.app.ui.screens.VipPickerScreen
import com.breakthrough.app.ui.theme.BreakthroughTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialTab = if (intent?.getStringExtra("open_tab") == "log") 3 else 0
        setContent {
            BreakthroughTheme {
                BreakthroughRoot(initialTab = initialTab)
            }
        }
    }
}

private data class NavItem(val label: String, val icon: ImageVector)

@Composable
fun BreakthroughRoot(
    initialTab: Int = 0,
    vm: BreakthroughViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by vm.settings.collectAsStateWithLifecycle()
    val vips by vm.vipContacts.collectAsStateWithLifecycle()
    val keywords by vm.urgentKeywords.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val digestItems by vm.digestItems.collectAsStateWithLifecycle()
    val undeliveredCount by vm.undeliveredDigestCount.collectAsStateWithLifecycle()
    val permissionStatus by vm.permissionStatus.collectAsStateWithLifecycle()
    val deviceContacts by vm.deviceContacts.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(initialTab) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { vm.refreshPermissions() }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.refreshPermissions()
        if (granted) vm.loadDeviceContacts()
    }

    val postNotifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { vm.refreshPermissions() }

    val phonePermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { vm.refreshPermissions() }

    val navItems = listOf(
        NavItem("Home", Icons.Default.Home),
        NavItem("Rules", Icons.Default.Tune),
        NavItem("VIPs", Icons.Default.Star),
        NavItem("Log", Icons.Default.History),
        NavItem("Health", Icons.Default.HealthAndSafety)
    )

    if (!settings.onboardingCompleted) {
        AlertDialog(
            onDismissRequest = { vm.completeOnboarding() },
            title = { Text("Welcome to Breakthrough") },
            text = {
                Column {
                    Text(
                        "2-minute setup: Breakthrough silences noise during Focus, lets VIPs, repeat callers & OTPs ring through, and summarizes the rest.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "1. Star your VIP contacts\n2. Grant DND & Call Screening in Health\n3. Tap Focus whenever you need quiet",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.completeOnboarding()
                        selectedTab = 4
                    }
                ) {
                    Text("Set Up Permissions")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.completeOnboarding() }) {
                    Text("Skip for Now")
                }
            }
        )
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                navItems.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    settings = settings,
                    logs = logs,
                    undeliveredDigestCount = undeliveredCount,
                    permissionStatus = permissionStatus,
                    onSelectMode = { mode -> vm.activateMode(mode, mode.defaultDurationMinutes) },
                    onDeliverDigest = { vm.deliverDigestNow() },
                    onOpenPermissions = { selectedTab = 4 },
                    onOpenLog = { selectedTab = 3 }
                )
                1 -> RulesScreen(
                    settings = settings,
                    vipCount = vips.size,
                    keywords = keywords,
                    onToggleVipRule = vm::setVipRuleEnabled,
                    onToggleRepeatCall = vm::setRepeatCallEnabled,
                    onUpdateRepeatCallParams = vm::setRepeatCallParams,
                    onToggleKeywordRule = vm::setKeywordRuleEnabled,
                    onAddKeyword = vm::addKeyword,
                    onRemoveKeyword = vm::removeKeyword,
                    onToggleDigest = vm::setDigestEnabled,
                    onOpenVips = { selectedTab = 2 }
                )
                2 -> VipPickerScreen(
                    vipContacts = vips,
                    deviceContacts = deviceContacts,
                    contactsPermissionGranted = permissionStatus.contactsGranted,
                    onRequestContactsPermission = {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    onLoadDeviceContacts = vm::loadDeviceContacts,
                    onAddVip = vm::addVipContact,
                    onRemoveVip = vm::removeVipContact
                )
                3 -> DigestLogScreen(
                    logs = logs,
                    digestItems = digestItems,
                    onDeliverDigest = vm::deliverDigestNow,
                    onClearDigest = vm::clearDigest
                )
                4 -> PermissionsScreen(
                    status = permissionStatus,
                    onOpenDndSettings = { context.startActivity(PermissionHelper.dndSettingsIntent()) },
                    onRequestCallScreeningRole = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val rm = context.getSystemService(RoleManager::class.java)
                            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                            }
                        }
                    },
                    onRequestPhoneAndCallLog = {
                        phonePermissionsLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_PHONE_STATE,
                                Manifest.permission.READ_CALL_LOG
                            )
                        )
                    },
                    onOpenNotificationListenerSettings = {
                        context.startActivity(PermissionHelper.notificationListenerSettingsIntent())
                    },
                    onOpenBatterySettings = {
                        context.startActivity(PermissionHelper.batteryOptimizationIntent(context))
                    },
                    onRequestPostNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenAppDetails = {
                        context.startActivity(PermissionHelper.appDetailsSettingsIntent(context))
                    }
                )
            }
        }
    }
}
