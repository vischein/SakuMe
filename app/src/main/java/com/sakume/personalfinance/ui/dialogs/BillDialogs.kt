package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.AccountPickerDialog
import com.sakume.personalfinance.ui.components.ChoiceField
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.DateField
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.SuggestionTextField
import com.sakume.personalfinance.ui.components.TextField
import com.sakume.personalfinance.ui.components.firstOfNextMonthMillis
import com.sakume.personalfinance.ui.components.rememberChoiceState
import com.sakume.personalfinance.ui.components.rememberDateState
import com.sakume.personalfinance.ui.components.rememberMoneyState
import com.sakume.personalfinance.ui.components.rememberTextState

data class BillForm(
    val provider: String,
    val item: String,
    val total: Long,
    val dueMillis: Long?,
    val tenorMonths: Int
)

private val BillTenors = listOf("1", "3", "6", "9", "12")

@Composable
fun AddBillDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val bills by vm.bills.collectAsStateWithLifecycle()
    val provider = rememberTextState("addBill.provider", required = true)
    val item = rememberTextState("addBill.item", required = true)
    val due = rememberDateState("addBill.due", firstOfNextMonthMillis())
    val total = rememberMoneyState("addBill.total", required = true)
    val tenor = rememberChoiceState("addBill.tenor", optionCount = BillTenors.size)
    FormSheet(
        title = "Tambah tagihan",
        canSubmit = provider.problem == null && item.problem == null && total.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(provider.value, item.value, due.millis, total.value, tenor.index),
        onSubmit = {
            val form = BillForm(
                provider = provider.text,
                item = item.text,
                total = total.amount,
                dueMillis = due.millis,
                tenorMonths = tenor.selected(BillTenors)?.toIntOrNull() ?: 1
            )
            val dueMillis = form.dueMillis
            if (dueMillis == null) "Pilih tanggal jatuh tempo"
            else vm.attempt { addBill(form.provider, form.item, form.total, dueMillis, form.tenorMonths) }
        }
    ) {
        SuggestionTextField(provider, "Provider", bills.map { it.provider }.distinct().sorted())
        TextField(item, "Nama item")
        DateField("Mulai / jatuh tempo pertama", due, optional = false)
        MoneyField(total, "Total nominal")
        ChoiceField("Tenor (bulan)", BillTenors, tenor, display = { "$it bulan" }, asChips = true)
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
