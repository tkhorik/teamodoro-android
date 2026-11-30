package com.teamodoro.ui.screen

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teamodoro.R
import com.teamodoro.domain.SoundSchedule
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Date
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkingHoursDialog(
    schedule: SoundSchedule,
    onChange: (SoundSchedule) -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    var editingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.working_hours)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                        value = schedule.enabled,
                        role = Role.Switch,
                        onValueChange = { onChange(schedule.copy(enabled = it)) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.hours_enable), Modifier.weight(1f))
                    Switch(checked = schedule.enabled, onCheckedChange = null)
                }
                Text(
                    stringResource(R.string.hours_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                if (schedule.enabled) {
                    val firstDay = WeekFields.of(locale).firstDayOfWeek
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(7) { offset ->
                            val day = firstDay.plus(offset.toLong())
                            val selected = day in schedule.days
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val days = if (selected) schedule.days - day else schedule.days + day
                                    onChange(schedule.copy(days = days))
                                },
                                leadingIcon = {
                                    val iconSize = Modifier.size(FilterChipDefaults.IconSize)
                                    if (selected) Icon(Icons.Default.Check, null, iconSize) else Spacer(iconSize)
                                },
                                label = { Text(day.getDisplayName(TextStyle.SHORT_STANDALONE, locale)) },
                                modifier = Modifier.semantics {
                                    contentDescription = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                                },
                            )
                        }
                    }
                    TimeRow(stringResource(R.string.hours_start), schedule.start) { editingStart = true }
                    TimeRow(stringResource(R.string.hours_end), schedule.end) { editingStart = false }
                    val hint = when {
                        schedule.days.isEmpty() || schedule.start == schedule.end -> R.string.hours_empty
                        schedule.end < schedule.start -> R.string.hours_overnight
                        else -> null
                    }
                    if (hint != null) Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        },
    )

    editingStart?.let { start ->
        val context = LocalContext.current
        DisposableEffect(start, context) {
            val initial = if (start) schedule.start else schedule.end
            val picker = TimePickerDialog(context, { _, hour, minute ->
                val time = LocalTime.of(hour, minute)
                onChange(if (start) schedule.copy(start = time) else schedule.copy(end = time))
            }, initial.hour, initial.minute, DateFormat.is24HourFormat(context))
            picker.setOnDismissListener { editingStart = null }
            picker.show()
            onDispose {
                picker.setOnDismissListener(null)
                picker.dismiss()
            }
        }
    }
}

@Composable
private fun TimeRow(label: String, time: LocalTime, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, Modifier.weight(1f))
        Text(formatTime(time), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun formatTime(time: LocalTime): String {
    // Format a time of day, not an instant that could fall in a DST gap.
    val formatter = DateFormat.getTimeFormat(LocalContext.current)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(time.toSecondOfDay() * 1_000L))
}
