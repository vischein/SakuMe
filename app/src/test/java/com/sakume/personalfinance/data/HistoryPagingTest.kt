package com.sakume.personalfinance.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sakume.personalfinance.ui.HistoryContent
import com.sakume.personalfinance.ui.HistoryRequest
import com.sakume.personalfinance.ui.HistoryType
import com.sakume.personalfinance.ui.buildDisplayTransactions
import com.sakume.personalfinance.ui.historyContent
import com.sakume.personalfinance.ui.historyMatchingIds
import com.sakume.personalfinance.ui.screens.HistoryFilter
import com.sakume.personalfinance.ui.screens.matches
import com.sakume.personalfinance.ui.startOfDayMillis
import com.sakume.personalfinance.ui.transactionAccountLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HistoryPagingTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository

    private val accounts = listOf(
        AccountEntity("a1", "Cash", balance = 0),
        AccountEntity("a2", "BCA", balance = 0),
        AccountEntity("a3", "Dompet Tunai", balance = 0),
        AccountEntity("a4", "Mandiri", balance = 0)
    )

    private val categories = listOf(
        CategoryEntity(CategoryIds.MAKAN, "Makan", CATEGORY_KIND_EXPENSE),
        CategoryEntity(CategoryIds.GAJI, "Gaji", CATEGORY_KIND_INCOME),
        CategoryEntity(CategoryIds.TRANSFER, "Transfer", CATEGORY_KIND_TRANSFER),
        CategoryEntity(CategoryIds.TUNAI, "Tunai", CATEGORY_KIND_BOTH)
    )

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = FinanceRepository(db)
        runBlocking {
            db.dao().putAccounts(accounts)
            categories.forEach { db.dao().putCategory(it) }
        }
    }

    @After fun tearDown() { if (::db.isInitialized) db.close() }

    private fun seeded(seed: Int, size: Int): List<TransactionEntity> {
        val rnd = Random(seed)
        val list = ArrayList<TransactionEntity>()
        var clock = 1_700_000_000_000L
        var n = 0
        val ids = accounts.map { it.id }
        val cats = listOf(CategoryIds.MAKAN, CategoryIds.GAJI, CategoryIds.INVESTASI, CategoryIds.UTANG, "unknown")
        repeat(size) {
            clock += 3_600_000L + rnd.nextInt(1_000) * 1_000L
            val account = ids[rnd.nextInt(ids.size)]
            val amount = 1_000L + rnd.nextInt(500) * 100L
            if (rnd.nextInt(5) > 0) {
                list += TransactionEntity(
                    "t${n++}",
                    listOf("income", "expense", "expense", "INCOME", "adjustment")[rnd.nextInt(5)],
                    amount,
                    "kategori$n",
                    account,
                    clock,
                    note = listOf("", "Beli kopi", "Transfer", "Bayar listrik")[rnd.nextInt(4)],
                    categoryId = cats[rnd.nextInt(cats.size)]
                )
            } else {
                val group = "g${n++}"
                val to = ids.filter { it != account }[rnd.nextInt(ids.size - 1)]
                val note = listOf("", "Tarik tunai", "Setor tunai", "Bayar")[rnd.nextInt(4)]
                list += TransactionEntity(
                    "o${n++}", "transfer_out", amount, "", account, clock, note,
                    transferGroupId = group, categoryId = CategoryIds.TRANSFER
                )
                list += TransactionEntity(
                    "i${n++}", "transfer_in", amount, "", to, clock, note,
                    transferGroupId = group, categoryId = CategoryIds.TRANSFER
                )
            }
        }
        runBlocking {
            db.dao().clearTransactions()
            list.chunked(300).forEach { db.dao().putTransactions(it) }
        }
        return runBlocking { db.dao().allTransactions() }
    }

    private fun expected(all: List<TransactionEntity>, request: HistoryRequest): List<TransactionEntity> {
        val base = request.base
        val matched = all.filter {
            (request.accountId == null || it.accountId == request.accountId) && (base == null || base.matches(it))
        }
        val matchedIds = matched.mapTo(HashSet()) { it.id }
        val groups = matched.mapNotNullTo(HashSet()) { it.transferGroupId }
        val source = matched + all.filter { it.transferGroupId in groups && it.id !in matchedIds }
        val names = categories.associate { it.id to it.name }
        val q = request.text.trim().lowercase()
        return buildDisplayTransactions(source, accounts).filter { t ->
            val internal = t.transferGroupId != null || t.type.startsWith("transfer", true)
            val income = t.type.equals("income", true)
            val search = "${t.note} ${names[t.categoryId].orEmpty()} ${transactionAccountLabel(t, accounts)}".lowercase()
            (request.periodStart == null || t.dateMillis >= request.periodStart) &&
                (request.periodEnd == null || t.dateMillis < request.periodEnd) &&
                when (request.type) {
                    HistoryType.ALL -> true
                    HistoryType.IN -> !internal && income
                    HistoryType.OUT -> !internal && !income
                    HistoryType.INTERNAL -> internal
                } &&
                (q.isEmpty() || search.contains(q))
        }
    }

    private fun content(request: HistoryRequest, limit: Int): HistoryContent =
        runBlocking { historyContent(repo, request, limit).first() }

    private fun requests(all: List<TransactionEntity>): List<HistoryRequest> {
        val mid = all[all.size / 2].dateMillis
        val bases = listOf(
            null,
            HistoryFilter(type = "income"),
            HistoryFilter(type = "expense", startMillis = mid),
            HistoryFilter(type = "saved"),
            HistoryFilter(categories = setOf(CategoryIds.MAKAN, CategoryIds.TRANSFER)),
            HistoryFilter(startMillis = all.last().dateMillis, endMillis = mid)
        )
        val result = ArrayList<HistoryRequest>()
        for (base in bases) {
            for (account in listOf(null, "a1", "a2")) {
                for (type in HistoryType.entries) {
                    result += HistoryRequest(base = base, accountId = account, type = type)
                }
            }
        }
        for (text in listOf("tarik", "bca", "cash", "makan", "transfer", "→", "kategori1", "tidak-ada")) {
            result += HistoryRequest(text = text)
            result += HistoryRequest(accountId = "a2", text = text)
        }
        result += HistoryRequest(periodStart = mid)
        result += HistoryRequest(periodStart = startOfDayMillis(mid), periodEnd = mid)
        return result
    }

    @Test fun pagedHistoryMatchesFullInMemoryPipeline() {
        val all = seeded(1, 300)
        for (request in requests(all)) {
            val full = expected(all, request)
            var page = content(request, 7)
            var guard = 0
            while (true) {
                assertEquals(request.toString(), full.take(page.entries.size), page.entries.map { it.t })
                if (!page.hasMore) break
                assertTrue(guard++ < 200)
                page = content(request, page.loadedRows + 7)
            }
            assertEquals(request.toString(), full, page.entries.map { it.t })
            assertEquals(request.toString(), full.size, page.count)
            val flows = full.filter { it.transferGroupId == null && !it.type.startsWith("transfer", true) }
            val (income, expense) = flows.partition { it.type.equals("income", true) }
            assertEquals(request.toString(), income.sumOf { it.amount }, page.income)
            assertEquals(request.toString(), expense.sumOf { it.amount }, page.expense)
            val ids = runBlocking { historyMatchingIds(repo, request).first() }.second
            assertEquals(request.toString(), full.mapTo(HashSet()) { it.id }, ids)
        }
    }

    @Test fun everyLoadedDayIsComplete() {
        val all = seeded(2, 300)
        val request = HistoryRequest()
        val full = expected(all, request)
        val page = content(request, 5)
        assertTrue(page.hasMore)
        val days = page.entries.map { startOfDayMillis(it.t.dateMillis) }.toSet()
        assertEquals(full.count { startOfDayMillis(it.dateMillis) in days }, page.entries.size)
    }

    @Test fun accountFilterShowsBothSidesOfTransfer() {
        runBlocking {
            db.dao().putTransactions(
                listOf(
                    TransactionEntity("o", "transfer_out", 5_000, "", "a2", 1_700_000_000_000L, transferGroupId = "g", categoryId = CategoryIds.TRANSFER),
                    TransactionEntity("i", "transfer_in", 5_000, "", "a4", 1_700_000_000_000L, transferGroupId = "g", categoryId = CategoryIds.TRANSFER)
                )
            )
        }
        for (account in listOf("a2", "a4")) {
            val page = content(HistoryRequest(accountId = account), 100)
            assertEquals(listOf("BCA → Mandiri"), page.entries.map { it.accountLabel })
            assertEquals(1, page.count)
        }
    }
}
