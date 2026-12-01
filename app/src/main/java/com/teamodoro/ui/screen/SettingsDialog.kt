package com.teamodoro.ui.screen

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.teamodoro.R
import com.teamodoro.data.SoundEvent
import com.teamodoro.data.TransitionSound
import com.teamodoro.data.TransitionSoundRules
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.ThemeMode
import com.teamodoro.locale.LocaleManager
import com.teamodoro.ui.SoundChoiceUi
import com.teamodoro.ui.SoundSettingsState
import java.util.Locale

/** Settings for transition sounds, language and appearance. */
@Composable
fun SettingsDialog(
    state: SoundSettingsState,
    themeMode: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    schedule: SoundSchedule,
    onScheduleChange: (SoundSchedule) -> Unit,
    currentLanguageTag: String?,
    supportedLanguages: List<LocaleManager.AppLanguage>,
    onSoundSelected: (SoundEvent, TransitionSound) -> Unit,
    onOpenSystemLanguageSettings: (() -> Unit)?,
    onLanguageSelected: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingEvent by rememberSaveable { mutableStateOf<SoundEvent?>(null) }
    var fallbackEvent by rememberSaveable { mutableStateOf<SoundEvent?>(null) }
    val defaultUri = Settings.System.DEFAULT_NOTIFICATION_URI

    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val event = pendingEvent ?: return@rememberLauncherForActivityResult
        pendingEvent = null
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val picked = result.data?.let {
            IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        }
        onSoundSelected(
            event,
            TransitionSoundRules.fromPickerResult(picked?.toString(), defaultUri.toString()),
        )
    }

    fun launchPicker(event: SoundEvent, title: String) {
        val existingUri = when (val sound = state[event].sound) {
            TransitionSound.Silent -> null
            TransitionSound.Default -> defaultUri
            is TransitionSound.Custom -> Uri.parse(sound.uri)
        }
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, title)
        pendingEvent = event
        try {
            pickerLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            pendingEvent = null
            fallbackEvent = event
        }
    }

    var choosingAppearance by rememberSaveable { mutableStateOf(false) }
    val settingsScroll = rememberScrollState()
    val focusStartLabel = stringResource(R.string.sound_focus_start)
    val focusEndLabel = stringResource(R.string.sound_focus_end)
    fallbackEvent?.let { event ->
        SoundFallbackDialog(
            title = when (event) {
                SoundEvent.FOCUS_START -> focusStartLabel
                SoundEvent.FOCUS_END -> focusEndLabel
            },
            current = state[event].sound,
            onSelect = { sound ->
                onSoundSelected(event, sound)
                fallbackEvent = null
            },
            onDismiss = { fallbackEvent = null },
        )
        return
    }
    if (choosingAppearance) {
        AppearancePickerDialog(
            themeMode = themeMode,
            onSelect = { mode ->
                onThemeSelected(mode)
                choosingAppearance = false
            },
            onDismiss = { choosingAppearance = false },
        )
        return
    }

    var showWorkingHours by rememberSaveable { mutableStateOf(false) }
    if (showWorkingHours) {
        WorkingHoursDialog(schedule, onScheduleChange, onDismiss = { showWorkingHours = false })
        return
    }

    var choosingLanguage by rememberSaveable { mutableStateOf(false) }
    if (choosingLanguage) {
        LanguagePickerDialog(
            languages = supportedLanguages,
            currentTag = currentLanguageTag,
            onLanguageSelected = { tag ->
                choosingLanguage = false
                onLanguageSelected(tag)
            },
            onDismiss = { choosingLanguage = false },
        )
        return
    }

    val languageLabel = stringResource(R.string.settings_language_label)
    val languageValue = resolveLanguageLabel(currentLanguageTag, supportedLanguages)
        ?: stringResource(R.string.settings_language_system_default)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(settingsScroll)) {
                SettingsSectionHeading(stringResource(R.string.settings_section_sound))
                SoundRow(
                    label = focusStartLabel,
                    choice = state.focusStart,
                    onClick = { launchPicker(SoundEvent.FOCUS_START, focusStartLabel) },
                )
                SoundRow(
                    label = focusEndLabel,
                    choice = state.focusEnd,
                    onClick = { launchPicker(SoundEvent.FOCUS_END, focusEndLabel) },
                )
                SettingsRow(
                    label = stringResource(R.string.working_hours),
                    value = when {
                        !schedule.enabled -> stringResource(R.string.hours_unrestricted)
                        schedule.days.isEmpty() || schedule.start == schedule.end -> stringResource(R.string.sound_silent)
                        else -> stringResource(R.string.hours_range, formatTime(schedule.start), formatTime(schedule.end))
                    },
                    onClick = { showWorkingHours = true },
                )
                SettingsSectionHeading(
                    text = stringResource(R.string.settings_section_app_preferences),
                    modifier = Modifier.padding(top = 12.dp),
                )
                SettingsRow(
                    label = languageLabel,
                    value = languageValue,
                    onClick = onOpenSystemLanguageSettings ?: { choosingLanguage = true },
                )
                SettingsRow(
                    label = stringResource(R.string.settings_appearance_label),
                    value = stringResource(themeMode.labelRes()),
                    onClick = { choosingAppearance = true },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_close))
            }
        },
    )
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.appearance_system
    ThemeMode.LIGHT -> R.string.appearance_light
    ThemeMode.DARK -> R.string.appearance_dark
}

@Composable
private fun AppearancePickerDialog(
    themeMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_appearance_label)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    ChoiceRow(stringResource(mode.labelRes()), mode == themeMode) { onSelect(mode) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun SoundFallbackDialog(
    title: String,
    current: TransitionSound,
    onSelect: (TransitionSound) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.sound_picker_unavailable))
                Column(modifier = Modifier.selectableGroup()) {
                    ChoiceRow(stringResource(R.string.sound_default), current == TransitionSound.Default) {
                        onSelect(TransitionSound.Default)
                    }
                    ChoiceRow(stringResource(R.string.sound_silent), current == TransitionSound.Silent) {
                        onSelect(TransitionSound.Silent)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun SoundRow(
    label: String,
    choice: SoundChoiceUi,
    onClick: () -> Unit,
) {
    val choiceName = when (choice.sound) {
        TransitionSound.Default -> stringResource(R.string.sound_default)
        TransitionSound.Silent -> stringResource(R.string.sound_silent)
        is TransitionSound.Custom -> choice.customTitle ?: stringResource(R.string.sound_default)
    }
    SettingsRow(label, choiceName, onClick)
}

@Composable
private fun SettingsSectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SettingsRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$label: $value" }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun resolveLanguageLabel(
    currentLanguageTag: String?,
    supportedLanguages: List<LocaleManager.AppLanguage>,
): String? = supportedLanguages
    .firstOrNull { it.tag == currentLanguageTag }
    ?.displayName
    ?: currentLanguageTag?.let { Locale.forLanguageTag(it).getDisplayName(Locale.forLanguageTag(it)) }

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 320)
@Composable
private fun SettingsUkrainianLanguagePreview() {
    com.teamodoro.ui.theme.AppTheme(
        phase = com.teamodoro.domain.TimerPhase.WORK,
        themeMode = ThemeMode.LIGHT,
    ) {
        SettingsDialog(
            state = SoundSettingsState(),
            themeMode = ThemeMode.SYSTEM,
            onThemeSelected = {},
            schedule = SoundSchedule(),
            onScheduleChange = {},
            currentLanguageTag = "uk",
            supportedLanguages = listOf(LocaleManager.AppLanguage(tag = "uk", displayName = "Українська")),
            onSoundSelected = { _, _ -> },
            onOpenSystemLanguageSettings = null,
            onLanguageSelected = {},
            onDismiss = {},
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 320, locale = "es")
@Composable
private fun SettingsSpanishSystemDefaultPreview() {
    com.teamodoro.ui.theme.AppTheme(
        phase = com.teamodoro.domain.TimerPhase.WORK,
        themeMode = ThemeMode.LIGHT,
    ) {
        SettingsDialog(
            state = SoundSettingsState(),
            themeMode = ThemeMode.SYSTEM,
            onThemeSelected = {},
            schedule = SoundSchedule(),
            onScheduleChange = {},
            currentLanguageTag = null,
            supportedLanguages = emptyList(),
            onSoundSelected = { _, _ -> },
            onOpenSystemLanguageSettings = null,
            onLanguageSelected = {},
            onDismiss = {},
        )
    }
}
