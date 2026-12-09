package com.sakume.personalfinance.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Paper

val LocalBottomBarInset = compositionLocalOf { 0.dp }

private val NavAccent = Ink
private val NavTrack = Color(0xFFFAFAFB)
private val NavTrackBorder = Color(0xFFE4E4E7)
private val NavIdle = Color(0xFFE9E9EC)
private val NavItemSize = 48.dp
private val NavPlusSize = 58.dp

private data class BottomNavItem(
    val key: String,
    val label: String,
    val filled: ImageVector,
    val outlined: ImageVector,
)

private data class QuickAction(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

private val quickActions =
    listOf(
        QuickAction("transaction", "Transaksi", Icons.Filled.Add),
        QuickAction("cash", "Tarik Tunai", Icons.Filled.CallReceived),
        QuickAction("transfer", "Transfer", Icons.Filled.SwapHoriz),
        QuickAction("bill", "Tagihan", Icons.AutoMirrored.Filled.ReceiptLong),
        QuickAction("investment", "Investasi", Icons.AutoMirrored.Filled.TrendingUp),
        QuickAction("goal", "Tabungan", Icons.Filled.Savings),
        QuickAction("debt", "Piutang / Utang", Icons.Filled.SwapVert),
    )

@Composable
fun SakuMeBottomBar(
    selected: String,
    onSelect: (String) -> Unit,
    investSegment: Int = 0,
    onQuickAction: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navItems =
        listOf(
            BottomNavItem("Home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
            BottomNavItem("Analisis", "Analisis", Icons.Filled.Insights, Icons.Outlined.Insights),
            BottomNavItem(
                key = "Bills",
                label = "Bills",
                filled = Icons.AutoMirrored.Filled.ReceiptLong,
                outlined = Icons.AutoMirrored.Outlined.ReceiptLong,
            ),
            when (investSegment) {
                0 -> BottomNavItem("Invest", "Tabungan", Icons.Filled.Savings, Icons.Outlined.Savings)
                1 ->
                    BottomNavItem(
                        "Invest",
                        "Investasi",
                        Icons.AutoMirrored.Filled.TrendingUp,
                        Icons.AutoMirrored.Outlined.TrendingUp,
                    )
                else -> BottomNavItem("Invest", "Piutang", Icons.Filled.SwapVert, Icons.Outlined.SwapVert)
            },
        )
    var menuOpen by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val pillShape = RoundedCornerShape(percent = 50)

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        Row(
            Modifier
                .weight(1f, fill = false)
                .height(NavPlusSize)
                .clip(pillShape)
                .background(NavTrack)
                .padding(6.dp)
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            navItems.forEach { item ->
                val isSelected = selected == item.key
                NavPillItem(
                    item = item,
                    isSelected = isSelected,
                    modifier = if (isSelected) Modifier.weight(1f, fill = false) else Modifier,
                    onClick = { onSelect(item.key) },
                )
            }
        }
        Box(contentAlignment = Alignment.Center) {
            QuickAddButton(open = menuOpen, onToggle = { menuOpen = !menuOpen })
            if (menuOpen) {
                Popup(
                    alignment = Alignment.BottomEnd,
                    offset = IntOffset(0, -with(density) { (NavPlusSize + 10.dp).roundToPx() }),
                    onDismissRequest = { menuOpen = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    QuickMenu { key ->
                        menuOpen = false
                        onQuickAction(key)
                    }
                }
            }
        }
    }
}

@Composable
private fun NavPillItem(
    item: BottomNavItem,
    isSelected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (isSelected) NavAccent else NavIdle, label = "navItemBg")
    val fg by animateColorAsState(if (isSelected) Color.White else Ink.copy(alpha = 0.72f), label = "navItemFg")
    Row(
        modifier
            .height(NavItemSize)
            .then(if (isSelected) Modifier else Modifier.width(NavItemSize))
            .clip(CircleShape)
            .background(bg)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (isSelected) 14.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (isSelected) item.filled else item.outlined,
            contentDescription = if (isSelected) null else item.label,
            tint = fg,
            modifier = Modifier.size(22.dp),
        )
        AnimatedVisibility(
            visible = isSelected,
            enter = fadeIn(tween(150)) + expandHorizontally(),
            exit = fadeOut(tween(100)) + shrinkHorizontally(),
        ) {
            Text(
                text = item.label,
                color = fg,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun QuickAddButton(
    open: Boolean,
    onToggle: () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (open) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "plusRotation",
    )
    Box(
        Modifier
            .size(NavPlusSize)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = NavAccent.copy(alpha = 0.25f),
                spotColor = NavAccent.copy(alpha = 0.40f),
            ).clip(CircleShape)
            .background(NavAccent)
            .clickable(
                onClickLabel = if (open) "Tutup menu tambah" else "Buka menu tambah",
                role = Role.Button,
                onClick = onToggle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = "Tambah",
            tint = Color.White,
            modifier =
                Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = rotation },
        )
    }
}

@Composable
private fun QuickMenu(onPick: (String) -> Unit) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    val shape = RoundedCornerShape(24.dp)
    AnimatedVisibility(
        visibleState = state,
        enter =
            fadeIn(tween(160)) +
                scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(0.5f, 1f),
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
                ) +
                slideInVertically(tween(200)) { it / 8 },
    ) {
        Column(
            Modifier
                .width(312.dp)
                .clip(shape)
                .background(CardBg)
                .border(1.dp, Ink.copy(alpha = 0.10f), shape)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickActions.chunked(2).forEach { pair ->
                val isSingleItem = pair.size == 1
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isSingleItem) Arrangement.Center else Arrangement.spacedBy(8.dp)) {
                    pair.forEach { action ->
                        QuickTile(action, Modifier.weight(1f), isSingleItem = isSingleItem) { onPick(action.key) }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    action: QuickAction,
    modifier: Modifier,
    isSingleItem: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .height(54.dp)
            .clip(shape)
            .background(Paper)
            .clickable(onClickLabel = "Tambah ${action.label}", role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isSingleItem) Arrangement.Center else Arrangement.Start,
    ) {
        Box(
            Modifier.size(32.dp).background(NavAccent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            action.label,
            color = Ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
