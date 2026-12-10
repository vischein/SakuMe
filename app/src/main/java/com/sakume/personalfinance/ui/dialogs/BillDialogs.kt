package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.AccountPickerDialog
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormDialog

@Composable
fun AddBillDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val bills by vm.bills.collectAsStateWithLifecycle()
    FormDialog(
        title = "Tambah tagihan",
        fields = listOf("Provider", "Nama item", "Total nominal"),
        options = listOf("1", "3", "6", "9", "12"),
        optionLabel = "Tenor (bulan)",
        optionDisplay = { "$it bulan" },
        fieldSuggestions = mapOf(
            0 to bills.map { it.provider }.distinct().sorted()
        ),
        requiredFields = setOf(0, 1, 2),
        includeDueDate = true,
        dueDateLabel = "Mulai / jatuh tempo pertama",
        onDismiss = { onDismiss() }
    ) { v ->
        val total = v[2].filter { it.isDigit() }.toLongOrNull() ?: 0L
        val due = v.getOrElse(3) { "" }.toLongOrNull()
        val tenor = v.getOrElse(4) { "1" }.toIntOrNull() ?: 1
        if (due == null) "Pilih tanggal jatuh tempo"
        else vm.attempt { addBill(v[0], v[1], total, due, tenor) }
    }
}

@Composable
fun PayBillDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val bill = bills.firstOrNull { it.id == targetId }
    AccountPickerDialog("Bayar tagihan", accounts, { onDismiss() }) { acc ->
        if (bill == null) "Tagihan tidak ditemukan" else vm.attempt { payBill(bill.id, acc.id) }
    }
}

@Composable
fun PayBillsDialog(vm: FinanceViewModel, targetIds: List<String>, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val ids = targetIds
    AccountPickerDialog("Bayar tagihan bulan ini", accounts, { onDismiss() }) { acc ->
        val due = bills.filter { it.id in ids }
        vm.attempt { payBills(due, acc.id) }
    }
}

@Composable
fun DeleteBillDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val bills by vm.bills.collectAsStateWithLifecycle()
    ConfirmDialog(
        title = "Hapus tagihan ini?",
        confirm = {
            val id = targetId
            val b = bills.firstOrNull { it.id == id }
            if (b == null) null else vm.attempt { deleteBill(b.id) }
        },
        cancel = { onDismiss() }
    )
}

@Composable
fun UnpayBillDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val bills by vm.bills.collectAsStateWithLifecycle()
    ConfirmDialog(
        title = "Batalkan pembayaran?",
        confirm = {
            val id = targetId
            val b = bills.firstOrNull { it.id == id }
            if (b == null) null else vm.attempt { unpayBill(b.id) }
        },
        cancel = { onDismiss() }
    )
}
