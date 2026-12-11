package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.ChoiceField
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.DateField
import com.sakume.personalfinance.ui.components.DebtPaymentDialog
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.TextField
import com.sakume.personalfinance.ui.components.rememberChoiceState
import com.sakume.personalfinance.ui.components.rememberDateState
import com.sakume.personalfinance.ui.components.rememberMoneyState
import com.sakume.personalfinance.ui.components.rememberTextState

data class DebtForm(
    val type: String,
    val person: String,
    val description: String,
    val amount: Long,
    val dueMillis: Long?
)

private val DebtTypes = listOf("piutang", "utang")

@Composable
fun AddDebtDialog(vm: FinanceViewModel, debtFilter: String, onDismiss: () -> Unit) {
    val fixedType = when (debtFilter) {
        "Piutang" -> "piutang"
        "Utang" -> "utang"
        else -> null
    }
    val type = rememberChoiceState("addDebt.type", optionCount = DebtTypes.size)
    val person = rememberTextState("addDebt.person", required = true)
    val description = rememberTextState("addDebt.description")
    val due = rememberDateState("addDebt.due", null)
    val amount = rememberMoneyState("addDebt.amount", required = true)
    FormSheet(
        title = when (debtFilter) {
            "Piutang" -> "Tambah piutang"
            "Utang" -> "Tambah utang"
            else -> "Tambah piutang / utang"
        },
        canSubmit = person.problem == null && amount.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(type.index, person.value, description.value, due.millis, amount.value),
        onSubmit = {
            val form = DebtForm(
                type = fixedType ?: type.selected(DebtTypes) ?: "piutang",
                person = person.text,
                description = description.text,
                amount = amount.amount,
                dueMillis = due.millis
            )
            vm.attempt { addDebt(form.type, form.person, form.description, form.amount, form.dueMillis) }
        }
    ) {
        if (fixedType == null) {
            ChoiceField(
                "",
                DebtTypes,
                type,
                display = { if (it == "piutang") "Piutang" else "Utang" },
                asChips = true
            )
        }
        TextField(person, "Nama orang")
        TextField(description, "Deskripsi")
        DateField("Jatuh tempo (opsional)", due, optional = true)
        MoneyField(amount, "Nominal", autoZero = true)
    }
}

@Composable
fun EditDebtDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val debts by vm.debts.collectAsStateWithLifecycle()
    val debt = debts.firstOrNull { it.id == targetId }
    if (debt == null) {
        onDismiss()
        return
    }
    val keyPrefix = "editDebt.${debt.id}"
    val person = rememberTextState("$keyPrefix.person", initial = debt.person, required = true)
    val description = rememberTextState("$keyPrefix.description", initial = debt.description)
    val due = rememberDateState("$keyPrefix.due", debt.dueDateMillis)
    val amount = rememberMoneyState("$keyPrefix.amount", initial = debt.amount.toString(), required = true)
    FormSheet(
        title = if (debt.type == "piutang") "Ubah piutang" else "Ubah utang",
        canSubmit = person.problem == null && amount.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(person.value, description.value, due.millis, amount.value),
        onSubmit = {
            val form = DebtForm(debt.type, person.text, description.text, amount.amount, due.millis)
            vm.attempt { updateDebt(debt.id, form.person, form.description, form.amount, form.dueMillis) }
        }
    ) {
        TextField(person, "Nama orang")
        TextField(description, "Deskripsi")
        DateField("Jatuh tempo (opsional)", due, optional = true)
        MoneyField(amount, "Total (Rp)")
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
