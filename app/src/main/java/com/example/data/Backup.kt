package com.example.data

import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import kotlin.math.abs

data class BackupData(
    val transactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val recurring: List<RecurringEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val settings: UserSettingsEntity? = null,
    /** Rows that held no usable amount or date. */
    val skippedRows: Int = 0
) {
    val isEmpty: Boolean
        get() = transactions.isEmpty() && categories.isEmpty() && goals.isEmpty() && recurring.isEmpty() && debts.isEmpty()
}

/** Reads and writes the JSON backup and the CSV ledger. No Android types, so it can be unit tested. */
object Backup {
    private const val SCHEMA = 2
    private val types = setOf("EXPENSE", "INCOME", "SAVINGS_DEPOSIT")

    fun parse(text: String): BackupData {
        val content = text.removePrefix("\uFEFF").trim()
        require(content.isNotEmpty()) { "empty" }
        return if (content.startsWith("{") || content.startsWith("[")) parseJson(content) else parseCsv(content)
    }

    // region JSON

    fun toJson(data: BackupData): String {
        val root = JSONObject()
            .put("app", "VaultFlow")
            .put("schemaVersion", SCHEMA)
            .put("exportTimestamp", System.currentTimeMillis())
        data.settings?.let { s ->
            root.put(
                "settings", JSONObject()
                    .put("currencyCode", s.currencyCode).put("currencySymbol", s.currencySymbol)
                    .put("monthlyBudget", s.monthlyBudget).put("themeMode", s.themeMode).put("accentTheme", s.accentTheme)
                    .put("cycleStartDay", s.cycleStartDay).put("secondCurrency", s.secondCurrency).put("secondRate", s.secondRate)
            )
        }
        root.put("categories", array(data.categories) { c ->
            JSONObject().put("id", c.id).put("name", c.name).put("iconName", c.iconName).put("colorHex", c.colorHex)
                .put("isIncome", c.isIncome).put("isDefault", c.isDefault).put("sortOrder", c.sortOrder).put("monthlyLimit", c.monthlyLimit)
        })
        root.put("savingsGoals", array(data.goals) { g ->
            JSONObject().put("id", g.id).put("title", g.title).put("targetAmount", g.targetAmount).put("currentAmount", g.currentAmount)
                .put("iconName", g.iconName).put("colorHex", g.colorHex).putOpt("targetDate", g.targetDate)
                .put("isCompleted", g.isCompleted).put("createdAt", g.createdAt)
        })
        root.put("recurring", array(data.recurring) { r ->
            JSONObject().put("id", r.id).put("title", r.title).put("amount", r.amount).put("isIncome", r.isIncome)
                .put("categoryId", r.categoryId).put("frequency", r.frequency).put("nextDueDay", r.nextDueDay)
                .put("anchorDay", r.anchorDay).put("isActive", r.isActive).put("createdAt", r.createdAt)
        })
        root.put("debts", array(data.debts) { d ->
            JSONObject().put("id", d.id).put("person", d.person).put("amount", d.amount).put("paid", d.paid)
                .put("owedToMe", d.owedToMe).put("note", d.note).putOpt("dueDay", d.dueDay)
                .put("createdAt", d.createdAt).putOpt("settledAt", d.settledAt)
        })
        root.put("transactions", array(data.transactions) { t ->
            JSONObject().put("id", t.id).put("amount", t.amount).put("type", t.type).put("categoryId", t.categoryId)
                .put("categoryName", t.categoryName).put("categoryIcon", t.categoryIcon).put("categoryColor", t.categoryColor)
                .put("note", t.note).putOpt("savingsGoalId", t.savingsGoalId).putOpt("savingsGoalTitle", t.savingsGoalTitle)
                .put("timestamp", t.timestamp).putOpt("recurringId", t.recurringId)
                .putOpt("originalAmount", t.originalAmount).putOpt("originalCurrency", t.originalCurrency)
        })
        return root.toString(2)
    }

    private fun <T> array(items: List<T>, map: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(map(it)) } }

    private fun <T> JSONObject.list(vararg names: String, map: (JSONObject) -> T): List<T> {
        val array = names.firstNotNullOfOrNull { optJSONArray(it) } ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }.map(map)
    }

    private fun JSONObject.longOrNull(name: String): Long? = if (isNull(name)) null else optLong(name)
    private fun JSONObject.textOrNull(name: String): String? = if (isNull(name)) null else optString(name).ifBlank { null }

    /** Whole and positive-or-negative finite numbers only: NaN in a balance would poison every total. */
    private fun JSONObject.money(name: String): Double = optDouble(name, 0.0).let { if (it.isNaN() || it.isInfinite()) 0.0 else it }

    private fun parseJson(text: String): BackupData {
        val root = if (text.startsWith("[")) JSONObject().put("transactions", JSONArray(text)) else JSONObject(text)
        val rows = root.list("transactions") { o ->
            val type = o.optString("type", "EXPENSE").uppercase(Locale.ROOT).let { if (it in types) it else "EXPENSE" }
            val income = type == "INCOME"
            TransactionEntity(
                id = o.optLong("id", 0),
                amount = o.money("amount").let { if (type == "SAVINGS_DEPOSIT") it else abs(it) },
                type = type,
                categoryId = o.optLong("categoryId", 0),
                categoryName = o.textOrNull("categoryName") ?: "Other",
                categoryIcon = o.textOrNull("categoryIcon") ?: if (income) "payments" else "category",
                categoryColor = o.textOrNull("categoryColor") ?: "#5D687F",
                note = o.optString("note", ""),
                savingsGoalId = o.longOrNull("savingsGoalId"),
                savingsGoalTitle = o.textOrNull("savingsGoalTitle"),
                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                recurringId = o.longOrNull("recurringId"),
                originalAmount = if (o.isNull("originalAmount")) null else o.money("originalAmount"),
                originalCurrency = o.textOrNull("originalCurrency")
            )
        }
        val usable = rows.filter { it.amount != 0.0 }
        return BackupData(
            transactions = usable,
            skippedRows = rows.size - usable.size,
            categories = root.list("categories") { o ->
                CategoryEntity(
                    id = o.optLong("id", 0), name = o.optString("name", "Other"), iconName = o.optString("iconName", "category"),
                    colorHex = o.optString("colorHex", "#5D687F"), isIncome = o.optBoolean("isIncome"),
                    isDefault = o.optBoolean("isDefault"), sortOrder = o.optInt("sortOrder"), monthlyLimit = o.money("monthlyLimit")
                )
            },
            goals = root.list("savingsGoals", "goals") { o ->
                SavingsGoalEntity(
                    id = o.optLong("id", 0), title = o.optString("title", "Goal"), targetAmount = o.money("targetAmount"),
                    currentAmount = o.money("currentAmount"), iconName = o.optString("iconName", "savings"),
                    colorHex = o.optString("colorHex", "#8F5C0F"), targetDate = o.longOrNull("targetDate"),
                    isCompleted = o.optBoolean("isCompleted"), createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            },
            recurring = root.list("recurring") { o ->
                RecurringEntity(
                    id = o.optLong("id", 0), title = o.optString("title"), amount = o.money("amount"), isIncome = o.optBoolean("isIncome"),
                    categoryId = o.optLong("categoryId"), frequency = o.optString("frequency", "MONTHLY"),
                    nextDueDay = o.optLong("nextDueDay", LocalDate.now().toEpochDay()), anchorDay = o.optInt("anchorDay", 1),
                    isActive = o.optBoolean("isActive", true), createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            },
            debts = root.list("debts") { o ->
                DebtEntity(
                    id = o.optLong("id", 0), person = o.optString("person"), amount = o.money("amount"), paid = o.money("paid"),
                    owedToMe = o.optBoolean("owedToMe", true), note = o.optString("note", ""), dueDay = o.longOrNull("dueDay"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()), settledAt = o.longOrNull("settledAt")
                )
            },
            settings = root.optJSONObject("settings")?.let { o ->
                UserSettingsEntity(
                    currencyCode = o.optString("currencyCode", "IQD"), currencySymbol = o.optString("currencySymbol", "IQD"),
                    monthlyBudget = o.money("monthlyBudget"), isSetupCompleted = true,
                    themeMode = o.optString("themeMode", "SYSTEM"), accentTheme = o.optString("accentTheme", "LAPIS"),
                    cycleStartDay = o.optInt("cycleStartDay", 1).coerceIn(1, 31),
                    secondCurrency = o.optString("secondCurrency", ""), secondRate = o.money("secondRate")
                )
            }
        )
    }

    // endregion
    // region CSV

    fun toCsv(transactions: List<TransactionEntity>): String {
        val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
        val zone = ZoneId.systemDefault()
        return buildString {
            // The byte order mark makes Excel read Arabic notes correctly.
            append('\uFEFF').append("Date,Type,Category,Amount,Note\n")
            transactions.forEach { tx ->
                val date = java.time.Instant.ofEpochMilli(tx.timestamp).atZone(zone).format(format)
                append(listOf(date, tx.type, tx.categoryName, tx.amount.toBigDecimal().stripTrailingZeros().toPlainString(), tx.note).joinToString(",") { quote(it) })
                append('\n')
            }
        }
    }

    private fun quote(value: String): String {
        // A leading = + - @ in free text would run as a formula in a spreadsheet.
        val safe = if (value.isNotEmpty() && value[0] in "=+@\t" || value.startsWith("-") && value.toDoubleOrNull() == null) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == ';' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private val dateFormats = listOf(
        "uuuu-MM-dd HH:mm:ss", "uuuu-MM-dd HH:mm", "uuuu-MM-dd'T'HH:mm:ss", "uuuu-MM-dd",
        "d/M/uuuu HH:mm", "d/M/uuuu", "M/d/uuuu HH:mm", "M/d/uuuu", "d-M-uuuu", "d.M.uuuu"
    ).map { DateTimeFormatter.ofPattern(it, Locale.US).withResolverStyle(ResolverStyle.STRICT) }

    private fun parseCsv(text: String): BackupData {
        val rows = csvRows(text)
        require(rows.size > 1) { "empty" }
        val header = rows.first().map { it.lowercase(Locale.ROOT) }
        fun column(vararg names: String) = header.indexOfFirst { h -> names.any { h.contains(it) } }
        val amountAt = column("amount", "cost", "sum", "value", "price", "المبلغ")
        val typeAt = column("type", "kind", "direction", "النوع")
        val categoryAt = column("category", "tag", "group", "التصنيف")
        val noteAt = column("note", "description", "memo", "comment", "title", "ملاحظة")
        val dateAt = column("date", "time", "day", "التاريخ")
        require(amountAt >= 0) { "no amount column" }

        val body = rows.drop(1)
        // 03/04 is ambiguous row by row, so pick the one format that fits every date in the file.
        val dates = body.mapNotNull { it.getOrNull(dateAt)?.trim()?.ifEmpty { null } }
        val format = dateFormats.firstOrNull { f -> dates.isNotEmpty() && dates.all { parseDate(it, f) != null } }

        var skipped = 0
        val transactions = body.mapNotNull { row ->
            val amount = row.getOrNull(amountAt)?.replace("[^0-9.-]".toRegex(), "")?.toDoubleOrNull()
            val rawDate = row.getOrNull(dateAt)?.trim().orEmpty()
            val timestamp = when {
                dateAt < 0 -> System.currentTimeMillis()
                rawDate.toLongOrNull()?.let { it > 100_000_000_000L } == true -> rawDate.toLong()
                else -> format?.let { parseDate(rawDate, it) } ?: dateFormats.firstNotNullOfOrNull { parseDate(rawDate, it) }
            }
            if (amount == null || amount == 0.0 || timestamp == null) {
                skipped++
                return@mapNotNull null
            }
            val rawType = row.getOrNull(typeAt)?.uppercase(Locale.ROOT).orEmpty()
            val category = row.getOrNull(categoryAt)?.trim()?.ifBlank { null } ?: "Other"
            val type = when {
                "SAVING" in rawType || "VAULT" in rawType -> "SAVINGS_DEPOSIT"
                listOf("INCOME", "EARNING", "CREDIT", "DEPOSIT", "دخل").any { it in rawType } -> "INCOME"
                listOf("EXPENSE", "SPEND", "SPENT", "DEBIT", "مصروف").any { it in rawType } -> "EXPENSE"
                amount < 0 -> "EXPENSE"
                "salary" in category.lowercase(Locale.ROOT) || "income" in category.lowercase(Locale.ROOT) -> "INCOME"
                else -> "EXPENSE"
            }
            TransactionEntity(
                amount = if (type == "SAVINGS_DEPOSIT") amount else abs(amount),
                type = type, categoryId = 0, categoryName = category,
                categoryIcon = if (type == "INCOME") "payments" else "category", categoryColor = "#5D687F",
                note = row.getOrNull(noteAt)?.trim().orEmpty(), timestamp = timestamp
            )
        }
        return BackupData(transactions = transactions, skippedRows = skipped)
    }

    private fun parseDate(text: String, format: DateTimeFormatter): Long? {
        val zone = ZoneId.systemDefault()
        return try {
            LocalDateTime.parse(text, format).atZone(zone).toInstant().toEpochMilli()
        } catch (_: Exception) {
            try {
                LocalDate.parse(text, format).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            } catch (_: Exception) {
                null
            }
        }
    }

    /** RFC 4180 with either comma or semicolon: quoted cells may hold separators, line breaks and doubled quotes. */
    private fun csvRows(text: String): List<List<String>> {
        val separator = text.lineSequence().first().let { line -> if (line.count { it == ';' } > line.count { it == ',' }) ';' else ',' }
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() { row.add(cell.toString().trim()); cell.clear() }
        fun endRow() { endCell(); if (row.any { it.isNotEmpty() }) rows.add(row); row = ArrayList() }
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' -> quoted = !quoted
                !quoted && c == separator -> endCell()
                !quoted && c == '\n' -> endRow()
                !quoted && c == '\r' -> Unit
                else -> cell.append(c)
            }
            i++
        }
        endRow()
        return rows
    }
    // endregion
}
