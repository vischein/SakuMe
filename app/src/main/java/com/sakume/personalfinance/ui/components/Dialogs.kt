package com.sakume.personalfinance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.CategoryEntity
import com.sakume.personalfinance.ui.categoryIconVector
import com.sakume.personalfinance.data.SecureCrypto
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Paper
import com.sakume.personalfinance.ui.theme.Red
import com.sakume.personalfinance.ui.theme.CancelBg
import com.sakume.personalfinance.data.MoneyFormat
import com.sakume.personalfinance.ui.theme.SakuSp
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

private val FieldBg = Color(0xFFFFFFFF)

fun formatRibuan(digits: String): String {
    if (digits.isEmpty()) return ""
    val n = digits.toLongOrNull() ?: return digits
    return MoneyFormat.plain(n)
}

fun digitsOnly(s: String): String = s.filter { it.isDigit() }

private object BlockSheetDragConnection : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppBottomSheet(
    onDismiss: () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isForm = footer != null
    val dragHandle: (@Composable () -> Unit)? = if (isForm) null else ({ BottomSheetDefaults.DragHandle() })
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        dragHandle = dragHandle,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Paper
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (isForm) Spacer(Modifier.height(20.dp))
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .then(if (isForm) Modifier.nestedScroll(BlockSheetDragConnection) else Modifier)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = if (isForm) 8.dp else 24.dp)
            ) {
                content()
            }
            if (footer != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp, bottom = 16.dp)
                ) {
                    footer()
                }
            }
        }
    }
}

private const val AUTO_ZEROS = 3
private const val AUTO_ZEROS_STR = "000"

@Composable
private fun moneyFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = FieldBg,
    unfocusedContainerColor = FieldBg,
    disabledContainerColor = FieldBg,
    errorContainerColor = FieldBg,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent
)

@Composable
private fun PlainMoneyField(value: String, onValueChange: (String) -> Unit, label: String, errorText: String? = null) {
    val displayText = formatRibuan(digitsOnly(value))
    TextField(
        value = TextFieldValue(displayText, TextRange(displayText.length)),
        onValueChange = { incoming -> onValueChange(digitsOnly(incoming.text).trimStart('0')) },
        label = { Text(label) },
        singleLine = true,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = moneyFieldColors()
    )
}

@Composable
private fun AutoZeroMoneyField(value: String, onValueChange: (String) -> Unit, label: String, errorText: String? = null) {
    val digits = digitsOnly(value)
    var auto by remember { mutableStateOf(digits.isEmpty()) }
    val active = auto && (digits.isEmpty() || (digits.length > AUTO_ZEROS && digits.endsWith(AUTO_ZEROS_STR)))

    val tfv: TextFieldValue = if (active && digits.isNotEmpty()) {
        val typedLen = digits.length - AUTO_ZEROS
        val formatted = formatRibuan(digits)
        var seen = 0
        var cut = formatted.length
        for (i in formatted.indices) {
            if (formatted[i].isDigit()) seen++
            if (seen == typedLen) { cut = i + 1; break }
        }
        val text = buildAnnotatedString {
            append(formatted.substring(0, cut))
            withStyle(SpanStyle(color = Muted.copy(alpha = 0.55f))) { append(formatted.substring(cut)) }
        }
        TextFieldValue(text, TextRange(cut))
    } else {
        val shown = formatRibuan(digits)
        TextFieldValue(shown, TextRange(shown.length))
    }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextField(
            value = tfv,
            onValueChange = { incoming ->
                val inDigits = digitsOnly(incoming.text)
                if (active) {
                    when {
                        digits.isEmpty() -> {
                            val typed = inDigits.trimStart('0')
                            auto = true
                            onValueChange(if (typed.isEmpty()) "" else typed + AUTO_ZEROS_STR)
                        }
                        inDigits.length < digits.length -> {
                            auto = false
                            onValueChange(digits.dropLast(AUTO_ZEROS))
                        }
                        inDigits == digits -> Unit
                        else -> {
                            val typed = inDigits.dropLast(AUTO_ZEROS).trimStart('0')
                            onValueChange(if (typed.isEmpty()) "" else typed + AUTO_ZEROS_STR)
                        }
                    }
                } else {
                    val manual = inDigits.trimStart('0')
                    if (manual.isEmpty()) auto = true 
                    onValueChange(manual)
                }
            },
            label = { Text(label) },
            singleLine = true,
            isError = errorText != null,
            supportingText = errorText?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = moneyFieldColors()
        )
    }
}

@Composable
internal fun SheetField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isMoney: Boolean = false,
    autoThousand: Boolean = false,
    singleLine: Boolean = true,
    errorText: String? = null
) {
    if (isMoney) {
        if (autoThousand) {
            AutoZeroMoneyField(value, onValueChange, label, errorText)
        } else {
            PlainMoneyField(value, onValueChange, label, errorText)
        }
    } else {
        TextField(
            value = value,
            onValueChange = { onValueChange(it.replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase() else c.toString() }.let { s ->
                buildString {
                    var cap = true
                    s.forEach { ch ->
                        when {
                            ch.isWhitespace() -> { append(ch); cap = true }
                            cap && ch.isLetter() -> { append(ch.uppercaseChar()); cap = false }
                            else -> append(ch)
                        }
                    }
                }
            }) },
            label = { Text(label) },
            singleLine = singleLine,
            isError = errorText != null,
            supportingText = errorText?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = moneyFieldColors()
        )
    }
}

@Composable
internal fun SheetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    destructive: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val bg = when {
        destructive -> Red
        primary -> Ink
        else -> CancelBg
    }
    val fg = when {
        primary || destructive -> Color.White
        else -> Ink
    }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = if (loading) bg else CancelBg,
            disabledContentColor = if (loading) fg else Muted
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(color = fg, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(text, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Stable
internal class FormSubmit(private val scope: CoroutineScope) {
    var submitting by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    fun run(action: suspend () -> String?, onSuccess: () -> Unit) {
        if (submitting) return
        submitting = true
        error = null
        scope.launch {
            val result = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Terjadi kesalahan"
            }
            submitting = false
            if (result == null) onSuccess() else error = result
        }
    }
}

@Composable
internal fun rememberFormSubmit(): FormSubmit {
    val scope = rememberCoroutineScope()
    return remember(scope) { FormSubmit(scope) }
}

@Composable
internal fun SubmitErrorText(message: String?) {
    if (message == null) return
    Spacer(Modifier.height(10.dp))
    Text(
        message,
        color = Red,
        fontSize = SakuSp.Label,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

private fun moneyError(digits: String, touched: Boolean): String? =
    if (touched && (digits.toLongOrNull() ?: 0L) <= 0L) "Nominal harus lebih dari nol" else null

private const val CATEGORY_COLLAPSED_LIMIT = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryGrid(
    choices: List<CategoryEntity>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    if (choices.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val collapsible = choices.size > CATEGORY_COLLAPSED_LIMIT + 1
    val showAll = expanded || !collapsible
    val visible = if (showAll) {
        choices
    } else {
        val head = choices.take(CATEGORY_COLLAPSED_LIMIT)
        val selected = choices.firstOrNull { it.id == selectedId }
        if (selected == null || selected in head) head else head.dropLast(1) + selected
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Kategori", color = Muted, fontSize = SakuSp.Caption)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            visible.forEach { c ->
                CategoryChip(
                    category = c,
                    selected = c.id == selectedId,
                    onClick = {
                        onSelect(c.id)
                        expanded = false
                    }
                )
            }
            if (collapsible) {
                CategoryToggleChip(
                    label = if (expanded) "Ringkas" else "+${choices.size - visible.size}",
                    onClick = { expanded = !expanded }
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(category: CategoryEntity, selected: Boolean, onClick: () -> Unit) {
    val fg = if (selected) Color.White else Ink
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) Ink else Color.White)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(categoryIconVector(category.icon), contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = category.name,
            color = fg,
            fontSize = SakuSp.Label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CategoryToggleChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(CancelBg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Muted, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun rememberSavedInt(vararg inputs: Any?, init: () -> Int): MutableIntState =
    rememberSaveable(
        *inputs,
        saver = Saver<MutableIntState, Int>(save = { it.intValue }, restore = { mutableIntStateOf(it) })
    ) { mutableIntStateOf(init()) }

@Composable
fun CashTransferDialog(
    accounts: List<AccountEntity>,
    isCash: (AccountEntity) -> Boolean,
    initialWithdraw: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: suspend (isWithdraw: Boolean, otherAccount: AccountEntity, cashAccount: AccountEntity, amount: Long, note: String) -> String?
) {
    val context = LocalContext.current
    val submit = rememberFormSubmit()
    var amountTouched by rememberSaveable { mutableStateOf(false) }
    val cashAccounts = accounts.filter(isCash)
    val otherAccounts = accounts.filterNot(isCash)

    var isWithdraw by rememberSaveable { mutableStateOf(initialWithdraw) }
    var otherSelected by rememberSaveable { mutableStateOf(otherAccounts.firstOrNull()?.id ?: "") }
    var cashSelected by rememberSaveable { mutableStateOf(cashAccounts.firstOrNull()?.id ?: "") }
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    val otherAccount = otherAccounts.firstOrNull { it.id == otherSelected } ?: otherAccounts.firstOrNull()
    val cashAccount = cashAccounts.firstOrNull { it.id == cashSelected } ?: cashAccounts.firstOrNull()

    AppBottomSheet(
        onDismiss = { if (!submit.submitting) onDismiss() },
        footer = {
            SubmitErrorText(submit.error)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false, enabled = !submit.submitting)
                SheetButton(
                    if (isWithdraw) "Tarik" else "Setor",
                    {
                        val amount = amountDigits.toLongOrNull() ?: 0L
                        val other = otherAccount
                        val cash = cashAccount
                        if (other != null && cash != null && amount > 0) {
                            submit.run({ onConfirm(isWithdraw, other, cash, amount, note) }, onDismiss)
                        }
                    },
                    Modifier.weight(1f),
                    primary = true,
                    enabled = otherAccount != null && cashAccount != null && (amountDigits.toLongOrNull() ?: 0L) > 0,
                    loading = submit.submitting
                )
            }
        }
    ) {
        Text(if (isWithdraw) "Tarik tunai" else "Setor tunai", fontWeight = FontWeight.Bold, fontSize = SakuSp.TitleLarge, color = Ink)
        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SegmentedChips(
                options = listOf("Tarik tunai", "Setor tunai"),
                selectedIndex = if (isWithdraw) 0 else 1,
                onSelect = { isWithdraw = it == 0 }
            )
        }
        Spacer(Modifier.height(14.dp))

        if (otherAccounts.isEmpty() || cashAccounts.isEmpty()) {
            Text(
                "Butuh minimal satu rekening tunai dan satu rekening non-tunai untuk ${if (isWithdraw) "tarik" else "setor"} tunai.",
                color = Muted,
                fontSize = SakuSp.Label
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetField(
                    value = amountDigits,
                    onValueChange = { amountDigits = it; amountTouched = true; submit.error = null },
                    label = "Nominal",
                    isMoney = true,
                    autoThousand = true,
                    errorText = moneyError(amountDigits, amountTouched)
                )
                SheetField(value = note, onValueChange = { note = it; submit.error = null }, label = "Catatan (opsional)")

                val cashName = { a: AccountEntity -> if (isCash(a)) "Cash" else a.name }

                Text(if (isWithdraw) "Dari rekening" else "Dari Cash", color = Muted, fontSize = SakuSp.Caption)
                if (isWithdraw) {
                    AccountCardList(otherAccounts, otherAccount?.id ?: "", cashName) { otherSelected = it }
                } else {
                    AccountCardList(cashAccounts, cashAccount?.id ?: "", cashName) { cashSelected = it }
                }

                Text(if (isWithdraw) "Ke Cash" else "Ke rekening", color = Muted, fontSize = SakuSp.Caption)
                if (isWithdraw) {
                    AccountCardList(cashAccounts, cashAccount?.id ?: "", cashName) { cashSelected = it }
                } else {
                    AccountCardList(otherAccounts, otherAccount?.id ?: "", cashName) { otherSelected = it }
                }
            }
        }

    }
}

@Composable
private fun OptionCard(
    primary: String,
    secondary: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBg)
            .then(if (selected) Modifier.border(1.5.dp, Ink, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            primary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = Ink,
            fontSize = SakuSp.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (secondary != null) {
            Spacer(Modifier.width(8.dp))
            Text(secondary, color = Muted, fontSize = SakuSp.Caption, maxLines = 1)
        }
    }
}

@Composable
private fun CardPickerField(
    count: Int,
    selectedIndex: Int,
    primary: (Int) -> String,
    secondary: (Int) -> String? = { null },
    onSelect: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val hasSelection = selectedIndex in 0 until count
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(FieldBg)
                .onSizeChanged { fieldWidthPx = it.width }
                .clickable(enabled = count > 0) { open = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (hasSelection) primary(selectedIndex) else if (count == 0) "Belum ada pilihan" else "Pilih",
                color = if (hasSelection) Ink else Muted,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (hasSelection) {
                secondary(selectedIndex)?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(it, color = Muted, fontSize = SakuSp.Caption, maxLines = 1)
                }
            }
            
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier
                .width(with(density) { fieldWidthPx.toDp() })
                .heightIn(max = 280.dp),
            offset = DpOffset(0.dp, 4.dp),
            shape = RoundedCornerShape(14.dp),
            containerColor = Paper,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (i in 0 until count) {
                    OptionCard(
                        primary = primary(i),
                        secondary = secondary(i),
                        selected = selectedIndex == i,
                        onClick = { 
                            onSelect(i) 
                            open = false
                            }
                    )
                }
            }
        }
    }
}

@Composable
internal fun OptionCardList(
    options: List<String>,
    selectedIndex: Int,
    display: (String) -> String = { it },
    secondary: (String) -> String? = { null },
    onSelect: (Int) -> Unit
) {
    CardPickerField(
        count = options.size,
        selectedIndex = selectedIndex,
        primary = { display(options[it]) },
        secondary = { secondary(options[it]) },
        onSelect = onSelect
    )
}

@Composable
private fun AccountCardList(
    accounts: List<AccountEntity>,
    selectedId: String,
    nameOf: (AccountEntity) -> String = { it.name },
    onSelect: (String) -> Unit
) {
    CardPickerField(
        count = accounts.size,
        selectedIndex = accounts.indexOfFirst { it.id == selectedId },
        primary = { nameOf(accounts[it]) },
        secondary = { rupiah(accounts[it].balance) },
        onSelect = { onSelect(accounts[it].id) }
    )
}

private val scheduleDays = listOf(
    2 to "Senin", 3 to "Selasa", 4 to "Rabu", 5 to "Kamis", 6 to "Jumat", 7 to "Sabtu", 1 to "Minggu"
)

@Composable
fun WeeklyScheduleDialog(
    title: String,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onConfirm: suspend (account: AccountEntity, amount: Long, dayOfWeek: Int) -> String?
) {
    val context = LocalContext.current
    val submit = rememberFormSubmit()
    var amountTouched by rememberSaveable { mutableStateOf(false) }
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var day by rememberSavedInt { 2 }
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }

    AppBottomSheet(
        onDismiss = { if (!submit.submitting) onDismiss() },
        footer = {
            SubmitErrorText(submit.error)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false, enabled = !submit.submitting)
                SheetButton(
                    "Simpan",
                    {
                        val account = accounts.firstOrNull { it.id == selected }
                        if (account != null) {
                            val amount = (amountDigits.toLongOrNull() ?: 0L)
                            submit.run({ onConfirm(account, amount, day) }, onDismiss)
                        }
                    },
                    Modifier.weight(1f),
                    primary = true,
                    enabled = accounts.isNotEmpty() && (amountDigits.toLongOrNull() ?: 0L) > 0,
                    loading = submit.submitting
                )
            }
        }
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.TitleLarge, color = Ink)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetField(
                value = amountDigits,
                onValueChange = { amountDigits = it; amountTouched = true; submit.error = null },
                label = "Nominal per minggu",
                isMoney = true,
                autoThousand = true,
                errorText = moneyError(amountDigits, amountTouched)
            )
            Text("Hari (Senin–Minggu)", color = Muted, fontSize = SakuSp.Caption)
            SegmentedChips(
                options = scheduleDays.map { it.second },
                selectedIndex = scheduleDays.indexOfFirst { it.first == day },
                onSelect = { day = scheduleDays[it].first }
            )
            Text("Dari rekening", color = Muted, fontSize = SakuSp.Caption)
            AccountCardList(accounts, selected) { selected = it }
        }
    }
}

@Composable
fun InvestmentTransferDialog(
    title: String,
    accountLabel: String,
    accounts: List<AccountEntity>,
    infoText: String? = null,
    amountLabel: String = "Nominal",
    feeLabel: String = "Biaya Admin",
    showFee: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: suspend (account: AccountEntity, amount: Long, adminFee: Long) -> String?
) {
    val context = LocalContext.current
    val submit = rememberFormSubmit()
    var amountTouched by rememberSaveable { mutableStateOf(false) }
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var feeDigits by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }

    AppBottomSheet(
        onDismiss = { if (!submit.submitting) onDismiss() },
        footer = {
            SubmitErrorText(submit.error)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false, enabled = !submit.submitting)
                SheetButton(
                    "Simpan",
                    {
                        val account = accounts.firstOrNull { it.id == selected }
                        if (account != null) {
                            val amount = (amountDigits.toLongOrNull() ?: 0L)
                            val fee = if (showFee) feeDigits.toLongOrNull() ?: 0L else 0L
                            submit.run({ onConfirm(account, amount, fee) }, onDismiss)
                        }
                    },
                    Modifier.weight(1f),
                    primary = true,
                    enabled = accounts.isNotEmpty() && (amountDigits.toLongOrNull() ?: 0L) > 0,
                    loading = submit.submitting
                )
            }
        }
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.TitleLarge, color = Ink)
        if (infoText != null) {
            Spacer(Modifier.height(4.dp))
            Text(infoText, color = Muted, fontSize = SakuSp.Caption)
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetField(
                value = amountDigits,
                onValueChange = { amountDigits = it; amountTouched = true; submit.error = null },
                label = amountLabel,
                isMoney = true,
                autoThousand = true,
                errorText = moneyError(amountDigits, amountTouched)
            )
            if (showFee) {
                SheetField(
                    value = feeDigits,
                    onValueChange = { feeDigits = it; submit.error = null },
                    label = feeLabel,
                    isMoney = true,
                    autoThousand = false
                )
            }
            Text(accountLabel, color = Muted, fontSize = SakuSp.Caption)
            AccountCardList(accounts, selected) { selected = it; submit.error = null }
        }
    }
}

@Composable
fun AccountPickerDialog(
    title: String,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSelect: suspend (AccountEntity) -> String?
) {
    val submit = rememberFormSubmit()
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    AppBottomSheet({ if (!submit.submitting) onDismiss() }) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.Title, color = Ink)
        Spacer(Modifier.height(10.dp))
        if (accounts.isEmpty()) {
            Text("Belum ada rekening.", color = Muted)
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(accounts, key = { it.id }) { a ->
                    OptionCard(
                        primary = a.name,
                        secondary = rupiah(a.balance),
                        selected = selected == a.id,
                        onClick = { selected = a.id; submit.error = null }
                    )
                }
            }
        }
        SubmitErrorText(submit.error)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false, enabled = !submit.submitting)
            SheetButton(
                "Pilih",
                { accounts.firstOrNull { it.id == selected }?.let { acc -> submit.run({ onSelect(acc) }, onDismiss) } },
                Modifier.weight(1f),
                primary = true,
                enabled = accounts.isNotEmpty(),
                loading = submit.submitting
            )
        }
    }
}

@Composable
fun DebtPaymentDialog(
    title: String,
    actionLabel: String,
    total: Long,
    paid: Long,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onConfirm: suspend (account: AccountEntity, amount: Long) -> String?
) {
    val submit = rememberFormSubmit()
    var amountTouched by rememberSaveable { mutableStateOf(false) }
    val remaining = (total - paid).coerceAtLeast(0L)
    // Terisi sisa tagihan sejak awal -> field mulai dalam mode manual (angka sebenarnya, tanpa nol otomatis).
    var amountDigits by rememberSaveable { mutableStateOf(if (remaining > 0L) remaining.toString() else "") }
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }

    val amount = amountDigits.toLongOrNull() ?: 0L
    val valid = amount in 1L..remaining && accounts.isNotEmpty()

    AppBottomSheet(
        onDismiss = { if (!submit.submitting) onDismiss() },
        footer = {
            SubmitErrorText(submit.error)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false, enabled = !submit.submitting)
                SheetButton(
                    if (amount == remaining) "Lunasi" else "Simpan",
                    { accounts.firstOrNull { it.id == selected }?.let { acc -> submit.run({ onConfirm(acc, amount) }, onDismiss) } },
                    Modifier.weight(1f),
                    primary = true,
                    enabled = valid,
                    loading = submit.submitting
                )
            }
        }
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.TitleLarge, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "Total ${rupiah(total)}, Terbayar ${rupiah(paid)}, Kurang ${rupiah(remaining)}",
            color = Muted,
            fontSize = SakuSp.Label
        )
        Spacer(Modifier.height(7.dp))
        SheetField(
            value = amountDigits,
            onValueChange = { amountDigits = it; amountTouched = true; submit.error = null },
            label = "Nominal $actionLabel",
            isMoney = true,
            autoThousand = true,
            errorText = if (amount > remaining) "Nominal melebihi sisa (${rupiah(remaining)})"
            else moneyError(amountDigits, amountTouched)
        )
        if (amount in 1L until remaining) {
            Spacer(Modifier.height(6.dp))
            Text("Sisa setelah ini ${rupiah(remaining - amount)}", color = Ink, fontSize = SakuSp.Caption)
        } else if (amount == remaining && remaining > 0L) {
            Spacer(Modifier.height(6.dp))
            Text("Akan ditandai lunas", color = Ink, fontSize = SakuSp.Caption)
        }
        Spacer(Modifier.height(6.dp))
        Text("Rekening", color = Muted, fontSize = SakuSp.Caption)
        Spacer(Modifier.height(4.dp))
        AccountCardList(accounts, selected) { selected = it; submit.error = null }
    }
}

@Composable
fun ConfirmDialog(title: String, confirm: suspend () -> String?, cancel: () -> Unit) {
    val submit = rememberFormSubmit()
    AppBottomSheet({ if (!submit.submitting) cancel() }) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.Title, color = Ink)
        SubmitErrorText(submit.error)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", cancel, Modifier.weight(1f), primary = false, enabled = !submit.submitting)
            SheetButton(
                "Ya, lanjutkan",
                { submit.run({ confirm() }, cancel) },
                Modifier.weight(1f),
                primary = true,
                destructive = true,
                loading = submit.submitting
            )
        }
    }
}

@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.Title, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(message, color = Muted, fontSize = SakuSp.Body)
        Spacer(Modifier.height(16.dp))
        SheetButton("OK", onDismiss, Modifier.fillMaxWidth(), primary = true)
    }
}

@Composable
fun RestoreBackupDialog(
    title: String,
    detail: String,
    canRestore: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.Title, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(detail, color = Muted, fontSize = SakuSp.Body)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
            SheetButton("Pulihkan", onRestore, Modifier.weight(1f), primary = true, destructive = true, enabled = canRestore)
        }
        Spacer(Modifier.height(8.dp))
        SheetButton("Hapus file backup ini", onDelete, Modifier.fillMaxWidth(), primary = false)
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = moneyFieldColors()
    )
}

@Composable
fun BackupPasswordDialog(
    title: String,
    detail: String,
    confirmField: Boolean,
    errorText: String?,
    actionLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (CharArray) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var externalErrorStale by remember(errorText) { mutableStateOf(false) }

    val minLength = SecureCrypto.MIN_PASSWORD_LENGTH
    val tooShort = confirmField && password.isNotEmpty() && password.length < minLength
    val mismatch = confirmField && confirm.isNotEmpty() && confirm != password
    val valid = password.isNotEmpty() &&
        (!confirmField || (password.length >= minLength && confirm == password))

    val inlineError = when {
        tooShort -> "Password minimal $minLength karakter."
        mismatch -> "Konfirmasi password tidak sama."
        !externalErrorStale -> errorText
        else -> null
    }

    AppBottomSheet(
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
                SheetButton(
                    actionLabel,
                    { if (valid) onSubmit(password.toCharArray()) },
                    Modifier.weight(1f),
                    primary = true,
                    enabled = valid
                )
            }
        }
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = SakuSp.Title, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(detail, color = Muted, fontSize = SakuSp.Body)
        if (confirmField) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Password TIDAK bisa dipulihkan atau direset. Kalau lupa, backup berpassword tidak bisa dibuka lagi " +
                    "oleh siapa pun. Catat di tempat yang aman.",
                color = Red, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(14.dp))
        PasswordField(
            value = password,
            onValueChange = { password = it; externalErrorStale = true },
            label = if (confirmField) "Password backup" else "Password",
            visible = visible
        )
        if (confirmField) {
            Spacer(Modifier.height(8.dp))
            PasswordField(
                value = confirm,
                onValueChange = { confirm = it },
                label = "Ulangi password",
                visible = visible
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                if (visible) "Sembunyikan" else "Tampilkan",
                color = Ink, fontSize = SakuSp.Label, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { visible = !visible }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            )
        }
        if (inlineError != null) {
            Text(inlineError, color = Red, fontSize = SakuSp.Caption, fontWeight = FontWeight.SemiBold)
        } else if (confirmField && password.isEmpty()) {
            Text("Minimal $minLength karakter.", color = Muted, fontSize = SakuSp.Caption)
        }
    }
}
