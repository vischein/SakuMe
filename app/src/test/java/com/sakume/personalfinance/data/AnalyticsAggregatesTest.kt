package com.sakume.personalfinance.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sakume.personalfinance.ui.AnalyticsRequest
import com.sakume.personalfinance.ui.analyticsData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AnalyticsAggregatesTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = FinanceRepository(db)
    }

    @After fun tearDown() { if (::db.isInitialized) db.close() }

    private fun seeded(seed: Int): List<TransactionEntity> {
        val rnd = Random(seed)
        val categories = listOf(CategoryIds.MAKAN, CategoryIds.GAJI, CategoryIds.INVESTASI, CategoryIds.UTANG, CategoryIds.LAINNYA)
        val list = List(400) { i ->
            val group = if (rnd.nextInt(8) == 0) "g$i" else null
            TransactionEntity(
                "t$i",
                if (group != null) "transfer_out" else listOf("income", "expense", "expense")[rnd.nextInt(3)],
                1_000L * (1 + rnd.nextInt(30)),
                "",
                "a${rnd.nextInt(3)}",
                1_700_000_000_000L + i * 3_600_000L,
                transferGroupId = group,
                categoryId = categories[rnd.nextInt(categories.size)]
            )
        }
        runBlocking {
            db.dao().clearTransactions()
            db.dao().putTransactions(list)
        }
        return list.sortedByDescending { it.dateMillis }
    }

    private fun request(all: List<TransactionEntity>, buckets: Int): AnalyticsRequest {
        val first = all.last().dateMillis
        val start = first + 100 * 3_600_000L
        val end = first + 350 * 3_600_000L
        val starts = List(buckets) { start + it * ((end - start) / buckets) }
        return AnalyticsRequest("uji", start, end, first, start, starts, "harian")
    }

    @Test fun aggregatesMatchInMemoryCalculation() {
        for (seed in 1..4) {
            val all = seeded(seed)
            for (buckets in listOf(1, 7, 31)) {
                val request = request(all, buckets)
                val inPeriod = all.filter { it.dateMillis >= request.start && it.dateMillis < request.end }
                val expenses = inPeriod.filter { classifyFlow(it).countsAsExpense }
                val incomes = inPeriod.filter { classifyFlow(it).countsAsIncome }
                val data = runBlocking { analyticsData(repo, request).first() }

                assertEquals(inPeriod.summarizeFlow(), data.flow)
                assertEquals(all.summarizeFlow(request.previousStart, request.previousEnd), data.previousFlow)
                assertEquals(byCategory(expenses), data.outByCategory.map { it.categoryId to it.total })
                assertEquals(byCategory(incomes), data.inByCategory.map { it.categoryId to it.total })
                assertEquals(expenses.size, data.expenseCount)
                assertEquals(
                    expenses.groupBy { it.accountId }.mapValues { (_, l) -> l.sumOf { it.amount } },
                    data.spentByAccount
                )
                assertEquals(expenses.sortedByDescending { it.amount }.take(5), data.topExpenses)
                val sums = LongArray(request.bucketStarts.size)
                expenses.forEach { t ->
                    sums[request.bucketStarts.indexOfLast { it <= t.dateMillis }.coerceAtLeast(0)] += t.amount
                }
                assertEquals(sums.toList(), data.bucketTotals)
            }
        }
    }

    private fun byCategory(list: List<TransactionEntity>): List<Pair<String, Long>> =
        list.groupBy { it.categoryId }
            .mapValues { (_, l) -> l.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
}
