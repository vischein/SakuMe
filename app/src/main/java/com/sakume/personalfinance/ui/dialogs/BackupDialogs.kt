package com.sakume.personalfinance.ui.dialogs

import androidx.compose.runtime.Composable
import com.sakume.personalfinance.ui.components.BackupPasswordDialog

@Composable
fun SetBackupPasswordDialog(flow: BackupFlow) {
    BackupPasswordDialog(
        title = "Atur password backup",
        detail = if (flow.shareAfterPassword)
            "Untuk membagikan backup, atur dulu password backup. File ekspor hanya bisa dibuka dengan " +
                "password ini, di HP mana pun."
        else
            "Password ini dipakai untuk semua backup berikutnya (otomatis maupun ekspor), supaya bisa " +
                "dipulihkan di HP lain atau setelah install ulang. Backup yang dibuat sebelum password " +
                "diganti tetap memakai password lamanya.",
        confirmField = true,
        errorText = flow.pwError,
        actionLabel = "Simpan",
        onDismiss = { flow.dismissSetPassword() },
        onSubmit = { pw -> flow.submitSetPassword(pw) }
    )
}

@Composable
fun EnterBackupPasswordDialog(flow: BackupFlow) {
    BackupPasswordDialog(
        title = "Backup dilindungi password",
        detail = "Password backup di HP ini belum ada atau tidak cocok dengan file ini. " +
            "Masukkan password backup yang dipakai saat file ini dibuat.",
        confirmField = false,
        errorText = flow.pwError,
        actionLabel = "Pulihkan",
        onDismiss = { flow.dismissEnterPassword() },
        onSubmit = { pw -> flow.submitEnterPassword(pw) }
    )
}
