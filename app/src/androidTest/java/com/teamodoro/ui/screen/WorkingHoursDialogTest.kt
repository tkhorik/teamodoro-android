package com.teamodoro.ui.screen

import android.content.Context
import android.view.View
import android.widget.TimePicker
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamodoro.R
import com.teamodoro.data.SoundPreferences
import com.teamodoro.domain.ThemeMode
import com.teamodoro.ui.SoundSettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.TextStyle

@RunWith(AndroidJUnit4::class)
class WorkingHoursDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun workingHoursEditsPersistAfterReopeningSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = context.getSharedPreferences("working_hours_ui_test", Context.MODE_PRIVATE)
        store.edit().clear().commit()
        val preferences = SoundPreferences(store)
        // A running service keeps its existing preferences instance across UI edits.
        val playbackPreferences = SoundPreferences(store)
        val sunday = Clock.fixed(Instant.parse("2026-11-29T08:10:00Z"), ZoneOffset.UTC)
        val showing = mutableStateOf(true)
        composeRule.setContent {
            if (showing.value) {
                SettingsDialog(
                    state = SoundSettingsState(),
                    themeMode = ThemeMode.SYSTEM,
                    onThemeSelected = {},
                    schedule = preferences.scheduleFlow.collectAsState(preferences.getSchedule()).value,
                    onScheduleChange = preferences::setSchedule,
                    currentLanguageTag = null,
                    supportedLanguages = emptyList(),
                    onSoundSelected = { _, _ -> },
                    onOpenSystemLanguageSettings = {},
                    onLanguageSelected = {},
                    onDismiss = { showing.value = false },
                )
            }
        }
        fun openEditor() {
            composeRule.onNodeWithText(context.getString(R.string.working_hours)).performScrollTo().performClick()
        }
        fun toggle() = composeRule.onNodeWithText(context.getString(R.string.hours_enable))
        fun day(value: DayOfWeek) = composeRule.onNodeWithContentDescription(
            value.getDisplayName(TextStyle.FULL_STANDALONE, context.resources.configuration.locales[0]),
        )
        val ok = context.getString(android.R.string.ok)
        openEditor()
        toggle().assertIsOff().performClick()
        fun dayBounds() = DayOfWeek.values().map { day(it).fetchSemanticsNode().boundsInRoot }
        val originalBounds = dayBounds()
        day(DayOfWeek.MONDAY).assertIsSelected().performClick()
        assertEquals(originalBounds, dayBounds())
        day(DayOfWeek.SUNDAY).assertIsNotSelected().performClick()
        assertEquals(originalBounds, dayBounds())
        assertFalse(playbackPreferences.getSchedule().allowsSound(sunday))
        composeRule.onNodeWithText(context.getString(R.string.hours_start)).performScrollTo().performClick()
        onView(isAssignableFrom(TimePicker::class.java)).perform(object : ViewAction {
            override fun getConstraints() = isAssignableFrom(TimePicker::class.java)
            override fun getDescription() = "Choose 08:07"
            override fun perform(uiController: UiController, view: View) {
                (view as TimePicker).hour = 8
                view.minute = 7
            }
        })
        onView(withId(android.R.id.button1)).perform(click())
        composeRule.onNodeWithText(ok).performClick()
        composeRule.onNodeWithText(ok).performClick()
        composeRule.runOnIdle { showing.value = true }
        openEditor()
        toggle().assertIsOn()
        day(DayOfWeek.MONDAY).assertIsNotSelected()
        day(DayOfWeek.SUNDAY).assertIsSelected()
        assertTrue(playbackPreferences.getSchedule().allowsSound(sunday))
        val saved = SoundPreferences(store).getSchedule()
        assertEquals(LocalTime.of(8, 7), saved.start)
        val localFormat = android.text.format.DateFormat.getTimeFormat(context)
        val selectedTime = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 8)
            set(java.util.Calendar.MINUTE, 7)
        }
        composeRule.onNodeWithText(localFormat.format(selectedTime.time)).fetchSemanticsNode()
    }
}
