package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.BackendApiClient
import com.example.data.NetFastRepository
import com.example.network.NetworkTelemetryEngine
import com.example.security.IdentityManager
import com.example.security.LocalVaultStore
import com.example.security.UserPreferencesStore
import com.example.ui.components.AppUpdatePopupDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.BonusScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GamingScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StartupSplashScreen
import com.example.ui.screens.UserManualScreen
import com.example.ui.theme.NetFastTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.NetFastMainViewModel
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_GAMING = "gaming"
const val ROUTE_BONUS = "bonus"
const val ROUTE_PREMIUM = "premium"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_USER_MANUAL = "user_manual"
const val ROUTE_ABOUT = "about"
const val ROUTE_ADMIN_LOGIN = "admin_login"
const val ROUTE_ADMIN_DASHBOARD = "admin_dashboard"

@Composable
fun NetFastApp(isExpandedWidth: Boolean = false) {
    val mainViewModel: NetFastMainViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val identityManager = IdentityManager(app)
                val prefsStore = UserPreferencesStore(app)
                val localVault = LocalVaultStore(app)
                val telemetry = NetworkTelemetryEngine()
                val db = runCatching {
                    com.google.firebase.firestore.FirebaseFirestore.getInstance(
                        app.getString(R.string.firestore_database_id)
                    )
                }.onFailure { err ->
                    android.util.Log.e("NetFastInit", "Firestore initialization failed: ${err.message}", err)
                }.getOrNull()
                val repo = db?.let { NetFastRepository(it) }
                val api = BackendApiClient()
                NetFastMainViewModel(
                    appContext = app,
                    identityManager = identityManager,
                    preferencesStore = prefsStore,
                    telemetryEngine = telemetry,
                    repository = repo,
                    backendApiClient = api,
                    localVaultStore = localVault,
                )
            }
        },
    )

    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }

    NetFastTheme(darkTheme = preferences.darkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            NetFastNavHost(
                mainViewModel = mainViewModel,
                isExpandedWidth = isExpandedWidth,
                showSplash = showSplash,
            )
            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(animationSpec = tween(220)),
                exit = fadeOut(animationSpec = tween(380)),
            ) {
                StartupSplashScreen(
                    durationMs = 1450L,
                    onFinished = { showSplash = false },
                )
            }
        }
    }
}

@Composable
private fun NetFastNavHost(
    mainViewModel: NetFastMainViewModel,
    isExpandedWidth: Boolean,
    showSplash: Boolean,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val userProfile by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val optimizationState by mainViewModel.optimizationState.collectAsStateWithLifecycle()
    val telemetry by mainViewModel.telemetry.collectAsStateWithLifecycle()
    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val appSettings by mainViewModel.appSettings.collectAsStateWithLifecycle()
    val history by mainViewModel.subscriptionHistory.collectAsStateWithLifecycle()
    val bonusTasks by mainViewModel.bonusTasks.collectAsStateWithLifecycle()
    val visitedBonusIds by mainViewModel.visitedBonusTaskIds.collectAsStateWithLifecycle()
    val claimedBonusIds by mainViewModel.claimedBonusTaskIds.collectAsStateWithLifecycle()
    val welcomeGiftClaimed by mainViewModel.welcomeGiftClaimed.collectAsStateWithLifecycle()
    val hasUnclaimedBonusGift by mainViewModel.hasUnclaimedBonusGift.collectAsStateWithLifecycle()
    val showPremiumExpiredDialog by mainViewModel.showPremiumExpiredDialog.collectAsStateWithLifecycle()
    val allGames by mainViewModel.allGames.collectAsStateWithLifecycle()
    val activeGame by mainViewModel.activeGame.collectAsStateWithLifecycle()
    val wireGuardProfile by mainViewModel.wireGuardProfile.collectAsStateWithLifecycle()
    val wireGuardState by mainViewModel.wireGuardState.collectAsStateWithLifecycle()
    val isRedeeming by mainViewModel.keyRedemptionBusy.collectAsStateWithLifecycle()
    val bannerMessage by mainViewModel.uiBannerMessage.collectAsStateWithLifecycle()

    var dismissedUpdatePopup by remember { mutableStateOf(false) }
    var dismissedPopupTimestamp by remember { mutableStateOf(0L) }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearBannerMessage()
        }
    }

    val shouldShowUpdatePopup = !showSplash &&
        appSettings.hasActiveUpdatePopup &&
        (!dismissedUpdatePopup || appSettings.updatePopupUpdatedAtMs > dismissedPopupTimestamp)

    if (shouldShowUpdatePopup) {
        AppUpdatePopupDialog(
            message = appSettings.updatePopupMessage,
            updateUrl = appSettings.updatePopupUrl,
            onLater = {
                dismissedUpdatePopup = true
                dismissedPopupTimestamp = appSettings.updatePopupUpdatedAtMs
            },
            onLinkUnavailable = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        // Optimization already started smoothly — permission only upgrades background notification visibility
    }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            mainViewModel.startWireGuardTunnel()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("System tunnel permission is required to enable WireGuard.")
            }
        }
    }

    fun triggerToggleWireGuard(wantOn: Boolean) {
        if (!wantOn) {
            mainViewModel.stopWireGuardTunnel()
            return
        }
        val consentIntent = mainViewModel.prepareWireGuardVpnIntent(context)
        if (consentIntent != null) {
            vpnConsentLauncher.launch(consentIntent)
        } else {
            mainViewModel.startWireGuardTunnel()
        }
    }

    fun triggerStartOptimization() {
        // Connect IMMEDIATELY with zero blocking behind runtime permission popups
        mainViewModel.startOptimizationSession(context)
        if (userProfile.isCurrentlyPremium &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            preferences.backgroundMonitoringEnabled &&
            preferences.notificationsEnabled
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val showBottomNav = currentRoute in setOf(
        ROUTE_DASHBOARD,
        ROUTE_GAMING,
        ROUTE_BONUS,
        ROUTE_PREMIUM,
        ROUTE_SETTINGS,
    )

    val navItems = listOf(
        Triple(ROUTE_DASHBOARD, "Home", Icons.Filled.Home),
        Triple(ROUTE_GAMING, "Gaming", Icons.Filled.SportsEsports),
        Triple(ROUTE_BONUS, "Bonus", Icons.Filled.CardGiftcard),
        Triple(ROUTE_PREMIUM, "Premium", Icons.Filled.WorkspacePremium),
        Triple(ROUTE_SETTINGS, "Settings", Icons.Filled.Settings),
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomNav && !isExpandedWidth) {
                Column {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        navItems.forEach { (route, label, icon) ->
                            val isSelected = currentRoute == route
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { navigateTopLevel(route) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = if (preferences.darkTheme) 0.22f else 0.12f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                icon = {
                                    if (route == ROUTE_BONUS && hasUnclaimedBonusGift) {
                                        BadgedBox(
                                            badge = {
                                                Text(
                                                    text = "🎁",
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.testTag("bonus_nav_gift_badge"),
                                                )
                                            },
                                        ) {
                                            Icon(icon, contentDescription = label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = label)
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("nav_$route"),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (showBottomNav && isExpandedWidth) {
                NavigationRail {
                    navItems.forEach { (route, label, icon) ->
                        NavigationRailItem(
                            selected = currentRoute == route,
                            onClick = { navigateTopLevel(route) },
                            icon = {
                                if (route == ROUTE_BONUS && hasUnclaimedBonusGift) {
                                    BadgedBox(
                                        badge = {
                                            Text(
                                                text = "🎁",
                                                fontSize = 11.sp,
                                                modifier = Modifier.testTag("bonus_rail_gift_badge"),
                                            )
                                        },
                                    ) {
                                        Icon(icon, contentDescription = label)
                                    }
                                } else {
                                    Icon(icon, contentDescription = label)
                                }
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("nav_rail_$route"),
                        )
                    }
                }
            }

            val sharedAdminViewModel: AdminViewModel = viewModel(
                key = "shared_admin_owner",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = runCatching {
                            com.google.firebase.firestore.FirebaseFirestore.getInstance(
                                app.getString(R.string.firestore_database_id)
                            )
                        }.onFailure { err ->
                            android.util.Log.e("NetFastInit", "Admin Firestore initialization failed: ${err.message}", err)
                        }.getOrNull()
                        val api = BackendApiClient().apply {
                            if (appSettings.cloudFunctionsBaseUrl.isNotBlank()) {
                                dynamicBaseUrl = appSettings.cloudFunctionsBaseUrl
                            }
                        }
                        AdminViewModel(
                            repository = db?.let { NetFastRepository(it) },
                            backendApiClient = api,
                            localVaultStore = LocalVaultStore(app),
                            currentDeviceUserId = mainViewModel.guestUserId,
                        )
                    }
                },
            )

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(150)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                    popExitTransition = { fadeOut(animationSpec = tween(150)) },
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            userProfile = userProfile,
                            optimizationState = optimizationState,
                            telemetry = telemetry,
                            preferences = preferences,
                            appSettings = appSettings,
                            onStartOptimization = { triggerStartOptimization() },
                            onStopOptimization = { mainViewModel.stopOptimizationSession(context) },
                            onBenchmarkDns = mainViewModel::runDnsBenchmarkOnly,
                            onToggleGamingMode = mainViewModel::setGamingMode,
                            onToggleDarkTheme = mainViewModel::setDarkTheme,
                            onToggleVoiceGuidance = mainViewModel::setVoiceGuidance,
                            onProbeLatency = { mainViewModel.measureNetworkDiagnostics() },
                            onRunSpeedTest = mainViewModel::runSpeedTest,
                            onNavigateToGaming = { navigateTopLevel(ROUTE_GAMING) },
                            onNavigateToPremium = { navigateTopLevel(ROUTE_PREMIUM) },
                            onNavigateToBonus = { navigateTopLevel(ROUTE_BONUS) },
                            onNavigateToSettings = { navigateTopLevel(ROUTE_SETTINGS) },
                            welcomeGiftClaimed = welcomeGiftClaimed,
                            showPremiumExpiredDialog = showPremiumExpiredDialog,
                            onDismissPremiumExpiredDialog = mainViewModel::dismissPremiumExpiredDialog,
                            onContactUnavailable = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )
                    }

                    composable(ROUTE_GAMING) {
                        GamingScreen(
                            userProfile = userProfile,
                            preferences = preferences,
                            telemetry = telemetry,
                            games = allGames,
                            activeGame = activeGame,
                            wireGuardProfile = wireGuardProfile,
                            wireGuardState = wireGuardState,
                            onSelectGame = mainViewModel::setSelectedGame,
                            onSelectGameItem = mainViewModel::selectGame,
                            onAddCustomGame = mainViewModel::addCustomGame,
                            onDeleteCustomGame = mainViewModel::deleteCustomGame,
                            onToggleGamingMode = mainViewModel::setGamingMode,
                            onSelectDnsPreset = mainViewModel::setDnsPreset,
                            onRunGameProbe = { mainViewModel.measureNetworkDiagnostics(activeGame) },
                            onRunDnsBenchmark = mainViewModel::runDnsBenchmarkOnly,
                            onImportWireGuardConfig = mainViewModel::importWireGuardConfig,
                            onClearWireGuardProfile = mainViewModel::clearWireGuardProfile,
                            onToggleWireGuardTunnel = ::triggerToggleWireGuard,
                            onNavigateToPremium = { navigateTopLevel(ROUTE_PREMIUM) },
                            onNavigateToBonus = { navigateTopLevel(ROUTE_BONUS) },
                        )
                    }

                    composable(ROUTE_BONUS) {
                        LaunchedEffect(Unit) {
                            mainViewModel.refreshLocalState()
                        }
                        BonusScreen(
                            userProfile = userProfile,
                            bonusTasks = bonusTasks,
                            visitedTaskIds = visitedBonusIds,
                            claimedTaskIds = claimedBonusIds,
                            welcomeGiftClaimed = welcomeGiftClaimed,
                            onClaimWelcomeGift = mainViewModel::claimWelcomeGift,
                            onVisitTask = mainViewModel::markBonusTaskVisited,
                            onClaimTask = mainViewModel::claimBonusTaskReward,
                            onKeyCopied = {
                                scope.launch { snackbarHostState.showSnackbar("Bonus key copied to clipboard") }
                            },
                            onLinkUnavailable = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )
                    }

                    composable(ROUTE_PREMIUM) {
                        PremiumScreen(
                            userProfile = userProfile,
                            appSettings = appSettings,
                            subscriptionHistory = history,
                            isRedeemingKey = isRedeeming,
                            onRedeemKey = mainViewModel::redeemActivationKey,
                            onUserIdCopied = {
                                scope.launch { snackbarHostState.showSnackbar("User ID copied to clipboard") }
                            },
                            onContactUnavailable = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            userProfile = userProfile,
                            preferences = preferences,
                            onSetDarkTheme = mainViewModel::setDarkTheme,
                            onSetLanguage = mainViewModel::setLanguage,
                            onSetNotifications = mainViewModel::setNotifications,
                            onSetBackgroundMonitoring = mainViewModel::setBackgroundMonitoring,
                            onSetAutoDnsBenchmark = mainViewModel::setAutoDnsBenchmark,
                            onSetStabilityAlerts = mainViewModel::setStabilityAlerts,
                            onSetVoiceGuidance = mainViewModel::setVoiceGuidance,
                            onSetDnsPreset = mainViewModel::setDnsPreset,
                            onSetCustomDns = mainViewModel::setCustomDns,
                            onNavigateToUserManual = { navController.navigate(ROUTE_USER_MANUAL) },
                            onNavigateToAbout = { navController.navigate(ROUTE_ABOUT) },
                            onOpenAdminLogin = {
                                if (sharedAdminViewModel.sessionToken.value != null) {
                                    navController.navigate(ROUTE_ADMIN_DASHBOARD)
                                } else {
                                    navController.navigate(ROUTE_ADMIN_LOGIN)
                                }
                            },
                            onUserIdCopied = {
                                scope.launch { snackbarHostState.showSnackbar("User ID copied to clipboard") }
                            },
                            onNavigateToBonus = { navigateTopLevel(ROUTE_BONUS) },
                            onNavigateToPremium = { navigateTopLevel(ROUTE_PREMIUM) },
                        )
                    }

                    composable(ROUTE_USER_MANUAL) {
                        UserManualScreen(
                            onBack = { navController.popBackStack() },
                            onSpeakGuide = mainViewModel::speakManual,
                            onStopVoice = mainViewModel::stopVoice,
                        )
                    }

                    composable(ROUTE_ABOUT) {
                        AboutScreen(
                            userId = userProfile.userId,
                            appSettings = appSettings,
                            onBack = { navController.popBackStack() },
                            onContactUnavailable = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )
                    }

                    composable(ROUTE_ADMIN_LOGIN) {
                        val sessionToken by sharedAdminViewModel.sessionToken.collectAsStateWithLifecycle()
                        val isBusy by sharedAdminViewModel.isBusy.collectAsStateWithLifecycle()
                        val adminMsg by sharedAdminViewModel.adminMessage.collectAsStateWithLifecycle()

                        LaunchedEffect(sessionToken) {
                            if (sessionToken != null) {
                                navController.navigate(ROUTE_ADMIN_DASHBOARD) {
                                    popUpTo(ROUTE_ADMIN_LOGIN) { inclusive = true }
                                }
                            }
                        }

                        AdminLoginScreen(
                            isBusy = isBusy,
                            adminMessage = adminMsg,
                            onLogin = sharedAdminViewModel::loginWithPassword,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(ROUTE_ADMIN_DASHBOARD) {
                        val stats by sharedAdminViewModel.statistics.collectAsStateWithLifecycle()
                        val users by sharedAdminViewModel.filteredUsers.collectAsStateWithLifecycle()
                        val query by sharedAdminViewModel.userSearchQuery.collectAsStateWithLifecycle()
                        val keys by sharedAdminViewModel.keys.collectAsStateWithLifecycle()
                        val lastKey by sharedAdminViewModel.lastGeneratedKey.collectAsStateWithLifecycle()
                        val adminBonusTasks by sharedAdminViewModel.bonusTasks.collectAsStateWithLifecycle()
                        val adminGames by sharedAdminViewModel.adminGames.collectAsStateWithLifecycle()
                        val logs by sharedAdminViewModel.auditLogs.collectAsStateWithLifecycle()
                        val adminSettings by sharedAdminViewModel.appSettings.collectAsStateWithLifecycle()
                        val isBusy by sharedAdminViewModel.isBusy.collectAsStateWithLifecycle()
                        val adminMsg by sharedAdminViewModel.adminMessage.collectAsStateWithLifecycle()
                        val unsyncedKeyHashes by sharedAdminViewModel.unsyncedKeyHashes.collectAsStateWithLifecycle()
                        val unsyncedBonusIds by sharedAdminViewModel.unsyncedBonusIds.collectAsStateWithLifecycle()
                        val unsyncedUpdatePopup by sharedAdminViewModel.unsyncedUpdatePopup.collectAsStateWithLifecycle()
                        val cloudConnected by sharedAdminViewModel.cloudConnected.collectAsStateWithLifecycle()

                        DisposableEffect(Unit) {
                            onDispose {
                                sharedAdminViewModel.clearMessage()
                                mainViewModel.refreshLocalState()
                            }
                        }

                        AdminDashboardScreen(
                            statistics = stats,
                            users = users,
                            userSearchQuery = query,
                            keys = keys,
                            lastGeneratedKey = lastKey,
                            bonusTasks = adminBonusTasks,
                            adminGames = adminGames,
                            auditLogs = logs,
                            appSettings = adminSettings,
                            isBusy = isBusy,
                            adminMessage = adminMsg,
                            unsyncedKeyHashes = unsyncedKeyHashes,
                            unsyncedBonusIds = unsyncedBonusIds,
                            unsyncedUpdatePopup = unsyncedUpdatePopup,
                            cloudConnected = cloudConnected,
                            onRetryCloudSync = { sharedAdminViewModel.retryPendingCloudSync(silent = false) },
                            onSearchUsersChange = sharedAdminViewModel::setUserSearchQuery,
                            onGenerateKey = sharedAdminViewModel::generateKey,
                            onGenerateCustomDaysKey = sharedAdminViewModel::generateCustomDaysKey,
                            onSaveBonusTask = sharedAdminViewModel::saveBonusTask,
                            onDeleteBonusTask = sharedAdminViewModel::deleteBonusTask,
                            onSaveAdminGame = sharedAdminViewModel::saveAdminGame,
                            onDeleteAdminGame = sharedAdminViewModel::deleteAdminGame,
                            onSaveUpdatePopup = sharedAdminViewModel::saveUpdatePopup,
                            onActivateDirect = sharedAdminViewModel::activatePremiumDirectly,
                            onExtendUser = sharedAdminViewModel::extendPremium,
                            onRevokeUser = sharedAdminViewModel::revokePremium,
                            onSaveAppSettings = sharedAdminViewModel::saveAppSettings,
                            onChangeAdminPassword = sharedAdminViewModel::changeAdminPassword,
                            onLogout = {
                                sharedAdminViewModel.logoutAdmin()
                                mainViewModel.refreshLocalState()
                                navController.popBackStack()
                            },
                        )
                    }
                }
            }
        }
    }
}
