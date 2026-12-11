package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import com.sakume.personalfinance.ui.FinanceViewModel

@Composable
fun DialogHost(
    state: DialogState,
    vm: FinanceViewModel,
    debtFilter: String,
    backup: BackupFlow,
    onDismiss: () -> Unit
) {
    when (state) {
        DialogState.None -> Unit
        DialogState.SetBackupPassword -> SetBackupPasswordDialog(backup)
        DialogState.EnterBackupPassword -> EnterBackupPasswordDialog(backup)
        DialogState.AddAccount -> AddAccountDialog(vm, onDismiss)
        is DialogState.RenameAccount -> RenameAccountDialog(vm, state.id, onDismiss)
        is DialogState.DeleteAccount -> DeleteAccountDialog(vm, state.id, onDismiss)
        DialogState.Transfer -> TransferDialog(vm, onDismiss)
        DialogState.Cash -> CashDialog(vm, onDismiss)
        DialogState.AddTransaction -> AddTransactionDialog(vm, onDismiss)
        is DialogState.EditTransaction -> EditTransactionDialog(vm, state.id, onDismiss)
        is DialogState.DeleteTransaction -> DeleteTransactionDialog(vm, state.id, onDismiss)
        is DialogState.DeleteTransactions -> DeleteTransactionsDialog(vm, state.ids, onDismiss)
        DialogState.AddBill -> AddBillDialog(vm, onDismiss)
        is DialogState.PayBill -> PayBillDialog(vm, state.id, onDismiss)
        is DialogState.PayBills -> PayBillsDialog(vm, state.ids, onDismiss)
        is DialogState.DeleteBill -> DeleteBillDialog(vm, state.id, onDismiss)
        is DialogState.UnpayBill -> UnpayBillDialog(vm, state.id, onDismiss)
        DialogState.AddDebt -> AddDebtDialog(vm, debtFilter, onDismiss)
        is DialogState.EditDebt -> EditDebtDialog(vm, state.id, onDismiss)
        is DialogState.PayDebt -> PayDebtDialog(vm, state.id, onDismiss)
        is DialogState.DeleteDebt -> DeleteDebtDialog(vm, state.id, onDismiss)
        DialogState.AddInvestment -> AddInvestmentDialog(vm, onDismiss)
        is DialogState.EditInvestment -> EditInvestmentDialog(vm, state.platformId, onDismiss)
        is DialogState.DeleteInvestment -> DeleteInvestmentDialog(vm, state.assetId, onDismiss)
        DialogState.AddGoal -> AddGoalDialog(vm, onDismiss)
        is DialogState.EditGoal -> EditGoalDialog(vm, state.goalId, onDismiss)
        is DialogState.AddHolding -> AddHoldingDialog(vm, state.platformId, onDismiss)
        is DialogState.DeleteHolding -> DeleteHoldingDialog(vm, state.holdingId, onDismiss)
        is DialogState.Contribute -> ContributeDialog(vm, state.assetId, onDismiss)
        is DialogState.Withdraw -> WithdrawDialog(vm, state.assetId, onDismiss)
        is DialogState.WeeklySchedule -> AddWeeklyScheduleDialog(vm, state.assetId, onDismiss)
        DialogState.AddSalary -> AddSalaryDialog(vm, onDismiss)
        is DialogState.EditSalary -> EditSalaryDialog(vm, state.id, onDismiss)
        is DialogState.DeleteSalary -> DeleteSalaryDialog(vm, state.id, onDismiss)
    }
}
