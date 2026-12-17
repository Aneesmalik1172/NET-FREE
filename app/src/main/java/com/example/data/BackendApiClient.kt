package com.example.data

import com.example.BuildConfig
import com.example.model.DashboardStatistics
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class BackendNotConfiguredException : IllegalStateException(
    "Cloud Functions backend URL is not configured. Deploy functions/ to Firebase and set CLOUD_FUNCTIONS_BASE_URL."
)

data class RedeemKeyResult(
    val plan: String,
    val durationDays: Int,
    val subscriptionExpiryMs: Long,
)

data class AdminLoginResult(
    val sessionToken: String,
    val expiresAtMs: Long,
    val mustChangeInitialPassword: Boolean,
)

data class GeneratedKeyResult(
    val rawKey: String,
    val keyHash: String,
    val keyPreview: String,
    val plan: String,
    val durationDays: Int,
)

/**
 * HTTPS client communicating with NET FAST Firebase Cloud Functions.
 * All privileged key generation, key verification, admin authentication, and
 * subscription mutations execute strictly server-side.
 */
class BackendApiClient(
    private val auth: FirebaseAuth,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    @Volatile
    var dynamicBaseUrl: String = ""

    private fun resolveBaseUrl(): String {
        val candidate = dynamicBaseUrl.ifBlank {
            BuildConfig.CLOUD_FUNCTIONS_BASE_URL.takeUnless { it == "UNCONFIGURED" }.orEmpty()
        }.trim().trimEnd('/')
        if (candidate.isBlank() || !candidate.startsWith("https://")) {
            throw BackendNotConfiguredException()
        }
        return candidate
    }

    private suspend fun getIdToken(): String {
        val user = auth.currentUser ?: error("Sign in with Google before contacting NET FAST backend.")
        return user.getIdToken(false).await().token
            ?: error("Unable to obtain Firebase ID token.")
    }

    private suspend fun postJson(
        path: String,
        bodyJson: JSONObject,
        adminSessionToken: String? = null,
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = resolveBaseUrl()
            val idToken = getIdToken()
            val reqBuilder = Request.Builder()
                .url("$baseUrl/$path")
                .header("Authorization", "Bearer $idToken")
                .header("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))

            if (!adminSessionToken.isNullOrBlank()) {
                reqBuilder.header("X-Admin-Session", adminSessionToken)
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = if (raw.startsWith("{")) JSONObject(raw) else JSONObject()
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    val errMsg = json.optString("error").ifBlank { "Backend request failed (HTTP ${resp.code})" }
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                Result.success(json)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun getJson(
        path: String,
        adminSessionToken: String? = null,
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = resolveBaseUrl()
            val idToken = getIdToken()
            val reqBuilder = Request.Builder()
                .url("$baseUrl/$path")
                .header("Authorization", "Bearer $idToken")
                .get()

            if (!adminSessionToken.isNullOrBlank()) {
                reqBuilder.header("X-Admin-Session", adminSessionToken)
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = if (raw.startsWith("{")) JSONObject(raw) else JSONObject()
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    val errMsg = json.optString("error").ifBlank { "Backend request failed (HTTP ${resp.code})" }
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                Result.success(json)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerGuestUser(userId: String): Result<Unit> =
        postJson("registerGuestUser", JSONObject().put("userId", userId)).map { }

    suspend fun checkSubscriptionExpiry(): Result<Unit> =
        postJson("checkSubscriptionExpiry", JSONObject()).map { }

    suspend fun redeemPremiumKey(userId: String, activationKey: String): Result<RedeemKeyResult> =
        postJson(
            "redeemPremiumKey",
            JSONObject().put("userId", userId).put("activationKey", activationKey.trim().uppercase())
        ).map { json ->
            RedeemKeyResult(
                plan = json.getString("plan"),
                durationDays = json.getInt("durationDays"),
                subscriptionExpiryMs = json.getLong("subscriptionExpiryMs"),
            )
        }

    suspend fun adminLogin(password: String): Result<AdminLoginResult> =
        postJson("adminLogin", JSONObject().put("password", password)).map { json ->
            AdminLoginResult(
                sessionToken = json.getString("sessionToken"),
                expiresAtMs = json.getLong("expiresAtMs"),
                mustChangeInitialPassword = json.optBoolean("mustChangeInitialPassword", false),
            )
        }

    suspend fun adminSetupInitialPassword(newPassword: String): Result<Unit> =
        postJson("adminSetupInitialPassword", JSONObject().put("newPassword", newPassword)).map { }

    suspend fun adminChangePassword(
        sessionToken: String,
        currentPassword: String,
        newPassword: String,
    ): Result<Unit> =
        postJson(
            "adminChangePassword",
            JSONObject().put("currentPassword", currentPassword).put("newPassword", newPassword),
            adminSessionToken = sessionToken,
        ).map { }

    suspend fun generatePremiumKey(
        sessionToken: String,
        planCode: String,
        customDays: Int? = null,
    ): Result<GeneratedKeyResult> {
        val payload = JSONObject().put("plan", planCode)
        if (customDays != null) {
            payload.put("customDays", customDays)
        }
        return postJson(
            "generatePremiumKey",
            payload,
            adminSessionToken = sessionToken,
        ).map { json ->
            GeneratedKeyResult(
                rawKey = json.getString("rawKey"),
                keyHash = json.getString("keyHash"),
                keyPreview = json.getString("keyPreview"),
                plan = json.getString("plan"),
                durationDays = json.getInt("durationDays"),
            )
        }
    }

    suspend fun activatePremiumDirectly(
        sessionToken: String,
        targetUserId: String,
        planCode: String,
    ): Result<Long> =
        postJson(
            "activatePremiumDirectly",
            JSONObject().put("userId", targetUserId).put("plan", planCode),
            adminSessionToken = sessionToken,
        ).map { it.getLong("subscriptionExpiryMs") }

    suspend fun extendPremium(
        sessionToken: String,
        targetUserId: String,
        planCode: String,
    ): Result<Long> =
        postJson(
            "extendPremium",
            JSONObject().put("userId", targetUserId).put("plan", planCode),
            adminSessionToken = sessionToken,
        ).map { it.getLong("subscriptionExpiryMs") }

    suspend fun revokePremium(sessionToken: String, targetUserId: String): Result<Unit> =
        postJson(
            "revokePremium",
            JSONObject().put("userId", targetUserId),
            adminSessionToken = sessionToken,
        ).map { }

    suspend fun getDashboardStatistics(sessionToken: String): Result<DashboardStatistics> =
        getJson("getDashboardStatistics", adminSessionToken = sessionToken).map { json ->
            val s = json.getJSONObject("stats")
            DashboardStatistics(
                totalUsers = s.optInt("totalUsers"),
                freeUsers = s.optInt("freeUsers"),
                premiumUsers = s.optInt("premiumUsers"),
                expiredSubscriptions = s.optInt("expiredSubscriptions"),
                activeKeys = s.optInt("activeKeys"),
                redeemedKeys = s.optInt("redeemedKeys"),
            )
        }

    suspend fun updateAppSettings(
        sessionToken: String,
        ownerName: String,
        ownerTitle: String,
        announcement: String,
        maintenanceMode: Boolean,
        planPrices: Map<String, String>,
        ownerWhatsApp: String? = null,
        ownerEmail: String? = null,
    ): Result<Unit> {
        val pricesJson = JSONObject()
        planPrices.forEach { (k, v) -> pricesJson.put(k, v) }
        val body = JSONObject()
            .put("ownerName", ownerName)
            .put("ownerTitle", ownerTitle)
            .put("announcement", announcement)
            .put("maintenanceMode", maintenanceMode)
            .put("planPrices", pricesJson)
        if (!ownerWhatsApp.isNullOrBlank()) body.put("ownerWhatsApp", ownerWhatsApp)
        if (!ownerEmail.isNullOrBlank()) body.put("ownerEmail", ownerEmail)
        return postJson("updateAppSettings", body, adminSessionToken = sessionToken).map { }
    }
}
