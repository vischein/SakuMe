package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.GOAL_CATEGORIES
import com.sakume.personalfinance.data.HOLDING_TYPES
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.ChoiceField
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.DateField
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.InvestmentTransferDialog
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.TextField
import com.sakume.personalfinance.ui.components.rememberChoiceState
import com.sakume.personalfinance.ui.components.rememberDateState
import com.sakume.personalfinance.ui.components.rememberMoneyState
import com.sakume.personalfinance.ui.components.rememberTextState
import com.sakume.personalfinance.ui.rupiah

data class PlatformForm(val name: String, val target: Long?)

@Composable
private fun PlatformFormSheet(
    title: String,
    keyPrefix: String,
    nameLabel: String,
    initialName: String,
    initialTarget: String,
    onDismiss: () -> Unit,
    onSubmit: suspend (PlatformForm) -> String?
) {
    val name = rememberTextState("$keyPrefix.name", initial = initialName, required = true)
    val target = rememberMoneyState("$keyPrefix.target", initial = initialTarget)
    FormSheet(
        title = title,
        canSubmit = name.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(name.value, target.value),
        onSubmit = { onSubmit(PlatformForm(name.text, target.amountOrNull)) }
    ) {
        TextField(name, nameLabel)
        MoneyField(target, "Target (opsional)")
    }
}

@Composable
fun AddInvestmentDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    PlatformFormSheet(
        title = "Platform investasi",
        keyPrefix = "addInvestment",
        nameLabel = "Nama platform (mis. Pluang, Bybit)",
        initialName = "",
        initialTarget = "",
        onDismiss = onDismiss
    ) { form ->
        vm.attempt { addInvestment(form.name, form.target) }
    }
}

@Composable
fun EditInvestmentDialog(vm: FinanceViewModel, platformId: String, onDismiss: () -> Unit) {
    val investments by vm.investments.collectAsStateWithLifecycle()
    val asset = investments.firstOrNull { it.id == platformId }
    if (asset == null) {
        onDismiss()
    } else {
        PlatformFormSheet(
            title = "Edit platform",
            keyPrefix = "editInvestment.${asset.id}",
            nameLabel = "Nama platform",
            initialName = asset.name,
            initialTarget = asset.target?.toString().orEmpty(),
            onDismiss = onDismiss
        ) { form ->
            vm.attempt { updateInvestment(asset.id, form.name, form.target) }
        }
    }
}

@Composable
fun DeleteInvestmentDialog(vm: FinanceViewModel, assetId: String, onDismiss: () -> Unit) {
    val investments by vm.investments.collectAsStateWithLifecycle()
    ConfirmDialog(
        title = if (investments.firstOrNull { it.id == assetId }?.isGoal == true)
            "Hapus goal ini dan kembalikan semua tabungan ke rekening asal?"
        else "Hapus aset dan kembalikan sisa kontribusi ke rekening asal? Biaya admin yang sudah dibayar tidak dikembalikan.",
        confirm = {
            val id = assetId
            vm.attemptWithSafetyBackup("hapus-aset") { deleteInvestment(id) }
        },
        cancel = { onDismiss() }
    )
}

data class GoalForm(
    val name: String,
    val target: Long,
    val dueMillis: Long?,
    val category: String
)

@Composable
private fun GoalFormSheet(
    title: String,
    keyPrefix: String,
    nameLabel: String,
    initialName: String,
    initialTarget: String,
    initialCategory: String?,
    initialDue: Long?,
    onDismiss: () -> Unit,
    onSubmit: suspend (GoalForm) -> String?
) {
    val name = rememberTextState("$keyPrefix.name", initial = initialName, required = true)
    val target = rememberMoneyState("$keyPrefix.target", initial = initialTarget, required = true)
    val due = rememberDateState("$keyPrefix.due", initialDue)
    val category = rememberChoiceState(
        "$keyPrefix.category",
        initialIndex = GOAL_CATEGORIES.indexOf(initialCategory).coerceAtLeast(0),
        optionCount = GOAL_CATEGORIES.size
    )
    FormSheet(
        title = title,
        canSubmit = name.problem == null && target.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(name.value, target.value, due.millis, category.index),
        onSubmit = {
            onSubmit(
                GoalForm(
                    name = name.text,
                    target = target.amount,
                    dueMillis = due.millis,
                    category = category.selected(GOAL_CATEGORIES) ?: "Lainnya"
                )
            )
        }
    ) {
        TextField(name, nameLabel)
        MoneyField(target, "Target")
        DateField("Tenggat (opsional)", due, optional = true)
        ChoiceField("Kategori", GOAL_CATEGORIES, category, display = { it }, asChips = true)
    }
}

@Composable
fun AddGoalDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    GoalFormSheet(
        title = "Goal tabungan baru",
        keyPrefix = "addGoal",
        nameLabel = "Nama goal (mis. Liburan Bali)",
        initialName = "",
        initialTarget = "",
        initialCategory = null,
        initialDue = null,
        onDismiss = onDismiss
    ) { form ->
        vm.attempt { addGoal(form.name, form.target, form.dueMillis, form.category) }
    }
}

@Composable
fun EditGoalDialog(vm: FinanceViewModel, goalId: String, onDismiss: () -> Unit) {
    val investments by vm.investments.collectAsStateWithLifecycle()
    val goal = investments.firstOrNull { it.id == goalId && it.isGoal }
    if (goal == null) {
        onDismiss()
    } else {
        GoalFormSheet(
            title = "Ubah goal",
            keyPrefix = "editGoal.${goal.id}",
            nameLabel = "Nama goal",
            initialName = goal.name,
            initialTarget = goal.target?.toString().orEmpty(),
            initialCategory = goal.category,
            initialDue = goal.deadlineMillis,
            onDismiss = onDismiss
        ) { form ->
            vm.attempt { updateGoal(goal.id, form.name, form.target, form.dueMillis, form.category) }
        }
    }
}

data class HoldingForm(val name: String, val cost: Long, val type: String)

@Composable
fun AddHoldingDialog(vm: FinanceViewModel, platformId: String, onDismiss: () -> Unit) {
    val investments by vm.investments.collectAsStateWithLifecycle()
    val platform = investments.firstOrNull { it.id == platformId }
    val keyPrefix = "addHolding.$platformId"
    val name = rememberTextState("$keyPrefix.name", required = true)
    val cost = rememberMoneyState("$keyPrefix.cost", required = true)
    val type = rememberChoiceState("$keyPrefix.type", optionCount = HOLDING_TYPES.size)
    FormSheet(
        title = "Tambah aset" + (platform?.let { " di ${it.name}" } ?: ""),
        canSubmit = name.problem == null && cost.problem == null,
        onDismiss = onDismiss,
        resetErrorOn = listOf(name.value, cost.value, type.index),
        onSubmit = {
            val form = HoldingForm(name.text, cost.amount, type.selected(HOLDING_TYPES).orEmpty())
            if (platform == null) "Platform tidak ditemukan"
            else vm.attempt { addHolding(platform.id, form.name, form.type, form.cost) }
        }
    ) {
        ChoiceField("", HOLDING_TYPES, type, display = { it }, asChips = HOLDING_TYPES.size <= 3)
        TextField(name, "Nama aset (mis. BTC, VOO, AAPL)")
        MoneyField(cost, "Modal")
    }
}

@Composable
fun DeleteHoldingDialog(vm: FinanceViewModel, holdingId: String, onDismiss: () -> Unit) {
    val holdings by vm.holdings.collectAsStateWithLifecycle()
    val holding = holdings.firstOrNull { it.id == holdingId }
    ConfirmDialog(
        title = if (holding == null) "Hapus aset?"
        else "Hapus aset \"${holding.name}\"? Modal ${rupiah(holding.cost)} kembali menjadi saldo tersedia di platform.",
        confirm = {
            if (holding == null) null else vm.attempt { deleteHolding(holding.id) }
        },
        cancel = { onDismiss() }
    )
}

@Composable
fun ContributeDialog(vm: FinanceViewModel, assetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val investments by vm.investments.collectAsStateWithLifecycle()
    val asset = investments.firstOrNull { it.id == assetId }
    val isGoal = asset?.isGoal == true
    InvestmentTransferDialog(
        title = if (isGoal) "Nabung ke ${asset?.name.orEmpty()}" else "Setor investasi",
        accountLabel = "Dari rekening",
        accounts = accounts,
        showFee = !isGoal,
        onDismiss = { onDismiss() }
    ) { acc, amount, adminFee ->
        when {
            asset == null -> "Aset tidak ditemukan"
            amount <= 0 -> "Nominal harus lebih dari nol"
            !acc.canHold(acc.balance - amount - adminFee) ->
                if (acc.isCredit) "Limit kredit ${acc.name} tidak cukup" else "Saldo rekening tidak cukup"
            else -> vm.attempt { contribute(asset.id, acc.id, amount, adminFee) }
        }
    }
}

@Composable
fun WithdrawDialog(vm: FinanceViewModel, assetId: String, onDismiss: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val investments by vm.investments.collectAsStateWithLifecycle()
    val holdings by vm.holdings.collectAsStateWithLifecycle()
    val asset = investments.firstOrNull { it.id == assetId }
    val available = asset?.let { a ->
        a.value - holdings.filter { it.platformId == a.id }.sumOf { it.cost }
    } ?: 0L
    val isGoal = asset?.isGoal == true
    InvestmentTransferDialog(
        title = if (isGoal) "Ambil dari ${asset?.name.orEmpty()}" else "Tarik investasi",
        accountLabel = "Ke rekening",
        accounts = accounts,
        infoText = if (isGoal) "Saldo tabungan: ${rupiah(available)}"
        else "Saldo tersedia di platform: ${rupiah(available)}",
        showFee = !isGoal,
        onDismiss = { onDismiss() }
    ) { acc, amount, adminFee ->
        when {
            asset == null -> "Aset tidak ditemukan"
            amount <= 0 -> "Nominal harus lebih dari nol"
            amount > available -> "Maksimal ${rupiah(available)}"
            adminFee > amount -> "Biaya admin melebihi nominal tarik"
            else -> vm.attempt { withdraw(asset.id, acc.id, amount, adminFee) }
        }
    }
}
