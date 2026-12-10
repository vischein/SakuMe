package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormDialog
import com.sakume.personalfinance.ui.components.WeeklyScheduleDialog
import com.sakume.personalfinance.ui.rupiah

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

@Composable
fun AddSalaryDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    FormDialog(
        title = "Jadwal gaji",
        fields = listOf("Nominal", "Catatan (opsional)"),
        options = listOf("daily", "biweekly", "monthly"),
        optionLabel = "Frekuensi",
        optionDisplay = {
            when (it) {
                "daily" -> "Setiap hari"
                "biweekly" -> "Setiap 2 minggu"
                "monthly" -> "Setiap bulan"
                else -> it
            }
        },
        extraOptions = accounts.map { it.name },
        extraOptionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
        extraOptionLabel = "Ke rekening",
        tertiaryOptions = listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23"),
        tertiaryOptionLabel = "Jam masuk",
        tertiaryDisplay = { h -> h.toIntOrNull()?.toString()?.padStart(2, '0')?.plus(":00") ?: h },
        initialTertiaryIndex = 9,
        requiredFields = setOf(0),
        onDismiss = { onDismiss() }
    ) { v ->
        val amount = v[0].filter { it.isDigit() }.toLongOrNull() ?: 0L
        val freq = v.firstOrNull { it in listOf("daily", "biweekly", "monthly") } ?: "monthly"
        val acc = accounts.firstOrNull { a -> v.any { it == a.name } }
        val hour = v.mapNotNull { it.toIntOrNull() }.firstOrNull { it in 0..23 } ?: 9
        val note = v.getOrElse(1) { "Gaji" }
        when {
            acc == null -> "Pilih rekening"
            amount <= 0 -> "Nominal harus lebih dari nol"
            else -> vm.attempt { addSalary(acc.id, amount, freq, note, hour) }
        }
    }
}

@Composable
fun EditSalaryDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val salaries by vm.salaries.collectAsStateWithLifecycle()
    val s = salaries.firstOrNull { it.id == targetId }
    FormDialog(
        title = "Edit jadwal gaji",
        fields = listOf("Nominal", "Catatan"),
        options = listOf("daily", "biweekly", "monthly"),
        optionLabel = "Frekuensi",
        optionDisplay = {
            when (it) {
                "daily" -> "Setiap hari"
                "biweekly" -> "Setiap 2 minggu"
                "monthly" -> "Setiap bulan"
                else -> it
            }
        },
        extraOptions = accounts.map { it.name },
        extraOptionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
        extraOptionLabel = "Ke rekening",
        tertiaryOptions = listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23"),
        tertiaryOptionLabel = "Jam masuk",
        tertiaryDisplay = { h -> h.toIntOrNull()?.toString()?.padStart(2, '0')?.plus(":00") ?: h },
        initialTertiaryIndex = s?.hourOfDay?.coerceIn(0, 23) ?: 9,
        requiredFields = setOf(0),
        onDismiss = { onDismiss() }
    ) { v ->
        val amount = v[0].filter { it.isDigit() }.toLongOrNull() ?: 0L
        val freq = v.firstOrNull { it in listOf("daily", "biweekly", "monthly") } ?: "monthly"
        val acc = accounts.firstOrNull { a -> v.any { it == a.name } }
        val hour = v.mapNotNull { it.toIntOrNull() }.firstOrNull { it in 0..23 } ?: 9
        val note = v.getOrElse(1) { "Gaji" }
        when {
            s == null -> "Jadwal tidak ditemukan"
            acc == null -> "Pilih rekening"
            amount <= 0 -> "Nominal harus lebih dari nol"
            else -> vm.attempt { updateSalary(s.id, acc.id, amount, freq, note, hour) }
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
