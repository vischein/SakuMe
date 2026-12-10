package com.sakume.personalfinance.ui.components

import androidx.compose.foundation.layout.Arrangement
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
fun AccountField(label: String, accounts: List<AccountEntity>, state: ChoiceState) {
    ChoiceField(
        label = label,
        options = accounts,
        state = state,
        display = { it.name },
        secondary = { rupiah(it.balance) }
    )
}

@Composable
fun FormSheet(
    title: String,
    canSubmit: Boolean,
    onDismiss: () -> Unit,
    resetErrorOn: List<Any?>,
    onSubmit: suspend () -> String?,
    content: @Composable ColumnScope.() -> Unit
) {
    val submit = rememberFormSubmit()
    LaunchedEffect(resetErrorOn) {
        submit.error = null
    }
    val guardedDismiss: () -> Unit = { if (!submit.submitting) onDismiss() }
    AppBottomSheet(guardedDismiss) {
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
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        SubmitErrorText(submit.error)
        Spacer(Modifier.height(18.dp))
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
}
