package com.example.domain

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.util.Xml
import com.example.BuildConfig
import com.example.core.common.ArabicTextUtils
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.UuidGenerator
import com.example.core.database.BudgetHistoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBudgetEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteStatus
import com.example.core.database.NoteType
import com.example.core.database.PaymentEntity
import com.example.core.database.ReceivableEntity
import com.example.core.database.ReceivableType
import com.example.core.database.SyncState
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ImportPreviewRow(
    val expense: ExpenseEntity,
    val duplicateCheck: DuplicateCheckResult,
    val conflictsWithManualEdit: Boolean,
    val existingManualExpense: ExpenseEntity?
)

data class ImportPreviewResult(
    val uniqueRows: List<ImportPreviewRow>,
    val duplicateRows: List<ImportPreviewRow>,
    val conflictRows: List<ImportPreviewRow>,
    val importedReceivables: List<ReceivableEntity>,
    val errors: List<String>
)

data class MigrationReconciliationReport(
    val expensesImported: Int,
    val expensesSkippedExisting: Int,
    val receivablesImported: Int,
    val paymentsImported: Int,
    val notesImported: Int,
    val budgetsImported: Int,
    val legacyTotalMinor: Long,
    val importedTotalMinor: Long,
    val totalMatches: Boolean,
    val errors: List<String>,
    val parsedExpenses: List<ExpenseEntity>,
    val parsedReceivables: List<ReceivableEntity>,
    val parsedPayments: List<PaymentEntity>,
    val parsedNotes: List<NoteEntity>,
    val parsedBudgets: List<ItemBudgetEntity>,
    val parsedHiddenItems: Set<String>
)

object ImportExportManager {

    private const val MAX_SPREADSHEET_INPUT_BYTES = 32 * 1024 * 1024
    private const val MAX_IMPORTED_ROWS = 100_000
    private const val MAX_XLSX_COLUMNS = 512
    private const val MAX_SHARED_STRINGS = 250_000
    private const val MAX_XLSX_ENTRIES = 512
    private const val MAX_XLSX_ENTRY_BYTES = 16 * 1024 * 1024
    private const val MAX_XLSX_EXPANDED_BYTES = 24 * 1024 * 1024

    fun buildExcelFilename(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val h24 = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val min = cal.get(java.util.Calendar.MINUTE)
        val amPm = if (h24 < 12) "ص" else "م"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "مصاريف_%04d_%02d_%02d_%02d_%02d_%s.xlsx", y, m, d, h12, min, amPm)
    }

    fun exportToXlsx(
        out: OutputStream,
        expenses: List<ExpenseEntity>,
        receivables: List<ReceivableEntity>,
        paymentsByReceivable: Map<String, List<PaymentEntity>>
    ) {
        val expRows = mutableListOf(
            listOf("م", "الكود_الفريد", "البند", "المستفيد", "المبلغ", "الملاحظات", "التاريخ", "الوقت", "معدل_يدوياً")
        )
        expenses.forEachIndexed { index, e ->
            expRows.add(
                listOf(
                    (index + 1).toString(),
                    e.id,
                    e.itemName,
                    e.beneficiary,
                    MoneyUtils.toMajorDouble(e.amountMinor).toString(),
                    e.notes,
                    DateTimeUtils.formatIsoDate(e.spentAt),
                    DateTimeUtils.formatTime12Hour(e.spentAt),
                    if (e.editedManually) "1" else "0"
                )
            )
        }

        val recRows = mutableListOf(
            listOf("م", "الاسم", "المبلغ", "المسدد", "المتبقي", "النوع", "التاريخ", "ملاحظة", "حالة", "أضيف بواسطة")
        )
        receivables.forEachIndexed { index, r ->
            val paidMinor = paymentsByReceivable[r.id]?.sumOf { it.amountMinor } ?: if (r.paid) r.totalMinor else 0L
            val remainingMinor = (r.totalMinor - paidMinor).coerceAtLeast(0L)
            recRows.add(
                listOf(
                    (index + 1).toString(),
                    r.person,
                    MoneyUtils.toMajorDouble(r.totalMinor).toString(),
                    MoneyUtils.toMajorDouble(paidMinor).toString(),
                    MoneyUtils.toMajorDouble(remainingMinor).toString(),
                    if (r.type == ReceivableType.RECEIVABLE) "مستحق لي" else "دين علي",
                    DateTimeUtils.formatIsoDate(r.dateMillis),
                    r.note,
                    if (r.paid || remainingMinor == 0L) "مسدد" else "غير مسدد",
                    r.createdByName
                )
            )
        }

        writeSimpleXlsx(out, listOf("المصاريف" to expRows, "المستحقات" to recRows))
    }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun colRef(colIndex: Int, rowIndex1Based: Int): String {
        var n = colIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString() + rowIndex1Based
    }

    private fun writeSimpleXlsx(out: OutputStream, sheets: List<Pair<String, List<List<String>>>>) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            val overrides = sheets.indices.joinToString("") { i ->
                "<Override PartName=\"/xl/worksheets/sheet${i + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
            }
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  $overrides
                </Types>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            val sheetDefs = sheets.mapIndexed { i, (name, _) ->
                "<sheet name=\"${xmlEscape(name)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>"
            }.joinToString("")
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets>$sheetDefs</sheets>
                </workbook>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            val rels = sheets.indices.joinToString("") { i ->
                "<Relationship Id=\"rId${i + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${i + 1}.xml\"/>"
            }
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            sheets.forEachIndexed { idx, (_, rows) ->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet${idx + 1}.xml"))
                val sb = StringBuilder()
                sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
                rows.forEachIndexed { rIdx, cells ->
                    sb.append("<row r=\"${rIdx + 1}\">")
                    cells.forEachIndexed { cIdx, value ->
                        val ref = colRef(cIdx, rIdx + 1)
                        val asNum = if (rIdx > 0 && cIdx in setOf(0, 4)) value.toDoubleOrNull() else null
                        if (asNum != null) {
                            sb.append("<c r=\"$ref\"><v>$value</v></c>")
                        } else {
                            sb.append("<c r=\"$ref\" t=\"inlineStr\"><is><t>${xmlEscape(value)}</t></is></c>")
                        }
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
                zip.write(sb.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    fun exportCsvForExpenses(expenses: List<ExpenseEntity>): String {
        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for Arabic Excel
        sb.append("م,الكود_الفريد,البند,المستفيد,المبلغ,الملاحظات,التاريخ,الوقت,معدل_يدوياً\n")
        expenses.forEachIndexed { idx, e ->
            fun csvCell(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
            sb.append(
                listOf(
                    (idx + 1).toString(),
                    csvCell(e.id),
                    csvCell(e.itemName),
                    csvCell(e.beneficiary),
                    MoneyUtils.toMajorDouble(e.amountMinor).toString(),
                    csvCell(e.notes),
                    csvCell(DateTimeUtils.formatIsoDate(e.spentAt)),
                    csvCell(DateTimeUtils.formatTime12Hour(e.spentAt)),
                    if (e.editedManually) "1" else "0"
                ).joinToString(",")
            ).append("\n")
        }
        return sb.toString()
    }

    fun parseSpreadsheetOrCsv(
        input: InputStream,
        fileName: String,
        existingExpenses: List<ExpenseEntity>,
        actorUid: String,
        actorName: String,
        hiddenItems: Set<String>
    ): ImportPreviewResult {
        val bytes = readInputBounded(input, MAX_SPREADSHEET_INPUT_BYTES)
        val isZipXlsx = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        val rows: List<List<String>> = if (isZipXlsx || fileName.endsWith(".xlsx", true)) {
            readFirstSheetFromXlsx(ByteArrayInputStream(bytes))
        } else {
            readCsvRows(String(bytes, Charsets.UTF_8))
        }
        return evaluateImportedRows(rows, existingExpenses, actorUid, actorName, hiddenItems)
    }

    private fun readInputBounded(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) {
                "حجم ملف الاستيراد يتجاوز الحد المسموح (32 ميجابايت)"
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun readCsvRows(text: String): List<List<String>> {
        val clean = text.removePrefix("\uFEFF")
        val lines = clean.lineSequence().filter { it.isNotBlank() }.take(MAX_IMPORTED_ROWS + 1).toList()
        require(lines.size <= MAX_IMPORTED_ROWS) {
            "ملف الاستيراد يحتوي على عدد صفوف يتجاوز الحد المسموح"
        }
        return lines.map { line ->
            val out = mutableListOf<String>()
            val cur = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val c = line[i]
                if (c == '"') {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                } else if (c == ',' && !inQuotes) {
                    out.add(cur.toString().trim())
                    cur.clear()
                } else {
                    cur.append(c)
                }
                i++
            }
            out.add(cur.toString().trim())
            out
        }
    }

    private fun readFirstSheetFromXlsx(input: InputStream): List<List<String>> {
        val sharedStrings = mutableListOf<String>()
        var sheetBytes: ByteArray? = null
        var expandedBytes = 0
        var entryCount = 0
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entryCount++
                require(entryCount <= MAX_XLSX_ENTRIES) {
                    "ملف Excel يحتوي على عدد غير مسموح به من مكونات ZIP"
                }

                val name = entry.name
                val shouldCapture = name == "xl/sharedStrings.xml" ||
                    name == "xl/worksheets/sheet1.xml"
                val remainingBytes = MAX_XLSX_EXPANDED_BYTES - expandedBytes
                require(remainingBytes > 0) {
                    "حجم محتويات ملف Excel بعد فك الضغط يتجاوز الحد المسموح"
                }
                if (entry.size >= 0L) {
                    require(entry.size <= MAX_XLSX_ENTRY_BYTES.toLong()) {
                        "أحد مكونات ملف Excel أكبر من الحد المسموح"
                    }
                    require(entry.size <= remainingBytes.toLong()) {
                        "حجم محتويات ملف Excel بعد فك الضغط يتجاوز الحد المسموح"
                    }
                }

                val (bytes, consumed) = readZipEntryBounded(
                    zip = zip,
                    maxBytes = minOf(MAX_XLSX_ENTRY_BYTES, remainingBytes),
                    capture = shouldCapture
                )
                expandedBytes += consumed
                when (name) {
                    "xl/sharedStrings.xml" -> if (bytes != null) {
                        sharedStrings.addAll(parseSharedStrings(bytes))
                    }
                    "xl/worksheets/sheet1.xml" -> sheetBytes = bytes
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val sb = sheetBytes ?: return emptyList()
        return parseWorksheetXml(sb, sharedStrings)
    }

    /**
     * Reads each ZIP entry with explicit decompressed-size limits. Unneeded
     * entries are consumed without retaining them in memory.
     */
    private fun readZipEntryBounded(
        zip: ZipInputStream,
        maxBytes: Int,
        capture: Boolean
    ): Pair<ByteArray?, Int> {
        val output = if (capture) ByteArrayOutputStream() else null
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) {
                "حجم محتويات ملف Excel بعد فك الضغط يتجاوز الحد المسموح"
            }
            output?.write(buffer, 0, count)
        }
        return output?.toByteArray() to total
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(bytes), "UTF-8") }
        var event = parser.eventType
        var insideSi = false
        val current = StringBuilder()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        insideSi = true
                        current.clear()
                    } else if (insideSi && parser.name == "t") {
                        current.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        require(list.size < MAX_SHARED_STRINGS) {
                            "ملف Excel يحتوي على عدد نصوص مشتركه يتجاوز الحد المسموح"
                        }
                        list.add(current.toString())
                        insideSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(bytes), "UTF-8") }
        var event = parser.eventType
        var currentRow = mutableListOf<String>()
        var cellType: String? = null
        var cellRef: String? = null

        fun colIndexFromRef(ref: String?): Int {
            if (ref == null) return currentRow.size
            val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.US)
            var idx = 0
            for (ch in letters) {
                idx = idx * 26 + (ch.code - 'A'.code + 1)
            }
            return (idx - 1).coerceAtLeast(0)
        }

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableListOf()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t")
                        cellRef = parser.getAttributeValue(null, "r")
                    }
                    "v", "t" -> {
                        val raw = parser.nextText()
                        val value = if (cellType == "s") {
                            sharedStrings.getOrElse(raw.toIntOrNull() ?: -1) { raw }
                        } else {
                            raw
                        }
                        val targetIdx = colIndexFromRef(cellRef)
                        require(targetIdx < MAX_XLSX_COLUMNS) {
                            "ملف Excel يحتوي على عدد أعمدة يتجاوز الحد المسموح"
                        }
                        while (currentRow.size < targetIdx) currentRow.add("")
                        currentRow.add(value.trim())
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "row" && currentRow.any { it.isNotBlank() }) {
                    require(rows.size < MAX_IMPORTED_ROWS) {
                        "ملف Excel يحتوي على عدد صفوف يتجاوز الحد المسموح"
                    }
                    rows.add(currentRow)
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun evaluateImportedRows(
        rows: List<List<String>>,
        existingExpenses: List<ExpenseEntity>,
        actorUid: String,
        actorName: String,
        hiddenItems: Set<String>
    ): ImportPreviewResult {
        if (rows.isEmpty()) {
            return ImportPreviewResult(emptyList(), emptyList(), emptyList(), emptyList(), listOf("الملف فارغ"))
        }
        val header = rows.first().map { it.trim().lowercase(Locale.ROOT) }
        fun findCol(vararg names: String): Int {
            return header.indexOfFirst { h -> names.any { n -> h == n.lowercase(Locale.ROOT) || h.contains(n.lowercase(Locale.ROOT)) } }
        }

        val uuidCol = findCol("الكود_الفريد", "uuid", "id")
        val itemCol = findCol("البند", "item", "الصنف")
        val benCol = findCol("المستفيد", "beneficiary", "نوع البند")
        val amtCol = findCol("المبلغ", "amount")
        val notesCol = findCol("الملاحظات", "notes", "ملاحظة")
        val dateCol = findCol("التاريخ", "date")
        val editedCol = findCol("معدل_يدوياً", "manuallyedited")

        val unique = mutableListOf<ImportPreviewRow>()
        val dupes = mutableListOf<ImportPreviewRow>()
        val conflicts = mutableListOf<ImportPreviewRow>()
        val errors = mutableListOf<String>()

        val now = System.currentTimeMillis()
        for (rIdx in 1 until rows.size) {
            val row = rows[rIdx]
            fun cell(idx: Int) = if (idx in row.indices) row[idx].trim() else ""
            val itemRaw = cell(if (itemCol >= 0) itemCol else 2)
            val amtRaw = cell(if (amtCol >= 0) amtCol else 4)
            if (itemRaw.isBlank()) continue
            val amountMinor = MoneyUtils.parseAmountToMinor(amtRaw)
            if (amountMinor == null || amountMinor <= 0L) {
                errors.add("سطر ${rIdx + 1}: مبلغ غير صالح ($amtRaw)")
                continue
            }

            val rawDate = cell(if (dateCol >= 0) dateCol else 6)
            val spentAt = rawDate.toDoubleOrNull()?.takeIf { it > 20000.0 }?.let {
                DateTimeUtils.parseExcelSerialDate(it)
            } ?: DateTimeUtils.resolveExpenseTimestamp(rawDate, now)

            val uuidRaw = cell(uuidCol).takeIf { it.startsWith("EXP-") }
            val id = uuidRaw ?: UuidGenerator.nextId("EXP")
            val itemName = ArabicTextUtils.sanitizeText(itemRaw, 120)
            val itemKey = ArabicTextUtils.normalizeArabic(itemName)
            val beneficiary = ArabicTextUtils.sanitizeText(cell(if (benCol >= 0) benCol else 3).ifBlank { "غير محدد" }, 120)
            val notes = ArabicTextUtils.stripInjectedRepeatText(ArabicTextUtils.sanitizeText(cell(if (notesCol >= 0) notesCol else 5), 2000))
            val edited = cell(editedCol) in setOf("1", "true", "نعم")

            val exp = ExpenseEntity(
                id = id,
                itemName = itemName,
                itemKey = itemKey,
                beneficiary = beneficiary,
                amountMinor = amountMinor,
                notes = notes,
                dateText = DateTimeUtils.formatOfficialArabicDate(spentAt),
                amountText = MoneyUtils.formatNumber(amountMinor),
                spentAt = spentAt,
                createdAt = now,
                createdBy = actorUid,
                createdByName = actorName,
                updatedAt = now,
                updatedBy = actorUid,
                hidden = itemKey in hiddenItems,
                editedManually = edited,
                contentSig = ArabicTextUtils.computeContentSig(itemKey, beneficiary, amountMinor, spentAt),
                syncState = SyncState.PENDING
            )

            val dup = DuplicateDetector.checkCandidate(
                candidateId = uuidRaw,
                candidateUuid = uuidRaw,
                itemName = itemName,
                beneficiary = beneficiary,
                amountMinor = amountMinor,
                spentAtMillis = spentAt,
                existingExpenses = existingExpenses
            )

            val matched = dup.matchedExpense
            val manualConflict = matched != null && matched.editedManually &&
                (matched.itemName != exp.itemName || matched.amountMinor != exp.amountMinor || matched.beneficiary != exp.beneficiary || matched.notes != exp.notes)

            val previewRow = ImportPreviewRow(exp, dup, manualConflict, matched)
            when {
                manualConflict -> conflicts.add(previewRow)
                dup.level != DuplicateLevel.NONE -> dupes.add(previewRow)
                else -> unique.add(previewRow)
            }
        }
        return ImportPreviewResult(unique, dupes, conflicts, emptyList(), errors)
    }

    fun exportJsonBackup(
        expenses: List<ExpenseEntity>,
        receivables: List<ReceivableEntity>,
        payments: List<PaymentEntity>,
        notes: List<NoteEntity>,
        budgets: List<ItemBudgetEntity>,
        budgetHistory: List<BudgetHistoryEntity>,
        password: String? = null
    ): String {
        val itemsArr = JSONArray()
        expenses.forEach { e ->
            itemsArr.put(JSONObject().apply {
                put("uuid", e.id)
                put("id", e.id)
                put("item", e.itemName)
                put("categoryGroup", e.categoryGroup)
                put("beneficiary", e.beneficiary)
                put("amount", MoneyUtils.toMajorDouble(e.amountMinor))
                put("notes", e.notes)
                put("date", DateTimeUtils.formatIsoDate(e.spentAt))
                put("spentAt", e.spentAt)
                put("createdAt", e.createdAt)
                put("createdTime", DateTimeUtils.formatTime12Hour(e.createdAt))
                put("editedManually", e.editedManually)
                put("deletedAt", e.deletedAt ?: JSONObject.NULL)
                put("attachments", JSONArray())
            })
        }

        val recArr = JSONArray()
        receivables.forEach { r ->
            recArr.put(JSONObject().apply {
                put("id", r.id)
                put("person", r.person)
                put("amount", MoneyUtils.toMajorDouble(r.totalMinor))
                put("type", r.type.name)
                put("date", r.dateMillis)
                put("dueDate", r.dueDateMillis ?: JSONObject.NULL)
                put("note", r.note)
                put("isPaid", r.paid)
                put("createdAt", r.createdAt)
            })
        }

        val payArr = JSONArray()
        payments.forEach { p ->
            payArr.put(JSONObject().apply {
                put("id", p.id)
                put("receivableId", p.receivableId)
                put("amount", MoneyUtils.toMajorDouble(p.amountMinor))
                put("paidAt", p.paidAtMillis)
                put("note", p.note)
            })
        }

        val noteArr = JSONArray()
        notes.forEach { n ->
            noteArr.put(JSONObject().apply {
                put("id", n.id)
                put("text", n.text)
                put("authorName", n.authorName)
                put("authorRole", n.authorRole)
                put("type", n.type.name)
                put("status", n.status.name)
                put("adminReply", n.adminReply ?: "")
                put("createdAt", n.createdAt)
            })
        }

        val budgetArr = JSONArray()
        budgets.forEach { b ->
            budgetArr.put(JSONObject().apply {
                put("itemKey", b.itemKey)
                put("displayName", b.displayName)
                put("monthlyBudget", MoneyUtils.toMajorDouble(b.monthlyBudgetMinor))
            })
        }

        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        val root = JSONObject().apply {
            put("version", "3.0")
            put("exportDate", isoFmt.format(Date()))
            put("totalItems", expenses.size)
            put("systemInfo", JSONObject().apply {
                put("appName", "Family Expenses App")
                put("appVersion", BuildConfig.VERSION_NAME)
            })
            put("items", itemsArr)
            put("receivables", recArr)
            put("payments", payArr)
            put("notes", noteArr)
            put("budgets", budgetArr)
            put("budgetHistory", JSONArray().apply {
                budgetHistory.forEach { h ->
                    put(JSONObject().apply {
                        put("id", h.id)
                        put("itemKey", h.itemKey)
                        put("oldValue", MoneyUtils.toMajorDouble(h.oldValueMinor))
                        put("newValue", MoneyUtils.toMajorDouble(h.newValueMinor))
                        put("source", h.source.name)
                        put("at", h.at)
                    })
                }
            })
        }
        val plain = root.toString(2)
        if (password.isNullOrBlank()) return plain

        // Optional AES-256-GCM encryption with PBKDF2
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val enc = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("encrypted", true)
            put("kdf", "PBKDF2WithHmacSHA256")
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(enc, Base64.NO_WRAP))
        }.toString()
    }

    fun decryptJsonBackupIfNeeded(rawJson: String, password: String?): String {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return trimmed
        val obj = JSONObject(trimmed)
        if (!obj.optBoolean("encrypted", false)) return trimmed
        require(!password.isNullOrBlank()) { "النسخة الاحتياطية مشفرة — أدخل كلمة المرور لفك التشفير" }
        val salt = Base64.decode(obj.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(obj.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(obj.getString("ciphertext"), Base64.NO_WRAP)
        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, 65536, 256)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    /**
     * Parses v3.0, v2.0, raw array, or full legacy RTDB export JSON and produces an idempotent
     * MigrationReconciliationReport per Spec 10.3 & 10.5.
     */
    fun parseBackupOrLegacyJson(
        rawJson: String,
        existingExpenses: List<ExpenseEntity>,
        actorUid: String,
        actorName: String
    ): MigrationReconciliationReport {
        val trimmed = rawJson.trim()
        val parsedExpenses = mutableListOf<ExpenseEntity>()
        val parsedReceivables = mutableListOf<ReceivableEntity>()
        val parsedPayments = mutableListOf<PaymentEntity>()
        val parsedNotes = mutableListOf<NoteEntity>()
        val parsedBudgets = mutableListOf<ItemBudgetEntity>()
        val parsedHidden = mutableSetOf<String>()
        val errors = mutableListOf<String>()
        var legacyTotalMinor = 0L
        var skippedExisting = 0

        val now = System.currentTimeMillis()
        val existingLegacyIds = existingExpenses.mapNotNull { it.legacyId }.toSet()
        val existingIds = existingExpenses.map { it.id }.toSet()

        fun processExpenseObj(o: JSONObject, fallbackKey: String? = null) {
            try {
                val itemRaw = o.optString("item", o.optString("itemName", "")).trim()
                if (itemRaw.isBlank()) return
                val amountDouble = o.optDouble("amount", Double.NaN)
                val amountMinor = if (!amountDouble.isNaN() && amountDouble > 0.0) {
                    MoneyUtils.toMinorUnits(amountDouble)
                } else {
                    o.optLong("amountMinor", 0L)
                }
                if (amountMinor <= 0L) return

                legacyTotalMinor += amountMinor
                val legacyId = o.optString("id", fallbackKey ?: "").takeIf { it.isNotBlank() }
                val legacyUuid = o.optString("uuid", "").takeIf { it.isNotBlank() }
                val id = if (legacyUuid != null && legacyUuid.startsWith("EXP-")) legacyUuid else UuidGenerator.nextId("EXP")

                if ((legacyId != null && legacyId in existingLegacyIds) || id in existingIds) {
                    skippedExisting++
                    return
                }

                val itemName = ArabicTextUtils.sanitizeText(itemRaw, 120)
                val itemKey = ArabicTextUtils.normalizeArabic(itemName)
                val catGroup = ArabicTextUtils.sanitizeText(o.optString("categoryGroup", ""), 80)
                val ben = ArabicTextUtils.sanitizeText(o.optString("beneficiary", "غير محدد").ifBlank { "غير محدد" }, 120)
                val cleanNotes = ArabicTextUtils.stripInjectedRepeatText(ArabicTextUtils.sanitizeText(o.optString("notes", ""), 2000))
                val spentAt = o.optLong("spentAt", 0L).takeIf { it > 0L }
                    ?: o.optString("dateObject", "").takeIf { it.isNotBlank() }?.let { DateTimeUtils.parseSmartDate(it, now) }
                    ?: o.optString("date", "").takeIf { it.isNotBlank() }?.let { DateTimeUtils.parseSmartDate(it, now) }
                    ?: o.optLong("createdAt", now).takeIf { it > 0L }
                    ?: now
                val createdAt = o.optLong("createdAt", spentAt).takeIf { it > 0L } ?: spentAt
                val updatedAt = o.optLong("updatedAt", createdAt).takeIf { it > 0L } ?: createdAt
                val edited = o.optBoolean("manuallyEdited", o.optBoolean("editedManually", false))
                val deletedAt = if (!o.isNull("deletedAt") && o.optLong("deletedAt", 0L) > 0L) o.optLong("deletedAt") else null

                parsedExpenses.add(
                    ExpenseEntity(
                        id = id,
                        itemName = itemName,
                        itemKey = itemKey,
                        beneficiary = ben,
                        amountMinor = amountMinor,
                        categoryGroup = catGroup,
                        notes = cleanNotes,
                        dateText = DateTimeUtils.formatOfficialArabicDate(spentAt),
                        amountText = MoneyUtils.formatNumber(amountMinor),
                        spentAt = spentAt,
                        createdAt = createdAt,
                        createdBy = actorUid,
                        createdByName = o.optString("createdByName", actorName).ifBlank { actorName },
                        updatedAt = updatedAt,
                        updatedBy = actorUid,
                        deletedAt = deletedAt,
                        editedManually = edited,
                        contentSig = ArabicTextUtils.computeContentSig(itemKey, ben, amountMinor, spentAt),
                        syncState = SyncState.PENDING,
                        legacyId = legacyId,
                        legacyUuid = legacyUuid
                    )
                )
            } catch (e: Exception) {
                errors.add("خطأ في مصروف: ${e.message}")
            }
        }

        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) processExpenseObj(arr.getJSONObject(i))
        } else {
            val root = JSONObject(trimmed)
            // items array (v2.0 / v3.0) or expenses map (legacy RTDB)
            root.optJSONArray("items")?.let { arr ->
                for (i in 0 until arr.length()) processExpenseObj(arr.getJSONObject(i))
            }
            root.optJSONObject("expenses")?.let { map ->
                val keys = map.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map.optJSONObject(k)?.let { processExpenseObj(it, k) }
                }
            }

            // receivables
            val recList = mutableListOf<Pair<String, JSONObject>>()
            root.optJSONArray("receivables")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    recList.add(o.optString("id", UuidGenerator.nextId("REC")) to o)
                }
            }
            root.optJSONObject("receivables")?.let { map ->
                val keys = map.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map.optJSONObject(k)?.let { recList.add(k to it) }
                }
            }
            for ((recId, o) in recList) {
                val person = o.optString("person", "").trim()
                val totalMinor = MoneyUtils.toMinorUnits(o.optDouble("amount", 0.0))
                if (person.isBlank() || totalMinor <= 0L) continue
                val typeStr = o.optString("type", "RECEIVABLE").uppercase(Locale.ROOT)
                val type = if (typeStr == "DEBT") ReceivableType.DEBT else ReceivableType.RECEIVABLE
                val dateMillis = o.optLong("date", now).takeIf { it > 0L }
                    ?: DateTimeUtils.parseSmartDate(o.optString("date", ""), now)
                    ?: now
                val paidFlag = o.optBoolean("isPaid", o.optBoolean("paid", false))
                val legacyPaidMinor = MoneyUtils.toMinorUnits(o.optDouble("paidAmount", 0.0))
                parsedReceivables.add(
                    ReceivableEntity(
                        id = recId,
                        person = person,
                        totalMinor = totalMinor,
                        type = type,
                        dateMillis = dateMillis,
                        note = o.optString("note", ""),
                        paid = paidFlag || legacyPaidMinor >= totalMinor,
                        createdBy = actorUid,
                        createdByName = o.optString("createdByName", actorName).ifBlank { actorName },
                        createdAt = o.optLong("createdAt", now).takeIf { it > 0L } ?: now,
                        updatedAt = o.optLong("updatedAt", now).takeIf { it > 0L } ?: now,
                        syncState = SyncState.PENDING
                    )
                )
                if (legacyPaidMinor > 0L) {
                    parsedPayments.add(
                        PaymentEntity(
                            id = UuidGenerator.nextId("PAY"),
                            receivableId = recId,
                            amountMinor = legacyPaidMinor,
                            paidAtMillis = o.optLong("updatedAt", now).takeIf { it > 0L } ?: now,
                            note = "رصيد مرحَّل",
                            createdBy = actorUid,
                            createdByName = actorName,
                            syncState = SyncState.PENDING
                        )
                    )
                }
            }

            // notes
            val noteObjs = mutableListOf<Pair<String, JSONObject>>()
            root.optJSONArray("notes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    noteObjs.add(o.optString("id", UuidGenerator.nextId("NOT")) to o)
                }
            }
            root.optJSONObject("notes")?.let { map ->
                val keys = map.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map.optJSONObject(k)?.let { noteObjs.add(k to it) }
                }
            }
            for ((nid, o) in noteObjs) {
                val text = o.optString("text", "").trim()
                if (text.isBlank()) continue
                val typeRaw = o.optString("type", "GENERAL").uppercase(Locale.ROOT)
                val noteType = enumValues<NoteType>().firstOrNull { it.name == typeRaw } ?: NoteType.GENERAL
                val reply = o.optString("adminReply", "").takeIf { it.isNotBlank() }
                val relatedField = o.optString("relatedFieldName", "").takeIf { it.isNotBlank() }
                    ?.let { ArabicTextUtils.normalizeArabic(it) }
                parsedNotes.add(
                    NoteEntity(
                        id = nid,
                        text = text,
                        authorUid = actorUid,
                        authorName = o.optString("authorName", o.optString("author", actorName)).ifBlank { actorName },
                        authorRole = o.optString("authorRole", "VIEWER"),
                        type = noteType,
                        relatedExpenseId = o.optString("relatedExpenseId", "").takeIf { it.isNotBlank() },
                        relatedItemKey = relatedField,
                        status = if (reply != null) NoteStatus.REPLIED else NoteStatus.PENDING,
                        adminReply = reply,
                        createdAt = o.optLong("timestamp", o.optLong("createdAt", now)).takeIf { it > 0L } ?: now
                    )
                )
            }

            // budgets
            root.optJSONArray("budgets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val key = o.optString("itemKey", "").ifBlank { ArabicTextUtils.normalizeArabic(o.optString("displayName", "")) }
                    val minor = MoneyUtils.toMinorUnits(o.optDouble("monthlyBudget", 0.0))
                    if (key.isNotBlank() && minor > 0L) {
                        parsedBudgets.add(ItemBudgetEntity(key, o.optString("displayName", key), minor, now, actorUid))
                    }
                }
            }
            root.optJSONObject("settings")?.optJSONObject("categoryBudgets")?.let { map ->
                val keys = map.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val minor = MoneyUtils.toMinorUnits(map.optDouble(k, 0.0))
                    if (minor > 0L) {
                        val norm = ArabicTextUtils.normalizeArabic(k)
                        parsedBudgets.add(ItemBudgetEntity(norm, k, minor, now, actorUid))
                    }
                }
            }
            root.optJSONObject("settings")?.optJSONArray("hiddenItems")?.let { arr ->
                for (i in 0 until arr.length()) {
                    parsedHidden.add(ArabicTextUtils.normalizeArabic(arr.optString(i)))
                }
            }
        }

        val importedTotal = parsedExpenses.sumOf { it.amountMinor }
        return MigrationReconciliationReport(
            expensesImported = parsedExpenses.size,
            expensesSkippedExisting = skippedExisting,
            receivablesImported = parsedReceivables.size,
            paymentsImported = parsedPayments.size,
            notesImported = parsedNotes.size,
            budgetsImported = parsedBudgets.size,
            legacyTotalMinor = legacyTotalMinor,
            importedTotalMinor = importedTotal,
            totalMatches = skippedExisting > 0 || legacyTotalMinor == importedTotal,
            errors = errors,
            parsedExpenses = parsedExpenses,
            parsedReceivables = parsedReceivables,
            parsedPayments = parsedPayments,
            parsedNotes = parsedNotes,
            parsedBudgets = parsedBudgets,
            parsedHiddenItems = parsedHidden
        )
    }

    fun exportArabicMonthlyPdf(
        context: Context,
        out: OutputStream,
        title: String,
        periodLabel: String,
        expenses: List<ExpenseEntity>,
        useArabicDigits: Boolean
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36
        val contentWidth = pageWidth - margin * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 18f
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
        }

        val totalMinor = expenses.sumOf { it.amountMinor }
        val lines = mutableListOf<String>()
        lines.add("$title — $periodLabel")
        lines.add("إجمالي المصاريف: ${MoneyUtils.formatAmount(totalMinor, useArabicDigits)} | عدد العمليات: ${expenses.size}")
        lines.add("────────────────────────────────────────")
        expenses.take(120).forEachIndexed { idx, e ->
            lines.add("${idx + 1}. ${e.itemName} (${e.beneficiary}) — ${MoneyUtils.formatAmount(e.amountMinor, useArabicDigits)} — ${DateTimeUtils.formatOfficialArabicDate(e.spentAt)}")
        }
        lines.add("────────────────────────────────────────")
        lines.add("إعداد: مجد الدين الملاهي — تطبيق مصاريف العائلة v${BuildConfig.VERSION_NAME}")

        var pageNum = 1
        var y = margin
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        lines.forEachIndexed { i, line ->
            val paint = when {
                i == 0 -> titlePaint
                i == lines.lastIndex -> mutedPaint
                else -> bodyPaint
            }
            val layout = StaticLayout.Builder.obtain(line, 0, line.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_OPPOSITE) // RTL right-aligned
                .setLineSpacing(2f, 1.1f)
                .build()
            if (y + layout.height > pageHeight - margin) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
            }
            canvas.save()
            canvas.translate(margin.toFloat(), y.toFloat())
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 6
        }
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }
}
