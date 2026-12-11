package com.sakume.personalfinance.ui.components

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.DatePicker as MaterialDatePicker
import androidx.compose.material3.DatePickerDialog as MaterialDatePickerDialog
import com.sakume.personalfinance.ui.theme.Muted
import com.sakume.personalfinance.ui.theme.SakuSp
import java.util.Calendar
import java.util.TimeZone

private val ChipBg = Color(0xFFFFFFFF)
private val MonthShort = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

@Stable
class TransactionDateState(private val initialMillis: Long?, saved: Saved? = null) {
    class Saved(
        val dateMillis: Long,
        val includeTime: Boolean,
        val hour: Int,
        val minute: Int,
        val showOptions: Boolean
    )

    private val seed: Long = initialMillis ?: System.currentTimeMillis()

    var dateMillis by mutableLongStateOf(saved?.dateMillis ?: seed)
    var includeTime by mutableStateOf(
        saved?.includeTime ?: (initialMillis?.let {
            val c = Calendar.getInstance().apply { timeInMillis = it }
            c.get(Calendar.HOUR_OF_DAY) != 0 || c.get(Calendar.MINUTE) != 0
        } ?: false)
    )
    var hour by mutableIntStateOf(
        saved?.hour ?: Calendar.getInstance().apply { timeInMillis = seed }.get(Calendar.HOUR_OF_DAY)
    )
    var minute by mutableIntStateOf(
        saved?.minute ?: Calendar.getInstance().apply { timeInMillis = seed }.get(Calendar.MINUTE)
    )
    var showOptions by mutableStateOf(saved?.showOptions ?: hasCustomInitialDate())
    var showPicker by mutableStateOf(false)

    private fun hasCustomInitialDate(): Boolean = initialMillis?.let { initial ->
        val initialCalendar = Calendar.getInstance().apply { timeInMillis = initial }
        val today = Calendar.getInstance()
        initialCalendar.get(Calendar.YEAR) != today.get(Calendar.YEAR) ||
            initialCalendar.get(Calendar.DAY_OF_YEAR) != today.get(Calendar.DAY_OF_YEAR) ||
            initialCalendar.get(Calendar.HOUR_OF_DAY) != 0 ||
            initialCalendar.get(Calendar.MINUTE) != 0
    } ?: false

    val hasCustomDate: Boolean
        get() {
            val selected = Calendar.getInstance().apply { timeInMillis = dateMillis }
            val today = Calendar.getInstance()
            val differentDay = selected.get(Calendar.YEAR) != today.get(Calendar.YEAR) ||
                selected.get(Calendar.DAY_OF_YEAR) != today.get(Calendar.DAY_OF_YEAR)
            return differentDay || includeTime
        }

    fun resolve(): Long {
        val timeSource = Calendar.getInstance().apply { timeInMillis = initialMillis ?: System.currentTimeMillis() }
        return Calendar.getInstance().apply {
            timeInMillis = dateMillis
            if (includeTime) {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            } else {
                set(Calendar.HOUR_OF_DAY, timeSource.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, timeSource.get(Calendar.MINUTE))
                set(Calendar.SECOND, timeSource.get(Calendar.SECOND))
                set(Calendar.MILLISECOND, timeSource.get(Calendar.MILLISECOND))
            }
        }.timeInMillis
    }

    val editKey: List<Any?> get() = listOf(dateMillis, includeTime, hour, minute)
}

private fun transactionDateSaver(initialMillis: Long?) = Saver<TransactionDateState, List<Any>>(
    save = { listOf(it.dateMillis, it.includeTime, it.hour, it.minute, it.showOptions) },
    restore = {
        TransactionDateState(
            initialMillis,
            TransactionDateState.Saved(
                dateMillis = it[0] as Long,
                includeTime = it[1] as Boolean,
                hour = it[2] as Int,
                minute = it[3] as Int,
                showOptions = it[4] as Boolean
            )
        )
    }
)

@Composable
fun rememberTransactionDateState(key: String, initialMillis: Long?): TransactionDateState =
    rememberSaveable(key, saver = transactionDateSaver(initialMillis)) { TransactionDateState(initialMillis) }

private fun compactLabel(state: TransactionDateState): String {
    val c = Calendar.getInstance().apply { timeInMillis = state.dateMillis }
    val datePart = "%02d %s".format(c.get(Calendar.DAY_OF_MONTH), MonthShort[c.get(Calendar.MONTH)])
    return if (state.includeTime) "$datePart · %02d:%02d".format(state.hour, state.minute) else datePart
}

@Composable
fun TransactionDateAction(state: TransactionDateState) {
    Spacer(Modifier.width(12.dp))
    Text(
        text = when {
            state.showOptions -> "Selesai"
            state.hasCustomDate -> compactLabel(state)
            else -> "Atur tanggal"
        },
        color = Muted,
        fontSize = SakuSp.Caption,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { state.showOptions = !state.showOptions }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
fun TransactionDateOptions(state: TransactionDateState) {
    if (!state.showOptions) return
    val context = LocalContext.current
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
    ) {
        Text(
            text = formatDateLabel(state.dateMillis),
            color = Muted,
            fontSize = SakuSp.Caption,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ChipBg)
                .clickable { state.showPicker = true }
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
        Text(
            text = if (state.includeTime) "%02d:%02d".format(state.hour, state.minute) else "+ Jam",
            color = Muted,
            fontSize = SakuSp.Caption,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ChipBg)
                .clickable {
                    if (!state.includeTime) {
                        val now = Calendar.getInstance()
                        state.hour = now.get(Calendar.HOUR_OF_DAY)
                        state.minute = now.get(Calendar.MINUTE)
                        state.includeTime = true
                    }
                    TimePickerDialog(
                        context,
                        { _, h, m ->
                            state.hour = h
                            state.minute = m
                        },
                        state.hour,
                        state.minute,
                        true
                    ).show()
                }
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
        if (state.includeTime) {
            Text(
                text = "×",
                color = Muted,
                fontSize = SakuSp.Label,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        state.includeTime = false
                        state.hour = 0
                        state.minute = 0
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDatePicker(state: TransactionDateState) {
    val pickerInitial = remember {
        val local = Calendar.getInstance().apply { timeInMillis = state.dateMillis }
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = pickerInitial)
    if (!state.showPicker) return
    MaterialDatePickerDialog(
        onDismissRequest = { state.showPicker = false },
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { selected ->
                    state.dateMillis = Calendar.getInstance().apply {
                        timeInMillis = selected
                        set(Calendar.HOUR_OF_DAY, if (state.includeTime) state.hour else 0)
                        set(Calendar.MINUTE, if (state.includeTime) state.minute else 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }
                state.showPicker = false
            }) { Text("Pilih") }
        },
        dismissButton = {
            TextButton(onClick = { state.showPicker = false }) { Text("Batal") }
        }
    ) {
        MaterialDatePicker(state = pickerState)
    }
}