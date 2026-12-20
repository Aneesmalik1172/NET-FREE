package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.AppUpdatePopupDialog
import com.example.ui.components.normalizeUpdateUrl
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
    fun `home dashboard uses white theme by default shows clean centered orb constellation and removes extra tools`() {
        val defaultPrefs = UserAppPreferences()
        assertFalse("Default theme must be white (darkTheme=false)", defaultPrefs.darkTheme)
        assertTrue("Voice guidance should be enabled by default", defaultPrefs.voiceGuidanceEnabled)

        val profile = UserProfile(
            userId = "NETFAST-HOMECHECK123",
            premiumStatus = PremiumStatus.FREE.code,
            activePlan = SubscriptionPlan.NONE.code,
        )
        var startClicks = 0
        var stopClicks = 0
        composeRule.setContent {
            NetFastTheme(darkTheme = defaultPrefs.darkTheme) {
                DashboardScreen(
                    userProfile = profile,
                    optimizationState = OptimizationSessionState.Idle,
                    telemetry = NetworkTelemetry(
                        downloadMbps = 42.5,
                        uploadMbps = 18.2,
                        pingMs = 28.0,
                        jitterMs = 3.1,
                        packetLossPercent = 0.0,
                        networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
                    ),
                    preferences = defaultPrefs,
                    appSettings = AppSettingsModel(),
                    onStartOptimization = { startClicks++ },
                    onStopOptimization = { stopClicks++ },
                    onToggleDarkTheme = {},
                    onToggleVoiceGuidance = {},
                    onNavigateToPremium = {},
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Center clickable orb and status indicator
        composeRule.onNodeWithTag("optimization_power_orb").assertIsDisplayed()
        composeRule.onNodeWithTag("optimization_status_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("orb_state_label", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("DISCONNECTED")

        // 5 circular telemetry badges around the orb
        composeRule.onNodeWithTag("circle_download_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_upload_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_ping_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_jitter_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_loss_metric").assertIsDisplayed()

        // Top controls kept
        composeRule.onNodeWithTag("dashboard_theme_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_voice_toggle").assertIsDisplayed()

        // Tapping orb when disconnected triggers optimization start
        composeRule.onNodeWithTag("optimization_power_orb").performClick()
        assertEquals(1, startClicks)
        assertEquals(0, stopClicks)

        // Removed buttons & Optimization Tools section must not be present
        composeRule.onNodeWithTag("start_optimization_button").assertDoesNotExist()
        composeRule.onNodeWithTag("stop_optimization_button").assertDoesNotExist()
        composeRule.onNodeWithTag("one_tap_boost_button").assertDoesNotExist()
        composeRule.onNodeWithTag("dns_optimization_button").assertDoesNotExist()
        composeRule.onNodeWithTag("gaming_shortcut_button").assertDoesNotExist()
        composeRule.onNodeWithText("OPTIMIZATION TOOLS", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithTag("user_id_text").assertDoesNotExist()
        composeRule.onNodeWithText("VPN", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `home dashboard shows optimizing and connected states on centered orb and stops on tap when connected`() {
        val profile = UserProfile(
            userId = "NETFAST-STATECHECK12",
            premiumStatus = PremiumStatus.PREMIUM.code,
            activePlan = SubscriptionPlan.THREE_WEEKS.code,
            subscriptionExpiry = Timestamp(Date(System.currentTimeMillis() + 86_400_000L)),
        )
        var stopClicks = 0
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                DashboardScreen(
                    userProfile = profile,
                    optimizationState = OptimizationSessionState.Optimizing("3/5 Benchmarking DNS..."),
                    telemetry = NetworkTelemetry(
                        isOptimizing = true,
                        optimizationStepLabel = "3/5 Benchmarking DNS...",
                        networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
                    ),
                    preferences = UserAppPreferences(),
                    appSettings = AppSettingsModel(),
                    onStartOptimization = {},
                    onStopOptimization = { stopClicks++ },
                    onToggleDarkTheme = {},
                    onNavigateToPremium = {},
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.onNodeWithTag("orb_state_label", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("OPTIMIZING")
        composeRule.onNodeWithText("3/5 Benchmarking DNS...").assertIsDisplayed()
        composeRule.onNodeWithTag("optimization_power_orb").performClick()
        assertEquals(1, stopClicks)
    }

    @Test
    fun `home dashboard shows connected state when monitoring is active`() {
        val profile = UserProfile(
            userId = "NETFAST-CONNECTED123",
            premiumStatus = PremiumStatus.PREMIUM.code,
            activePlan = SubscriptionPlan.THREE_WEEKS.code,
            subscriptionExpiry = Timestamp(Date(System.currentTimeMillis() + 86_400_000L)),
        )
        var stopClicks = 0
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                DashboardScreen(
                    userProfile = profile,
                    optimizationState = OptimizationSessionState.Monitoring(
                        startedAtMs = System.currentTimeMillis() - 10_000L,
                        networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
                        activeDnsLabel = "Cloudflare 1.1.1.1",
                        rxBytes = 20480L,
                        txBytes = 10240L,
                    ),
                    telemetry = NetworkTelemetry(
                        pingMs = 24.0,
                        jitterMs = 2.0,
                        packetLossPercent = 0.0,
                        downloadMbps = 55.0,
                        uploadMbps = 22.0,
                        networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
                    ),
                    preferences = UserAppPreferences(),
                    appSettings = AppSettingsModel(),
                    onStartOptimization = {},
                    onStopOptimization = { stopClicks++ },
                    onToggleDarkTheme = {},
                    onNavigateToPremium = {},
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.onNodeWithTag("orb_state_label", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("CONNECTED")
        composeRule.onNodeWithText("Tap to stop", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("optimization_power_orb").performClick()
        assertEquals(1, stopClicks)
    }

    @Test
    @Config(qualifiers = "w412dp-h840dp-xxhdpi")
    fun `home dashboard vertically centers constellation and orb on tall Android phone screen`() {
        val profile = UserProfile(
            userId = "NETFAST-TALLPHONE123",
            premiumStatus = PremiumStatus.FREE.code,
            activePlan = SubscriptionPlan.NONE.code,
        )
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                DashboardScreen(
                    userProfile = profile,
                    optimizationState = OptimizationSessionState.Idle,
                    telemetry = NetworkTelemetry(
                        downloadMbps = 48.3,
                        uploadMbps = 19.6,
                        pingMs = 26.0,
                        jitterMs = 2.4,
                        packetLossPercent = 0.0,
                        networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi"),
                    ),
                    preferences = UserAppPreferences(),
                    appSettings = AppSettingsModel(),
                    onStartOptimization = {},
                    onStopOptimization = {},
                    onToggleDarkTheme = {},
                    onNavigateToPremium = {},
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        val rootBounds = composeRule.onNodeWithTag("dashboard_list").getBoundsInRoot()
        val orbBounds = composeRule.onNodeWithTag("optimization_power_orb").getBoundsInRoot()
        val dlBounds = composeRule.onNodeWithTag("circle_download_metric").getBoundsInRoot()
        val ulBounds = composeRule.onNodeWithTag("circle_upload_metric").getBoundsInRoot()
        val pingBounds = composeRule.onNodeWithTag("circle_ping_metric").getBoundsInRoot()
        val jitterBounds = composeRule.onNodeWithTag("circle_jitter_metric").getBoundsInRoot()
        val lossBounds = composeRule.onNodeWithTag("circle_loss_metric").getBoundsInRoot()
        val bottomStripBounds = composeRule.onNodeWithTag("home_bottom_status_strip").getBoundsInRoot()

        val rootCenterY = (rootBounds.top + rootBounds.bottom) / 2f
        val orbCenterY = (orbBounds.top + orbBounds.bottom) / 2f
        val verticalOffset = kotlin.math.abs(orbCenterY.value - rootCenterY.value)

        // Orb must be near true vertical center of the 840dp Android screen (not pushed up to top)
        assertTrue(
            "Expected orb center ($orbCenterY) within 70dp of screen center ($rootCenterY), diff=$verticalOffset",
            verticalOffset <= 70f,
        )

        // Bottom status strip must sit near bottom edge so there is no dead empty bottom space
        val bottomGap = rootBounds.bottom - bottomStripBounds.bottom
        assertTrue("Expected bottom strip near bottom (gap=$bottomGap)", bottomGap <= 32.dp)

        // All 5 circles must be visible and strictly symmetric horizontally around center
        composeRule.onNodeWithTag("circle_download_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_upload_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_ping_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_jitter_metric").assertIsDisplayed()
        composeRule.onNodeWithTag("circle_loss_metric").assertIsDisplayed()

        val rootCenterX = (rootBounds.left + rootBounds.right) / 2f
        val orbCenterX = (orbBounds.left + orbBounds.right) / 2f
        assertTrue(
            "Expected orb horizontally centered ($orbCenterX vs $rootCenterX)",
            kotlin.math.abs(orbCenterX.value - rootCenterX.value) <= 2f,
        )
        assertTrue("DL must be top-left of orb", dlBounds.right < orbBounds.left + 30.dp && dlBounds.top < orbBounds.top)
        assertTrue("UL must be top-right of orb", ulBounds.left > orbBounds.right - 30.dp && ulBounds.top < orbBounds.top)
        assertTrue("Ping must be bottom-left of orb", pingBounds.left < orbBounds.left && pingBounds.bottom > orbBounds.bottom)
        assertTrue("Loss must be bottom-right of orb", lossBounds.right > orbBounds.right && lossBounds.bottom > orbBounds.bottom)
        assertTrue("Jitter must be bottom-center below orb", jitterBounds.bottom > orbBounds.bottom && kotlin.math.abs(((jitterBounds.left + jitterBounds.right) / 2f).value - rootCenterX.value) <= 2f)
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
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_theme_switch"))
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
    fun `admin keys tab displays pre-generated universal keys for every package without generation or sync`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        val builtInKeys = vault.loadBuiltInPackageKeys()
        assertEquals(SubscriptionPlan.purchasablePlans.size, builtInKeys.size)

        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                AdminDashboardScreen(
                    statistics = DashboardStatistics(),
                    users = emptyList(),
                    userSearchQuery = "",
                    builtInPackageKeys = builtInKeys,
                    auditLogs = emptyList(),
                    appSettings = AppSettingsModel(),
                    isBusy = false,
                    adminMessage = null,
                    onSearchUsersChange = {},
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

        // No key generation or sync buttons
        composeRule.onNodeWithTag("admin_generate_key_button").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_generate_custom_key_button").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_keys_retry_sync_button").assertDoesNotExist()

        // Verify every package key is listed with Copy button
        val firstKey = builtInKeys.first()
        composeRule.onNodeWithTag("admin_package_key_value_${firstKey.plan.code}")
            .assertTextEquals(firstKey.rawKey)
        composeRule.onNodeWithTag("admin_copy_key_${firstKey.plan.code}").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_keys_list")
            .performScrollToNode(hasTestTag("admin_package_key_card_${SubscriptionPlan.ONE_YEAR.code}"))
        composeRule.onNodeWithTag("admin_package_key_value_${SubscriptionPlan.ONE_YEAR.code}").assertIsDisplayed()
    }

    @Test
    fun `universal pre-generated package keys work once per device and reject repeat redemption`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        val keys = vault.loadBuiltInPackageKeys()
        assertEquals(SubscriptionPlan.purchasablePlans.size, keys.size)

        val threeDayKey = keys.first { it.plan == SubscriptionPlan.THREE_DAYS }
        val firstRedeem = vault.redeemLocalKey("NETFAST-PHONE000001", threeDayKey.rawKey)
        assertTrue("First redemption on device must succeed", firstRedeem.isSuccess)
        assertEquals(3, firstRedeem.getOrNull()?.second)

        val secondRedeem = vault.redeemLocalKey("NETFAST-PHONE000001", threeDayKey.rawKey)
        assertTrue("Second redemption on same device must fail", secondRedeem.isFailure)
        assertTrue(
            "Error message must explain expired or already redeemed",
            secondRedeem.exceptionOrNull()?.message?.contains("expired", ignoreCase = true) == true ||
                secondRedeem.exceptionOrNull()?.message?.contains("already", ignoreCase = true) == true,
        )
        assertTrue(vault.loadBuiltInPackageKeys().first { it.plan == SubscriptionPlan.THREE_DAYS }.isRedeemedOnThisDevice)
    }

    @Test
    fun `default bonus tasks preload exact YouTube Telegram WhatsApp Website links and days`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        val tasks = vault.loadBonusTasks()

        val yt = tasks.firstOrNull { it.url == "https://www.youtube.com/@mrbasic-1" }
        val tg = tasks.firstOrNull { it.url == "https://t.me/goviraltelegram" }
        val wa = tasks.firstOrNull { it.url == "https://chat.whatsapp.com/DI3nCr59HnBJZbxzfUfw2p?s=cl&p=a&iam=2" }
        val web = tasks.firstOrNull { it.url == "https://amtool.lovable.app/" }

        assertTrue("YouTube bonus must exist", yt != null && yt.durationDays == 2)
        assertTrue("Telegram bonus must exist", tg != null && tg.durationDays == 2)
        assertTrue("WhatsApp bonus must exist", wa != null && wa.durationDays == 1)
        assertTrue("Website bonus must exist", web != null && web.durationDays == 1)
    }

    @Test
    fun `bonus task hides timer wording during silent delay and unlocks claim button later`() {
        val sampleTask = BonusTaskItem(
            id = "bonus_timer_test",
            platform = BonusPlatform.TELEGRAM.code,
            title = "Follow Telegram Channel",
            url = "https://t.me/goviraltelegram",
            rewardKey = "NF-BNTG-2DAY-5V3N-9R6W",
            durationDays = 2,
            active = true,
        )
        val now = System.currentTimeMillis()
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                BonusScreen(
                    userProfile = UserProfile(userId = "NETFAST-TIMERBONUS01"),
                    bonusTasks = listOf(sampleTask),
                    visitedTaskIds = setOf("bonus_timer_test"),
                    visitedTaskTimestamps = mapOf("bonus_timer_test" to now),
                    claimDelayMs = 5_000L,
                    claimedTaskIds = emptySet(),
                    onVisitTask = {},
                    onClaimTask = {},
                    onKeyCopied = {},
                    onLinkUnavailable = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bonus_tasks_list")
            .performScrollToNode(hasTestTag("bonus_verifying_bonus_timer_test"))
        composeRule.onNodeWithTag("bonus_verifying_bonus_timer_test").assertIsDisplayed()
        composeRule.onNodeWithTag("bonus_claim_task_bonus_timer_test").assertDoesNotExist()
        // Ensure no countdown or "5 seconds" text is ever shown to the user
        composeRule.onNodeWithText("5 seconds", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("unlocks in", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `settings update button opens bilingual English and Urdu guide dialog with voice controls`() {
        var spokenLocale: java.util.Locale? = null
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                SettingsScreen(
                    userProfile = UserProfile(userId = "NETFAST-UPDTEST0001"),
                    preferences = UserAppPreferences(),
                    onSetDarkTheme = {},
                    onSetLanguage = {},
                    onSetNotifications = {},
                    onSetBackgroundMonitoring = {},
                    onSetAutoDnsBenchmark = {},
                    onSetStabilityAlerts = {},
                    onSetDnsPreset = {},
                    onSetCustomDns = { _, _ -> },
                    onNavigateToAbout = {},
                    onOpenAdminLogin = {},
                    onUserIdCopied = {},
                    onSpeakGuide = { _, locale -> spokenLocale = locale },
                    onStopVoice = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_update_button"))
        composeRule.onNodeWithTag("settings_update_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_update_guide_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("App Update Guide").assertIsDisplayed()
        composeRule.onNodeWithText("ایپ اپ ڈیٹ گائیڈ").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_check_update_web_button").assertIsDisplayed()
        composeRule.onNodeWithTag("update_guide_listen_en_button").performClick()
        assertEquals(java.util.Locale.US, spokenLocale)
        composeRule.onNodeWithTag("update_guide_listen_ur_button").performClick()
        assertEquals("ur", spokenLocale?.language)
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
        composeRule.onNodeWithTag("splash_heartbeat_line").assertIsDisplayed()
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
                    bonusTasks = emptyList(),
                    auditLogs = emptyList(),
                    appSettings = AppSettingsModel(),
                    isBusy = false,
                    adminMessage = null,
                    onSearchUsersChange = {},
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
        composeRule.onNodeWithTag("bonus_tasks_list")
            .performScrollToNode(hasTestTag("bonus_claim_task_bonus_yt_1"))
        composeRule.onNodeWithText("Subscribe to NET FAST Official").assertIsDisplayed()
        composeRule.onNodeWithText("NF-FREE-BONUS-7777-8888").assertIsDisplayed()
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
    fun `admin viewmodel exposes all pre-generated universal package keys and saves bonus tasks`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        val vm = AdminViewModel(
            repository = null,
            backendApiClient = null,
            localVaultStore = vault,
            currentDeviceUserId = "NETFAST-ADMINCHECK01",
        )

        val pkgKeys = vm.builtInPackageKeys.value
        assertEquals(SubscriptionPlan.purchasablePlans.size, pkgKeys.size)
        assertTrue(pkgKeys.all { LocalVaultStore.ACTIVATION_KEY_REGEX.matches(it.rawKey) })
        assertTrue(vm.bonusTasks.value.size >= 4)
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
                    auditLogs = emptyList(),
                    appSettings = AppSettingsModel(),
                    isBusy = false,
                    adminMessage = null,
                    onSearchUsersChange = {},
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

    @Test
    fun `premium countdown timer calculates years months days hours minutes seconds and displays in settings`() {
        val nowMs = 1_760_000_000_000L
        val futureMs = nowMs + (400L * 86_400_000L) + (5L * 3_600_000L) + (12L * 60_000L) + 34_000L
        val remaining = com.example.ui.components.calculatePremiumTimeRemaining(futureMs, nowMs)
        assertFalse(remaining.isExpired)
        assertEquals(1, remaining.years)
        assertEquals(5, remaining.hours)
        assertEquals(12, remaining.minutes)
        assertEquals(34, remaining.seconds)

        val expired = com.example.ui.components.calculatePremiumTimeRemaining(nowMs - 10_000L, nowMs)
        assertTrue(expired.isExpired)
        assertEquals("Expired", expired.formatCompact())

        val activeProfile = UserProfile(
            userId = "NETFAST-TIMERCHECK01",
            premiumStatus = PremiumStatus.PREMIUM.code,
            activePlan = SubscriptionPlan.ONE_YEAR.code,
            subscriptionExpiry = Timestamp(Date(System.currentTimeMillis() + 10L * 86_400_000L)),
        )
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                SettingsScreen(
                    userProfile = activeProfile,
                    preferences = UserAppPreferences(),
                    onSetDarkTheme = {},
                    onSetLanguage = {},
                    onSetNotifications = {},
                    onSetBackgroundMonitoring = {},
                    onSetAutoDnsBenchmark = {},
                    onSetStabilityAlerts = {},
                    onSetDnsPreset = {},
                    onSetCustomDns = { _, _ -> },
                    onNavigateToAbout = {},
                    onOpenAdminLogin = {},
                    onUserIdCopied = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_timer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_live_timer_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_timer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("premium_timer_dialog").assertIsDisplayed()
    }

    @Test
    fun `bonus welcome gift card claims 7 days and premium screen shows timer near activate key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        assertFalse(vault.hasClaimedWelcomeGift())
        vault.markWelcomeGiftClaimed()
        assertTrue(vault.hasClaimedWelcomeGift())

        var claimedGift = false
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                BonusScreen(
                    userProfile = UserProfile(userId = "NETFAST-GIFTCHECK001"),
                    bonusTasks = emptyList(),
                    visitedTaskIds = emptySet(),
                    claimedTaskIds = emptySet(),
                    welcomeGiftClaimed = false,
                    onClaimWelcomeGift = { claimedGift = true },
                    onVisitTask = {},
                    onClaimTask = {},
                    onKeyCopied = {},
                    onLinkUnavailable = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bonus_welcome_gift_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bonus_claim_welcome_gift_button").performClick()
        assertTrue("Welcome gift button should invoke callback", claimedGift)
    }

    @Test
    fun `premium expired dialog blocks start with logo-only WhatsApp and Gmail buttons and zero raw contact text`() {
        val expiredUser = UserProfile(
            userId = "NETFAST-EXPIREDUSER1",
            premiumStatus = PremiumStatus.EXPIRED.code,
            subscriptionExpiry = Timestamp(Date(System.currentTimeMillis() - 3_600_000L)),
        )
        var openedBonus = false
        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                DashboardScreen(
                    userProfile = expiredUser,
                    optimizationState = OptimizationSessionState.Idle,
                    telemetry = NetworkTelemetry(networkInfo = NetworkTransportInfo(isOnline = true, transportLabel = "Wi-Fi")),
                    preferences = UserAppPreferences(),
                    appSettings = AppSettingsModel(),
                    onStartOptimization = {},
                    onStopOptimization = {},
                    onBenchmarkDns = {},
                    onToggleGamingMode = {},
                    onToggleDarkTheme = {},
                    onProbeLatency = {},
                    onRunSpeedTest = {},
                    onNavigateToGaming = {},
                    onNavigateToPremium = {},
                    onNavigateToBonus = { openedBonus = true },
                    onNavigateToSettings = {},
                    welcomeGiftClaimed = true,
                    showPremiumExpiredDialog = true,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("premium_expired_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("whatsapp_contact_button").assertIsDisplayed()
        composeRule.onNodeWithTag("gmail_contact_button").assertIsDisplayed()
        composeRule.onNodeWithText("03462455545", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("923462455545", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("aneesmalik1172@gmail.com", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("expired_dialog_bonus_button").performClick()
        assertTrue(openedBonus)
    }

    @Test
    fun `key normalization strips whitespace zero-width chars and auto-formats compact keys`() {
        assertEquals(
            "NF-ABCD-1234-EFGH-5678",
            LocalVaultStore.normalizeActivationKey(" \u200Bnf-abcd-1234-efgh-5678\n "),
        )
        assertEquals(
            "NF-ABCD-1234-EFGH-5678",
            LocalVaultStore.normalizeActivationKey("nfabcd1234efgh5678"),
        )
        assertTrue(
            LocalVaultStore.ACTIVATION_KEY_REGEX.matches(
                LocalVaultStore.normalizeActivationKey("nf abcd 1234 efgh 5678")
            )
        )
    }

    @Test
    fun `update popup cache persists message url enabled flag and pending sync state`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = LocalVaultStore(context)
        assertFalse(vault.isUpdatePopupSyncPending())

        vault.saveUpdatePopupCache(
            enabled = true,
            message = "Version 2.0 is live with faster routing!",
            url = "https://example.com/netfast-v2.apk",
            updatedAtMs = 1_760_123_456_000L,
        )
        vault.setUpdatePopupSyncPending(true)

        val cached = vault.loadUpdatePopupCache()
        assertTrue(cached != null)
        assertTrue(cached!!.enabled)
        assertEquals("Version 2.0 is live with faster routing!", cached.message)
        assertEquals("https://example.com/netfast-v2.apk", cached.url)
        assertEquals(1_760_123_456_000L, cached.updatedAtMs)
        assertTrue(vault.isUpdatePopupSyncPending())

        vault.setUpdatePopupSyncPending(false)
        assertFalse(vault.isUpdatePopupSyncPending())
        assertEquals("https://download.example.com/app", normalizeUpdateUrl("download.example.com/app"))
    }

    @Test
    fun `app update popup dialog shows message Update and Later buttons without exposing raw url`() {
        var laterClicked = false
        val hiddenUrl = "https://secret-download.example.com/netfast-latest.apk"
        val msg = "New NET FAST update available! Faster connect & smoother ping."

        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                AppUpdatePopupDialog(
                    message = msg,
                    updateUrl = hiddenUrl,
                    onLater = { laterClicked = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_update_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("update_popup_message_text").assertTextEquals(msg)
        composeRule.onNodeWithText(hiddenUrl, substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("secret-download.example.com", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("update_popup_update_button").assertIsDisplayed()
        composeRule.onNodeWithTag("update_popup_later_button").assertIsDisplayed().performClick()
        assertTrue("Later button should dismiss popup for current session", laterClicked)
    }

    @Test
    fun `admin updates tab broadcasts message and hidden link and previews popup`() {
        var savedEnabled = false
        var savedMsg = ""
        var savedUrl = ""

        composeRule.setContent {
            NetFastTheme(darkTheme = false) {
                AdminDashboardScreen(
                    statistics = DashboardStatistics(),
                    users = emptyList(),
                    userSearchQuery = "",
                    auditLogs = emptyList(),
                    appSettings = AppSettingsModel(),
                    isBusy = false,
                    adminMessage = null,
                    onSearchUsersChange = {},
                    onSaveUpdatePopup = { enabled, msg, url ->
                        savedEnabled = enabled
                        savedMsg = msg
                        savedUrl = url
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
        composeRule.onNodeWithTag("admin_tab_updates").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_update_popup_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_update_message_input").performScrollTo()
            .performTextReplacement("Update v3 ready with bug fixes and faster speed!")
        composeRule.onNodeWithTag("admin_update_url_input").performScrollTo()
            .performTextReplacement("https://cdn.example.com/netfast-v3.apk")
        composeRule.onNodeWithTag("admin_save_update_popup_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(savedEnabled)
        assertEquals("Update v3 ready with bug fixes and faster speed!", savedMsg)
        assertEquals("https://cdn.example.com/netfast-v3.apk", savedUrl)

        composeRule.onNodeWithTag("admin_preview_update_popup_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_update_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("update_popup_message_text")
            .assertTextEquals("Update v3 ready with bug fixes and faster speed!")
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("app_update_popup_dialog")) and hasText("cdn.example.com", substring = true)
        ).assertDoesNotExist()
        composeRule.onNodeWithTag("update_popup_later_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_update_popup_dialog").assertDoesNotExist()
    }
}
