package com.sakume.personalfinance.ui.dialogs

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.sakume.personalfinance.data.BackupCodec
import com.sakume.personalfinance.data.BackupManager
import com.sakume.personalfinance.data.BackupManager.BackupEntry
import com.sakume.personalfinance.ui.AppPrefs
import com.sakume.personalfinance.ui.FinanceViewModel
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
class BackupFlow internal constructor(
    private val vm: FinanceViewModel,
    private val context: Context,
    private val scope: CoroutineScope,
    importResultState: MutableState<String>,
    pwErrorState: MutableState<String?>,
    shareAfterPasswordState: MutableState<Boolean>,
    private val currentDialog: State<() -> DialogState>,
    private val showDialog: State<(DialogState) -> Unit>
) {
    var importResult: String by importResultState
    var pwError: String? by pwErrorState
    var shareAfterPassword: Boolean by shareAfterPasswordState
    var pendingRestoreText: String? by mutableStateOf<String?>(null)
    var refreshKey: Int by mutableIntStateOf(0)

    internal var openDocument: () -> Unit = {}
    internal var openTree: () -> Unit = {}

    private fun dialog(): DialogState = currentDialog.value()
    private fun show(state: DialogState) = showDialog.value(state)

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

    fun restoreFromText(text: String, legacy: Boolean, password: CharArray? = null) {
        vm.importJson(
            json = text,
            password = password,
            onDone = { note ->
                pendingRestoreText = null
                pwError = null
                if (dialog() == DialogState.EnterBackupPassword) show(DialogState.None)
                refreshKey++
                importResult = ((if (legacy) "Data lama berhasil diimpor. " else "Backup berhasil dipulihkan. ") + note).trim()
            },
            error = { err ->
                pendingRestoreText = null
                pwError = null
                if (dialog() == DialogState.EnterBackupPassword) show(DialogState.None)
                importResult = "Gagal mengimpor: $err"
            },
            onNeedPassword = { wrong ->
                pendingRestoreText = text
                pwError = if (wrong) "Password salah (atau file backup rusak). Coba lagi." else null
                show(DialogState.EnterBackupPassword)
            }
        )
    }

    internal fun onImportPicked(uri: android.net.Uri?) {
        if (uri != null) scope.launch {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                restoreFromText(text, BackupCodec.isLegacySakuMe(text))
            } catch (e: Exception) {
                importResult = "Gagal membaca file: ${e.message}"
            }
        }
    }

    internal fun onFolderPicked(uri: android.net.Uri?) {
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                AppPrefs.setAutoBackupFolder(context, uri.toString())
                scope.launch {
                    val r = BackupManager.runBackup(context, force = true, source = "manual")
                    refreshKey++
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

    fun requestExport() {
        if (BackupManager.hasPassword(context)) {
            shareBackup()
        } else {
            shareAfterPassword = true
            pwError = null
            show(DialogState.SetBackupPassword)
        }
    }

    fun requestSetPassword() {
        shareAfterPassword = false
        pwError = null
        show(DialogState.SetBackupPassword)
    }

    fun launchImport() = openDocument()

    fun launchFolderPicker() = openTree()

    fun backupNow() {
        vm.backupNow { r ->
            refreshKey++
            importResult = when (r.status) {
                BackupManager.Status.SAVED ->
                    if (r.folderError != null) "Backup tersimpan di app, tetapi folder gagal: ${r.folderError}"
                    else "Backup berhasil disimpan."
                BackupManager.Status.SKIPPED -> r.message
                BackupManager.Status.FAILED -> "Backup gagal: ${r.message}"
            }
        }
    }

    fun clearFolder() {
        AppPrefs.setAutoBackupFolder(context, null)
        refreshKey++
    }

    fun restoreEntry(entry: BackupEntry) {
        scope.launch {
            try {
                val text = BackupManager.readText(context, entry)
                restoreFromText(text, BackupCodec.isLegacySakuMe(text))
            } catch (e: Exception) {
                importResult = "Gagal membaca backup: ${e.message}"
            }
        }
    }

    fun deleteEntry(entry: BackupEntry) {
        scope.launch {
            try {
                BackupManager.delete(context, entry)
            } catch (e: Exception) {
                importResult = "Gagal menghapus: ${e.message}"
            }
            refreshKey++
        }
    }

    fun dismissSetPassword() {
        show(DialogState.None)
        pwError = null
        shareAfterPassword = false
    }

    fun submitSetPassword(pw: CharArray) {
        val share = shareAfterPassword
        show(DialogState.None)
        pwError = null
        scope.launch {
            val saved = withContext(Dispatchers.IO) { BackupManager.setPassword(context, pw) }
            pw.fill('\u0000')
            if (!saved) {
                pwError = "Penyimpanan aman di HP ini tidak tersedia, password tidak tersimpan."
                show(DialogState.SetBackupPassword)
                return@launch
            }
            val r = BackupManager.runBackup(context, force = true, source = "manual")
            val up = BackupManager.upgradeLegacyBackups(context)
            refreshKey++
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

    fun dismissEnterPassword() {
        show(DialogState.None)
        pwError = null
        pendingRestoreText = null
    }

    fun submitEnterPassword(pw: CharArray) {
        val text = pendingRestoreText
        show(DialogState.None)
        pwError = null
        if (text != null) restoreFromText(text, false, pw) else pw.fill('\u0000')
    }
}

@Composable
fun rememberBackupFlow(
    vm: FinanceViewModel,
    currentDialog: () -> DialogState,
    showDialog: (DialogState) -> Unit
): BackupFlow {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importResult = rememberSaveable { mutableStateOf("") }
    val pwError = rememberSaveable { mutableStateOf<String?>(null) }
    val shareAfterPassword = rememberSaveable { mutableStateOf(false) }
    val currentDialogState = rememberUpdatedState(currentDialog)
    val showDialogState = rememberUpdatedState(showDialog)
    val flow = remember(vm, context, scope) {
        BackupFlow(vm, context, scope, importResult, pwError, shareAfterPassword, currentDialogState, showDialogState)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        flow.onImportPicked(uri)
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        flow.onFolderPicked(uri)
    }
    flow.openDocument = { importLauncher.launch(arrayOf("application/json", "text/plain", "text/*", "*/*")) }
    flow.openTree = { folderLauncher.launch(null) }
    return flow
}
