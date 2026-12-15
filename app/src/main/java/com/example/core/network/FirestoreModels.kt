package com.example.core.network

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val familyId: String = "",
    val role: String = "OWNER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilyDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val defaultCurrency: String = "YER",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InviteDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val familyName: String = "",
    val ownerUid: String = "",
    val role: String = "VIEWER",
    val maxUses: Long = 10L,
    val usedCount: Long = 0L,
    val revoked: Boolean = false,
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "VIEWER",
    val status: String = "ACTIVE",
    val inviteCode: String = "",
    val joinedAtMillis: Long = 0L,
    val lastSeenAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilySettingsDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val blockViewers: Boolean = false,
    val hiddenItems: List<String> = emptyList(),
    val monthlyBudgetMinor: Long = 0L,
    val tickerText: String = "",
    val reminderTime: String = "22:00",
    val securityStatementEnabled: Boolean = true,
    val defaultCurrency: String = "YER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val itemName: String = "",
    val itemKey: String = "",
    val beneficiary: String = "غير محدد",
    val amountMinor: Long = 0L,
    val currency: String = "YER",
    val fxRate: Double? = null,
    val categoryGroup: String = "",
    val notes: String = "",
    val spentAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val createdBy: String = "",
    val createdByName: String = "",
    val updatedBy: String = "",
    val version: Long = 1L,
    val deletedAtMillis: Long? = null,
    val hidden: Boolean = false,
    val editedManually: Boolean = false,
    val contentSig: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReceivableDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val person: String = "",
    val totalMinor: Long = 0L,
    val type: String = "RECEIVABLE",
    val dateMillis: Long = 0L,
    val dueDateMillis: Long? = null,
    val note: String = "",
    val paid: Boolean = false,
    val createdBy: String = "",
    val createdByName: String = "",
    val version: Long = 1L,
    val deletedAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val receivableId: String = "",
    val amountMinor: Long = 0L,
    val paidAtMillis: Long = 0L,
    val note: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoteDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val text: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: String = "VIEWER",
    val type: String = "GENERAL",
    val relatedExpenseId: String? = null,
    val relatedItemKey: String? = null,
    val status: String = "PENDING",
    val adminReply: String? = null,
    val repliedByName: String? = null,
    val repliedAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val deletedAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ItemBudgetDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val itemKey: String = "",
    val displayName: String = "",
    val monthlyBudgetMinor: Long = 0L,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val uid: String = "",
    val displayName: String = "",
    val role: String = "VIEWER",
    val atMillis: Long = 0L,
    val deviceLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val entityType: String = "",
    val entityId: String = "",
    val action: String = "UPDATE",
    val actorUid: String = "",
    val actorName: String = "",
    val atMillis: Long = 0L,
    val diffJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeedbackDoc(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val readableByUids: List<String> = emptyList(),
    val uid: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val atMillis: Long = 0L,
    val appVersion: String = "",
    val androidVersion: String = "",
    val locale: String = "ar",
    @ServerTimestamp val createdAt: Timestamp? = null
)
