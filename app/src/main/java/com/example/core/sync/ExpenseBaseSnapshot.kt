package com.example.core.sync

import com.example.core.database.ExpenseEntity
import org.json.JSONObject

/**
 * The last known server state of an expense, captured the moment the user starts
 * editing it locally.
 *
 * A field-level (three-way) merge needs three inputs: the local edit, the incoming
 * remote document, and the common ancestor both of them derive from. Without the
 * ancestor there is no way to tell "the user changed this field" from "another
 * device changed this field", so every difference had to be reported as a conflict.
 * This snapshot supplies that missing ancestor.
 */
data class ExpenseBaseSnapshot(
    val itemName: String,
    val itemKey: String,
    val beneficiary: String,
    val amountMinor: Long,
    val categoryGroup: String,
    val notes: String,
    val spentAt: Long,
    val deletedAt: Long?
) {
    fun sameAs(other: ExpenseBaseSnapshot?): Boolean = this == other

    fun toJson(): String = JSONObject().apply {
        put("itemName", itemName)
        put("itemKey", itemKey)
        put("beneficiary", beneficiary)
        put("amountMinor", amountMinor)
        put("categoryGroup", categoryGroup)
        put("notes", notes)
        put("spentAt", spentAt)
        put("deletedAt", deletedAt ?: JSONObject.NULL)
    }.toString()

    companion object {
        fun of(entity: ExpenseEntity): ExpenseBaseSnapshot = ExpenseBaseSnapshot(
            itemName = entity.itemName,
            itemKey = entity.itemKey,
            beneficiary = entity.beneficiary,
            amountMinor = entity.amountMinor,
            categoryGroup = entity.categoryGroup,
            notes = entity.notes,
            spentAt = entity.spentAt,
            deletedAt = entity.deletedAt
        )

        /**
         * Rebuilds the ancestor from the remote side of a stored conflict payload.
         * Used when the user keeps their local edit: the remote document becomes
         * the new common ancestor, so the next round merges against it instead of
         * re-reporting the same record.
         */
        fun fromConflictPayload(obj: JSONObject): ExpenseBaseSnapshot {
            val name = obj.optString("itemName")
            return ExpenseBaseSnapshot(
                itemName = name,
                itemKey = com.example.core.common.ArabicTextUtils.normalizeArabic(name),
                beneficiary = obj.optString("beneficiary"),
                amountMinor = obj.optLong("amountMinor"),
                categoryGroup = obj.optString("categoryGroup"),
                notes = obj.optString("notes"),
                spentAt = obj.optLong("spentAtMillis"),
                deletedAt = if (obj.isNull("deletedAtMillis")) null else obj.optLong("deletedAtMillis")
            )
        }

        /** Returns null when the stored value is missing or unreadable. */
        fun fromJson(raw: String?): ExpenseBaseSnapshot? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                ExpenseBaseSnapshot(
                    itemName = obj.optString("itemName"),
                    itemKey = obj.optString("itemKey"),
                    beneficiary = obj.optString("beneficiary"),
                    amountMinor = obj.optLong("amountMinor"),
                    categoryGroup = obj.optString("categoryGroup"),
                    notes = obj.optString("notes"),
                    spentAt = obj.optLong("spentAt"),
                    deletedAt = if (obj.isNull("deletedAt")) null else obj.optLong("deletedAt")
                )
            }.getOrNull()
        }
    }
}
