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
import androidx.compose.material.icons.filled.Check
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
import com.sakume.personalfinance.data.DebtEntity
import com.sakume.personalfinance.ui.components.SectionLabel
import com.sakume.personalfinance.ui.components.touchTarget
import com.sakume.personalfinance.ui.daysUntilDue
import com.sakume.personalfinance.ui.dueInLabel
import com.sakume.personalfinance.ui.formatDate
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.shareDebtReminder
import com.sakume.personalfinance.ui.theme.Accent
import com.sakume.personalfinance.ui.theme.AccentSoft
import com.sakume.personalfinance.ui.theme.CancelBg
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Credit
import com.sakume.personalfinance.ui.theme.GoldSoft
import com.sakume.personalfinance.ui.theme.Green
import com.sakume.personalfinance.ui.theme.GreenDeep
import com.sakume.personalfinance.ui.theme.GreenSoft
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Paper
import com.sakume.personalfinance.ui.theme.Red
import com.sakume.personalfinance.ui.theme.RedSoft
import com.sakume.personalfinance.ui.theme.SakuSp
import kotlin.math.abs

private val debtFilters = listOf("Semua", "Piutang", "Utang")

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

private fun dueTone(daysLeft: Int?): Color = when {
    daysLeft != null && daysLeft < 0 -> Red
    daysLeft != null && daysLeft <= 3 -> Credit
    else -> Muted
}

private fun dueTail(d: DebtEntity): String? {
    val due = d.dueDateMillis
    return when {
        d.isPaid -> d.paidAtMillis?.let { "Lunas ${formatDate(it)}" } ?: "Lunas"
        due != null -> dueInLabel(due)
        else -> null
    }
}

private fun daysLeftOf(d: DebtEntity): Int? {
    val due = d.dueDateMillis
    return if (due != null && !d.isPaid) daysUntilDue(due) else null
}

private fun typeLabel(d: DebtEntity): String = if (d.type == "piutang") "Piutang" else "Utang"

private fun singleLine(d: DebtEntity): AnnotatedString {
    val base = d.description.trim()
    val tail = dueTail(d)
    val tone = dueTone(daysLeftOf(d))
    return buildAnnotatedString {
        if (base.isNotEmpty()) append(base)
        if (tail != null) {
            if (base.isNotEmpty()) append(" · ")
            withStyle(SpanStyle(color = tone, fontWeight = FontWeight.Medium)) { append(tail) }
        }
        if (length == 0) append(typeLabel(d))
    }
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
            owingCount = openUtang.map { personKey(it.person) }.toSet().size
        )
    }

    if (attention.isNotEmpty()) {
        item(key = "debt-attention") {
            Column {
                SectionLabel("Perlu perhatian", "${attention.size}")
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    attention.forEach { d -> AttentionTicket(d) { onPaid(d) } }
                }
            }
        }
    }

    item(key = "debt-filter") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            debtFilters.forEachIndexed { i, label ->
                val selected = label == debtFilter
                Row(
                    Modifier
                        .touchTarget()
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Ink else CardBg)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onDebtFilterChange(label) })
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        label,
                        color = if (selected) Color.White else Ink,
                        fontSize = SakuSp.Label,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        counts[i].toString(),
                        color = if (selected) Color.White.copy(alpha = 0.6f) else Muted,
                        fontSize = SakuSp.Caption,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
private fun DebtBalanceCard(piutang: Long, utang: Long, owedCount: Int, owingCount: Int) {
    val net = piutang - utang
    val netColor = when {
        net > 0 -> GreenDeep
        net < 0 -> Red
        else -> Ink
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("Posisi bersih", color = Muted, fontSize = SakuSp.Caption, fontWeight = FontWeight.Medium)
                Text(
                    (if (net > 0) "+" else if (net < 0) "-" else "") + rupiah(abs(net)),
                    color = netColor,
                    fontSize = SakuSp.DisplayMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Tag(
                when {
                    net > 0 -> "Lebih banyak piutang"
                    net < 0 -> "Lebih banyak utang"
                    else -> "Seimbang"
                },
                when {
                    net > 0 -> GreenDeep
                    net < 0 -> Red
                    else -> Muted
                },
                when {
                    net > 0 -> GreenSoft
                    net < 0 -> RedSoft
                    else -> Paper
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Paper),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (piutang > 0) Box(Modifier.weight(piutang.toFloat()).fillMaxHeight().background(Green))
            if (utang > 0) Box(Modifier.weight(utang.toFloat()).fillMaxHeight().background(Red))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            BalanceSide("Piutang · $owedCount orang", piutang, Green, GreenDeep, Modifier.weight(1f))
            BalanceSide("Utang · $owingCount orang", utang, Red, Red, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BalanceSide(label: String, value: Long, dot: Color, tone: Color, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, color = Muted, fontSize = SakuSp.Caption, maxLines = 1)
            Text(rupiah(value), color = tone, fontSize = SakuSp.Body, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun AttentionTicket(d: DebtEntity, onClick: () -> Unit) {
    val due = d.dueDateMillis ?: return
    val late = daysUntilDue(due) < 0
    val fg = if (late) Red else Credit
    Column(
        Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (late) RedSoft else GoldSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(dueInLabel(due), color = fg, fontSize = SakuSp.Caption, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            d.person.trim(),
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
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(AccentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.CallReceived, null, tint = Accent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(12.dp))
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
        Spacer(Modifier.height(4.dp))
        Text(
            "Catat siapa yang berutang padamu atau kepada siapa kamu berutang lewat tombol Catat di atas.",
            color = Muted,
            fontSize = SakuSp.Label,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun Avatar(name: String, tone: Color, bg: Color, diameter: Dp) {
    Box(
        Modifier.size(diameter).clip(RoundedCornerShape(diameter / 3)).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifBlank { "?" },
            color = tone,
            fontWeight = FontWeight.Bold,
            fontSize = SakuSp.BodyLarge
        )
    }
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
            .clip(RoundedCornerShape(20.dp))
            .background(CardBg)
            .animateContentSize()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(group.name, tone, toneBg, 40.dp)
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
                        when {
                            net > 0 -> "+" + rupiah(net)
                            net < 0 -> "-" + rupiah(-net)
                            else -> "Seimbang"
                        },
                        color = tone,
                        fontWeight = FontWeight.Bold,
                        fontSize = SakuSp.BodyLarge,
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
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Ciutkan catatan ${group.name}" else "Buka catatan ${group.name}",
                tint = Muted,
                modifier = Modifier.size(22.dp).rotate(if (expanded) 180f else 0f)
            )
        }

        if (expanded) {
            if (open.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .padding(bottom = if (paid.isEmpty()) 10.dp else 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    open.forEach { d ->
                        ActiveDebtStrip(d, { onPaid(d) }, { onUnpaid(d) }, { onEdit(d) }, { onDelete(d) })
                    }
                }
            }
            if (paid.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Paper)
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { showPaid = !showPaid }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (showPaid) "Sembunyikan riwayat lunas (${paid.size})"
                            else "Lihat ${paid.size} riwayat lunas",
                            color = Muted,
                            fontSize = SakuSp.Caption,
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
                        paid.forEachIndexed { idx, d ->
                            if (idx > 0) RowDivider(12.dp, end = 12.dp)
                            SettledEntryRow(d, { onUnpaid(d) }, { onEdit(d) }, { onDelete(d) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowDivider(start: Dp, end: Dp = 14.dp) {
    Box(
        Modifier
            .padding(start = start, end = end)
            .fillMaxWidth()
            .height(1.dp)
            .background(CancelBg)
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
    val isPiutang = d.type == "piutang"
    val hasPartial = !d.isPaid && d.paidAmount > 0L
    val cardBg = if (hasPartial) GoldSoft else CardBg
    val actionColor = if (isPiutang) Credit else Red
    val late = (daysLeftOf(d) ?: 0) < 0 && !d.isPaid
    var menuOpen by remember(d.id) { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .clickable { menuOpen = true }
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            d.person.trim().ifBlank { "Tanpa nama" },
                            color = if (d.isPaid) Muted else Ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = SakuSp.Body,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (late) {
                            Spacer(Modifier.width(6.dp))
                            Tag("Terlambat", Red, RedSoft)
                        }
                    }
                    Text(
                        singleLine(d),
                        color = Muted,
                        fontSize = SakuSp.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    rupiah(if (d.isPaid) d.amount else d.remaining),
                    color = if (d.isPaid) Muted else Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.Body,
                    textDecoration = if (d.isPaid) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1
                )
                if (!d.isPaid) {
                    Spacer(Modifier.width(10.dp))
                    QuickCheckButton(
                        bg = actionColor,
                        contentDescription = if (isPiutang) "Terima" else "Bayar",
                        onClick = onPaid
                    )
                }
            }
            PartialBar(d, Credit, Paper, Modifier.padding(top = 8.dp))
        }
        DebtDropdownMenu(d, menuOpen, { menuOpen = false }, onUnpaid, onEdit, onDelete)
    }
}

@Composable
private fun ActiveDebtStrip(
    d: DebtEntity,
    onPaid: () -> Unit,
    onUnpaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isPiutang = d.type == "piutang"
    val hasPartial = d.paidAmount > 0L
    val stripBg = if (hasPartial) GoldSoft else Paper.copy(alpha = 0.55f)
    val borderColor = if (hasPartial) Credit.copy(alpha = 0.35f) else CancelBg
    val actionColor = if (isPiutang) Credit else Red
    val tail = dueTail(d) ?: "Dicatat ${formatDate(d.createdAtMillis)}"
    var menuOpen by remember(d.id) { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(stripBg)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(14.dp))
            .clickable { menuOpen = true }
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        d.description.trim().ifBlank { typeLabel(d) },
                        color = Ink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = SakuSp.Label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        tail,
                        color = dueTone(daysLeftOf(d)),
                        fontSize = SakuSp.Caption,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    rupiah(d.remaining),
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.Body,
                    maxLines = 1
                )
                Spacer(Modifier.width(10.dp))
                QuickCheckButton(
                    bg = actionColor,
                    contentDescription = if (isPiutang) "Terima" else "Bayar",
                    onClick = onPaid
                )
            }
            PartialBar(d, Credit, CardBg, Modifier.padding(top = 6.dp))
        }
        DebtDropdownMenu(d, menuOpen, { menuOpen = false }, onUnpaid, onEdit, onDelete)
    }
}

@Composable
private fun QuickCheckButton(bg: Color, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .touchTarget()
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
private fun PartialBar(d: DebtEntity, color: Color, track: Color, modifier: Modifier) {
    if (d.isPaid || d.paidAmount <= 0L || d.amount <= 0L) return
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(track)
        ) {
            Box(
                Modifier
                    .fillMaxWidth((d.paidAmount.toFloat() / d.amount.toFloat()).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
        Text(
            "${if (d.type == "piutang") "Diterima" else "Dibayar"} ${rupiah(d.paidAmount)} dari ${rupiah(d.amount)}",
            color = Muted,
            fontSize = SakuSp.Caption,
            modifier = Modifier.padding(top = 2.dp)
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
        DropdownMenuItem(
            text = { Text("Hapus", color = Red) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

@Composable
private fun Tag(text: String, fg: Color, bg: Color) {
    Text(
        text,
        color = fg,
        fontSize = SakuSp.Caption,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}
