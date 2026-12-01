package com.teamodoro.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teamodoro.R
import com.teamodoro.data.SoundEvent
import com.teamodoro.data.TransitionSound
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.TimerPhase
import com.teamodoro.domain.TimerState
import com.teamodoro.domain.ThemeMode
import com.teamodoro.locale.LocaleManager
import com.teamodoro.ui.NotificationAccess
import com.teamodoro.ui.SoundSettingsState
import com.teamodoro.ui.theme.AppTheme

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun TimerScreen(
    state: TimerState,
    isTracking: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onInvite: () -> Unit,
    currentLanguageTag: String?,
    supportedLanguages: List<LocaleManager.AppLanguage>,
    onOpenSystemLanguageSettings: (() -> Unit)?,
    onLanguageSelected: (String?) -> Unit,
    themeMode: ThemeMode,
    onThemeToggle: () -> Unit,
    onThemeSelected: (ThemeMode) -> Unit,
    soundSettings: SoundSettingsState,
    schedule: SoundSchedule,
    onScheduleChange: (SoundSchedule) -> Unit,
    onSoundSelected: (SoundEvent, TransitionSound) -> Unit,
    focusTickEnabled: Boolean,
    onFocusTickToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    notificationAccess: NotificationAccess = NotificationAccess.Allowed,
    onNotificationSettings: () -> Unit = {},
) {
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        modifier = Modifier.clickable(
                            onClickLabel = stringResource(R.string.about_open_label),
                            role = Role.Button,
                            onClick = { showAbout = true },
                        ),
                    )
                },
                actions = {
                    IconButton(onClick = onInvite) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = stringResource(R.string.invite_teammate),
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings_open),
                        )
                    }
                    ThemeToggleButton(
                        themeMode = themeMode,
                        onClick = onThemeToggle,
                    )
                },
            )
        },
    ) { innerPadding ->
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            // Scrollable so every control stays reachable on short windows,
            // landscape and large font scales. The minimum height keeps the
            // content centred when it does fit.
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    PhaseLabel(phase = state.phase)

                    Spacer(modifier = Modifier.height(40.dp))

                    TimerRing(state = state)

                    Spacer(modifier = Modifier.height(48.dp))

                    ControlButtons(
                        isTracking = isTracking,
                        notificationAccess = notificationAccess,
                        onNotificationSettings = onNotificationSettings,
                        onStart = onStart,
                        onStop = onStop,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    FocusTickToggle(
                        enabled = focusTickEnabled,
                        onToggle = onFocusTickToggle,
                    )

                }
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    if (showSettings) {
        SettingsDialog(
            state = soundSettings,
            themeMode = themeMode,
            onThemeSelected = onThemeSelected,
            schedule = schedule,
            onScheduleChange = onScheduleChange,
            currentLanguageTag = currentLanguageTag,
            supportedLanguages = supportedLanguages,
            onSoundSelected = onSoundSelected,
            onOpenSystemLanguageSettings = onOpenSystemLanguageSettings,
            onLanguageSelected = onLanguageSelected,
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun ThemeToggleButton(
    themeMode: ThemeMode,
    onClick: () -> Unit,
) {
    val systemIsDark = androidx.compose.foundation.isSystemInDarkTheme()
    val activeDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemIsDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val contentDescription = stringResource(
        if (activeDarkTheme) R.string.theme_switch_to_light else R.string.theme_switch_to_dark,
    )

    IconButton(onClick = onClick) {
        Icon(
            imageVector = if (activeDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = contentDescription,
        )
    }
}

@Composable
private fun PhaseLabel(phase: TimerPhase) {
    val labelRes = if (phase == TimerPhase.WORK) R.string.phase_focus else R.string.phase_break
    Text(
        text = stringResource(labelRes),
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun TimerRing(state: TimerState) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction,
        animationSpec = tween(durationMillis = 500),
        label = "timerProgress",
    )

    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.size(220.dp),
            strokeWidth = 12.dp,
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primaryContainer,
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = state.remainingMillis.toMinutesSeconds(),
                fontSize = 52.sp,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.timer_remaining),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun ControlButtons(
    notificationAccess: NotificationAccess,
    onNotificationSettings: () -> Unit,
    isTracking: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    // The cycle runs whether or not this device is watching it, so these
    // buttons control the notifications and the tile, not the timer itself.
    if (notificationAccess.showBlocked(isTracking)) {
        Text(
            text = stringResource(R.string.notifications_blocked),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
    if (isTracking) {
        OutlinedButton(onClick = onStop) {
            Text(stringResource(R.string.btn_notifications_stop))
        }
    } else {
        Button(onClick = onStart) {
            val label = when (notificationAccess) {
                NotificationAccess.SettingsOnly -> R.string.notification_settings
                NotificationAccess.Retry, NotificationAccess.RetryOrSettings -> R.string.retry_notifications
                else -> R.string.btn_notifications_start
            }
            Text(stringResource(label))
        }
        if (notificationAccess == NotificationAccess.RetryOrSettings) {
            TextButton(onClick = onNotificationSettings) {
                Text(stringResource(R.string.notification_settings))
            }
        }
    }
}

@Composable
private fun FocusTickToggle(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val description = stringResource(R.string.focus_tick_description)

    // One touch and accessibility target: the row toggles, the Switch only shows.
    Row(
        modifier = Modifier
            .toggleable(
                value = enabled,
                role = Role.Switch,
                onValueChange = onToggle,
            )
            .semantics { contentDescription = description }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.focus_tick_label),
            // The row's content description already announces the label.
            modifier = Modifier
                .weight(1f, fill = false)
                .clearAndSetSemantics {},
            style = MaterialTheme.typography.bodyLarge,
        )
        Switch(
            checked = enabled,
            onCheckedChange = null,
        )
    }
}

private fun Long.toMinutesSeconds(): String {
    val totalSeconds = this / 1_000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

@Preview(showBackground = true)
@Composable
private fun TimerScreenWorkPreview() {
    AppTheme(phase = TimerPhase.WORK, themeMode = ThemeMode.LIGHT) {
        TimerScreen(
            state = TimerState(
                phase = TimerPhase.WORK,
                remainingMillis = 17 * 60 * 1000L,
                cyclePosition = 8 * 60 * 1000L,
            ),
            isTracking = true,
            onStart = {},
            onStop = {},
            onInvite = {},
            currentLanguageTag = null,
            supportedLanguages = emptyList(),
            onOpenSystemLanguageSettings = null,
            onLanguageSelected = {},
            themeMode = ThemeMode.LIGHT,
            onThemeToggle = {},
            onThemeSelected = {},
            soundSettings = SoundSettingsState(),
            schedule = SoundSchedule(),
            onScheduleChange = {},
            onSoundSelected = { _, _ -> },
            focusTickEnabled = true,
            onFocusTickToggle = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TimerScreenBreakPreview() {
    AppTheme(phase = TimerPhase.BREAK, themeMode = ThemeMode.DARK) {
        TimerScreen(
            state = TimerState(
                phase = TimerPhase.BREAK,
                remainingMillis = 3 * 60 * 1000L,
                cyclePosition = 27 * 60 * 1000L,
            ),
            isTracking = false,
            onStart = {},
            onStop = {},
            onInvite = {},
            currentLanguageTag = null,
            supportedLanguages = emptyList(),
            onOpenSystemLanguageSettings = null,
            onLanguageSelected = {},
            themeMode = ThemeMode.DARK,
            onThemeToggle = {},
            onThemeSelected = {},
            soundSettings = SoundSettingsState(),
            schedule = SoundSchedule(),
            onScheduleChange = {},
            onSoundSelected = { _, _ -> },
            focusTickEnabled = false,
            onFocusTickToggle = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun TimerScreenShortPreview() {
    AppTheme(phase = TimerPhase.WORK, themeMode = ThemeMode.LIGHT) {
        TimerScreen(
            state = TimerState(
                phase = TimerPhase.WORK,
                remainingMillis = 17 * 60 * 1000L,
                cyclePosition = 8 * 60 * 1000L,
            ),
            isTracking = true,
            onStart = {},
            onStop = {},
            onInvite = {},
            currentLanguageTag = null,
            supportedLanguages = emptyList(),
            onOpenSystemLanguageSettings = null,
            onLanguageSelected = {},
            themeMode = ThemeMode.LIGHT,
            onThemeToggle = {},
            onThemeSelected = {},
            soundSettings = SoundSettingsState(),
            schedule = SoundSchedule(),
            onScheduleChange = {},
            onSoundSelected = { _, _ -> },
            focusTickEnabled = false,
            onFocusTickToggle = {},
        )
    }
}
