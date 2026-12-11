package com.example.domain

import com.example.core.common.ArabicTextUtils
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBudgetEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteStatus
import com.example.core.database.NoteType
import com.example.core.database.PaymentEntity
import com.example.core.database.ReceivableEntity
import com.example.core.database.ReceivableType
import com.example.core.database.RecurrenceFreq
import com.example.core.database.RecurringTemplateEntity
import com.example.core.database.SyncState
import java.util.Calendar
import java.util.TimeZone

data class DemoDatasetBundle(
    val expenses: List<ExpenseEntity>,
    val budgets: List<ItemBudgetEntity>,
    val receivables: List<ReceivableEntity>,
    val payments: List<PaymentEntity>,
    val notes: List<NoteEntity>,
    val recurringTemplates: List<RecurringTemplateEntity>,
    val suggestedMonthlyBudgetMinor: Long
)

object DemoDataGenerator {

    const val DEMO_ID_PREFIX = "DEMO_"
    const val SUGGESTED_MONTHLY_BUDGET_MINOR: Long = 300_000L * 100L

    private data class MonthlyItemBlueprint(
        val dayOfMonth: Int,
        val hourOfDay: Int,
        val minute: Int,
        val itemName: String,
        val beneficiary: String,
        val baseMajor: Long,
        val notes: String
    )

    fun generateFullYear(
        nowMillis: Long = System.currentTimeMillis(),
        actorUid: String = "local_owner",
        actorName: String = "مدير النظام",
        hiddenItems: Set<String> = emptySet(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): DemoDatasetBundle {
        val safeUid = actorUid.ifBlank { "local_owner" }.take(128)
        val safeActor = actorName.ifBlank { "مدير النظام" }.take(80)

        val rawExpenses = mutableListOf<ExpenseEntity>()
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val currentMonthStartMillis = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayDay = nowCal.get(Calendar.DAY_OF_MONTH)

        for (monthsAgo in 11 downTo 0) {
            val monthCal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -monthsAgo)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val maxDayInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val calMonthOneBased = monthCal.get(Calendar.MONTH) + 1 // 1..12
            val summerFactor = if (calMonthOneBased in 6..9) 1L else 0L
            val winterFactor = if (calMonthOneBased in 11..12 || calMonthOneBased in 1..2) 1L else 0L
            val wave = ((11 - monthsAgo) % 4).toLong() // 0..3 deterministic variation

            val monthPlan = buildList {
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 1,
                        hourOfDay = 10,
                        minute = 15,
                        itemName = "إيجار المنزل",
                        beneficiary = "المنزل",
                        baseMajor = 70_000L,
                        notes = "إيجار الشقة الشهري"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 3,
                        hourOfDay = 17,
                        minute = 30,
                        itemName = "مواد غذائية وتموين",
                        beneficiary = "المطبخ",
                        baseMajor = 28_000L + wave * 2_000L,
                        notes = "رز، سكر، دقيق، زيت وبهارات الشهر"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 5,
                        hourOfDay = 11,
                        minute = 45,
                        itemName = "فاتورة الكهرباء",
                        beneficiary = "المنزل",
                        baseMajor = 16_500L + summerFactor * 5_500L + wave * 500L,
                        notes = "سداد قراءة عداد الكهرباء الشهري"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 7,
                        hourOfDay = 13,
                        minute = 10,
                        itemName = "فاتورة المياه",
                        beneficiary = "المنزل",
                        baseMajor = 4_500L + summerFactor * 1_000L + (wave % 2) * 500L,
                        notes = "اشتراك شبكة المياه"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 9,
                        hourOfDay = 16,
                        minute = 20,
                        itemName = "اسطوانة غاز منزلي",
                        beneficiary = "المطبخ",
                        baseMajor = 7_500L,
                        notes = "تبديل أسطوانة غاز الطبخ"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 10,
                        hourOfDay = 19,
                        minute = 5,
                        itemName = "إنترنت واتصالات",
                        beneficiary = "العائلة",
                        baseMajor = 9_000L + (wave % 2) * 1_000L,
                        notes = "باقة الإنترنت المنزلية وشحن الخطوط"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 12,
                        hourOfDay = 15,
                        minute = 40,
                        itemName = "لحوم ودواجن",
                        beneficiary = "المطبخ",
                        baseMajor = 13_000L + wave * 1_000L,
                        notes = "لحم طازج ودواجن للأسبوعين"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 15,
                        hourOfDay = 18,
                        minute = 25,
                        itemName = "خضار وفواكه",
                        beneficiary = "المطبخ",
                        baseMajor = 5_200L + wave * 600L,
                        notes = "طماطم، بطاطس، بصل وفواكه موسمية"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 18,
                        hourOfDay = 9,
                        minute = 30,
                        itemName = "بترول ومواصلات",
                        beneficiary = "السيارة",
                        baseMajor = 12_000L + wave * 1_200L,
                        notes = "تعبئة وقود وتنقلات العائلة"
                    )
                )
                add(
                    MonthlyItemBlueprint(
                        dayOfMonth = 21,
                        hourOfDay = 20,
                        minute = 0,
                        itemName = "خبز وألبان",
                        beneficiary = "المطبخ",
                        baseMajor = 3_400L + wave * 300L,
                        notes = ""
                    )
                )
                // Seasonal / rotating family expenses
                when (monthsAgo % 3) {
                    0 -> add(
                        MonthlyItemBlueprint(
                            dayOfMonth = 23,
                            hourOfDay = 14,
                            minute = 15,
                            itemName = "صحة وأدوية",
                            beneficiary = "الوالدة",
                            baseMajor = 9_500L + winterFactor * 2_500L,
                            notes = "مراجعة طبية وأدوية موسمية"
                        )
                    )
                    1 -> add(
                        MonthlyItemBlueprint(
                            dayOfMonth = 24,
                            hourOfDay = 17,
                            minute = 0,
                            itemName = "مستلزمات مدرسية",
                            beneficiary = "الأولاد",
                            baseMajor = 14_000L + wave * 1_500L,
                            notes = "دفاتر، قرطاسية ومصاريف دراسية"
                        )
                    )
                    else -> add(
                        MonthlyItemBlueprint(
                            dayOfMonth = 25,
                            hourOfDay = 16,
                            minute = 45,
                            itemName = "صيانة منزلية",
                            beneficiary = "المنزل",
                            baseMajor = 11_000L + wave * 1_500L,
                            notes = "مستلزمات سباكة وكهرباء خفيفة"
                        )
                    )
                }
                if (monthsAgo % 2 == 0) {
                    add(
                        MonthlyItemBlueprint(
                            dayOfMonth = 26,
                            hourOfDay = 20,
                            minute = 30,
                            itemName = "قهوة وشاي وضيافة",
                            beneficiary = "الضيوف",
                            baseMajor = 4_200L + wave * 400L,
                            notes = "بن، شاي وتمر للضيافة"
                        )
                    )
                } else {
                    add(
                        MonthlyItemBlueprint(
                            dayOfMonth = 27,
                            hourOfDay = 19,
                            minute = 15,
                            itemName = "ملابس ومناسبات",
                            beneficiary = "الأولاد",
                            baseMajor = 18_500L + wave * 2_000L,
                            notes = "ملابس موسمية وأحذية"
                        )
                    )
                }
            }

            monthPlan.forEachIndexed { idx, bp ->
                val spentAt = if (monthsAgo == 0) {
                    resolveCurrentMonthTimestamp(
                        index = idx,
                        totalItems = monthPlan.size,
                        targetDay = bp.dayOfMonth,
                        hourOfDay = bp.hourOfDay,
                        minute = bp.minute,
                        todayDay = todayDay,
                        monthStartMillis = currentMonthStartMillis,
                        nowMillis = nowMillis,
                        timeZone = timeZone
                    )
                } else {
                    val safeDay = bp.dayOfMonth.coerceIn(1, maxDayInMonth)
                    Calendar.getInstance(timeZone).apply {
                        timeInMillis = monthCal.timeInMillis
                        set(Calendar.DAY_OF_MONTH, safeDay)
                        set(Calendar.HOUR_OF_DAY, bp.hourOfDay)
                        set(Calendar.MINUTE, bp.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }

                val cleanItem = ArabicTextUtils.sanitizeText(bp.itemName, 120)
                val itemKey = ArabicTextUtils.normalizeArabic(cleanItem)
                val cleanBen = ArabicTextUtils.sanitizeText(bp.beneficiary, 120)
                val cleanNotes = ArabicTextUtils.sanitizeText(bp.notes, 2000)
                val amountMinor = bp.baseMajor * 100L
                val id = "${DEMO_ID_PREFIX}EXP_M${"%02d".format(monthsAgo)}_${"%02d".format(idx + 1)}"

                rawExpenses += ExpenseEntity(
                    id = id,
                    itemName = cleanItem,
                    itemKey = itemKey,
                    beneficiary = cleanBen,
                    amountMinor = amountMinor,
                    currency = "YER",
                    fxRate = null,
                    notes = cleanNotes,
                    dateText = DateTimeUtils.formatOfficialArabicDate(spentAt, timeZone = timeZone),
                    amountText = MoneyUtils.formatNumber(amountMinor),
                    spentAt = spentAt,
                    createdAt = spentAt,
                    createdBy = safeUid,
                    createdByName = safeActor,
                    updatedAt = spentAt,
                    updatedBy = safeUid,
                    version = 1L,
                    baseVersion = 1L,
                    hidden = itemKey in hiddenItems,
                    editedManually = false,
                    contentSig = ArabicTextUtils.computeContentSig(itemKey, cleanBen, amountMinor, spentAt),
                    syncState = SyncState.PENDING
                )
            }
        }

        val trackedExpenses = ConsumptionTracker.calculateAllItemsConsumption(rawExpenses)

        val budgets = listOf(
            "إيجار المنزل" to 75_000L,
            "مواد غذائية وتموين" to 40_000L,
            "فاتورة الكهرباء" to 22_000L,
            "بترول ومواصلات" to 18_000L,
            "لحوم ودواجن" to 18_000L,
            "اسطوانة غاز منزلي" to 15_000L,
            "إنترنت واتصالات" to 12_000L,
            "خضار وفواكه" to 9_000L,
            "صحة وأدوية" to 15_000L,
            "خبز وألبان" to 6_000L,
            "فاتورة المياه" to 6_500L
        ).map { (name, major) ->
            ItemBudgetEntity(
                itemKey = ArabicTextUtils.normalizeArabic(name),
                displayName = name,
                monthlyBudgetMinor = major * 100L,
                updatedAt = nowMillis,
                updatedBy = safeUid
            )
        }

        val dayMs = 86_400_000L
        val rec1Date = (nowMillis - 120L * dayMs).coerceAtLeast(1L)
        val rec2Date = (nowMillis - 25L * dayMs).coerceAtLeast(1L)
        val rec3Date = (nowMillis - 90L * dayMs).coerceAtLeast(1L)
        val rec4Date = (nowMillis - 14L * dayMs).coerceAtLeast(1L)

        val receivables = listOf(
            ReceivableEntity(
                id = "${DEMO_ID_PREFIX}REC_01",
                person = "سالم محمد (سلفة)",
                totalMinor = 50_000L * 100L,
                type = ReceivableType.RECEIVABLE,
                dateMillis = rec1Date,
                dueDateMillis = nowMillis + 30L * dayMs,
                note = "سلفة مؤقتة للسفر وسيتم ردها على دفعات",
                paid = false,
                createdBy = safeUid,
                createdByName = safeActor,
                createdAt = rec1Date,
                updatedAt = nowMillis - 15L * dayMs,
                version = 1L,
                syncState = SyncState.PENDING
            ),
            ReceivableEntity(
                id = "${DEMO_ID_PREFIX}REC_02",
                person = "بقالة الخير",
                totalMinor = 25_000L * 100L,
                type = ReceivableType.DEBT,
                dateMillis = rec2Date,
                dueDateMillis = nowMillis + 10L * dayMs,
                note = "حساب مقاضي البقالة الشهري",
                paid = false,
                createdBy = safeUid,
                createdByName = safeActor,
                createdAt = rec2Date,
                updatedAt = nowMillis - 5L * dayMs,
                version = 1L,
                syncState = SyncState.PENDING
            ),
            ReceivableEntity(
                id = "${DEMO_ID_PREFIX}REC_03",
                person = "مؤسسة الصيانة",
                totalMinor = 15_000L * 100L,
                type = ReceivableType.RECEIVABLE,
                dateMillis = rec3Date,
                dueDateMillis = null,
                note = "تأمين مسترد بعد انتهاء العمل",
                paid = true,
                createdBy = safeUid,
                createdByName = safeActor,
                createdAt = rec3Date,
                updatedAt = nowMillis - 40L * dayMs,
                version = 1L,
                syncState = SyncState.PENDING
            ),
            ReceivableEntity(
                id = "${DEMO_ID_PREFIX}REC_04",
                person = "ورشة الإطارات والزيوت",
                totalMinor = 40_000L * 100L,
                type = ReceivableType.DEBT,
                dateMillis = rec4Date,
                dueDateMillis = nowMillis + 20L * dayMs,
                note = "تغيير إطارات وصيانة دورية للسيارة",
                paid = false,
                createdBy = safeUid,
                createdByName = safeActor,
                createdAt = rec4Date,
                updatedAt = rec4Date,
                version = 1L,
                syncState = SyncState.PENDING
            )
        )

        val payments = listOf(
            PaymentEntity(
                id = "${DEMO_ID_PREFIX}PAY_01",
                receivableId = "${DEMO_ID_PREFIX}REC_01",
                amountMinor = 20_000L * 100L,
                paidAtMillis = nowMillis - 15L * dayMs,
                note = "دفعة أولى نقداً",
                createdBy = safeUid,
                createdByName = safeActor,
                syncState = SyncState.PENDING
            ),
            PaymentEntity(
                id = "${DEMO_ID_PREFIX}PAY_02",
                receivableId = "${DEMO_ID_PREFIX}REC_02",
                amountMinor = 10_000L * 100L,
                paidAtMillis = nowMillis - 5L * dayMs,
                note = "سداد جزء من الحساب",
                createdBy = safeUid,
                createdByName = safeActor,
                syncState = SyncState.PENDING
            ),
            PaymentEntity(
                id = "${DEMO_ID_PREFIX}PAY_03",
                receivableId = "${DEMO_ID_PREFIX}REC_03",
                amountMinor = 15_000L * 100L,
                paidAtMillis = nowMillis - 40L * dayMs,
                note = "تم استلام كامل المبلغ",
                createdBy = safeUid,
                createdByName = safeActor,
                syncState = SyncState.PENDING
            )
        )

        val notes = listOf(
            NoteEntity(
                id = "${DEMO_ID_PREFIX}NOTE_01",
                text = "تذكير بمراجعة فواتير الكهرباء والمياه قبل نهاية كل شهر",
                authorUid = safeUid,
                authorName = safeActor,
                authorRole = "OWNER",
                type = NoteType.GENERAL,
                status = NoteStatus.REPLIED,
                adminReply = "تمت المراجعة وسداد الفواتير في موعدها بانتظام ✅",
                repliedByName = safeActor,
                repliedAtMillis = nowMillis - 2L * dayMs,
                createdAt = nowMillis - 3L * dayMs,
                syncState = SyncState.PENDING
            ),
            NoteEntity(
                id = "${DEMO_ID_PREFIX}NOTE_02",
                text = "الملاحظ أن صرف المواد الغذائية ارتفع قليلاً في أشهر الصيف",
                authorUid = safeUid,
                authorName = safeActor,
                authorRole = "OWNER",
                type = NoteType.FIELD,
                relatedItemKey = ArabicTextUtils.normalizeArabic("مواد غذائية وتموين"),
                status = NoteStatus.PENDING,
                createdAt = nowMillis - 6L * dayMs,
                syncState = SyncState.PENDING
            ),
            NoteEntity(
                id = "${DEMO_ID_PREFIX}NOTE_03",
                text = "تم تحويل إيجار هذا الشهر بالموعد وحفظ السند",
                authorUid = safeUid,
                authorName = safeActor,
                authorRole = "OWNER",
                type = NoteType.EXPENSE,
                relatedExpenseId = "${DEMO_ID_PREFIX}EXP_M00_01",
                status = NoteStatus.REPLIED,
                adminReply = "شكراً على المتابعة والتوثيق",
                repliedByName = safeActor,
                repliedAtMillis = nowMillis - dayMs,
                createdAt = nowMillis - 2L * dayMs,
                syncState = SyncState.PENDING
            ),
            NoteEntity(
                id = "${DEMO_ID_PREFIX}NOTE_04",
                text = "خطة الالتزام بالميزانية الشهرية تسير بشكل ممتاز خلال السنة كاملة",
                authorUid = safeUid,
                authorName = safeActor,
                authorRole = "OWNER",
                type = NoteType.GENERAL,
                status = NoteStatus.PENDING,
                createdAt = nowMillis - 10L * dayMs,
                syncState = SyncState.PENDING
            )
        )

        val recurring = listOf(
            RecurringTemplateEntity(
                id = "${DEMO_ID_PREFIX}RTPL_01",
                itemName = "إيجار المنزل",
                beneficiary = "المنزل",
                amountMinor = 70_000L * 100L,
                frequency = RecurrenceFreq.MONTHLY,
                nextDueMillis = nowMillis + 20L * dayMs,
                enabled = true,
                createdAt = nowMillis - 300L * dayMs
            ),
            RecurringTemplateEntity(
                id = "${DEMO_ID_PREFIX}RTPL_02",
                itemName = "اسطوانة غاز منزلي",
                beneficiary = "المطبخ",
                amountMinor = 7_500L * 100L,
                frequency = RecurrenceFreq.MONTHLY,
                nextDueMillis = nowMillis + 12L * dayMs,
                enabled = true,
                createdAt = nowMillis - 280L * dayMs
            ),
            RecurringTemplateEntity(
                id = "${DEMO_ID_PREFIX}RTPL_03",
                itemName = "إنترنت واتصالات",
                beneficiary = "العائلة",
                amountMinor = 9_000L * 100L,
                frequency = RecurrenceFreq.MONTHLY,
                nextDueMillis = nowMillis + 8L * dayMs,
                enabled = true,
                createdAt = nowMillis - 260L * dayMs
            ),
            RecurringTemplateEntity(
                id = "${DEMO_ID_PREFIX}RTPL_04",
                itemName = "خبز وألبان",
                beneficiary = "المطبخ",
                amountMinor = 3_500L * 100L,
                frequency = RecurrenceFreq.WEEKLY,
                nextDueMillis = nowMillis + 4L * dayMs,
                enabled = true,
                createdAt = nowMillis - 200L * dayMs
            )
        )

        return DemoDatasetBundle(
            expenses = trackedExpenses,
            budgets = budgets,
            receivables = receivables,
            payments = payments,
            notes = notes,
            recurringTemplates = recurring,
            suggestedMonthlyBudgetMinor = SUGGESTED_MONTHLY_BUDGET_MINOR
        )
    }

    private fun resolveCurrentMonthTimestamp(
        index: Int,
        totalItems: Int,
        targetDay: Int,
        hourOfDay: Int,
        minute: Int,
        todayDay: Int,
        monthStartMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone
    ): Long {
        // Guarantee the newest 2 records land TODAY and the previous 2 land within the past 5 days
        // (while never falling into the previous month or the future).
        val hourMs = 3_600_000L
        val dayMs = 86_400_000L
        val candidate = when (index) {
            totalItems - 1 -> nowMillis - 2L * hourMs
            totalItems - 2 -> nowMillis - 5L * hourMs
            totalItems - 3 -> maxOf(monthStartMillis + 2L * hourMs, nowMillis - 2L * dayMs)
            totalItems - 4 -> maxOf(monthStartMillis + 4L * hourMs, nowMillis - 4L * dayMs)
            else -> {
                val safeToday = todayDay.coerceAtLeast(1)
                val scaledDay = if (safeToday <= 1) {
                    1
                } else {
                    (((index.toDouble() / (totalItems - 4).coerceAtLeast(1)) * (safeToday - 1)).toInt() + 1)
                        .coerceIn(1, minOf(targetDay, safeToday))
                }
                Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.DAY_OF_MONTH, scaledDay)
                    set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(7, 21))
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
        }
        return candidate.coerceIn(monthStartMillis + (index + 1) * 60_000L, nowMillis)
    }
}
