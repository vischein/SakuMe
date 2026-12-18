package com.sakume.personalfinance.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.UUID

val HOLDING_TYPES = listOf("Crypto", "ETF", "Saham")

class FinanceRepository(private val db: AppDatabase) {
    private val dao = db.dao()
    val accounts: Flow<List<AccountEntity>> = dao.accounts()
    val bills: Flow<List<BillEntity>> = dao.bills()
    val investments: Flow<List<InvestmentEntity>> = dao.investments()
    val holdings: Flow<List<InvestmentHoldingEntity>> = dao.holdings()
    val debts: Flow<List<DebtEntity>> = dao.debts()
    val schedules: Flow<List<ScheduledInvestmentEntity>> = dao.schedules()
    val salaries: Flow<List<SalaryScheduleEntity>> = dao.salaries()
    val categories: Flow<List<CategoryEntity>> = dao.categories()

    fun flowSummary(startMillis: Long, endMillis: Long = Long.MAX_VALUE): Flow<FlowSummary> =
        dao.flowTotals(startMillis, endMillis).map { it.toFlowSummary() }

    fun recentTransactionRows(displayLimit: Int): Flow<List<TransactionEntity>> =
        dao.latestTransactions((displayLimit * 2).coerceAtLeast(2)).map { raw ->
            val groupIds = raw.mapNotNull { it.transferGroupId }.distinct()
            if (groupIds.isEmpty()) {
                raw
            } else {
                val seen = raw.mapTo(HashSet()) { it.id }
                raw + dao.transactionsInGroups(groupIds).filter { seen.add(it.id) }
            }
        }

    val displayTransactionCount: Flow<Int> = dao.displayTransactionCount()

    val categoryUsage: Flow<Map<String, Int>> =
        dao.categoryUsage().map { rows -> rows.associate { it.categoryId to it.n } }

    val transactionCountByAccount: Flow<Map<String, Int>> =
        dao.transactionCountByAccount().map { rows -> rows.associate { it.accountId to it.n } }

    suspend fun transactionById(id: String): TransactionEntity? = dao.transaction(id)

    suspend fun categoryTotals(kinds: List<String>, startMillis: Long, endMillis: Long): List<CategoryTotal> =
        dao.categoryTotals(kinds, startMillis, endMillis)

    suspend fun accountTotals(kinds: List<String>, startMillis: Long, endMillis: Long): Map<String, Long> =
        dao.accountTotals(kinds, startMillis, endMillis).associate { it.accountId to it.total }

    suspend fun largestTransactions(
        kinds: List<String>,
        startMillis: Long,
        endMillis: Long,
        limit: Int
    ): List<TransactionEntity> = dao.largestTransactions(kinds, startMillis, endMillis, limit)

    suspend fun bucketTotals(
        kinds: List<String>,
        startMillis: Long,
        endMillis: Long,
        bucketStarts: List<Long>
    ): List<BucketTotal> =
        dao.bucketTotals(AnalyticsSql.bucketTotals(kinds, startMillis, endMillis, bucketStarts))

    val transferRows: Flow<List<TransactionEntity>> = dao.transferRows()

    fun historySummary(criteria: HistoryCriteria): Flow<HistorySummaryRow> =
        dao.historySummary(HistorySql.summary(criteria))

    suspend fun historyRows(criteria: HistoryCriteria, windowStart: Long?): List<TransactionEntity> =
        dao.historyRows(HistorySql.rows(criteria, windowStart))

    suspend fun historyBoundary(criteria: HistoryCriteria, offset: Int): Long? =
        dao.historyBoundary(HistorySql.boundary(criteria, offset)).firstOrNull()

    suspend fun historyIds(criteria: HistoryCriteria): List<String> =
        dao.historyIds(HistorySql.ids(criteria))

    private fun id() = UUID.randomUUID().toString()

    private fun rupiahText(v: Long): String =
        "Rp" + MoneyFormat.plain(v)

    private fun requireCanHold(account: AccountEntity, newBalance: Long, regularMessage: String) {
        require(account.canHold(newBalance)) {
            if (account.isCredit) "Limit kredit ${account.name} tidak cukup" else regularMessage
        }
    }

    suspend fun addAccount(
        name: String,
        type: String,
        opening: Long,
        creditLimit: Long? = null
    ) = db.withTransaction {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Nama rekening wajib diisi" }
        require(opening >= 0L) { "Saldo awal tidak boleh negatif" }
        val credit = type.equals(ACCOUNT_TYPE_CREDIT, ignoreCase = true)
        require(creditLimit == null || credit) { "Batas limit hanya untuk rekening Kredit/PayLater" }
        require(creditLimit == null || creditLimit > 0L) { "Batas limit harus lebih dari nol" }
        require(creditLimit == null || opening <= creditLimit) { "Nominal terutang awal melebihi batas limit" }
        require(dao.allAccounts().none { it.name.equals(cleanName, ignoreCase = true) }) {
            "Nama rekening sudah digunakan"
        }
        val order = dao.maxAccountSortOrder() + 1
        val start = if (credit) -opening else opening
        dao.putAccount(
            AccountEntity(
                id(), cleanName, if (credit) ACCOUNT_TYPE_CREDIT else type, start,
                openingBalance = start, sortOrder = order, creditLimit = creditLimit
            )
        )
    }
    
    suspend fun renameAccount(accountId: String, newName: String) = db.withTransaction {
    val cleanName = newName.trim()
         require(cleanName.isNotBlank()) { "Nama rekening wajib diisi" }
    val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
         require(dao.allAccounts().none { it.id != accountId && it.name.equals(cleanName, ignoreCase = true) }) {
             "Nama rekening sudah digunakan"
         }
         if (account.name != cleanName) dao.putAccount(account.copy(name = cleanName))
    }

    suspend fun deleteAccount(accountId: String) = db.withTransaction {
        val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
        require(account.balance == 0L) {
            "Saldo masih ${account.balance}. Transfer atau kosongkan dulu sebelum menghapus."
        }

        val hasTransactions = dao.firstTransactionForAccount(accountId) != null
        require(!hasTransactions) {
            "Rekening masih memiliki histori transaksi. Hapus atau pindahkan histori terkait terlebih dahulu."
        }
        val activeContribs = dao.hasContributionFromAccount(accountId)
        require(!activeContribs) {
            "Masih ada kontribusi investasi dari rekening ini. Tarik dulu atau hapus asetnya."
        }
        val paidBill = dao.hasBillPaidFromAccount(accountId)
        require(!paidBill) { "Rekening masih terhubung ke pembayaran tagihan." }
        val paidDebt = dao.hasDebtPaidFromAccount(accountId)
        require(!paidDebt) { "Rekening masih terhubung ke pelunasan utang/piutang." }
        dao.deleteAccount(accountId)
    }

    suspend fun reorderAccounts(orderedIds: List<String>) = db.withTransaction {
        val all = dao.allAccounts().associateBy { it.id }
        val normalized = orderedIds.filter { it in all }.distinct()
        require(normalized.size == all.size) { "Urutan rekening tidak lengkap" }
        normalized.forEachIndexed { index, id ->
            val acc = all.getValue(id)
            if (acc.sortOrder != index) dao.putAccount(acc.copy(sortOrder = index))
        }
    }

    suspend fun recalculateBalances() = db.withTransaction {
        val allTx = dao.allTransactions()
        val accounts = dao.allAccounts()

        val balances = accounts.associate { it.id to it.openingBalance }.toMutableMap()
        for (tx in allTx.sortedBy { it.dateMillis }) {
            val delta = when (tx.type) {
                "income", "transfer_in" -> tx.amount
                "expense", "transfer_out" -> -tx.amount
                else -> 0L
            }
            if (balances.containsKey(tx.accountId)) {
                balances[tx.accountId] = (balances[tx.accountId] ?: 0L) + delta
            }
        }
        accounts.forEach { acc ->
            val computed = balances[acc.id] ?: acc.openingBalance
            if (acc.balance != computed) dao.putAccount(acc.copy(balance = computed))
        }
    }

    private suspend fun requireCategoryFor(categoryId: String, type: String) {
        val category = dao.category(categoryId) ?: error("Kategori tidak ditemukan")
        require(category.accepts(type)) { "Kategori ${category.name} tidak sesuai untuk jenis transaksi ini" }
    }

    suspend fun addTransaction(
        type: String,
        amount: Long,
        categoryId: String,
        accountId: String,
        date: Long,
        note: String
    ) = db.withTransaction {
        require(amount > 0) { "Nominal harus lebih dari nol" }
        require(type == "income" || type == "expense") { "Tipe transaksi tidak valid" }
        requireCategoryFor(categoryId, type)
        require(date > 0L) { "Tanggal transaksi tidak valid" }
        val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
        if (type == "expense") requireCanHold(account, account.balance - amount, "Saldo rekening tidak cukup")
        dao.putAccount(account.copy(balance = account.balance + if (type == "income") amount else -amount))
        dao.putTransaction(
            TransactionEntity(id(), type, amount, "", accountId, date, note.trim(), categoryId = categoryId)
        )
    }

    suspend fun updateTransaction(
        txId: String,
        amount: Long,
        categoryId: String,
        note: String,
        date: Long,
        accountId: String
    ) = db.withTransaction {
        require(amount > 0L) { "Nominal harus lebih dari nol" }
        require(date > 0L) { "Tanggal transaksi tidak valid" }
        val old = dao.transaction(txId) ?: error("Transaksi tidak ditemukan")
        requireCategoryFor(categoryId, old.type)
        require(old.type == "income" || old.type == "expense") {
            "Transaksi terkait tidak dapat diedit dari riwayat. Ubah melalui layar asalnya."
        }
        require(old.transferGroupId == null) {
            "Transaksi transfer tidak dapat diedit dari riwayat. Ubah melalui menu Transfer."
        }
        require(old.debtId == null && old.investmentAssetId == null && old.feeAssetId == null) {
            "Transaksi pembayaran utang/piutang atau investasi tidak dapat diedit dari riwayat. Ubah melalui layar asalnya."
        }
        require(dao.billByPaymentTransaction(txId) == null) {
            "Transaksi pembayaran tagihan tidak dapat diedit dari riwayat. Ubah melalui layar Tagihan."
        }
        require(dao.debtByPaymentTransaction(txId) == null) {
            "Transaksi pelunasan utang/piutang tidak dapat diedit dari riwayat. Ubah melalui layar Utang/Piutang."
        }
        require(dao.contributionsForTransaction(txId).isEmpty()) {
            "Transaksi kontribusi investasi tidak dapat diedit dari riwayat. Ubah melalui layar Investasi."
        }

        val oldAccount = dao.account(old.accountId) ?: error("Rekening transaksi lama tidak ditemukan")
        val newAccount = dao.account(accountId) ?: error("Rekening tujuan tidak ditemukan")
        val oldDelta = if (old.type == "income") old.amount else -old.amount
        val newDelta = if (old.type == "income") amount else -amount
        val balances = mutableMapOf<String, Long>()
        balances[oldAccount.id] = oldAccount.balance - oldDelta
        balances[newAccount.id] = (balances[newAccount.id] ?: newAccount.balance) + newDelta
        balances.forEach { (id, balance) ->
            val account = if (id == oldAccount.id) oldAccount else newAccount
            require(account.canHold(balance)) {
                if (account.isCredit) {
                    "Perubahan ditolak: limit kredit ${account.name} terlampaui (hasil ${rupiahText(balance)})."
                } else {
                    "Perubahan ditolak: saldo ${account.name} tidak boleh negatif (hasil ${rupiahText(balance)})."
                }
            }
        }
        if (oldAccount.id == newAccount.id) {
            dao.putAccount(oldAccount.copy(balance = balances.getValue(oldAccount.id)))
        } else {
            dao.putAccount(oldAccount.copy(balance = balances.getValue(oldAccount.id)))
            dao.putAccount(newAccount.copy(balance = balances.getValue(newAccount.id)))
        }
        dao.putTransaction(old.copy(
            amount = amount,
            categoryId = categoryId,
            note = note.trim(),
            dateMillis = date,
            accountId = accountId
        ))
    }

    suspend fun deleteTransactions(txIds: List<String>) = db.withTransaction {
        val found = mutableListOf<TransactionEntity>()
        for (id in txIds.filter { it.isNotBlank() }.distinct()) {
            dao.transaction(id)?.let { found += it }
        }
        val ordered = found
            .sortedBy { if (it.type == "income" || it.type == "transfer_in") 1 else 0 }
            .map { it.id }
        for (id in ordered) deleteTransactionInternal(id)
    }

    suspend fun deleteTransaction(txId: String) = db.withTransaction {
        deleteTransactionInternal(txId)
    }

    private suspend fun deleteTransactionInternal(txId: String) {
        val tx = dao.transaction(txId) ?: return
        val group = tx.transferGroupId
        val items = if (group != null) {
            dao.transactionsByGroup(group)
                .filter { it.transferGroupId == group }
                .distinctBy { it.id }
        } else {
            listOf(tx)
        }

        items.forEach { item ->
            val account = dao.account(item.accountId)
            if (account != null) {
                val newBalance = when (item.type) {
                    "income", "transfer_in" -> account.balance - item.amount
                    "expense", "transfer_out" -> account.balance + item.amount
                    else -> account.balance
                }
                require(account.canHold(newBalance)) {
                    val label = if (item.type == "transfer_in") "Transfer masuk" else "Pemasukan"
                    if (account.isCredit) {
                        "$label ${rupiahText(item.amount)} tidak bisa dihapus: limit kredit ${account.name} " +
                            "akan terlampaui. Hapus dulu transaksi pengeluaran setelahnya atau bayar tagihan kreditnya."
                    } else {
                        "$label ${rupiahText(item.amount)} " +
                            "tidak bisa dihapus: saldo ${account.name} " +
                            "hanya ${rupiahText(account.balance)} (uangnya sudah terpakai). " +
                            "Hapus dulu transaksi pengeluaran setelahnya atau tambah saldo."
                    }
                }
                dao.putAccount(account.copy(balance = newBalance))
            }

            dao.billByPaymentTransaction(item.id)?.let { bill ->
                dao.putBill(
                    bill.copy(
                        isPaid = false,
                        paidAccountId = null,
                        paidAtMillis = null,
                        paymentTransactionId = null
                    )
                )
            }
            val linkedDebt = item.debtId?.let { dId -> dao.debt(dId) }
                ?: dao.debtByPaymentTransaction(item.id)
            if (linkedDebt != null) {
                val lastOther = dao.latestDebtPaymentExcluding(linkedDebt.id, item.id)
                dao.putDebt(
                    linkedDebt.copy(
                        paidAmount = (linkedDebt.paidAmount - item.amount).coerceAtLeast(0L),
                        isPaid = false,
                        paidAtMillis = null,
                        paidAccountId = lastOther?.accountId,
                        paymentTransactionId = lastOther?.id
                    )
                )
            }

            val assetId = item.investmentAssetId
            if (assetId != null) {
                val asset = dao.investment(assetId)
                when (item.type) {
                    "expense" -> {
                        if (asset != null && !asset.archived) {
                            require(asset.value >= item.amount) { "Nilai investasi tidak konsisten" }
                            val held = dao.holdingsForPlatform(asset.id).sumOf { it.cost }
                            require(asset.value - item.amount >= held) { "Saldo platform sudah dipakai untuk aset. Hapus aset terlebih dahulu" }
                            dao.putInvestment(asset.copy(value = asset.value - item.amount))
                        }
                        dao.contributionsForTransaction(item.id).forEach { contribution ->
                            dao.deleteContribution(contribution.id)
                        }
                    }
                    "income" -> {
                        if (asset != null && !asset.archived) {
                            dao.putInvestment(asset.copy(value = asset.value + item.amount))
                            val existing = dao.contributionsForTransaction(item.id).firstOrNull()
                            if (existing == null) {
                                dao.putContribution(
                                    InvestmentContributionEntity(
                                        id = id(),
                                        assetId = asset.id,
                                        accountId = item.accountId,
                                        amount = item.amount,
                                        transactionId = item.id,
                                        createdAtMillis = item.dateMillis
                                    )
                                )
                            }
                        }
                    }
                }
            }

            dao.deleteTransaction(item.id)
        }
    }

    suspend fun transfer(
        fromId: String,
        toId: String,
        amount: Long,
        note: String = "",
        dateMillis: Long = System.currentTimeMillis()
    ) = db.withTransaction {
        require(fromId != toId && amount > 0) { "Rekening atau nominal tidak valid" }
        require(dateMillis > 0L) { "Tanggal transaksi tidak valid" }
        val from = dao.account(fromId) ?: error("Rekening asal tidak ditemukan")
        val to = dao.account(toId) ?: error("Rekening tujuan tidak ditemukan")
        requireCanHold(from, from.balance - amount, "Saldo tidak cukup")
        dao.putAccount(from.copy(balance = from.balance - amount))
        dao.putAccount(to.copy(balance = to.balance + amount))
        val group = id()
        dao.putTransaction(
            TransactionEntity(id(), "transfer_out", amount, "", fromId, dateMillis, note, transferGroupId = group, categoryId = CategoryIds.TRANSFER)
        )
        dao.putTransaction(
            TransactionEntity(id(), "transfer_in", amount, "", toId, dateMillis, note, transferGroupId = group, categoryId = CategoryIds.TRANSFER)
        )
    }

    suspend fun addBill(provider: String, item: String, total: Long, dueDate: Long, tenor: Int) =
        db.withTransaction {
            require(total > 0 && tenor in listOf(1, 3, 6, 9, 12)) { "Nominal atau tenor tidak valid" }
            val parent = id()
            val base = Calendar.getInstance().apply { timeInMillis = dueDate }
            if (provider.equals("SPayLater", true)) base.set(Calendar.DAY_OF_MONTH, 1)
            val each = total / tenor
            repeat(tenor) { i ->
                val cal = base.clone() as Calendar
                cal.add(Calendar.MONTH, i)
                if (provider.equals("SPayLater", true)) cal.set(Calendar.DAY_OF_MONTH, 1)
                val amount = if (i == tenor - 1) total - each * (tenor - 1) else each
                dao.putBill(
                    BillEntity(
                        id(),
                        provider.trim(),
                        item.trim(),
                        amount,
                        cal.timeInMillis,
                        tenor,
                        i + 1,
                        parentBillId = if (tenor > 1) parent else null
                    )
                )
            }
        }

    suspend fun payBill(billId: String, accountId: String) = db.withTransaction {
        val bill = dao.bill(billId) ?: error("Tagihan tidak ditemukan")
        require(!bill.isPaid) { "Tagihan sudah lunas" }
        val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
        requireCanHold(account, account.balance - bill.amount, "Saldo rekening tidak cukup")
        val txId = id()
        val now = System.currentTimeMillis()
        dao.putAccount(account.copy(balance = account.balance - bill.amount))
        dao.putBill(
            bill.copy(
                isPaid = true,
                paidAccountId = accountId,
                paidAtMillis = now,
                paymentTransactionId = txId
            )
        )
        dao.putTransaction(
            TransactionEntity(
                txId, "expense", bill.amount,
                "", accountId, now, bill.itemName, categoryId = CategoryIds.TAGIHAN
            )
        )
    }

    suspend fun payBills(billsToPay: List<BillEntity>, accountId: String) = db.withTransaction {
        val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
        val requestedIds = billsToPay.map { it.id }.toSet()
        val unpaid = requestedIds.chunked(500).flatMap { dao.unpaidBillsByIds(it) }
        val total = unpaid.sumOf { it.amount }
        require(total > 0) { "Tidak ada tagihan aktif" }
        requireCanHold(account, account.balance - total, "Saldo rekening tidak cukup")
        dao.putAccount(account.copy(balance = account.balance - total))
        val now = System.currentTimeMillis()
        unpaid.forEach {
            val txId = id()
            dao.putBill(
                it.copy(
                    isPaid = true,
                    paidAccountId = accountId,
                    paidAtMillis = now,
                    paymentTransactionId = txId
                )
            )
            dao.putTransaction(
                TransactionEntity(
                    txId, "expense", it.amount,
                    "", accountId, now, it.itemName, categoryId = CategoryIds.TAGIHAN
                )
            )
        }
    }

    suspend fun unpayBill(billId: String) = db.withTransaction {
        val bill = dao.bill(billId) ?: error("Tagihan tidak ditemukan")
        require(bill.isPaid) { "Tagihan belum lunas" }
        val txId = bill.paymentTransactionId
        if (txId != null && dao.transaction(txId) != null) {

            deleteTransactionInternal(txId)
        } else {
            val accountId = bill.paidAccountId
            val account = accountId?.let { dao.account(it) }
            if (account != null) dao.putAccount(account.copy(balance = account.balance + bill.amount))
            dao.putBill(bill.copy(isPaid = false, paidAccountId = null, paidAtMillis = null, paymentTransactionId = null))
        }
    }

    suspend fun deleteBill(billId: String) {
        db.withTransaction { deleteBillInternal(billId) }
    }

    suspend fun deleteBills(ids: List<String>): Int = db.withTransaction {
        val requested = ids.filter { it.isNotBlank() }.distinct()
        require(requested.isNotEmpty()) { "Tidak ada tagihan yang dipilih" }
        var deleted = 0
        for (id in requested) deleted += deleteBillInternal(id)
        require(deleted > 0) { "Tagihan tidak ditemukan" }
        deleted
    }

    private suspend fun deleteBillInternal(billId: String): Int {
        val family = listOfNotNull(dao.bill(billId))
        if (family.isEmpty()) return 0

        family.filter { it.isPaid }.forEach { bill ->
            val txId = bill.paymentTransactionId
            if (txId != null && dao.transaction(txId) != null) {
                deleteTransactionInternal(txId)
            } else {
                val account = bill.paidAccountId?.let { dao.account(it) }
                if (account != null) dao.putAccount(account.copy(balance = account.balance + bill.amount))
            }
        }
        family.forEach { dao.deleteBill(it.id) }
        return family.size
    }

    suspend fun addInvestment(name: String, target: Long?) = db.withTransaction {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Nama aset wajib diisi" }
        require(target == null || target > 0L) { "Target tidak valid" }
        dao.putInvestment(InvestmentEntity(id(), cleanName, target))
    }

    suspend fun addGoal(name: String, target: Long, deadlineMillis: Long?, category: String) = db.withTransaction {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Nama goal wajib diisi" }
        require(target > 0L) { "Target harus lebih dari nol" }
        dao.putInvestment(
            InvestmentEntity(
                id = id(),
                name = cleanName,
                target = target,
                kind = KIND_GOAL,
                deadlineMillis = deadlineMillis,
                category = if (category in GOAL_CATEGORIES) category else "Lainnya"
            )
        )
    }

    suspend fun updateGoal(id: String, name: String, target: Long, deadlineMillis: Long?, category: String) = db.withTransaction {
        val goal = dao.investment(id)?.takeIf { it.kind == KIND_GOAL }
            ?: error("Goal tidak ditemukan")
        require(name.isNotBlank()) { "Nama goal wajib diisi" }
        require(target > 0L) { "Target harus lebih dari nol" }
        dao.putInvestment(
            goal.copy(
                name = name.trim(),
                target = target,
                deadlineMillis = deadlineMillis,
                category = if (category in GOAL_CATEGORIES) category else "Lainnya"
            )
        )
    }

    suspend fun updateInvestment(id: String, name: String, target: Long?) {
        val asset = dao.investment(id)
            ?: error("Aset tidak ditemukan")
        require(name.isNotBlank()) { "Nama aset wajib diisi" }
        dao.putInvestment(asset.copy(name = name.trim(), target = target?.takeIf { it > 0 }))
    }

    suspend fun contribute(assetId: String, accountId: String, amount: Long, adminFee: Long = 0L) = db.withTransaction {
        require(amount > 0) { "Nominal harus lebih dari nol" }
        require(adminFee >= 0) { "Biaya admin tidak valid" }
        val asset = dao.investment(assetId)?.takeIf { !it.archived }
            ?: error("Aset tidak ditemukan")
        val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
        requireCanHold(account, account.balance - amount - adminFee, "Saldo rekening tidak cukup")
        val txId = id()
        val now = System.currentTimeMillis()
        dao.putAccount(account.copy(balance = account.balance - amount - adminFee))
        dao.putInvestment(asset.copy(value = asset.value + amount))
        if (adminFee > 0) {
            dao.putTransaction(
                TransactionEntity(
                    id(), "expense", adminFee, "", accountId, now,
                    "Biaya admin setor ke ${asset.name}", feeAssetId = assetId, categoryId = CategoryIds.ADMIN_BANK
                )
            )
        }
        dao.putTransaction(
            TransactionEntity(
                txId, "expense", amount, "", accountId, now,
                "Setor ke ${asset.name}", assetId, categoryId = investmentCategoryId(asset)
            )
        )
        dao.putContribution(
            InvestmentContributionEntity(id(), assetId, accountId, amount, txId, now)
        )
    }

    suspend fun addHolding(platformId: String, name: String, type: String, cost: Long) = db.withTransaction {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Nama aset wajib diisi" }
        require(type in HOLDING_TYPES) { "Jenis aset tidak valid" }
        require(cost > 0) { "Nominal harus lebih dari nol" }
        val platform = dao.investment(platformId)?.takeIf { !it.archived }
            ?: error("Platform tidak ditemukan")
        val available = platform.value - dao.holdingsForPlatform(platformId).sumOf { it.cost }
        require(cost <= available) { "Saldo platform tidak cukup (tersedia $available)" }
        dao.putHolding(InvestmentHoldingEntity(id(), platformId, cleanName, type, cost, System.currentTimeMillis()))
    }

    suspend fun deleteHolding(holdingId: String) = db.withTransaction {
        dao.deleteHolding(holdingId)
    }

    suspend fun withdraw(assetId: String, accountId: String, amount: Long, adminFee: Long = 0L) = db.withTransaction {
        require(amount > 0) { "Nominal harus lebih dari nol" }
        require(adminFee >= 0) { "Biaya admin tidak valid" }
        require(adminFee <= amount) { "Biaya admin melebihi nominal tarik" }
        val asset = dao.investment(assetId)?.takeIf { !it.archived }
            ?: error("Aset tidak ditemukan")
        val available = asset.value - dao.holdingsForPlatform(assetId).sumOf { it.cost }
        require(available >= amount) { "Saldo platform tidak cukup (tersedia $available)" }
        val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
        val now = System.currentTimeMillis()
        dao.putAccount(account.copy(balance = account.balance + amount))
        dao.putInvestment(asset.copy(value = asset.value - amount))
        dao.putTransaction(
            TransactionEntity(
                id(), "income", amount, "", accountId, now,
                "Tarik dari ${asset.name}", assetId, categoryId = investmentCategoryId(asset)
            )
        )
        if (adminFee > 0) {
            dao.putAccount(account.copy(balance = account.balance + amount - adminFee))
            dao.putTransaction(
                TransactionEntity(
                    id(), "expense", adminFee, "", accountId, now,
                    "Biaya admin tarik dari ${asset.name}", feeAssetId = assetId, categoryId = CategoryIds.ADMIN_BANK
                )
            )
        }

        var left = amount
        dao.contributions(assetId).sortedBy { it.createdAtMillis }.forEach { c ->
            if (left <= 0) return@forEach
            if (c.amount <= left) {
                left -= c.amount
                dao.deleteContribution(c.id)
            } else {
                dao.putContribution(c.copy(amount = c.amount - left))
                left = 0
            }
        }
        require(left == 0L) { "Data kontribusi investasi tidak konsisten" }
    }

    suspend fun deleteInvestment(assetId: String) = db.withTransaction {
        val asset = dao.investment(assetId) ?: return@withTransaction
        val contributions = dao.contributions(assetId)
        contributions.groupBy { it.accountId }.forEach { (accountId, lots) ->
            val total = lots.sumOf { it.amount }
            if (total > 0) {
                val account = dao.account(accountId) ?: error("Rekening kontribusi tidak ditemukan")
                dao.putAccount(account.copy(balance = account.balance + total))
            }
        }

        dao.feeTransactionsForInvestment(assetId).groupBy { it.accountId }.forEach { (accountId, fees) ->
            val account = dao.account(accountId) ?: error("Rekening biaya admin tidak ditemukan")
            dao.putAccount(account.copy(balance = account.balance + fees.sumOf { it.amount }))
            fees.forEach { dao.deleteTransaction(it.id) }
        }

        dao.transactionsForInvestment(assetId).forEach { transaction ->
            dao.deleteTransaction(transaction.id)
        }
        dao.deleteContributions(assetId)
        dao.deleteHoldingsForPlatform(assetId)
        dao.deleteSchedulesForAsset(assetId)
        dao.putInvestment(asset.copy(value = 0L, archived = true))
    }

    suspend fun addSchedule(assetId: String, accountId: String, amount: Long, dayOfWeek: Int) {
        require(amount > 0) { "Nominal harus lebih dari nol" }
        require(dayOfWeek in 1..7) { "Hari tidak valid" }
        val asset = dao.investment(assetId)?.takeIf { !it.archived }
            ?: error("Aset tidak ditemukan")
        dao.account(accountId) ?: error("Rekening tidak ditemukan")
        dao.putSchedule(
            ScheduledInvestmentEntity(
                id = id(),
                assetId = assetId,
                accountId = accountId,
                amount = amount,
                dayOfWeek = dayOfWeek,
                enabled = true,
                lastRunMillis = null,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun setScheduleEnabled(scheduleId: String, enabled: Boolean) {
        val s = dao.allSchedules().firstOrNull { it.id == scheduleId } ?: return
        dao.putSchedule(s.copy(enabled = enabled))
    }

    suspend fun deleteSchedule(scheduleId: String) {
        dao.deleteSchedule(scheduleId)
    }

    data class SalaryRun(
        val note: String,
        val accountName: String,
        val amount: Long,
        val balanceAfter: Long,
        val frequency: String
    )

    data class InvestmentRun(
        val assetName: String,
        val accountName: String,
        val amount: Long
    )

    data class ScheduleFailure(
        val key: String,
        val message: String
    )

    data class ScheduleRunResult(
        val investmentRuns: List<InvestmentRun>,
        val salaryRuns: List<SalaryRun>,
        val failures: List<ScheduleFailure> = emptyList()
    )

    suspend fun processDueSchedules(
        now: Long = System.currentTimeMillis(),
        maxCatchupDays: Int = 30
    ): ScheduleRunResult {
        val investmentRuns = mutableListOf<InvestmentRun>()
        val salaryRuns = mutableListOf<SalaryRun>()
        val failures = mutableListOf<ScheduleFailure>()
        val earliest = now - maxCatchupDays.coerceIn(1, 365) * 86_400_000L

        for (initial in dao.allSchedules()) {
            if (!initial.enabled) continue
            val asset = dao.investment(initial.assetId)
            var schedule = initial
            var dueAt = nextWeeklyDue(schedule, now)
            while (dueAt != null && dueAt <= now) {
                val occurrenceAt = dueAt
                if (occurrenceAt < earliest) {

                    dao.putSchedule(schedule.copy(lastRunMillis = earliest))
                    schedule = schedule.copy(lastRunMillis = earliest)
                    dueAt = nextWeeklyDue(schedule, now)
                    continue
                }
                try {
                    db.withTransaction {

                        val current = dao.allSchedules().firstOrNull { it.id == schedule.id }
                            ?: return@withTransaction
                        if (!current.enabled || (current.lastRunMillis ?: Long.MIN_VALUE) >= occurrenceAt) {
                            return@withTransaction
                        }
                        val currentAsset = dao.investment(current.assetId)?.takeIf { !it.archived }
                            ?: error("Aset tidak ditemukan")
                        val account = dao.account(current.accountId) ?: error("Rekening tidak ditemukan")
                        requireCanHold(account, account.balance - current.amount, "Saldo rekening tidak cukup")
                        val txId = id()
                        dao.putAccount(account.copy(balance = account.balance - current.amount))
                        dao.putInvestment(currentAsset.copy(value = currentAsset.value + current.amount))
                        dao.putTransaction(
                            TransactionEntity(txId, "expense", current.amount, "", current.accountId,
                                occurrenceAt, "Setor terjadwal ke ${currentAsset.name}", current.assetId,
                                categoryId = investmentCategoryId(currentAsset))
                        )
                        dao.putContribution(
                            InvestmentContributionEntity(id(), current.assetId, current.accountId,
                                current.amount, txId, occurrenceAt)
                        )
                        dao.putSchedule(current.copy(lastRunMillis = occurrenceAt))
                    }

                    val updated = dao.allSchedules().firstOrNull { it.id == schedule.id }
                    if (updated != null && updated.lastRunMillis == occurrenceAt) {
                        val from = dao.account(schedule.accountId)
                        investmentRuns += InvestmentRun(asset?.name ?: "Investasi", from?.name ?: "Rekening", schedule.amount)
                        schedule = updated
                    } else {
                        schedule = updated ?: schedule
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failures += ScheduleFailure(
                        key = failureKey("invest", schedule.id, occurrenceAt, schedule.amount, schedule.accountId, schedule.assetId),
                        message = "${asset?.name ?: "Investasi"}: ${e.message ?: "gagal diproses"}"
                    )

                    break
                }
                dueAt = nextWeeklyDue(schedule, now)
            }
        }

        for (initial in dao.allSalaries()) {
            if (!initial.enabled) continue
            var schedule = initial
            var dueAt = nextSalaryDue(schedule, now)
            while (dueAt != null && dueAt <= now) {
                val occurrenceAt = dueAt
                if (occurrenceAt < earliest) {
                    dao.putSalary(schedule.copy(lastRunMillis = earliest))
                    schedule = schedule.copy(lastRunMillis = earliest)
                    dueAt = nextSalaryDue(schedule, now)
                    continue
                }
                try {
                    var inserted = false
                    db.withTransaction {
                        val current = dao.allSalaries().firstOrNull { it.id == schedule.id }
                            ?: return@withTransaction
                        if (!current.enabled || (current.lastRunMillis ?: Long.MIN_VALUE) >= occurrenceAt) {
                            return@withTransaction
                        }
                        val account = dao.account(current.accountId)
                            ?: error("Rekening tidak ditemukan")
                        dao.putAccount(account.copy(balance = account.balance + current.amount))
                        dao.putTransaction(
                            TransactionEntity(id(), "income", current.amount, "", current.accountId,
                                occurrenceAt, current.note.ifBlank { "Gaji" }, categoryId = CategoryIds.GAJI)
                        )
                        dao.putSalary(current.copy(lastRunMillis = occurrenceAt))
                        inserted = true
                    }
                    val updated = dao.allSalaries().firstOrNull { it.id == schedule.id }
                    if (inserted) {
                        val account = dao.account(schedule.accountId)
                        salaryRuns += SalaryRun(
                            note = schedule.note.ifBlank { "Gaji" },
                            accountName = account?.name ?: "Rekening",
                            amount = schedule.amount,
                            balanceAfter = account?.balance ?: 0L,
                            frequency = schedule.frequency
                        )
                    }
                    if (updated == null) break
                    schedule = updated
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failures += ScheduleFailure(
                        key = failureKey("salary", schedule.id, occurrenceAt, schedule.amount, schedule.accountId),
                        message = "${schedule.note.ifBlank { "Gaji" }}: ${e.message ?: "gagal diproses"}"
                    )
                    break
                }
                dueAt = nextSalaryDue(schedule, now)
            }
        }
        return ScheduleRunResult(investmentRuns, salaryRuns, failures)
    }

    private fun failureKey(vararg parts: Any?): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(parts.joinToString("|").toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun nextWeeklyDue(s: ScheduledInvestmentEntity, now: Long): Long? {
        val anchor = s.lastRunMillis ?: s.createdAtMillis.takeIf { it > 0 } ?: now
        val candidate = Calendar.getInstance().apply {
            timeInMillis = anchor
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (s.lastRunMillis != null) add(Calendar.DAY_OF_YEAR, 1)
            while (get(Calendar.DAY_OF_WEEK) != s.dayOfWeek) add(Calendar.DAY_OF_YEAR, 1)
        }

        if (s.lastRunMillis == null && candidate.get(Calendar.YEAR) == Calendar.getInstance().apply { timeInMillis = anchor }.get(Calendar.YEAR) &&
            candidate.get(Calendar.DAY_OF_YEAR) == Calendar.getInstance().apply { timeInMillis = anchor }.get(Calendar.DAY_OF_YEAR)) {
            return maxOf(anchor, candidate.timeInMillis).takeIf { it <= now }
        }
        return candidate.timeInMillis.takeIf { it <= now }
    }

    private fun nextSalaryDue(s: SalaryScheduleEntity, now: Long): Long? {
        val anchor = s.lastRunMillis ?: s.createdAtMillis.takeIf { it > 0 } ?: now
        val due = Calendar.getInstance().apply {
            timeInMillis = anchor
            set(Calendar.HOUR_OF_DAY, s.hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (s.lastRunMillis != null) {
            when (s.frequency) {
                "daily" -> due.add(Calendar.DAY_OF_YEAR, 1)
                "biweekly" -> due.add(Calendar.DAY_OF_YEAR, 14)
                "monthly" -> {
                    val targetDay = Calendar.getInstance().apply { timeInMillis = s.createdAtMillis }.get(Calendar.DAY_OF_MONTH)
                    due.set(Calendar.DAY_OF_MONTH, 1)
                    due.add(Calendar.MONTH, 1)
                    due.set(Calendar.DAY_OF_MONTH, minOf(targetDay, due.getActualMaximum(Calendar.DAY_OF_MONTH)))
                }
                else -> return null
            }
        } else if (due.timeInMillis < anchor) {

            when (s.frequency) {
                "daily" -> due.add(Calendar.DAY_OF_YEAR, 1)
                "biweekly" -> due.add(Calendar.DAY_OF_YEAR, 14)
                "monthly" -> {
                    val targetDay = Calendar.getInstance().apply { timeInMillis = s.createdAtMillis }.get(Calendar.DAY_OF_MONTH)
                    due.set(Calendar.DAY_OF_MONTH, 1)
                    due.add(Calendar.MONTH, 1)
                    due.set(Calendar.DAY_OF_MONTH, minOf(targetDay, due.getActualMaximum(Calendar.DAY_OF_MONTH)))
                }
                else -> return null
            }
        }
        return due.timeInMillis.takeIf { it <= now }
    }

    suspend fun addSalary(
        accountId: String,
        amount: Long,
        frequency: String,
        note: String = "Gaji",
        hourOfDay: Int = 9
    ) {
        require(amount > 0) { "Nominal harus lebih dari nol" }
        require(frequency in listOf("daily", "biweekly", "monthly")) { "Frekuensi tidak valid" }
        require(hourOfDay in 0..23) { "Jam tidak valid" }
        dao.account(accountId) ?: error("Rekening tidak ditemukan")
        dao.putSalary(
            SalaryScheduleEntity(
                id = id(),
                accountId = accountId,
                amount = amount,
                frequency = frequency,
                enabled = true,
                lastRunMillis = null,
                note = note.trim().ifBlank { "Gaji" },
                createdAtMillis = System.currentTimeMillis(),
                hourOfDay = hourOfDay
            )
        )
    }

    suspend fun setSalaryEnabled(id: String, enabled: Boolean) {
        val s = dao.allSalaries().firstOrNull { it.id == id } ?: return
        dao.putSalary(s.copy(enabled = enabled))
    }

    suspend fun updateSalary(
        id: String,
        accountId: String,
        amount: Long,
        frequency: String,
        note: String,
        hourOfDay: Int = 9
    ) {
        require(amount > 0) { "Nominal harus lebih dari nol" }
        require(frequency in listOf("daily", "biweekly", "monthly"))
        require(hourOfDay in 0..23) { "Jam tidak valid" }
        val s = dao.allSalaries().firstOrNull { it.id == id } ?: error("Jadwal gaji tidak ditemukan")
        dao.account(accountId) ?: error("Rekening tidak ditemukan")
        dao.putSalary(
            s.copy(
                accountId = accountId,
                amount = amount,
                frequency = frequency,
                note = note.trim().ifBlank { "Gaji" },
                hourOfDay = hourOfDay
            )
        )
    }

    suspend fun deleteSalary(id: String) {
        dao.deleteSalary(id)
    }

    suspend fun addDebt(
        type: String,
        person: String,
        description: String,
        amount: Long,
        dueDateMillis: Long? = null
    ) {
        require(type == "piutang" || type == "utang")
        require(amount > 0)
        dao.putDebt(
            DebtEntity(
                id(), type, person.trim(), description.trim(), amount,
                createdAtMillis = System.currentTimeMillis(),
                dueDateMillis = dueDateMillis
            )
        )
    }

    suspend fun updateDebt(
        debtId: String,
        person: String,
        description: String,
        amount: Long,
        dueDateMillis: Long?
    ) = db.withTransaction {
        val debt = dao.debt(debtId) ?: error("Data tidak ditemukan")
        val name = person.trim()
        require(name.isNotEmpty()) { "Nama orang wajib diisi" }
        require(amount > 0L) { "Nominal harus lebih dari nol" }
        require(amount >= debt.paidAmount) {
            "Nominal tidak boleh lebih kecil dari yang sudah ${if (debt.type == "piutang") "diterima" else "dibayar"}"
        }
        val settled = debt.paidAmount >= amount
        val now = System.currentTimeMillis()
        dao.putDebt(
            debt.copy(
                person = name,
                description = description.trim(),
                amount = amount,
                dueDateMillis = dueDateMillis,
                isPaid = settled,
                paidAtMillis = if (settled) (debt.paidAtMillis ?: now) else null
            )
        )
    }

    suspend fun payDebt(debtId: String, accountId: String, amount: Long) = db.withTransaction {
        val debt = dao.debt(debtId) ?: error("Data tidak ditemukan")
        require(!debt.isPaid && debt.remaining > 0L) { "Sudah ditandai lunas" }
        require(amount > 0L) { "Nominal harus lebih dari nol" }
        require(amount <= debt.remaining) { "Nominal melebihi sisa yang harus dibayar" }
        val account = dao.account(accountId) ?: error("Rekening tidak ditemukan")
        val now = System.currentTimeMillis()
        val txId = id()
        val newPaid = debt.paidAmount + amount
        val settled = newPaid >= debt.amount
        val isUtang = debt.type == "utang"
        val label = when {
            settled && debt.paidAmount == 0L -> if (isUtang) "Pelunasan utang" else "Pelunasan piutang"
            settled -> if (isUtang) "Pelunasan utang (cicilan terakhir)" else "Pelunasan piutang (cicilan terakhir)"
            else -> if (isUtang) "Cicilan utang" else "Cicilan piutang"
        }
        val note = if (debt.description.isBlank()) label else "$label · ${debt.description}"
        if (isUtang) {
            requireCanHold(account, account.balance - amount, "Saldo rekening tidak cukup")
            dao.putAccount(account.copy(balance = account.balance - amount))
        } else {
            dao.putAccount(account.copy(balance = account.balance + amount))
        }
        dao.putTransaction(
            TransactionEntity(
                txId, if (isUtang) "expense" else "income", amount,
                "", accountId, now, note, debtId = debt.id, categoryId = CategoryIds.UTANG
            )
        )
        dao.putDebt(
            debt.copy(
                paidAmount = newPaid,
                isPaid = settled,
                paidAtMillis = if (settled) now else null,
                paidAccountId = accountId,
                paymentTransactionId = txId
            )
        )
    }

    suspend fun markDebtPaid(debt: DebtEntity, accountId: String) =
        payDebt(debt.id, accountId, debt.remaining)

    suspend fun markDebtUnpaid(debt: DebtEntity) = db.withTransaction {
        val current = dao.debt(debt.id) ?: return@withTransaction
        require(current.paidAmount > 0L) { "Belum ada pembayaran" }
        val last = dao.latestDebtPayment(current.id)
        if (last != null) {
            deleteTransactionInternal(last.id)
        } else {
            val account = current.paidAccountId?.let { dao.account(it) }
            if (account != null) {
                val restored = if (current.type == "piutang") account.balance - current.paidAmount else account.balance + current.paidAmount
                dao.putAccount(account.copy(balance = restored))
            }
            dao.putDebt(current.copy(paidAmount = 0L, isPaid = false, paidAtMillis = null, paidAccountId = null, paymentTransactionId = null))
        }
    }

    suspend fun deleteDebt(debtId: String) = db.withTransaction {
        val debt = dao.debt(debtId) ?: return@withTransaction
        val payments = dao.transactionsForDebt(debtId)
        if (payments.isNotEmpty()) {
            payments.forEach { deleteTransactionInternal(it.id) }
        } else if (debt.paidAmount > 0L) {
            val account = debt.paidAccountId?.let { dao.account(it) }
            if (account != null) {
                val restored = if (debt.type == "piutang") account.balance - debt.paidAmount else account.balance + debt.paidAmount
                dao.putAccount(account.copy(balance = restored))
            }
        }
        dao.deleteDebt(debtId)
    }

    private fun investmentCategoryId(asset: InvestmentEntity) =
        if (asset.isGoal) CategoryIds.TABUNGAN else CategoryIds.INVESTASI

    suspend fun addCategory(name: String, kind: String, icon: String, color: Long): CategoryEntity = db.withTransaction {
        val clean = name.trim()
        require(clean.isNotBlank()) { "Nama kategori wajib diisi" }
        require(kind == CATEGORY_KIND_EXPENSE || kind == CATEGORY_KIND_INCOME) { "Jenis kategori tidak valid" }
        require(dao.allCategories().none { it.name.equals(clean, ignoreCase = true) }) { "Nama kategori sudah digunakan" }
        val created = CategoryEntity(id(), clean, kind, icon, color, dao.maxCategorySortOrder() + 1, isSystem = false)
        dao.putCategory(created)
        created
    }

    suspend fun updateCategory(categoryId: String, name: String, icon: String, color: Long) = db.withTransaction {
        val current = dao.category(categoryId) ?: error("Kategori tidak ditemukan")
        val clean = if (current.isSystem) current.name else name.trim()
        require(clean.isNotBlank()) { "Nama kategori wajib diisi" }
        require(dao.allCategories().none { it.id != categoryId && it.name.equals(clean, ignoreCase = true) }) {
            "Nama kategori sudah digunakan"
        }
        dao.putCategory(current.copy(name = clean, icon = icon, color = color))
    }

    suspend fun deleteCategory(categoryId: String): Int = db.withTransaction {
        val current = dao.category(categoryId) ?: error("Kategori tidak ditemukan")
        require(!current.isSystem) { "Kategori sistem tidak bisa dihapus" }
        val moved = dao.countTransactionsForCategory(categoryId)
        dao.reassignCategory(categoryId, CategoryIds.LAINNYA)
        dao.deleteCategory(categoryId)
        moved
    }

    suspend fun categoryUsage(categoryId: String): Int = dao.countTransactionsForCategory(categoryId)

    suspend fun snapshot(): BackupData = db.withTransaction {
        BackupData(
            accounts = dao.allAccounts(),
            transactions = dao.allTransactions(),
            bills = dao.allBills(),
            investments = dao.allInvestments(),
            contributions = dao.allContributions(),
            debts = dao.allDebts(),
            schedules = dao.allSchedules(),
            salaries = dao.allSalaries(),
            holdings = dao.allHoldings(),
            categories = dao.allCategories()
        )
    }

    suspend fun exportJson(): String = BackupCodec.encode(snapshot())

    



    suspend fun importJson(json: String): BackupData {
        val decoded = if (BackupCodec.isLegacySakuMe(json)) {
            BackupCodec.decodeLegacySakuMe(json)
        } else {
            BackupCodec.decode(json)
        }
        return importJsonDecoded(decoded)
    }

    suspend fun importJson(
        context: android.content.Context,
        json: String,
        password: CharArray? = null
    ): BackupData = importJsonDecoded(BackupCodec.decodeMaybeEncrypted(context, json, password))

    suspend fun importDecoded(decoded: BackupData): BackupData = importJsonDecoded(decoded)

    private suspend fun importJsonDecoded(decoded: BackupData): BackupData = db.withTransaction {
        val data = normalizeBills(normalizeDebts(normalizeAccounts(CategoryBackfill.apply(decoded))))
        validateBackup(data)
        dao.clearAccounts()
        dao.clearTransactions()
        dao.clearCategories()
        dao.clearBills()
        dao.clearInvestments()
        dao.clearContributions()
        dao.clearHoldings()
        dao.clearDebts()
        dao.clearSchedules()
        dao.clearSalaries()
        dao.putAccounts(data.accounts)
        dao.putCategories(data.categories)
        dao.putTransactions(data.transactions)
        dao.putBills(data.bills)
        dao.putInvestments(data.investments)
        dao.putContributions(data.contributions)
        dao.putHoldings(data.holdings)
        dao.putDebts(data.debts)
        dao.putSchedules(data.schedules)
        dao.putSalaries(data.salaries)
        data
    }
    private fun normalizeAccounts(data: BackupData): BackupData = data.copy(
        accounts = data.accounts.map { a ->
            when {
                a.isCredit && a.type != ACCOUNT_TYPE_CREDIT -> a.copy(type = ACCOUNT_TYPE_CREDIT)
                !a.isCredit && a.creditLimit != null -> a.copy(creditLimit = null)
                else -> a
            }
        }
    )

    private fun normalizeDebts(data: BackupData): BackupData {
        val txs = data.transactions.toMutableList()
        val debts = data.debts.map { d ->
            if (d.isPaid && d.paidAmount == 0L) {
                val idx = txs.indexOfFirst { it.id == d.paymentTransactionId && it.debtId == null }
                if (idx >= 0) txs[idx] = txs[idx].copy(debtId = d.id)
                d.copy(paidAmount = d.amount)
            } else d
        }
        return data.copy(transactions = txs, debts = debts)
    }

    private fun normalizeBills(data: BackupData): BackupData {
        val accountIds = data.accounts.map { it.id }.toSet()
        val txById = data.transactions.associateBy { it.id }
        val claimed = HashSet<String>()
        data.debts.mapNotNullTo(claimed) { it.paymentTransactionId }
        data.bills.forEach { b ->
            val tx = b.paymentTransactionId?.let { txById[it] }
            if (b.isPaid && tx != null && tx.type == "expense" && tx.amount == b.amount) claimed += tx.id
        }

        val bills = data.bills.map { bill ->
            if (!bill.isPaid) {
                return@map bill.copy(paidAccountId = null, paidAtMillis = null, paymentTransactionId = null)
            }
            val accId = bill.paidAccountId?.takeIf { it in accountIds }
            val linked = bill.paymentTransactionId?.let { txById[it] }
                ?.takeIf { it.type == "expense" && it.amount == bill.amount && it.debtId == null }

            val tx = linked ?: data.transactions
                .asSequence()
                .filter {
                    it.type == "expense" && it.amount == bill.amount && it.debtId == null &&
                        it.transferGroupId == null && it.id !in claimed &&
                        it.category == "Tagihan ${bill.provider}" &&
                        (accId == null || it.accountId == accId)
                }
                .minByOrNull { Math.abs(it.dateMillis - (bill.paidAtMillis ?: bill.dueDateMillis)) }
                ?.also { claimed += it.id }

            bill.copy(
                paidAccountId = tx?.accountId ?: accId,
                paidAtMillis = bill.paidAtMillis ?: tx?.dateMillis ?: bill.dueDateMillis,
                paymentTransactionId = tx?.id
            )
        }
        return data.copy(bills = bills)
    }

    private fun validateBackup(data: BackupData) {
        val accountIds = data.accounts.map { it.id }.toSet()
        val assetIds = data.investments.map { it.id }.toSet()
        val transactionIds = data.transactions.map { it.id }.toSet()
        val categoryIds = data.categories.map { it.id }.toSet()
        require(categoryIds.size == data.categories.size) { "Backup memiliki ID kategori duplikat" }
        require(data.categories.all {
            it.id.isNotBlank() && it.name.isNotBlank() &&
                it.kind in setOf(CATEGORY_KIND_EXPENSE, CATEGORY_KIND_INCOME, CATEGORY_KIND_BOTH, CATEGORY_KIND_TRANSFER)
        }) { "Backup memiliki kategori tidak valid" }
        require(DefaultCategories.systemIds.all { it in categoryIds }) { "Backup tidak memuat kategori sistem" }
        require(data.transactions.all { it.categoryId in categoryIds }) { "Backup memiliki transaksi dengan kategori tidak dikenal" }
        require(accountIds.size == data.accounts.size) { "Backup memiliki ID rekening duplikat" }
        require(assetIds.size == data.investments.size) { "Backup memiliki ID investasi duplikat" }
        require(transactionIds.size == data.transactions.size) { "Backup memiliki ID transaksi duplikat" }
        
        require(data.accounts.all { it.name.isNotBlank() }) { "Backup memiliki rekening tidak valid" }
        require(data.accounts.all { a ->
            val limit = a.creditLimit
            limit == null || (a.isCredit && limit > 0L)
        }) { "Backup memiliki batas limit kredit yang tidak valid" }
        require(data.transactions.all {
            it.amount > 0L && it.type in setOf("income", "expense", "transfer_in", "transfer_out") &&
                it.accountId in accountIds && it.dateMillis > 0L
        }) { "Backup memiliki transaksi tidak valid" }
        val groupedTransfers = data.transactions.filter { it.transferGroupId != null }.groupBy { it.transferGroupId }
        require(groupedTransfers.values.all { group ->
            group.size == 2 &&
                group.count { it.type == "transfer_out" } == 1 &&
                group.count { it.type == "transfer_in" } == 1 &&
                group.map { it.amount }.distinct().size == 1
        }) { "Backup memiliki transfer yang tidak berpasangan" }
        require(data.contributions.all {
            it.amount > 0L && it.accountId in accountIds && it.assetId in assetIds && it.transactionId.isNotBlank()
        }) { "Backup memiliki kontribusi investasi yang tidak valid" }
        require(data.holdings.all {
            it.cost > 0L && it.platformId in assetIds && it.type in HOLDING_TYPES && it.name.isNotBlank()
        }) { "Backup memiliki aset investasi yang tidak valid" }
        require(data.transactions.all { it.investmentAssetId == null || it.investmentAssetId in assetIds }) { "Backup memiliki transaksi investasi yang tidak valid" }
        require(data.schedules.all {
            it.amount > 0L && it.accountId in accountIds && it.assetId in assetIds && it.dayOfWeek in 1..7
        }) { "Backup memiliki jadwal investasi yang tidak valid" }
        require(data.salaries.all {
            it.amount > 0L && it.accountId in accountIds && it.frequency in setOf("daily", "biweekly", "monthly") && it.hourOfDay in 0..23
        }) { "Backup memiliki jadwal gaji yang tidak valid" }
        require(data.bills.all {
            it.amount > 0L && it.tenorMonths > 0 && it.installmentIndex in 1..it.tenorMonths &&
                (it.paidAccountId == null || it.paidAccountId in accountIds)
        }) { "Backup memiliki tagihan dengan nominal/rekening pembayaran tidak valid" }
        require(data.bills.all { bill ->
            if (!bill.isPaid) {
                bill.paidAccountId == null && bill.paidAtMillis == null && bill.paymentTransactionId == null
            } else {
                val txId = bill.paymentTransactionId
                val tx = txId?.let { id -> data.transactions.firstOrNull { it.id == id } }
                bill.paidAtMillis != null &&
                    (txId == null || (tx != null && tx.type == "expense" && tx.amount == bill.amount &&
                        (bill.paidAccountId == null || tx.accountId == bill.paidAccountId)))
            }
        }) { "Backup memiliki status pembayaran tagihan yang tidak konsisten" }
        val debtIds = data.debts.map { it.id }.toSet()
        require(debtIds.size == data.debts.size) { "Backup memiliki ID utang/piutang duplikat" }
        require(data.transactions.all { it.debtId == null || it.debtId in debtIds }) {
            "Backup memiliki transaksi yang terhubung ke utang/piutang tidak dikenal"
        }
        require(data.debts.all {
            it.amount > 0L && it.type in setOf("utang", "piutang") &&
                it.paidAmount in 0L..it.amount && it.isPaid == (it.paidAmount == it.amount) &&
                (it.paidAccountId == null || it.paidAccountId in accountIds)
        }) { "Backup memiliki utang/piutang tidak valid" }
        require(data.debts.all { debt ->
            val expectedType = if (debt.type == "utang") "expense" else "income"
            val payments = data.transactions.filter { it.debtId == debt.id }
            payments.all { it.type == expectedType } && payments.sumOf { it.amount } <= debt.paidAmount
        }) { "Backup memiliki status pembayaran utang/piutang yang tidak konsisten" }
    }

}
