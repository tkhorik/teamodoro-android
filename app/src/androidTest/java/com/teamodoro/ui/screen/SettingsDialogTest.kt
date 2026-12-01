package com.teamodoro.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamodoro.R
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.ThemeMode
import com.teamodoro.domain.TimerPhase
import com.teamodoro.domain.TimerState
import com.teamodoro.locale.LocaleManager
import com.teamodoro.ui.SoundSettingsState
import com.teamodoro.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val languages = listOf(
        LocaleManager.AppLanguage(tag = null, displayName = null),
        LocaleManager.AppLanguage(tag = "en", displayName = "English"),
        LocaleManager.AppLanguage(tag = "uk", displayName = "Українська"),
    )

    @Test
    fun timerScreenOpensSettingsWithoutMainScreenLanguageControl() {
        composeRule.setContent {
            TestTimer(currentTag = "uk")
        }

        composeRule.onNodeWithText("Українська").assertDoesNotExist()
        settingsButton.performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_title)).fetchSemanticsNode()
        composeRule.onNodeWithText(context.getString(R.string.settings_section_sound)).fetchSemanticsNode()
        composeRule.onNodeWithText(context.getString(R.string.settings_section_app_preferences)).fetchSemanticsNode()
    }

    @Test
    fun appearanceShowsSavedModeAndAppliesEachChoiceOnce() {
        val current = mutableStateOf(ThemeMode.SYSTEM)
        val selections = mutableListOf<ThemeMode>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val appearance = context.getString(R.string.settings_appearance_label)
        val choices = mapOf(
            ThemeMode.SYSTEM to context.getString(R.string.appearance_system),
            ThemeMode.LIGHT to context.getString(R.string.appearance_light),
            ThemeMode.DARK to context.getString(R.string.appearance_dark),
        )
        composeRule.setContent {
            AppTheme(phase = TimerPhase.WORK, themeMode = ThemeMode.DARK) {
                SettingsDialog(
                    state = SoundSettingsState(),
                    schedule = SoundSchedule(),
                    onScheduleChange = {},
                    themeMode = current.value,
                    onThemeSelected = {
                        selections.add(it)
                        current.value = it
                    },
                    currentLanguageTag = null,
                    supportedLanguages = languages,
                    onSoundSelected = { _, _ -> },
                    onOpenSystemLanguageSettings = null,
                    onLanguageSelected = {},
                    onDismiss = {},
                )
            }
        }

        val expected = mutableListOf<ThemeMode>()
        for (next in listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)) {
            val saved = current.value
            composeRule.onNodeWithContentDescription("$appearance: ${choices.getValue(saved)}")
                .assertHasClickAction().performScrollTo().performClick()
            composeRule.onAllNodes(isSelectable()).assertCountEquals(3)
            choices.forEach { (mode, label) ->
                val option = composeRule.onNodeWithText(label)
                if (mode == saved) option.assertIsSelected() else option.assertIsNotSelected()
            }
            composeRule.onNodeWithText(choices.getValue(next)).performClick()
            expected.add(next)
            composeRule.runOnIdle { assertEquals(expected, selections) }
        }

        val systemRow = composeRule.onNodeWithContentDescription("$appearance: ${choices.getValue(ThemeMode.SYSTEM)}")
        systemRow.performScrollTo().performClick()
        composeRule.onNodeWithText(context.getString(android.R.string.cancel), ignoreCase = true).performClick()
        systemRow.assertHasClickAction()
        composeRule.runOnIdle { assertEquals(expected, selections) }
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val settingsButton get() = composeRule.onNodeWithContentDescription(context.getString(R.string.settings_open))
    private val systemDefault get() = context.getString(R.string.settings_language_system_default)

    private fun languageRow(value: String) = composeRule.onNodeWithContentDescription(
        "${context.getString(R.string.settings_language_label)}: $value",
    )

    @Test
    fun inAppPickerRestoresAndReturnsToSettingsForCancelAndBothSelections() {
        val current = mutableStateOf<String?>("uk")
        val selections = mutableListOf<String?>()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TestTimer(current.value, onLanguageSelected = {
                selections.add(it)
                current.value = it
            })
        }

        composeRule.onNodeWithText("Українська").assertDoesNotExist()
        settingsButton.performClick()
        restoration.emulateSavedInstanceStateRestore()
        val row = languageRow("Українська")
        row.performScrollTo().assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onAllNodes(isDialog()).assertCountEquals(1)
        row.assertDoesNotExist()
        composeRule.onNodeWithText("Українська").assertIsSelected()
        composeRule.onNodeWithText(context.getString(android.R.string.cancel), ignoreCase = true).performClick()
        row.assertExists()
        composeRule.onNodeWithText("Українська").assertExists()
        composeRule.runOnIdle { assertEquals(emptyList<String?>(), selections) }

        row.performScrollTo().performClick()
        composeRule.onNodeWithText("English").performClick()
        restoration.emulateSavedInstanceStateRestore()
        languageRow("English").performScrollTo().performClick()
        composeRule.onNodeWithText("English").assertIsSelected()
        composeRule.onNodeWithText(systemDefault).performClick()
        restoration.emulateSavedInstanceStateRestore()
        languageRow(systemDefault).assertExists()
        composeRule.onNodeWithText(systemDefault).assertExists()
        composeRule.runOnIdle { assertEquals(listOf("en", null), selections) }

        composeRule.onNodeWithText(context.getString(android.R.string.ok), ignoreCase = true).performClick()
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)
        settingsButton.performClick()
        languageRow(systemDefault).assertExists()
    }

    @Test
    fun systemLanguageSettingsLaunchesOnlyOnTapAndShowsRefreshedValue() {
        val current = mutableStateOf<String?>(null)
        var launches = 0
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TestTimer(current.value, onOpenSystemLanguageSettings = { launches++ })
        }

        settingsButton.performClick()
        languageRow(systemDefault).performScrollTo().assertHasClickAction().performClick()
        composeRule.runOnIdle {
            assertEquals(1, launches)
            current.value = "uk"
        }
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onAllNodes(isDialog()).assertCountEquals(1)
        composeRule.runOnIdle { assertEquals(1, launches) }
        languageRow("Українська").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(2, launches) }
        composeRule.onNodeWithText(context.getString(android.R.string.ok), ignoreCase = true).performClick()
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Composable
    private fun TestTimer(
        currentTag: String?,
        onOpenSystemLanguageSettings: (() -> Unit)? = null,
        onLanguageSelected: (String?) -> Unit = {},
    ) {
        AppTheme(phase = TimerPhase.WORK, themeMode = ThemeMode.LIGHT) {
            TimerScreen(
                state = TimerState(phase = TimerPhase.WORK, remainingMillis = 17 * 60_000L, cyclePosition = 8 * 60_000L),
                isTracking = false,
                onStart = {},
                onStop = {},
                onInvite = {},
                currentLanguageTag = currentTag,
                supportedLanguages = languages,
                onOpenSystemLanguageSettings = onOpenSystemLanguageSettings,
                onLanguageSelected = onLanguageSelected,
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
}
