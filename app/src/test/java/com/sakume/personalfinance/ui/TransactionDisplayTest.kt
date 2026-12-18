package com.sakume.personalfinance.ui

import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.CategoryIds
import com.sakume.personalfinance.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class TransactionDisplayTest {
    private fun account(id: String, name: String) =
        AccountEntity(id = id, name = name, type = "Bank", balance = 0L, openingBalance = 0L, sortOrder = 0)

    private fun tx(
        id: String,
        type: String,
        account: String,
        date: Long,
        group: String? = null,
        note: String = "",
        amount: Long = 1_000L,
    ) = TransactionEntity(
        id = id,
        type = type,
        amount = amount,
        category = "Lainnya",
        accountId = account,
        dateMillis = date,
        note = note,
        transferGroupId = group,
        categoryId = CategoryIds.LAINNYA,
    )

    private fun legacyBuild(
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>,
    ): List<TransactionEntity> {
        val result = mutableListOf<TransactionEntity>()
        val handledGroups = mutableSetOf<String>()
        transactions.sortedByDescending { it.dateMillis }.forEach { item ->
            val group = item.transferGroupId
            if (group == null) {
                result += item
                return@forEach
            }
            if (!handledGroups.add(group)) return@forEach
            val pair = transactions.filter { it.transferGroupId == group }
            val out = pair.firstOrNull { it.type == "transfer_out" } ?: item
            val input = pair.firstOrNull { it.type == "transfer_in" }
            val fromName = accounts.firstOrNull { it.id == out.accountId }?.name ?: "Rekening"
            val toName = accounts.firstOrNull { it.id == input?.accountId }?.name ?: "Rekening"
            val isCashOut =
                out.note.contains("tarik tunai", ignoreCase = true) ||
                    toName.equals("Cash", ignoreCase = true) ||
                    toName.contains("Dompet Tunai", ignoreCase = true)
            val isCashIn =
                out.note.contains("setor tunai", ignoreCase = true) ||
                    fromName.equals("Cash", ignoreCase = true) ||
                    fromName.contains("Dompet Tunai", ignoreCase = true)
            val display = when {
                isCashOut -> out.copy(
                    type = "expense",
                    category = "Tarik tunai",
                    note = "Tarik tunai",
                    categoryId = CategoryIds.TUNAI,
                )
                isCashIn -> (input ?: item).copy(
                    type = "income",
                    category = "Setor tunai",
                    note = "Setor tunai",
                    categoryId = CategoryIds.TUNAI,
                )
                else -> out.copy(category = "$fromName → $toName", note = "Transfer")
            }
            result += display
        }
        return result
    }

    @Test fun smallSnapshotKeepsExpectedOutput() {
        val accounts = listOf(account("a1", "Cash"), account("a2", "BCA"), account("a3", "Mandiri"))
        val list = listOf(
            tx("t1", "expense", "a2", 100),
            tx("o1", "transfer_out", "a2", 300, group = "g1"),
            tx("i1", "transfer_in", "a1", 300, group = "g1"),
            tx("o2", "transfer_out", "a2", 200, group = "g2"),
            tx("i2", "transfer_in", "a3", 200, group = "g2"),
        )
        val result = buildDisplayTransactions(list, accounts)
        assertEquals(listOf("o1", "o2", "t1"), result.map { it.id })
        assertEquals("expense", result[0].type)
        assertEquals("Tarik tunai", result[0].category)
        assertEquals(CategoryIds.TUNAI, result[0].categoryId)
        assertEquals("transfer_out", result[1].type)
        assertEquals("BCA → Mandiri", result[1].category)
        assertEquals("Transfer", result[1].note)
        assertEquals(list[0], result[2])
    }

    @Test fun cashAccountIsDetectedByTypeEvenWithCustomNameAndNote() {
        val accounts = listOf(
            AccountEntity(id = "c1", name = "Dompet", type = "Cash", balance = 0L, openingBalance = 0L, sortOrder = 0),
            account("b1", "Seabank"),
        )
        val withdraw = listOf(
            tx("o1", "transfer_out", "b1", 300, group = "g1", note = "Buat belanja"),
            tx("i1", "transfer_in", "c1", 300, group = "g1", note = "Buat belanja"),
        )
        val w = buildDisplayTransactions(withdraw, accounts).single()
        assertEquals("expense", w.type)
        assertEquals("Tarik tunai", w.category)
        assertEquals(CategoryIds.TUNAI, w.categoryId)

        val deposit = listOf(
            tx("o2", "transfer_out", "c1", 200, group = "g2", note = "Ditabung"),
            tx("i2", "transfer_in", "b1", 200, group = "g2", note = "Ditabung"),
        )
        val d = buildDisplayTransactions(deposit, accounts).single()
        assertEquals("income", d.type)
        assertEquals("Setor tunai", d.category)
    }

    @Test fun orphanLegsAndUnknownAccountsFallBackToRekening() {
        val accounts = listOf(account("a1", "BCA"))
        val list = listOf(
            tx("o1", "transfer_out", "a1", 50, group = "g1"),
            tx("i2", "transfer_in", "zz", 40, group = "g2"),
        )
        val result = buildDisplayTransactions(list, accounts)
        assertEquals(legacyBuild(list, accounts), result)
        assertEquals("BCA → Rekening", result[0].category)
    }

    @Test fun matchesLegacyImplementationOnRandomizedData() {
        val random = Random(42)
        val accounts = listOf(
            account("a1", "Cash"),
            account("a2", "BCA"),
            account("a3", "Dompet Tunai"),
            account("a4", "Mandiri"),
        )
        val ids = accounts.map { it.id } + "missing"
        val list = mutableListOf<TransactionEntity>()
        var n = 0
        repeat(1_500) {
            val date = random.nextLong(0, 200)
            when (random.nextInt(6)) {
                0, 1, 2 -> list += tx("t${n++}", if (random.nextBoolean()) "income" else "expense", ids.random(random), date)
                3, 4 -> {
                    val g = "g${n++}"
                    val note = listOf("", "tarik tunai", "Setor Tunai").random(random)
                    list += tx("o${n++}", "transfer_out", ids.random(random), date, g, note)
                    list += tx("i${n++}", "transfer_in", ids.random(random), date, g)
                }
                else -> {
                    val g = "g${n++}"
                    list += tx("x${n++}", listOf("transfer_in", "transfer_out").random(random), ids.random(random), date, g)
                }
            }
        }
        list.shuffle(random)
        assertEquals(legacyBuild(list, accounts), buildDisplayTransactions(list, accounts))
    }
}
