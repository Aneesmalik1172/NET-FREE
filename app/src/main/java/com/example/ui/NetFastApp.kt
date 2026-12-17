package com.example.ui

import android.Manifest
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
            )
            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(animationSpec = tween(250)),
                exit = fadeOut(animationSpec = tween(450)),
            ) {
                StartupSplashScreen(
                    durationMs = 3000L,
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
    val isRedeeming by mainViewModel.keyRedemptionBusy.collectAsStateWithLifecycle()
    val bannerMessage by mainViewModel.uiBannerMessage.collectAsStateWithLifecycle()

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearBannerMessage()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        mainViewModel.startOptimizationSession(context)
    }

    fun triggerStartOptimization() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            preferences.backgroundMonitoringEnabled &&
            preferences.notificationsEnabled
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        mainViewModel.startOptimizationSession(context)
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
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                ) {
                    navItems.forEach { (route, label, icon) ->
                        NavigationBarItem(
                            selected = currentRoute == route,
                            onClick = { navigateTopLevel(route) },
                            icon = { Icon(icon, contentDescription = label) },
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
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("nav_rail_$route"),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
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
                            onRunOneTapBoost = { mainViewModel.runOneTapBoost(context) },
                            onBenchmarkDns = mainViewModel::runDnsBenchmarkOnly,
                            onToggleGamingMode = mainViewModel::setGamingMode,
                            onToggleDarkTheme = mainViewModel::setDarkTheme,
                            onToggleVoiceGuidance = mainViewModel::setVoiceGuidance,
                            onProbeLatency = { mainViewModel.measureNetworkDiagnostics() },
                            onRunSpeedTest = mainViewModel::runSpeedTest,
                            onNavigateToGaming = { navigateTopLevel(ROUTE_GAMING) },
                            onNavigateToPremium = { navigateTopLevel(ROUTE_PREMIUM) },
                            onNavigateToSettings = { navigateTopLevel(ROUTE_SETTINGS) },
                        )
                    }

                    composable(ROUTE_GAMING) {
                        GamingScreen(
                            userProfile = userProfile,
                            preferences = preferences,
                            telemetry = telemetry,
                            onSelectGame = mainViewModel::setSelectedGame,
                            onToggleGamingMode = mainViewModel::setGamingMode,
                            onSelectDnsPreset = mainViewModel::setDnsPreset,
                            onRunGameProbe = { mainViewModel.measureNetworkDiagnostics(preferences.selectedGame) },
                            onRunDnsBenchmark = mainViewModel::runDnsBenchmarkOnly,
                            onNavigateToPremium = { navigateTopLevel(ROUTE_PREMIUM) },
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
                            onOpenAdminLogin = { navController.navigate(ROUTE_ADMIN_LOGIN) },
                            onUserIdCopied = {
                                scope.launch { snackbarHostState.showSnackbar("User ID copied to clipboard") }
                            },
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
                        val adminViewModel: AdminViewModel = viewModel(
                            key = "admin_owner",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY])
                                    val db = runCatching {
                                        com.google.firebase.firestore.FirebaseFirestore.getInstance(
                                            app.getString(R.string.firestore_database_id)
                                        )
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
                        val sessionToken by adminViewModel.sessionToken.collectAsStateWithLifecycle()
                        val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()
                        val adminMsg by adminViewModel.adminMessage.collectAsStateWithLifecycle()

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
                            onLogin = adminViewModel::loginWithPassword,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(ROUTE_ADMIN_DASHBOARD) {
                        val adminViewModel: AdminViewModel = viewModel(
                            key = "admin_owner",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY])
                                    val db = runCatching {
                                        com.google.firebase.firestore.FirebaseFirestore.getInstance(
                                            app.getString(R.string.firestore_database_id)
                                        )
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
                        val stats by adminViewModel.statistics.collectAsStateWithLifecycle()
                        val users by adminViewModel.filteredUsers.collectAsStateWithLifecycle()
                        val query by adminViewModel.userSearchQuery.collectAsStateWithLifecycle()
                        val keys by adminViewModel.keys.collectAsStateWithLifecycle()
                        val lastKey by adminViewModel.lastGeneratedKey.collectAsStateWithLifecycle()
                        val adminBonusTasks by adminViewModel.bonusTasks.collectAsStateWithLifecycle()
                        val logs by adminViewModel.auditLogs.collectAsStateWithLifecycle()
                        val adminSettings by adminViewModel.appSettings.collectAsStateWithLifecycle()
                        val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()
                        val adminMsg by adminViewModel.adminMessage.collectAsStateWithLifecycle()

                        DisposableEffect(Unit) {
                            onDispose {
                                adminViewModel.clearMessage()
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
                            auditLogs = logs,
                            appSettings = adminSettings,
                            isBusy = isBusy,
                            adminMessage = adminMsg,
                            onSearchUsersChange = adminViewModel::setUserSearchQuery,
                            onGenerateKey = adminViewModel::generateKey,
                            onGenerateCustomDaysKey = adminViewModel::generateCustomDaysKey,
                            onSaveBonusTask = adminViewModel::saveBonusTask,
                            onDeleteBonusTask = adminViewModel::deleteBonusTask,
                            onActivateDirect = adminViewModel::activatePremiumDirectly,
                            onExtendUser = adminViewModel::extendPremium,
                            onRevokeUser = adminViewModel::revokePremium,
                            onSaveAppSettings = adminViewModel::saveAppSettings,
                            onChangeAdminPassword = adminViewModel::changeAdminPassword,
                            onLogout = {
                                adminViewModel.logoutAdmin()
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
