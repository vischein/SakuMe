package com.sakume.personalfinance.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.FileProvider
import java.io.File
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
import androidx.compose.runtime.produceState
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
import com.sakume.personalfinance.data.ACCOUNT_TYPES
import com.sakume.personalfinance.data.BackupCodec
import com.sakume.personalfinance.data.BackupManager
import com.sakume.personalfinance.data.GOAL_CATEGORIES
import com.sakume.personalfinance.data.HOLDING_TYPES
import com.sakume.personalfinance.data.accountTypeLabel
import com.sakume.personalfinance.ui.components.AccountPickerDialog
import com.sakume.personalfinance.ui.components.BackupPasswordDialog
import com.sakume.personalfinance.ui.components.InvestmentTransferDialog
import com.sakume.personalfinance.ui.components.WeeklyScheduleDialog
import com.sakume.personalfinance.ui.components.CashTransferDialog
import com.sakume.personalfinance.ui.components.ConfirmDialog
import com.sakume.personalfinance.ui.components.DebtPaymentDialog
import com.sakume.personalfinance.ui.components.SakuMeBottomBar
import com.sakume.personalfinance.ui.components.FormDialog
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.sakume.personalfinance.data.CategoryEntity
import com.sakume.personalfinance.data.TransactionEntity
import com.sakume.personalfinance.ui.screens.CategoriesScreen
import com.sakume.personalfinance.data.CategoryIds
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.sakume.personalfinance.ui.components.LocalBottomBarInset

private val BackStackSaver = listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() }
)

private const val TAB_STATE_PREFIX = "tab:"

private sealed interface EditLookup {
    data object Loading : EditLookup
    data class Done(val tx: TransactionEntity?) : EditLookup
}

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
    var dialog by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    var importResult by rememberSaveable { mutableStateOf("") }
    var backupRefresh by remember { mutableStateOf(0) }
    var pendingRestoreText by remember { mutableStateOf<String?>(null) }
    var pwError by rememberSaveable { mutableStateOf<String?>(null) }
    var shareAfterPassword by rememberSaveable { mutableStateOf(false) }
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
        if (dialog == "enterbackuppw" && pendingRestoreText == null) dialog = ""
    }

    BackHandler(enabled = backStack.isNotEmpty() || tab != "Home") {
        if (backStack.isNotEmpty()) navigateBack() else tab = "Home"
    }

    fun shareBackup() {
        scope.launch {
            try {
                val text = vm.exportJson()
                val file = withContext(Dispatchers.IO) {
                    context.cacheDir.listFiles { f ->
                        f.isFile && f.name.startsWith("sakume_backup_") && f.name.endsWith(".json")
                    }?.forEach { it.delete() }
                    File(context.cacheDir, "sakume_backup_${System.currentTimeMillis()}.json").also { it.writeText(text) }
                }
                val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Backup SakuMe")
                    putExtra(Intent.EXTRA_TEXT, "Backup data SakuMe")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Bagikan backup SakuMe"))
            } catch (e: Exception) {
                importResult = "Gagal membagikan backup: ${e.message}"
            }
        }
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

    fun restoreFromText(text: String, legacy: Boolean, password: CharArray? = null) {
        vm.importJson(
            json = text,
            password = password,
            onDone = { note ->
                pendingRestoreText = null
                pwError = null
                if (dialog == "enterbackuppw") dialog = ""
                backupRefresh++
                importResult = ((if (legacy) "Data lama berhasil diimpor. " else "Backup berhasil dipulihkan. ") + note).trim()
            },
            error = { err ->
                pendingRestoreText = null
                pwError = null
                if (dialog == "enterbackuppw") dialog = ""
                importResult = "Gagal mengimpor: $err"
            },
            onNeedPassword = { wrong ->
                pendingRestoreText = text
                pwError = if (wrong) "Password salah (atau file backup rusak). Coba lagi." else null
                dialog = "enterbackuppw"
            }
        )
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                restoreFromText(text, BackupCodec.isLegacySakuMe(text))
            } catch (e: Exception) {
                importResult = "Gagal membaca file: ${e.message}"
            }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                AppPrefs.setAutoBackupFolder(context, uri.toString())
                scope.launch {
                    val r = BackupManager.runBackup(context, force = true, source = "manual")
                    backupRefresh++
                    importResult = when {
                        r.status == BackupManager.Status.FAILED -> "Folder dipilih, tetapi backup gagal: ${r.message}"
                        r.status == BackupManager.Status.SKIPPED -> "Folder dipilih. Daftar backup di folder akan muncul di bawah."
                        r.folderError != null -> r.folderError ?: ""
                        else -> "Folder dipilih. Backup tersalin ke folder tersebut."
                    }
                }
            } catch (e: Exception) {
                importResult = "Folder tidak bisa dipakai: ${e.message}"
            }
        }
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
                                        onAddSalary = { dialog = "salary" },
                                        onEditSalary = { s -> dialog = "editsalary:${s.id}" },
                                        onToggleSalary = { s, on -> vm.setSalaryEnabled(s.id, on) },
                                        onDeleteSalary = { s -> dialog = "deletesalary:${s.id}" }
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
                                    val historyTx by vm.transactions.collectAsStateWithLifecycle()
                                    TransactionHistoryScreen(
                                        accounts = accounts,
                                        tx = historyTx,
                                        onBack = { navigateBack() },
                                        accountFilter = historyAccountId,
                                        initialFilter = historyFilter,
                                        onDeleteMany = { ids ->
                                            dialog = "deletetxmany:${ids.joinToString(",")}"
                                        },
                                        lockedTxIds = lockedTxIds,
                                        onEditTransaction = { tx -> dialog = "edittransaction:${tx.id}" },
                                        onDeleteTransaction = { tx -> dialog = "deletetx:${tx.id}" }
                                    )
                                } else if (subScreen == "backup") {
                                    BackupScreen(
                                        refreshKey = backupRefresh,
                                        onBack = { navigateBack() },
                                        onExport = {
                                            if (BackupManager.hasPassword(context)) {
                                                shareBackup()
                                            } else {
                                                shareAfterPassword = true
                                                pwError = null
                                                dialog = "setbackuppw"
                                            }
                                        },
                                        onSetPassword = {
                                            shareAfterPassword = false
                                            pwError = null
                                            dialog = "setbackuppw"
                                        },
                                        onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "text/*", "*/*")) },
                                        onBackupNow = {
                                            vm.backupNow { r ->
                                                backupRefresh++
                                                importResult = when (r.status) {
                                                    BackupManager.Status.SAVED ->
                                                        if (r.folderError != null) "Backup tersimpan di app, tetapi folder gagal: ${r.folderError}"
                                                        else "Backup berhasil disimpan."
                                                    BackupManager.Status.SKIPPED -> r.message
                                                    BackupManager.Status.FAILED -> "Backup gagal: ${r.message}"
                                                }
                                            }
                                        },
                                        onPickFolder = { folderLauncher.launch(null) },
                                        onClearFolder = {
                                            AppPrefs.setAutoBackupFolder(context, null)
                                            backupRefresh++
                                        },
                                        onRestore = { entry ->
                                            scope.launch {
                                                try {
                                                    val text = BackupManager.readText(context, entry)
                                                    restoreFromText(text, BackupCodec.isLegacySakuMe(text))
                                                } catch (e: Exception) {
                                                    importResult = "Gagal membaca backup: ${e.message}"
                                                }
                                            }
                                        },
                                        onDeleteEntry = { entry ->
                                            scope.launch {
                                                try {
                                                    BackupManager.delete(context, entry)
                                                } catch (e: Exception) {
                                                    importResult = "Gagal menghapus: ${e.message}"
                                                }
                                                backupRefresh++
                                            }
                                        }
                                    )
                                } else if (subScreen == "manageAccounts") {
                                    val txCountByAccount by vm.transactionCountByAccount.collectAsStateWithLifecycle()
                                    ManageAccountsScreen(
                                        accounts = accounts,
                                        txCountByAccount = txCountByAccount,
                                        onAdd = { dialog = "account" },
                                        onTransfer = { dialog = "transfer" },
                                        onAddTx = { dialog = "transaction" },
                                        onAccountClick = { account -> historyAccountId = account.id; navigateTo("txHistory") },
                                        onCash = { dialog = "cash" },
                                        onRename = { a -> dialog = "renameaccount:${a.id}" },
                                        onDelete = { a -> dialog = "deleteaccount:${a.id}" },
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
                                                else -> dialog = action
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
                                        onPay = { b -> dialog = "paybill:${b.id}" },
                                        onPayMonth = { list -> dialog = "paymany:${list.joinToString(",") { it.id }}" },
                                        onDelete = { b -> dialog = "deletebill:${b.id}" },
                                        onDeleteMany = { ids, onResult ->
                                            vm.deleteBills(
                                                ids,
                                                error = { msg -> error = msg; onResult(false) },
                                                onSuccess = { onResult(true) }
                                            )
                                        },
                                        onUnpay = { b -> dialog = "unpaybill:${b.id}" }
                                    )
                                    "Invest" -> InvestmentScreen(
                                        items = investments,
                                        accounts = accounts,
                                        schedules = schedules,
                                        holdings = holdings,
                                        segment = activeInvestSegment,
                                        onSegmentChange = { investSegment = it },
                                        onAdd = { dialog = "investment" },
                                        onAddGoal = { dialog = "goal" },
                                        onEditGoal = { a -> dialog = "editgoal:${a.id}" },
                                        onAddHolding = { a -> dialog = "addholding:${a.id}" },
                                        onDeleteHolding = { h -> dialog = "delholding:${h.id}" },
                                        onContribute = { a -> dialog = "contribute:${a.id}" },
                                        onWithdraw = { a -> dialog = "withdraw:${a.id}" },
                                        onSchedule = { a -> dialog = "schedule:${a.id}" },
                                        onToggleSchedule = { s, on -> vm.setScheduleEnabled(s.id, on) },
                                        onDeleteSchedule = { s -> vm.deleteSchedule(s.id) },
                                        onEdit = { a -> dialog = "editinvest:${a.id}" },
                                        onDelete = { a -> dialog = "deleteinvest:${a.id}" },
                                        debts = debts,
                                        debtFilter = debtFilter,
                                        onDebtFilterChange = { debtFilter = it },
                                        onAddDebt = { dialog = "debt" },
                                        onPaidDebt = { d -> dialog = "paydebt:${d.id}" },
                                        onUnpaidDebt = { d -> vm.markDebtUnpaid(d) { error = it } },
                                        onEditDebt = { d -> dialog = "editdebt:${d.id}" },
                                        onDeleteDebt = { d -> dialog = "deletedebt:${d.id}" }
                                    )
                                }
                            }
                        }
                    }
                    SakuMeBottomBar(
                        selected = tab,
                        investSegment = activeInvestSegment,
                        onQuickAction = { key -> dialog = key },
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

        if (importResult.isNotBlank()) {
            MessageDialog("Backup", importResult) { importResult = "" }
        }
        if (error.isNotBlank()) {
            MessageDialog("Tidak dapat memproses", error) { error = "" }
        }

        when {
            dialog == "setbackuppw" -> BackupPasswordDialog(
                title = "Atur password backup",
                detail = if (shareAfterPassword)
                    "Untuk membagikan backup, atur dulu password backup. File ekspor hanya bisa dibuka dengan " +
                        "password ini, di HP mana pun."
                else
                    "Password ini dipakai untuk semua backup berikutnya (otomatis maupun ekspor), supaya bisa " +
                        "dipulihkan di HP lain atau setelah install ulang. Backup yang dibuat sebelum password " +
                        "diganti tetap memakai password lamanya.",
                confirmField = true,
                errorText = pwError,
                actionLabel = "Simpan",
                onDismiss = { dialog = ""; pwError = null; shareAfterPassword = false },
                onSubmit = { pw ->
                    val share = shareAfterPassword
                    dialog = ""
                    pwError = null
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) { BackupManager.setPassword(context, pw) }
                        pw.fill('\u0000')
                        if (!saved) {
                            pwError = "Penyimpanan aman di HP ini tidak tersedia, password tidak tersimpan."
                            dialog = "setbackuppw"
                            return@launch
                        }
                        val r = BackupManager.runBackup(context, force = true, source = "manual")
                        val up = BackupManager.upgradeLegacyBackups(context)
                        backupRefresh++
                        val parts = mutableListOf("Password backup diatur.")
                        var problem = false
                        when (r.status) {
                            BackupManager.Status.SAVED ->
                                if (r.folderError != null) {
                                    problem = true
                                    parts += "Backup baru tersimpan di app, tetapi folder gagal: ${r.folderError}"
                                } else {
                                    parts += "Backup baru dengan password sudah dibuat."
                                }
                            BackupManager.Status.SKIPPED -> parts += r.message
                            BackupManager.Status.FAILED -> {
                                problem = true
                                parts += "Backup baru gagal: ${r.message}"
                            }
                        }
                        if (up.upgraded > 0) parts += "${up.upgraded} backup lama kini dikunci dengan password."
                        if (up.failed > 0) {
                            problem = true
                            parts += "${up.failed} file backup lama tidak bisa diamankan (dienkripsi kunci HP/instalasi lain, atau rusak)."
                        }
                        if (share) {
                            shareAfterPassword = false
                            if (problem) importResult = parts.joinToString(" ")
                            shareBackup()
                        } else {
                            importResult = parts.joinToString(" ")
                        }
                    }
                }
            )
            dialog == "enterbackuppw" -> BackupPasswordDialog(
                title = "Backup dilindungi password",
                detail = "Password backup di HP ini belum ada atau tidak cocok dengan file ini. " +
                    "Masukkan password backup yang dipakai saat file ini dibuat.",
                confirmField = false,
                errorText = pwError,
                actionLabel = "Pulihkan",
                onDismiss = { dialog = ""; pwError = null; pendingRestoreText = null },
                onSubmit = { pw ->
                    val text = pendingRestoreText
                    dialog = ""
                    pwError = null
                    if (text != null) restoreFromText(text, false, pw) else pw.fill('\u0000')
                }
            )
            dialog == "account" -> FormDialog(
                title = "Tambah rekening",
                fields = listOf("Nama rekening", "Saldo awal (kredit: jumlah terutang)", "Batas limit kredit (opsional)"),
                options = ACCOUNT_TYPES,
                optionLabel = "Tipe rekening",
                optionDisplay = { accountTypeLabel(it) },
                moneyFields = setOf(1, 2),
                requiredFields = setOf(0),
                onDismiss = { dialog = "" }
            ) { v ->
                val balance = v[1].filter { it.isDigit() }.toLongOrNull() ?: 0L
                val limit = v[2].filter { it.isDigit() }.toLongOrNull()
                vm.attempt { addAccount(v[0], v.getOrElse(3) { "Cash" }, balance, limit) }
            }

            dialog == "transaction" -> FormDialog(
                title = "Transaksi baru",
                fields = listOf("Nominal", "Catatan (opsional)"),
                options = listOf("expense", "income"),
                optionLabel = "",
                optionBeforeField = 0,
                optionDisplay = { if (it == "expense") "Pengeluaran" else "Pemasukan" },
                extraOptions = accounts.map { it.name },
                extraOptionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
                extraOptionLabel = "Rekening",
                requiredFields = setOf(0),
                includeTransactionDate = true,
                categoryOptionsFor = { type -> pickableCategories(categories, type) },
                onDismiss = { dialog = "" }
            ) { v ->
                val amount = v[0].filter { it.isDigit() }.toLongOrNull() ?: 0L
                val date = v.getOrNull(2)?.toLongOrNull() ?: System.currentTimeMillis()
                val type = v.getOrElse(3) { "expense" }
                val accName = v.getOrElse(4) { accounts.firstOrNull()?.name.orEmpty() }
                val acc = accounts.firstOrNull { it.name == accName }
                val note = v.getOrElse(1) { "" }.trim()
                val categoryId = v.getOrElse(5) { CategoryIds.LAINNYA }
                when {
                    accounts.isEmpty() -> "Tambahkan rekening terlebih dahulu"
                    acc == null -> "Pilih rekening"
                    amount <= 0 -> "Nominal harus lebih dari nol"
                    else -> vm.attempt { addTransaction(type, amount, categoryId, acc.id, date, note) }
                }
            }

            dialog.startsWith("edittransaction:") -> {
                val editId = dialog.substringAfter(":")
                val editLookup by produceState<EditLookup>(EditLookup.Loading, editId) {
                    value = EditLookup.Done(vm.transactionById(editId))
                }
                val tx = (editLookup as? EditLookup.Done)?.tx
                if (editLookup is EditLookup.Loading) {
                    Unit
                } else if (tx == null) {
                    dialog = ""
                } else {
                    val linked = tx.transferGroupId != null || tx.debtId != null ||
                        tx.investmentAssetId != null || tx.feeAssetId != null ||
                        tx.id in lockedTxIds
                    if (linked || (tx.type != "income" && tx.type != "expense")) {
                        MessageDialog(
                            title = "Transaksi tidak dapat diedit",
                            message = "Transaksi ini terkait fitur lain. Ubah melalui layar asalnya.",
                            onDismiss = { dialog = "" }
                        )
                    } else {
                        FormDialog(
                            title = "Edit transaksi",
                            fields = listOf("Nominal", "Catatan (opsional)"),
                            options = listOf(tx.type),
                            optionLabel = "",
                            optionBeforeField = 0,
                            optionDisplay = { if (it == "expense") "Pengeluaran" else "Pemasukan" },
                            extraOptions = accounts.map { it.name },
                            initialExtraIndex = accounts.indexOfFirst { it.id == tx.accountId }.coerceAtLeast(0),
                            extraOptionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
                            extraOptionLabel = "Rekening",
                            initialValues = listOf(tx.amount.toString(), tx.note),
                            includeTransactionDate = true,
                            initialTransactionDateMillis = tx.dateMillis,
                            requiredFields = setOf(0),
                            categoryOptionsFor = { type -> pickableCategories(categories, type) },
                            initialCategoryId = tx.categoryId,
                            onDismiss = { dialog = "" }
                        ) { v ->
                            val amount = v[0].filter { it.isDigit() }.toLongOrNull() ?: 0L
                            val date = v.getOrNull(2)?.toLongOrNull() ?: tx.dateMillis
                            val type = v.getOrElse(3) { tx.type }
                            val accountName = v.getOrElse(4) { accounts.firstOrNull { it.id == tx.accountId }?.name.orEmpty() }
                            val account = accounts.firstOrNull { it.name == accountName }
                            if (type != tx.type) {
                                "Jenis transaksi tidak dapat diubah saat edit"
                            } else if (account == null) {
                                "Pilih rekening"
                            } else {
                                val note = v[1].trim()
                                val categoryId = v.getOrElse(5) { tx.categoryId }
                                vm.attempt { updateTransaction(tx.id, amount, categoryId, note, date, account.id) }
                            }
                        }
                    }
                }
            }

            dialog.startsWith("deletetx:") -> {
                val txId = dialog.substringAfter(":")
                ConfirmDialog(
                    title = "Hapus transaksi? Saldo rekening akan disesuaikan kembali.",
                    confirm = { vm.attempt { deleteTransaction(txId) } },
                    cancel = { dialog = "" }
                )
            }

            dialog == "transfer" -> FormDialog(
                title = "Transfer saldo",
                fields = listOf("Nominal", "Catatan (opsional)"),
                options = accounts.map { it.name },
                optionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
                optionLabel = "Dari rekening",
                extraOptions = accounts.map { it.name },
                extraOptionSecondary = { n -> accounts.firstOrNull { it.name == n }?.let { rupiah(it.balance) } },
                extraOptionLabel = "Ke rekening",
                requiredFields = setOf(0),
                onDismiss = { dialog = "" }
            ) { v ->
                val amount = v[0].filter { it.isDigit() }.toLongOrNull() ?: 0L
                val from = accounts.firstOrNull { it.name == v.getOrElse(2) { "" } }
                val to = accounts.firstOrNull { it.name == v.getOrElse(3) { "" } }
                val note = v.getOrElse(1) { "" }
                when {
                    accounts.size < 2 -> "Butuh minimal dua rekening"
                    from == null || to == null -> "Pilih rekening asal dan tujuan"
                    from.id == to.id -> "Rekening asal dan tujuan harus berbeda"
                    amount <= 0 -> "Nominal harus lebih dari nol"
                    else -> vm.attempt { transfer(from.id, to.id, amount, note) }
                }
            }

            dialog == "cash" -> CashTransferDialog(
                accounts = accounts,
                isCash = { isCashAccount(it) },
                onDismiss = { dialog = "" }
            ) { isWithdraw, otherAccount, cashAccount, amount, note ->
                if (isWithdraw) {
                    val finalNote = note.ifBlank { "Tarik tunai" }
                    vm.attempt { transfer(otherAccount.id, cashAccount.id, amount, finalNote) }
                } else {
                    val finalNote = note.ifBlank { "Setor tunai" }
                    vm.attempt { transfer(cashAccount.id, otherAccount.id, amount, finalNote) }
                }
            }

            dialog == "bill" -> FormDialog(
                title = "Tambah tagihan",
                fields = listOf("Provider", "Nama item", "Total nominal"),
                options = listOf("1", "3", "6", "9", "12"),
                optionLabel = "Tenor (bulan)",
                optionDisplay = { "$it bulan" },
                fieldSuggestions = mapOf(
                    0 to bills.map { it.provider }.distinct().sorted()
                ),
                requiredFields = setOf(0, 1, 2),
                includeDueDate = true,
                dueDateLabel = "Mulai / jatuh tempo pertama",
                onDismiss = { dialog = "" }
            ) { v ->
                val total = v[2].filter { it.isDigit() }.toLongOrNull() ?: 0L
                val due = v.getOrElse(3) { "" }.toLongOrNull()
                val tenor = v.getOrElse(4) { "1" }.toIntOrNull() ?: 1
                if (due == null) "Pilih tanggal jatuh tempo"
                else vm.attempt { addBill(v[0], v[1], total, due, tenor) }
            }

            dialog.startsWith("paybill:") -> {
                val bill = bills.firstOrNull { it.id == dialog.substringAfter(":") }
                AccountPickerDialog("Bayar tagihan", accounts, { dialog = "" }) { acc ->
                    if (bill == null) "Tagihan tidak ditemukan" else vm.attempt { payBill(bill.id, acc.id) }
                }
            }

            dialog.startsWith("paymany:") -> {
                val ids = dialog.substringAfter(":").split(",").filter { it.isNotBlank() }
                AccountPickerDialog("Bayar tagihan bulan ini", accounts, { dialog = "" }) { acc ->
                    val due = bills.filter { it.id in ids }
                    vm.attempt { payBills(due, acc.id) }
                }
            }

            dialog.startsWith("deletebill:") -> ConfirmDialog(
                title = "Hapus tagihan ini?",
                confirm = {
                    val id = dialog.substringAfter(":")
                    val b = bills.firstOrNull { it.id == id }
                    if (b == null) null else vm.attempt { deleteBill(b.id) }
                },
                cancel = { dialog = "" }
            )

            dialog.startsWith("unpaybill:") -> ConfirmDialog(
                title = "Batalkan pembayaran?",
                confirm = {
                    val id = dialog.substringAfter(":")
                    val b = bills.firstOrNull { it.id == id }
                    if (b == null) null else vm.attempt { unpayBill(b.id) }
                },
                cancel = { dialog = "" }
            )

            dialog == "investment" -> FormDialog(
                title = "Platform investasi",
                fields = listOf("Nama platform (mis. Pluang, Bybit)", "Target (opsional)"),
                options = emptyList(),
                requiredFields = setOf(0),
                onDismiss = { dialog = "" }
            ) { v ->
                val target = v[1].filter { it.isDigit() }.toLongOrNull()
                vm.attempt { addInvestment(v[0], target) }
            }

            dialog == "goal" -> FormDialog(
                title = "Goal tabungan baru",
                fields = listOf("Nama goal (mis. Liburan Bali)", "Target"),
                options = GOAL_CATEGORIES,
                optionLabel = "Kategori",
                optionsAsChips = true,
                includeDueDate = true,
                dueDateOptional = true,
                dueDateLabel = "Tenggat (opsional)",
                requiredFields = setOf(0, 1),
                onDismiss = { dialog = "" }
            ) { v ->
                val target = v[1].filter { it.isDigit() }.toLongOrNull() ?: 0L
                val due = v.getOrNull(2)?.toLongOrNull()
                val category = v.getOrElse(3) { "Lainnya" }
                vm.attempt { addGoal(v[0], target, due, category) }
            }

            dialog.startsWith("editgoal:") -> {
                val goal = investments.firstOrNull { it.id == dialog.substringAfter(":") && it.isGoal }
                if (goal == null) {
                    dialog = ""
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
                        onDismiss = { dialog = "" }
                    ) { v ->
                        val target = v[1].filter { it.isDigit() }.toLongOrNull() ?: 0L
                        val due = v.getOrNull(2)?.toLongOrNull()
                        val category = v.getOrElse(3) { goal.category }
                        vm.attempt { updateGoal(goal.id, v[0], target, due, category) }
                    }
                }
            }

            dialog.startsWith("editinvest:") -> {
                val asset = investments.firstOrNull { it.id == dialog.substringAfter(":") }
                if (asset == null) {
                    dialog = ""
                } else {
                    FormDialog(
                        title = "Edit platform",
                        fields = listOf("Nama platform", "Target (opsional)"),
                        options = emptyList(),
                        initialValues = listOf(
                            asset.name,
                            asset.target?.toString().orEmpty()
                        ),
                        requiredFields = setOf(0),
                        onDismiss = { dialog = "" }
                    ) { v ->
                        val target = v[1].filter { it.isDigit() }.toLongOrNull()
                        vm.attempt { updateInvestment(asset.id, v[0], target) }
                    }
                }
            }

            dialog.startsWith("schedule:") -> {
                val asset = investments.firstOrNull { it.id == dialog.substringAfter(":") }
                WeeklyScheduleDialog(
                    title = if (asset?.isGoal == true) "Jadwal nabung mingguan" else "Jadwal setor mingguan",
                    accounts = accounts,
                    onDismiss = { dialog = "" }
                ) { acc, amount, day ->
                    when {
                        asset == null -> "Aset tidak ditemukan"
                        amount <= 0 -> "Nominal harus lebih dari nol"
                        else -> vm.attempt { addSchedule(asset.id, acc.id, amount, day) }
                    }
                }
            }

            dialog.startsWith("withdraw:") -> {
                val asset = investments.firstOrNull { it.id == dialog.substringAfter(":") }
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
                    onDismiss = { dialog = "" }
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

            dialog.startsWith("contribute:") -> {
                val asset = investments.firstOrNull { it.id == dialog.substringAfter(":") }
                val isGoal = asset?.isGoal == true
                InvestmentTransferDialog(
                    title = if (isGoal) "Nabung ke ${asset?.name.orEmpty()}" else "Setor investasi",
                    accountLabel = "Dari rekening",
                    accounts = accounts,
                    showFee = !isGoal,
                    onDismiss = { dialog = "" }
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

            dialog.startsWith("addholding:") -> {
                val platform = investments.firstOrNull { it.id == dialog.substringAfter(":") }
                FormDialog(
                    title = "Tambah aset" + (platform?.let { " di ${it.name}" } ?: ""),
                    fields = listOf("Nama aset (mis. BTC, VOO, AAPL)", "Modal"),
                    moneyFields = setOf(1),
                    manualMoneyFields = setOf(1),
                    options = HOLDING_TYPES,
                    optionLabel = "",
                    optionBeforeField = 0,
                    requiredFields = setOf(0, 1),
                    onDismiss = { dialog = "" }
                ) { v ->
                    val cost = v[1].filter { it.isDigit() }.toLongOrNull() ?: 0L
                    if (platform == null) "Platform tidak ditemukan"
                    else vm.attempt { addHolding(platform.id, v[0], v[2], cost) }
                }
            }

            dialog.startsWith("delholding:") -> {
                val holding = holdings.firstOrNull { it.id == dialog.substringAfter(":") }
                ConfirmDialog(
                    title = if (holding == null) "Hapus aset?"
                    else "Hapus aset \"${holding.name}\"? Modal ${rupiah(holding.cost)} kembali menjadi saldo tersedia di platform.",
                    confirm = {
                        if (holding == null) null else vm.attempt { deleteHolding(holding.id) }
                    },
                    cancel = { dialog = "" }
                )
            }

            dialog.startsWith("deleteinvest:") -> ConfirmDialog(
                title = if (investments.firstOrNull { it.id == dialog.substringAfter(":") }?.isGoal == true)
                    "Hapus goal ini dan kembalikan semua tabungan ke rekening asal?"
                else "Hapus aset dan refund semua kontribusi beserta biaya admin ke rekening yang dipilih?",
                confirm = {
                    val id = dialog.substringAfter(":")
                    vm.attempt { deleteInvestment(id) }
                },
                cancel = { dialog = "" }
            )

            dialog.startsWith("renameaccount:") -> {
                val acc = accounts.firstOrNull { it.id == dialog.substringAfter(":") }
                if (acc == null) dialog = ""
                else FormDialog(
                    title = "Ubah nama rekening",
                    fields = listOf("Nama rekening"),
                    options = emptyList(),
                    initialValues = listOf(acc.name),
                    requiredFields = setOf(0),
                    onDismiss = { dialog = "" }
                ) { v ->
                    vm.attempt { renameAccount(acc.id, v[0]) }
                }
            }

            dialog.startsWith("deleteaccount:") -> {
                val acc = accounts.firstOrNull { it.id == dialog.substringAfter(":") }
                ConfirmDialog(
                    title = if (acc == null) "Hapus rekening?"
                    else "Hapus rekening \"${acc.name}\"? Saldo harus Rp0. Riwayat transaksi rekening ini ikut dihapus.",
                    confirm = {
                        if (acc == null) null else vm.attempt { deleteAccount(acc.id) }
                    },
                    cancel = { dialog = "" }
                )
            }

            dialog == "salary" -> FormDialog(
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
                onDismiss = { dialog = "" }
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

            dialog.startsWith("editsalary:") -> {
                val s = salaries.firstOrNull { it.id == dialog.substringAfter(":") }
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
                    onDismiss = { dialog = "" }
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

            dialog.startsWith("deletetxmany:") -> {
                val ids = dialog.substringAfter(":").split(",").filter { it.isNotBlank() }
                ConfirmDialog(
                    title = "Hapus ${ids.size} transaksi? Saldo rekening akan dikembalikan.",
                    confirm = { vm.attempt { deleteTransactions(ids) } },
                    cancel = { dialog = "" }
                )
            }

            dialog.startsWith("deletesalary:") -> ConfirmDialog(
                title = "Hapus jadwal gaji ini?",
                confirm = {
                    val id = dialog.substringAfter(":")
                    vm.attempt { deleteSalary(id) }
                },
                cancel = { dialog = "" }
            )

            dialog.startsWith("paydebt:") -> {
                val debtId = dialog.substringAfter(":")
                val debt = debts.firstOrNull { it.id == debtId }
                if (debt == null) {
                    dialog = ""
                } else {
                    val isPiutang = debt.type == "piutang"
                    DebtPaymentDialog(
                        title = if (isPiutang) "Terima pembayaran dari ${debt.person}" else "Bayar utang ke ${debt.person}",
                        actionLabel = if (isPiutang) "diterima" else "dibayar",
                        total = debt.amount,
                        paid = debt.paidAmount,
                        accounts = accounts,
                        onDismiss = { dialog = "" }
                    ) { acc, amount ->
                        vm.attempt { payDebt(debt.id, acc.id, amount) }
                    }
                }
            }

            dialog.startsWith("editdebt:") -> {
                val debt = debts.firstOrNull { it.id == dialog.substringAfter(":") }
                if (debt == null) {
                    dialog = ""
                } else {
                    FormDialog(
                        title = if (debt.type == "piutang") "Ubah piutang" else "Ubah utang",
                        fields = listOf("Nama orang", "Deskripsi", "Total (Rp)"),
                        options = emptyList(),
                        moneyFields = setOf(2),
                        includeDueDate = true,
                        dueDateOptional = true,
                        dueDateLabel = "Jatuh tempo (opsional)",
                        initialDueDateMillis = debt.dueDateMillis,
                        initialValues = listOf(debt.person, debt.description, debt.amount.toString()),
                        requiredFields = setOf(0, 2),
                        onDismiss = { dialog = "" }
                    ) { v ->
                        val amount = v[2].filter { it.isDigit() }.toLongOrNull() ?: 0L
                        val dueDate = v.getOrNull(3)?.toLongOrNull()
                        vm.attempt { updateDebt(debt.id, v[0], v[1], amount, dueDate) }
                    }
                }
            }

            dialog.startsWith("deletedebt:") -> {
                val debt = debts.firstOrNull { it.id == dialog.substringAfter(":") }
                if (debt == null) {
                    dialog = ""
                } else {
                    val kind = if (debt.type == "piutang") "piutang" else "utang"
                    val extra = if (debt.paidAmount > 0L) " Pembayaran yang sudah tercatat ikut dihapus dan saldo rekening dikembalikan." else ""
                    ConfirmDialog(
                        title = "Hapus $kind ${debt.person}?$extra",
                        confirm = { vm.attempt { deleteDebt(debt.id) } },
                        cancel = { dialog = "" }
                    )
                }
            }

            dialog == "debt" -> FormDialog(
                title = when (debtFilter) {
                    "Piutang" -> "Tambah piutang"
                    "Utang" -> "Tambah utang"
                    else -> "Tambah piutang / utang"
                },
                optionDisplay = { if (it == "piutang") "Piutang" else "Utang" },
                fields = listOf("Nama orang", "Deskripsi", "Nominal"),
                options = if (debtFilter == "Piutang" || debtFilter == "Utang") emptyList()
                else listOf("piutang", "utang"),
                optionLabel = "",
                optionBeforeField = 0,
                initialOptionIndex = when (debtFilter) { "Utang" -> 1; else -> 0 },
                includeDueDate = true,
                dueDateOptional = true,
                dueDateLabel = "Jatuh tempo (opsional)",
                requiredFields = setOf(0, 2),
                onDismiss = { dialog = "" }
            ) { v ->
                val amount = v[2].filter { it.isDigit() }.toLongOrNull() ?: 0L
                val type = when (debtFilter) {
                    "Piutang" -> "piutang"
                    "Utang" -> "utang"
                    else -> v.getOrElse(4) { "piutang" }
                }
                val dueDate = v.getOrNull(3)?.toLongOrNull()
                vm.attempt { addDebt(type, v[0], v[1], amount, dueDate) }
            }
        }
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
