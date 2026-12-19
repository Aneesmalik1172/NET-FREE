package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountType
import com.example.model.AdminAuditLog
import com.example.model.AppSettingsModel
import com.example.model.BonusTaskItem
import com.example.model.GameRouteItem
import com.example.model.GameSource
import com.example.model.KeyRedemptionMode
import com.example.model.PremiumKeyRecord
import com.example.model.PremiumStatus
import com.example.model.SubscriptionHistoryItem
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.example.security.LocalVaultStore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Single source of truth for Firestore operations.
 * Always initialized with R.string.firestore_database_id (never parameterless getInstance()).
 * Works directly with the installation's NETFAST userId without requiring Google Sign-In.
 */
class NetFastRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    suspend fun ensureUserProfile(guestUserId: String): Result<Unit> {
        if (guestUserId.isBlank()) return Result.failure(IllegalArgumentException("Blank userId"))
        val docPath = "users/$guestUserId"
        return try {
            val docRef = db.collection("users").document(guestUserId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "authUid" to guestUserId,
                    "userId" to guestUserId,
                    "accountType" to AccountType.GUEST.code,
                    "premiumStatus" to PremiumStatus.FREE.code,
                    "activePlan" to SubscriptionPlan.NONE.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeSubscriptionHistory(userId: String): Flow<List<SubscriptionHistoryItem>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/history"
        emitAll(
            db.collection("users").document(userId).collection("history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionHistoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    data class SyncDocResult<T>(
        val value: T,
        val isFromCache: Boolean,
    )

    fun observeAppSettings(): Flow<AppSettingsModel> =
        observeAppSettingsWithMeta().map { it.value }

    fun observeAppSettingsWithMeta(): Flow<SyncDocResult<AppSettingsModel>> = flow {
        val path = "app_settings/config"
        emitAll(
            db.collection("app_settings").document("config")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val parsed = if (snap.exists()) {
                        runCatching {
                            val rawPrices = snap.get("planPrices") as? Map<*, *>
                            val pricesMap = buildMap {
                                AppSettingsModel.defaultPricesMap().forEach { (k, v) -> put(k, v) }
                                rawPrices?.forEach { (k, v) ->
                                    if (k is String && v is String && v.isNotBlank()) put(k, v)
                                }
                            }
                            AppSettingsModel(
                                id = snap.id,
                                ownerName = snap.getString("ownerName")?.takeIf { it.isNotBlank() } ?: "ANEES MALIK",
                                ownerTitle = snap.getString("ownerTitle")?.takeIf { it.isNotBlank() } ?: "Founder, Developer & CEO",
                                announcement = snap.getString("announcement").orEmpty(),
                                maintenanceMode = snap.getBoolean("maintenanceMode") ?: false,
                                planPrices = pricesMap,
                                cloudFunctionsBaseUrl = snap.getString("cloudFunctionsBaseUrl").orEmpty(),
                                updatePopupEnabled = snap.getBoolean("updatePopupEnabled") ?: false,
                                updatePopupMessage = snap.getString("updatePopupMessage").orEmpty(),
                                updatePopupUrl = snap.getString("updatePopupUrl").orEmpty(),
                                updatePopupUpdatedAtMs = (snap.get("updatePopupUpdatedAtMs") as? Number)?.toLong() ?: 0L,
                                updatedAt = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            )
                        }.getOrDefault(AppSettingsModel())
                    } else {
                        AppSettingsModel()
                    }
                    SyncDocResult(value = parsed, isFromCache = snap.metadata.isFromCache)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    data class SyncListResult<T>(
        val items: List<T>,
        val isFromCache: Boolean,
    )

    // --- Bonus Tasks (Admin-published, visible to all users) ---
    fun observeBonusTasks(): Flow<List<BonusTaskItem>> =
        observeBonusTasksWithMeta().map { it.items }

    fun observeBonusTasksWithMeta(): Flow<SyncListResult<BonusTaskItem>> = flow {
        val path = "bonus_tasks"
        emitAll(
            db.collection(path)
                .limit(50)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val items = snap.documents.mapNotNull { doc ->
                        runCatching {
                            val title = doc.getString("title").orEmpty()
                            val url = doc.getString("url").orEmpty()
                            val rewardKey = doc.getString("rewardKey").orEmpty()
                            val active = doc.getBoolean("active") ?: true
                            if (!active || url.isBlank() || rewardKey.isBlank()) return@runCatching null
                            BonusTaskItem(
                                id = doc.id,
                                platform = doc.getString("platform") ?: "YOUTUBE",
                                title = title,
                                url = url,
                                rewardKey = rewardKey,
                                durationDays = ((doc.get("durationDays") as? Number)?.toInt() ?: 3).coerceIn(1, 3650),
                                active = active,
                                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            )
                        }.getOrNull()
                    }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    SyncListResult(items = items, isFromCache = snap.metadata.isFromCache)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveBonusTask(task: BonusTaskItem): Result<Unit> {
        val taskId = task.id.ifBlank { "bonus_${System.currentTimeMillis()}" }
        val path = "bonus_tasks/$taskId"
        val safeTitle = task.title.trim().take(120).ifBlank { "Bonus Task" }.let { if (it.length < 2) "Bonus Task" else it }
        val safeUrl = task.url.trim().take(500)
        val safeRewardKey = task.rewardKey.trim().uppercase().take(64)
        return try {
            db.collection("bonus_tasks").document(taskId).set(
                mapOf(
                    "platform" to task.platform,
                    "title" to safeTitle,
                    "url" to safeUrl,
                    "rewardKey" to safeRewardKey,
                    "durationDays" to task.durationDays.coerceIn(1, 3650).toLong(),
                    "active" to task.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBonusTask(taskId: String): Result<Unit> {
        val path = "bonus_tasks/$taskId"
        return try {
            db.collection("bonus_tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Admin-Published Gaming Routes (visible to all users) ---
    fun observeAdminGames(): Flow<List<GameRouteItem>> = flow {
        val path = "gaming_games"
        emitAll(
            db.collection(path)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GameRouteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.title.isNotBlank() && it.probeHost.isNotBlank() }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveAdminGame(game: GameRouteItem): Result<Unit> {
        val gameId = game.id.ifBlank { "admin_game_${System.currentTimeMillis()}" }
        val path = "gaming_games/$gameId"
        return try {
            db.collection("gaming_games").document(gameId).set(
                mapOf(
                    "title" to game.title.trim().take(80),
                    "probeHost" to game.probeHost.trim().take(120),
                    "probePort" to game.probePort.coerceIn(1, 65535),
                    "tip" to game.tip.trim().take(250),
                    "source" to GameSource.ADMIN.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAdminGame(gameId: String): Result<Unit> {
        val path = "gaming_games/$gameId"
        return try {
            db.collection("gaming_games").document(gameId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Cloud Key Sync (works even without Cloud Functions deployed) ---
    suspend fun saveGeneratedKeyDirect(record: PremiumKeyRecord): Result<Unit> {
        val path = "premium_keys/${record.keyHash}"
        val safeMode = if (record.redemptionMode == KeyRedemptionMode.ONCE_PER_USER) {
            KeyRedemptionMode.ONCE_PER_USER
        } else {
            KeyRedemptionMode.SINGLE_USE
        }
        return try {
            val docRef = db.collection("premium_keys").document(record.keyHash)
            docRef.set(
                mapOf(
                    "keyHash" to record.keyHash,
                    "keyPreview" to record.keyPreview.take(64),
                    "plan" to record.plan,
                    "durationDays" to record.durationDays.coerceIn(1L, 3650L),
                    "status" to "UNUSED",
                    "redemptionMode" to safeMode,
                    "redeemedByUsers" to record.redeemedByUsers,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemKeyDirect(userId: String, rawKey: String): Result<Pair<String, Int>> {
        val normalized = LocalVaultStore.normalizeActivationKey(rawKey)
        val keyHash = LocalVaultStore.sha256Hex(normalized)
        val path = "premium_keys/$keyHash"
        return try {
            val result = db.runTransaction { tx ->
                val keyRef = db.collection("premium_keys").document(keyHash)
                val keySnap = tx.get(keyRef)
                if (!keySnap.exists()) {
                    throw IllegalArgumentException("Activation key not found on server. Ask the owner to verify cloud sync.")
                }
                val mode = keySnap.getString("redemptionMode") ?: KeyRedemptionMode.SINGLE_USE
                val redeemedByUsers = (keySnap.get("redeemedByUsers") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.distinct()
                    ?: emptyList()
                val status = keySnap.getString("status") ?: "UNUSED"

                if (mode == KeyRedemptionMode.ONCE_PER_USER) {
                    if (userId in redeemedByUsers) {
                        throw IllegalStateException("This shared key has already been used on your User ID.")
                    }
                } else if (status != "UNUSED") {
                    throw IllegalStateException("This activation key has already been redeemed.")
                }

                val plan = keySnap.getString("plan") ?: SubscriptionPlan.THREE_DAYS.code
                val days = ((keySnap.get("durationDays") as? Number)?.toInt() ?: 3).coerceIn(1, 3650)

                val userRef = db.collection("users").document(userId)
                val userSnap = tx.get(userRef)
                val nowMs = System.currentTimeMillis()
                val existingExpiry = userSnap.getTimestamp("subscriptionExpiry")?.toDate()?.time ?: 0L
                val baseMs = if (existingExpiry > nowMs) existingExpiry else nowMs
                val newExpiry = com.google.firebase.Timestamp(Date(baseMs + days.toLong() * 86_400_000L))

                if (mode == KeyRedemptionMode.ONCE_PER_USER) {
                    tx.update(
                        keyRef,
                        mapOf(
                            "redeemedByUsers" to (redeemedByUsers + userId),
                            "redeemedBy" to userId,
                            "redeemedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    tx.update(
                        keyRef,
                        mapOf(
                            "status" to "REDEEMED",
                            "redeemedByUsers" to (redeemedByUsers + userId).distinct(),
                            "redeemedBy" to userId,
                            "redeemedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                if (userSnap.exists()) {
                    tx.update(
                        userRef,
                        mapOf(
                            "authUid" to (userSnap.getString("authUid")?.takeIf { it.isNotBlank() } ?: userId),
                            "userId" to (userSnap.getString("userId")?.takeIf { it.isNotBlank() } ?: userId),
                            "accountType" to (userSnap.getString("accountType")?.takeIf { it.isNotBlank() } ?: AccountType.GUEST.code),
                            "premiumStatus" to PremiumStatus.PREMIUM.code,
                            "activePlan" to plan,
                            "subscriptionExpiry" to newExpiry,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    tx.set(
                        userRef,
                        mapOf(
                            "authUid" to userId,
                            "userId" to userId,
                            "accountType" to AccountType.GUEST.code,
                            "premiumStatus" to PremiumStatus.PREMIUM.code,
                            "activePlan" to plan,
                            "subscriptionStart" to FieldValue.serverTimestamp(),
                            "subscriptionExpiry" to newExpiry,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                plan to days
            }.await()
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Admin Firestore Streams ---
    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection(path)
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePremiumKeysForAdmin(): Flow<List<PremiumKeyRecord>> = flow {
        val path = "premium_keys"
        emitAll(
            db.collection(path)
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PremiumKeyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAuditLogsForAdmin(): Flow<List<AdminAuditLog>> = flow {
        val path = "admin_audit_logs"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun adminSaveAppSettingsDirect(settings: AppSettingsModel): Result<Unit> {
        val docPath = "app_settings/config"
        val safeOwnerName = settings.ownerName.trim().take(80).ifBlank { "ANEES MALIK" }
        val safeOwnerTitle = settings.ownerTitle.trim().take(80).ifBlank { "Founder, Developer & CEO" }
        val safeAnnouncement = settings.announcement.trim().take(400)
        val safeBaseUrl = settings.cloudFunctionsBaseUrl.trim().take(250)
        val safeUpdateMsg = settings.updatePopupMessage.trim().take(1200)
        val safeUpdateUrl = settings.updatePopupUrl.trim().take(600)
        return try {
            db.collection("app_settings").document("config").set(
                mapOf(
                    "ownerName" to safeOwnerName,
                    "ownerTitle" to safeOwnerTitle,
                    "announcement" to safeAnnouncement,
                    "maintenanceMode" to settings.maintenanceMode,
                    "planPrices" to settings.planPrices,
                    "cloudFunctionsBaseUrl" to safeBaseUrl,
                    "updatePopupEnabled" to settings.updatePopupEnabled,
                    "updatePopupMessage" to safeUpdateMsg,
                    "updatePopupUrl" to safeUpdateUrl,
                    "updatePopupUpdatedAtMs" to settings.updatePopupUpdatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserPremiumDirect(
        targetUserId: String,
        planCode: String,
        durationDays: Int?,
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val userRef = db.collection("users").document(targetUserId)
            val snap = userRef.get().await()
            val nowMs = System.currentTimeMillis()
            val payload = if (durationDays == null || durationDays <= 0) {
                mapOf(
                    "premiumStatus" to PremiumStatus.FREE.code,
                    "activePlan" to SubscriptionPlan.NONE.code,
                    "subscriptionExpiry" to com.google.firebase.Timestamp(Date(nowMs)),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                val existingExpiry = snap.getTimestamp("subscriptionExpiry")?.toDate()?.time ?: 0L
                val baseMs = if (existingExpiry > nowMs) existingExpiry else nowMs
                val newExpiry = com.google.firebase.Timestamp(Date(baseMs + durationDays.toLong() * 86_400_000L))
                mapOf(
                    "authUid" to targetUserId,
                    "userId" to targetUserId,
                    "accountType" to AccountType.GUEST.code,
                    "premiumStatus" to PremiumStatus.PREMIUM.code,
                    "activePlan" to planCode,
                    "subscriptionExpiry" to newExpiry,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            if (snap.exists()) {
                userRef.update(payload).await()
            } else {
                userRef.set(
                    payload + mapOf(
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(error: Throwable, operationType: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
