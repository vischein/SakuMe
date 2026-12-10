package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.saveable.Saver

sealed interface DialogState {
    data object None : DialogState

    data object SetBackupPassword : DialogState
    data object EnterBackupPassword : DialogState

    data object AddAccount : DialogState
    data class RenameAccount(val id: String) : DialogState
    data class DeleteAccount(val id: String) : DialogState
    data object Transfer : DialogState
    data object Cash : DialogState

    data object AddTransaction : DialogState
    data class EditTransaction(val id: String) : DialogState
    data class DeleteTransaction(val id: String) : DialogState
    data class DeleteTransactions(val ids: List<String>) : DialogState

    data object AddBill : DialogState
    data class PayBill(val id: String) : DialogState
    data class PayBills(val ids: List<String>) : DialogState
    data class DeleteBill(val id: String) : DialogState
    data class UnpayBill(val id: String) : DialogState

    data object AddDebt : DialogState
    data class EditDebt(val id: String) : DialogState
    data class PayDebt(val id: String) : DialogState
    data class DeleteDebt(val id: String) : DialogState

    data object AddInvestment : DialogState
    data class EditInvestment(val platformId: String) : DialogState
    data class DeleteInvestment(val assetId: String) : DialogState
    data object AddGoal : DialogState
    data class EditGoal(val goalId: String) : DialogState
    data class AddHolding(val platformId: String) : DialogState
    data class DeleteHolding(val holdingId: String) : DialogState
    data class Contribute(val assetId: String) : DialogState
    data class Withdraw(val assetId: String) : DialogState
    data class WeeklySchedule(val assetId: String) : DialogState

    data object AddSalary : DialogState
    data class EditSalary(val id: String) : DialogState
    data class DeleteSalary(val id: String) : DialogState
}

fun dialogForQuickAction(key: String): DialogState = when (key) {
    "transaction" -> DialogState.AddTransaction
    "cash" -> DialogState.Cash
    "transfer" -> DialogState.Transfer
    "bill" -> DialogState.AddBill
    "investment" -> DialogState.AddInvestment
    "goal" -> DialogState.AddGoal
    "debt" -> DialogState.AddDebt
    else -> DialogState.None
}

val DialogStateSaver: Saver<DialogState, List<String>> = Saver(
    save = { encodeDialog(it) },
    restore = { decodeDialog(it) }
)

private fun encodeDialog(state: DialogState): List<String> = when (state) {
    DialogState.None -> listOf("none")
    DialogState.SetBackupPassword -> listOf("setBackupPassword")
    DialogState.EnterBackupPassword -> listOf("enterBackupPassword")
    DialogState.AddAccount -> listOf("addAccount")
    is DialogState.RenameAccount -> listOf("renameAccount", state.id)
    is DialogState.DeleteAccount -> listOf("deleteAccount", state.id)
    DialogState.Transfer -> listOf("transfer")
    DialogState.Cash -> listOf("cash")
    DialogState.AddTransaction -> listOf("addTransaction")
    is DialogState.EditTransaction -> listOf("editTransaction", state.id)
    is DialogState.DeleteTransaction -> listOf("deleteTransaction", state.id)
    is DialogState.DeleteTransactions -> listOf("deleteTransactions") + state.ids
    DialogState.AddBill -> listOf("addBill")
    is DialogState.PayBill -> listOf("payBill", state.id)
    is DialogState.PayBills -> listOf("payBills") + state.ids
    is DialogState.DeleteBill -> listOf("deleteBill", state.id)
    is DialogState.UnpayBill -> listOf("unpayBill", state.id)
    DialogState.AddDebt -> listOf("addDebt")
    is DialogState.EditDebt -> listOf("editDebt", state.id)
    is DialogState.PayDebt -> listOf("payDebt", state.id)
    is DialogState.DeleteDebt -> listOf("deleteDebt", state.id)
    DialogState.AddInvestment -> listOf("addInvestment")
    is DialogState.EditInvestment -> listOf("editInvestment", state.platformId)
    is DialogState.DeleteInvestment -> listOf("deleteInvestment", state.assetId)
    DialogState.AddGoal -> listOf("addGoal")
    is DialogState.EditGoal -> listOf("editGoal", state.goalId)
    is DialogState.AddHolding -> listOf("addHolding", state.platformId)
    is DialogState.DeleteHolding -> listOf("deleteHolding", state.holdingId)
    is DialogState.Contribute -> listOf("contribute", state.assetId)
    is DialogState.Withdraw -> listOf("withdraw", state.assetId)
    is DialogState.WeeklySchedule -> listOf("weeklySchedule", state.assetId)
    DialogState.AddSalary -> listOf("addSalary")
    is DialogState.EditSalary -> listOf("editSalary", state.id)
    is DialogState.DeleteSalary -> listOf("deleteSalary", state.id)
}

private fun decodeDialog(saved: List<String>): DialogState {
    val tag = saved.firstOrNull() ?: return DialogState.None
    val args = saved.drop(1)
    val id = args.firstOrNull()
    return when (tag) {
        "setBackupPassword" -> DialogState.SetBackupPassword
        "enterBackupPassword" -> DialogState.EnterBackupPassword
        "addAccount" -> DialogState.AddAccount
        "renameAccount" -> id?.let { DialogState.RenameAccount(it) }
        "deleteAccount" -> id?.let { DialogState.DeleteAccount(it) }
        "transfer" -> DialogState.Transfer
        "cash" -> DialogState.Cash
        "addTransaction" -> DialogState.AddTransaction
        "editTransaction" -> id?.let { DialogState.EditTransaction(it) }
        "deleteTransaction" -> id?.let { DialogState.DeleteTransaction(it) }
        "deleteTransactions" -> DialogState.DeleteTransactions(args)
        "addBill" -> DialogState.AddBill
        "payBill" -> id?.let { DialogState.PayBill(it) }
        "payBills" -> DialogState.PayBills(args)
        "deleteBill" -> id?.let { DialogState.DeleteBill(it) }
        "unpayBill" -> id?.let { DialogState.UnpayBill(it) }
        "addDebt" -> DialogState.AddDebt
        "editDebt" -> id?.let { DialogState.EditDebt(it) }
        "payDebt" -> id?.let { DialogState.PayDebt(it) }
        "deleteDebt" -> id?.let { DialogState.DeleteDebt(it) }
        "addInvestment" -> DialogState.AddInvestment
        "editInvestment" -> id?.let { DialogState.EditInvestment(it) }
        "deleteInvestment" -> id?.let { DialogState.DeleteInvestment(it) }
        "addGoal" -> DialogState.AddGoal
        "editGoal" -> id?.let { DialogState.EditGoal(it) }
        "addHolding" -> id?.let { DialogState.AddHolding(it) }
        "deleteHolding" -> id?.let { DialogState.DeleteHolding(it) }
        "contribute" -> id?.let { DialogState.Contribute(it) }
        "withdraw" -> id?.let { DialogState.Withdraw(it) }
        "weeklySchedule" -> id?.let { DialogState.WeeklySchedule(it) }
        "addSalary" -> DialogState.AddSalary
        "editSalary" -> id?.let { DialogState.EditSalary(it) }
        "deleteSalary" -> id?.let { DialogState.DeleteSalary(it) }
        else -> null
    } ?: DialogState.None
}
