package com.teamodoro.ui.screen

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamodoro.R
import com.teamodoro.data.SoundEvent
import com.teamodoro.data.TransitionSound
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.ThemeMode
import com.teamodoro.domain.TimerPhase
import com.teamodoro.ui.SoundChoiceUi
import com.teamodoro.ui.SoundSettingsState
import com.teamodoro.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsSoundPickerTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val start = context.getString(R.string.sound_focus_start)
    private val end = context.getString(R.string.sound_focus_end)
    private val default = context.getString(R.string.sound_default)
    private val silent = context.getString(R.string.sound_silent)
    private val explanation = context.getString(R.string.sound_picker_unavailable)
    private val chime = TransitionSound.Custom("content://media/internal/audio/media/1")
    private val bell = TransitionSound.Custom("content://media/internal/audio/media/2")
    private val selections = mutableListOf<Pair<SoundEvent, TransitionSound>>()

    @Test
    fun missingPickerAppliesChoicesOnlyToTappedRows() {
        showSettings { throw ActivityNotFoundException() }

        row(start, default).performClick()
        assertChooser(start)
        compose.onNodeWithText(default).assertIsSelected()
        compose.onNodeWithText(silent).performClick()
        row(start, silent).assertExists()
        row(end, "Chime").assertExists()

        row(end, "Chime").performClick()
        assertChooser(end)
        compose.onNodeWithText(default).assertIsNotSelected().performClick()
        row(start, silent).assertExists()
        row(end, default).assertExists()
        val expected = listOf(
            SoundEvent.FOCUS_START to TransitionSound.Silent,
            SoundEvent.FOCUS_END to TransitionSound.Default,
        )
        assertEquals(expected, selections)
    }

    @Test
    fun dismissingFallbackPreservesCustomSoundAndNextTapTargetsOtherRow() {
        showSettings { throw ActivityNotFoundException() }

        row(end, "Chime").performClick()
        assertChooser(end)
        compose.onNodeWithText(default).assertIsNotSelected()
        compose.onNodeWithText(silent).assertIsNotSelected()
        compose.onNodeWithText(context.getString(android.R.string.cancel), ignoreCase = true).performClick()
        row(end, "Chime").assertExists()
        row(start, default).performClick()
        assertChooser(start)
        assertTrue(selections.isEmpty())
    }

    @Test
    fun supportedPickerReceivesCurrentSoundAndOnlyAcceptedResultChangesSettings() {
        val requests = mutableListOf<Intent>()
        showSettings { intent ->
            requests += intent
            if (requests.size == 1) {
                val picked = Intent().putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.parse(bell.uri))
                ActivityResult(Activity.RESULT_OK, picked)
            } else {
                ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }

        row(start, default).performClick()
        row(start, "Bell").assertExists()
        row(end, "Chime").performClick()
        row(start, "Bell").assertExists()
        row(end, "Chime").assertExists()
        compose.onNodeWithText(explanation).assertDoesNotExist()
        assertEquals(listOf(SoundEvent.FOCUS_START to bell), selections)
        assertEquals(2, requests.size)
        assertPickerRequest(requests[0], start, Settings.System.DEFAULT_NOTIFICATION_URI)
        assertPickerRequest(requests[1], end, Uri.parse(chime.uri))
    }

    private fun row(title: String, value: String) = compose.onNodeWithContentDescription("$title: $value")

    private fun assertChooser(title: String) {
        compose.onNodeWithText(title).assertExists()
        compose.onNodeWithText(explanation).assertExists()
        compose.onAllNodes(isSelectable()).assertCountEquals(2)
        compose.onNodeWithText(default).assertHasClickAction()
        compose.onNodeWithText(silent).assertHasClickAction()
    }

    private fun assertPickerRequest(intent: Intent, title: String, existing: Uri) {
        assertEquals(RingtoneManager.ACTION_RINGTONE_PICKER, intent.action)
        assertEquals(title, intent.getStringExtra(RingtoneManager.EXTRA_RINGTONE_TITLE))
        assertEquals(RingtoneManager.TYPE_NOTIFICATION, intent.getIntExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, -1))
        assertTrue(intent.getBooleanExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false))
        assertTrue(intent.getBooleanExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false))
        val existingUri = IntentCompat.getParcelableExtra(intent, RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri::class.java)
        assertEquals(existing, existingUri)
    }

    private fun showSettings(launch: (Intent) -> ActivityResult) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    val result = launch(contract.createIntent(context, input))
                    dispatchResult(requestCode, result.resultCode, result.data)
                }
            }
        }
        compose.setContent {
            var state by remember { mutableStateOf(SoundSettingsState(focusEnd = SoundChoiceUi(chime, "Chime"))) }
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                AppTheme(phase = TimerPhase.WORK, themeMode = ThemeMode.LIGHT) {
                    SettingsDialog(
                        state = state,
                        themeMode = ThemeMode.LIGHT,
                        onThemeSelected = {},
                        schedule = SoundSchedule(),
                        onScheduleChange = {},
                        currentLanguageTag = null,
                        supportedLanguages = emptyList(),
                        onSoundSelected = { event, sound ->
                            selections += event to sound
                            val choice = SoundChoiceUi(sound, if (sound == bell) "Bell" else null)
                            state = when (event) {
                                SoundEvent.FOCUS_START -> state.copy(focusStart = choice)
                                SoundEvent.FOCUS_END -> state.copy(focusEnd = choice)
                            }
                        },
                        onOpenSystemLanguageSettings = null,
                        onLanguageSelected = {},
                        onDismiss = {},
                    )
                }
            }
        }
    }
}
