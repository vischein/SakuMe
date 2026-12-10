package com.sakume.personalfinance.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sakume.personalfinance.ui.buildDisplayTransactions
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
class TransactionAggregatesTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository

    private val accounts = listOf(
        AccountEntity("a1", "Cash", balance = 0),
        AccountEntity("a2", "BCA", balance = 0),
        AccountEntity("a3", "Dompet Tunai", balance = 0)
    )

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = FinanceRepository(db)
        runBlocking { db.dao().putAccounts(accounts) }
    }

    @After fun tearDown() { if (::db.isInitialized) db.close() }

    private fun dataset(seed: Int, size: Int): List<TransactionEntity> {
        val rnd = Random(seed)
        val list = ArrayList<TransactionEntity>()
        var clock = 1_700_000_000_000L
        var n = 0
        fun nextDate(): Long { clock += 3_600_000L + rnd.nextInt(1_000) * 1_000L; return clock }
        val accountIds = accounts.map { it.id }
        val categories = listOf(
            CategoryIds.LAINNYA, CategoryIds.MAKAN, CategoryIds.GAJI, CategoryIds.INVESTASI,
            CategoryIds.TABUNGAN, CategoryIds.UTANG, CategoryIds.ADMIN_BANK, CategoryIds.TUNAI
        )
        repeat(size) {
            val date = nextDate()
            val acc = accountIds[rnd.nextInt(accountIds.size)]
            val cat = categories[rnd.nextInt(categories.size)]
            val amount = 1_000L + rnd.nextInt(500) * 100L
            when (rnd.nextInt(12)) {
                in 0..5 -> list += TransactionEntity(
                    "t${n++}", listOf("income", "expense", "expense", "INCOME")[rnd.nextInt(4)], amount, "", acc, date,
                    note = "n$n", categoryId = cat
                )
                6 -> list += TransactionEntity(
                    "t${n++}", if (rnd.nextBoolean()) "income" else "expense", amount, "", acc, date,
                    investmentAssetId = "inv${rnd.nextInt(3)}", categoryId = cat
                )
                7 -> list += TransactionEntity(
                    "t${n++}", "expense", amount, "", acc, date,
                    feeAssetId = "inv${rnd.nextInt(3)}", investmentAssetId = "inv1", categoryId = CategoryIds.ADMIN_BANK
                )
                8 -> list += TransactionEntity(
                    "t${n++}", if (rnd.nextBoolean()) "income" else "expense", amount, "", acc, date,
                    debtId = "d${rnd.nextInt(3)}", categoryId = cat
                )
                9 -> list += TransactionEntity("t${n++}", "adjustment", amount, "", acc, date, categoryId = cat)
                else -> {
                    val group = "g${n++}"
                    val from = accountIds[rnd.nextInt(accountIds.size)]
                    val to = accountIds.first { it != from }
                    val note = listOf("", "Tarik tunai", "Setor tunai", "Bayar")[rnd.nextInt(4)]
                    val orphan = rnd.nextInt(7)
                    if (orphan != 0) list += TransactionEntity(
                        "o${n++}", "transfer_out", amount, "", from, date, note,
                        transferGroupId = group, categoryId = CategoryIds.TRANSFER
                    )
                    if (orphan != 1) list += TransactionEntity(
                        "i${n++}", "transfer_in", amount, "", to, date, note,
                        transferGroupId = group, categoryId = CategoryIds.TRANSFER
                    )
                }
            }
        }
        return list
    }

    private fun seeded(seed: Int, size: Int): List<TransactionEntity> {
        val data = dataset(seed, size)
        runBlocking {
            db.dao().clearTransactions()
            data.chunked(300).forEach { db.dao().putTransactions(it) }
        }
        return runBlocking { db.dao().allTransactions() }
    }

    @Test fun flowSummaryMatchesKotlinClassificationForEveryKind() {
        for (seed in 1..6) {
            val all = seeded(seed, 400)
            val mid = all[all.size / 2].dateMillis
            val ranges = listOf(
                Long.MIN_VALUE to Long.MAX_VALUE,
                mid to Long.MAX_VALUE,
                all.last().dateMillis to mid,
                mid to mid + 1
            )
            for ((start, end) in ranges) {
                val expected = all.summarizeFlow(
                    startMillis = start.takeIf { it != Long.MIN_VALUE },
                    endMillis = end.takeIf { it != Long.MAX_VALUE }
                )
                val actual = runBlocking { repo.flowSummary(start, end).first() }
                assertEquals("seed=$seed range=$start..$end", expected, actual)
            }
        }
    }

    @Test fun displayCountMatchesCollapsedList() {
        for (seed in 1..6) {
            val all = seeded(seed, 400)
            val expected = buildDisplayTransactions(all, accounts).size
            val actual = runBlocking { repo.displayTransactionCount.first() }
            assertEquals("seed=$seed", expected, actual)
        }
    }

    @Test fun recentRowsProduceSameFiveDisplayEntriesAsFullList() {
        for (seed in 1..8) {
            val all = seeded(seed, 400)
            val expected = buildDisplayTransactions(all, accounts).take(5)
            val rows = runBlocking { repo.recentTransactionRows(5).first() }
            val actual = buildDisplayTransactions(rows, accounts).take(5)
            assertEquals("seed=$seed", expected, actual)
        }
    }

    @Test fun recentRowsWithAllTransfersStillFillFiveEntries() {
        val base = 1_700_000_000_000L
        val list = (0 until 12).flatMap { i ->
            listOf(
                TransactionEntity("o$i", "transfer_out", 1_000, "", "a1", base + i, transferGroupId = "g$i", categoryId = CategoryIds.TRANSFER),
                TransactionEntity("i$i", "transfer_in", 1_000, "", "a2", base + i, transferGroupId = "g$i", categoryId = CategoryIds.TRANSFER)
            )
        }
        runBlocking { db.dao().putTransactions(list) }
        val all = runBlocking { db.dao().allTransactions() }
        val rows = runBlocking { repo.recentTransactionRows(5).first() }
        assertEquals(
            buildDisplayTransactions(all, accounts).take(5),
            buildDisplayTransactions(rows, accounts).take(5)
        )
    }

    @Test fun emptyDatabaseGivesEmptyAggregates() {
        assertEquals(FlowSummary(), runBlocking { repo.flowSummary(0L).first() })
        assertEquals(0, runBlocking { repo.displayTransactionCount.first() })
        assertEquals(emptyList<TransactionEntity>(), runBlocking { repo.recentTransactionRows(5).first() })
    }

    @Test fun categoryUsageAndAccountCountsMatchGrouping() {
        for (seed in 1..4) {
            val all = seeded(seed, 300)
            assertEquals(all.groupingBy { it.categoryId }.eachCount(), runBlocking { repo.categoryUsage.first() })
            assertEquals(all.groupingBy { it.accountId }.eachCount(), runBlocking { repo.transactionCountByAccount.first() })
        }
    }
}
