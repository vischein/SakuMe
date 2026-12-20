package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.CategoryEntity
import com.sakume.personalfinance.data.CategoryIds
import com.sakume.personalfinance.data.TransactionEntity
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.AccountField
import com.sakume.personalfinance.ui.components.CategoryField
import com.sakume.personalfinance.ui.components.ChoiceField
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.MessageDialog
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.TextField
import com.sakume.personalfinance.ui.components.TransactionDateAction
import com.sakume.personalfinance.ui.components.TransactionDateOptions
import com.sakume.personalfinance.ui.components.TransactionDatePicker
import com.sakume.personalfinance.ui.components.rememberCategoryState
import com.sakume.personalfinance.ui.components.rememberChoiceState
import com.sakume.personalfinance.ui.components.rememberMoneyState
import com.sakume.personalfinance.ui.components.rememberTextState
import com.sakume.personalfinance.ui.components.rememberTransactionDateState
import com.sakume.personalfinance.ui.pickableCategories

private sealed interface EditLookup {
    data object Loading : EditLookup
    data class Done(val tx: TransactionEntity?) : EditLookup
}

data class TransactionForm(
    val type: String,
    val amount: Long,
    val note: String,
    val account: AccountEntity?,
    val categoryId: String,
    val dateMillis: Long
)

private val TransactionTypes = listOf("expense", "income")

private fun transactionTypeLabel(type: String): String = if (type == "expense") "Pengeluaran" else "Pemasukan"

@Composable
fun AddTransactionDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val type = rememberChoiceState("addTransaction.type", optionCount = TransactionTypes.size)
    val amount = rememberMoneyState("addTransaction.amount", required = true)
    val note = rememberTextState("addTransaction.note")
    val account = rememberChoiceState("addTransaction.account", optionCount = accounts.size)
    val category = rememberCategoryState("addTransaction.category")
    val date = rememberTransactionDateState("addTransaction.date", null)
    val categoryChoices = pickableCategories(categories, type.selected(TransactionTypes).orEmpty())
        .sortedBy { it.sortOrder }
    val categoryId = category.effective(categoryChoices)
    FormSheet(
        title = "Transaksi baru",
        canSubmit = amount.problem == null && categoryId != null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(amount.value, note.value, type.index, account.index, categoryId) + date.editKey,
        headerAction = { TransactionDateAction(date) },
        belowHeader = { TransactionDateOptions(date) },
        onSubmit = {
            val form = TransactionForm(
                type = type.selected(TransactionTypes) ?: "expense",
                amount = amount.amount,
                note = note.text.trim(),
                account = account.selected(accounts),
                categoryId = categoryId ?: CategoryIds.LAINNYA,
                dateMillis = date.resolve()
            )
            val acc = form.account
            when {
                accounts.isEmpty() -> "Tambahkan rekening terlebih dahulu"
                acc == null -> "Pilih rekening"
                form.amount <= 0 -> "Nominal harus lebih dari nol"
                else -> vm.attempt {
                    addTransaction(form.type, form.amount, form.categoryId, acc.id, form.dateMillis, form.note)
                }
            }
        }
    ) {
        ChoiceField("", TransactionTypes, type, display = ::transactionTypeLabel, asChips = true)
        MoneyField(amount, "Nominal", autoZero = true)
        CategoryField(categoryChoices, category)
        TextField(note, "Catatan (opsional)")
        AccountField("Rekening", accounts, account)
    }
    TransactionDatePicker(date)
}

@Composable
private fun EditTransactionForm(
    vm: FinanceViewModel,
    tx: TransactionEntity,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit
) {
    val keyPrefix = "editTransaction.${tx.id}"
    val types = listOf(tx.type)
    val type = rememberChoiceState("$keyPrefix.type", optionCount = types.size)
    val amount = rememberMoneyState("$keyPrefix.amount", initial = tx.amount.toString(), required = true)
    val note = rememberTextState("$keyPrefix.note", initial = tx.note)
    val account = rememberChoiceState(
        "$keyPrefix.account",
        initialIndex = accounts.indexOfFirst { it.id == tx.accountId }.coerceAtLeast(0),
        optionCount = accounts.size
    )
    val category = rememberCategoryState("$keyPrefix.category", tx.categoryId)
    val date = rememberTransactionDateState("$keyPrefix.date", tx.dateMillis)
    val categoryChoices = pickableCategories(categories, type.selected(types).orEmpty())
        .sortedBy { it.sortOrder }
    val categoryId = category.effective(categoryChoices)
    FormSheet(
        title = "Edit transaksi",
        canSubmit = amount.problem == null && categoryId != null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(amount.value, note.value, type.index, account.index, categoryId) + date.editKey,
        headerAction = { TransactionDateAction(date) },
        belowHeader = { TransactionDateOptions(date) },
        onSubmit = {
            val form = TransactionForm(
                type = type.selected(types) ?: tx.type,
                amount = amount.amount,
                note = note.text.trim(),
                account = account.selected(accounts),
                categoryId = categoryId ?: tx.categoryId,
                dateMillis = date.resolve()
            )
            val target = form.account
            if (form.type != tx.type) {
                "Jenis transaksi tidak dapat diubah saat edit"
            } else if (target == null) {
                "Pilih rekening"
            } else {
                vm.attempt {
                    updateTransaction(tx.id, form.amount, form.categoryId, form.note, form.dateMillis, target.id)
                }
            }
        }
    ) {
        ChoiceField("", types, type, display = ::transactionTypeLabel, asChips = true)
        MoneyField(amount, "Nominal", autoZero = true)
        CategoryField(categoryChoices, category)
        TextField(note, "Catatan (opsional)")
        AccountField("Rekening", accounts, account)
    }
    TransactionDatePicker(date)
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
            EditTransactionForm(vm, tx, accounts, categories, onDismiss)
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
        confirm = {
            if (ids.size > 1) vm.attemptWithSafetyBackup("hapus-transaksi") { deleteTransactions(ids) }
            else vm.attempt { deleteTransactions(ids) }
        },
        cancel = { onDismiss() }
    )
}
