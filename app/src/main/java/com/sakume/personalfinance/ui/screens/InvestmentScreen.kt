package com.sakume.personalfinance.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.DebtEntity
import com.sakume.personalfinance.data.InvestmentEntity
import com.sakume.personalfinance.data.InvestmentHoldingEntity
import com.sakume.personalfinance.data.ScheduledInvestmentEntity
import com.sakume.personalfinance.ui.components.SegmentedChips
import com.sakume.personalfinance.ui.components.LocalBottomBarInset
import com.sakume.personalfinance.ui.components.ScreenHeader
import com.sakume.personalfinance.ui.components.SectionLabel
import com.sakume.personalfinance.ui.components.inkSwitchColors
import com.sakume.personalfinance.ui.components.touchTarget
import com.sakume.personalfinance.ui.daysUntilDue
import com.sakume.personalfinance.ui.dueInLabel
import com.sakume.personalfinance.ui.formatDate
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.theme.Accent
import com.sakume.personalfinance.ui.theme.AccentMuted
import com.sakume.personalfinance.ui.theme.AccentSoft
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Credit
import com.sakume.personalfinance.ui.theme.Gold
import com.sakume.personalfinance.ui.theme.GoldSoft
import com.sakume.personalfinance.ui.theme.Green
import com.sakume.personalfinance.ui.theme.GreenDeep
import com.sakume.personalfinance.ui.theme.GreenSoft
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Panel
import com.sakume.personalfinance.ui.theme.Paper
import com.sakume.personalfinance.ui.theme.Red
import com.sakume.personalfinance.ui.theme.RedSoft
import com.sakume.personalfinance.ui.theme.SakuSp
import kotlin.math.ceil
import kotlin.math.max

private val dayNames = listOf("", "Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
private val dayLetters = listOf("", "M", "S", "S", "R", "K", "J", "S")
private val segmentTabs = listOf("Piutang/Utang", "Investasi", "Tabungan")

private fun InvestmentEntity.reached(): Boolean = (target ?: 0L) in 1..value

@Composable
fun InvestmentScreen(
    items: List<InvestmentEntity>,
    accounts: List<AccountEntity>,
    schedules: List<ScheduledInvestmentEntity>,
    holdings: List<InvestmentHoldingEntity> = emptyList(),
    segment: Int,
    onSegmentChange: (Int) -> Unit,
    onAdd: () -> Unit,
    onAddGoal: () -> Unit = {},
    onEditGoal: (InvestmentEntity) -> Unit = {},
    onAddHolding: (InvestmentEntity) -> Unit = {},
    onDeleteHolding: (InvestmentHoldingEntity) -> Unit = {},
    onContribute: (InvestmentEntity) -> Unit,
    onWithdraw: (InvestmentEntity) -> Unit,
    onSchedule: (InvestmentEntity) -> Unit,
    onToggleSchedule: (ScheduledInvestmentEntity, Boolean) -> Unit,
    onDeleteSchedule: (ScheduledInvestmentEntity) -> Unit,
    onEdit: (InvestmentEntity) -> Unit = {},
    onDelete: (InvestmentEntity) -> Unit,
    debts: List<DebtEntity> = emptyList(),
    debtFilter: String = "Semua",
    onDebtFilterChange: (String) -> Unit = {},
    onAddDebt: () -> Unit = {},
    onPaidDebt: (DebtEntity) -> Unit = {},
    onUnpaidDebt: (DebtEntity) -> Unit = {},
    onEditDebt: (DebtEntity) -> Unit = {},
    onDeleteDebt: (DebtEntity) -> Unit = {}
) {
    val active = items.filterNot { it.archived }
    val goals = active.filter { it.isGoal }.sortedWith(
        compareBy<InvestmentEntity> { it.reached() }
            .thenBy { it.deadlineMillis ?: Long.MAX_VALUE }
            .thenBy { it.name.lowercase() }
    )
    val platforms = active.filterNot { it.isGoal }
    val accountName = { id: String -> accounts.firstOrNull { it.id == id }?.name ?: "Rekening" }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader(
            overline = when (segment) {
                0 -> "Buku catatan"
                1 -> "Portofolio"
                else -> "Target menabung"
            },
            title = when (segment) {
                0 -> "Piutang & Utang"
                1 -> "Investasi"
                else -> "Tabungan"
            },
            actionLabel = when (segment) {
                0 -> "Catat"
                1 -> "Platform"
                else -> "Goal"
            },
            actionDescription = when (segment) {
                0 -> "Tambah piutang / utang"
                1 -> "Tambah platform"
                else -> "Tambah goal"
            },
            onAction = {
                when (segment) {
                    0 -> onAddDebt()
                    1 -> onAdd()
                    else -> onAddGoal()
                }
            }
        )

        SegmentedChips(options = segmentTabs, selectedIndex = segment, onSelect = onSegmentChange)
        Spacer(Modifier.height(14.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp + LocalBottomBarInset.current)
        ) {
            when (segment) {
                0 -> debtSection(
                    debts = debts,
                    debtFilter = debtFilter,
                    onDebtFilterChange = onDebtFilterChange,
                    onPaid = onPaidDebt,
                    onUnpaid = onUnpaidDebt,
                    onEdit = onEditDebt,
                    onDelete = onDeleteDebt
                )
                1 -> investSection(
                    platforms = platforms,
                    holdings = holdings,
                    schedules = schedules,
                    accountName = accountName,
                    onAdd = onAdd,
                    onContribute = onContribute,
                    onWithdraw = onWithdraw,
                    onAddHolding = onAddHolding,
                    onDeleteHolding = onDeleteHolding,
                    onSchedule = onSchedule,
                    onEdit = onEdit,
                    onDelete = onDelete,
                    onToggleSchedule = onToggleSchedule,
                    onDeleteSchedule = onDeleteSchedule
                )
                else -> goalsSection(
                    goals = goals,
                    schedules = schedules,
                    accountName = accountName,
                    onAddGoal = onAddGoal,
                    onContribute = onContribute,
                    onWithdraw = onWithdraw,
                    onSchedule = onSchedule,
                    onToggleSchedule = onToggleSchedule,
                    onDeleteSchedule = onDeleteSchedule,
                    onEditGoal = onEditGoal,
                    onDelete = onDelete
                )
            }
        }
    }
}

private fun LazyListScope.investSection(
    platforms: List<InvestmentEntity>,
    holdings: List<InvestmentHoldingEntity>,
    schedules: List<ScheduledInvestmentEntity>,
    accountName: (String) -> String,
    onAdd: () -> Unit,
    onContribute: (InvestmentEntity) -> Unit,
    onWithdraw: (InvestmentEntity) -> Unit,
    onAddHolding: (InvestmentEntity) -> Unit,
    onDeleteHolding: (InvestmentHoldingEntity) -> Unit,
    onSchedule: (InvestmentEntity) -> Unit,
    onEdit: (InvestmentEntity) -> Unit,
    onDelete: (InvestmentEntity) -> Unit,
    onToggleSchedule: (ScheduledInvestmentEntity, Boolean) -> Unit,
    onDeleteSchedule: (ScheduledInvestmentEntity) -> Unit
) {
    if (platforms.isEmpty()) {
        item(key = "invest-empty") {
            EmptyState(
                icon = Icons.Filled.TrendingUp,
                title = "Belum ada platform investasi",
                body = "Tambahkan platform (mis. Pluang, Bybit, Binance), lalu setor dari rekening " +
                    "dan catat aset Crypto, ETF, atau Saham di dalamnya.",
                action = "Tambah platform",
                onAction = onAdd
            )
        }
        return
    }

    val portfolioTotal = platforms.sumOf { it.value }
    val platformIds = platforms.map { it.id }.toSet()
    val platformSchedules = schedules.filter { it.assetId in platformIds }

    item(key = "invest-overview") { InvestOverview(platforms, holdings) }
    item(key = "invest-label") { SectionLabel("Platform", "${platforms.size}") }
    items(platforms, key = { "platform-${it.id}" }) { p ->
        PlatformCard(
            platform = p,
            holdings = holdings.filter { it.platformId == p.id },
            portfolioTotal = portfolioTotal,
            onContribute = { onContribute(p) },
            onWithdraw = { onWithdraw(p) },
            onAddHolding = { onAddHolding(p) },
            onDeleteHolding = onDeleteHolding,
            onSchedule = { onSchedule(p) },
            onEdit = { onEdit(p) },
            onDelete = { onDelete(p) }
        )
    }

    item(key = "invest-schedule-label") { SectionLabel("Setor otomatis") }
    item(key = "invest-week") { WeekPlanner(platformSchedules) }
    if (platformSchedules.isEmpty()) {
        item(key = "invest-schedule-hint") {
            Text(
                "Belum ada jadwal. Pilih menu ⋮ pada platform lalu Jadwal setor.",
                color = Muted,
                fontSize = SakuSp.Caption,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    } else {
        items(platformSchedules, key = { "schedule-${it.id}" }) { s ->
            ScheduleRow(
                title = platforms.firstOrNull { it.id == s.assetId }?.name ?: "Platform",
                schedule = s,
                accountName = accountName,
                card = true,
                onToggle = { onToggleSchedule(s, it) },
                onDelete = { onDeleteSchedule(s) }
            )
        }
    }
}

private fun LazyListScope.goalsSection(
    goals: List<InvestmentEntity>,
    schedules: List<ScheduledInvestmentEntity>,
    accountName: (String) -> String,
    onAddGoal: () -> Unit,
    onContribute: (InvestmentEntity) -> Unit,
    onWithdraw: (InvestmentEntity) -> Unit,
    onSchedule: (InvestmentEntity) -> Unit,
    onToggleSchedule: (ScheduledInvestmentEntity, Boolean) -> Unit,
    onDeleteSchedule: (ScheduledInvestmentEntity) -> Unit,
    onEditGoal: (InvestmentEntity) -> Unit,
    onDelete: (InvestmentEntity) -> Unit
) {
    if (goals.isEmpty()) {
        item(key = "goals-empty") {
            EmptyState(
                icon = Icons.Filled.Savings,
                title = "Mulai nabung untuk tujuanmu",
                body = "Buat goal seperti dana darurat, liburan, atau gadget. " +
                    "Pantau progres dan atur setor otomatis tiap minggu.",
                action = "Buat goal pertama",
                onAction = onAddGoal
            )
        }
        return
    }

    val running = goals.filterNot { it.reached() }
    val finished = goals.filter { it.reached() }

    item(key = "goals-overview") { GoalsOverview(goals) }
    if (running.isNotEmpty()) {
        item(key = "goals-running-label") { SectionLabel("Sedang berjalan", "${running.size}") }
        items(running, key = { "goal-${it.id}" }) { g ->
            GoalCard(
                goal = g,
                schedules = schedules.filter { it.assetId == g.id },
                accountName = accountName,
                onContribute = { onContribute(g) },
                onWithdraw = { onWithdraw(g) },
                onSchedule = { onSchedule(g) },
                onToggleSchedule = onToggleSchedule,
                onDeleteSchedule = onDeleteSchedule,
                onEdit = { onEditGoal(g) },
                onDelete = { onDelete(g) }
            )
        }
    }
    if (finished.isNotEmpty()) {
        item(key = "goals-finished-label") { SectionLabel("Tercapai", "${finished.size}") }
        items(finished, key = { "goal-${it.id}" }) { g ->
            GoalCard(
                goal = g,
                schedules = schedules.filter { it.assetId == g.id },
                accountName = accountName,
                onContribute = { onContribute(g) },
                onWithdraw = { onWithdraw(g) },
                onSchedule = { onSchedule(g) },
                onToggleSchedule = onToggleSchedule,
                onDeleteSchedule = onDeleteSchedule,
                onEdit = { onEditGoal(g) },
                onDelete = { onDelete(g) }
            )
        }
    }
}

@Composable
private fun ProgressRing(
    fraction: Float,
    diameter: Dp,
    stroke: Dp,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {}
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "progressRing"
    )
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val arcSize = Size(this.size.width - w, this.size.height - w)
            val topLeft = Offset(w / 2f, w / 2f)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = w)
            )
            if (animated > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = w, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

private fun holdingColor(type: String): Color = when (type) {
    "Crypto" -> Gold
    "ETF" -> Accent
    "Saham" -> Green
    else -> AccentMuted
}

@Composable
private fun InvestOverview(platforms: List<InvestmentEntity>, holdings: List<InvestmentHoldingEntity>) {
    val ids = platforms.map { it.id }.toSet()
    val total = platforms.sumOf { it.value }
    val inAssets = holdings.filter { it.platformId in ids }
    val held = inAssets.sumOf { it.cost }
    val cash = (total - held).coerceAtLeast(0L)

    val segments = buildList {
        listOf("Crypto", "ETF", "Saham").forEach { type ->
            val v = inAssets.filter { it.type == type }.sumOf { it.cost }
            if (v > 0) add(Triple(type, v, holdingColor(type)))
        }
        if (cash > 0) add(Triple("Saldo platform", cash, AccentMuted))
    }
    val segTotal = segments.sumOf { it.second }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(CardBg)
            .padding(20.dp)
    ) {
        Text("Total investasi", color = Muted, fontSize = SakuSp.Label, fontWeight = FontWeight.Medium)
        Text(
            rupiah(total),
            color = Ink,
            fontSize = SakuSp.Display,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 20.dp.toPx()
                    val arcSize = Size(this.size.width - w, this.size.height - w)
                    val topLeft = Offset(w / 2f, w / 2f)
                    drawArc(
                        color = Paper,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = w)
                    )
                    if (segTotal > 0) {
                        var start = -90f
                        val gap = if (segments.size > 1) 3f else 0f
                        segments.forEach { (_, v, c) ->
                            val sweep = 360f * v / segTotal
                            drawArc(
                                color = c,
                                startAngle = start,
                                sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = w)
                            )
                            start += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${platforms.size}", color = Ink, fontSize = SakuSp.Headline, fontWeight = FontWeight.Bold)
                    Text("platform", color = Muted, fontSize = SakuSp.Caption)
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (segments.isEmpty()) {
                    Text("Belum ada dana yang disetor ke platform.", color = Muted, fontSize = SakuSp.Caption)
                }
                segments.forEach { (label, v, c) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(c))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(label, color = Muted, fontSize = SakuSp.Caption, maxLines = 1)
                            Text(
                                rupiah(v),
                                color = Ink,
                                fontSize = SakuSp.Label,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            "${(v * 100f / segTotal).toInt()}%",
                            color = Muted,
                            fontSize = SakuSp.Label,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformCard(
    platform: InvestmentEntity,
    holdings: List<InvestmentHoldingEntity>,
    portfolioTotal: Long,
    onContribute: () -> Unit,
    onWithdraw: () -> Unit,
    onAddHolding: () -> Unit,
    onDeleteHolding: (InvestmentHoldingEntity) -> Unit,
    onSchedule: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val held = holdings.sumOf { it.cost }
    val available = platform.value - held
    val share = if (portfolioTotal > 0) platform.value.toFloat() / portfolioTotal else 0f
    val target = platform.target
    var menuOpen by remember(platform.id) { mutableStateOf(false) }
    var expanded by rememberSaveable(platform.id) { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .animateContentSize()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Ink),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    platform.name.trim().take(1).uppercase().ifBlank { "?" },
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.TitleLarge
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    platform.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.BodyLarge,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${holdings.size} aset · ${(share * 100).toInt()}% portofolio",
                    color = Muted,
                    fontSize = SakuSp.Caption
                )
            }
            Box {
                Box(
                    Modifier.touchTarget().size(34.dp).clip(CircleShape).clickable { menuOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.MoreVert, "Opsi platform ${platform.name}", tint = Muted, modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Jadwal setor") }, onClick = { menuOpen = false; onSchedule() })
                    DropdownMenuItem(text = { Text("Edit platform") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(
                        text = { Text("Hapus / Refund", color = Red) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Text(
                rupiah(platform.value),
                color = Ink,
                fontSize = SakuSp.DisplayMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                "Saldo tersedia ${rupiah(available)}",
                color = Muted,
                fontSize = SakuSp.Caption,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.height(12.dp))
            ThinProgress(share, Accent, Paper, height = 6.dp)
            if (target != null && target > 0) {
                val pct = (platform.value.toFloat() / target).coerceIn(0f, 1f)
                Spacer(Modifier.height(10.dp))
                ThinProgress(pct, Green, Paper, height = 6.dp)
                Text(
                    "Target ${rupiah(target)} · ${(pct * 100).toInt()}%",
                    color = Muted,
                    fontSize = SakuSp.Caption,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("Setor", Icons.Filled.Add, filled = true, modifier = Modifier.weight(1f), onClick = onContribute)
                ActionButton("Tarik", null, filled = false, enabled = available > 0, modifier = Modifier.weight(1f), onClick = onWithdraw)
                ActionButton("Aset", null, filled = false, modifier = Modifier.weight(1f), onClick = onAddHolding)
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (expanded) "Sembunyikan aset" else "Lihat ${holdings.size} aset",
                color = Accent,
                fontSize = SakuSp.Label,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(20.dp).rotate(if (expanded) 180f else 0f)
            )
        }

        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, bottom = 12.dp)) {
                if (holdings.isEmpty()) {
                    Text(
                        "Belum ada aset. Ketuk Aset untuk mencatat Crypto, ETF, atau Saham.",
                        color = Muted,
                        fontSize = SakuSp.Caption
                    )
                }
                holdings.forEach { h ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(holdingColor(h.type)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                h.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = SakuSp.Label,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(h.type, color = Muted, fontSize = SakuSp.Caption)
                        }
                        Text(rupiah(h.cost), fontWeight = FontWeight.SemiBold, fontSize = SakuSp.Label, color = Ink)
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Hapus aset",
                            tint = Red,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .touchTarget().size(30.dp)
                                .clip(CircleShape)
                                .clickable { onDeleteHolding(h) }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekPlanner(schedules: List<ScheduledInvestmentEntity>) {
    val weekly = schedules.filter { it.enabled }.sumOf { it.amount }
    val activeCount = schedules.count { it.enabled }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (d in 1..7) {
                val day = schedules.filter { it.dayOfWeek == d }
                val on = day.any { it.enabled }
                val any = day.isNotEmpty()
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (on) Accent else if (any) AccentSoft else Paper),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            dayLetters[d],
                            color = if (on) Color.White else if (any) Accent else Muted,
                            fontSize = SakuSp.Label,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        dayNames[d].take(3),
                        color = Muted,
                        fontSize = 10.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (activeCount == 0) "Belum ada jadwal aktif"
            else "$activeCount jadwal aktif · ${rupiah(weekly)} per pekan",
            color = Muted,
            fontSize = SakuSp.Caption
        )
    }
}

@Composable
private fun GoalsOverview(goals: List<InvestmentEntity>) {
    val saved = goals.sumOf { it.value }
    val targetTotal = goals.sumOf { it.target ?: 0L }
    val counted = goals.sumOf { minOf(it.value, it.target ?: it.value) }
    val progress = if (targetTotal > 0) (counted.toFloat() / targetTotal).coerceIn(0f, 1f) else 0f
    val reachedCount = goals.count { it.reached() }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(Ink, Panel)))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProgressRing(
            fraction = progress,
            diameter = 104.dp,
            stroke = 12.dp,
            color = Green,
            track = Color.White.copy(alpha = 0.15f)
        ) {
            Text(
                "${(progress * 100).toInt()}%",
                color = Color.White,
                fontSize = SakuSp.Title,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text("Total tabungan", color = Color.White.copy(alpha = 0.65f), fontSize = SakuSp.Label)
            Text(
                rupiah(saved),
                color = Color.White,
                fontSize = SakuSp.TitleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "dari ${rupiah(targetTotal)}",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = SakuSp.Caption
            )
            Text(
                "$reachedCount dari ${goals.size} goal tercapai",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = SakuSp.Caption
            )
        }
    }
}

private data class CategoryStyle(val icon: ImageVector, val tint: Color, val soft: Color)

private fun categoryStyle(category: String): CategoryStyle = when (category) {
    "Darurat" -> CategoryStyle(Icons.Filled.Shield, Red, RedSoft)
    "Liburan" -> CategoryStyle(Icons.Filled.Flight, Accent, AccentSoft)
    "Gadget" -> CategoryStyle(Icons.Filled.PhoneAndroid, Credit, GoldSoft)
    "Kendaraan" -> CategoryStyle(Icons.Filled.DirectionsCar, GreenDeep, GreenSoft)
    "Rumah" -> CategoryStyle(Icons.Filled.Home, Accent, AccentSoft)
    "Pendidikan" -> CategoryStyle(Icons.Filled.School, Credit, GoldSoft)
    else -> CategoryStyle(Icons.Filled.Savings, Ink, Paper)
}

@Composable
private fun GoalCard(
    goal: InvestmentEntity,
    schedules: List<ScheduledInvestmentEntity>,
    accountName: (String) -> String,
    onContribute: () -> Unit,
    onWithdraw: () -> Unit,
    onSchedule: () -> Unit,
    onToggleSchedule: (ScheduledInvestmentEntity, Boolean) -> Unit,
    onDeleteSchedule: (ScheduledInvestmentEntity) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val style = categoryStyle(goal.category)
    val target = goal.target ?: 0L
    val done = goal.reached()
    val fraction = if (target > 0) (goal.value.toFloat() / target).coerceIn(0f, 1f) else 0f
    val remaining = (target - goal.value).coerceAtLeast(0L)
    val deadline = goal.deadlineMillis
    val daysLeft = deadline?.let { daysUntilDue(it) }
    val perMonth = if (!done && daysLeft != null && daysLeft > 0) {
        remaining / max(1, ceil(daysLeft / 30.0).toInt())
    } else null
    var menuOpen by remember(goal.id) { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                fraction = fraction,
                diameter = 76.dp,
                stroke = 8.dp,
                color = if (done) Green else Accent,
                track = style.soft
            ) {
                Icon(style.icon, null, tint = style.tint, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    goal.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = SakuSp.BodyLarge,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(
                        goal.category.ifBlank { "Lainnya" },
                        deadline?.let { "s.d. ${formatDate(it)}" }
                    ).joinToString(" · "),
                    color = Muted,
                    fontSize = SakuSp.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(rupiah(goal.value), fontSize = SakuSp.Title, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1)
                Text("dari ${rupiah(target)}", color = Muted, fontSize = SakuSp.Caption)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box {
                    Box(
                        Modifier.touchTarget().size(34.dp).clip(CircleShape).clickable { menuOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.MoreVert, "Opsi tujuan ${goal.name}", tint = Muted, modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Ubah goal") }, onClick = { menuOpen = false; onEdit() })
                        DropdownMenuItem(text = { Text("Atur setor otomatis") }, onClick = { menuOpen = false; onSchedule() })
                        DropdownMenuItem(
                            text = { Text("Hapus & kembalikan dana", color = Red) },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    }
                }
                PillTag(
                    if (done) "Tercapai" else "${(fraction * 100).toInt()}%",
                    fg = if (done) GreenDeep else Accent,
                    bg = if (done) GreenSoft else AccentSoft
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        if (done) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = GreenDeep, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Target tabungan sudah terpenuhi.", color = GreenDeep, fontSize = SakuSp.Caption, fontWeight = FontWeight.Medium)
            }
        } else {
            Text(
                buildString {
                    append("Kurang ${rupiah(remaining)}")
                    if (perMonth != null) append(" · ±${rupiah(perMonth)}/bulan")
                },
                color = Muted,
                fontSize = SakuSp.Caption
            )
            if (deadline != null) {
                Text(
                    if (daysLeft != null && daysLeft < 0) "Tenggat sudah lewat (${dueInLabel(deadline)})" else dueInLabel(deadline),
                    color = when {
                        daysLeft != null && daysLeft < 0 -> Red
                        daysLeft != null && daysLeft <= 30 -> Credit
                        else -> Muted
                    },
                    fontSize = SakuSp.Caption,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionButton(
                label = "Nabung",
                icon = Icons.Filled.Add,
                filled = true,
                modifier = Modifier.weight(1.4f),
                onClick = onContribute
            )
            ActionButton(
                label = "Ambil",
                filled = false,
                enabled = goal.value > 0,
                modifier = Modifier.weight(1f),
                onClick = onWithdraw
            )
        }

        if (schedules.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            schedules.forEach { s ->
                ScheduleRow(
                    title = "Setor otomatis",
                    schedule = s,
                    accountName = accountName,
                    card = false,
                    onToggle = { onToggleSchedule(s, it) },
                    onDelete = { onDeleteSchedule(s) }
                )
            }
        }
    }
}

@Composable
private fun ScheduleRow(
    title: String,
    schedule: ScheduledInvestmentEntity,
    accountName: (String) -> String,
    card: Boolean,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (card) 18.dp else 14.dp))
            .background(if (card) CardBg else Paper)
            .padding(horizontal = 12.dp, vertical = if (card) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (card) AccentSoft else CardBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Schedule, null, tint = Accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                fontSize = SakuSp.Label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${rupiah(schedule.amount)} tiap ${dayNames.getOrElse(schedule.dayOfWeek) { "?" }} · dari ${accountName(schedule.accountId)}",
                color = Muted,
                fontSize = SakuSp.Caption,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (schedule.lastRunMillis != null) {
                Text("Terakhir ${formatDate(schedule.lastRunMillis)}", color = Muted, fontSize = SakuSp.Caption)
            }
        }
        Switch(checked = schedule.enabled, onCheckedChange = onToggle, colors = inkSwitchColors())
        Icon(
            Icons.Outlined.Delete,
            contentDescription = "Hapus jadwal",
            tint = Red,
            modifier = Modifier
                .padding(start = 4.dp)
                .touchTarget().size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onDelete)
                .padding(8.dp)
        )
    }
    if (!card) Spacer(Modifier.height(6.dp))
}

@Composable
private fun ActionButton(
    label: String,
    icon: ImageVector? = null,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bg = if (filled) Ink else Paper
    val fg = if (filled) Color.White else if (enabled) Ink else Muted
    Row(
        modifier
            .touchTarget().heightIn(min = 42.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, color = fg, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PillTag(text: String, fg: Color, bg: Color) {
    Text(
        text,
        color = fg,
        fontSize = SakuSp.Caption,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
private fun ThinProgress(
    fraction: Float,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height))
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(height))
                .background(color)
        )
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(CardBg)
            .padding(24.dp)
    ) {
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Ink),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = SakuSp.TitleLarge, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(body, fontSize = SakuSp.Label, color = Muted, lineHeight = 19.sp)
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Ink)
                .clickable(onClick = onAction)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(action, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = SakuSp.Body)
        }
    }
}
