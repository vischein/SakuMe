package com.sakume.personalfinance.ui

import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.CategoryEntity
import com.sakume.personalfinance.data.FinanceRepository
import com.sakume.personalfinance.data.FlowKind
import com.sakume.personalfinance.data.HistoryCriteria
import com.sakume.personalfinance.data.HistoryDirection
import com.sakume.personalfinance.data.HistorySummaryRow
import com.sakume.personalfinance.data.TransactionEntity
import com.sakume.personalfinance.data.countsAsExpense
import com.sakume.personalfinance.data.countsAsIncome
import com.sakume.personalfinance.ui.screens.HistoryFilter
import com.sakume.personalfinance.ui.screens.matches
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

const val HISTORY_PAGE_SIZE = 100

enum class HistoryType(val label: String, val direction: HistoryDirection) {
    ALL("Semua", HistoryDirection.ALL),
    IN("Masuk", HistoryDirection.IN),
    OUT("Keluar", HistoryDirection.OUT),
    INTERNAL("Transfer", HistoryDirection.INTERNAL)
}

class HistoryEntry(
    val t: TransactionEntity,
    val accountLabel: String,
    val internal: Boolean,
    val search: String
) {
    val isIncome: Boolean get() = t.type.equals("income", true)
}

data class HistoryRequest(
    val base: HistoryFilter? = null,
    val accountId: String? = null,
    val periodStart: Long? = null,
    val periodEnd: Long? = null,
    val type: HistoryType = HistoryType.ALL,
    val text: String = ""
)

class HistoryContent(
    val request: HistoryRequest,
    val entries: List<HistoryEntry>,
    val count: Int,
    val income: Long,
    val expense: Long,
    val loadedRows: Int,
    val hasMore: Boolean,
    val noData: Boolean
)

private class HistoryInputs(
    val summary: HistorySummaryRow,
    val transfers: List<TransactionEntity>,
    val accounts: List<AccountEntity>,
    val categories: Map<String, CategoryEntity>
)

private fun HistoryRequest.baseCriteria(): HistoryCriteria {
    val kinds = base?.type?.lowercase()?.let { type ->
        FlowKind.entries.filter { kind ->
            when (type) {
                "income" -> kind.countsAsIncome
                "expense" -> kind.countsAsExpense
                "saved" -> kind == FlowKind.SAVED
                "withdrawn" -> kind == FlowKind.WITHDRAWN
                else -> false
            }
        }.map { it.name }
    }
    return HistoryCriteria(
        accountId = accountId,
        kinds = kinds,
        categoryIds = base?.categories,
        plainTypesOnly = base != null && base.type == null && base.categories != null,
        fromMillis = base?.startMillis,
        toMillis = base?.endMillis
    )
}

private fun HistoryRequest.criteria(): HistoryCriteria {
    val all = baseCriteria()
    return all.copy(
        fromMillis = listOfNotNull(all.fromMillis, periodStart).maxOrNull(),
        toMillis = listOfNotNull(all.toMillis, periodEnd).minOrNull(),
        direction = type.direction,
        text = text.trim().lowercase()
    )
}

private fun HistoryInputs.baseTransferEntries(request: HistoryRequest): List<HistoryEntry> {
    val base = request.base
    val groups = transfers
        .filter { (request.accountId == null || it.accountId == request.accountId) && (base == null || base.matches(it)) }
        .mapTo(HashSet()) { it.transferGroupId }
    if (groups.isEmpty()) return emptyList()
    return historyEntries(
        buildDisplayTransactions(transfers.filter { it.transferGroupId in groups }, accounts),
        accounts,
        categories
    )
}

private fun HistoryInputs.transferEntries(request: HistoryRequest): List<HistoryEntry> {
    val start = request.periodStart
    val end = request.periodEnd
    val q = request.text.trim().lowercase()
    return baseTransferEntries(request).filter { e ->
        (start == null || e.t.dateMillis >= start) &&
            (end == null || e.t.dateMillis < end) &&
            (request.type == HistoryType.ALL || request.type == HistoryType.INTERNAL) &&
            (q.isEmpty() || e.search.contains(q))
    }
}

private fun historyEntries(
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    categories: Map<String, CategoryEntity>
): List<HistoryEntry> = transactions.map { t ->
    val label = transactionAccountLabel(t, accounts)
    HistoryEntry(
        t = t,
        accountLabel = label,
        internal = t.transferGroupId != null || t.type.startsWith("transfer", true),
        search = "${t.note} ${categories[t.categoryId]?.name.orEmpty()} $label".lowercase()
    )
}

private fun historyInputs(repo: FinanceRepository, criteria: HistoryCriteria): Flow<HistoryInputs> =
    combine(
        repo.historySummary(criteria),
        repo.transferRows,
        repo.accounts,
        repo.categories
    ) { summary, transfers, accounts, categories ->
        HistoryInputs(summary, transfers, accounts, categories.associateBy { it.id })
    }

fun historyContent(repo: FinanceRepository, request: HistoryRequest, limit: Int): Flow<HistoryContent> {
    val criteria = request.criteria()
    return historyInputs(repo, criteria).map { inputs ->
        val boundary = if (inputs.summary.n > limit) repo.historyBoundary(criteria, limit - 1) else null
        val windowStart = boundary?.let { startOfDayMillis(it) }
        val rows = repo.historyRows(criteria, windowStart)
        val hasMore = rows.size < inputs.summary.n
        val transfers = inputs.transferEntries(request)
        val loadedTransfers = if (hasMore && windowStart != null) {
            transfers.filter { it.t.dateMillis >= windowStart }
        } else {
            transfers
        }
        val entries = (historyEntries(rows, inputs.accounts, inputs.categories) + loadedTransfers)
            .sortedByDescending { it.t.dateMillis }
        val count = inputs.summary.n + transfers.size
        val noData = count == 0 && request.base == null &&
            repo.historySummary(request.baseCriteria()).first().n == 0 &&
            inputs.baseTransferEntries(request).isEmpty()
        HistoryContent(
            request = request,
            entries = entries,
            count = count,
            income = inputs.summary.income,
            expense = inputs.summary.expense,
            loadedRows = rows.size,
            hasMore = hasMore,
            noData = noData
        )
    }
}

fun historyMatchingIds(repo: FinanceRepository, request: HistoryRequest): Flow<Pair<HistoryRequest, Set<String>>> {
    val criteria = request.criteria()
    return historyInputs(repo, criteria).map { inputs ->
        val ids = HashSet(repo.historyIds(criteria))
        inputs.transferEntries(request).forEach { ids.add(it.t.id) }
        request to ids
    }
}
