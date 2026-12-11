package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.AccountField
import com.sakume.personalfinance.ui.components.ChoiceField
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.TextField
import com.sakume.personalfinance.ui.components.WeeklyScheduleDialog
import com.sakume.personalfinance.ui.components.rememberChoiceState
import com.sakume.personalfinance.ui.components.rememberMoneyState
import com.sakume.personalfinance.ui.components.rememberTextState

@Composable
fun AddWeeklyScheduleDialog(vm: FinanceViewModel, assetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val investments by vm.investments.collectAsStateWithLifecycle()
    val asset = investments.firstOrNull { it.id == assetId }
    WeeklyScheduleDialog(
        title = if (asset?.isGoal == true) "Jadwal nabung mingguan" else "Jadwal setor mingguan",
        accounts = accounts,
        onDismiss = { onDismiss() }
    ) { acc, amount, day ->
        when {
            asset == null -> "Aset tidak ditemukan"
            amount <= 0 -> "Nominal harus lebih dari nol"
            else -> vm.attempt { addSchedule(asset.id, acc.id, amount, day) }
        }
    }
}

data class SalaryForm(
    val account: AccountEntity?,
    val amount: Long,
    val frequency: String,
    val note: String,
    val hour: Int
)

private val SalaryFrequencies = listOf("daily", "biweekly", "monthly")
private val SalaryHours = (0..23).toList()

private fun frequencyLabel(value: String): String = when (value) {
    "daily" -> "Setiap hari"
    "biweekly" -> "Setiap 2 minggu"
    "monthly" -> "Setiap bulan"
    else -> value
}

@Composable
private fun SalaryFormSheet(
    title: String,
    keyPrefix: String,
    noteLabel: String,
    accounts: List<AccountEntity>,
    initialHour: Int,
    onDismiss: () -> Unit,
    onSubmit: suspend (SalaryForm) -> String?
) {
    val amount = rememberMoneyState("$keyPrefix.amount", required = true)
    val note = rememberTextState("$keyPrefix.note")
    val frequency = rememberChoiceState("$keyPrefix.frequency", optionCount = SalaryFrequencies.size)
    val account = rememberChoiceState("$keyPrefix.account", optionCount = accounts.size)
    val hour = rememberChoiceState("$keyPrefix.hour", initialIndex = initialHour, optionCount = SalaryHours.size)
    FormSheet(
        title = title,
        canSubmit = amount.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(amount.value, note.value, frequency.index, account.index, hour.index),
        onSubmit = {
            onSubmit(
                SalaryForm(
                    account = account.selected(accounts),
                    amount = amount.amount,
                    frequency = frequency.selected(SalaryFrequencies) ?: "monthly",
                    note = note.text,
                    hour = hour.selected(SalaryHours) ?: 9
                )
            )
        }
    ) {
        MoneyField(amount, "Nominal", autoZero = true)
        TextField(note, noteLabel)
        ChoiceField("Frekuensi", SalaryFrequencies, frequency, display = ::frequencyLabel, asChips = true)
        AccountField("Ke rekening", accounts, account)
        ChoiceField(
            "Jam masuk",
            SalaryHours,
            hour,
            display = { it.toString().padStart(2, '0') + ":00" }
        )
    }
}

@Composable
fun AddSalaryDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    SalaryFormSheet(
        title = "Jadwal gaji",
        keyPrefix = "addSalary",
        noteLabel = "Catatan (opsional)",
        accounts = accounts,
        initialHour = 9,
        onDismiss = onDismiss
    ) { form ->
        val acc = form.account
        when {
            acc == null -> "Pilih rekening"
            form.amount <= 0 -> "Nominal harus lebih dari nol"
            else -> vm.attempt { addSalary(acc.id, form.amount, form.frequency, form.note, form.hour) }
        }
    }
}

@Composable
fun EditSalaryDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val salaries by vm.salaries.collectAsStateWithLifecycle()
    val s = salaries.firstOrNull { it.id == targetId }
    SalaryFormSheet(
        title = "Edit jadwal gaji",
        keyPrefix = "editSalary.$targetId",
        noteLabel = "Catatan",
        accounts = accounts,
        initialHour = s?.hourOfDay?.coerceIn(0, 23) ?: 9,
        onDismiss = onDismiss
    ) { form ->
        val acc = form.account
        when {
            s == null -> "Jadwal tidak ditemukan"
            acc == null -> "Pilih rekening"
            form.amount <= 0 -> "Nominal harus lebih dari nol"
            else -> vm.attempt { updateSalary(s.id, acc.id, form.amount, form.frequency, form.note, form.hour) }
        }
    }
}

@Composable
fun DeleteSalaryDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = "Hapus jadwal gaji ini?",
        confirm = {
            val id = targetId
            vm.attempt { deleteSalary(id) }
        },
        cancel = { onDismiss() }
    )
}
