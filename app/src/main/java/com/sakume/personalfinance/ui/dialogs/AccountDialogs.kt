package com.sakume.personalfinance.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.ACCOUNT_TYPES
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.accountTypeLabel
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.AccountField
import com.sakume.personalfinance.ui.components.ChoiceField
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.TextField
import com.sakume.personalfinance.ui.components.TransactionDateAction
import com.sakume.personalfinance.ui.components.TransactionDateOptions
import com.sakume.personalfinance.ui.components.TransactionDatePicker
import com.sakume.personalfinance.ui.components.rememberChoiceState
import com.sakume.personalfinance.ui.components.rememberMoneyState
import com.sakume.personalfinance.ui.components.rememberTextState
import com.sakume.personalfinance.ui.components.rememberTransactionDateState
import com.sakume.personalfinance.ui.isCashAccount
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Red
import com.sakume.personalfinance.ui.theme.SakuSp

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
            if (acc == null) null else vm.attemptWithSafetyBackup("hapus-rekening") { deleteAccount(acc.id) }
        },
        cancel = { onDismiss() }
    )
}

data class TransferForm(
    val from: AccountEntity?,
    val to: AccountEntity?,
    val amount: Long,
    val note: String,
    val dateMillis: Long
)

/** Jenis transfer disimpulkan dari tipe rekening, bukan dipilih manual. */
private enum class TransferKind(val label: String?, val defaultNote: String) {
    Transfer(null, ""),
    Withdraw("Tarik tunai", "Tarik tunai"),
    Deposit("Setor tunai", "Setor tunai")
}

private fun transferKind(from: AccountEntity?, to: AccountEntity?): TransferKind = when {
    from == null || to == null || from.id == to.id -> TransferKind.Transfer
    isCashAccount(to) && !isCashAccount(from) -> TransferKind.Withdraw
    isCashAccount(from) && !isCashAccount(to) -> TransferKind.Deposit
    else -> TransferKind.Transfer
}

@Composable
fun TransferDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val amount = rememberMoneyState("transfer.amount", required = true)
    val note = rememberTextState("transfer.note")
    val date = rememberTransactionDateState("transfer.date", null)
    val from = rememberChoiceState("transfer.from", optionCount = accounts.size)
    val to = rememberChoiceState("transfer.to", initialIndex = 1, optionCount = accounts.size)

    val source = from.selected(accounts)
    val target = to.selected(accounts)
    val kind = transferKind(source, target)
    val enoughAccounts = accounts.size >= 2
    val sameAccount = source != null && target != null && source.id == target.id
    val shortfall = if (source != null && amount.amount > 0 && !source.canHold(source.balance - amount.amount)) {
        if (source.isCredit) "Limit kredit ${source.name} tidak cukup" else "Saldo ${source.name} tidak cukup"
    } else null

    FormSheet(
        title = "Transfer",
        canSubmit = amount.problem == null && note.problem == null && enoughAccounts && !sameAccount && shortfall == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(amount.value, note.value, from.index, to.index) + date.editKey,
        headerAction = { TransactionDateAction(date) },
        belowHeader = { TransactionDateOptions(date) },
        onSubmit = {
            val form = TransferForm(
                from = source,
                to = target,
                amount = amount.amount,
                note = note.text.trim().ifBlank { kind.defaultNote },
                dateMillis = date.resolve()
            )
            val src = form.from
            val dst = form.to
            when {
                !enoughAccounts -> "Butuh minimal dua rekening"
                src == null || dst == null -> "Pilih rekening asal dan tujuan"
                src.id == dst.id -> "Rekening asal dan tujuan harus berbeda"
                form.amount <= 0 -> "Nominal harus lebih dari nol"
                else -> vm.attempt { transfer(src.id, dst.id, form.amount, form.note, form.dateMillis) }
            }
        }
    ) {
        if (!enoughAccounts) {
            Text("Butuh minimal dua rekening untuk transfer.", color = Muted, fontSize = SakuSp.Label)
        }
        MoneyField(amount, "Nominal", autoZero = true)
        TextField(note, "Catatan (opsional)")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AccountField("Dari", accounts, from, showBalance = false)
            }
            if (enoughAccounts) {
                SwapAccountsButton {
                    val first = from.index
                    from.index = to.index
                    to.index = first
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AccountField("Ke", accounts, to, showBalance = false)
            }
        }
        val info = listOfNotNull(
            kind.label?.let { "$it" },
            source?.let { acc ->
                if (acc.isCredit) acc.availableCredit?.let { "Limit tersedia ${rupiah(it)}" }
                else "Saldo ${rupiah(acc.balance)}"
            }
        ).joinToString(" : ")
        when {
            sameAccount -> Text("Rekening asal dan tujuan harus berbeda.", color = Red, fontSize = SakuSp.Label)
            shortfall != null -> Text(shortfall, color = Red, fontSize = SakuSp.Label)
            info.isNotBlank() -> Text(info, color = Muted, fontSize = SakuSp.Label)
        }
    }
    TransactionDatePicker(date)
}

@Composable
private fun SwapAccountsButton(onClick: () -> Unit) {
    Box(
        Modifier
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(role = Role.Button, onClickLabel = "Tukar rekening asal dan tujuan", onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
    }
}
