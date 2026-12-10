package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakume.personalfinance.data.GOAL_CATEGORIES
import com.sakume.personalfinance.data.HOLDING_TYPES
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.FormDialog
import com.sakume.personalfinance.ui.components.FormSheet
import com.sakume.personalfinance.ui.components.InvestmentTransferDialog
import com.sakume.personalfinance.ui.components.MoneyField
import com.sakume.personalfinance.ui.components.TextField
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
        else "Hapus aset dan refund semua kontribusi beserta biaya admin ke rekening yang dipilih?",
        confirm = {
            val id = assetId
            vm.attempt { deleteInvestment(id) }
        },
        cancel = { onDismiss() }
    )
}

@Composable
fun AddGoalDialog(vm: FinanceViewModel, onDismiss: () -> Unit) {
    FormDialog(
        title = "Goal tabungan baru",
        fields = listOf("Nama goal (mis. Liburan Bali)", "Target"),
        options = GOAL_CATEGORIES,
        optionLabel = "Kategori",
        optionsAsChips = true,
        includeDueDate = true,
        dueDateOptional = true,
        dueDateLabel = "Tenggat (opsional)",
        requiredFields = setOf(0, 1),
        onDismiss = { onDismiss() }
    ) { v ->
        val target = v[1].filter { it.isDigit() }.toLongOrNull() ?: 0L
        val due = v.getOrNull(2)?.toLongOrNull()
        val category = v.getOrElse(3) { "Lainnya" }
        vm.attempt { addGoal(v[0], target, due, category) }
    }
}

@Composable
fun EditGoalDialog(vm: FinanceViewModel, goalId: String, onDismiss: () -> Unit) {
    val investments by vm.investments.collectAsStateWithLifecycle()
    val goal = investments.firstOrNull { it.id == goalId && it.isGoal }
    if (goal == null) {
        onDismiss()
    } else {
        FormDialog(
            title = "Ubah goal",
            fields = listOf("Nama goal", "Target"),
            options = GOAL_CATEGORIES,
            optionLabel = "Kategori",
            optionsAsChips = true,
            initialOptionIndex = GOAL_CATEGORIES.indexOf(goal.category).coerceAtLeast(0),
            includeDueDate = true,
            dueDateOptional = true,
            dueDateLabel = "Tenggat (opsional)",
            initialDueDateMillis = goal.deadlineMillis,
            initialValues = listOf(goal.name, goal.target?.toString().orEmpty()),
            requiredFields = setOf(0, 1),
            onDismiss = { onDismiss() }
        ) { v ->
            val target = v[1].filter { it.isDigit() }.toLongOrNull() ?: 0L
            val due = v.getOrNull(2)?.toLongOrNull()
            val category = v.getOrElse(3) { goal.category }
            vm.attempt { updateGoal(goal.id, v[0], target, due, category) }
        }
    }
}

@Composable
fun AddHoldingDialog(vm: FinanceViewModel, platformId: String, onDismiss: () -> Unit) {
    val investments by vm.investments.collectAsStateWithLifecycle()
    val platform = investments.firstOrNull { it.id == platformId }
    FormDialog(
        title = "Tambah aset" + (platform?.let { " di ${it.name}" } ?: ""),
        fields = listOf("Nama aset (mis. BTC, VOO, AAPL)", "Modal"),
        moneyFields = setOf(1),
        manualMoneyFields = setOf(1),
        options = HOLDING_TYPES,
        optionLabel = "",
        optionBeforeField = 0,
        requiredFields = setOf(0, 1),
        onDismiss = { onDismiss() }
    ) { v ->
        val cost = v[1].filter { it.isDigit() }.toLongOrNull() ?: 0L
        if (platform == null) "Platform tidak ditemukan"
        else vm.attempt { addHolding(platform.id, v[0], v[2], cost) }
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
