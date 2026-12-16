package com.example.core.network

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.core.common.UuidGenerator
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.security.SecureRandom

data class FirestorePage<T>(
    val items: List<T>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

class FirestoreRemoteDataSource private constructor(
    private val appContext: Context?,
    private val overrideDb: FirebaseFirestore?,
    private val overrideAuth: FirebaseAuth?
) {
    constructor(context: Context) : this(context.applicationContext, null, null)

    constructor(db: FirebaseFirestore, auth: FirebaseAuth) : this(null, db, auth)

    val isAvailable: Boolean
        get() = overrideDb != null || (appContext != null && FirebaseApp.getApps(appContext).isNotEmpty())

    val db: FirebaseFirestore
        get() = overrideDb ?: run {
            val ctx = appContext ?: throw IllegalStateException("تهيئة السحابة غير متوفرة")
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                throw IllegalStateException("خدمة السحابة غير مهيأة حالياً")
            }
            FirebaseFirestore.getInstance(ctx.getString(R.string.firestore_database_id))
        }

    private val authOrNull: FirebaseAuth?
        get() = overrideAuth ?: if (appContext != null && FirebaseApp.getApps(appContext).isNotEmpty()) {
            runCatching { Firebase.auth }.getOrNull()
        } else {
            null
        }

    fun currentUserId(): String? = authOrNull?.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun requireUserId(): String =
        currentUserId() ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً")

    suspend fun loadOrCreateUserProfile(): Result<UserProfileDoc> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("غير مسجل"))
        val path = "users/$uid"
        return try {
            val snap = db.collection("users").document(uid).get().await()
            if (snap.exists()) {
                val doc = snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfileDoc(id = uid, userId = uid, displayName = authOrNull?.currentUser?.displayName ?: "مستخدم")
                Result.success(doc)
            } else {
                val displayName = (authOrNull?.currentUser?.displayName ?: authOrNull?.currentUser?.email?.substringBefore("@") ?: "مستخدم").take(80)
                val email = (authOrNull?.currentUser?.email ?: "").take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("users").document(uid).set(payload).await()
                Result.success(UserProfileDoc(id = uid, userId = uid, displayName = displayName, email = email))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createFamily(familyName: String, displayName: String): Result<FamilyDoc> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val fid = UuidGenerator.nextId("FAM")
        val now = System.currentTimeMillis()
        val path = "families/$fid"
        return try {
            val batch = db.batch()
            val famRef = db.collection("families").document(fid)
            val memberRef = famRef.collection("members").document(uid)
            val settingsRef = famRef.collection("settings").document("main")
            val userRef = db.collection("users").document(uid)

            val cleanFamily = familyName.trim().ifBlank { "عائلتي" }.take(80)
            val cleanName = displayName.trim().ifBlank { "مدير النظام" }.take(80)

            batch.set(
                famRef,
                mapOf(
                    "name" to cleanFamily,
                    "ownerUid" to uid,
                    "defaultCurrency" to "YER",
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "familyId" to fid,
                    "ownerUid" to uid,
                    "readableByUids" to listOf(uid),
                    "uid" to uid,
                    "displayName" to cleanName,
                    "email" to (authOrNull?.currentUser?.email ?: "").take(120),
                    "role" to "OWNER",
                    "status" to "ACTIVE",
                    "joinedAtMillis" to now,
                    "lastSeenAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                settingsRef,
                mapOf(
                    "familyId" to fid,
                    "ownerUid" to uid,
                    "readableByUids" to listOf(uid),
                    "blockViewers" to false,
                    "hiddenItems" to emptyList<String>(),
                    "monthlyBudgetMinor" to 0L,
                    "tickerText" to "",
                    "reminderTime" to "22:00",
                    "securityStatementEnabled" to true,
                    "defaultCurrency" to "YER",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val userExists = runCatching {
                withTimeout(10_000L) { userRef.get().await().exists() }
            }.getOrDefault(false)
            if (userExists) {
                batch.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "familyId" to fid,
                        "role" to "OWNER",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "email" to (authOrNull?.currentUser?.email ?: "").take(120),
                        "familyId" to fid,
                        "role" to "OWNER",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            withTimeout(15_000L) { batch.commit().await() }
            Result.success(FamilyDoc(id = fid, name = cleanFamily, ownerUid = uid, defaultCurrency = "YER", memberUids = listOf(uid)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createInvite(familyId: String, familyName: String, role: String, maxUses: Int = 10): Result<InviteDoc> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeRole = if (role == "EDITOR") "EDITOR" else "VIEWER"
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val secureRandom = SecureRandom()
        val code = (1..8).map { chars[secureRandom.nextInt(chars.length)] }.joinToString("")
        val expiresAt = System.currentTimeMillis() + 7L * 86_400_000L
        val path = "family_invites/$code"
        return try {
            withTimeout(15_000L) {
                db.collection("family_invites").document(code).set(
                    mapOf(
                        "familyId" to familyId,
                        "familyName" to familyName.take(80),
                        "ownerUid" to uid,
                        "role" to safeRole,
                        "maxUses" to maxUses.toLong(),
                        "usedCount" to 0L,
                        "revoked" to false,
                        "expiresAtMillis" to expiresAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(
                InviteDoc(
                    id = code,
                    familyId = familyId,
                    familyName = familyName,
                    ownerUid = uid,
                    role = safeRole,
                    maxUses = maxUses.toLong(),
                    usedCount = 0L,
                    revoked = false,
                    expiresAtMillis = expiresAt
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinByInviteCode(codeRaw: String, visitorName: String): Result<MemberDoc> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val code = codeRaw.trim().uppercase()
        val invitePath = "family_invites/$code"
        val cleanVisitor = visitorName.trim().ifBlank { "مشاهد" }.take(80)
        val email = (authOrNull?.currentUser?.email ?: "").take(120)

        return try {
            val inviteRef = db.collection("family_invites").document(code)
            val userRef = db.collection("users").document(uid)

            val memberDoc = withTimeout(15_000L) {
                db.runTransaction { tx ->
                    // Execute all transaction reads before any writes.
                    val inviteSnap = tx.get(inviteRef)
                    val invite = inviteSnap.toObject(InviteDoc::class.java)
                        ?: throw IllegalArgumentException("رمز الدعوة غير موجود")
                    if (invite.revoked) throw IllegalStateException("تم إلغاء هذه الدعوة")
                    if (invite.usedCount >= invite.maxUses) throw IllegalStateException("تجاوزت الدعوة الحد الأقصى للاستخدام")
                    if (invite.expiresAtMillis < System.currentTimeMillis()) throw IllegalStateException("انتهت صلاحية رمز الدعوة")

                    val userSnap = tx.get(userRef)
                    val fid = invite.familyId
                    val now = System.currentTimeMillis()
                    val familyRef = db.collection("families").document(fid)
                    val memberRef = familyRef.collection("members").document(uid)

                    tx.set(
                        memberRef,
                        mapOf(
                            "familyId" to fid,
                            "ownerUid" to invite.ownerUid,
                            "readableByUids" to listOf(invite.ownerUid, uid).distinct(),
                            "uid" to uid,
                            "displayName" to cleanVisitor,
                            "email" to email,
                            "role" to invite.role,
                            "status" to "ACTIVE",
                            "inviteCode" to code,
                            "joinedAtMillis" to now,
                            "lastSeenAtMillis" to now,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        familyRef,
                        mapOf(
                            "memberUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        inviteRef,
                        mapOf(
                            "usedCount" to (invite.usedCount + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (userSnap.exists()) {
                        tx.update(
                            userRef,
                            mapOf(
                                "displayName" to cleanVisitor,
                                "familyId" to fid,
                                "role" to invite.role,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            userRef,
                            mapOf(
                                "userId" to uid,
                                "displayName" to cleanVisitor,
                                "email" to email,
                                "familyId" to fid,
                                "role" to invite.role,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    MemberDoc(
                        id = uid,
                        familyId = fid,
                        ownerUid = invite.ownerUid,
                        uid = uid,
                        displayName = cleanVisitor,
                        role = invite.role,
                        status = "ACTIVE",
                        inviteCode = code,
                        joinedAtMillis = now,
                        lastSeenAtMillis = now
                    )
                }.await()
            }

            // Record visitor activity after membership transaction commits cleanly.
            recordActivity(memberDoc.familyId, memberDoc.ownerUid, cleanVisitor, memberDoc.role)

            Result.success(memberDoc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, invitePath)
            Result.failure(e)
        }
    }

    suspend fun getFamily(familyId: String, forceServer: Boolean = false): Result<FamilyDoc?> {
        if (currentUserId() == null || familyId.isBlank()) return Result.success(null)
        return try {
            val docRef = db.collection("families").document(familyId)
            val snap = withTimeout(15_000L) {
                if (forceServer) {
                    try {
                        docRef.get(Source.SERVER).await()
                    } catch (_: Exception) {
                        docRef.get().await()
                    }
                } else {
                    docRef.get().await()
                }
            }
            Result.success(snap.toObject(FamilyDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "families/$familyId")
            Result.failure(e)
        }
    }

    suspend fun getMember(familyId: String, uid: String): Result<MemberDoc?> {
        if (currentUserId() == null || familyId.isBlank()) return Result.success(null)
        return try {
            val snap = db.collection("families").document(familyId).collection("members").document(uid).get().await()
            Result.success(snap.toObject(MemberDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "families/$familyId/members/$uid")
            Result.failure(e)
        }
    }

    suspend fun recordActivity(familyId: String, ownerUid: String, displayName: String, role: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        val actId = UuidGenerator.nextId("ACT")
        val path = "families/$familyId/activity/$actId"
        return try {
            db.document(path).set(
                mapOf(
                    "familyId" to familyId,
                    "ownerUid" to ownerUid,
                    "readableByUids" to listOf(ownerUid, uid).distinct(),
                    "uid" to uid,
                    "displayName" to displayName.take(80),
                    "role" to role,
                    "atMillis" to System.currentTimeMillis(),
                    "deviceLabel" to "${Build.MANUFACTURER} ${Build.MODEL}".take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun buildExpensesListQuery(
        familyId: String,
        uid: String,
        isOwner: Boolean,
        limitCount: Long = 100L
    ): Query {
        val base = db.collection("families").document(familyId).collection("expenses")
            .whereArrayContains("readableByUids", uid)
        val filtered = if (isOwner) base else base.whereEqualTo("hidden", false)
        return filtered
            .orderBy("spentAtMillis", Query.Direction.DESCENDING)
            .limit(limitCount.coerceIn(1L, 500L))
    }

    fun observeExpenses(
        familyId: String,
        isOwner: Boolean = true,
        limitCount: Long = 100L
    ): Flow<List<ExpenseDoc>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/expenses"
        val query = buildExpensesListQuery(familyId, uid, isOwner, limitCount)
        emitAll(
            query
                .snapshots()
                .map { it.toObjects(ExpenseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (authOrNull?.currentUser?.uid == uid) {
                        FirestoreErrorHandler.handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchExpensesPage(
        familyId: String,
        isOwner: Boolean = true,
        pageSize: Int = 50,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<ExpenseDoc>> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "families/$familyId/expenses"
        return try {
            val safeSize = pageSize.coerceIn(1, 200)
            var query = buildExpensesListQuery(familyId, uid, isOwner, safeSize.toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = withTimeout(15_000L) { query.get().await() }
            val items = snap.toObjects(ExpenseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(
                FirestorePage(
                    items = items,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.size() >= safeSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeNotes(familyId: String, limitCount: Long = 100L): Flow<List<NoteDoc>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/notes"
        emitAll(
            db.collection("families").document(familyId).collection("notes")
                .whereArrayContains("readableByUids", uid)
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .limit(limitCount.coerceIn(1L, 500L))
                .snapshots()
                .map { it.toObjects(NoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (authOrNull?.currentUser?.uid == uid) {
                        FirestoreErrorHandler.handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchNotesPage(
        familyId: String,
        pageSize: Int = 50,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<NoteDoc>> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "families/$familyId/notes"
        return try {
            val safeSize = pageSize.coerceIn(1, 200)
            var query = db.collection("families").document(familyId).collection("notes")
                .whereArrayContains("readableByUids", uid)
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .limit(safeSize.toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = withTimeout(15_000L) { query.get().await() }
            val items = snap.toObjects(NoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(
                FirestorePage(
                    items = items,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.size() >= safeSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeSettings(familyId: String): Flow<FamilySettingsDoc?> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/settings/main"
        emitAll(
            db.collection("families").document(familyId).collection("settings").document("main")
                .snapshots()
                .map { snap -> snap.toObject(FamilySettingsDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (authOrNull?.currentUser?.uid == uid) {
                        FirestoreErrorHandler.handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMember(familyId: String, uid: String): Flow<MemberDoc?> = flow {
        val currentUid = requireUserId()
        val path = "families/$familyId/members/$uid"
        emitAll(
            db.collection("families").document(familyId).collection("members").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(MemberDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (authOrNull?.currentUser?.uid == currentUid) {
                        FirestoreErrorHandler.handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeActivity(familyId: String, limitCount: Long = 25L): Flow<List<ActivityDoc>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/activity"
        emitAll(
            db.collection("families").document(familyId).collection("activity")
                .whereArrayContains("readableByUids", uid)
                .orderBy("atMillis", Query.Direction.DESCENDING)
                .limit(limitCount.coerceIn(1L, 100L))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ActivityDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (authOrNull?.currentUser?.uid == uid) {
                        FirestoreErrorHandler.handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMembers(familyId: String, limitCount: Long = 50L): Flow<List<MemberDoc>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/members"
        emitAll(
            db.collection("families").document(familyId).collection("members")
                .whereArrayContains("readableByUids", uid)
                .limit(limitCount.coerceIn(1L, 100L))
                .snapshots()
                .map { it.toObjects(MemberDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (authOrNull?.currentUser?.uid == uid) {
                        FirestoreErrorHandler.handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeInvites(limitCount: Long = 50L): Flow<List<InviteDoc>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("family_invites")
                .whereEqualTo("ownerUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount.coerceIn(1L, 100L))
                .snapshots()
                .map { it.toObjects(InviteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (authOrNull?.currentUser?.uid == uid) {
                        FirestoreErrorHandler.handleFirestoreError(fe ?: error, OperationType.LIST, "family_invites")
                    }
                    throw error
                }
        )
    }

    suspend fun revokeInvite(code: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("family_invites").document(code).update(
                mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "family_invites/$code")
            Result.failure(e)
        }
    }

    suspend fun updateMemberStatusAndRole(familyId: String, memberUid: String, role: String, status: String): Result<Unit> {
        val path = "families/$familyId/members/$memberUid"
        return try {
            val uid = requireUserId()
            val familyRef = db.collection("families").document(familyId)
            val memberRef = familyRef.collection("members").document(memberUid)
            val batch = db.batch()
            batch.update(
                memberRef,
                mapOf(
                    "role" to role,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // Keep authoritative family roster in sync when blocking or restoring a non-owner member.
            if (memberUid != uid) {
                val rosterOp = if (status == "BLOCKED") {
                    FieldValue.arrayRemove(memberUid)
                } else {
                    FieldValue.arrayUnion(memberUid)
                }
                batch.update(
                    familyRef,
                    mapOf(
                        "memberUids" to rosterOp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            withTimeout(15_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFamilySettings(
        familyId: String,
        ownerUid: String,
        readableByUids: List<String>,
        blockViewers: Boolean,
        hiddenItems: List<String>,
        monthlyBudgetMinor: Long,
        tickerText: String,
        reminderTime: String,
        securityStatementEnabled: Boolean,
        defaultCurrency: String
    ): Result<Unit> {
        val path = "families/$familyId/settings/main"
        return try {
            requireUserId()
            val updateFields = mapOf(
                "familyId" to familyId,
                "ownerUid" to ownerUid,
                "readableByUids" to readableByUids.ifEmpty { listOf(ownerUid) },
                "blockViewers" to blockViewers,
                "hiddenItems" to hiddenItems.take(200),
                "monthlyBudgetMinor" to monthlyBudgetMinor,
                "tickerText" to tickerText.take(1000),
                "reminderTime" to reminderTime.take(10),
                "securityStatementEnabled" to securityStatementEnabled,
                "defaultCurrency" to defaultCurrency.take(10),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.document(path)
            try {
                withTimeout(15_000L) { docRef.update(updateFields).await() }
            } catch (fe: FirebaseFirestoreException) {
                if (fe.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    withTimeout(15_000L) {
                        docRef.set(updateFields + ("createdAt" to FieldValue.serverTimestamp())).await()
                    }
                } else {
                    throw fe
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitFeedback(
        familyId: String,
        ownerUid: String,
        rating: Int,
        comment: String,
        feedbackId: String = UuidGenerator.nextId("FB")
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "families/$familyId/feedback/$feedbackId"
        return try {
            db.document(path).set(
                mapOf(
                    "familyId" to familyId,
                    "ownerUid" to ownerUid,
                    "readableByUids" to listOf(ownerUid, uid).distinct(),
                    "uid" to uid,
                    "rating" to rating.coerceIn(1, 5),
                    "comment" to comment.take(1000),
                    "atMillis" to System.currentTimeMillis(),
                    "appVersion" to BuildConfig.VERSION_NAME,
                    "androidVersion" to Build.VERSION.RELEASE.orEmpty().take(30),
                    "locale" to "ar",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
