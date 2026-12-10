package com.sakume.personalfinance.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.sakume.personalfinance.ui.theme.Accent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.FlowSummary
import com.sakume.personalfinance.data.classifyFlow
import com.sakume.personalfinance.data.countsAsExpense
import com.sakume.personalfinance.data.countsAsIncome
import com.sakume.personalfinance.data.summarizeFlow
import com.sakume.personalfinance.ui.FinanceViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.BillEntity
import com.sakume.personalfinance.data.DebtEntity
import com.sakume.personalfinance.data.TransactionEntity
import com.sakume.personalfinance.data.creditOwedTotal
import com.sakume.personalfinance.ui.components.ActionChip
import com.sakume.personalfinance.ui.components.EmptyHint
import com.sakume.personalfinance.ui.components.SegmentedChips
import com.sakume.personalfinance.ui.daysUntilDue
import com.sakume.personalfinance.ui.displayCategory
import com.sakume.personalfinance.ui.LocalCategories
import com.sakume.personalfinance.ui.categoryColor
import com.sakume.personalfinance.data.CategoryEntity
import com.sakume.personalfinance.ui.formatDate
import com.sakume.personalfinance.ui.monthLabel
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Credit
import com.sakume.personalfinance.ui.theme.Green
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Panel
import com.sakume.personalfinance.ui.theme.Paper
import com.sakume.personalfinance.ui.theme.Red
import com.sakume.personalfinance.ui.theme.RedSoft
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt
import com.sakume.personalfinance.ui.components.LocalBottomBarInset
import com.sakume.personalfinance.ui.theme.SakuSp
import com.sakume.personalfinance.ui.theme.RedOnDark

private val HeroMuted = Color(0xFFAEAEB2)
private val HeroLoss = Color(0xFFFF6B63)
private val LineColor = Color(0xFFF0F0F2)
private val BarIdle = Color(0xFFD9D9DE)
private val SliceRest = Color(0xFFC7C7CC)

private data class PeriodRange(val start: Long, val end: Long, val label: String)

private fun calendarStartOfDay(cal: Calendar): Calendar = cal.apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

private fun periodRanges(): List<PeriodRange> {
    val now = Calendar.getInstance()
    val thisMonthStart = calendarStartOfDay(Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
    }).timeInMillis
    val nextMonthStart = calendarStartOfDay(Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, 1)
    }).timeInMillis
    val lastMonthStart = calendarStartOfDay(Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, -1)
    }).timeInMillis
    val threeMonthsStart = calendarStartOfDay(Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, -2)
    }).timeInMillis
    val yearStart = calendarStartOfDay(Calendar.getInstance().apply {
        set(Calendar.DAY_OF_YEAR, 1)
    }).timeInMillis
    return listOf(
        PeriodRange(thisMonthStart, nextMonthStart, "Bulan ini"),
        PeriodRange(lastMonthStart, thisMonthStart, "Bulan lalu"),
        PeriodRange(threeMonthsStart, nextMonthStart, "3 bulan"),
        PeriodRange(yearStart, nextMonthStart, "Tahun ini")
    )
}

private fun previousRange(current: PeriodRange): PeriodRange {
    val duration = (current.end - current.start).coerceAtLeast(1L)
    return PeriodRange(current.start - duration, current.start, "Sebelumnya")
}

private fun daysInRange(start: Long, end: Long): Int {
    val days = ((end - start) / 86_400_000L).toInt().coerceAtLeast(1)
    val todayEnd = calendarStartOfDay(Calendar.getInstance()).timeInMillis + 86_400_000L
    val effectiveEnd = minOf(end, todayEnd)
    return ((effectiveEnd - start) / 86_400_000L).toInt().coerceAtLeast(1)
}

private data class SpendBucket(val startMillis: Long, val amount: Long, val endMillis: Long)

private data class SpendSeries(val buckets: List<SpendBucket>, val unit: String)

private data class Slice(val label: String, val amount: Long, val color: Color, val categories: Set<String> = emptySet())

private fun buildSpendSeries(expenses: List<TransactionEntity>, period: PeriodRange): SpendSeries {
    val spanDays = (period.end - period.start) / 86_400_000L
    val (field, step, unit) = when {
        spanDays <= 32L -> Triple(Calendar.DAY_OF_MONTH, 1, "harian")
        spanDays <= 100L -> Triple(Calendar.DAY_OF_MONTH, 7, "mingguan")
        else -> Triple(Calendar.MONTH, 1, "bulanan")
    }
    val limit = minOf(period.end, calendarStartOfDay(Calendar.getInstance()).timeInMillis + 86_400_000L)
    val starts = ArrayList<Long>()
    val cal = Calendar.getInstance().apply { timeInMillis = period.start }
    while (cal.timeInMillis < limit) {
        starts.add(cal.timeInMillis)
        cal.add(field, step)
    }
    if (starts.isEmpty()) starts.add(period.start)
    val sums = LongArray(starts.size)
    expenses.forEach { t ->
        val idx = starts.indexOfLast { it <= t.dateMillis }.coerceAtLeast(0)
        sums[idx] += t.amount
    }
    
    return SpendSeries(
        starts.mapIndexed { i, start -> SpendBucket(start, sums[i], starts.getOrNull(i + 1) ?: period.end) },
        unit
    )
}

private fun bucketLabel(ms: Long, unit: String): String {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    val months = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    val month = months[c.get(Calendar.MONTH)]
    return if (unit == "bulanan") month else "${c.get(Calendar.DAY_OF_MONTH)} $month"
}

private fun toSlices(entries: List<Map.Entry<String, Long>>, byId: Map<String, CategoryEntity>, maxShown: Int = 5): List<Slice> {
    val shown = entries.take(maxShown).map { e ->
        val c = byId[e.key]
        Slice(c?.name ?: "Lainnya", e.value, categoryColor(c), setOf(e.key))
    }
    val rest = entries.drop(maxShown)
    return if (rest.isEmpty()) shown
    else shown + Slice("Lainnya (${rest.size})", rest.sumOf { it.value }, SliceRest, rest.map { it.key }.toSet())
}

private fun Modifier.tappable(label: String, onClick: () -> Unit): Modifier =
    this
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)

@Composable
private fun RowChevron(tint: Color = Muted) {
    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
}

private fun dayRange(millis: Long): Pair<Long, Long> {
    val cal = calendarStartOfDay(Calendar.getInstance().apply { timeInMillis = millis })
    val start = cal.timeInMillis
    cal.add(Calendar.DAY_OF_MONTH, 1)
    return start to cal.timeInMillis
}

@Composable
fun AnalyticsRoute(
    vm: FinanceViewModel,
    accounts: List<AccountEntity>,
    bills: List<BillEntity> = emptyList(),
    debts: List<DebtEntity> = emptyList(),
    onManageAccounts: () -> Unit = {},
    onOpenHistory: (HistoryFilter) -> Unit = {},
    onOpenDebts: (String) -> Unit = {},
    periodIndex: Int? = null,
    onPeriodIndexChange: (Int) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    val tx by vm.transactions.collectAsStateWithLifecycle()
    AnalyticsScreen(
        accounts = accounts,
        tx = tx,
        bills = bills,
        debts = debts,
        onManageAccounts = onManageAccounts,
        onOpenHistory = onOpenHistory,
        onOpenDebts = onOpenDebts,
        periodIndex = periodIndex,
        onPeriodIndexChange = onPeriodIndexChange,
        listState = listState
    )
}

@Composable
fun AnalyticsScreen(
    accounts: List<AccountEntity>,
    tx: List<TransactionEntity>,
    bills: List<BillEntity> = emptyList(),
    debts: List<DebtEntity> = emptyList(),
    onManageAccounts: () -> Unit = {},
    onOpenHistory: (HistoryFilter) -> Unit = {},
    onOpenDebts: (String) -> Unit = {},
    periodIndex: Int? = null,
    onPeriodIndexChange: (Int) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    val categoriesById = LocalCategories.current
    val periods = remember { periodRanges() }
    
    var localPeriodIndex by remember { mutableStateOf(0) }
    val selectedPeriod = (periodIndex ?: localPeriodIndex).coerceIn(0, periods.lastIndex)
    val period = periods[selectedPeriod]
    val prev = remember(period) { previousRange(period) }

    val inPeriod = remember(tx, period) {
        tx.filter { it.dateMillis >= period.start && it.dateMillis < period.end }
    }
    val inPrev = remember(tx, prev) {
        tx.filter { it.dateMillis >= prev.start && it.dateMillis < prev.end }
    }

    val expenses = remember(inPeriod) { inPeriod.filter { classifyFlow(it).countsAsExpense } }
    val incomes = remember(inPeriod) { inPeriod.filter { classifyFlow(it).countsAsIncome } }
    val prevExpenses = remember(inPrev) { inPrev.filter { classifyFlow(it).countsAsExpense } }
    val prevIncomes = remember(inPrev) { inPrev.filter { classifyFlow(it).countsAsIncome } }
    val flow = remember(inPeriod) { inPeriod.summarizeFlow() }

    val totalOut = expenses.sumOf { it.amount }
    val totalIn = incomes.sumOf { it.amount }
    val net = totalIn - totalOut
    val prevOut = prevExpenses.sumOf { it.amount }
    val prevIn = prevIncomes.sumOf { it.amount }
    val days = daysInRange(period.start, period.end)
    val dailyAvg = if (days > 0) totalOut / days else 0L
    val savingsRate = flow.savingsRate

    val outByCategory = remember(expenses) {
        expenses.groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
    }
    val inByCategory = remember(incomes) {
        incomes.groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
    }
    val spentByAccount = remember(expenses) {
        expenses.groupBy { it.accountId }.mapValues { (_, list) -> list.sumOf { it.amount } }
    }
    val topExpenses = remember(expenses) {
        expenses.sortedByDescending { it.amount }.take(5)
    }
    val series = remember(expenses, period) { buildSpendSeries(expenses, period) }

    val billsPaid = remember(bills, period) {
        bills.filter { it.isPaid && (it.paidAtMillis ?: 0L) in period.start until period.end }
    }
    val billsPaidTotal = billsPaid.sumOf { it.amount }
    val debtPaid = remember(debts, period) {
        debts.filter {
            val paidAt = it.paidAtMillis
            paidAt != null && paidAt >= period.start && paidAt < period.end && it.paidAmount > 0
        }
    }
    val debtPaidTotal = debtPaid.sumOf { it.paidAmount.coerceAtMost(it.amount) }
    val activeDebts = remember(debts) { debts.filter { !it.isPaid && it.remaining > 0L } }
    val piutangLeft = activeDebts.filter { it.type == "piutang" }.sumOf { it.remaining }
    val utangLeft = activeDebts.filter { it.type == "utang" }.sumOf { it.remaining }
    val overdueCount = activeDebts.count { d -> d.dueDateMillis?.let { daysUntilDue(it) < 0 } == true }

    val outChangePct = if (prevOut > 0) {
        ((totalOut - prevOut).toDouble() / prevOut.toDouble() * 100.0)
    } else if (totalOut > 0) 100.0 else 0.0
    val inChangePct = if (prevIn > 0) {
        ((totalIn - prevIn).toDouble() / prevIn.toDouble() * 100.0)
    } else if (totalIn > 0) 100.0 else 0.0

    val insight = remember(totalOut, totalIn, outByCategory, dailyAvg, outChangePct, savingsRate, flow) {
        buildInsight(
            totalIn = totalIn,
            totalOut = totalOut,
            topCategory = outByCategory.firstOrNull()?.key?.let { categoriesById[it]?.name ?: "Lainnya" },
            topCategoryAmount = outByCategory.firstOrNull()?.value ?: 0L,
            dailyAvg = dailyAvg,
            outChangePct = outChangePct,
            savingsRate = savingsRate,
            flow = flow
        )
    }


    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Analisis", fontSize = SakuSp.HeadlineLarge, fontWeight = FontWeight.Bold, color = Ink)
                    Text(
                        monthLabel(period.start).replaceFirstChar { it.uppercase() },
                        color = Muted,
                        fontSize = SakuSp.Label
                    )
                }
                ActionChip(
                    label = "Kelola rekening",
                    onClick = onManageAccounts,
                    icon = Icons.Filled.AccountBalanceWallet,
                    contentDescription = "Kelola rekening"
                )
            }
        }

        item {
            SegmentedChips(
                options = periods.map { it.label },
                selectedIndex = selectedPeriod,
                onSelect = {
                    localPeriodIndex = it
                    onPeriodIndexChange(it)
                }
            )
        }

        item {
            NetHero(
                periodLabel = period.label.lowercase(),
                net = net,
                totalIn = totalIn,
                totalOut = totalOut,
                inChangePct = inChangePct,
                outChangePct = outChangePct,
                savingsRate = savingsRate,
                insight = insight,
                onOpenIn = {
                    onOpenHistory(
                        HistoryFilter(
                            type = "income",
                            startMillis = period.start,
                            endMillis = period.end,
                            title = "Semua pemasukan · ${period.label}"
                        )
                    )
                },
                onOpenOut = {
                    onOpenHistory(
                        HistoryFilter(
                            type = "expense",
                            startMillis = period.start,
                            endMillis = period.end,
                            title = "Semua pengeluaran · ${period.label}"
                        )
                    )
                }
            )
        }

        if (flow.hasSavingsActivity) {
            item {
                SavingsCard(
                    flow = flow,
                    onOpenSaved = {
                        onOpenHistory(
                            HistoryFilter(
                                type = "saved",
                                startMillis = period.start,
                                endMillis = period.end,
                                title = "Ditabung/diinvestasikan · ${period.label}"
                            )
                        )
                    },
                    onOpenWithdrawn = {
                        onOpenHistory(
                            HistoryFilter(
                                type = "withdrawn",
                                startMillis = period.start,
                                endMillis = period.end,
                                title = "Dicairkan · ${period.label}"
                            )
                        )
                    }
                )
            }
        }

        item {
            if (totalOut == 0L) {
                EmptyHint("Belum ada pengeluaran di periode ini.")
            } else {
                SpendTrendCard(
                    series = series,
                    dailyAvg = dailyAvg,
                    transactionCount = expenses.size,
                    onBarClick = { b ->
                        val label = bucketLabel(b.startMillis, series.unit)
                        val title = when (series.unit) {
                            "mingguan" -> "Pengeluaran · minggu $label"
                            "bulanan" -> "Pengeluaran · $label"
                            else -> "Pengeluaran · $label"
                        }
                        onOpenHistory(
                            HistoryFilter(
                                type = "expense",
                                startMillis = b.startMillis,
                                endMillis = b.endMillis,
                                title = title
                            )
                        )
                    }
                )
            }
        }

        if (outByCategory.isNotEmpty()) {
            item {
                CompositionCard(
                    title = "Pengeluaran per kategori",
                    total = totalOut,
                    slices = toSlices(outByCategory, categoriesById),
                    onSliceClick = { sl ->
                        onOpenHistory(
                            HistoryFilter(
                                type = "expense",
                                categories = sl.categories,
                                startMillis = period.start,
                                endMillis = period.end,
                                title = "${sl.label} · ${period.label}"
                            )
                        )
                    }
                )
            }
        }

        if (topExpenses.isNotEmpty()) {
            item {
                TopExpensesCard(topExpenses) { t ->
                    val (dayStart, dayEnd) = dayRange(t.dateMillis)
                    onOpenHistory(
                        HistoryFilter(
                            type = "expense",
                            startMillis = dayStart,
                            endMillis = dayEnd,
                            title = "Pengeluaran · ${formatDate(t.dateMillis)}"
                        )
                    )
                }
            }
        }

        if (inByCategory.isNotEmpty()) {
            item {
                CompositionCard(
                    title = "Pemasukan per kategori",
                    total = totalIn,
                    slices = toSlices(inByCategory, categoriesById),
                    onSliceClick = { sl ->
                        onOpenHistory(
                            HistoryFilter(
                                type = "income",
                                categories = sl.categories,
                                startMillis = period.start,
                                endMillis = period.end,
                                title = "${sl.label} · ${period.label}"
                            )
                        )
                    }
                )
            }
        }

        item {
            AccountsCard(accounts, spentByAccount) { a ->
                onOpenHistory(
                    HistoryFilter(
                        startMillis = period.start,
                        endMillis = period.end,
                        accountId = a.id,
                        title = "${a.name} · ${period.label}"
                    )
                )
            }
        }

        if (activeDebts.isNotEmpty() || billsPaidTotal > 0L || debtPaidTotal > 0L) {
            item {
                ObligationsCard(
                    piutangLeft = piutangLeft,
                    utangLeft = utangLeft,
                    overdueCount = overdueCount,
                    billsPaidCount = billsPaid.size,
                    billsPaidTotal = billsPaidTotal,
                    debtPaidTotal = debtPaidTotal,
                    onOpenPiutang = { onOpenDebts("Piutang") },
                    onOpenUtang = { onOpenDebts("Utang") }
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

private fun buildInsight(
    totalIn: Long,
    totalOut: Long,
    topCategory: String?,
    topCategoryAmount: Long,
    dailyAvg: Long,
    outChangePct: Double,
    savingsRate: Double?,
    flow: FlowSummary
): String {
    val parts = mutableListOf<String>()
    if (totalOut == 0L && totalIn == 0L) {
        return "Belum ada transaksi di periode ini. Catat pemasukan & pengeluaran agar insight muncul."
    }
    if (topCategory != null && totalOut > 0) {
        val pct = (topCategoryAmount.toDouble() / totalOut * 100).roundToInt()
        parts.add("Kategori terbesar: $topCategory (${pct}% pengeluaran).")
    }
    when {
        outChangePct > 15 -> parts.add("Pengeluaran naik ${outChangePct.roundToInt()}% dibanding periode sebelumnya.")
        outChangePct < -15 -> parts.add("Pengeluaran turun ${abs(outChangePct).roundToInt()}% — bagus!")
        totalOut > 0 -> parts.add("Pengeluaran relatif stabil vs periode sebelumnya.")
    }
    if (dailyAvg > 0) parts.add("Rata-rata belanja ${rupiah(dailyAvg)}/hari.")
    if (savingsRate != null) {
        val rate = savingsRate.roundToInt()
        when {
            savingsRate < 0 && flow.withdrawn > 0L -> parts.add("Pengeluaran melebihi pemasukan; selisihnya sebagian ditutup dari pencairan tabungan/investasi.")
            savingsRate < 0 -> parts.add("Periode ini defisit — cek kategori yang bisa dipangkas.")
            savingsRate >= 20 -> parts.add("Kamu menabung $rate% dari pemasukan, di atas target 20%.")
            else -> parts.add("Kamu menabung $rate% dari pemasukan; targetnya 20% atau lebih.")
        }
    }
    if (flow.saved > 0L) parts.add("Ditabung/diinvestasikan ${rupiah(flow.saved)}.")
    return parts.joinToString(" ")
}

@Composable
private fun NetHero(
    periodLabel: String,
    net: Long,
    totalIn: Long,
    totalOut: Long,
    inChangePct: Double,
    outChangePct: Double,
    savingsRate: Double?,
    insight: String,
    onOpenIn: () -> Unit = {},
    onOpenOut: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Ink)
            .padding(20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Netto $periodLabel", color = HeroMuted, fontSize = SakuSp.Label)
            if (savingsRate != null) {
                Text(
                    "Tabungan ${"%.0f".format(savingsRate)}%",
                    color = if (savingsRate >= 20) Green else if (savingsRate >= 0) Color.White else HeroLoss,
                    fontSize = SakuSp.Caption,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Panel)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            rupiah(net),
            color = if (net >= 0) Color.White else HeroLoss,
            fontSize = SakuSp.Display,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Panel)
        ) {
            if (totalIn > 0L) {
                Box(Modifier.weight(totalIn.toFloat()).fillMaxHeight().background(Green))
            }
            if (totalIn > 0L && totalOut > 0L) Spacer(Modifier.width(2.dp))
            if (totalOut > 0L) {
                Box(Modifier.weight(totalOut.toFloat()).fillMaxHeight().background(RedOnDark))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            HeroFlow(
                label = "Masuk",
                value = totalIn,
                changePct = inChangePct,
                positiveIsGood = true,
                dot = Green,
                modifier = Modifier.weight(1f),
                onClick = if (totalIn > 0L) onOpenIn else null,
                onClickLabel = "Lihat semua pemasukan"
            )
            HeroFlow(
                label = "Keluar",
                value = totalOut,
                changePct = outChangePct,
                positiveIsGood = false,
                dot = RedOnDark,
                modifier = Modifier.weight(1f),
                onClick = if (totalOut > 0L) onOpenOut else null,
                onClickLabel = "Lihat semua pengeluaran"
            )
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Panel))
        Spacer(Modifier.height(12.dp))
        Text(insight, color = Color(0xFFE5E5EA), fontSize = SakuSp.Label, lineHeight = 18.sp)
    }
}

@Composable
private fun HeroFlow(
    label: String,
    value: Long,
    changePct: Double,
    positiveIsGood: Boolean,
    dot: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String = ""
) {
    val isUp = changePct >= 0
    val good = if (positiveIsGood) isUp else !isUp
    Column(
        if (onClick != null) modifier.tappable(onClickLabel, onClick).padding(vertical = 2.dp) else modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(label, color = HeroMuted, fontSize = SakuSp.Caption)
            if (onClick != null) {
                Spacer(Modifier.width(2.dp))
                RowChevron(HeroMuted)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            rupiah(value),
            color = Color.White,
            fontSize = SakuSp.BodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (value > 0L || changePct != 0.0) {
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (isUp) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                    null,
                    tint = if (good) Green else RedOnDark,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "${if (isUp) "+" else ""}${changePct.roundToInt()}% vs lalu",
                    color = if (good) Green else RedOnDark,
                    fontSize = SakuSp.Caption,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun SpendTrendCard(
    series: SpendSeries,
    dailyAvg: Long,
    transactionCount: Int,
    onBarClick: ((SpendBucket) -> Unit)? = null
) {
    var flashIndex by remember { mutableStateOf(-1) }
    val scope = rememberCoroutineScope()
    val max = series.buckets.maxOfOrNull { it.amount } ?: 0L
    val peakIndex = if (max > 0L) series.buckets.indexOfFirst { it.amount == max } else -1
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pengeluaran ${series.unit}", fontWeight = FontWeight.Bold, fontSize = SakuSp.BodyLarge, color = Ink)
            if (peakIndex >= 0) {
                Text(
                    "Tertinggi ${bucketLabel(series.buckets[peakIndex].startMillis, series.unit)} · ${rupiah(max)}",
                    color = Muted,
                    fontSize = SakuSp.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(96.dp),
            horizontalArrangement = Arrangement.spacedBy(if (series.buckets.size > 20) 2.dp else 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            series.buckets.forEachIndexed { i, b ->
                val fraction = if (max > 0L) (b.amount.toFloat() / max.toFloat()).coerceIn(0.04f, 1f) else 0.04f
                val label = bucketLabel(b.startMillis, series.unit)
                TrendBar(
                    modifier = Modifier.weight(1f),
                    fraction = fraction,
                    baseColor = if (i == peakIndex) Ink else BarIdle,
                    flashing = flashIndex == i,
                    onClickLabel = "Lihat pengeluaran $label",
                    description = "$label, ${rupiah(b.amount)}",
                    onClick = if (onBarClick != null && b.amount > 0L) {
                        {
                            flashIndex = i
                            scope.launch {
                                delay(160) 
                                onBarClick(b)
                            }
                        }
                    } else null
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(bucketLabel(series.buckets.first().startMillis, series.unit), color = Muted, fontSize = SakuSp.Caption)
            if (series.buckets.size > 1) {
                Text(bucketLabel(series.buckets.last().startMillis, series.unit), color = Muted, fontSize = SakuSp.Caption)
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(LineColor))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            StatCell("Rata-rata / hari", rupiah(dailyAvg), Ink, Modifier.weight(1f))
            StatCell("Transaksi keluar", transactionCount.toString(), Ink, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TrendBar(
    modifier: Modifier,
    fraction: Float,
    baseColor: Color,
    flashing: Boolean,
    onClickLabel: String,
    description: String,
    onClick: (() -> Unit)?
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val color by animateColorAsState(
        if (pressed || flashing) Accent else baseColor,
        tween(150),
        label = "trendBar"
    )
    Box(
        modifier
            .fillMaxHeight()
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(
                            interactionSource = source,
                            indication = null,
                            onClickLabel = onClickLabel,
                            role = Role.Button,
                            onClick = onClick
                        )
                        .semantics { contentDescription = description }
                } else Modifier
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction)
                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                .background(color)
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String = ""
) {
    Column(if (onClick != null) modifier.tappable(onClickLabel, onClick).padding(vertical = 2.dp) else modifier) {
        Text(label, color = Muted, fontSize = SakuSp.Caption)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                value,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                fontSize = SakuSp.BodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (onClick != null) {
                Spacer(Modifier.width(2.dp))
                RowChevron()
            }
        }
    }
}

@Composable
private fun CompositionCard(
    title: String,
    total: Long,
    slices: List<Slice>,
    onSliceClick: ((Slice) -> Unit)? = null
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.BodyLarge, color = Ink)
            Text(rupiah(total), color = Muted, fontSize = SakuSp.Label)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
        ) {
            slices.forEachIndexed { i, s ->
                if (i > 0) Spacer(Modifier.width(2.dp))
                Box(
                    Modifier
                        .weight(s.amount.toFloat().coerceAtLeast(1f))
                        .fillMaxHeight()
                        .background(s.color)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(if (onSliceClick != null) 2.dp else 10.dp)) {
            slices.forEach { s ->
                val pct = if (total > 0L) s.amount.toDouble() / total.toDouble() * 100.0 else 0.0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (onSliceClick != null) {
                                Modifier
                                    .tappable("Lihat transaksi ${s.label}") { onSliceClick(s) }
                                    .padding(vertical = 4.dp)
                            } else Modifier
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(10.dp).background(s.color, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        s.label,
                        color = Ink,
                        fontWeight = FontWeight.Medium,
                        fontSize = SakuSp.Label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(rupiah(s.amount), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = SakuSp.Label)
                    Text(
                        "${pct.roundToInt()}%",
                        color = Muted,
                        fontSize = SakuSp.Caption,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(40.dp)
                    )
                    if (onSliceClick != null) RowChevron()
                }
            }
        }
    }
}

@Composable
private fun TopExpensesCard(items: List<TransactionEntity>, onItemClick: (TransactionEntity) -> Unit = {}) {
    val maxAmount = (items.firstOrNull()?.amount ?: 1L).coerceAtLeast(1L)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Text("Pengeluaran terbesar", fontWeight = FontWeight.Bold, fontSize = SakuSp.BodyLarge, color = Ink)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { t ->
                Column(
                    Modifier
                        .tappable("Lihat pengeluaran tanggal ${formatDate(t.dateMillis)}") { onItemClick(t) }
                        .padding(vertical = 2.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                displayCategory(t.note.ifBlank { LocalCategories.current[t.categoryId]?.name ?: "Pengeluaran" }),
                                fontWeight = FontWeight.Medium,
                                color = Ink,
                                fontSize = SakuSp.Body,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(formatDate(t.dateMillis), color = Muted, fontSize = SakuSp.Caption)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(rupiah(t.amount), color = Red, fontWeight = FontWeight.SemiBold, fontSize = SakuSp.Label)
                        RowChevron()
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (t.amount.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = Red,
                        trackColor = RedSoft
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsCard(
    flow: FlowSummary,
    onOpenSaved: () -> Unit,
    onOpenWithdrawn: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Text("Ditabung/diinvestasikan", fontWeight = FontWeight.Bold, fontSize = SakuSp.BodyLarge, color = Ink)
        Spacer(Modifier.height(2.dp))
        Text(
            "Bukan pengeluaran: uang pindah dari rekening ke aset.",
            color = Muted,
            fontSize = SakuSp.Caption
        )
        Spacer(Modifier.height(8.dp))
        SavingsRow(
            label = "Ditabung/diinvestasikan",
            value = rupiah(flow.saved),
            onClick = if (flow.saved > 0L) onOpenSaved else null,
            clickLabel = "Lihat semua setoran"
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(LineColor))
        SavingsRow(
            label = "Dicairkan",
            value = rupiah(flow.withdrawn),
            onClick = if (flow.withdrawn > 0L) onOpenWithdrawn else null,
            clickLabel = "Lihat semua pencairan"
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(LineColor))
        SavingsRow(
            label = "Bersih ditabung",
            value = (if (flow.savedNet < 0) "−" else "") + rupiah(abs(flow.savedNet)),
            bold = true
        )
        flow.savedShareOfIncome?.let { share ->
            Spacer(Modifier.height(6.dp))
            Text("${share.roundToInt()}% dari pemasukan periode ini", color = Muted, fontSize = SakuSp.Caption)
        }
    }
}

@Composable
private fun SavingsRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    clickLabel: String = "",
    bold: Boolean = false
) {
    val base = Modifier.fillMaxWidth()
    Row(
        (if (onClick != null) base.tappable(clickLabel) { onClick() } else base).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Ink, fontSize = SakuSp.Body, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
        Text(value, color = Ink, fontSize = SakuSp.Body, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
    }
}

@Composable
private fun AccountsCard(
    accounts: List<AccountEntity>,
    spentByAccount: Map<String, Long>,
    onAccountClick: (AccountEntity) -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Text("Rekening", fontWeight = FontWeight.Bold, fontSize = SakuSp.BodyLarge, color = Ink)
        Spacer(Modifier.height(8.dp))
        if (accounts.isEmpty()) {
            Text("Belum ada rekening.", color = Muted, fontSize = SakuSp.Label)
            return@Column
        }
        accounts.sortedByDescending { it.balance }.forEachIndexed { i, a ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(LineColor))
            val spent = spentByAccount[a.id] ?: 0L
            Row(
                Modifier
                    .fillMaxWidth()
                    .tappable("Lihat histori rekening ${a.name}") { onAccountClick(a) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .background(Color(0xFFF0F0F0), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, null, tint = Ink, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        a.name,
                        fontWeight = FontWeight.Medium,
                        color = Ink,
                        fontSize = SakuSp.Body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (spent > 0L) "Keluar ${rupiah(spent)} periode ini" else "Tidak ada pengeluaran",
                        color = Muted,
                        fontSize = SakuSp.Caption
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(rupiah(a.balance), color = if (a.isCredit) Credit else Ink, fontWeight = FontWeight.SemiBold, fontSize = SakuSp.Body)
                RowChevron()
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(LineColor))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total saldo", fontWeight = FontWeight.Bold, color = Ink, fontSize = SakuSp.Body)
            Text(rupiah(accounts.sumOf { it.balance }), fontWeight = FontWeight.Bold, color = Ink, fontSize = SakuSp.Body)
        }
        val creditOwed = accounts.creditOwedTotal()
        if (creditOwed > 0L) {
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Termasuk kewajiban kredit", color = Muted, fontSize = SakuSp.Caption)
                Text("-" + rupiah(creditOwed), color = Credit, fontWeight = FontWeight.SemiBold, fontSize = SakuSp.Caption)
            }
        }
    }
}

@Composable
private fun ObligationsCard(
    piutangLeft: Long,
    utangLeft: Long,
    overdueCount: Int,
    billsPaidCount: Int,
    billsPaidTotal: Long,
    debtPaidTotal: Long,
    onOpenPiutang: () -> Unit = {},
    onOpenUtang: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Text("Utang, piutang & tagihan", fontWeight = FontWeight.Bold, fontSize = SakuSp.BodyLarge, color = Ink)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            StatCell(
                "Piutang belum diterima",
                rupiah(piutangLeft),
                Green,
                Modifier.weight(1f),
                onClick = if (piutangLeft > 0L) onOpenPiutang else null,
                onClickLabel = "Buka daftar piutang"
            )
            StatCell(
                "Utang belum dibayar",
                rupiah(utangLeft),
                Red,
                Modifier.weight(1f),
                onClick = if (utangLeft > 0L) onOpenUtang else null,
                onClickLabel = "Buka daftar utang"
            )
        }
        if (overdueCount > 0) {
            Spacer(Modifier.height(10.dp))
            Text(
                "$overdueCount utang/piutang lewat jatuh tempo",
                color = Red,
                fontSize = SakuSp.Caption,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (billsPaidTotal > 0L || debtPaidTotal > 0L) {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(LineColor))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                if (billsPaidTotal > 0L) {
                    StatCell("Tagihan dibayar ($billsPaidCount)", rupiah(billsPaidTotal), Ink, Modifier.weight(1f))
                }
                if (debtPaidTotal > 0L) {
                    StatCell("Utang/piutang dilunasi", rupiah(debtPaidTotal), Ink, Modifier.weight(1f))
                }
            }
        }
    }
}
