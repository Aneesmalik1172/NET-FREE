package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SubscriptionPlan(
    val code: String,
    val displayName: String,
    val durationDays: Int,
    val defaultPrice: String,
    val highlight: String,
) {
    NONE("NONE", "Free Tier", 0, "Rs 0", "Basic speed & stability tools"),
    THREE_DAYS("3_DAYS", "3 Days", 3, "Rs 20", "Trial pass — try all Premium features"),
    ONE_WEEK("1_WEEK", "1 Week", 7, "Rs 70", "Starter weekly optimizer"),
    TWO_WEEKS("2_WEEKS", "2 Weeks", 14, "Rs 130", "Two-week pro pass"),
    THREE_WEEKS("3_WEEKS", "3 Weeks", 21, "Rs 190", "Most popular value"),
    SIX_WEEKS("6_WEEKS", "6 Weeks", 42, "Rs 370", "Extended pro bundle"),
    ONE_YEAR("1_YEAR", "1 Year", 365, "Rs 500", "Best annual value"),
    CUSTOM("CUSTOM", "Custom Pass", 1, "Custom", "Owner custom-day activation key"),
    ONE_MONTH("1_MONTH", "1 Month", 30, "Rs 250", "Legacy monthly plan"),
    THREE_MONTHS("3_MONTHS", "3 Months", 90, "Rs 650", "Legacy 3-month plan"),
    SIX_MONTHS("6_MONTHS", "6 Months", 180, "Rs 1100", "Legacy 6-month plan");

    companion object {
        val purchasablePlans: List<SubscriptionPlan> =
            listOf(THREE_DAYS, ONE_WEEK, TWO_WEEKS, THREE_WEEKS, SIX_WEEKS, ONE_YEAR)

        fun fromCode(code: String?): SubscriptionPlan =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}

enum class PremiumStatus(val code: String) {
    FREE("FREE"),
    PREMIUM("PREMIUM"),
    EXPIRED("EXPIRED");

    companion object {
        fun fromCode(code: String?): PremiumStatus =
            entries.firstOrNull { it.code == code } ?: FREE
    }
}

enum class AccountType(val code: String) {
    GUEST("GUEST"),
    GOOGLE_LINKED("GOOGLE_LINKED");

    companion object {
        fun fromCode(code: String?): AccountType =
            entries.firstOrNull { it.code == code } ?: GUEST
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val authUid: String = "",
    val userId: String = "",
    val accountType: String = AccountType.GUEST.code,
    val premiumStatus: String = PremiumStatus.FREE.code,
    val activePlan: String = SubscriptionPlan.NONE.code,
    val recoveryEmail: String? = null,
    val subscriptionStart: Timestamp? = null,
    val subscriptionExpiry: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val resolvedPlan: SubscriptionPlan get() = SubscriptionPlan.fromCode(activePlan)
    val resolvedStatus: PremiumStatus get() = PremiumStatus.fromCode(premiumStatus)
    val isCurrentlyPremium: Boolean
        get() {
            if (resolvedStatus != PremiumStatus.PREMIUM) return false
            val exp = subscriptionExpiry ?: return true
            return exp.toDate().time > System.currentTimeMillis()
        }
}

@Keep
@IgnoreExtraProperties
data class SubscriptionHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plan: String = "",
    val action: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

object KeyRedemptionMode {
    const val SINGLE_USE = "SINGLE_USE"
    const val ONCE_PER_USER = "ONCE_PER_USER"
}

@Keep
@IgnoreExtraProperties
data class PremiumKeyRecord(
    @DocumentId val id: String = "",
    val keyHash: String = "",
    val keyPreview: String = "",
    val plan: String = SubscriptionPlan.ONE_MONTH.code,
    val durationDays: Long = 30L,
    val status: String = "UNUSED",
    val redemptionMode: String = KeyRedemptionMode.SINGLE_USE,
    val redeemedByUsers: List<String> = emptyList(),
    val redeemedBy: String? = null,
    val redeemedByAuthUid: String? = null,
    val redeemedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val isSharedPerUser: Boolean get() = redemptionMode == KeyRedemptionMode.ONCE_PER_USER
}

data class BuiltInPackageKey(
    val plan: SubscriptionPlan,
    val rawKey: String,
    val durationDays: Int,
    val isRedeemedOnThisDevice: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class AppSettingsModel(
    @DocumentId val id: String = "",
    val ownerName: String = "ANEES MALIK",
    val ownerTitle: String = "Founder, Developer & CEO",
    val announcement: String = "",
    val maintenanceMode: Boolean = false,
    val planPrices: Map<String, String> = defaultPricesMap(),
    val cloudFunctionsBaseUrl: String = "",
    val updatePopupEnabled: Boolean = false,
    val updatePopupMessage: String = "",
    val updatePopupUrl: String = "",
    val updatePopupUpdatedAtMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val hasActiveUpdatePopup: Boolean
        get() = updatePopupEnabled && updatePopupMessage.isNotBlank()

    fun priceFor(plan: SubscriptionPlan): String =
        planPrices[plan.code]?.takeIf { it.isNotBlank() } ?: plan.defaultPrice

    companion object {
        fun defaultPricesMap(): Map<String, String> =
            SubscriptionPlan.purchasablePlans.associate { it.code to it.defaultPrice }
    }
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class DashboardStatistics(
    val totalUsers: Int = 0,
    val freeUsers: Int = 0,
    val premiumUsers: Int = 0,
    val expiredSubscriptions: Int = 0,
    val activeKeys: Int = 0,
    val redeemedKeys: Int = 0,
)

enum class BonusPlatform(
    val code: String,
    val displayName: String,
    val defaultTaskTitle: String,
) {
    YOUTUBE("YOUTUBE", "YouTube", "Subscribe to Our YouTube Channel"),
    TELEGRAM("TELEGRAM", "Telegram", "Follow Our Telegram Channel"),
    WHATSAPP("WHATSAPP", "WhatsApp", "Join Our WhatsApp Group"),
    WEBSITE("WEBSITE", "Website", "Visit Our Official Website"),
    FACEBOOK("FACEBOOK", "Facebook", "Follow Our Facebook Page"),
    TIKTOK("TIKTOK", "TikTok", "Follow Our TikTok Profile"),
    INSTAGRAM("INSTAGRAM", "Instagram", "Follow Us on Instagram"),
    OTHER("OTHER", "Other Link", "Visit Link & Claim Bonus Key");

    companion object {
        fun fromCode(code: String?): BonusPlatform =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: YOUTUBE
    }
}

@Keep
@IgnoreExtraProperties
data class BonusTaskItem(
    @DocumentId val id: String = "",
    val platform: String = BonusPlatform.YOUTUBE.code,
    val title: String = "",
    val url: String = "",
    val rewardKey: String = "",
    val durationDays: Int = 3,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val resolvedPlatform: BonusPlatform get() = BonusPlatform.fromCode(platform)
}

enum class SupportedGame(
    val id: String,
    val title: String,
    val probeHost: String,
    val probePort: Int,
) {
    PUBG_MOBILE("pubg", "PUBG Mobile", "1.1.1.1", 443),
    BGMI("bgmi", "BGMI", "8.8.8.8", 443),
    FREE_FIRE("free_fire", "Free Fire", "1.0.0.1", 443),
    COD_MOBILE("codm", "Call of Duty Mobile", "8.8.4.4", 443),
    OTHER("other", "Other Online Games", "9.9.9.9", 443);

    companion object {
        fun fromId(id: String?): SupportedGame =
            entries.firstOrNull { it.id == id } ?: PUBG_MOBILE
    }
}

enum class GameSource(val code: String) {
    BUILTIN("BUILTIN"),
    ADMIN("ADMIN"),
    USER_CUSTOM("USER_CUSTOM");

    companion object {
        fun fromCode(code: String?): GameSource =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: BUILTIN
    }
}

@Keep
@IgnoreExtraProperties
data class GameRouteItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val probeHost: String = "1.1.1.1",
    val probePort: Int = 443,
    val tip: String = "",
    val source: String = GameSource.ADMIN.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val resolvedSource: GameSource get() = GameSource.fromCode(source)

    companion object {
        fun fromSupportedGame(game: SupportedGame): GameRouteItem = GameRouteItem(
            id = game.id,
            title = game.title,
            probeHost = game.probeHost,
            probePort = game.probePort,
            tip = "",
            source = GameSource.BUILTIN.code,
        )

        val builtInGames: List<GameRouteItem> =
            SupportedGame.entries.map { fromSupportedGame(it) }
    }
}

data class WireGuardProfile(
    val profileName: String = "Gaming Profile",
    val rawConfig: String = "",
    val interfaceAddress: String = "",
    val dnsSummary: String = "",
    val endpointSummary: String = "",
    val allowedIpsSummary: String = "",
    val updatedAtMs: Long = 0L,
)

sealed interface WireGuardTunnelState {
    data object Disconnected : WireGuardTunnelState
    data class Connecting(val profileName: String) : WireGuardTunnelState
    data class Connected(
        val profileName: String,
        val endpoint: String,
        val rxBytes: Long = 0L,
        val txBytes: Long = 0L,
        val startedAtMs: Long = 0L,
    ) : WireGuardTunnelState
    data class Error(val message: String) : WireGuardTunnelState
}

enum class DnsPreset(
    val id: String,
    val label: String,
    val primary: String,
    val secondary: String,
) {
    CLOUDFLARE("cloudflare", "Cloudflare (1.1.1.1)", "1.1.1.1", "1.0.0.1"),
    GOOGLE("google", "Google DNS (8.8.8.8)", "8.8.8.8", "8.8.4.4"),
    QUAD9("quad9", "Quad9 Security (9.9.9.9)", "9.9.9.9", "149.112.112.112"),
    CUSTOM("custom", "Custom DNS", "1.1.1.1", "8.8.8.8");

    companion object {
        fun fromId(id: String?): DnsPreset =
            entries.firstOrNull { it.id == id } ?: CLOUDFLARE
    }
}

data class DnsBenchmarkEntry(
    val preset: DnsPreset,
    val host: String,
    val latencyMs: Double?,
)

data class NetworkTransportInfo(
    val isOnline: Boolean = false,
    val transportLabel: String = "Checking...",
    val isValidated: Boolean = false,
    val isMetered: Boolean = false,
    val linkDownKbps: Int = 0,
    val linkUpKbps: Int = 0,
)

data class OneTapBoostReport(
    val beforePingMs: Double?,
    val afterPingMs: Double?,
    val beforeJitterMs: Double?,
    val afterJitterMs: Double?,
    val beforeLossPercent: Double?,
    val afterLossPercent: Double?,
    val beforeDownloadMbps: Double?,
    val afterDownloadMbps: Double?,
    val beforeUploadMbps: Double?,
    val afterUploadMbps: Double?,
    val networkInfo: NetworkTransportInfo,
    val detectedIssues: List<String>,
    val appliedActions: List<String>,
    val fastestDnsLabel: String?,
    val timestampMs: Long,
)

data class NetworkTelemetry(
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val packetLossPercent: Double? = null,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val stabilityLabel: String = "Idle",
    val isProbing: Boolean = false,
    val isSpeedTesting: Boolean = false,
    val isOptimizing: Boolean = false,
    val optimizationStepLabel: String? = null,
    val optimizedDnsLabel: String? = null,
    val baselinePingMs: Double? = null,
    val optimizedPingMs: Double? = null,
    val dnsResults: List<DnsBenchmarkEntry> = emptyList(),
    val networkInfo: NetworkTransportInfo = NetworkTransportInfo(),
    val latestBoostReport: OneTapBoostReport? = null,
    val lastMeasuredAtMs: Long = 0L,
    val errorMessage: String? = null,
)

sealed interface OptimizationSessionState {
    data object Idle : OptimizationSessionState
    data class Optimizing(val stepLabel: String) : OptimizationSessionState
    data class Monitoring(
        val startedAtMs: Long,
        val networkInfo: NetworkTransportInfo,
        val activeDnsLabel: String,
        val pingMs: Double? = null,
        val jitterMs: Double? = null,
        val packetLossPercent: Double? = null,
        val stabilityLabel: String = "Monitoring",
        val rxBytes: Long = 0L,
        val txBytes: Long = 0L,
    ) : OptimizationSessionState
    data class Unavailable(val reason: String) : OptimizationSessionState
}
