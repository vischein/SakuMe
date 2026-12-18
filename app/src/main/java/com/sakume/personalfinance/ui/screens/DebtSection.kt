package com.sakume.personalfinance.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakume.personalfinance.data.DebtEntity
import com.sakume.personalfinance.ui.components.SectionLabel
import com.sakume.personalfinance.ui.components.touchTarget
import com.sakume.personalfinance.ui.daysUntilDue
import com.sakume.personalfinance.ui.dueInLabel
import com.sakume.personalfinance.ui.formatDate
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.shareDebtReminder
import com.sakume.personalfinance.ui.theme.CancelBg
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Gold
import com.sakume.personalfinance.ui.theme.GoldSoft
import com.sakume.personalfinance.ui.theme.Green
import com.sakume.personalfinance.ui.theme.GreenDeep
import com.sakume.personalfinance.ui.theme.GreenSoft
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Paper
import com.sakume.personalfinance.ui.theme.Red
import com.sakume.personalfinance.ui.theme.RedOnDark
import com.sakume.personalfinance.ui.theme.RedSoft
import com.sakume.personalfinance.ui.theme.SakuSp

private val debtFilters = listOf("Semua", "Piutang", "Utang")

private val CardShape = RoundedCornerShape(24.dp)
private val HairlineBorder = BorderStroke(1.dp, CancelBg)
private val AmberText = Color(0xFF9A5B00)

private fun personKey(name: String): String = name.trim().lowercase()

private class PersonGroup(val key: String, val entries: List<DebtEntity>) {
    val name: String get() = entries.first().person.trim().ifBlank { "Tanpa nama" }
    val unpaid: List<DebtEntity> get() = entries.filter { !it.isPaid }
    val net: Long
        get() = unpaid.filter { it.type == "piutang" }.sumOf { it.remaining } -
            unpaid.filter { it.type == "utang" }.sumOf { it.remaining }
    val outstanding: Long get() = unpaid.sumOf { it.remaining }
    val settled: Boolean get() = unpaid.isEmpty()
}

private fun daysLeftOf(d: DebtEntity): Int? {
    val due = d.dueDateMillis
    return if (due != null && !d.isPaid) daysUntilDue(due) else null
}

private fun isLate(d: DebtEntity): Boolean = (daysLeftOf(d) ?: 0) < 0

private fun dueTail(d: DebtEntity): String? {
    val due = d.dueDateMillis
    return when {
        d.isPaid -> d.paidAtMillis?.let { "Lunas ${formatDate(it)}" } ?: "Lunas"
        due != null -> dueInLabel(due)
        else -> null
    }
}

private fun statusLine(d: DebtEntity, lead: String? = null, trail: String? = null): AnnotatedString {
    val late = isLate(d)
    val tail = dueTail(d)
    return buildAnnotatedString {
        if (!lead.isNullOrBlank()) append("$lead · ")
        if (d.isPaid) {
            append(tail ?: "Lunas")
        } else {
            withStyle(SpanStyle(color = if (late) Red else AmberText, fontWeight = FontWeight.SemiBold)) {
                append(tail ?: "Belum lunas")
            }
            if (!trail.isNullOrBlank()) append(" · $trail")
        }
    }
}

private fun typeLabel(d: DebtEntity): String = if (d.type == "piutang") "Piutang" else "Utang"

private fun entryTone(d: DebtEntity): Color = if (d.type == "piutang") GreenDeep else Red

private fun entrySigned(d: DebtEntity, value: Long): String =
    (if (d.type == "piutang") "+" else "−") + rupiah(value)

private fun signedRupiah(net: Long): String = when {
    net > 0 -> "+" + rupiah(net)
    net < 0 -> "−" + rupiah(-net)
    else -> rupiah(0)
}

internal fun LazyListScope.debtSection(
    debts: List<DebtEntity>,
    debtFilter: String,
    onDebtFilterChange: (String) -> Unit,
    onPaid: (DebtEntity) -> Unit,
    onUnpaid: (DebtEntity) -> Unit,
    onEdit: (DebtEntity) -> Unit,
    onDelete: (DebtEntity) -> Unit
) {
    val openPiutang = debts.filter { it.type == "piutang" && !it.isPaid }
    val openUtang = debts.filter { it.type == "utang" && !it.isPaid }
    val unpaid = debts.filter { !it.isPaid }
    val visibleDebts = when (debtFilter) {
        "Piutang" -> debts.filter { it.type == "piutang" }
        "Utang" -> debts.filter { it.type == "utang" }
        else -> debts
    }
    val attention = unpaid
        .filter { d -> d.dueDateMillis?.let { daysUntilDue(it) <= 7 } == true }
        .sortedBy { it.dueDateMillis }
        .take(8)
    val counts = listOf(unpaid.size, openPiutang.size, openUtang.size)

    item(key = "debt-hero") {
        DebtBalanceCard(
            piutang = openPiutang.sumOf { it.remaining },
            utang = openUtang.sumOf { it.remaining },
            owedCount = openPiutang.map { personKey(it.person) }.toSet().size,
            owingCount = openUtang.map { personKey(it.person) }.toSet().size,
            settledTotal = debts.sumOf { if (it.isPaid) it.amount else it.paidAmount },
            recordedTotal = debts.sumOf { it.amount }
        )
    }

    if (attention.isNotEmpty()) {
        item(key = "debt-attention") {
            Column {
                SectionLabel("Perlu perhatian", "${attention.size}")
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    attention.forEach { d -> AttentionTicket(d) { onPaid(d) } }
                }
            }
        }
    }

    item(key = "debt-filter") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            debtFilters.forEachIndexed { i, label ->
                FilterPill(label, counts[i], label == debtFilter) { onDebtFilterChange(label) }
            }
        }
    }

    if (visibleDebts.isEmpty()) {
        item(key = "debt-empty") { DebtEmpty(debtFilter) }
        return
    }

    val groups = visibleDebts.groupBy { personKey(it.person) }.map { PersonGroup(it.key, it.value) }
    val active = groups.filter { !it.settled }.sortedByDescending { it.outstanding }
    val settled = groups.filter { it.settled }

    items(active, key = { "debt-active-${it.key}" }) { g ->
        PersonLedger(g, onPaid, onUnpaid, onEdit, onDelete)
    }
    if (settled.isNotEmpty()) {
        item(key = "debt-settled-label") { SectionLabel("Sudah lunas", "${settled.size}") }
        items(settled, key = { "debt-settled-${it.key}" }) { g ->
            PersonLedger(g, onPaid, onUnpaid, onEdit, onDelete)
        }
    }
}

@Composable
private fun FilterPill(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .touchTarget()
            .clip(RoundedCornerShape(50))
            .background(if (selected) Ink else CardBg)
            .border(if (selected) BorderStroke(1.dp, Ink) else HairlineBorder, RoundedCornerShape(50))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = if (selected) Color.White else Ink,
            fontSize = SakuSp.Label,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(6.dp))
        Text(
            count.toString(),
            color = if (selected) Color.White.copy(alpha = 0.6f) else Muted,
            fontSize = SakuSp.Caption,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DebtBalanceCard(
    piutang: Long,
    utang: Long,
    owedCount: Int,
    owingCount: Int,
    settledTotal: Long,
    recordedTotal: Long
) {
    val progress = if (recordedTotal > 0L) (settledTotal.toFloat() / recordedTotal.toFloat()).coerceIn(0f, 1f) else 0f
    val net = piutang - utang
    val netTone = when {
        net > 0 -> Green
        net < 0 -> RedOnDark
        else -> Color.White
    }
    val onInk = Color.White
    val onInkMuted = Color.White.copy(alpha = 0.6f)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Ink)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "POSISI BERSIH",
                color = onInkMuted,
                fontSize = SakuSp.Caption,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                when {
                    net > 0 -> "Lebih banyak piutang"
                    net < 0 -> "Lebih banyak utang"
                    else -> "Seimbang"
                },
                color = netTone,
                fontSize = SakuSp.Caption,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .border(BorderStroke(1.dp, netTone.copy(alpha = 0.45f)), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            signedRupiah(net),
            color = netTone,
            fontSize = SakuSp.DisplayMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        if (recordedTotal > 0L) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    "Terlunasi dari total catatan",
                    color = onInkMuted,
                    fontSize = SakuSp.Caption,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${(progress * 100).toInt()}%",
                    color = onInk,
                    fontSize = SakuSp.Caption,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(Green)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            BalanceSide("Piutang · $owedCount orang", piutang, Green, Modifier.weight(1f))
            Box(Modifier.fillMaxHeight().width(1.dp).background(Color.White.copy(alpha = 0.14f)))
            BalanceSide("Utang · $owingCount orang", utang, RedOnDark, Modifier.weight(1f).padding(start = 16.dp))
        }
    }
}

@Composable
private fun BalanceSide(label: String, value: Long, tone: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = SakuSp.Caption, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(rupiah(value), color = tone, fontSize = SakuSp.BodyLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun AttentionTicket(d: DebtEntity, onClick: () -> Unit) {
    val due = d.dueDateMillis ?: return
    val late = daysUntilDue(due) < 0
    val bg = if (late) RedSoft else GoldSoft
    val accent = if (late) Red else AmberText
    Column(
        Modifier
            .width(140.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(onClickLabel = if (d.type == "piutang") "Terima" else "Bayar", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            dueInLabel(due).uppercase(),
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Text(
            d.person.trim().ifBlank { "Tanpa nama" },
            color = Ink,
            fontSize = SakuSp.Label,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(rupiah(d.remaining), color = Ink, fontSize = SakuSp.Body, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun DebtEmpty(filter: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CardBg)
            .border(HairlineBorder, CardShape)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(Paper),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.CallReceived, null, tint = Ink, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            when (filter) {
                "Piutang" -> "Belum ada piutang"
                "Utang" -> "Belum ada utang"
                else -> "Buku catatanmu masih kosong"
            },
            color = Ink,
            fontSize = SakuSp.Title,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Catat siapa yang berutang padamu atau kepada siapa kamu berutang lewat tombol Catat di atas.",
            color = Muted,
            fontSize = SakuSp.Label,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun Avatar(name: String, fg: Color, bg: Color, diameter: Dp) {
    Box(
        Modifier.size(diameter).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifBlank { "?" },
            color = fg,
            fontWeight = FontWeight.Bold,
            fontSize = SakuSp.BodyLarge
        )
    }
}

@Composable
private fun Tag(text: String, fg: Color, bg: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = fg,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun PersonLedger(
    group: PersonGroup,
    onPaid: (DebtEntity) -> Unit,
    onUnpaid: (DebtEntity) -> Unit,
    onEdit: (DebtEntity) -> Unit,
    onDelete: (DebtEntity) -> Unit
) {
    if (group.entries.size == 1) {
        val d = group.entries.first()
        SingleDebtCard(d, { onPaid(d) }, { onUnpaid(d) }, { onEdit(d) }, { onDelete(d) })
        return
    }

    val net = group.net
    val settled = group.settled
    val tone = when {
        settled -> Muted
        net > 0 -> GreenDeep
        net < 0 -> Red
        else -> Ink
    }
    val toneBg = when {
        settled -> Paper
        net > 0 -> GreenSoft
        net < 0 -> RedSoft
        else -> Paper
    }
    val ordered = group.entries.sortedWith(compareBy<DebtEntity>({ it.isPaid }, { it.dueDateMillis ?: Long.MAX_VALUE }))
    val open = ordered.filter { !it.isPaid }
    val paid = ordered.filter { it.isPaid }

    var expanded by rememberSaveable(group.key) { mutableStateOf(!settled) }
    var showPaid by rememberSaveable(group.key) { mutableStateOf(settled) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CardBg)
            .border(HairlineBorder, CardShape)
            .animateContentSize()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = if (expanded) "Ciutkan catatan ${group.name}" else "Buka catatan ${group.name}"
                ) { expanded = !expanded }
                .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(group.name, tone, toneBg, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.name,
                    color = if (settled) Muted else Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.Body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (open.isEmpty() || open.size == group.entries.size) "${group.entries.size} catatan"
                    else "${group.entries.size} catatan · ${open.size} belum lunas",
                    color = Muted,
                    fontSize = SakuSp.Caption,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            if (settled) {
                Tag("Lunas", GreenDeep, GreenSoft)
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (net == 0L) "Seimbang" else signedRupiah(net),
                        color = tone,
                        fontWeight = FontWeight.Bold,
                        fontSize = SakuSp.Body,
                        maxLines = 1
                    )
                    Text(
                        when {
                            net > 0 -> "berutang padamu"
                            net < 0 -> "kamu berutang"
                            else -> "saling melunasi"
                        },
                        color = Muted,
                        fontSize = SakuSp.Caption
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(Paper),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Ink,
                    modifier = Modifier.size(18.dp).rotate(if (expanded) 180f else 0f)
                )
            }
        }

        if (expanded) {
            if (open.isNotEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    open.forEach { d ->
                        EntryDivider()
                        OpenEntryRow(d, { onPaid(d) }, { onUnpaid(d) }, { onEdit(d) }, { onDelete(d) })
                    }
                }
            }
            if (paid.isNotEmpty()) {
                EntryDivider()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { showPaid = !showPaid }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (showPaid) "Sembunyikan riwayat lunas (${paid.size})"
                        else "Lihat ${paid.size} riwayat lunas",
                        color = Muted,
                        fontSize = SakuSp.Label,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Muted,
                        modifier = Modifier.size(18.dp).rotate(if (showPaid) 180f else 0f)
                    )
                }
                if (showPaid) {
                    paid.forEach { d ->
                        EntryDivider()
                        SettledEntryRow(d, { onUnpaid(d) }, { onEdit(d) }, { onDelete(d) })
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryDivider() {
    Box(
        Modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(Paper)
    )
}

@Composable
private fun SingleDebtCard(
    d: DebtEntity,
    onPaid: () -> Unit,
    onUnpaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val late = isLate(d)
    val name = d.person.trim().ifBlank { "Tanpa nama" }
    val tone = if (d.isPaid) Muted else entryTone(d)
    val toneBg = when {
        d.isPaid -> Paper
        d.type == "piutang" -> GreenSoft
        else -> RedSoft
    }
    val lead = d.description.trim().takeIf { it.isNotEmpty() }
    val trail = if (d.dueDateMillis == null) formatDate(d.createdAtMillis) else null
    var menuOpen by remember(d.id) { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CardBg)
            .border(HairlineBorder, CardShape)
            .clickable(onClickLabel = "Buka menu $name") { menuOpen = true }
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(name, tone, toneBg, 36.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        name,
                        color = if (d.isPaid) Muted else Ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = SakuSp.Body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        statusLine(d, lead, trail),
                        color = Muted,
                        fontSize = SakuSp.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (d.isPaid) rupiah(d.amount) else entrySigned(d, d.remaining),
                    color = tone,
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.Body,
                    textDecoration = if (d.isPaid) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1
                )
                if (!d.isPaid) {
                    Spacer(Modifier.width(8.dp))
                    ActionPill(
                        label = if (d.type == "piutang") "Terima" else "Bayar",
                        emphasized = late,
                        onClick = onPaid
                    )
                }
            }
            PartialBar(d, Modifier.padding(start = 46.dp, top = 6.dp))
        }
        DebtDropdownMenu(d, menuOpen, { menuOpen = false }, onUnpaid, onEdit, onDelete)
    }
}

@Composable
private fun OpenEntryRow(
    d: DebtEntity,
    onPaid: () -> Unit,
    onUnpaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val late = isLate(d)
    var menuOpen by remember(d.id) { mutableStateOf(false) }
    val title = d.description.trim().ifBlank { typeLabel(d) }
    val trail = if (d.dueDateMillis == null) formatDate(d.createdAtMillis) else null

    Box(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Buka menu $title") { menuOpen = true }
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = Ink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = SakuSp.Body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        statusLine(d, null, trail),
                        color = Muted,
                        fontSize = SakuSp.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    entrySigned(d, d.remaining),
                    color = entryTone(d),
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.Body,
                    maxLines = 1
                )
                Spacer(Modifier.width(8.dp))
                ActionPill(
                    label = if (d.type == "piutang") "Terima" else "Bayar",
                    emphasized = late,
                    onClick = onPaid
                )
            }
            PartialBar(d, Modifier.padding(top = 6.dp))
        }
        DebtDropdownMenu(d, menuOpen, { menuOpen = false }, onUnpaid, onEdit, onDelete)
    }
}

@Composable
private fun ActionPill(label: String, emphasized: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (emphasized) Color.White else Ink,
        fontSize = SakuSp.Caption,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (emphasized) Ink else Color.Transparent)
            .border(BorderStroke(1.dp, Ink), RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    )
}

@Composable
private fun SettledEntryRow(
    d: DebtEntity,
    onUnpaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tail = dueTail(d) ?: "Lunas"
    var menuOpen by remember(d.id) { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxWidth()
            .clickable { menuOpen = true }
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    d.description.trim().ifBlank { typeLabel(d) },
                    color = Muted,
                    fontWeight = FontWeight.Medium,
                    fontSize = SakuSp.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${typeLabel(d)} · $tail",
                    color = Muted.copy(alpha = 0.8f),
                    fontSize = SakuSp.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                rupiah(d.amount),
                color = Muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = SakuSp.Label,
                textDecoration = TextDecoration.LineThrough,
                maxLines = 1
            )
        }
        DebtDropdownMenu(d, menuOpen, { menuOpen = false }, onUnpaid, onEdit, onDelete)
    }
}

@Composable
private fun PartialBar(d: DebtEntity, modifier: Modifier) {
    if (d.isPaid || d.paidAmount <= 0L || d.amount <= 0L) return
    val fraction = (d.paidAmount.toFloat() / d.amount.toFloat()).coerceIn(0f, 1f)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Paper)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(Gold)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "${(fraction * 100).toInt()}% · ${rupiah(d.paidAmount)} dari ${rupiah(d.amount)}",
            color = Muted,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun DebtDropdownMenu(
    d: DebtEntity,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onUnpaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Ubah") }, onClick = { onDismiss(); onEdit() })
        if (d.type == "piutang" && !d.isPaid) {
            DropdownMenuItem(
                text = { Text("Kirim pesan tagih") },
                onClick = { onDismiss(); shareDebtReminder(context, d) }
            )
        }
        if (!d.isPaid && d.paidAmount > 0L) {
            DropdownMenuItem(text = { Text("Batalkan cicilan") }, onClick = { onDismiss(); onUnpaid() })
        }
        if (d.isPaid) {
            DropdownMenuItem(text = { Text("Batalkan pelunasan") }, onClick = { onDismiss(); onUnpaid() })
        }
        DropdownMenuItem(text = { Text("Hapus") }, onClick = { onDismiss(); onDelete() })
    }
}