package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.contact.OwnerContactHelper
import com.example.model.AppSettingsModel
import com.example.model.BonusPlatform
import com.example.model.BonusTaskItem
import com.example.model.DashboardStatistics
import com.example.model.GameRouteItem
import com.example.model.GameSource
import com.example.model.KeyRedemptionMode
import com.example.model.NetworkTelemetry
import com.example.model.NetworkTransportInfo
import com.example.model.OptimizationSessionState
import com.example.model.PremiumStatus
import com.example.model.SubscriptionPlan
import com.example.model.SupportedGame
import com.example.model.UserProfile
import com.example.network.NetworkTelemetryEngine
import com.example.network.WireGuardTunnelManager
import com.example.security.IdentityManager
import com.example.security.LocalVaultStore
import com.example.security.UserAppPreferences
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
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetFastComprehensiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `automatic unique user ID generation and guest persistence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val identityManager = IdentityManager(context)

        val firstId = identityManager.getOrCreateGuestUserId()
        assertTrue(
            "User ID must match NETFAST-XXXXXXXXXXXX, was $firstId",
            IdentityManager.USER_ID_REGEX.matches(firstId),
        )

        val persistedId = IdentityManager(context).getOrCreateGuestUserId()
        assertEquals(firstId, persistedId)

        val generatedA = IdentityManager.generateSecureUserId()
        val generatedB = IdentityManager.generateSecureUserId()
        assertNotEquals(generatedA, generatedB)
    }

    @Test
    fun `subscription plans include 3 day trial and exact updated rupees pricing`() {
        assertEquals("Rs 20", SubscriptionPlan.THREE_DAYS.defaultPrice)
        assertEquals(3, SubscriptionPlan.THREE_DAYS.durationDays)
        assertEquals("Rs 70", SubscriptionPlan.ONE_WEEK.defaultPrice)
        assertEquals("Rs 130", SubscriptionPlan.TWO_WEEKS.defaultPrice)
        assertEquals("Rs 190", SubscriptionPlan.THREE_WEEKS.defaultPrice)
        assertEquals("Rs 370", SubscriptionPlan.SIX_WEEKS.defaultPrice)
        assertEquals("Rs 500", SubscriptionPlan.ONE_YEAR.defaultPrice)
        assertEquals(
            listOf(
                SubscriptionPlan.THREE_DAYS,
                SubscriptionPlan.ONE_WEEK,
                SubscriptionPlan.TWO_WEEKS,
                SubscriptionPlan.THREE_WEEKS,
                SubscriptionPlan.SIX_WEEKS,
                SubscriptionPlan.ONE_YEAR,
            ),
            SubscriptionPlan.purchasablePlans,
        )
    }

    @Test
    fun `whatsapp and gmail intents normalize contact and prefill required messages`() {
        val normalized = OwnerContactHelper.normalizePakistanWhatsApp("03462455545")
        assertEquals("923462455545", normalized)

        val userId = "NETFAST-ABCD1234EFGH"
        val plan = "3 Days (Rs 20)"

        val waIntent = OwnerContactHelper.createWhatsAppIntent(userId, plan)
        assertEquals(Intent.ACTION_VIEW, waIntent.action)
        val waUri = waIntent.data.toString()
        assertTrue(waUri.startsWith("https://wa.me/923462455545?text="))
        val waMsg = OwnerContactHelper.buildWhatsAppMessage(userId, plan)
        assertTrue(waMsg.contains("My NET FAST User ID: $userId"))
        assertTrue(waMsg.contains("Selected Plan: $plan"))

        val mailIntent = OwnerContactHelper.createEmailIntent(userId, plan, preferGmailPackage = true)
        assertEquals(Intent.ACTION_SENDTO, mailIntent.action)
        assertEquals("com.google.android.gm", mailIntent.`package`)
        assertEquals("NET FAST Premium Purchase Request", mailIntent.getStringExtra(Intent.EXTRA_SUBJECT))
        val mailBody = mailIntent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(mailBody.contains("My User ID: $userId"))
        assertTrue(mailBody.contains("Selected Plan: $plan"))
    }

    @Test
    fun `premium 3 day trial purchase dialog shows only WhatsApp and Gmail buttons and never displays raw phone or email`() {
        val profile = UserProfile(
            userId = "NETFAST-TEST12345678",
            premiumStatus = PremiumStatus.FREE.code,
            activePlan = SubscriptionPlan.NONE.code,
        )
        composeRule.setContent {
            NetFastTheme {
                PremiumScreen(
                    userProfile = profile,
                    appSettings = AppSettingsModel(),
                    subscriptionHistory = emptyList(),
                    isRedeemingKey = false,
                    onRedeemKey = {},
                    onUserIdCopied = {},
                    onContactUnavailable = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("premium_plans_list")
            .performScrollToNode(hasTestTag("purchase_plan_3_DAYS"))
        composeRule.onNodeWithTag("purchase_plan_3_DAYS").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("whatsapp_contact_button").assertIsDisplayed()
        composeRule.onNodeWithTag("gmail_contact_button").assertIsDisplayed()

        composeRule.onNodeWithText("03462455545", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("923462455545", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("aneesmalik1172@gmail.com", substring = true).assertDoesNotExist()
    }

    @Test
    fun `telemetry jitter stability and gaming troubleshooting recommendations`() {
        val jitter = NetworkTelemetryEngine.calculateJitter(listOf(30.0, 34.0, 32.0, 36.0))
        assertEquals(3.3333, jitter, 0.01)
        assertEquals("Excellent", NetworkTelemetryEngine.classifyStability(28.0, 3.3, 0.0))
        assertEquals("Unstable", NetworkTelemetryEngine.classifyStability(220.0, 40.0, 20.0))

        val highLossTelemetry = NetworkTelemetry(
            pingMs = 135.0,
            jitterMs = 24.0,
            packetLossPercent = 4.0,
            networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
        )
        val tips = NetworkTelemetryEngine.generateGamingTroubleshootingTips(highLossTelemetry, SupportedGame.PUBG_MOBILE)
        assertTrue(tips.any { it.contains("Packet loss", ignoreCase = true) })
        assertTrue(tips.any { it.contains("High latency", ignoreCase = true) })
    }

    @Test
    fun `subscription expiry accurately reverts premium access`() {
        val expiredProfile = UserProfile(
            userId = "NETFAST-EXPIRED12345",
            premiumStatus = PremiumStatus.PREMIUM.code,
            activePlan = SubscriptionPlan.THREE_WEEKS.code,
            subscriptionExpiry = Timestamp(Date(System.currentTimeMillis() - 60_000L)),
        )
        assertFalse(expiredProfile.isCurrentlyPremium)

        val activeProfile = expiredProfile.copy(
            subscriptionExpiry = Timestamp(Date(System.currentTimeMillis() + 86_400_000L)),
        )
        assertTrue(activeProfile.isCurrentlyPremium)
    }

    @Test
    fun `home dashboard uses white theme by default shows voice toggle and optimization controls without VPN`() {
        val defaultPrefs = UserAppPreferences()
        assertFalse("Default theme must be white (darkTheme=false)", defaultPrefs.darkTheme)
        assertTrue("Voice guidance should be enabled by default", defaultPrefs.voiceGuidanceEnabled)

        val profile = UserProfile(
            userId = "NETFAST-HOMECHECK123",
            premiumStatus = PremiumStatus.FREE.code,
            activePlan = SubscriptionPlan.NONE.code,
        )
        composeRule.setContent {
            NetFastTheme(darkTheme = defaultPrefs.darkTheme) {
                DashboardScreen(
                    userProfile = profile,
                    optimizationState = OptimizationSessionState.Idle,
                    telemetry = NetworkTelemetry(
                        networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
                    ),
                    preferences = defaultPrefs,
                    appSettings = AppSettingsModel(),
                    onStartOptimization = {},
                    onStopOptimization = {},
                    onBenchmarkDns = {},
                    onToggleGamingMode = {},
                    onToggleDarkTheme = {},
                    onToggleVoiceGuidance = {},
                    onProbeLatency = {},
                    onRunSpeedTest = {},
                    onNavigateToGaming = {},
                    onNavigateToPremium = {},
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("optimization_power_orb").assertIsDisplayed()
        composeRule.onNodeWithTag("start_optimization_button").assertIsDisplayed()
        composeRule.onNodeWithText("Optimize & Boost").assertIsDisplayed()
        composeRule.onNodeWithTag("stop_optimization_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_theme_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_voice_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("one_tap_boost_button").assertDoesNotExist()
        composeRule.onNodeWithTag("user_id_text").assertDoesNotExist()
        composeRule.onNodeWithText("VPN", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `gaming screen displays anti-cheat safe diagnostics without VPN wording`() {
        val profile = UserProfile(userId = "NETFAST-GAMINGTEST12")
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                GamingScreen(
                    userProfile = profile,
                    preferences = UserAppPreferences(),
                    telemetry = NetworkTelemetry(
                        pingMs = 42.0,
                        jitterMs = 4.2,
                        packetLossPercent = 0.0,
                        stabilityLabel = "Excellent",
                        networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
                    ),
                    onSelectGame = {},
                    onToggleGamingMode = {},
                    onSelectDnsPreset = {},
                    onRunGameProbe = {},
                    onRunDnsBenchmark = {},
                    onNavigateToPremium = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gaming_list")
            .performScrollToNode(hasTestTag("gaming_probe_button"))
        composeRule.onNodeWithTag("gaming_probe_button").assertIsDisplayed()
        composeRule.onNodeWithText("VPN", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `settings screen shows user id theme voice toggle and user manual button`() {
        val profile = UserProfile(
            userId = "NETFAST-SETTCHECK123",
            premiumStatus = PremiumStatus.FREE.code,
            activePlan = SubscriptionPlan.NONE.code,
        )
        var toggledDark: Boolean? = null
        var manualOpened = false
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                SettingsScreen(
                    userProfile = profile,
                    preferences = UserAppPreferences(),
                    onSetDarkTheme = { toggledDark = it },
                    onSetLanguage = {},
                    onSetNotifications = {},
                    onSetBackgroundMonitoring = {},
                    onSetAutoDnsBenchmark = {},
                    onSetStabilityAlerts = {},
                    onSetVoiceGuidance = {},
                    onSetDnsPreset = {},
                    onSetCustomDns = { _, _ -> },
                    onNavigateToUserManual = { manualOpened = true },
                    onNavigateToAbout = {},
                    onOpenAdminLogin = {},
                    onUserIdCopied = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("user_id_text").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_theme_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_theme_switch").performClick()
        assertEquals(true, toggledDark)
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_voice_switch"))
        composeRule.onNodeWithTag("settings_voice_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_user_manual_button"))
        composeRule.onNodeWithTag("open_user_manual_button").performClick()
        assertTrue("User Manual button should open manual", manualOpened)
    }

    @Test
    fun `user manual screen translates complete guide between English and Urdu and supports voice playback`() {
        var spokenText: String? = null
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                UserManualScreen(
                    onBack = {},
                    onSpeakGuide = { text, _ -> spokenText = text },
                    onStopVoice = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Complete Guide to Using NET FAST").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_translate_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("NET FAST مکمل گائیڈ", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("manual_speak_button").performClick()
        assertTrue(!spokenText.isNullOrBlank())
    }

    @Test
    fun `admin keys tab generates custom days single-use keys`() {
        var requestedCustomDays: Int? = null
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                AdminDashboardScreen(
                    statistics = DashboardStatistics(),
                    users = emptyList(),
                    userSearchQuery = "",
                    keys = emptyList(),
                    lastGeneratedKey = null,
                    auditLogs = emptyList(),
                    appSettings = AppSettingsModel(),
                    isBusy = false,
                    adminMessage = null,
                    onSearchUsersChange = {},
                    onGenerateKey = {},
                    onGenerateCustomDaysKey = { requestedCustomDays = it },
                    onActivateDirect = { _, _ -> },
                    onExtendUser = { _, _ -> },
                    onRevokeUser = {},
                    onSaveAppSettings = { _, _, _ -> },
                    onLogout = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_keys").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_keys_list")
            .performScrollToNode(hasTestTag("admin_generate_custom_key_button"))
        composeRule.onNodeWithTag("admin_custom_days_input").performTextReplacement("5")
        composeRule.onNodeWithTag("admin_generate_custom_key_button").performClick()
        assertEquals(5, requestedCustomDays)
    }

    @Test
    fun `startup splash screen displays Internet Speed Optimizer subtitle and finishes`() {
        var finished = false
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                StartupSplashScreen(
                    durationMs = 150L,
                    onFinished = { finished = true },
                )
            }
        }
        composeRule.onNodeWithTag("startup_splash_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Internet Speed Optimizer").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertTrue("Splash animation should complete and invoke onFinished", finished)
    }

    @Test
    fun `local vault verifies simple admin password generates single-use key and activates bonus`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)

        assertTrue(vault.verifyAdminPassword("aneesmalik1172"))
        assertFalse(vault.verifyAdminPassword("wrong-password"))

        val (rawKey, record) = vault.generateLocalKey(SubscriptionPlan.CUSTOM.code, 4)
        assertTrue(rawKey.startsWith("NF-"))
        assertEquals(4L, record.durationDays)

        val userId = "NETFAST-VAULTTEST123"
        val redeemFirst = vault.redeemLocalKey(userId, rawKey)
        assertTrue(redeemFirst.isSuccess)
        assertEquals(4, redeemFirst.getOrNull()?.second)

        val redeemSecond = vault.redeemLocalKey(userId, rawKey)
        assertTrue(redeemSecond.isFailure)

        val updatedProfile = vault.activateSubscription(
            guestUserId = userId,
            planCode = SubscriptionPlan.CUSTOM.code,
            durationDays = 4,
            action = "KEY_REDEEMED",
            note = "Bonus test",
        )
        assertTrue(updatedProfile.isCurrentlyPremium)
    }

    @Test
    fun `admin login screen uses password only without Google sign in`() {
        var submittedPassword: String? = null
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                AdminLoginScreen(
                    isBusy = false,
                    adminMessage = null,
                    onLogin = { submittedPassword = it },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sign in with Google", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithTag("admin_password_input").performTextReplacement("aneesmalik1172")
        composeRule.onNodeWithTag("admin_login_button").performClick()
        assertEquals("aneesmalik1172", submittedPassword)
    }

    @Test
    fun `admin bonus tab saves subscriber link and key for all users`() {
        var savedPlatform: BonusPlatform? = null
        var savedUrl: String? = null
        var savedKey: String? = null
        var savedDays: Int? = null
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                AdminDashboardScreen(
                    statistics = DashboardStatistics(),
                    users = emptyList(),
                    userSearchQuery = "",
                    keys = emptyList(),
                    lastGeneratedKey = null,
                    bonusTasks = emptyList(),
                    auditLogs = emptyList(),
                    appSettings = AppSettingsModel(),
                    isBusy = false,
                    adminMessage = null,
                    onSearchUsersChange = {},
                    onGenerateKey = {},
                    onSaveBonusTask = { platform, _, url, key, days ->
                        savedPlatform = platform
                        savedUrl = url
                        savedKey = key
                        savedDays = days
                    },
                    onActivateDirect = { _, _ -> },
                    onExtendUser = { _, _ -> },
                    onRevokeUser = {},
                    onSaveAppSettings = { _, _, _ -> },
                    onLogout = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_bonus").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_bonus_list").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_bonus_link_input").performScrollTo().performTextReplacement("https://youtube.com/@netfast")
        composeRule.onNodeWithTag("admin_bonus_key_input").performScrollTo().performTextReplacement("NF-BONUS-1111-2222-3333")
        composeRule.onNodeWithTag("admin_bonus_days_input").performScrollTo().performTextReplacement("7")
        composeRule.onNodeWithTag("admin_bonus_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(BonusPlatform.YOUTUBE, savedPlatform)
        assertEquals("https://youtube.com/@netfast", savedUrl)
        assertEquals("NF-BONUS-1111-2222-3333", savedKey)
        assertEquals(7, savedDays)
    }

    @Test
    fun `bonus screen displays tasks reveals key after visit and claims reward`() {
        val sampleTask = BonusTaskItem(
            id = "bonus_yt_1",
            platform = BonusPlatform.YOUTUBE.code,
            title = "Subscribe to NET FAST Official",
            url = "https://youtube.com/@netfast",
            rewardKey = "NF-FREE-BONUS-7777-8888",
            durationDays = 5,
            active = true,
        )
        var visitedId: String? = null
        var claimedId: String? = null

        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                BonusScreen(
                    userProfile = UserProfile(userId = "NETFAST-BONUSTEST123"),
                    bonusTasks = listOf(sampleTask),
                    visitedTaskIds = setOf("bonus_yt_1"),
                    claimedTaskIds = emptySet(),
                    onVisitTask = { visitedId = it.id },
                    onClaimTask = { claimedId = it.id },
                    onKeyCopied = {},
                    onLinkUnavailable = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Subscribe to NET FAST Official").assertIsDisplayed()
        composeRule.onNodeWithText("NF-FREE-BONUS-7777-8888").assertIsDisplayed()
        composeRule.onNodeWithTag("bonus_tasks_list")
            .performScrollToNode(hasTestTag("bonus_claim_task_bonus_yt_1"))
        composeRule.onNodeWithTag("bonus_claim_task_bonus_yt_1").performClick()
        assertEquals("bonus_yt_1", claimedId)
        assertEquals(null, visitedId)
    }

    @Test
    fun `shared custom key allows each user id to redeem once and blocks repeat redemption on same id`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)

        val (sharedKey, record) = vault.generateLocalKey(
            planCode = SubscriptionPlan.CUSTOM.code,
            durationDays = 5,
            redemptionMode = KeyRedemptionMode.ONCE_PER_USER,
        )
        assertTrue(record.isSharedPerUser)

        val userA = "NETFAST-USERA1111111"
        val userB = "NETFAST-USERB2222222"

        val userAFirst = vault.redeemLocalKey(userA, sharedKey)
        assertTrue("User A first redemption must succeed", userAFirst.isSuccess)
        assertEquals(5, userAFirst.getOrNull()?.second)

        val userASecond = vault.redeemLocalKey(userA, sharedKey)
        assertTrue("User A second redemption must fail", userASecond.isFailure)

        val userBFirst = vault.redeemLocalKey(userB, sharedKey)
        assertTrue("User B should also be able to use the same shared key once", userBFirst.isSuccess)
        assertEquals(5, userBFirst.getOrNull()?.second)

        val userBSecond = vault.redeemLocalKey(userB, sharedKey)
        assertTrue("User B second redemption must fail", userBSecond.isFailure)
    }

    @Test
    fun `admin viewmodel generates both plan and shared custom keys reliably`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        val vm = AdminViewModel(
            repository = null,
            backendApiClient = null,
            localVaultStore = vault,
            currentDeviceUserId = "NETFAST-ADMINCHECK01",
        )

        vm.generateKey(SubscriptionPlan.THREE_DAYS)
        repeat(20) {
            if (vm.lastGeneratedKey.value != null && !vm.isBusy.value) return@repeat
            delay(25L)
        }
        val planResult = vm.lastGeneratedKey.value
        assertTrue("Plan key should be generated cleanly", planResult != null && planResult.rawKey.startsWith("NF-"))
        assertEquals(3, planResult?.durationDays)

        vm.generateCustomDaysKey(7)
        repeat(20) {
            if (vm.lastGeneratedKey.value?.durationDays == 7 && !vm.isBusy.value) return@repeat
            delay(25L)
        }
        val sharedResult = vm.lastGeneratedKey.value
        assertTrue("Shared key should be generated cleanly", sharedResult != null && sharedResult.rawKey.startsWith("NF-"))
        assertEquals(7, sharedResult?.durationDays)
        assertTrue(vm.keys.value.any { it.keyHash == sharedResult?.keyHash && it.isSharedPerUser })
    }

    @Test
    fun `custom game addition WireGuard config validation and Premium gating work correctly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        val (addedGame, customList) = vault.addCustomGame("Valorant Mobile", "1.1.1.1", 443, "SG Node")
        assertEquals("Valorant Mobile", addedGame.title)
        assertEquals(GameSource.USER_CUSTOM, addedGame.resolvedSource)
        assertTrue(customList.any { it.id == addedGame.id })

        val wgManager = WireGuardTunnelManager(context)
        val invalidParse = wgManager.parseAndValidateConfig("Broken", "invalid text")
        assertTrue(invalidParse.isFailure)

        val validConf = """
            [Interface]
            PrivateKey = yAnz5TF+lXXJte14tji3zlMNq+hd2rYUIgJBgB3fBmk=
            Address = 10.0.0.2/32
            DNS = 1.1.1.1

            [Peer]
            PublicKey = xTIBA5rboUvnH4htodjb6e697QjLERt1NAB4mZqp8Dg=
            AllowedIPs = 0.0.0.0/0
            Endpoint = 198.51.100.1:51820
        """.trimIndent()
        val parsed = wgManager.parseAndValidateConfig("PUBG-SG.conf", validConf)
        assertTrue("Valid WireGuard .conf must parse cleanly", parsed.isSuccess)
        val profile = parsed.getOrThrow()
        assertEquals("PUBG-SG", profile.profileName)
        assertEquals("198.51.100.1:51820", profile.endpointSummary)
        assertTrue(profile.dnsSummary.contains("1.1.1.1"))

        val freeUser = UserProfile(userId = "NETFAST-FREEUSER0001", premiumStatus = PremiumStatus.FREE.code)
        val adminGame = GameRouteItem(
            id = "admin_game_val",
            title = "Valorant Live",
            probeHost = "1.1.1.1",
            probePort = 443,
            source = GameSource.ADMIN.code,
        )
        var capturedCustomGame: Triple<String, String, Int>? = null
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                GamingScreen(
                    userProfile = freeUser,
                    preferences = UserAppPreferences(),
                    telemetry = NetworkTelemetry(networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi")),
                    games = GameRouteItem.builtInGames + adminGame + customList,
                    onAddCustomGame = { title, host, port, _ -> capturedCustomGame = Triple(title, host, port) },
                    onToggleGamingMode = {},
                    onSelectDnsPreset = {},
                    onRunGameProbe = {},
                    onRunDnsBenchmark = {},
                    onNavigateToPremium = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_chip_admin_game_val").assertIsDisplayed()
        composeRule.onNodeWithTag("gaming_add_game_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_game_name_input").performTextReplacement("COD Warzone")
        composeRule.onNodeWithTag("custom_game_host_input").performTextReplacement("8.8.8.8")
        composeRule.onNodeWithTag("custom_game_port_input").performTextReplacement("443")
        composeRule.onNodeWithTag("save_custom_game_button").performClick()
        assertEquals(Triple("COD Warzone", "8.8.8.8", 443), capturedCustomGame)

        composeRule.onNodeWithTag("gaming_list")
            .performScrollToNode(hasTestTag("wireguard_paste_button"))
        composeRule.onNodeWithTag("wireguard_paste_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wireguard_premium_dialog").assertIsDisplayed()
    }

    @Test
    fun `admin games tab publishes game profile for all users`() {
        var publishedGame: Triple<String, String, Int>? = null
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                AdminDashboardScreen(
                    statistics = DashboardStatistics(),
                    users = emptyList(),
                    userSearchQuery = "",
                    keys = emptyList(),
                    lastGeneratedKey = null,
                    auditLogs = emptyList(),
                    appSettings = AppSettingsModel(),
                    isBusy = false,
                    adminMessage = null,
                    onSearchUsersChange = {},
                    onGenerateKey = {},
                    onSaveAdminGame = { title, host, port, _ -> publishedGame = Triple(title, host, port) },
                    onActivateDirect = { _, _ -> },
                    onExtendUser = { _, _ -> },
                    onRevokeUser = {},
                    onSaveAppSettings = { _, _, _ -> },
                    onLogout = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_games").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_game_title_input").performScrollTo().performTextReplacement("Free Fire Max")
        composeRule.onNodeWithTag("admin_game_host_input").performScrollTo().performTextReplacement("1.0.0.1")
        composeRule.onNodeWithTag("admin_game_port_input").performScrollTo().performTextReplacement("443")
        composeRule.onNodeWithTag("admin_game_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(Triple("Free Fire Max", "1.0.0.1", 443), publishedGame)
    }
}
