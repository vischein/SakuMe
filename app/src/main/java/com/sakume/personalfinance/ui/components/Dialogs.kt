package com.sakume.personalfinance.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.DatePicker as MaterialDatePicker
import androidx.compose.material3.DatePickerDialog as MaterialDatePickerDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.data.CategoryEntity
import com.sakume.personalfinance.data.CategoryIds
import com.sakume.personalfinance.ui.categoryColor
import com.sakume.personalfinance.ui.categoryIconVector
import com.sakume.personalfinance.data.SecureCrypto
import com.sakume.personalfinance.ui.AppPrefs
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.theme.Accent
import com.sakume.personalfinance.ui.theme.CardBg
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.Paper
import com.sakume.personalfinance.ui.theme.Red
import com.sakume.personalfinance.ui.theme.CancelBg
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

private val FieldBg = Color(0xFFFFFFFF)

fun formatRibuan(digits: String): String {
    if (digits.isEmpty()) return ""
    val n = digits.toLongOrNull() ?: return digits
    return NumberFormat.getInstance(Locale("id", "ID")).format(n)
}

fun digitsOnly(s: String): String = s.filter { it.isDigit() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBottomSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Paper
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            content()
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
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent
)

@Composable
private fun PlainMoneyField(value: String, onValueChange: (String) -> Unit, label: String) {
    val displayText = formatRibuan(digitsOnly(value))
    TextField(
        value = TextFieldValue(displayText, TextRange(displayText.length)),
        onValueChange = { incoming -> onValueChange(digitsOnly(incoming.text).trimStart('0')) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = moneyFieldColors()
    )
}

@Composable
private fun AutoZeroMoneyField(value: String, onValueChange: (String) -> Unit, label: String) {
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
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = moneyFieldColors()
        )
    }
}

@Composable
private fun SheetField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isMoney: Boolean = false,
    autoThousand: Boolean = false,
    singleLine: Boolean = true
) {
    if (isMoney) {
        if (autoThousand) {
            AutoZeroMoneyField(value, onValueChange, label)
        } else {
            PlainMoneyField(value, onValueChange, label)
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
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = FieldBg,
                unfocusedContainerColor = FieldBg,
                disabledContainerColor = FieldBg,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SheetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    destructive: Boolean = false,
    enabled: Boolean = true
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
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = CancelBg,
            disabledContentColor = Muted
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun CategoryGrid(
    choices: List<CategoryEntity>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    if (choices.isEmpty()) return
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var selectedLeft by remember { mutableIntStateOf(-1) }
    var selectedWidth by remember { mutableIntStateOf(0) }
    val topRow = choices.filterIndexed { i, _ -> i % 2 == 0 }
    val bottomRow = choices.filterIndexed { i, _ -> i % 2 == 1 }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val viewportPx = with(density) { maxWidth.roundToPx() }
        LaunchedEffect(selectedId, selectedLeft, selectedWidth, viewportPx) {
            if (selectedLeft < 0) return@LaunchedEffect
            val target = (selectedLeft + selectedWidth / 2 - viewportPx / 2).coerceAtLeast(0)
            scroll.animateScrollTo(target)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(CancelBg)
                .horizontalScroll(scroll)
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(topRow, bottomRow).forEach { rowChoices ->
                if (rowChoices.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowChoices.forEach { c ->
                            CategoryChip(
                                category = c,
                                selected = c.id == selectedId,
                                onClick = { onSelect(c.id) },
                                onSelectedPlaced = { left, width ->
                                    selectedLeft = left
                                    selectedWidth = width
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    category: CategoryEntity,
    selected: Boolean,
    onClick: () -> Unit,
    onSelectedPlaced: (Int, Int) -> Unit
) {
    val fg = if (selected) Ink else Muted
    Row(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color.White else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .onGloballyPositioned {
                if (selected) onSelectedPlaced(it.positionInParent().x.toInt(), it.size.width)
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(categoryIconVector(category.icon), contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = category.name,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val StringListSaver = listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() }
)

@Composable
private fun rememberSavedInt(vararg inputs: Any?, init: () -> Int): MutableIntState =
    rememberSaveable(
        *inputs,
        saver = Saver<MutableIntState, Int>(save = { it.intValue }, restore = { mutableIntStateOf(it) })
    ) { mutableIntStateOf(init()) }

@Composable
private fun rememberSavedLong(vararg inputs: Any?, init: () -> Long): MutableLongState =
    rememberSaveable(
        *inputs,
        saver = Saver<MutableLongState, Long>(save = { it.longValue }, restore = { mutableLongStateOf(it) })
    ) { mutableLongStateOf(init()) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormDialog(
    title: String,
    fields: List<String>,
    options: List<String>,
    optionLabel: String = "Pilihan",
    optionDisplay: (String) -> String = { it },
    optionsAsChips: Boolean = false,
    optionBeforeField: Int = -1,
    extraOptions: List<String> = emptyList(),
    extraOptionLabel: String = "Pilihan tambahan",
    tertiaryOptions: List<String> = emptyList(),
    tertiaryOptionLabel: String = "Pilihan lain",
    tertiaryDisplay: (String) -> String = { it },
    optionSecondary: (String) -> String? = { null },
    extraOptionSecondary: (String) -> String? = { null },
    tertiaryOptionSecondary: (String) -> String? = { null },
    initialOptionIndex: Int = 0,
    initialExtraIndex: Int = 0,
    initialTertiaryIndex: Int = 0,
    moneyFields: Set<Int> = emptySet(),
    manualMoneyFields: Set<Int> = emptySet(),
    fieldSuggestions: Map<Int, List<String>> = emptyMap(),
    requiredFields: Set<Int> = emptySet(),
    includeDueDate: Boolean = false,
    dueDateLabel: String = "Tanggal jatuh tempo",
    dueDateOptional: Boolean = false,
    initialDueDateMillis: Long? = null,
    includeTransactionDate: Boolean = false,
    initialTransactionDateMillis: Long? = null,
    initialValues: List<String> = emptyList(),
    categoryOptionsFor: ((String) -> List<CategoryEntity>)? = null,
    initialCategoryId: String? = null,
    categoryAfterField: Int = 0,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var pickedCategoryId by rememberSaveable(title) { mutableStateOf(initialCategoryId) }
    val values = rememberSaveable(title, saver = StringListSaver) {
        mutableStateListOf<String>().apply {
            fields.indices.forEach { i -> add(initialValues.getOrElse(i) { "" }) }
        }
    }
    var selectedOpt by rememberSavedInt(title) { initialOptionIndex.coerceIn(0, maxOf(options.lastIndex, 0)) }
    var selectedExtra by rememberSavedInt(title) { initialExtraIndex.coerceIn(0, maxOf(extraOptions.lastIndex, 0)) }
    var selectedTertiary by rememberSavedInt(title) {
        if (tertiaryOptions.isEmpty()) 0 else initialTertiaryIndex.coerceIn(0, tertiaryOptions.lastIndex)
    }
    var expandedSuggestion by remember { mutableStateOf(-1) }
    var dueDateMillis by rememberSaveable(title) {
        val cal = Calendar.getInstance().apply {
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf<Long?>(initialDueDateMillis ?: if (dueDateOptional) null else cal.timeInMillis)
    }
    val context = LocalContext.current
    val initialTxDate = initialTransactionDateMillis ?: System.currentTimeMillis()
    var transactionDateMillis by rememberSavedLong(title) { initialTxDate }
    val hasCustomInitialTransactionDate = remember(title) {
        initialTransactionDateMillis?.let { initial ->
            val initialCalendar = Calendar.getInstance().apply { timeInMillis = initial }
            val todayCalendar = Calendar.getInstance()
            initialCalendar.get(Calendar.YEAR) != todayCalendar.get(Calendar.YEAR) ||
                initialCalendar.get(Calendar.DAY_OF_YEAR) != todayCalendar.get(Calendar.DAY_OF_YEAR) ||
                initialCalendar.get(Calendar.HOUR_OF_DAY) != 0 ||
                initialCalendar.get(Calendar.MINUTE) != 0
        } ?: false
    }
    var showTransactionDateOptions by rememberSaveable(title) {
        mutableStateOf(hasCustomInitialTransactionDate)
    }
    var showTransactionDatePicker by remember { mutableStateOf(false) }
    var includeTransactionTime by rememberSaveable(title) {
        mutableStateOf(initialTransactionDateMillis?.let {
            val c = Calendar.getInstance().apply { timeInMillis = it }
            c.get(Calendar.HOUR_OF_DAY) != 0 || c.get(Calendar.MINUTE) != 0
        } ?: false)
    }
    var transactionHour by rememberSavedInt(title) {
        Calendar.getInstance().apply { timeInMillis = initialTxDate }.get(Calendar.HOUR_OF_DAY)
    }
    var transactionMinute by rememberSavedInt(title) {
        Calendar.getInstance().apply { timeInMillis = initialTxDate }.get(Calendar.MINUTE)
    }
    val pickerInitialDateMillis = remember(title) {
        val local = Calendar.getInstance().apply { timeInMillis = transactionDateMillis }
        Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val transactionDateState = rememberDatePickerState(initialSelectedDateMillis = pickerInitialDateMillis)

    val hasCustomTransactionDate = remember(
        transactionDateMillis,
        includeTransactionTime,
        transactionHour,
        transactionMinute
    ) {
        val selectedCal = Calendar.getInstance().apply { timeInMillis = transactionDateMillis }
        val todayCal = Calendar.getInstance()
        val isDifferentDay = selectedCal.get(Calendar.YEAR) != todayCal.get(Calendar.YEAR) ||
            selectedCal.get(Calendar.DAY_OF_YEAR) != todayCal.get(Calendar.DAY_OF_YEAR)
        isDifferentDay || includeTransactionTime
    }

    fun formatDue(ms: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        val months = arrayOf("Jan","Feb","Mar","Apr","Mei","Jun","Jul","Agu","Sep","Okt","Nov","Des")
        return "%02d %s %d".format(c.get(Calendar.DAY_OF_MONTH), months[c.get(Calendar.MONTH)], c.get(Calendar.YEAR))
    }

    fun formatCompactTxDate(ms: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        val months = arrayOf("Jan","Feb","Mar","Apr","Mei","Jun","Jul","Agu","Sep","Okt","Nov","Des")
        val datePart = "%02d %s".format(c.get(Calendar.DAY_OF_MONTH), months[c.get(Calendar.MONTH)])
        return if (includeTransactionTime) {
            "$datePart · %02d:%02d".format(transactionHour, transactionMinute)
        } else {
            datePart
        }
    }

    val categoryChoices = categoryOptionsFor
        ?.invoke(options.getOrElse(selectedOpt) { options.firstOrNull().orEmpty() })
        .orEmpty()
        .sortedBy { it.sortOrder }
    val effectiveCategoryId: String? =
        pickedCategoryId?.takeIf { id -> categoryChoices.any { it.id == id } }

    val optionsBlock: @Composable () -> Unit = {
        if (options.isNotEmpty()) {
            if (optionLabel.isNotBlank()) {
                Text(optionLabel, color = Muted, fontSize = 12.sp)
            }
            val isTenor = optionLabel.contains("Tenor", ignoreCase = true)
            val useChips = optionsAsChips || isTenor || (
                options.size <= 3 &&
                    !optionLabel.contains("rekening", ignoreCase = true) &&
                    !optionLabel.contains("Dari", ignoreCase = true) &&
                    !optionLabel.contains("Ke ", ignoreCase = true)
                )
            if (useChips) {
                SegmentedChips(
                    options = options.map(optionDisplay),
                    selectedIndex = selectedOpt,
                    onSelect = { selectedOpt = it }
                )
            } else {
                OptionCardList(options, selectedOpt, optionDisplay, optionSecondary) { selectedOpt = it }
            }
        }
    }

    AppBottomSheet(onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (includeTransactionDate) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = when {
                        showTransactionDateOptions -> "Selesai"
                        hasCustomTransactionDate -> formatCompactTxDate(transactionDateMillis)
                        else -> "Atur tanggal"
                    },
                    color = Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showTransactionDateOptions = !showTransactionDateOptions }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        if (includeTransactionDate && showTransactionDateOptions) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
            ) {
                Text(
                    text = formatDue(transactionDateMillis),
                    color = Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(FieldBg)
                        .clickable { showTransactionDatePicker = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                Text(
                    text = if (includeTransactionTime) {
                        "%02d:%02d".format(transactionHour, transactionMinute)
                    } else {
                        "+ Jam"
                    },
                    color = Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(FieldBg)
                        .clickable {
                            if (!includeTransactionTime) {
                                val now = Calendar.getInstance()
                                transactionHour = now.get(Calendar.HOUR_OF_DAY)
                                transactionMinute = now.get(Calendar.MINUTE)
                                includeTransactionTime = true
                            }
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    transactionHour = hour
                                    transactionMinute = minute
                                },
                                transactionHour,
                                transactionMinute,
                                true
                            ).show()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                if (includeTransactionTime) {
                    Text(
                        text = "×",
                        color = Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                includeTransactionTime = false
                                transactionHour = 0
                                transactionMinute = 0
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fields.forEachIndexed { i, field ->
                if (optionBeforeField == i) optionsBlock()
                val suggestions = fieldSuggestions[i].orEmpty()
                if (suggestions.isNotEmpty() && !(i in moneyFields || field.contains("Nominal", true) || field.contains("Saldo", true) || field.contains("Target", true))) {
                    Box {
                        SheetField(
                            value = values[i],
                            onValueChange = { values[i] = it },
                            label = field,
                            isMoney = false
                        )
                    }
                    val shown = suggestions.take(12)
                    SegmentedChips(
                        options = shown,
                        selectedIndex = shown.indexOfFirst { it.equals(values[i], ignoreCase = true) },
                        onSelect = { values[i] = shown[it] }
                    )
                } else {
                    val money = i in moneyFields || field.contains("Nominal", true) || field.contains("Saldo", true) || field.contains("Target", true)
                    val autoZeros = money &&
                        field.contains("Nominal", ignoreCase = true) &&
                        !field.contains("Total", ignoreCase = true)
                    SheetField(
                        value = values[i],
                        onValueChange = { values[i] = it },
                        label = field,
                        isMoney = money,
                        autoThousand = autoZeros
                    )
                }
                if (categoryOptionsFor != null && i == categoryAfterField) {
                    CategoryGrid(categoryChoices, effectiveCategoryId) { pickedCategoryId = it }
                }
                if (includeDueDate && i == minOf(1, fields.lastIndex)) {
                    Text(dueDateLabel, color = Muted, fontSize = 12.sp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(FieldBg)
                            .clickable {
                                val c = Calendar.getInstance().apply { timeInMillis = dueDateMillis ?: System.currentTimeMillis() }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        dueDateMillis = Calendar.getInstance().apply {
                                            set(y, m, d, 0, 0, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                    },
                                    c.get(Calendar.YEAR),
                                    c.get(Calendar.MONTH),
                                    c.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val due = dueDateMillis
                        Column {
                            Text(
                                if (due != null) formatDue(due) else "Tidak diatur",
                                color = if (due != null) Ink else Muted,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                if (dueDateOptional) "Ketuk untuk pilih tanggal (opsional)" else "Ketuk untuk pilih tanggal",
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (dueDateOptional && due != null) {
                                Text(
                                    "Hapus",
                                    color = Muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { dueDateMillis = null }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text("📅", fontSize = 18.sp)
                        }
                    }
                }
            }
            if (optionBeforeField !in fields.indices) optionsBlock()
            if (categoryOptionsFor != null && categoryAfterField !in fields.indices) {
                CategoryGrid(categoryChoices, effectiveCategoryId) { pickedCategoryId = it }
            }
            if (extraOptions.isNotEmpty()) {
                Text(extraOptionLabel, color = Muted, fontSize = 12.sp)
                OptionCardList(extraOptions, selectedExtra, secondary = extraOptionSecondary) { selectedExtra = it }
            }
            if (tertiaryOptions.isNotEmpty()) {
                Text(tertiaryOptionLabel, color = Muted, fontSize = 12.sp)
                OptionCardList(tertiaryOptions, selectedTertiary, tertiaryDisplay, tertiaryOptionSecondary) { selectedTertiary = it }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
            SheetButton("Simpan", {
                val result = values.toMutableList()
                if (includeDueDate) result.add(dueDateMillis?.toString().orEmpty())
                if (includeTransactionDate) {
                    val timeSource = Calendar.getInstance().apply {
                        timeInMillis = initialTransactionDateMillis ?: System.currentTimeMillis()
                    }
                    val date = Calendar.getInstance().apply {
                        timeInMillis = transactionDateMillis
                        if (includeTransactionTime) {
                            set(Calendar.HOUR_OF_DAY, transactionHour)
                            set(Calendar.MINUTE, transactionMinute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        } else {
                            set(Calendar.HOUR_OF_DAY, timeSource.get(Calendar.HOUR_OF_DAY))
                            set(Calendar.MINUTE, timeSource.get(Calendar.MINUTE))
                            set(Calendar.SECOND, timeSource.get(Calendar.SECOND))
                            set(Calendar.MILLISECOND, timeSource.get(Calendar.MILLISECOND))
                        }
                    }.timeInMillis
                    result.add(date.toString())
                }
                if (options.isNotEmpty()) result.add(options.getOrElse(selectedOpt) { options.first() })
                if (extraOptions.isNotEmpty()) result.add(extraOptions.getOrElse(selectedExtra) { extraOptions.first() })
                if (tertiaryOptions.isNotEmpty()) result.add(tertiaryOptions.getOrElse(selectedTertiary) { tertiaryOptions.first() })
                if (categoryOptionsFor != null) result.add(effectiveCategoryId.orEmpty())
                onSave(result)
            }, Modifier.weight(1f), primary = true,
                enabled = requiredFields.all { values[it].isNotBlank() } &&
                    (categoryOptionsFor == null || effectiveCategoryId != null))
        }
    }

    if (includeTransactionDate && showTransactionDatePicker) {
        MaterialDatePickerDialog(
            onDismissRequest = { showTransactionDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    transactionDateState.selectedDateMillis?.let { selected ->
                        transactionDateMillis = Calendar.getInstance().apply {
                            timeInMillis = selected
                            set(Calendar.HOUR_OF_DAY, if (includeTransactionTime) transactionHour else 0)
                            set(Calendar.MINUTE, if (includeTransactionTime) transactionMinute else 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    }
                    showTransactionDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTransactionDatePicker = false }) { Text("Batal") }
            }
        ) {
            MaterialDatePicker(state = transactionDateState)
        }
    }
}


@Composable
fun CashTransferDialog(
    accounts: List<AccountEntity>,
    isCash: (AccountEntity) -> Boolean,
    initialWithdraw: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (isWithdraw: Boolean, otherAccount: AccountEntity, cashAccount: AccountEntity, amount: Long, note: String) -> Unit
) {
    val context = LocalContext.current
    val cashAccounts = accounts.filter(isCash)
    val otherAccounts = accounts.filterNot(isCash)

    var isWithdraw by rememberSaveable { mutableStateOf(initialWithdraw) }
    var otherSelected by rememberSaveable { mutableStateOf(otherAccounts.firstOrNull()?.id ?: "") }
    var cashSelected by rememberSaveable { mutableStateOf(cashAccounts.firstOrNull()?.id ?: "") }
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    val otherAccount = otherAccounts.firstOrNull { it.id == otherSelected } ?: otherAccounts.firstOrNull()
    val cashAccount = cashAccounts.firstOrNull { it.id == cashSelected } ?: cashAccounts.firstOrNull()

    AppBottomSheet(onDismiss) {
        Text(if (isWithdraw) "Tarik tunai" else "Setor tunai", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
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
                fontSize = 13.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetField(
                    value = amountDigits,
                    onValueChange = { amountDigits = it },
                    label = "Nominal",
                    isMoney = true,
                    autoThousand = true
                )
                SheetField(value = note, onValueChange = { note = it }, label = "Catatan (opsional)")

                val cashName = { a: AccountEntity -> if (isCash(a)) "Cash" else a.name }

                Text(if (isWithdraw) "Dari rekening" else "Dari Cash", color = Muted, fontSize = 12.sp)
                if (isWithdraw) {
                    AccountCardList(otherAccounts, otherAccount?.id ?: "", cashName) { otherSelected = it }
                } else {
                    AccountCardList(cashAccounts, cashAccount?.id ?: "", cashName) { cashSelected = it }
                }

                Text(if (isWithdraw) "Ke Cash" else "Ke rekening", color = Muted, fontSize = 12.sp)
                if (isWithdraw) {
                    AccountCardList(cashAccounts, cashAccount?.id ?: "", cashName) { cashSelected = it }
                } else {
                    AccountCardList(otherAccounts, otherAccount?.id ?: "", cashName) { otherSelected = it }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
            SheetButton(
                if (isWithdraw) "Tarik" else "Setor",
                {
                    val amount = amountDigits.toLongOrNull() ?: 0L
                    val other = otherAccount
                    val cash = cashAccount
                    if (other != null && cash != null && amount > 0) {
                        onConfirm(isWithdraw, other, cash, amount, note)
                    }
                },
                Modifier.weight(1f),
                primary = true,
                enabled = otherAccount != null && cashAccount != null && (amountDigits.toLongOrNull() ?: 0L) > 0
            )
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
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (secondary != null) {
            Spacer(Modifier.width(8.dp))
            Text(secondary, color = Muted, fontSize = 12.sp, maxLines = 1)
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
                    Text(it, color = Muted, fontSize = 12.sp, maxLines = 1)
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
private fun OptionCardList(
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
    onConfirm: (account: AccountEntity, amount: Long, dayOfWeek: Int) -> Unit
) {
    val context = LocalContext.current
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var day by rememberSavedInt { 2 }
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }

    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetField(
                value = amountDigits,
                onValueChange = { amountDigits = it },
                label = "Nominal per minggu",
                isMoney = true,
                autoThousand = true
            )
            Text("Hari (Senin–Minggu)", color = Muted, fontSize = 12.sp)
            SegmentedChips(
                options = scheduleDays.map { it.second },
                selectedIndex = scheduleDays.indexOfFirst { it.first == day },
                onSelect = { day = scheduleDays[it].first }
            )
            Text("Dari rekening", color = Muted, fontSize = 12.sp)
            AccountCardList(accounts, selected) { selected = it }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
            SheetButton(
                "Simpan",
                {
                    val account = accounts.firstOrNull { it.id == selected }
                    if (account != null) {
                        val amount = (amountDigits.toLongOrNull() ?: 0L)
                        onConfirm(account, amount, day)
                    }
                },
                Modifier.weight(1f),
                primary = true,
                enabled = accounts.isNotEmpty()
            )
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
    onConfirm: (account: AccountEntity, amount: Long, adminFee: Long) -> Unit
) {
    val context = LocalContext.current
    var amountDigits by rememberSaveable { mutableStateOf("") }
    var feeDigits by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }

    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
        if (infoText != null) {
            Spacer(Modifier.height(4.dp))
            Text(infoText, color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetField(
                value = amountDigits,
                onValueChange = { amountDigits = it },
                label = amountLabel,
                isMoney = true,
                autoThousand = true
            )
            if (showFee) {
                SheetField(
                    value = feeDigits,
                    onValueChange = { feeDigits = it },
                    label = feeLabel,
                    isMoney = true,
                    autoThousand = false
                )
            }
            Text(accountLabel, color = Muted, fontSize = 12.sp)
            AccountCardList(accounts, selected) { selected = it }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
            SheetButton(
                "Simpan",
                {
                    val account = accounts.firstOrNull { it.id == selected }
                    if (account != null) {
                        val amount = (amountDigits.toLongOrNull() ?: 0L)
                        val fee = if (showFee) feeDigits.toLongOrNull() ?: 0L else 0L
                        onConfirm(account, amount, fee)
                    }
                },
                Modifier.weight(1f),
                primary = true,
                enabled = accounts.isNotEmpty()
            )
        }
    }
}

@Composable
fun AccountPickerDialog(
    title: String,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSelect: (AccountEntity) -> Unit
) {
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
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
                        onClick = { selected = a.id }
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
            SheetButton(
                "Pilih",
                { accounts.firstOrNull { it.id == selected }?.let(onSelect) },
                Modifier.weight(1f),
                primary = true,
                enabled = accounts.isNotEmpty()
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
    onConfirm: (account: AccountEntity, amount: Long) -> Unit
) {
    val remaining = (total - paid).coerceAtLeast(0L)
    // Terisi sisa tagihan sejak awal -> field mulai dalam mode manual (angka sebenarnya, tanpa nol otomatis).
    var amountDigits by rememberSaveable { mutableStateOf(if (remaining > 0L) remaining.toString() else "") }
    var selected by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id ?: "") }

    val amount = amountDigits.toLongOrNull() ?: 0L
    val valid = amount in 1L..remaining && accounts.isNotEmpty()

    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "Total ${rupiah(total)}, Terbayar ${rupiah(paid)}, Kurang ${rupiah(remaining)}",
            color = Muted,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(7.dp))
        SheetField(
            value = amountDigits,
            onValueChange = { amountDigits = it },
            label = "Nominal $actionLabel",
            isMoney = true,
            autoThousand = true
        )
        if (amount > remaining) {
            Spacer(Modifier.height(6.dp))
            Text("Nominal melebihi sisa (${rupiah(remaining)})", color = Red, fontSize = 12.sp)
        } else if (amount in 1L until remaining) {
            Spacer(Modifier.height(6.dp))
            Text("Sisa setelah ini ${rupiah(remaining - amount)}", color = Ink, fontSize = 12.sp)
        } else if (amount == remaining && remaining > 0L) {
            Spacer(Modifier.height(6.dp))
            Text("Akan ditandai lunas", color = Ink, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text("Rekening", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        AccountCardList(accounts, selected) { selected = it }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false)
            SheetButton(
                if (amount == remaining) "Lunasi" else "Simpan",
                { accounts.firstOrNull { it.id == selected }?.let { onConfirm(it, amount) } },
                Modifier.weight(1f),
                primary = true,
                enabled = valid
            )
        }
    }
}

@Composable
fun ConfirmDialog(title: String, confirm: () -> Unit, cancel: () -> Unit) {
    AppBottomSheet(cancel) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetButton("Batal", cancel, Modifier.weight(1f), primary = false)
            SheetButton("Ya, lanjutkan", confirm, Modifier.weight(1f), primary = true, destructive = true)
        }
    }
}

@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(message, color = Muted, fontSize = 14.sp)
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
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(detail, color = Muted, fontSize = 14.sp)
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

    AppBottomSheet(onDismiss) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(detail, color = Muted, fontSize = 14.sp)
        if (confirmField) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Password TIDAK bisa dipulihkan atau direset. Kalau lupa, backup berpassword tidak bisa dibuka lagi " +
                    "oleh siapa pun. Catat di tempat yang aman.",
                color = Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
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
                color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { visible = !visible }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            )
        }
        if (inlineError != null) {
            Text(inlineError, color = Red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        } else if (confirmField && password.isEmpty()) {
            Text("Minimal $minLength karakter.", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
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
}
