package com.example.security

import android.content.Context
import com.example.model.AccountType
import com.example.model.BonusPlatform
import com.example.model.BonusTaskItem
import com.example.model.GameRouteItem
import com.example.model.GameSource
import com.example.model.KeyRedemptionMode
import com.example.model.PremiumKeyRecord
import com.example.model.PremiumStatus
import com.example.model.SubscriptionHistoryItem
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.example.model.WireGuardProfile
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Date

/**
 * Device-local encrypted/vaulted store for NET FAST user subscriptions, single-use keys,
 * bonus task states, and owner admin password verification when running without Google Login.
 */
class LocalVaultStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun verifyAdminPassword(candidate: String): Boolean {
        val storedHash = prefs.getString(KEY_ADMIN_PW_HASH, DEFAULT_ADMIN_PW_HASH) ?: DEFAULT_ADMIN_PW_HASH
        val candidateHash = sha256Hex(candidate)
        return MessageDigest.isEqual(
            storedHash.toByteArray(Charsets.UTF_8),
            candidateHash.toByteArray(Charsets.UTF_8),
        )
    }

    fun updateAdminPassword(newPassword: String) {
        if (newPassword.length < 6) return
        prefs.edit().putString(KEY_ADMIN_PW_HASH, sha256Hex(newPassword)).apply()
    }

    fun loadUserProfile(guestUserId: String): UserProfile {
        val status = prefs.getString(KEY_PREMIUM_STATUS, PremiumStatus.FREE.code) ?: PremiumStatus.FREE.code
        val plan = prefs.getString(KEY_ACTIVE_PLAN, SubscriptionPlan.NONE.code) ?: SubscriptionPlan.NONE.code
        val startMs = prefs.getLong(KEY_SUB_START_MS, 0L)
        val expiryMs = prefs.getLong(KEY_SUB_EXPIRY_MS, 0L)
        val now = System.currentTimeMillis()
        val effectiveStatus = if (status == PremiumStatus.PREMIUM.code && expiryMs > 0L && expiryMs <= now) {
            PremiumStatus.EXPIRED.code
        } else {
            status
        }
        val effectivePlan = if (effectiveStatus == PremiumStatus.EXPIRED.code) SubscriptionPlan.NONE.code else plan

        return UserProfile(
            id = guestUserId,
            authUid = guestUserId,
            userId = guestUserId,
            accountType = AccountType.GUEST.code,
            premiumStatus = effectiveStatus,
            activePlan = effectivePlan,
            subscriptionStart = startMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            subscriptionExpiry = expiryMs.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
        )
    }

    fun activateSubscription(
        guestUserId: String,
        planCode: String,
        durationDays: Int,
        action: String,
        note: String,
    ): UserProfile {
        val safeDays = durationDays.coerceIn(1, 3650)
        val now = System.currentTimeMillis()
        val existingExpiry = prefs.getLong(KEY_SUB_EXPIRY_MS, 0L)
        val baseTime = if (existingExpiry > now) existingExpiry else now
        val newExpiry = baseTime + safeDays.toLong() * DAY_MS

        prefs.edit()
            .putString(KEY_PREMIUM_STATUS, PremiumStatus.PREMIUM.code)
            .putString(KEY_ACTIVE_PLAN, planCode)
            .putLong(KEY_SUB_START_MS, if (prefs.getLong(KEY_SUB_START_MS, 0L) > 0L) prefs.getLong(KEY_SUB_START_MS, 0L) else now)
            .putLong(KEY_SUB_EXPIRY_MS, newExpiry)
            .apply()

        appendHistory(
            SubscriptionHistoryItem(
                id = "hist_${now}",
                userId = guestUserId,
                plan = planCode,
                action = action,
                note = note,
                createdAt = Timestamp(Date(now)),
            )
        )
        return loadUserProfile(guestUserId)
    }

    fun revokeSubscription(guestUserId: String): UserProfile {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putString(KEY_PREMIUM_STATUS, PremiumStatus.FREE.code)
            .putString(KEY_ACTIVE_PLAN, SubscriptionPlan.NONE.code)
            .putLong(KEY_SUB_EXPIRY_MS, now)
            .apply()
        appendHistory(
            SubscriptionHistoryItem(
                id = "hist_${now}",
                userId = guestUserId,
                plan = SubscriptionPlan.NONE.code,
                action = "REVOKED",
                note = "Subscription revoked by Admin",
                createdAt = Timestamp(Date(now)),
            )
        )
        return loadUserProfile(guestUserId)
    }

    fun loadHistory(): List<SubscriptionHistoryItem> {
        val raw = prefs.getString(KEY_HISTORY_JSON, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        SubscriptionHistoryItem(
                            id = obj.optString("id"),
                            userId = obj.optString("userId"),
                            plan = obj.optString("plan"),
                            action = obj.optString("action"),
                            note = obj.optString("note"),
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun appendHistory(item: SubscriptionHistoryItem) {
        val current = loadHistory().toMutableList()
        current.add(0, item)
        val trimmed = current.take(30)
        val arr = JSONArray()
        trimmed.forEach { entry ->
            arr.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("userId", entry.userId)
                    .put("plan", entry.plan)
                    .put("action", entry.action)
                    .put("note", entry.note)
                    .put("createdAtMs", entry.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        prefs.edit().putString(KEY_HISTORY_JSON, arr.toString()).apply()
    }

    fun generateLocalKey(
        planCode: String,
        durationDays: Int,
        redemptionMode: String = KeyRedemptionMode.SINGLE_USE,
    ): Pair<String, PremiumKeyRecord> {
        val rawKey = buildFormattedKey()
        val keyHash = sha256Hex(rawKey)
        val preview = "${rawKey.take(7)}-****-****-${rawKey.takeLast(4)}"
        val now = System.currentTimeMillis()
        val record = PremiumKeyRecord(
            id = keyHash,
            keyHash = keyHash,
            keyPreview = preview,
            plan = planCode,
            durationDays = durationDays.toLong(),
            status = "UNUSED",
            redemptionMode = redemptionMode,
            redeemedByUsers = emptyList(),
            createdAt = Timestamp(Date(now)),
        )
        val existing = loadLocalKeysInternal().toMutableList()
        existing.add(0, LocalKeyEntry(rawKey = rawKey, record = record))
        saveLocalKeysInternal(existing)
        return rawKey to record
    }

    fun loadLocalKeyRecords(): List<PremiumKeyRecord> =
        loadLocalKeysInternal().map { it.record }

    fun findLocalKeyDuration(rawKey: String): Int? {
        val normalized = normalizeActivationKey(rawKey)
        return loadLocalKeysInternal()
            .firstOrNull { normalizeActivationKey(it.rawKey) == normalized }
            ?.record?.durationDays?.toInt()
    }

    fun redeemLocalKey(userId: String, rawKey: String): Result<Pair<String, Int>> {
        val normalized = normalizeActivationKey(rawKey)
        val list = loadLocalKeysInternal().toMutableList()
        val idx = list.indexOfFirst { normalizeActivationKey(it.rawKey) == normalized }
        if (idx < 0) {
            return Result.failure(IllegalArgumentException("Key not recognized locally."))
        }
        val entry = list[idx]
        val now = System.currentTimeMillis()
        if (entry.record.isSharedPerUser) {
            if (userId in entry.record.redeemedByUsers) {
                return Result.failure(IllegalStateException("This shared key has already been used on your User ID."))
            }
            val updatedUsers = entry.record.redeemedByUsers + userId
            list[idx] = entry.copy(
                record = entry.record.copy(
                    status = "UNUSED",
                    redeemedBy = userId,
                    redeemedByUsers = updatedUsers,
                    redeemedAt = Timestamp(Date(now)),
                )
            )
            saveLocalKeysInternal(list)
            return Result.success(entry.record.plan to entry.record.durationDays.toInt().coerceAtLeast(1))
        }

        if (entry.record.status == "REDEEMED") {
            return Result.failure(IllegalStateException("This activation key has already been redeemed."))
        }
        list[idx] = entry.copy(
            record = entry.record.copy(
                status = "REDEEMED",
                redeemedBy = userId,
                redeemedByUsers = listOf(userId),
                redeemedAt = Timestamp(Date(now)),
            )
        )
        saveLocalKeysInternal(list)
        return Result.success(entry.record.plan to entry.record.durationDays.toInt().coerceAtLeast(1))
    }

    private fun buildFormattedKey(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val groups = (0 until 4).map {
            buildString {
                repeat(4) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
            }
        }
        return "NF-${groups.joinToString("-")}"
    }

    private data class LocalKeyEntry(val rawKey: String, val record: PremiumKeyRecord)

    private fun loadLocalKeysInternal(): List<LocalKeyEntry> {
        val raw = prefs.getString(KEY_LOCAL_KEYS_JSON, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val usersJson = o.optJSONArray("redeemedByUsers")
                    val redeemedUsers = buildList {
                        if (usersJson != null) {
                            for (uIdx in 0 until usersJson.length()) {
                                val uid = usersJson.optString(uIdx)
                                if (uid.isNotBlank()) add(uid)
                            }
                        }
                    }
                    val record = PremiumKeyRecord(
                        id = o.optString("keyHash"),
                        keyHash = o.optString("keyHash"),
                        keyPreview = o.optString("keyPreview"),
                        plan = o.optString("plan", SubscriptionPlan.THREE_DAYS.code),
                        durationDays = o.optLong("durationDays", 3L),
                        status = o.optString("status", "UNUSED"),
                        redemptionMode = o.optString("redemptionMode", KeyRedemptionMode.SINGLE_USE),
                        redeemedByUsers = redeemedUsers,
                        redeemedBy = o.optString("redeemedBy").takeIf { it.isNotBlank() },
                        createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                    )
                    add(LocalKeyEntry(o.optString("rawKey"), record))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveLocalKeysInternal(items: List<LocalKeyEntry>) {
        val arr = JSONArray()
        items.take(200).forEach { item ->
            val usersArr = JSONArray().apply {
                item.record.redeemedByUsers.forEach { put(it) }
            }
            arr.put(
                JSONObject()
                    .put("rawKey", item.rawKey)
                    .put("keyHash", item.record.keyHash)
                    .put("keyPreview", item.record.keyPreview)
                    .put("plan", item.record.plan)
                    .put("durationDays", item.record.durationDays)
                    .put("status", item.record.status)
                    .put("redemptionMode", item.record.redemptionMode)
                    .put("redeemedByUsers", usersArr)
                    .put("redeemedBy", item.record.redeemedBy ?: "")
                    .put("createdAtMs", item.record.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        prefs.edit().putString(KEY_LOCAL_KEYS_JSON, arr.toString()).apply()
    }

    fun loadBonusTasks(): List<BonusTaskItem> {
        val raw = prefs.getString(KEY_BONUS_TASKS_JSON, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        BonusTaskItem(
                            id = o.optString("id"),
                            platform = o.optString("platform", BonusPlatform.YOUTUBE.code),
                            title = o.optString("title"),
                            url = o.optString("url"),
                            rewardKey = o.optString("rewardKey"),
                            durationDays = o.optInt("durationDays", 3),
                            active = o.optBoolean("active", true),
                            createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveBonusTasks(tasks: List<BonusTaskItem>) {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("platform", t.platform)
                    .put("title", t.title)
                    .put("url", t.url)
                    .put("rewardKey", t.rewardKey)
                    .put("durationDays", t.durationDays)
                    .put("active", t.active)
                    .put("createdAtMs", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        prefs.edit().putString(KEY_BONUS_TASKS_JSON, arr.toString()).apply()
    }

    fun addOrUpdateBonusTask(task: BonusTaskItem): List<BonusTaskItem> {
        val list = loadBonusTasks().filterNot { it.id == task.id }.toMutableList()
        list.add(0, task)
        saveBonusTasks(list)
        return list
    }

    fun deleteBonusTask(taskId: String): List<BonusTaskItem> {
        val list = loadBonusTasks().filterNot { it.id == taskId }
        saveBonusTasks(list)
        return list
    }

    fun loadVisitedBonusIds(): Set<String> =
        prefs.getStringSet(KEY_VISITED_BONUS_IDS, emptySet())?.toSet() ?: emptySet()

    fun markBonusVisited(taskId: String): Set<String> {
        val updated = loadVisitedBonusIds() + taskId
        prefs.edit().putStringSet(KEY_VISITED_BONUS_IDS, updated).apply()
        return updated
    }

    fun loadClaimedBonusIds(): Set<String> =
        prefs.getStringSet(KEY_CLAIMED_BONUS_IDS, emptySet())?.toSet() ?: emptySet()

    fun markBonusClaimed(taskId: String): Set<String> {
        val updated = loadClaimedBonusIds() + taskId
        prefs.edit().putStringSet(KEY_CLAIMED_BONUS_IDS, updated).apply()
        return updated
    }

    // --- 7-Day Free Welcome Gift ---
    fun hasClaimedWelcomeGift(): Boolean =
        prefs.getBoolean(KEY_WELCOME_GIFT_CLAIMED, false)

    fun markWelcomeGiftClaimed() {
        prefs.edit().putBoolean(KEY_WELCOME_GIFT_CLAIMED, true).apply()
    }

    // --- Cloud Sync Tracking (for Admin keys & bonus tasks) ---
    fun loadUnsyncedKeyHashes(): Set<String> =
        prefs.getStringSet(KEY_UNSYNCED_KEY_HASHES, emptySet())?.toSet() ?: emptySet()

    fun markKeySyncPending(keyHash: String) {
        val updated = loadUnsyncedKeyHashes() + keyHash
        prefs.edit().putStringSet(KEY_UNSYNCED_KEY_HASHES, updated).apply()
    }

    fun markKeySynced(keyHash: String) {
        val updated = loadUnsyncedKeyHashes() - keyHash
        prefs.edit().putStringSet(KEY_UNSYNCED_KEY_HASHES, updated).apply()
    }

    fun loadUnsyncedBonusIds(): Set<String> =
        prefs.getStringSet(KEY_UNSYNCED_BONUS_IDS, emptySet())?.toSet() ?: emptySet()

    fun markBonusSyncPending(taskId: String) {
        val updated = loadUnsyncedBonusIds() + taskId
        prefs.edit().putStringSet(KEY_UNSYNCED_BONUS_IDS, updated).apply()
    }

    fun markBonusSynced(taskId: String) {
        val updated = loadUnsyncedBonusIds() - taskId
        prefs.edit().putStringSet(KEY_UNSYNCED_BONUS_IDS, updated).apply()
    }

    // --- Custom & Admin Game Routes ---
    fun loadCustomGames(): List<GameRouteItem> =
        decodeGamesJson(prefs.getString(KEY_USER_CUSTOM_GAMES_JSON, "[]") ?: "[]", GameSource.USER_CUSTOM)

    fun saveCustomGames(games: List<GameRouteItem>) {
        prefs.edit().putString(KEY_USER_CUSTOM_GAMES_JSON, encodeGamesJson(games)).apply()
    }

    fun addCustomGame(title: String, probeHost: String, probePort: Int, tip: String = ""): Pair<GameRouteItem, List<GameRouteItem>> {
        val cleanTitle = title.trim().take(60)
        val cleanHost = probeHost.trim().take(120)
        val safePort = probePort.coerceIn(1, 65535)
        val item = GameRouteItem(
            id = "custom_game_${System.currentTimeMillis()}",
            title = cleanTitle,
            probeHost = cleanHost,
            probePort = safePort,
            tip = tip.trim().take(240),
            source = GameSource.USER_CUSTOM.code,
            createdAt = Timestamp(Date()),
        )
        val updated = (listOf(item) + loadCustomGames()).distinctBy { it.id }
        saveCustomGames(updated)
        return item to updated
    }

    fun deleteCustomGame(gameId: String): List<GameRouteItem> {
        val updated = loadCustomGames().filterNot { it.id == gameId }
        saveCustomGames(updated)
        return updated
    }

    fun loadAdminGames(): List<GameRouteItem> =
        decodeGamesJson(prefs.getString(KEY_ADMIN_GAMES_JSON, "[]") ?: "[]", GameSource.ADMIN)

    fun saveAdminGames(games: List<GameRouteItem>) {
        prefs.edit().putString(KEY_ADMIN_GAMES_JSON, encodeGamesJson(games)).apply()
    }

    fun addOrUpdateAdminGame(game: GameRouteItem): List<GameRouteItem> {
        val list = loadAdminGames().filterNot { it.id == game.id }.toMutableList()
        list.add(0, game)
        saveAdminGames(list)
        return list
    }

    fun deleteAdminGame(gameId: String): List<GameRouteItem> {
        val list = loadAdminGames().filterNot { it.id == gameId }
        saveAdminGames(list)
        return list
    }

    private fun decodeGamesJson(raw: String, fallbackSource: GameSource): List<GameRouteItem> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val title = o.optString("title")
                    val host = o.optString("probeHost")
                    if (title.isNotBlank() && host.isNotBlank()) {
                        add(
                            GameRouteItem(
                                id = o.optString("id"),
                                title = title,
                                probeHost = host,
                                probePort = o.optInt("probePort", 443).coerceIn(1, 65535),
                                tip = o.optString("tip"),
                                source = o.optString("source", fallbackSource.code),
                                createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeGamesJson(games: List<GameRouteItem>): String {
        val arr = JSONArray()
        games.take(100).forEach { g ->
            arr.put(
                JSONObject()
                    .put("id", g.id)
                    .put("title", g.title)
                    .put("probeHost", g.probeHost)
                    .put("probePort", g.probePort)
                    .put("tip", g.tip)
                    .put("source", g.source)
                    .put("createdAtMs", g.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        return arr.toString()
    }

    // --- Optional WireGuard Profile ---
    fun loadWireGuardProfile(): WireGuardProfile? {
        val raw = prefs.getString(KEY_WG_PROFILE_JSON, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val conf = o.optString("rawConfig")
            if (conf.isBlank()) return null
            WireGuardProfile(
                profileName = o.optString("profileName", "Gaming Profile"),
                rawConfig = conf,
                interfaceAddress = o.optString("interfaceAddress"),
                dnsSummary = o.optString("dnsSummary"),
                endpointSummary = o.optString("endpointSummary"),
                allowedIpsSummary = o.optString("allowedIpsSummary"),
                updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
            )
        }.getOrNull()
    }

    fun saveWireGuardProfile(profile: WireGuardProfile) {
        val obj = JSONObject()
            .put("profileName", profile.profileName)
            .put("rawConfig", profile.rawConfig)
            .put("interfaceAddress", profile.interfaceAddress)
            .put("dnsSummary", profile.dnsSummary)
            .put("endpointSummary", profile.endpointSummary)
            .put("allowedIpsSummary", profile.allowedIpsSummary)
            .put("updatedAtMs", profile.updatedAtMs)
        prefs.edit().putString(KEY_WG_PROFILE_JSON, obj.toString()).apply()
    }

    fun clearWireGuardProfile() {
        prefs.edit().remove(KEY_WG_PROFILE_JSON).apply()
    }

    // --- Global App Update Popup Cache & Pending Sync Flag ---
    fun saveUpdatePopupCache(
        enabled: Boolean,
        message: String,
        url: String,
        updatedAtMs: Long,
    ) {
        val obj = JSONObject()
            .put("enabled", enabled)
            .put("message", message)
            .put("url", url)
            .put("updatedAtMs", updatedAtMs)
        prefs.edit().putString(KEY_UPDATE_POPUP_JSON, obj.toString()).apply()
    }

    fun loadUpdatePopupCache(): UpdatePopupCache? {
        val raw = prefs.getString(KEY_UPDATE_POPUP_JSON, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            UpdatePopupCache(
                enabled = o.optBoolean("enabled", false),
                message = o.optString("message", ""),
                url = o.optString("url", ""),
                updatedAtMs = o.optLong("updatedAtMs", 0L),
            )
        }.getOrNull()
    }

    fun setUpdatePopupSyncPending(pending: Boolean) {
        prefs.edit().putBoolean(KEY_UPDATE_POPUP_SYNC_PENDING, pending).apply()
    }

    fun isUpdatePopupSyncPending(): Boolean =
        prefs.getBoolean(KEY_UPDATE_POPUP_SYNC_PENDING, false)

    data class UpdatePopupCache(
        val enabled: Boolean,
        val message: String,
        val url: String,
        val updatedAtMs: Long,
    )

    companion object {
        private const val PREFS_NAME = "netfast_local_vault"
        private const val KEY_ADMIN_PW_HASH = "admin_pw_hash"
        private const val DEFAULT_ADMIN_PW_HASH = "76fae46b4ac57a06966c997244f60698dcba16d79bab6823282f60e3e298d3d4"
        private const val KEY_PREMIUM_STATUS = "premium_status"
        private const val KEY_ACTIVE_PLAN = "active_plan"
        private const val KEY_SUB_START_MS = "sub_start_ms"
        private const val KEY_SUB_EXPIRY_MS = "sub_expiry_ms"
        private const val KEY_HISTORY_JSON = "history_json"
        private const val KEY_LOCAL_KEYS_JSON = "local_keys_json"
        private const val KEY_BONUS_TASKS_JSON = "bonus_tasks_json"
        private const val KEY_VISITED_BONUS_IDS = "visited_bonus_ids"
        private const val KEY_CLAIMED_BONUS_IDS = "claimed_bonus_ids"
        private const val KEY_WELCOME_GIFT_CLAIMED = "welcome_gift_claimed_v1"
        private const val KEY_UNSYNCED_KEY_HASHES = "unsynced_key_hashes"
        private const val KEY_UNSYNCED_BONUS_IDS = "unsynced_bonus_ids"
        private const val KEY_USER_CUSTOM_GAMES_JSON = "user_custom_games_json"
        private const val KEY_ADMIN_GAMES_JSON = "admin_games_json"
        private const val KEY_WG_PROFILE_JSON = "wg_profile_json"
        private const val KEY_UPDATE_POPUP_JSON = "update_popup_json"
        private const val KEY_UPDATE_POPUP_SYNC_PENDING = "update_popup_sync_pending"
        private const val DAY_MS = 86_400_000L

        val ACTIVATION_KEY_REGEX = Regex("^NF-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")

        /**
         * Strips invisible/zero-width characters, whitespace, and newlines from pasted keys
         * and auto-formats compact 18-character NFXXXXXXXXXXXXXXXX strings into NF-XXXX-XXXX-XXXX-XXXX.
         */
        fun normalizeActivationKey(raw: String): String {
            val cleaned = raw
                .replace(Regex("[\\u200B-\\u200D\\uFEFF\\s]"), "")
                .uppercase()
            val stripped = cleaned.replace("-", "")
            return if (stripped.length == 18 && stripped.startsWith("NF") && stripped.all { it.isLetterOrDigit() }) {
                "NF-${stripped.substring(2, 6)}-${stripped.substring(6, 10)}-${stripped.substring(10, 14)}-${stripped.substring(14, 18)}"
            } else {
                cleaned
            }
        }

        fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
