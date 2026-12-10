package com.sakume.personalfinance.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sakume.personalfinance.ui.buildDisplayTransactions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PerformanceBenchmarkTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        assumeTrue(System.getenv("SAKUME_BENCH") == "1")
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() { if (::db.isInitialized) db.close() }

    private fun millis(block: () -> Unit): Double {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000.0
    }

    private fun seed(total: Int, transferGroups: Int, links: Int): List<TransactionEntity> {
        val dao = db.dao()
        val list = ArrayList<TransactionEntity>(total)
        var n = 0
        repeat(transferGroups) { g ->
            list += TransactionEntity("o${n++}", "transfer_out", 1000, "Lainnya", "a1", 1_700_000_000_000 + n, "", transferGroupId = "g$g", categoryId = CategoryIds.LAINNYA)
            list += TransactionEntity("i${n++}", "transfer_in", 1000, "Lainnya", "a2", 1_700_000_000_000 + n, "", transferGroupId = "g$g", categoryId = CategoryIds.LAINNYA)
        }
        while (list.size < total) {
            list += TransactionEntity("t${n++}", if (n % 3 == 0) "income" else "expense", 1000, "Lainnya", if (n % 2 == 0) "a1" else "a2", 1_700_000_000_000 + n, "", debtId = if (n % 40 == 0) "d${n % links}" else null, categoryId = CategoryIds.LAINNYA)
        }
        runBlocking {
            dao.putAccounts(listOf(AccountEntity("a1", "Cash", balance = 0), AccountEntity("a2", "BCA", balance = 0)))
            list.chunked(500).forEach { dao.putTransactions(it) }
            dao.putBills((0 until links).map { BillEntity("b$it", "PLN", "Listrik", 1000, 1_700_000_000_000, isPaid = true, paymentTransactionId = "t${it * 7 + 100}") })
            dao.putDebts((0 until links).map { DebtEntity("d$it", "utang", "Budi", "x", 1000, createdAtMillis = 1_700_000_000_000, paymentTransactionId = "t${it * 11 + 100}") })
        }
        return list
    }

    @Test fun lookupsAndDisplayAt20kTransactions() {
        val list = seed(total = 20_000, transferGroups = 3_000, links = 2_000)
        val dao = db.dao()
        val sampleIds = (0 until 50).map { "t${it * 7 + 100}" }

        val legacyLookup = millis {
            runBlocking {
                sampleIds.forEach { id ->
                    dao.allBills().firstOrNull { it.paymentTransactionId == id }
                    dao.allDebts().firstOrNull { it.paymentTransactionId == id }
                    dao.allTransactions().filter { it.debtId == "d1" && it.id != id }.maxByOrNull { it.dateMillis }
                }
            }
        }
        val targetedLookup = millis {
            runBlocking {
                sampleIds.forEach { id ->
                    dao.billByPaymentTransaction(id)
                    dao.debtByPaymentTransaction(id)
                    dao.latestDebtPaymentExcluding("d1", id)
                }
            }
        }

        val accounts = runBlocking { dao.allAccounts() }
        val legacyDisplay = millis { legacyBuild(list, accounts) }
        var newResult: List<TransactionEntity> = emptyList()
        val groupedDisplay = millis { newResult = buildDisplayTransactions(list, accounts) }
        assertEquals(legacyBuild(list, accounts), newResult)

        println("[G1-BENCH] lookups for ${sampleIds.size} deletes over 20000 tx: scan=%.1f ms, targeted=%.1f ms".format(legacyLookup, targetedLookup))
        println("[G1-BENCH] buildDisplayTransactions 20000 tx / 3000 transfers: legacy=%.1f ms, grouped=%.1f ms".format(legacyDisplay, groupedDisplay))
    }

    private fun legacyBuild(transactions: List<TransactionEntity>, accounts: List<AccountEntity>): List<TransactionEntity> {
        val result = mutableListOf<TransactionEntity>()
        val handled = mutableSetOf<String>()
        transactions.sortedByDescending { it.dateMillis }.forEach { item ->
            val group = item.transferGroupId
            if (group == null) {
                result += item
                return@forEach
            }
            if (!handled.add(group)) return@forEach
            val pair = transactions.filter { it.transferGroupId == group }
            val out = pair.firstOrNull { it.type == "transfer_out" } ?: item
            val input = pair.firstOrNull { it.type == "transfer_in" }
            val fromName = accounts.firstOrNull { it.id == out.accountId }?.name ?: "Rekening"
            val toName = accounts.firstOrNull { it.id == input?.accountId }?.name ?: "Rekening"
            val isCashOut = out.note.contains("tarik tunai", true) || toName.equals("Cash", true) || toName.contains("Dompet Tunai", true)
            val isCashIn = out.note.contains("setor tunai", true) || fromName.equals("Cash", true) || fromName.contains("Dompet Tunai", true)
            result += when {
                isCashOut -> out.copy(type = "expense", category = "Tarik tunai", note = "Tarik tunai", categoryId = CategoryIds.TUNAI)
                isCashIn -> (input ?: item).copy(type = "income", category = "Setor tunai", note = "Setor tunai", categoryId = CategoryIds.TUNAI)
                else -> out.copy(category = "$fromName → $toName", note = "Transfer")
            }
        }
        return result
    }
}
