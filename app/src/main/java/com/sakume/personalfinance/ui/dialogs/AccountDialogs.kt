package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.ACCOUNT_TYPES
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.accountTypeLabel
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.AccountField
import com.sakume.personalfinance.ui.components.CashTransferDialog
import com.sakume.personalfinance.ui.components.ChoiceField
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.TextField
import com.sakume.personalfinance.ui.components.rememberChoiceState
import com.sakume.personalfinance.ui.components.rememberMoneyState
import com.sakume.personalfinance.ui.components.rememberTextState
import com.sakume.personalfinance.ui.isCashAccount

data class AddAccountForm(
    val name: String,
    val type: String,
    val openingBalance: Long,
    val creditLimit: Long?
)

@Composable
fun AddAccountDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val name = rememberTextState("addAccount.name", required = true)
    val opening = rememberMoneyState("addAccount.opening")
    val limit = rememberMoneyState("addAccount.limit")
    val type = rememberChoiceState("addAccount.type", optionCount = ACCOUNT_TYPES.size)
    FormSheet(
        title = "Tambah rekening",
        canSubmit = name.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(name.value, opening.value, limit.value, type.index),
        onSubmit = {
            val form = AddAccountForm(
                name = name.text,
                type = type.selected(ACCOUNT_TYPES) ?: "Cash",
                openingBalance = opening.amount,
                creditLimit = limit.amountOrNull
            )
            vm.attempt { addAccount(form.name, form.type, form.openingBalance, form.creditLimit) }
        }
    ) {
        TextField(name, "Nama rekening")
        MoneyField(opening, "Saldo awal (kredit: jumlah terutang)")
        MoneyField(limit, "Batas limit kredit (opsional)")
        ChoiceField("Tipe rekening", ACCOUNT_TYPES, type, display = { accountTypeLabel(it) })
    }
}

data class RenameAccountForm(val name: String)

@Composable
fun RenameAccountDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val acc = accounts.firstOrNull { it.id == targetId }
    if (acc == null) {
        onDismiss()
        return
    }
    val name = rememberTextState("renameAccount.${acc.id}.name", initial = acc.name, required = true)
    FormSheet(
        title = "Ubah nama rekening",
        canSubmit = name.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(name.value),
        onSubmit = {
            val form = RenameAccountForm(name.text)
            vm.attempt { renameAccount(acc.id, form.name) }
        }
    ) {
        TextField(name, "Nama rekening")
    }
}

@Composable
fun DeleteAccountDialog(vm: FinanceViewModel, targetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val acc = accounts.firstOrNull { it.id == targetId }
    ConfirmDialog(
        title = if (acc == null) "Hapus rekening?"
        else "Hapus rekening \"${acc.name}\"? Saldo harus Rp0. Riwayat transaksi rekening ini ikut dihapus.",
        confirm = {
            if (acc == null) null else vm.attempt { deleteAccount(acc.id) }
        },
        cancel = { onDismiss() }
    )
}

data class TransferForm(
    val from: AccountEntity?,
    val to: AccountEntity?,
    val amount: Long,
    val note: String
)

@Composable
fun TransferDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val amount = rememberMoneyState("transfer.amount", required = true)
    val note = rememberTextState("transfer.note")
    val from = rememberChoiceState("transfer.from", optionCount = accounts.size)
    val to = rememberChoiceState("transfer.to", optionCount = accounts.size)
    FormSheet(
        title = "Transfer saldo",
        canSubmit = amount.problem == null && note.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(amount.value, note.value, from.index, to.index),
        onSubmit = {
            val form = TransferForm(from.selected(accounts), to.selected(accounts), amount.amount, note.text)
            val source = form.from
            val target = form.to
            when {
                accounts.size < 2 -> "Butuh minimal dua rekening"
                source == null || target == null -> "Pilih rekening asal dan tujuan"
                source.id == target.id -> "Rekening asal dan tujuan harus berbeda"
                form.amount <= 0 -> "Nominal harus lebih dari nol"
                else -> vm.attempt { transfer(source.id, target.id, form.amount, form.note) }
            }
        }
    ) {
        MoneyField(amount, "Nominal", autoZero = true)
        TextField(note, "Catatan (opsional)")
        AccountField("Dari rekening", accounts, from)
        AccountField("Ke rekening", accounts, to)
    }
}

@Composable
fun CashDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    CashTransferDialog(
        accounts = accounts,
        isCash = { isCashAccount(it) },
        onDismiss = { onDismiss() }
    ) { isWithdraw, otherAccount, cashAccount, amount, note ->
        if (isWithdraw) {
            val finalNote = note.ifBlank { "Tarik tunai" }
            vm.attempt { transfer(otherAccount.id, cashAccount.id, amount, finalNote) }
        } else {
            val finalNote = note.ifBlank { "Setor tunai" }
            vm.attempt { transfer(cashAccount.id, otherAccount.id, amount, finalNote) }
        }
    }
}
