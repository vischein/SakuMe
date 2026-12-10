package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.CategoryIds
import com.sakume.personalfinance.data.TransactionEntity
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormDialog
import com.sakume.personalfinance.ui.components.MessageDialog
import com.sakume.personalfinance.ui.pickableCategories
import com.sakume.personalfinance.ui.rupiah

private sealed interface EditLookup {
    data object Loading : EditLookup
    data class Done(val tx: TransactionEntity?) : EditLookup
}

@Composable
fun AddTransactionDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    FormDialog(
        title = "Transaksi baru",
        fields = listOf("Nominal", "Catatan (opsional)"),
        options = listOf("expense", "income"),
        optionLabel = "",
        optionBeforeField = 0,
        optionDisplay = { if (it == "expense") "Pengeluaran" else "Pemasukan" },
        extraOptions = accounts.map { it.name },
        extraOptionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
        extraOptionLabel = "Rekening",
        requiredFields = setOf(0),
        includeTransactionDate = true,
        categoryOptionsFor = { type -> pickableCategories(categories, type) },
        onDismiss = { onDismiss() }
    ) { v ->
        val amount = v[0].filter { it.isDigit() }.toLongOrNull() ?: 0L
        val date = v.getOrNull(2)?.toLongOrNull() ?: System.currentTimeMillis()
        val type = v.getOrElse(3) { "expense" }
        val accName = v.getOrElse(4) { accounts.firstOrNull()?.name.orEmpty() }
        val acc = accounts.firstOrNull { it.name == accName }
        val note = v.getOrElse(1) { "" }.trim()
        val categoryId = v.getOrElse(5) { CategoryIds.LAINNYA }
        when {
            accounts.isEmpty() -> "Tambahkan rekening terlebih dahulu"
            acc == null -> "Pilih rekening"
            amount <= 0 -> "Nominal harus lebih dari nol"
            else -> vm.attempt { addTransaction(type, amount, categoryId, acc.id, date, note) }
        }
    }
}

@Composable
fun EditTransactionDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val lockedTxIds = remember(bills, debts) {
        (bills.mapNotNull { it.paymentTransactionId } + debts.mapNotNull { it.paymentTransactionId }).toSet()
    }
    val editId = targetId
    val editLookup by produceState<EditLookup>(EditLookup.Loading, editId) {
        value = EditLookup.Done(vm.transactionById(editId))
    }
    val tx = (editLookup as? EditLookup.Done)?.tx
    if (editLookup is EditLookup.Loading) {
        Unit
    } else if (tx == null) {
        onDismiss()
    } else {
        val linked = tx.transferGroupId != null || tx.debtId != null ||
            tx.investmentAssetId != null || tx.feeAssetId != null ||
            tx.id in lockedTxIds
        if (linked || (tx.type != "income" && tx.type != "expense")) {
            MessageDialog(
                title = "Transaksi tidak dapat diedit",
                message = "Transaksi ini terkait fitur lain. Ubah melalui layar asalnya.",
                onDismiss = { onDismiss() }
            )
        } else {
            FormDialog(
                title = "Edit transaksi",
                fields = listOf("Nominal", "Catatan (opsional)"),
                options = listOf(tx.type),
                optionLabel = "",
                optionBeforeField = 0,
                optionDisplay = { if (it == "expense") "Pengeluaran" else "Pemasukan" },
                extraOptions = accounts.map { it.name },
                initialExtraIndex = accounts.indexOfFirst { it.id == tx.accountId }.coerceAtLeast(0),
                extraOptionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
                extraOptionLabel = "Rekening",
                initialValues = listOf(tx.amount.toString(), tx.note),
                includeTransactionDate = true,
                initialTransactionDateMillis = tx.dateMillis,
                requiredFields = setOf(0),
                categoryOptionsFor = { type -> pickableCategories(categories, type) },
                initialCategoryId = tx.categoryId,
                onDismiss = { onDismiss() }
            ) { v ->
                val amount = v[0].filter { it.isDigit() }.toLongOrNull() ?: 0L
                val date = v.getOrNull(2)?.toLongOrNull() ?: tx.dateMillis
                val type = v.getOrElse(3) { tx.type }
                val accountName = v.getOrElse(4) { accounts.firstOrNull { it.id == tx.accountId }?.name.orEmpty() }
                val account = accounts.firstOrNull { it.name == accountName }
                if (type != tx.type) {
                    "Jenis transaksi tidak dapat diubah saat edit"
                } else if (account == null) {
                    "Pilih rekening"
                } else {
                    val note = v[1].trim()
                    val categoryId = v.getOrElse(5) { tx.categoryId }
                    vm.attempt { updateTransaction(tx.id, amount, categoryId, note, date, account.id) }
                }
            }
        }
    }
}

@Composable
fun DeleteTransactionDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val txId = targetId
    ConfirmDialog(
        title = "Hapus transaksi? Saldo rekening akan disesuaikan kembali.",
        confirm = { vm.attempt { deleteTransaction(txId) } },
        cancel = { onDismiss() }
    )
}

@Composable
fun DeleteTransactionsDialog(vm: FinanceViewModel, targetIds: List<String>, onDismiss: () -> Unit) {
    val ids = targetIds
    ConfirmDialog(
        title = "Hapus ${ids.size} transaksi? Saldo rekening akan dikembalikan.",
        confirm = { vm.attempt { deleteTransactions(ids) } },
        cancel = { onDismiss() }
    )
}
