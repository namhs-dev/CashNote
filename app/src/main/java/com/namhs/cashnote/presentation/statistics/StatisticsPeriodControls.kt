package com.namhs.cashnote.presentation.statistics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.presentation.component.withNoBreakSpaces
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// 통계 기간 고르기 (#102): 상단 바의 기간 표시·화살표, 단위 버튼 줄, 날짜 범위 선택 창

/**
 * 상단 바 제목 자리: ‹ 2026년 12월 ›.
 *
 * 사용자 지정 기간은 화살표 없이 글자만 보이고, 글자를 누르면 날짜 범위 선택 창을 다시 연다.
 * 오늘이 든 기간(또는 그 뒤)에서는 다음 화살표를 막는다.
 */
@Composable
internal fun PeriodSelector(state: StatisticsUiState, onIntent: (StatisticsIntent) -> Unit) {
    val period = state.period
    val label = periodLabel(period, state.today)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (period is StatisticsPeriod.Custom) {
            PeriodText(
                text = label,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable(
                        onClickLabel = stringResource(R.string.statistics_change_period),
                        role = Role.Button
                    ) { onIntent(StatisticsIntent.PeriodLabelClicked) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        } else {
            val (previousRes, nextRes) = arrowDescriptions(state.unit)
            IconButton(onClick = { onIntent(StatisticsIntent.PreviousClicked) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_left),
                    contentDescription = stringResource(previousRes)
                )
            }
            // 긴 표시("2025년 12월 29일 ~ 2026년 1월 4일")가 남은 너비를 다 차지해 다음 화살표를 밀어내지 않도록,
            // 화살표 크기를 먼저 지키고 글자는 두 화살표 사이에 맞춘다
            PeriodText(text = label, modifier = Modifier.weight(1f, fill = false))
            IconButton(
                onClick = { onIntent(StatisticsIntent.NextClicked) },
                enabled = state.canGoNext
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = stringResource(nextRes)
                )
            }
        }
    }
}

/** 화살표의 스크린리더 이름: 이전 주·이전 달·이전 해 */
private fun arrowDescriptions(unit: StatisticsUnit): Pair<Int, Int> = when (unit) {
    StatisticsUnit.WEEK -> R.string.statistics_previous_week to R.string.statistics_next_week
    StatisticsUnit.YEAR -> R.string.statistics_previous_year to R.string.statistics_next_year
    else -> R.string.home_previous_month to R.string.home_next_month
}

/**
 * 기간 표시 글자.
 * - 주·사용자 지정: "12월 7일 ~ 13일", "11월 30일 ~ 12월 6일", "2026년 12월 28일 ~ 2027년 1월 3일".
 *   올해가 아닌 기간은 시작 날짜에 연도를 붙인다("2025년 12월 1일 ~ 7일"). 하루짜리 사용자 지정 기간은 날짜 하나
 * - 월: "2026년 12월", 년: "2026년"
 */
@Composable
internal fun periodLabel(period: StatisticsPeriod, today: LocalDate): String = when (period) {
    is StatisticsPeriod.Week -> rangeLabel(period.start, period.endInclusive, today)

    is StatisticsPeriod.Month ->
        stringResource(R.string.home_month_title, period.month.year, period.month.monthValue)

    is StatisticsPeriod.Year -> stringResource(R.string.statistics_year_title, period.year)

    is StatisticsPeriod.Custom -> customRangeLabel(period.start, period.endInclusive, today)
}

/** 사용자 지정 기간 글자. 하루짜리면 날짜 하나다. 상단 바와 날짜 범위 선택 창이 함께 쓴다 */
@Composable
private fun customRangeLabel(start: LocalDate, end: LocalDate, today: LocalDate): String =
    if (start == end) {
        fullDate(start, withYear = start.year != today.year)
    } else {
        rangeLabel(start, end, today)
    }

/**
 * 기간 글자. 글자를 조금 줄여서라도(16sp까지) 한 줄에 들어가면 한 줄로 쓴다.
 * 그래도 안 들어가면 "~" 바로 뒤에서 나눠 두 줄로 쓰고, 날짜 한 줄이 넘치면 더 줄인다(12sp까지)
 */
@Composable
internal fun PeriodText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val measurer = rememberTextMeasurer()
        val minFontSize = minOf(PERIOD_MIN_FONT_SIZE.value, style.fontSize.value).sp
        val maxWidth = constraints.maxWidth
        val fitsOneLine = remember(text, style, maxWidth, measurer) {
            measurer.measure(
                text = text,
                style = style.copy(fontSize = minFontSize),
                softWrap = false,
                maxLines = 1
            ).size.width <= maxWidth
        }
        if (fitsOneLine) {
            Text(
                text = text,
                style = style,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = minFontSize,
                    maxFontSize = style.fontSize
                )
            )
        } else {
            // 한 줄에 안 들어가면 "~" 바로 뒤에서 나눠 두 줄로 쓴다. 날짜 하나가 한 줄에 안 들어갈 만큼 좁으면
            // Android가 날짜 안이나 "~" 앞에서 억지로 줄을 바꾸므로, 그 대신 글자를 더 줄여 두 줄 안에 맞춘다
            Text(
                text = text.replaceFirst(RANGE_SEPARATOR, "$RANGE_SEPARATOR_TRIMMED\n"),
                style = style,
                textAlign = TextAlign.Center,
                maxLines = 2,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = minOf(PERIOD_TWO_LINE_MIN_FONT_SIZE.value, minFontSize.value).sp,
                    maxFontSize = style.fontSize
                )
            )
        }
    }
}

/** 기간 범위 글자(statistics_period_range)에서 "~"와 그 뒤 공백. 두 줄로 쓸 때 이 공백 자리에서 줄을 바꾼다 */
private const val RANGE_SEPARATOR = "~ "
private const val RANGE_SEPARATOR_TRIMMED = "~"

/** 두 줄로 써도 날짜 한 줄이 안 들어갈 때 줄일 수 있는 가장 작은 크기 */
private val PERIOD_TWO_LINE_MIN_FONT_SIZE = 12.sp

/** 기간 글자를 한 줄에 넣으려고 줄일 수 있는 가장 작은 크기 */
private val PERIOD_MIN_FONT_SIZE = 16.sp

/** 시작 ~ 끝. 끝은 시작과 다른 부분(연·월)만 붙인다. 각 날짜 안에서는 줄이 바뀌지 않게 한다 */
@Composable
private fun rangeLabel(start: LocalDate, end: LocalDate, today: LocalDate): String {
    val startText = fullDate(start, withYear = start.year != end.year || start.year != today.year)
    val endText = when {
        end.year != start.year -> fullDate(end, withYear = true)
        end.month != start.month -> fullDate(end, withYear = false)
        else -> stringResource(R.string.statistics_date_day, end.dayOfMonth)
    }.withNoBreakSpaces()
    return stringResource(R.string.statistics_period_range, startText, endText)
}

@Composable
private fun fullDate(date: LocalDate, withYear: Boolean): String = if (withYear) {
    stringResource(R.string.statistics_date_ymd, date.year, date.monthValue, date.dayOfMonth)
} else {
    stringResource(R.string.statistics_date_md, date.monthValue, date.dayOfMonth)
}.withNoBreakSpaces()

/** 주 · 월 · 년 · 기간. 고른 버튼은 스크린리더가 "선택됨"으로 읽는다 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnitSelector(
    selected: StatisticsUnit,
    onSelect: (StatisticsUnit) -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(R.string.statistics_unit_label)
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
    ) {
        UNIT_OPTIONS.forEachIndexed { index, (unit, labelRes) ->
            SegmentedButton(
                selected = unit == selected,
                onClick = { onSelect(unit) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = UNIT_OPTIONS.size)
            ) {
                Text(stringResource(labelRes))
            }
        }
    }
}

private val UNIT_OPTIONS = listOf(
    StatisticsUnit.WEEK to R.string.statistics_unit_week,
    StatisticsUnit.MONTH to R.string.statistics_unit_month,
    StatisticsUnit.YEAR to R.string.statistics_unit_year,
    StatisticsUnit.CUSTOM to R.string.statistics_unit_custom
)

/**
 * 날짜 범위 선택 창. [selection]이 선택된 상태로 열린다.
 * 오늘 이후 날짜는 고를 수 없고, 시작일만 고르고 확인하면 그날 하루가 된다. 아무것도 고르지 않으면 확인을 막는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateRangePickerDialog(
    selection: DateRangeSelection,
    today: LocalDate,
    onIntent: (StatisticsIntent) -> Unit
) {
    val todayMillis = today.toUtcMillis()
    val selectableDates = remember(todayMillis) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis <= todayMillis

            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        }
    }
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = selection.start.toUtcMillis(),
        initialSelectedEndDateMillis = selection.end.toUtcMillis(),
        selectableDates = selectableDates
    )
    val startMillis = pickerState.selectedStartDateMillis
    DatePickerDialog(
        onDismissRequest = { onIntent(StatisticsIntent.RangePickerDismissed) },
        confirmButton = {
            TextButton(
                onClick = {
                    if (startMillis != null) {
                        val start = utcMillisToLocalDate(startMillis)
                        val end = pickerState.selectedEndDateMillis
                            ?.let(::utcMillisToLocalDate)
                            ?: start
                        onIntent(StatisticsIntent.CustomRangeSelected(start, end))
                    }
                },
                enabled = startMillis != null
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(StatisticsIntent.RangePickerDismissed) }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        DateRangePicker(
            state = pickerState,
            modifier = Modifier.weight(1f),
            // 기간 선택기는 원래 전체 화면용이라 제목에 위 여백이 없고 왼쪽이 64dp다.
            // 창으로 띄우므로 날짜 하나 선택 창(DatePickerDialog)과 같은 여백으로 맞춘다
            title = {
                DateRangePickerDefaults.DateRangePickerTitle(
                    displayMode = pickerState.displayMode,
                    modifier = Modifier.padding(PickerTitlePadding)
                )
            },
            // 기본 headline은 연도까지 붙은 긴 날짜 둘을 아무 데서나 줄바꿈해, 큰 글꼴에서 글자가 세로로 쪼개진다.
            // 상단 바와 같은 규칙으로 짧게 쓰고 "~" 뒤에서만 줄을 바꾼다
            headline = {
                RangeHeadline(
                    startMillis = startMillis,
                    endMillis = pickerState.selectedEndDateMillis,
                    today = today
                )
            }
        )
    }
}

/** 날짜 범위 선택 창 위쪽: 고르는 중인 범위. 아직 안 고른 쪽은 "시작일"·"종료일"로 보여 준다 */
@Composable
private fun RangeHeadline(startMillis: Long?, endMillis: Long?, today: LocalDate) {
    val start = startMillis?.let(::utcMillisToLocalDate)
    val end = endMillis?.let(::utcMillisToLocalDate)
    val text = when {
        start == null -> stringResource(
            R.string.statistics_period_range,
            stringResource(R.string.statistics_range_start_placeholder),
            stringResource(R.string.statistics_range_end_placeholder)
        )

        end == null -> stringResource(
            R.string.statistics_period_range,
            fullDate(start, withYear = start.year != today.year),
            stringResource(R.string.statistics_range_end_placeholder)
        )

        else -> customRangeLabel(start, end, today)
    }
    PeriodText(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        // 제목 "날짜 선택"과 같은 왼쪽 여백에 두고, 고를 때마다 스크린리더가 읽게 한다
        modifier = Modifier
            .padding(PickerHeadlinePadding)
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

/** 날짜 하나 선택 창(M3 DatePicker)의 제목·headline 여백 */
private val PickerTitlePadding = PaddingValues(start = 24.dp, end = 12.dp, top = 16.dp)
private val PickerHeadlinePadding = PaddingValues(start = 24.dp, end = 12.dp, bottom = 12.dp)

// DatePicker는 UTC 자정 기준 밀리초를 쓴다
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate()
