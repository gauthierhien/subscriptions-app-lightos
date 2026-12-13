package com.gauthierhien.subscriptions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import com.gauthierhien.subscriptions.logic.AmountEntry
import com.gauthierhien.subscriptions.logic.Format
import com.gauthierhien.subscriptions.model.IntervalUnit
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Month grid laid out like the LightOS Calendar tool: weeks start on Sunday, blanks before the 1st. */
object MonthGrid {
    val weekdayInitials = listOf("S", "M", "T", "W", "T", "F", "S")

    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value % 7 // Sunday = 0
        val cells = List(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }
}

class DatePickerViewModel(val selected: LocalDate) : LightViewModel<LocalDate?>() {
    private val _month = MutableStateFlow(YearMonth.from(selected))
    val month = _month.asStateFlow()
    fun shift(by: Long) {
        _month.value = _month.value.plusMonths(by)
    }
}

/** Full-screen month grid from Countdowns and Babylog. Returns the tapped day, or null when closed. */
class DatePickerScreen(sealedActivity: SealedLightActivity, private val initial: LocalDate) :
    LightScreen<LocalDate?, DatePickerViewModel>(sealedActivity) {

    override val viewModelClass = DatePickerViewModel::class.java
    override fun createViewModel() = DatePickerViewModel(initial)

    @Composable
    override fun Content() {
        val month by viewModel.month.collectAsState()
        Scaffold {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 0.5f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LightIcon(
                    icon = LightIcons.BACK,
                    contentDescription = "Previous month",
                    modifier = Modifier.lightClickable { viewModel.shift(-1) },
                )
                LightText(
                    text = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                    variant = LightTextVariant.Detail,
                    align = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                LightIcon(
                    icon = LightIcons.BACK,
                    contentDescription = "Next month",
                    modifier = Modifier
                        .graphicsLayer { scaleX = -1f }
                        .lightClickable { viewModel.shift(1) },
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 0.75f.gridUnitsAsDp(), vertical = 1f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp()),
            ) {
                Row(Modifier.fillMaxWidth()) {
                    MonthGrid.weekdayInitials.forEach {
                        LightText(text = it, variant = LightTextVariant.Copy, align = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(0.2f.gridUnitsAsDp()))
                MonthGrid.weeks(month).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (day != null) {
                                    LightText(
                                        text = day.dayOfMonth.toString(),
                                        variant = LightTextVariant.Copy,
                                        align = TextAlign.Center,
                                        // Calendar underlines today; here the underline marks the chosen day.
                                        underline = day == viewModel.selected,
                                        modifier = Modifier.lightClickable { goBack(day) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LightBottomBar(
                items = listOf(LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Close", onClick = { goBack(null) })),
            )
        }
    }
}

class AmountViewModel(initial: AmountEntry) : LightViewModel<BigDecimal?>() {
    private val _entry = MutableStateFlow(initial)
    val entry = _entry.asStateFlow()
    fun type(key: Char) {
        _entry.value = _entry.value.type(key)
    }
    fun erase() {
        _entry.value = _entry.value.erase()
    }
}

/**
 * Keypad in the style of the Calendar time picker, with a decimal point when the currency has
 * minor units. Returns the amount, or null when closed.
 */
class AmountScreen(sealedActivity: SealedLightActivity, private val currency: String, private val initial: String) :
    LightScreen<BigDecimal?, AmountViewModel>(sealedActivity) {

    override val viewModelClass = AmountViewModel::class.java
    override fun createViewModel() = AmountViewModel(AmountEntry(initial, Format.fractionDigits(currency)))

    @Composable
    override fun Content() {
        val entry by viewModel.entry.collectAsState()
        Scaffold {
            LightTopBar(center = LightTopBarCenter.Text("Amount"))
            LightText(
                text = entry.text.ifEmpty { "0" },
                variant = LightTextVariant.Title,
                align = TextAlign.Center,
                lighten = entry.text.isEmpty(),
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
            )
            LightText(
                text = currency,
                variant = LightTextVariant.Fine,
                align = TextAlign.Center,
                lighten = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 3f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                listOf("123", "456", "789", ".0<").forEach { row ->
                    Row(Modifier.fillMaxWidth()) { row.forEach { key -> Key(key, entry) } }
                }
            }
            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Cancel", onClick = { goBack(null) }),
                    null,
                    LightBarButton.Text(text = "SET", enabled = entry.value != null, onClick = { entry.value?.let { goBack(it) } }),
                ),
            )
        }
    }

    @Composable
    private fun RowScope.Key(key: Char, entry: AmountEntry) {
        val shown = key != '.' || entry.fractionDigits > 0
        Box(
            modifier = Modifier
                .weight(1f)
                .then(
                    when {
                        !shown -> Modifier
                        key == '<' -> Modifier.lightClickable { viewModel.erase() }
                        else -> Modifier.lightClickable { viewModel.type(key) }
                    },
                )
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !shown -> Unit
                key == '<' -> LightIcon(icon = LightIcons.BACK, contentDescription = "Erase")
                else -> LightText(text = key.toString(), variant = LightTextVariant.Heading, align = TextAlign.Center)
            }
        }
    }
}

/** What the interval screen returns. */
data class Interval(val unit: IntervalUnit, val count: Int)

class IntervalViewModel(initial: Interval) : LightViewModel<Interval?>() {
    private val _value = MutableStateFlow(initial)
    val value = _value.asStateFlow()
    fun count(by: Int) {
        _value.value = _value.value.copy(count = (_value.value.count + by).coerceIn(1, MAX_COUNT))
    }
    fun unit(unit: IntervalUnit) {
        _value.value = _value.value.copy(unit = unit)
    }

    companion object {
        const val MAX_COUNT = 99
    }
}

/** "Every N units": the number between "–" and "+", then the four units. */
class IntervalScreen(sealedActivity: SealedLightActivity, private val initial: Interval) :
    LightScreen<Interval?, IntervalViewModel>(sealedActivity) {

    override val viewModelClass = IntervalViewModel::class.java
    override fun createViewModel() = IntervalViewModel(initial)

    @Composable
    override fun Content() {
        val value by viewModel.value.collectAsState()
        Scaffold {
            LightTopBar(center = LightTopBarCenter.Text("Every"))
            ScrollColumn(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 0.5f.gridUnitsAsDp()), verticalAlignment = Alignment.CenterVertically) {
                    LightText(
                        text = "–",
                        variant = LightTextVariant.Heading,
                        align = TextAlign.Center,
                        lighten = value.count == 1,
                        modifier = Modifier.weight(1f).lightClickable { viewModel.count(-1) }.padding(vertical = 0.4f.gridUnitsAsDp()),
                    )
                    LightText(text = value.count.toString(), variant = LightTextVariant.Title, align = TextAlign.Center, modifier = Modifier.weight(2f))
                    LightText(
                        text = "+",
                        variant = LightTextVariant.Heading,
                        align = TextAlign.Center,
                        modifier = Modifier.weight(1f).lightClickable { viewModel.count(1) }.padding(vertical = 0.4f.gridUnitsAsDp()),
                    )
                }
                IntervalUnit.entries.forEach { unit ->
                    LightText(
                        text = if (value.count == 1) unit.words(1).replaceFirstChar { it.uppercase() } else unit.title,
                        variant = LightTextVariant.Heading,
                        underline = unit == value.unit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .lightClickable { viewModel.unit(unit) }
                            .padding(vertical = 0.5f.gridUnitsAsDp()),
                    )
                }
            }
            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Cancel", onClick = { goBack(null) }),
                    null,
                    LightBarButton.Text(text = "SET", onClick = { goBack(value) }),
                ),
            )
        }
    }
}
