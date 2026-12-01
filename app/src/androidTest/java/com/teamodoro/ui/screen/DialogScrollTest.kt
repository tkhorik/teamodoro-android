package com.teamodoro.ui.screen

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamodoro.R
import com.teamodoro.data.TransitionSound
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.ThemeMode
import com.teamodoro.locale.LocaleManager.AppLanguage
import com.teamodoro.ui.SoundChoiceUi
import com.teamodoro.ui.SoundSettingsState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DialogScrollTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun settingsScrollsToLanguageWithoutMovingTitleOrClose() {
        var clicks = 0
        // A long ringtone title forces overflow independently of the test device's height.
        val sound = SoundChoiceUi(TransitionSound.Custom("content://sounds/1"), "Chime\n".repeat(100))
        compose.setContent {
            SettingsDialog(
                state = SoundSettingsState(focusStart = sound),
                themeMode = ThemeMode.SYSTEM,
                onThemeSelected = {},
                schedule = SoundSchedule(),
                onScheduleChange = {},
                currentLanguageTag = null,
                supportedLanguages = emptyList(),
                onSoundSelected = { _, _ -> },
                onOpenSystemLanguageSettings = { clicks++ },
                onLanguageSelected = {},
                onDismiss = {},
            )
        }

        val label = context.getString(R.string.settings_language_label)
        val value = context.getString(R.string.settings_language_system_default)
        val row = compose.onNodeWithContentDescription("$label: $value")
        row.assertIsNotDisplayed()
        row.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_close)).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, clicks) }
        row.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun languagePickerScrollsToLastChoiceWithoutMovingTitleOrCancel() {
        val languages = listOf(AppLanguage(null, null)) +
            (1..100).map { AppLanguage("x-test-$it", "Language $it") }
        val selections = mutableListOf<String?>()
        compose.setContent {
            LanguagePickerDialog(
                languages = languages,
                currentTag = null,
                onLanguageSelected = { selections.add(it) },
                onDismiss = {},
            )
        }

        compose.onNodeWithText(context.getString(R.string.settings_language_system_default))
            .assertIsSelected().assertIsDisplayed()
        val last = compose.onNodeWithText(languages.last().displayName!!)
        last.assertIsNotDisplayed()
        last.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_language_dialog_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(android.R.string.cancel)).assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<String?>(), selections) }
        last.performTouchInput { click() }
        compose.runOnIdle { assertEquals(listOf(languages.last().tag), selections) }
    }
}
