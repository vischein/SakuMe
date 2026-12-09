package com.sakume.personalfinance.data

enum class FlowKind {
    INCOME,
    EXPENSE,
    SAVED,
    WITHDRAWN,
    DEBT_RECEIVED,
    DEBT_PAID,
    TRANSFER,
    UNKNOWN
}

object FlowPolicy {
    const val DEBT_COUNTS_AS_ORDINARY = true
}

val FlowKind.countsAsIncome: Boolean
    get() = this == FlowKind.INCOME || (FlowPolicy.DEBT_COUNTS_AS_ORDINARY && this == FlowKind.DEBT_RECEIVED)

val FlowKind.countsAsExpense: Boolean
    get() = this == FlowKind.EXPENSE || (FlowPolicy.DEBT_COUNTS_AS_ORDINARY && this == FlowKind.DEBT_PAID)

fun classifyFlow(t: TransactionEntity): FlowKind {
    val type = t.type.lowercase()
    if (type == "transfer_in" || type == "transfer_out" || t.transferGroupId != null) return FlowKind.TRANSFER
    if (type != "income" && type != "expense") return FlowKind.UNKNOWN
    val isIncome = type == "income"
    if (t.feeAssetId != null) return if (isIncome) FlowKind.INCOME else FlowKind.EXPENSE
    if (t.investmentAssetId != null || t.categoryId == CategoryIds.INVESTASI || t.categoryId == CategoryIds.TABUNGAN) {
        return if (isIncome) FlowKind.WITHDRAWN else FlowKind.SAVED
    }
    if (t.debtId != null || t.categoryId == CategoryIds.UTANG) {
        return if (isIncome) FlowKind.DEBT_RECEIVED else FlowKind.DEBT_PAID
    }
    return if (isIncome) FlowKind.INCOME else FlowKind.EXPENSE
}

data class FlowSummary(
    val income: Long = 0L,
    val expense: Long = 0L,
    val saved: Long = 0L,
    val withdrawn: Long = 0L,
    val debtReceived: Long = 0L,
    val debtPaid: Long = 0L
) {
    val net: Long get() = income - expense

    val savedNet: Long get() = saved - withdrawn

    val savingsRate: Double? get() = if (income > 0L) net.toDouble() / income.toDouble() * 100.0 else null

    val savedShareOfIncome: Double? get() = if (income > 0L) saved.toDouble() / income.toDouble() * 100.0 else null

    val hasSavingsActivity: Boolean get() = saved > 0L || withdrawn > 0L
}

fun List<TransactionEntity>.summarizeFlow(startMillis: Long? = null, endMillis: Long? = null): FlowSummary {
    var income = 0L
    var expense = 0L
    var saved = 0L
    var withdrawn = 0L
    var debtReceived = 0L
    var debtPaid = 0L
    for (t in this) {
        if (startMillis != null && t.dateMillis < startMillis) continue
        if (endMillis != null && t.dateMillis >= endMillis) continue
        when (val kind = classifyFlow(t)) {
            FlowKind.INCOME -> income += t.amount
            FlowKind.EXPENSE -> expense += t.amount
            FlowKind.SAVED -> saved += t.amount
            FlowKind.WITHDRAWN -> withdrawn += t.amount
            FlowKind.DEBT_RECEIVED -> {
                debtReceived += t.amount
                if (kind.countsAsIncome) income += t.amount
            }
            FlowKind.DEBT_PAID -> {
                debtPaid += t.amount
                if (kind.countsAsExpense) expense += t.amount
            }
            FlowKind.TRANSFER, FlowKind.UNKNOWN -> Unit
        }
    }
    return FlowSummary(income, expense, saved, withdrawn, debtReceived, debtPaid)
}
