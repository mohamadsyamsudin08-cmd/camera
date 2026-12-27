package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.camera.CameraCapabilities
import com.example.data.local.DeviceIdentityManager
import com.example.data.model.UiState
import com.example.data.repository.AdzkhaRepository
import com.example.service.CameraStreamingService
import com.example.ui.components.SplashScreenOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CameraDeviceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MenuDetailPage
import com.example.ui.screens.MenuHubScreen
import com.example.ui.screens.PairingQrScreen
import com.example.ui.screens.PinLockOverlay
import com.example.ui.screens.RemoteControllerScreen
import com.example.ui.screens.TrustedDevicesScreen
import com.example.ui.theme.AdzkhaTheme
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateNavy
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import com.example.viewmodel.AdzkhaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Beranda", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    CAMERA("Kamera", Icons.Filled.Videocam, Icons.Outlined.Videocam),
    REMOTE("Remote", Icons.Filled.CastConnected, Icons.Outlined.CastConnected),
    TRUSTED("Trusted", Icons.Filled.Shield, Icons.Outlined.Shield),
    MENU("Menu", Icons.Filled.GridView, Icons.Outlined.GridView)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CameraStreamingService.ensureNotificationChannels(this)
        setContent {
            AdzkhaTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    LaunchedEffect(Unit) {
        delay(800L)
        showSplash = false
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                allowAutoSignIn = !showSplash,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AdzkhaAuthenticatedShell(
                    currentUserId = uid,
                    displayName = user.displayName ?: "Pengguna Adzkha",
                    email = user.email,
                    photoUrl = user.photoUrl?.toString()
                )
            }
        }

        AnimatedVisibility(visible = showSplash, exit = fadeOut()) {
            SplashScreenOverlay()
        }
    }
}

@Composable
private fun AdzkhaAuthenticatedShell(
    currentUserId: String,
    displayName: String,
    email: String?,
    photoUrl: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AdzkhaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = AdzkhaRepository(db)
                val identity = DeviceIdentityManager(app)
                AdzkhaViewModel(
                    repository = repo,
                    identityManager = identity,
                    currentUserId = currentUserId,
                    userDisplayName = displayName,
                    userEmail = email,
                    userPhotoUrl = photoUrl,
                    inspectHardware = { CameraCapabilities.inspect(app) }
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val pairingState by viewModel.pairingCodesState.collectAsStateWithLifecycle()
    val trustedState by viewModel.trustedDevicesState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()

    val telemetry by viewModel.localTelemetry.collectAsStateWithLifecycle()
    val hwInfo by viewModel.hardwareInfo.collectAsStateWithLifecycle()
    val selectedLens by viewModel.selectedLens.collectAsStateWithLifecycle()
    val selectedResolution by viewModel.selectedResolution.collectAsStateWithLifecycle()
    val targetFps by viewModel.targetFps.collectAsStateWithLifecycle()
    val micEnabled by viewModel.micEnabled.collectAsStateWithLifecycle()
    val screenOffEnabled by viewModel.screenOffEnabled.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val latencyMode by viewModel.latencyMode.collectAsStateWithLifecycle()
    val adaptiveBitrate by viewModel.adaptiveBitrate.collectAsStateWithLifecycle()
    val deviceRole by viewModel.deviceRole.collectAsStateWithLifecycle()
    val streamingActive by viewModel.streamingActive.collectAsStateWithLifecycle()
    val activeRemoteSessionId by viewModel.activeRemoteSessionId.collectAsStateWithLifecycle()
    val activeQr by viewModel.activeQr.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val pinUnlocked by viewModel.pinUnlocked.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var showPairingOverlay by remember { mutableStateOf(false) }
    var menuDetailPage by remember { mutableStateOf<MenuDetailPage?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    if (!pinUnlocked && profile != null && profile.pinEnabled && profile.securityPinHash.isNotBlank()) {
        PinLockOverlay(onVerify = { pin -> viewModel.verifyPin(pin, profile) })
        return
    }

    if (showPairingOverlay) {
        BackHandler { showPairingOverlay = false }
    } else if (currentTab != MainTab.DASHBOARD && menuDetailPage == null) {
        BackHandler { currentTab = MainTab.DASHBOARD }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !showPairingOverlay) {
                    NavigationBar(
                        containerColor = DeepNavy,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    if (tab != MainTab.MENU) menuDetailPage = null
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = SlateNavy,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !showPairingOverlay) {
                    NavigationRail(containerColor = DeepNavy) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    if (tab != MainTab.MENU) menuDetailPage = null
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = SlateNavy,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (showPairingOverlay) {
                        Scaffold(
                            containerColor = ObsidianBg,
                            topBar = {
                                Row(
                                    modifier = Modifier
                                        .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    androidx.compose.material3.TextButton(
                                        onClick = { showPairingOverlay = false },
                                        modifier = Modifier.testTag("close_pairing_button")
                                    ) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = null, tint = ElectricBlue)
                                        androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 6.dp))
                                        Text("Kembali dari Pairing QR", color = TextWhite)
                                    }
                                }
                            }
                        ) { pairPad ->
                            Box(modifier = Modifier.padding(pairPad)) {
                                PairingQrScreen(
                                    activeQr = activeQr,
                                    pairingState = pairingState,
                                    onGenerateCode = { mins -> viewModel.generatePairingCode(mins) },
                                    onSubmitCode = { code -> viewModel.requestPairingByCode(code) },
                                    onApprovePairing = { req -> viewModel.approvePairingRequest(req) },
                                    onRejectPairing = { req -> viewModel.rejectPairingRequest(req) }
                                )
                            }
                        }
                    } else {
                        when (currentTab) {
                            MainTab.DASHBOARD -> DashboardScreen(
                                telemetry = telemetry,
                                profileState = profileState,
                                devicesState = devicesState,
                                pairingState = pairingState,
                                trustedState = trustedState,
                                sessionsState = sessionsState,
                                notificationsState = notificationsState,
                                streamingActive = streamingActive,
                                onOpenCameraDevice = { currentTab = MainTab.CAMERA },
                                onOpenRemoteController = { currentTab = MainTab.REMOTE },
                                onOpenPairingQr = { showPairingOverlay = true },
                                onOpenTrusted = { currentTab = MainTab.TRUSTED },
                                onOpenNotifications = {
                                    currentTab = MainTab.MENU
                                    menuDetailPage = MenuDetailPage.NOTIFICATIONS
                                },
                                onOpenTurnConfig = {
                                    currentTab = MainTab.MENU
                                    menuDetailPage = MenuDetailPage.PRIVACY_SECURITY
                                },
                                onRefreshTelemetry = { viewModel.refreshTelemetry() },
                                onApprovePairing = { req -> viewModel.approvePairingRequest(req) },
                                onRejectPairing = { req -> viewModel.rejectPairingRequest(req) },
                                onEmergencyStop = {
                                    CameraStreamingService.stop(context)
                                    viewModel.stopCameraStreaming(emergency = true)
                                }
                            )

                            MainTab.CAMERA -> CameraDeviceScreen(
                                telemetry = telemetry,
                                hardwareInfo = hwInfo,
                                selectedLens = selectedLens,
                                selectedResolution = selectedResolution,
                                targetFps = targetFps,
                                micEnabled = micEnabled,
                                screenOffEnabled = screenOffEnabled,
                                audioQuality = audioQuality,
                                latencyMode = latencyMode,
                                adaptiveBitrate = adaptiveBitrate,
                                streamingActive = streamingActive,
                                onSelectLens = { viewModel.setCameraLens(it) },
                                onSwitchLens = { viewModel.switchLens() },
                                onUpdateVideoSettings = { r, f, l, a -> viewModel.updateVideoSettings(r, f, l, a) },
                                onUpdateAudioSettings = { m, q -> viewModel.updateAudioSettings(m, q) },
                                onSetScreenOffEnabled = { viewModel.setScreenOffEnabled(it) },
                                onStartStreaming = { micOk -> viewModel.startCameraStreamingSession(micOk) },
                                onStopStreaming = { emerg -> viewModel.stopCameraStreaming(emerg) },
                                onUploadFrame = { b64, fps -> viewModel.uploadLivePreviewFrame(b64, fps) }
                            )

                            MainTab.REMOTE -> RemoteControllerScreen(
                                localDeviceId = telemetry.deviceId,
                                devicesState = devicesState,
                                sessionsState = sessionsState,
                                activeSessionId = activeRemoteSessionId,
                                onConnectDevice = { viewModel.connectToRemoteCamera(it) },
                                onSelectSession = { viewModel.selectRemoteSession(it) },
                                onSendCommand = { sid, map, lbl -> viewModel.sendRemoteCommand(sid, map, lbl) },
                                onEndSession = { sid -> viewModel.endRemoteSession(sid) }
                            )

                            MainTab.TRUSTED -> TrustedDevicesScreen(
                                trustedState = trustedState,
                                onOpenPairing = { showPairingOverlay = true },
                                onUpdatePermissions = { t, f, b, m, s, e, min ->
                                    viewModel.updateTrustedPermissions(t, f, b, m, s, e, min)
                                },
                                onRevoke = { viewModel.revokeTrustedDevice(it) },
                                onDelete = { viewModel.deleteTrustedDevice(it) }
                            )

                            MainTab.MENU -> MenuHubScreen(
                                activePage = menuDetailPage,
                                onSelectPage = { menuDetailPage = it },
                                onJumpPairing = { showPairingOverlay = true },
                                telemetry = telemetry,
                                hardwareInfo = hwInfo,
                                profileState = profileState,
                                devicesState = devicesState,
                                historyState = historyState,
                                notificationsState = notificationsState,
                                selectedResolution = selectedResolution,
                                targetFps = targetFps,
                                latencyMode = latencyMode,
                                adaptiveBitrate = adaptiveBitrate,
                                micEnabled = micEnabled,
                                audioQuality = audioQuality,
                                screenOffEnabled = screenOffEnabled,
                                deviceRole = deviceRole,
                                onUpdateVideoSettings = { r, f, l, a -> viewModel.updateVideoSettings(r, f, l, a) },
                                onUpdateAudioSettings = { m, q -> viewModel.updateAudioSettings(m, q) },
                                onSetScreenOffEnabled = { viewModel.setScreenOffEnabled(it) },
                                onSetDeviceRole = { viewModel.setDeviceRole(it) },
                                onRenameDevice = { viewModel.renameLocalDevice(it) },
                                onDeleteDevice = { viewModel.deleteManagedDevice(it) },
                                onUpdateProfileName = { viewModel.updateProfileName(it) },
                                onSavePin = { p, en, min -> viewModel.saveSecurityPin(p, en, min) },
                                onLockNow = { viewModel.lockWithPin() },
                                onSaveServerConfig = { t, u, s -> viewModel.saveServerConfig(t, u, s) },
                                onMarkNotificationRead = { viewModel.markNotificationRead(it) },
                                onDeleteNotification = { viewModel.deleteNotification(it) },
                                onSignOut = {
                                    CameraStreamingService.stop(context)
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        beforeFirebaseSignOut = { viewModel.prepareSignOut() }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
