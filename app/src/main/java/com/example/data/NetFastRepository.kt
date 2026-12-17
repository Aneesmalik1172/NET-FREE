package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountType
import com.example.model.AdminAuditLog
import com.example.model.AppSettingsModel
import com.example.model.PremiumKeyRecord
import com.example.model.PremiumStatus
import com.example.model.SubscriptionHistoryItem
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Single source of truth for Firestore operations.
 * Always initialized with R.string.firestore_database_id (never parameterless getInstance()).
 */
class NetFastRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(guestUserId: String, recoveryEmail: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("authUid", uid)
                    put("userId", guestUserId)
                    put("accountType", if (!recoveryEmail.isNullOrBlank()) AccountType.GOOGLE_LINKED.code else AccountType.GUEST.code)
                    put("premiumStatus", PremiumStatus.FREE.code)
                    put("activePlan", SubscriptionPlan.NONE.code)
                    recoveryEmail?.takeIf { it.isNotBlank() }?.let { put("recoveryEmail", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else if (!recoveryEmail.isNullOrBlank() && snap.getString("recoveryEmail") != recoveryEmail) {
                docRef.update(
                    mapOf(
                        "accountType" to AccountType.GOOGLE_LINKED.code,
                        "recoveryEmail" to recoveryEmail,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(authUid: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == authUid) { "UID mismatch on observeUserProfile" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSubscriptionHistory(authUid: String): Flow<List<SubscriptionHistoryItem>> = flow {
        val uid = requireUserId()
        check(uid == authUid) { "UID mismatch on observeSubscriptionHistory" }
        val path = "users/$uid/history"
        emitAll(
            db.collection("users").document(uid).collection("history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionHistoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAppSettings(): Flow<AppSettingsModel> = flow {
        val uid = requireUserId()
        val path = "app_settings/config"
        emitAll(
            db.collection("app_settings").document("config")
                .snapshots()
                .map { snap ->
                    snap.toObject(AppSettingsModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppSettingsModel()
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    // --- Admin Firestore Streams (only collected when verified owner admin) ---
    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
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
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePremiumKeysForAdmin(): Flow<List<PremiumKeyRecord>> = flow {
        val uid = requireUserId()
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
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAuditLogsForAdmin(): Flow<List<AdminAuditLog>> = flow {
        val uid = requireUserId()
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
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun adminSaveAppSettingsDirect(settings: AppSettingsModel): Result<Unit> {
        val docPath = "app_settings/config"
        return try {
            requireUserId()
            db.collection("app_settings").document("config").set(
                mapOf(
                    "ownerName" to settings.ownerName,
                    "ownerTitle" to settings.ownerTitle,
                    "announcement" to settings.announcement,
                    "maintenanceMode" to settings.maintenanceMode,
                    "planPrices" to settings.planPrices,
                    "cloudFunctionsBaseUrl" to settings.cloudFunctionsBaseUrl,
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

    private fun handleFlowError(error: Throwable, operationType: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
