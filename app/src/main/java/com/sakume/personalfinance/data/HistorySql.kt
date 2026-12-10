package com.sakume.personalfinance.data

import androidx.sqlite.db.SimpleSQLiteQuery

enum class HistoryDirection { ALL, IN, OUT, INTERNAL }

data class HistoryCriteria(
    val accountId: String? = null,
    val kinds: List<String>? = null,
    val categoryIds: Set<String>? = null,
    val plainTypesOnly: Boolean = false,
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val direction: HistoryDirection = HistoryDirection.ALL,
    val text: String = ""
)

data class HistorySummaryRow(
    val n: Int,
    val income: Long,
    val expense: Long
)

object HistorySql {
    private const val INTERNAL_TYPE = "LOWER(type) LIKE 'transfer%'"
    private const val IS_IN = "NOT ($INTERNAL_TYPE) AND LOWER(type) = 'income'"
    private const val IS_OUT = "NOT ($INTERNAL_TYPE) AND LOWER(type) <> 'income'"

    private const val ACCOUNT_LABEL = "CASE WHEN note = 'Transfer' THEN category ELSE COALESCE((" +
        "SELECT CASE WHEN INSTR(LOWER(a.name), 'tunai') > 0 OR LOWER(a.name) = 'cash' THEN 'Cash' ELSE a.name END " +
        "FROM accounts a WHERE a.id = transactions.accountId), 'Rekening') END"

    private const val SEARCH_TEXT = "LOWER(note || ' ' || " +
        "COALESCE((SELECT c.name FROM categories c WHERE c.id = transactions.categoryId), '') || ' ' || " +
        ACCOUNT_LABEL + ")"

    fun summary(c: HistoryCriteria): SimpleSQLiteQuery = build(
        c,
        "SELECT COUNT(*) AS n, " +
            "COALESCE(SUM(CASE WHEN $IS_IN THEN amount ELSE 0 END), 0) AS income, " +
            "COALESCE(SUM(CASE WHEN $IS_OUT THEN amount ELSE 0 END), 0) AS expense " +
            "FROM transactions"
    )

    fun rows(c: HistoryCriteria, windowStart: Long?): SimpleSQLiteQuery = build(
        c,
        "SELECT * FROM transactions",
        extraFrom = windowStart,
        suffix = " ORDER BY dateMillis DESC"
    )

    fun boundary(c: HistoryCriteria, offset: Int): SimpleSQLiteQuery = build(
        c,
        "SELECT dateMillis FROM transactions",
        suffix = " ORDER BY dateMillis DESC LIMIT 1 OFFSET ${offset.coerceAtLeast(0)}"
    )

    fun ids(c: HistoryCriteria): SimpleSQLiteQuery = build(c, "SELECT id FROM transactions")

    private fun marks(count: Int): String = List(count) { "?" }.joinToString(",")

    private fun build(
        c: HistoryCriteria,
        select: String,
        extraFrom: Long? = null,
        suffix: String = ""
    ): SimpleSQLiteQuery {
        val where = ArrayList<String>()
        val args = ArrayList<Any>()
        where += "transferGroupId IS NULL"
        c.accountId?.let { where += "accountId = ?"; args += it }
        c.fromMillis?.let { where += "dateMillis >= ?"; args += it }
        c.toMillis?.let { where += "dateMillis < ?"; args += it }
        extraFrom?.let { where += "dateMillis >= ?"; args += it }
        c.kinds?.let {
            where += "(${FlowSql.KIND}) IN (${marks(it.size)})"
            args.addAll(it)
        }
        c.categoryIds?.let {
            where += "categoryId IN (${marks(it.size)})"
            args.addAll(it)
        }
        if (c.plainTypesOnly) where += "LOWER(type) IN ('income', 'expense')"
        when (c.direction) {
            HistoryDirection.ALL -> Unit
            HistoryDirection.IN -> where += IS_IN
            HistoryDirection.OUT -> where += IS_OUT
            HistoryDirection.INTERNAL -> where += INTERNAL_TYPE
        }
        if (c.text.isNotEmpty()) {
            where += "INSTR($SEARCH_TEXT, ?) > 0"
            args += c.text
        }
        val sql = select + " WHERE " + where.joinToString(" AND ") { "($it)" } + suffix
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }
}
