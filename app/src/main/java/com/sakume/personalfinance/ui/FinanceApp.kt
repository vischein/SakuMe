package com.sakume.personalfinance.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.sakume.personalfinance.ui.components.SakuMeBottomBar
import com.sakume.personalfinance.ui.components.MessageDialog
import com.sakume.personalfinance.ui.isCashAccount
import com.sakume.personalfinance.ui.screens.AnalyticsRoute
import com.sakume.personalfinance.ui.screens.HistoryFilter
import com.sakume.personalfinance.ui.screens.HistoryFilterSaver
import com.sakume.personalfinance.ui.screens.ManageAccountsScreen
import com.sakume.personalfinance.ui.screens.BackupScreen
import com.sakume.personalfinance.ui.screens.TransactionHistoryScreen
import com.sakume.personalfinance.ui.screens.BillsScreen
import com.sakume.personalfinance.ui.screens.HomeRoute
import com.sakume.personalfinance.ui.screens.InvestmentScreen
import com.sakume.personalfinance.ui.screens.SettingsScreen
import com.sakume.personalfinance.ui.theme.SakuMeTheme
import com.sakume.personalfinance.ui.theme.Paper
import kotlinx.coroutines.launch
import com.sakume.personalfinance.data.CategoryEntity
import com.sakume.personalfinance.ui.screens.CategoriesScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.sakume.personalfinance.ui.components.LocalBottomBarInset
import com.sakume.personalfinance.ui.dialogs.DialogHost
import com.sakume.personalfinance.ui.dialogs.DialogState
import com.sakume.personalfinance.ui.dialogs.DialogStateSaver
import com.sakume.personalfinance.ui.dialogs.rememberBackupFlow
import com.sakume.personalfinance.ui.dialogs.dialogForQuickAction

private val BackStackSaver = listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() }
)

private const val TAB_STATE_PREFIX = "tab:"

@Composable
fun FinanceApp(
    vm: FinanceViewModel,
    requestedTab: String? = null,
    onStatusBarOverDark: (Boolean) -> Unit = {},
    onTabHandled: () -> Unit = {}
) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    androidx.compose.runtime.CompositionLocalProvider(LocalCategories provides categoriesById) {
        FinanceAppContent(vm, categories, requestedTab, onStatusBarOverDark, onTabHandled)
    }
}

@Composable
private fun FinanceAppContent(
    vm: FinanceViewModel,
    categories: List<CategoryEntity>,
    requestedTab: String?,
    onStatusBarOverDark: (Boolean) -> Unit,
    onTabHandled: () -> Unit
) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val investments by vm.investments.collectAsStateWithLifecycle()
    val holdings by vm.holdings.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val schedules by vm.schedules.collectAsStateWithLifecycle()
    val salaries by vm.salaries.collectAsStateWithLifecycle()
    val lockedTxIds = remember(bills, debts) {
        (bills.mapNotNull { it.paymentTransactionId } + debts.mapNotNull { it.paymentTransactionId }).toSet()
    }
    var tab by rememberSaveable { mutableStateOf("Home") }
    val backStack = rememberSaveable(saver = BackStackSaver) { mutableStateListOf<String>() }
    val subScreen: String? = backStack.lastOrNull()
    val screenStates = rememberSaveableStateHolder()

    fun navigateTo(route: String) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

    fun navigateBack() {
        if (backStack.isNotEmpty()) screenStates.removeState(backStack.removeAt(backStack.lastIndex))
    }

    fun resetNavigation() {
        backStack.forEach { screenStates.removeState(it) }
        backStack.clear()
    }

    var homeBarDark by remember { mutableStateOf(true) }
    val statusBarView = LocalView.current
    val barOverDark = tab == "Home" && subScreen == null && homeBarDark

    LaunchedEffect(barOverDark) {
        onStatusBarOverDark(barOverDark)
    }

    SideEffect {
        val window = statusBarView.context.findHostActivity()?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, statusBarView).isAppearanceLightStatusBars = !barOverDark
        }
    }

    var historyAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var historyFilter by rememberSaveable(stateSaver = HistoryFilterSaver) { mutableStateOf<HistoryFilter?>(null) }

    var analyticsPeriodIndex by rememberSaveable { mutableStateOf(0) }
    val analyticsListState = rememberLazyListState()
    var billsProviderFilter by rememberSaveable { mutableStateOf("Semua") }
    var debtFilter by rememberSaveable { mutableStateOf("Semua") }
    var investSegment by rememberSaveable { mutableStateOf<Int?>(null) }
    var dialog by rememberSaveable(stateSaver = DialogStateSaver) { mutableStateOf<DialogState>(DialogState.None) }
    var error by rememberSaveable { mutableStateOf("") }
    val backup = rememberBackupFlow(
        vm = vm,
        currentDialog = { dialog },
        showDialog = { dialog = it }
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val investGoals = investments.filter { !it.archived && it.isGoal }
    val investPlatforms = investments.filter { !it.archived && !it.isGoal }
    val activeInvestSegment = investSegment ?: if (investGoals.isEmpty() && investPlatforms.isNotEmpty()) 1 else 0

    LaunchedEffect(requestedTab) {
        val t = requestedTab
        if (t != null) {
            if (t in setOf("Home", "Analisis", "Bills", "Invest", "Debts", "More")) {
                if (t == "Debts" || t == "More") {
                    investSegment = 2
                    tab = "Invest"
                } else {
                    tab = t
                }
                resetNavigation()
                if (t == "Bills") billsProviderFilter = "Semua"
            }
            onTabHandled()
        }
    }

    LaunchedEffect(subScreen) {
        if (subScreen != "txHistory") {
            historyFilter = null
            historyAccountId = null
        }
    }

    LaunchedEffect(dialog) {
        if (dialog == DialogState.EnterBackupPassword && backup.pendingRestoreText == null) dialog = DialogState.None
    }

    BackHandler(enabled = backStack.isNotEmpty() || tab != "Home") {
        if (backStack.isNotEmpty()) navigateBack() else tab = "Home"
    }

    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.processDueSchedules { result -> Notify.scheduleResult(context, result) }
    }

    LaunchedEffect(Unit) {
        vm.errors.collect { message -> error = message }
    }

    val density = LocalDensity.current
    var bottomBarInset by remember { mutableStateOf(0.dp) }

    SakuMeTheme {
        Scaffold(
            containerColor = Paper,
            content = { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    CompositionLocalProvider(LocalBottomBarInset provides bottomBarInset) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            screenStates.SaveableStateProvider(subScreen ?: (TAB_STATE_PREFIX + tab)) {
                                if (subScreen == "settings") {
                                    SettingsScreen(
                                        salaries = salaries,
                                        accounts = accounts,
                                        onBack = { navigateBack() },
                                        onOpenBackup = { navigateTo("backup") },
                                        onOpenCategories = { navigateTo("categories") },
                                        onAddSalary = { dialog = DialogState.AddSalary },
                                        onEditSalary = { s -> dialog = DialogState.EditSalary(s.id) },
                                        onToggleSalary = { s, on -> vm.setSalaryEnabled(s.id, on) },
                                        onDeleteSalary = { s -> dialog = DialogState.DeleteSalary(s.id) }
                                    )
                                } else if (subScreen == "categories") {
                                    val usage by vm.categoryUsage.collectAsStateWithLifecycle()
                                    CategoriesScreen(
                                        categories = categories,
                                        usage = usage,
                                        onBack = { navigateBack() },
                                        onAdd = { n, k, i, c -> vm.addCategory(n, k, i, c) { error = it } },
                                        onUpdate = { id, n, i, c -> vm.updateCategory(id, n, i, c) { error = it } },
                                        onDelete = { id -> vm.deleteCategory(id) { error = it } }
                                    )
                                } else if (subScreen == "txHistory") {
                                    TransactionHistoryScreen(
                                        vm = vm,
                                        accounts = accounts,
                                        onBack = { navigateBack() },
                                        accountFilter = historyAccountId,
                                        initialFilter = historyFilter,
                                        onDeleteMany = { ids ->
                                            dialog = DialogState.DeleteTransactions(ids)
                                        },
                                        lockedTxIds = lockedTxIds,
                                        onEditTransaction = { tx -> dialog = DialogState.EditTransaction(tx.id) },
                                        onDeleteTransaction = { tx -> dialog = DialogState.DeleteTransaction(tx.id) }
                                    )
                                } else if (subScreen == "backup") {
                                    BackupScreen(
                                        refreshKey = backup.refreshKey,
                                        onBack = { navigateBack() },
                                        onExport = { backup.requestExport() },
                                        onSetPassword = { backup.requestSetPassword() },
                                        onImport = { backup.launchImport() },
                                        onBackupNow = { backup.backupNow() },
                                        onPickFolder = { backup.launchFolderPicker() },
                                        onClearFolder = { backup.clearFolder() },
                                        onRestore = { entry -> backup.restoreEntry(entry) },
                                        onDeleteEntry = { entry -> backup.deleteEntry(entry) }
                                    )
                                } else if (subScreen == "manageAccounts") {
                                    val txCountByAccount by vm.transactionCountByAccount.collectAsStateWithLifecycle()
                                    ManageAccountsScreen(
                                        accounts = accounts,
                                        txCountByAccount = txCountByAccount,
                                        onAdd = { dialog = DialogState.AddAccount },
                                        onTransfer = { dialog = DialogState.Transfer },
                                        onAddTx = { dialog = DialogState.AddTransaction },
                                        onAccountClick = { account -> historyAccountId = account.id; navigateTo("txHistory") },
                                        onCash = { dialog = DialogState.Cash },
                                        onRename = { a -> dialog = DialogState.RenameAccount(a.id) },
                                        onDelete = { a -> dialog = DialogState.DeleteAccount(a.id) },
                                        onReorder = { ids -> vm.reorderAccounts(ids) },
                                        onBack = { navigateBack() }
                                    )
                                } else when (tab) {
                                    "Home" -> HomeRoute(
                                        vm = vm,
                                        onStatusBarDark = { homeBarDark = it },
                                        accounts = accounts,
                                        bills = bills,
                                        investments = investments,
                                        debts = debts,
                                        onAction = { action ->
                                            when {
                                                action == "history:income" || action == "history:expense" -> {
                                                    val income = action == "history:income"
                                                    historyAccountId = null
                                                    historyFilter = HistoryFilter(
                                                        type = if (income) "income" else "expense",
                                                        startMillis = startOfMonthMillis(),
                                                        title = if (income) "Dana masuk bulan ini" else "Dana keluar bulan ini"
                                                    )
                                                    navigateTo("txHistory")
                                                }
                                                action == "accounts" -> navigateTo("manageAccounts")
                                                action.startsWith("accountHistory:") -> {
                                                    historyAccountId = action.removePrefix("accountHistory:")
                                                    navigateTo("txHistory")
                                                }
                                                action == "cashHistory" -> {
                                                    val cash = accounts.firstOrNull { isCashAccount(it) }
                                                    if (cash != null) {
                                                        historyAccountId = cash.id
                                                        navigateTo("txHistory")
                                                    } else {
                                                        navigateTo("manageAccounts")
                                                    }
                                                }
                                                action == "bills" -> {
                                                    billsProviderFilter = "Semua"
                                                    tab = "Bills"
                                                }
                                                action.startsWith("bills:") -> {
                                                    billsProviderFilter = action.removePrefix("bills:")
                                                    tab = "Bills"
                                                }
                                                action == "invest" -> {
                                                    investSegment = 1
                                                    tab = "Invest"
                                                }
                                                action == "invest:goals" -> {
                                                    investSegment = 0
                                                    tab = "Invest"
                                                }
                                                action == "more:piutang" -> {
                                                    debtFilter = "Piutang"
                                                    investSegment = 2
                                                    tab = "Invest"
                                                }
                                                action == "more:utang" -> {
                                                    debtFilter = "Utang"
                                                    investSegment = 2
                                                    tab = "Invest"
                                                }
                                                else -> dialog = dialogForQuickAction(action)
                                            }
                                        },
                                        onOpenSettings = { navigateTo("settings") },
                                        onSeeAllTx = {
                                            historyAccountId = null
                                            historyFilter = null
                                            navigateTo("txHistory")
                                        }
                                    )
                                    "Analisis" -> AnalyticsRoute(
                                        vm = vm,
                                        accounts = accounts,
                                        bills = bills,
                                        debts = debts,
                                        onManageAccounts = { navigateTo("manageAccounts") },
                                        onOpenHistory = { f ->
                                            historyAccountId = null
                                            historyFilter = f
                                            navigateTo("txHistory")
                                        },
                                        onOpenDebts = { filter ->
                                            debtFilter = filter
                                            resetNavigation()
                                            investSegment = 2
                                            tab = "Invest"
                                        },
                                        periodIndex = analyticsPeriodIndex,
                                        onPeriodIndexChange = { analyticsPeriodIndex = it },
                                        listState = analyticsListState
                                    )
                                    "Bills" -> BillsScreen(
                                        bills = bills,
                                        accounts = accounts,
                                        initialProvider = billsProviderFilter,
                                        onPay = { b -> dialog = DialogState.PayBill(b.id) },
                                        onPayMonth = { list -> dialog = DialogState.PayBills(list.map { it.id }) },
                                        onDelete = { b -> dialog = DialogState.DeleteBill(b.id) },
                                        onDeleteMany = { ids, onResult ->
                                            vm.deleteBills(
                                                ids,
                                                error = { msg -> error = msg; onResult(false) },
                                                onSuccess = { onResult(true) }
                                            )
                                        },
                                        onUnpay = { b -> dialog = DialogState.UnpayBill(b.id) }
                                    )
                                    "Invest" -> InvestmentScreen(
                                        items = investments,
                                        accounts = accounts,
                                        schedules = schedules,
                                        holdings = holdings,
                                        segment = activeInvestSegment,
                                        onSegmentChange = { investSegment = it },
                                        onAdd = { dialog = DialogState.AddInvestment },
                                        onAddGoal = { dialog = DialogState.AddGoal },
                                        onEditGoal = { a -> dialog = DialogState.EditGoal(a.id) },
                                        onAddHolding = { a -> dialog = DialogState.AddHolding(a.id) },
                                        onDeleteHolding = { h -> dialog = DialogState.DeleteHolding(h.id) },
                                        onContribute = { a -> dialog = DialogState.Contribute(a.id) },
                                        onWithdraw = { a -> dialog = DialogState.Withdraw(a.id) },
                                        onSchedule = { a -> dialog = DialogState.WeeklySchedule(a.id) },
                                        onToggleSchedule = { s, on -> vm.setScheduleEnabled(s.id, on) },
                                        onDeleteSchedule = { s -> vm.deleteSchedule(s.id) },
                                        onEdit = { a -> dialog = DialogState.EditInvestment(a.id) },
                                        onDelete = { a -> dialog = DialogState.DeleteInvestment(a.id) },
                                        debts = debts,
                                        debtFilter = debtFilter,
                                        onDebtFilterChange = { debtFilter = it },
                                        onAddDebt = { dialog = DialogState.AddDebt },
                                        onPaidDebt = { d -> dialog = DialogState.PayDebt(d.id) },
                                        onUnpaidDebt = { d -> vm.markDebtUnpaid(d) { error = it } },
                                        onEditDebt = { d -> dialog = DialogState.EditDebt(d.id) },
                                        onDeleteDebt = { d -> dialog = DialogState.DeleteDebt(d.id) }
                                    )
                                }
                            }
                        }
                    }
                    SakuMeBottomBar(
                        selected = tab,
                        investSegment = activeInvestSegment,
                        onQuickAction = { key -> dialog = dialogForQuickAction(key) },
                        onSelect = { label ->
                            tab = label
                            resetNavigation()
                            if (label == "Bills") billsProviderFilter = "Semua"
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { bottomBarInset = with(density) { it.height.toDp() } }
                    )
                }
            }
        )

        if (backup.importResult.isNotBlank()) {
            MessageDialog("Backup", backup.importResult) { backup.importResult = "" }
        }
        if (error.isNotBlank()) {
            MessageDialog("Tidak dapat memproses", error) { error = "" }
        }

        DialogHost(
            state = dialog,
            vm = vm,
            debtFilter = debtFilter,
            backup = backup,
            onDismiss = { dialog = DialogState.None }
        )
    }
}

private fun android.content.Context.findHostActivity(): android.app.Activity? {
    var c: android.content.Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return null
}
