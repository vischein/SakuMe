package com.sakume.personalfinance.ui

import com.sakume.personalfinance.data.CategoryTotal
import com.sakume.personalfinance.data.FinanceRepository
import com.sakume.personalfinance.data.FlowKind
import com.sakume.personalfinance.data.FlowSummary
import com.sakume.personalfinance.data.TransactionEntity
import com.sakume.personalfinance.data.countsAsExpense
import com.sakume.personalfinance.data.countsAsIncome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val TOP_EXPENSE_COUNT = 5

data class AnalyticsRequest(
    val periodLabel: String,
    val start: Long,
    val end: Long,
    val previousStart: Long,
    val previousEnd: Long,
    val bucketStarts: List<Long>,
    val bucketUnit: String
)

class AnalyticsData(
    val request: AnalyticsRequest,
    val flow: FlowSummary,
    val previousFlow: FlowSummary,
    val outByCategory: List<CategoryTotal>,
    val inByCategory: List<CategoryTotal>,
    val spentByAccount: Map<String, Long>,
    val topExpenses: List<TransactionEntity>,
    val bucketTotals: List<Long>
) {
    val expenseCount: Int get() = outByCategory.sumOf { it.n }
}

fun analyticsData(repo: FinanceRepository, request: AnalyticsRequest): Flow<AnalyticsData> {
    val expenseKinds = FlowKind.entries.filter { it.countsAsExpense }.map { it.name }
    val incomeKinds = FlowKind.entries.filter { it.countsAsIncome }.map { it.name }
    return repo.flowSummary(request.start, request.end).map { flow ->
        val sums = LongArray(request.bucketStarts.size)
        repo.bucketTotals(expenseKinds, request.start, request.end, request.bucketStarts)
            .forEach { sums[it.bucket] = it.total }
        AnalyticsData(
            request = request,
            flow = flow,
            previousFlow = repo.flowSummary(request.previousStart, request.previousEnd).first(),
            outByCategory = repo.categoryTotals(expenseKinds, request.start, request.end),
            inByCategory = repo.categoryTotals(incomeKinds, request.start, request.end),
            spentByAccount = repo.accountTotals(expenseKinds, request.start, request.end),
            topExpenses = repo.largestTransactions(expenseKinds, request.start, request.end, TOP_EXPENSE_COUNT),
            bucketTotals = sums.toList()
        )
    }
}
