package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.contact.OwnerContactHelper
import com.example.model.AppSettingsModel
import com.example.model.DashboardStatistics
import com.example.model.NetworkTelemetry
import com.example.model.NetworkTransportInfo
import com.example.model.OptimizationSessionState
import com.example.model.PremiumStatus
import com.example.model.SubscriptionPlan
import com.example.model.SupportedGame
import com.example.model.UserProfile
import com.example.network.NetworkTelemetryEngine
import com.example.security.IdentityManager
import com.example.security.UserAppPreferences
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GamingScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StartupSplashScreen
import com.example.ui.screens.UserManualScreen
import com.example.ui.theme.NetFastTheme
import com.google.firebase.Timestamp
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
                    isSignedInWithGoogle = false,
                    appSettings = AppSettingsModel(),
                    subscriptionHistory = emptyList(),
                    isRedeemingKey = false,
                    onRedeemKey = {},
                    onUserIdCopied = {},
                    onContactUnavailable = {},
                    onAuthError = {},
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
                    onRunOneTapBoost = {},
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
        composeRule.onNodeWithTag("stop_optimization_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_theme_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_voice_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("one_tap_boost_button"))
        composeRule.onNodeWithTag("one_tap_boost_button").assertIsDisplayed()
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
                    isSignedInWithGoogle = false,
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
                    onAuthError = {},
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
}
