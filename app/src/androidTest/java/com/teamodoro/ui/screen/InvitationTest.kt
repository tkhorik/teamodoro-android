package com.teamodoro.ui.screen

import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamodoro.R
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.ThemeMode
import com.teamodoro.domain.TimerPhase
import com.teamodoro.domain.TimerState
import com.teamodoro.ui.SoundSettingsState
import com.teamodoro.ui.invitationChooser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InvitationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun inviteOnlySharesWithTrackingOnOrOff() {
        var invites = 0
        val tracking = mutableStateOf(false)
        composeRule.setContent {
            TimerScreen(
                state = TimerState(
                    phase = if (tracking.value) TimerPhase.BREAK else TimerPhase.WORK,
                    remainingMillis = 60_000L,
                    cyclePosition = if (tracking.value) 29 * 60_000L else 24 * 60_000L,
                ),
                isTracking = tracking.value,
                onStart = { error("Inviting must not start tracking") },
                onStop = { error("Inviting must not stop tracking") },
                onInvite = { invites++ },
                currentLanguageTag = null,
                supportedLanguages = emptyList(),
                onOpenSystemLanguageSettings = null,
                onLanguageSelected = {},
                themeMode = ThemeMode.SYSTEM,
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

        val invite = composeRule.onNodeWithContentDescription(context.getString(R.string.invite_teammate))
        invite.performClick()
        composeRule.runOnIdle {
            assertEquals(1, invites)
            tracking.value = true
        }
        invite.performClick()
        composeRule.runOnIdle { assertEquals(2, invites) }
    }

    @Test
    fun chooserContainsOnlyAnUntargetedPlainTextInvitation() {
        val chooser = invitationChooser(context)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = requireNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertNull(send.component)
        assertNull(send.`package`)
        assertNull(send.data)
        assertNull(send.clipData)
        assertEquals(setOf(Intent.EXTRA_TEXT), send.extras?.keySet())
        val url = "https://github.com/tkhorik/teamodoro-android/releases/latest"
        assertEquals(context.getString(R.string.invitation_message, url), send.getStringExtra(Intent.EXTRA_TEXT))
    }
}
