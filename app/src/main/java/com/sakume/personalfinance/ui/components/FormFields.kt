package com.sakume.personalfinance.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import java.util.Calendar
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakume.personalfinance.data.AccountEntity
import com.sakume.personalfinance.ui.rupiah
import com.sakume.personalfinance.ui.theme.Ink
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.SakuSp

@Stable
class TextState(initial: String, val required: Boolean) {
    var value by mutableStateOf(initial)
    var touched by mutableStateOf(false)

    val text: String get() = value
    val problem: String? get() = if (required && value.isBlank()) "Wajib diisi" else null
    val shownProblem: String? get() = if (touched) problem else null
}

@Stable
class MoneyState(initial: String, val required: Boolean) {
    var value by mutableStateOf(initial)
    var touched by mutableStateOf(false)

    val amount: Long get() = digitsOnly(value).toLongOrNull() ?: 0L
    val amountOrNull: Long? get() = digitsOnly(value).toLongOrNull()
    val problem: String? get() = if (required && amount <= 0L) "Nominal harus lebih dari nol" else null
    val shownProblem: String? get() = if (touched) problem else null
}

@Stable
class ChoiceState(initial: Int) {
    var index by mutableIntStateOf(initial)

    fun <T> selected(options: List<T>): T? = options.getOrNull(index) ?: options.firstOrNull()
}

private fun textSaver(required: Boolean) = Saver<TextState, List<Any>>(
    save = { listOf(it.value, it.touched) },
    restore = { saved ->
        TextState(saved[0] as String, required).also { it.touched = saved[1] as Boolean }
    }
)

private fun moneySaver(required: Boolean) = Saver<MoneyState, List<Any>>(
    save = { listOf(it.value, it.touched) },
    restore = { saved ->
        MoneyState(saved[0] as String, required).also { it.touched = saved[1] as Boolean }
    }
)

private val ChoiceSaver = Saver<ChoiceState, Int>(
    save = { it.index },
    restore = { ChoiceState(it) }
)

@Composable
fun rememberTextState(key: String, initial: String = "", required: Boolean = false): TextState =
    rememberSaveable(key, saver = textSaver(required)) { TextState(initial, required) }

@Composable
fun rememberMoneyState(key: String, initial: String = "", required: Boolean = false): MoneyState =
    rememberSaveable(key, saver = moneySaver(required)) { MoneyState(initial, required) }

@Composable
fun rememberChoiceState(key: String, initialIndex: Int = 0, optionCount: Int = Int.MAX_VALUE): ChoiceState =
    rememberSaveable(key, saver = ChoiceSaver) {
        ChoiceState(initialIndex.coerceIn(0, maxOf(optionCount - 1, 0)))
    }

@Composable
fun TextField(state: TextState, label: String) {
    SheetField(
        value = state.value,
        onValueChange = { state.value = it; state.touched = true },
        label = label,
        isMoney = false,
        errorText = state.shownProblem
    )
}

@Composable
fun SuggestionTextField(state: TextState, label: String, suggestions: List<String>) {
    TextField(state, label)
    if (suggestions.isNotEmpty()) {
        val shown = suggestions.take(12)
        SegmentedChips(
            options = shown,
            selectedIndex = shown.indexOfFirst { it.equals(state.value, ignoreCase = true) },
            onSelect = { state.value = shown[it] }
        )
    }
}

@Composable
fun MoneyField(state: MoneyState, label: String, autoZero: Boolean = false) {
    SheetField(
        value = state.value,
        onValueChange = { state.value = it; state.touched = true },
        label = label,
        isMoney = true,
        autoThousand = autoZero,
        errorText = state.shownProblem
    )
}

@Composable
fun <T> ChoiceField(
    label: String,
    options: List<T>,
    state: ChoiceState,
    display: (T) -> String,
    secondary: (T) -> String? = { null },
    asChips: Boolean = false
) {
    if (options.isEmpty()) return
    if (label.isNotBlank()) {
        Text(label, color = Muted, fontSize = SakuSp.Caption)
    }
    if (asChips) {
        SegmentedChips(
            options = options.map(display),
            selectedIndex = state.index,
            onSelect = { state.index = it }
        )
    } else {
        OptionCardList(
            options = options.indices.map { it.toString() },
            selectedIndex = state.index,
            display = { display(options[it.toInt()]) },
            secondary = { secondary(options[it.toInt()]) },
            onSelect = { state.index = it }
        )
    }
}

@Composable
fun AccountField(label: String, accounts: List<AccountEntity>, state: ChoiceState, showBalance: Boolean = true) {
    ChoiceField(
        label = label,
        options = accounts,
        state = state,
        display = { it.name },
        secondary = { if (showBalance) rupiah(it.balance) else null }
    )
}

@Composable
fun FormSheet(
    title: String,
    canSubmit: Boolean,
    onDismiss: () -> Unit,
    resetErrorOn: List<Any?>,
    onSubmit: suspend () -> String?,
    headerAction: (@Composable () -> Unit)? = null,
    belowHeader: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val submit = rememberFormSubmit()
    LaunchedEffect(resetErrorOn) {
        submit.error = null
    }
    val guardedDismiss: () -> Unit = { if (!submit.submitting) onDismiss() }
    AppBottomSheet(
        onDismiss = guardedDismiss,
        footer = {
            SubmitErrorText(submit.error)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Batal", onDismiss, Modifier.weight(1f), primary = false, enabled = !submit.submitting)
                SheetButton(
                    "Simpan",
                    { submit.run({ onSubmit() }, onDismiss) },
                    Modifier.weight(1f),
                    primary = true,
                    enabled = canSubmit,
                    loading = submit.submitting
                )
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                fontWeight = FontWeight.Bold,
                fontSize = SakuSp.TitleLarge,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            headerAction?.invoke()
        }
        belowHeader?.invoke()
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Stable
class DateState(initial: Long?) {
    var millis by mutableStateOf(initial)
}

private val DateSaver = Saver<DateState, String>(
    save = { it.millis?.toString().orEmpty() },
    restore = { DateState(it.toLongOrNull()) }
)

@Composable
fun rememberDateState(key: String, initial: Long?): DateState =
    rememberSaveable(key, saver = DateSaver) { DateState(initial) }

fun firstOfNextMonthMillis(): Long = Calendar.getInstance().apply {
    add(Calendar.MONTH, 1)
    set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private val MonthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

internal fun formatDateLabel(ms: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return "%02d %s %d".format(c.get(Calendar.DAY_OF_MONTH), MonthNames[c.get(Calendar.MONTH)], c.get(Calendar.YEAR))
}

@Composable
fun DateField(label: String, state: DateState, optional: Boolean) {
    val context = LocalContext.current
    val due = state.millis
    Text(label, color = Muted, fontSize = SakuSp.Caption)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFFFFFF))
            .clickable {
                val c = Calendar.getInstance().apply { timeInMillis = state.millis ?: System.currentTimeMillis() }
                DatePickerDialog(
                    context,
                    { _, y, m, d ->
                        state.millis = Calendar.getInstance().apply {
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
        Column {
            Text(
                if (due != null) formatDateLabel(due) else "Tidak diatur",
                color = if (due != null) Ink else Muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = SakuSp.BodyLarge
            )
            Text(
                if (optional) "Ketuk untuk pilih tanggal (opsional)" else "Ketuk untuk pilih tanggal",
                color = Muted,
                fontSize = SakuSp.Caption
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (optional && due != null) {
                Text(
                    "Hapus",
                    color = Muted,
                    fontSize = SakuSp.Caption,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { state.millis = null }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text("\uD83D\uDCC5", fontSize = SakuSp.Title)
        }
    }
}

@Stable
class CategoryState(initial: String?) {
    var id by mutableStateOf(initial)

    fun effective(choices: List<com.sakume.personalfinance.data.CategoryEntity>): String? =
        id?.takeIf { picked -> choices.any { it.id == picked } }
}

private val CategorySaver = Saver<CategoryState, String>(
    save = { it.id.orEmpty() },
    restore = { CategoryState(it.ifEmpty { null }) }
)

@Composable
fun rememberCategoryState(key: String, initial: String? = null): CategoryState =
    rememberSaveable(key, saver = CategorySaver) { CategoryState(initial) }

@Composable
fun CategoryField(choices: List<com.sakume.personalfinance.data.CategoryEntity>, state: CategoryState) {
    CategoryGrid(choices, state.effective(choices)) { state.id = it }
}
