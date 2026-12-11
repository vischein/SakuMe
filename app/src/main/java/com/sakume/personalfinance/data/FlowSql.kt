package com.sakume.personalfinance.data

object FlowSql {
    const val KIND = "CASE " +
        "WHEN LOWER(type) IN ('transfer_in', 'transfer_out') OR transferGroupId IS NOT NULL THEN 'TRANSFER' " +
        "WHEN LOWER(type) NOT IN ('income', 'expense') THEN 'UNKNOWN' " +
        "WHEN feeAssetId IS NOT NULL THEN " +
        "CASE WHEN LOWER(type) = 'income' THEN 'INCOME' ELSE 'EXPENSE' END " +
        "WHEN investmentAssetId IS NOT NULL OR categoryId IN ('${CategoryIds.INVESTASI}', '${CategoryIds.TABUNGAN}') THEN " +
        "CASE WHEN LOWER(type) = 'income' THEN 'WITHDRAWN' ELSE 'SAVED' END " +
        "WHEN debtId IS NOT NULL OR categoryId = '${CategoryIds.UTANG}' THEN " +
        "CASE WHEN LOWER(type) = 'income' THEN 'DEBT_RECEIVED' ELSE 'DEBT_PAID' END " +
        "ELSE CASE WHEN LOWER(type) = 'income' THEN 'INCOME' ELSE 'EXPENSE' END END"
}

data class FlowKindTotal(
    val kind: String,
    val total: Long
)

data class CategoryUsageRow(
    val categoryId: String,
    val n: Int
)

data class AccountCountRow(
    val accountId: String,
    val n: Int
)

fun List<FlowKindTotal>.toFlowSummary(): FlowSummary {
    var income = 0L
    var expense = 0L
    var saved = 0L
    var withdrawn = 0L
    var debtReceived = 0L
    var debtPaid = 0L
    for (row in this) {
        val kind = FlowKind.entries.firstOrNull { it.name == row.kind } ?: continue
        when (kind) {
            FlowKind.INCOME -> income += row.total
            FlowKind.EXPENSE -> expense += row.total
            FlowKind.SAVED -> saved += row.total
            FlowKind.WITHDRAWN -> withdrawn += row.total
            FlowKind.DEBT_RECEIVED -> {
                debtReceived += row.total
                if (kind.countsAsIncome) income += row.total
            }
            FlowKind.DEBT_PAID -> {
                debtPaid += row.total
                if (kind.countsAsExpense) expense += row.total
            }
            FlowKind.TRANSFER, FlowKind.UNKNOWN -> Unit
        }
    }
    return FlowSummary(income, expense, saved, withdrawn, debtReceived, debtPaid)
}
