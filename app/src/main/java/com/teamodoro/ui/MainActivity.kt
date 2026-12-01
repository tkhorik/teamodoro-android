package com.teamodoro.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamodoro.R
import com.teamodoro.ui.screen.LanguagePickerDialog
import com.teamodoro.ui.screen.TimerScreen
import com.teamodoro.ui.theme.AppTheme
import dagger.hilt.android.AndroidEntryPoint

// AppCompatActivity, not ComponentActivity: AppCompatDelegate.setApplicationLocales()
// (see LocaleManager) only takes effect on API 26-32 when the activity extends
// AppCompatActivity — a plain ComponentActivity silently no-ops there. Compose
// works the same either way, so this costs nothing on API 33+.
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: TimerViewModel by viewModels()
    private val themeViewModel: ThemeViewModel by viewModels()
    private val soundSettingsViewModel: SoundSettingsViewModel by viewModels()

    private var notificationAccess by mutableStateOf(NotificationAccess.FirstRequest)
    private val permissionHistory by lazy { getPreferences(MODE_PRIVATE) }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (granted || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    permissionHistory.edit().putBoolean(KEY_NOTIFICATION_DECISION, true).apply()
                }
                notificationAccess = currentNotificationAccess()
                if (granted && notificationAccess == NotificationAccess.Allowed) viewModel.startTimer()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationAccess = currentNotificationAccess()

        setContent {
            val state by viewModel.timerState.collectAsStateWithLifecycle()
            val isTracking by viewModel.isTracking.collectAsStateWithLifecycle()
            val currentLanguageTag by viewModel.currentLanguageTag.collectAsStateWithLifecycle()
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val soundSettings by soundSettingsViewModel.state.collectAsStateWithLifecycle()
            val schedule by soundSettingsViewModel.schedule.collectAsStateWithLifecycle()
            val focusTickEnabled by soundSettingsViewModel.focusTickEnabled.collectAsStateWithLifecycle()
            var showLanguageDialog by remember { mutableStateOf(false) }

            AppTheme(phase = state.phase, themeMode = themeMode) {
                TimerScreen(
                    state = state,
                    isTracking = isTracking,
                    notificationAccess = notificationAccess,
                    onStart = ::enableNotifications,
                    onNotificationSettings = ::openNotificationSettings,
                    onStop = viewModel::stopTimer,
                    onInvite = { startActivity(invitationChooser(this)) },
                    currentLanguageTag = currentLanguageTag,
                    supportedLanguages = viewModel.supportedLanguages,
                    onLanguageRowClick = {
                        // API 33+: the OS has its own per-app language screen — prefer
                        // it, since it also covers other locale-aware apps at once.
                        // Below that there is no such screen, so fall back to an
                        // in-app picker backed by AppCompatDelegate.
                        if (viewModel.systemLanguagePickerAvailable) {
                            startActivity(viewModel.systemLanguageSettingsIntent())
                        } else {
                            showLanguageDialog = true
                        }
                    },
                    themeMode = themeMode,
                    onThemeSelected = themeViewModel::setThemeMode,
                    onThemeToggle = themeViewModel::toggleTheme,
                    soundSettings = soundSettings,
                    schedule = schedule,
                    onScheduleChange = soundSettingsViewModel::setSchedule,
                    onSoundSelected = soundSettingsViewModel::setSound,
                    focusTickEnabled = focusTickEnabled,
                    onFocusTickToggle = soundSettingsViewModel::setFocusTickEnabled,
                )

                if (showLanguageDialog) {
                    LanguagePickerDialog(
                        languages = viewModel.supportedLanguages,
                        currentTag = currentLanguageTag,
                        onLanguageSelected = { tag ->
                            viewModel.setLanguage(tag)
                            showLanguageDialog = false
                        },
                        onDismiss = { showLanguageDialog = false },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // On Android 13+, the language may have been changed in the system
        // Settings screen opened from this Activity. The ViewModel survives a
        // configuration change, so refresh its selection label on return.
        viewModel.refreshCurrentLanguage()
        notificationAccess = currentNotificationAccess()
    }

    private fun currentNotificationAccess(): NotificationAccess {
        val runtimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val permission = Manifest.permission.POST_NOTIFICATIONS
        return NotificationAccess.resolve(
            granted = if (runtimePermission) {
                ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
            } else null,
            showRationale = runtimePermission && shouldShowRequestPermissionRationale(permission),
            hadDecision = if (permissionHistory.contains(KEY_NOTIFICATION_DECISION)) {
                permissionHistory.getBoolean(KEY_NOTIFICATION_DECISION, false)
            } else null,
        )
    }

    private fun enableNotifications() {
        notificationAccess = currentNotificationAccess()
        when (notificationAccess) {
            NotificationAccess.Allowed -> viewModel.startTimer()
            NotificationAccess.SettingsOnly -> openNotificationSettings()
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // An upgraded install can already have a denial even without local history.
                val knownDecision = notificationAccess == NotificationAccess.Retry
                permissionHistory.edit().putBoolean(KEY_NOTIFICATION_DECISION, knownDecision).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun openNotificationSettings() {
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    private companion object {
        const val KEY_NOTIFICATION_DECISION = "notification_permission_decision_observed"
    }
}

internal fun invitationChooser(context: Context): Intent {
    val invitation = context.getString(R.string.invitation_message, context.getString(R.string.install_url))
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, invitation)
    }
    return Intent.createChooser(send, null)
}
