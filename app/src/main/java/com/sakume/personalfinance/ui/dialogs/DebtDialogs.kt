package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.DebtPaymentDialog
import com.sakume.personalfinance.ui.components.FormDialog

@Composable
fun AddDebtDialog(vm: FinanceViewModel, debtFilter: String, onDismiss: () -> Unit) {
    FormDialog(
        title = when (debtFilter) {
            "Piutang" -> "Tambah piutang"
            "Utang" -> "Tambah utang"
            else -> "Tambah piutang / utang"
        },
        optionDisplay = { if (it == "piutang") "Piutang" else "Utang" },
        fields = listOf("Nama orang", "Deskripsi", "Nominal"),
        options = if (debtFilter == "Piutang" || debtFilter == "Utang") emptyList()
        else listOf("piutang", "utang"),
        optionLabel = "",
        optionBeforeField = 0,
        initialOptionIndex = when (debtFilter) { "Utang" -> 1; else -> 0 },
        includeDueDate = true,
        dueDateOptional = true,
        dueDateLabel = "Jatuh tempo (opsional)",
        requiredFields = setOf(0, 2),
        onDismiss = { onDismiss() }
    ) { v ->
        val amount = v[2].filter { it.isDigit() }.toLongOrNull() ?: 0L
        val type = when (debtFilter) {
            "Piutang" -> "piutang"
            "Utang" -> "utang"
            else -> v.getOrElse(4) { "piutang" }
        }
        val dueDate = v.getOrNull(3)?.toLongOrNull()
        vm.attempt { addDebt(type, v[0], v[1], amount, dueDate) }
    }
}

@Composable
fun EditDebtDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val debts by vm.debts.collectAsStateWithLifecycle()
    val debt = debts.firstOrNull { it.id == targetId }
    if (debt == null) {
        onDismiss()
    } else {
        FormDialog(
            title = if (debt.type == "piutang") "Ubah piutang" else "Ubah utang",
            fields = listOf("Nama orang", "Deskripsi", "Total (Rp)"),
            options = emptyList(),
            moneyFields = setOf(2),
            includeDueDate = true,
            dueDateOptional = true,
            dueDateLabel = "Jatuh tempo (opsional)",
            initialDueDateMillis = debt.dueDateMillis,
            initialValues = listOf(debt.person, debt.description, debt.amount.toString()),
            requiredFields = setOf(0, 2),
            onDismiss = { onDismiss() }
        ) { v ->
            val amount = v[2].filter { it.isDigit() }.toLongOrNull() ?: 0L
            val dueDate = v.getOrNull(3)?.toLongOrNull()
            vm.attempt { updateDebt(debt.id, v[0], v[1], amount, dueDate) }
        }
    }
}

@Composable
fun PayDebtDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val debtId = targetId
    val debt = debts.firstOrNull { it.id == debtId }
    if (debt == null) {
        onDismiss()
    } else {
        val isPiutang = debt.type == "piutang"
        DebtPaymentDialog(
            title = if (isPiutang) "Terima pembayaran dari ${debt.person}" else "Bayar utang ke ${debt.person}",
            actionLabel = if (isPiutang) "diterima" else "dibayar",
            total = debt.amount,
            paid = debt.paidAmount,
            accounts = accounts,
            onDismiss = { onDismiss() }
        ) { acc, amount ->
            vm.attempt { payDebt(debt.id, acc.id, amount) }
        }
    }
}

@Composable
fun DeleteDebtDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val debts by vm.debts.collectAsStateWithLifecycle()
    val debt = debts.firstOrNull { it.id == targetId }
    if (debt == null) {
        onDismiss()
    } else {
        val kind = if (debt.type == "piutang") "piutang" else "utang"
        val extra = if (debt.paidAmount > 0L) " Pembayaran yang sudah tercatat ikut dihapus dan saldo rekening dikembalikan." else ""
        ConfirmDialog(
            title = "Hapus $kind ${debt.person}?$extra",
            confirm = { vm.attempt { deleteDebt(debt.id) } },
            cancel = { onDismiss() }
        )
    }
}
