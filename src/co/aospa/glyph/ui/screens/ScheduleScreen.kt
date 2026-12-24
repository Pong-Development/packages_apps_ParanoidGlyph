/*
 * Copyright (C) 2024 Paranoid Android
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package co.aospa.glyph.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import co.aospa.glyph.Manager.GlyphScheduleManager
import co.aospa.glyph.R
import co.aospa.glyph.Utils.ServiceUtils
import co.aospa.glyph.ui.components.ClickPref
import co.aospa.glyph.ui.components.FooterHint
import co.aospa.glyph.ui.components.GlyphScaffold
import co.aospa.glyph.ui.components.InfoPref
import co.aospa.glyph.ui.components.MainSwitchBar
import co.aospa.glyph.ui.components.PrefCard
import co.aospa.glyph.ui.components.PrefIcon
import co.aospa.glyph.ui.components.prefGroup
import co.aospa.glyph.ui.state.rememberTicker
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale

private val CalendarDays = listOf(
    DayOfWeek.SUNDAY,
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
)

@Composable
fun ScheduleScreen() {
    val context = LocalContext.current
    val ticker = rememberTicker()

    data class ScheduleState(
        val enabled: Boolean,
        val days: Set<String>,
        val daysText: String,
        val start: Pair<Int, Int>,
        val end: Pair<Int, Int>,
        val status: Int,
    )

    val s = remember(ticker.value) {
        val enabled = GlyphScheduleManager.isScheduleEnabled(context)
        ScheduleState(
            enabled = enabled,
            days = GlyphScheduleManager.getScheduleDays(context).toSet(),
            daysText = GlyphScheduleManager.getScheduleDaysFormatted(context),
            start = GlyphScheduleManager.getScheduleStartHour(context) to
                    GlyphScheduleManager.getScheduleStartMinute(context),
            end = GlyphScheduleManager.getScheduleEndHour(context) to
                    GlyphScheduleManager.getScheduleEndMinute(context),
            status = when {
                !enabled -> R.string.glyph_settings_schedule_disabled
                !GlyphScheduleManager.isScheduleActiveToday(context) -> R.string.glyph_settings_schedule_not_active_today
                GlyphScheduleManager.isScheduleCurrentlyActive(context) -> R.string.glyph_settings_schedule_active
                else -> R.string.glyph_settings_schedule_inactive
            },
        )
    }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }

    GlyphScaffold(title = stringResource(R.string.glyph_settings_schedule_title)) {
        item(key = "switch") {
            MainSwitchBar(
                title = stringResource(R.string.glyph_settings_schedule_enable_title),
                summary = stringResource(R.string.glyph_settings_schedule_enable_summary),
                checked = s.enabled,
                onCheckedChange = {
                    GlyphScheduleManager.setScheduleEnabled(context, it)
                    if (!it) ServiceUtils.checkGlyphService()
                    ticker.bump()
                },
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        prefGroup("when") {
            item("days") { shape ->
                DaysPref(
                    shape = shape,
                    selected = s.days,
                    summary = s.daysText,
                    enabled = s.enabled,
                    onChange = {
                        GlyphScheduleManager.setScheduleDays(context, it)
                        ticker.bump()
                    },
                )
            }
            item("start") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_schedule_start_time_title),
                    summary = GlyphScheduleManager.formatTime(context, s.start.first, s.start.second),
                    icon = R.drawable.ic_hourglass_top,
                    enabled = s.enabled,
                    showChevron = true,
                    onClick = { editing = "start" },
                )
            }
            item("end") { shape ->
                ClickPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_schedule_end_time_title),
                    summary = GlyphScheduleManager.formatTime(context, s.end.first, s.end.second),
                    icon = R.drawable.ic_hourglass_bottom,
                    enabled = s.enabled,
                    showChevron = true,
                    onClick = { editing = "end" },
                )
            }
            item("status") { shape ->
                InfoPref(
                    shape = shape,
                    title = stringResource(R.string.glyph_settings_schedule_status_title),
                    summary = stringResource(s.status),
                    icon = R.drawable.ic_schedule,
                    active = s.status == R.string.glyph_settings_schedule_active,
                )
            }
        }

        item(key = "info") {
            FooterHint(stringResource(R.string.glyph_settings_schedule_info_summary))
        }
    }

    editing?.let { which ->
        val isStart = which == "start"
        val (h, m) = if (isStart) s.start else s.end
        val state = rememberTimePickerState(h, m, DateFormat.is24HourFormat(context))
        TimePickerDialog(
            onDismissRequest = { editing = null },
            title = {
                Text(
                    stringResource(
                        if (isStart) R.string.glyph_settings_schedule_start_time_title
                        else R.string.glyph_settings_schedule_end_time_title
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isStart) {
                            GlyphScheduleManager.setScheduleStartTime(context, state.hour, state.minute)
                        } else {
                            GlyphScheduleManager.setScheduleEndTime(context, state.hour, state.minute)
                        }
                        editing = null
                        ticker.bump()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { editing = null },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(android.R.string.cancel)) }
            },
        ) {
            TimePicker(state)
        }
    }
}

@Composable
private fun DaysPref(
    shape: Shape,
    selected: Set<String>,
    summary: String,
    enabled: Boolean,
    onChange: (Set<String>) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val first = remember(locale) { Calendar.getInstance(locale).firstDayOfWeek }
    val order = remember(first) { (0 until 7).map { (first + it - 1) % 7 } }
    PrefCard(shape) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrefIcon(R.drawable.ic_calendar_check, enabled = enabled, active = enabled && selected.isNotEmpty())
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.glyph_settings_active_days_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                order.forEachIndexed { pos, idx ->
                    val value = (idx + 1).toString()
                    val on = value in selected
                    val day = CalendarDays[idx]
                    val narrowLabel = remember(day, locale) {
                        day.getDisplayName(TextStyle.NARROW_STANDALONE, locale)
                    }
                    val fullName = remember(day, locale) {
                        day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                    }
                    ToggleButton(
                        checked = on,
                        onCheckedChange = { onChange(if (it) selected + value else selected - value) },
                        enabled = enabled,
                        shapes = when (pos) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            6 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = fullName },
                    ) {
                        Text(
                            text = narrowLabel,
                            maxLines = 1,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                }
            }
        }
    }
}
