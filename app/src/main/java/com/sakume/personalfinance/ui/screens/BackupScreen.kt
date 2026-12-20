package com.sakume.personalfinance.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakume.personalfinance.data.BackupManager
import com.sakume.personalfinance.data.BackupManager.BackupEntry
import com.sakume.personalfinance.data.BackupWorker
import com.sakume.personalfinance.ui.AppPrefs
import com.sakume.personalfinance.ui.components.RestoreBackupDialog
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Paper
import com.sakume.personalfinance.ui.theme.Red
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.sakume.personalfinance.ui.components.LocalBottomBarInset
import androidx.compose.foundation.layout.PaddingValues
import com.sakume.personalfinance.ui.theme.SakuSp
import androidx.compose.foundation.layout.heightIn
import com.sakume.personalfinance.ui.components.Chip
import com.sakume.personalfinance.ui.components.inkSwitchColors

@Composable
fun BackupScreen(
    refreshKey: Int,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onBackupNow: () -> Unit,
    onPickFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onRestore: (BackupEntry) -> Unit,
    onDeleteEntry: (BackupEntry) -> Unit,
    onSetPassword: () -> Unit = {},
    onPrefsChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    var autoEnabled by remember(refreshKey) { mutableStateOf(AppPrefs.autoBackupEnabled(context)) }
    var keep by remember(refreshKey) { mutableStateOf(AppPrefs.autoBackupKeep(context)) }
    var mode by remember(refreshKey) { mutableStateOf(AppPrefs.autoBackupMode(context)) }
    val lastMillis = remember(refreshKey) { AppPrefs.autoBackupLastMillis(context) }
    val folderLabel = remember(refreshKey) { BackupManager.folderLabel(context) }
    val folderWritable = remember(refreshKey) { BackupManager.folderWritable(context) }
    val hasPassword = remember(refreshKey) { BackupManager.hasPassword(context) }

    var entries by remember { mutableStateOf<List<BackupEntry>?>(null) }
    LaunchedEffect(refreshKey) { entries = BackupManager.list(context) }

    var pending by remember { mutableStateOf<BackupEntry?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = LocalBottomBarInset.current),
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Ink)
                }
                Text("Backup & Restore", fontSize = SakuSp.HeadlineLarge, fontWeight = FontWeight.Bold, color = Ink)
            }
        }

        item {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, null, modifier = Modifier.size(18.dp), tint = if (hasPassword) Ink else Red)
                    Spacer(Modifier.width(8.dp))
                    Text("Password backup", fontWeight = FontWeight.Bold, color = Ink, fontSize = SakuSp.BodyLarge)
                }
                if (!hasPassword) {
                    Text(
                        "Backup masih terkunci ke HP ini saja. Kalau SakuMe di-uninstall, datanya dihapus, atau kamu " +
                            "ganti HP, file backup tidak bisa dibuka lagi, termasuk yang ada di folder cadangan.",
                        color = Red, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Atur password agar backup bisa dipulihkan di HP mana pun dan setelah install ulang. " +
                            "Backup otomatis tetap berjalan tanpa diminta password.",
                        color = Muted, fontSize = SakuSp.Caption
                    )
                    Button(
                        onClick = onSetPassword,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink)
                    ) {
                        Text("Atur password backup")
                    }
                } else {
                    Text("Aktif", color = Ink, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Backup otomatis, ekspor, dan bagikan memakai password ini, jadi bisa dipulihkan di HP lain " +
                            "atau setelah install ulang. Backup yang dibuat sebelum password diganti tetap memakai " +
                            "password lamanya.",
                        color = Muted, fontSize = SakuSp.Caption
                    )
                    Text(
                        "Ingat password ini. Password tidak bisa dipulihkan; kalau lupa, backup berpassword tidak bisa dibuka.",
                        color = Red, fontSize = SakuSp.Caption, fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = onSetPassword,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ganti password", color = Ink)
                    }
                }
            }
        }

        item {
            Card {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Backup otomatis", fontWeight = FontWeight.Bold, color = Ink, fontSize = SakuSp.BodyLarge)
                        Text(
                            if (mode == AppPrefs.BACKUP_MODE_DAILY)
                                "Dibuat otomatis satu kali per hari, pada saat pertama kamu menutup app atau tiap 12 jam, " +
                                    "hanya jika ada perubahan. Berisi semua data dan pengaturan."
                            else
                                "Tersimpan sendiri setiap kamu menutup app (hanya jika ada perubahan) dan tiap 12 jam. " +
                                    "Berisi semua data dan pengaturan.",
                            color = Muted, fontSize = SakuSp.Caption
                        )
                    }
                    Switch(
                        checked = autoEnabled,
                        onCheckedChange = { on ->
                            autoEnabled = on
                            AppPrefs.setAutoBackupEnabled(context, on)
                            if (on) BackupWorker.enqueuePeriodic(context) else BackupWorker.cancel(context)
                            onPrefsChanged()
                        },
                        colors = inkSwitchColors()
                    )
                }
                Text(
                    if (lastMillis > 0) "Terakhir disimpan: ${dateTime(lastMillis)}" else "Belum ada backup otomatis.",
                    color = Muted, fontSize = SakuSp.Caption
                )
                Text("Frekuensi", color = Ink, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Chip("Sekali sehari", mode == AppPrefs.BACKUP_MODE_DAILY) {
                            mode = AppPrefs.BACKUP_MODE_DAILY
                            AppPrefs.setAutoBackupMode(context, AppPrefs.BACKUP_MODE_DAILY)
                            onPrefsChanged()
                        }
                    }
                    item {
                        Chip("Setiap ada perubahan", mode == AppPrefs.BACKUP_MODE_ON_CHANGE) {
                            mode = AppPrefs.BACKUP_MODE_ON_CHANGE
                            AppPrefs.setAutoBackupMode(context, AppPrefs.BACKUP_MODE_ON_CHANGE)
                            onPrefsChanged()
                        }
                    }
                }
                Text("Simpan riwayat harian", color = Ink, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AppPrefs.BACKUP_KEEP_OPTIONS.size) { i ->
                        val n = AppPrefs.BACKUP_KEEP_OPTIONS[i]
                        Chip("$n hari", keep == n) {
                            keep = n
                            AppPrefs.setAutoBackupKeep(context, n)
                        }
                    }
                }
                Button(
                    onClick = onBackupNow,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink)
                ) {
                    Icon(Icons.Filled.Backup, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Backup sekarang")
                }
                Text(
                    "Disimpan sebagai file terpisah dan tidak menimpa backup harian. " +
                        "Hanya 10 backup manual terakhir yang disimpan. Sebelum menghapus aset, rekening, " +
                        "atau beberapa transaksi sekaligus, salinan pengaman dibuat otomatis (5 terakhir disimpan).",
                    color = Muted, fontSize = SakuSp.Caption
                )
            }
        }

        item {
            Card {
                Text("Folder cadangan (disarankan)", fontWeight = FontWeight.Bold, color = Ink, fontSize = SakuSp.BodyLarge)
                Text(
                    "Backup di penyimpanan app ikut hilang kalau SakuMe di-uninstall atau datanya dihapus. " +
                        "Pilih sebuah folder (mis. Download/SakuMe, atau folder yang disinkronkan ke cloud) " +
                        "agar salinannya aman di luar app. Setelah install ulang, pilih folder yang sama " +
                        "dan daftar backup akan muncul lagi.",
                    color = Muted, fontSize = SakuSp.Caption
                )
                when {
                    folderLabel == null && folderWritable == null ->
                        Text("Belum ada folder dipilih.", color = Red, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold)
                    folderWritable == false ->
                        Text(
                            "Folder \"${folderLabel ?: "?"}\" tidak bisa diakses. Pilih ulang folder.",
                            color = Red, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold
                        )
                    else ->
                        Text("Folder: ${folderLabel ?: "dipilih"}", color = Ink, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onPickFolder,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Folder, null, modifier = Modifier.size(18.dp), tint = Ink)
                        Spacer(Modifier.width(6.dp))
                        Text(if (folderLabel == null && folderWritable == null) "Pilih folder" else "Ganti folder", color = Ink)
                    }
                    if (folderWritable != null) {
                        TextButton(onClick = onClearFolder) { Text("Lepas folder", color = Muted) }
                    }
                }
            }
        }

        item {
            Column {
                Text("Daftar backup", fontWeight = FontWeight.Bold, color = Ink, fontSize = SakuSp.Title)
                Text("Ketuk salah satu untuk memulihkan data ke kondisi tanggal itu.", color = Muted, fontSize = SakuSp.Caption)
            }
        }

        val list = entries
        when {
            list == null -> item { Text("Memuat…", color = Muted, fontSize = SakuSp.Label) }
            list.isEmpty() -> item {
                Card { Text("Belum ada backup. Ketuk \"Backup sekarang\" atau tunggu backup otomatis berikutnya.", color = Muted, fontSize = SakuSp.Label) }
            }
            else -> items(list, key = { (if (it.inFolder) "f:" else "i:") + it.name }) { e ->
                BackupRow(e) { pending = e }
            }
        }

        item {
            Card {
                Text("Ekspor / impor manual", fontWeight = FontWeight.Bold, color = Ink, fontSize = SakuSp.BodyLarge)
                Text(
                    "Bagikan file backup ke tempat lain, atau pulihkan dari file JSON (termasuk backup lama). " +
                        if (hasPassword)
                            "File dienkripsi dengan password backup: kamu butuh password itu untuk membukanya di HP lain. " +
                                "Jangan bagikan password-nya."
                        else
                            "Sebelum mengekspor, kamu akan diminta mengatur password backup lebih dulu supaya file " +
                                "bisa dibuka di HP lain.",
                    color = Muted, fontSize = SakuSp.Caption
                )
                Button(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink)
                ) {
                    Icon(Icons.Filled.FileUpload, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ekspor / Bagikan")
                }
                OutlinedButton(
                    onClick = onImport,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.FileDownload, null, modifier = Modifier.size(20.dp), tint = Ink)
                    Spacer(Modifier.width(8.dp))
                    Text("Pilih file & impor", color = Ink)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pending?.let { e ->
        val hasCounts = e.hasCounts()
        RestoreBackupDialog(
            title = when {
                e.valid -> "Pulihkan backup ${dateLong(e.createdAtMillis)}?"
                e.foreignKey -> "Backup terkunci ke HP lain"
                else -> "File backup rusak"
            },
            detail = when {
                e.valid ->
                    "Data sekarang akan DIGANTI dengan isi backup ini" +
                        (if (hasCounts) " (${e.accountCount} rekening, ${e.transactionCount} transaksi)" else "") + ". " +
                        "Kalau sudah ada data, kondisi sekarang disimpan dulu otomatis sebagai \"Sebelum impor\", " +
                        "jadi masih bisa dibatalkan." +
                        (if (e.passwordProtected)
                            "\n\nBackup ini berpassword. SakuMe mencoba password backup yang tersimpan di HP ini; " +
                                "kalau tidak cocok, kamu akan diminta memasukkan passwordnya."
                        else "")
                e.foreignKey ->
                    "File ini dienkripsi dengan kunci HP atau instalasi SakuMe lain (backup lama tanpa password), " +
                        "jadi tidak bisa dibuka di sini. Bisa juga file-nya rusak.\n\n" +
                        "Kalau backup ini dibuat di HP lama, buka SakuMe di sana, atur password backup, lalu buat " +
                        "backup baru. Backup berpassword tidak punya batasan ini. Kamu juga bisa menghapus file ini."
                else -> "File ini tidak bisa dibaca sebagai backup SakuMe. Kamu bisa menghapusnya."
            },
            canRestore = e.valid,
            onRestore = { pending = null; onRestore(e) },
            onDelete = { pending = null; onDeleteEntry(e) },
            onDismiss = { pending = null }
        )
    }
}

private fun BackupEntry.hasCounts(): Boolean =
    valid && !(passwordProtected && accountCount == 0 && transactionCount == 0)

@Composable
private fun BackupRow(e: BackupEntry, onClick: () -> Unit) {
    val tags = buildList {
        when {
            !e.valid && e.foreignKey -> add("Kunci HP lain" to true)
            !e.valid -> add("Rusak" to true)
        }
        if (e.kind == BackupManager.Kind.PRE_IMPORT) add("Sebelum impor" to false)
        if (e.kind == BackupManager.Kind.MANUAL) add("Manual" to false)
        if (e.kind == BackupManager.Kind.SAFETY) add("Sebelum hapus" to false)
        if (e.valid && e.passwordProtected) add("Berpassword" to false)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBg,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dateLong(e.createdAtMillis), fontWeight = FontWeight.SemiBold, color = if (e.valid) Ink else Muted, fontSize = SakuSp.Body)
                Text(
                    buildString {
                        append(timeOnly(e.createdAtMillis))
                        if (e.hasCounts()) append(" · ${e.accountCount} rekening · ${e.transactionCount} transaksi")
                        append(" · ${sizeLabel(e.sizeBytes)}")
                        if (e.inFolder) append(" · di folder")
                    },
                    color = Muted, fontSize = SakuSp.Caption
                )
            }
            if (tags.isNotEmpty()) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    tags.forEach { (label, warn) ->
                        Text(
                            label,
                            color = if (warn) Red else Ink,
                            fontSize = SakuSp.Caption,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF0F0F3))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = CardBg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

private val idLocale = Locale("id", "ID")
private fun dateLong(ms: Long): String = SimpleDateFormat("EEEE, dd MMM yyyy", idLocale).format(Date(ms))
private fun timeOnly(ms: Long): String = SimpleDateFormat("HH.mm", idLocale).format(Date(ms))
private fun dateTime(ms: Long): String = SimpleDateFormat("EEE, dd MMM yyyy · HH.mm", idLocale).format(Date(ms))
private fun sizeLabel(bytes: Long): String = if (bytes < 1024) "$bytes B" else "${bytes / 1024} KB"
