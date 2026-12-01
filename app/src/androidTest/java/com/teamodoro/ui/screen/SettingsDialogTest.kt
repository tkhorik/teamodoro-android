package com.teamodoro.ui.screen

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamodoro.R
import com.teamodoro.data.SoundEvent
import com.teamodoro.data.TransitionSound
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.ThemeMode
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
        LocaleManager.AppLanguage(tag = "uk", displayName = "Українська"),
    )

    @Test
    fun timerScreenOpensSettingsWithoutMainScreenLanguageControl() {
        composeRule.setContent {
            AppTheme(phase = com.teamodoro.domain.TimerPhase.WORK, themeMode = ThemeMode.LIGHT) {
                TimerScreen(
                    state = com.teamodoro.domain.TimerState(
                        phase = com.teamodoro.domain.TimerPhase.WORK,
                        remainingMillis = 17 * 60 * 1000L,
                        cyclePosition = 8 * 60 * 1000L,
                    ),
                    isTracking = false,
                    onStart = {},
                    onStop = {},
                    onInvite = {},
                    currentLanguageTag = "uk",
                    supportedLanguages = languages,
                    onLanguageRowClick = {},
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

        assertEquals(0, composeRule.onAllNodesWithText("Українська").fetchSemanticsNodes().size)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithContentDescription(context.getString(R.string.settings_open)).performClick()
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
            AppTheme(phase = com.teamodoro.domain.TimerPhase.WORK, themeMode = ThemeMode.DARK) {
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
                    onLanguageClick = {},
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

    @Test
    fun selectedLanguageRowIsOneAccessibleTargetAndDismissesBeforeCallback() {
        verifyLanguageRow(currentTag = "uk", expectedValue = "Українська")
    }

    @Test
    fun systemDefaultLanguageIsShownAndRowDismissesBeforeCallback() {
        verifyLanguageRow(currentTag = null, expectedValue = "System default")
    }

    private fun verifyLanguageRow(currentTag: String?, expectedValue: String) {
        var clicks = 0
        lateinit var isVisible: androidx.compose.runtime.MutableState<Boolean>
        composeRule.setContent {
            isVisible = remember { mutableStateOf(true) }
            AppTheme(phase = com.teamodoro.domain.TimerPhase.WORK, themeMode = ThemeMode.LIGHT) {
                if (isVisible.value) {
                    SettingsDialog(
                        state = SoundSettingsState(),
                        themeMode = ThemeMode.SYSTEM,
                        onThemeSelected = {},
                        schedule = SoundSchedule(),
                        onScheduleChange = {},
                        currentLanguageTag = currentTag,
                        supportedLanguages = languages,
                        onSoundSelected = { _: SoundEvent, _: TransitionSound -> },
                        onLanguageClick = {
                            isVisible.value = false
                            clicks++
                        },
                        onDismiss = { isVisible.value = false },
                    )
                } else {
                    Text("Dialog dismissed")
                }
            }
        }

        val languageTarget = composeRule.onNodeWithContentDescription("App language: $expectedValue")
        languageTarget.performScrollTo().assertHasClickAction()
        composeRule.onNodeWithText(expectedValue).fetchSemanticsNode()
        composeRule.runOnIdle {
            val minimumHeightPx = with(composeRule.density) { 48.dp.toPx() }
            assert(languageTarget.fetchSemanticsNode().boundsInRoot.height >= minimumHeightPx)
        }
        languageTarget.performClick()
        composeRule.onNodeWithText("Dialog dismissed").fetchSemanticsNode()
        composeRule.runOnIdle { assertEquals(1, clicks) }
    }
}
