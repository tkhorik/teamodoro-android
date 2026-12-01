package com.teamodoro.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.teamodoro.R
import com.teamodoro.domain.TimerPhase
import com.teamodoro.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import java.util.Date
import javax.inject.Inject

@AndroidEntryPoint
class PhaseWidgetProvider : AppWidgetProvider() {

    @Inject lateinit var updater: PhaseWidgetUpdater

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_BOUNDARY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED -> refresh(context)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context)
    }

    override fun onDisabled(context: Context) {
        refresh(context)
    }

    private fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, PhaseWidgetProvider::class.java))
        updater.refresh(
            ids,
            System.currentTimeMillis(),
            render = { activeIds, phase, endsAt ->
                manager.updateAppWidget(activeIds, views(context, phase, endsAt))
            },
            setNextAlarm = { endsAt -> setNextAlarm(context, endsAt) },
        )
    }

    private fun views(context: Context, phase: TimerPhase, endsAt: Long): RemoteViews {
        val localized = ContextCompat.getContextForLanguage(context)
        val focus = phase == TimerPhase.WORK
        val phaseLabel = if (focus) R.string.phase_focus else R.string.phase_break
        val background = if (focus) R.drawable.widget_focus else R.drawable.widget_break
        val time = DateFormat.getTimeFormat(localized).format(Date(endsAt))
        val openTimer = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return RemoteViews(context.packageName, R.layout.phase_widget).apply {
            setTextViewText(R.id.widget_phase, localized.getString(phaseLabel))
            setTextViewText(R.id.widget_end, localized.getString(R.string.widget_until, time))
            setInt(R.id.phase_widget, "setBackgroundResource", background)
            setOnClickPendingIntent(
                R.id.phase_widget,
                PendingIntent.getActivity(context, 0, openTimer, PendingIntent.FLAG_IMMUTABLE),
            )
        }
    }

    private fun setNextAlarm(context: Context, endsAt: Long?) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val boundary = Intent(context, PhaseWidgetProvider::class.java).setAction(ACTION_BOUNDARY)
        val operation = PendingIntent.getBroadcast(context, 0, boundary, PendingIntent.FLAG_IMMUTABLE)
        // RTC does not wake a sleeping device just to redraw the launcher.
        if (endsAt == null) {
            alarm.cancel(operation)
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            alarm.setExact(AlarmManager.RTC, endsAt, operation)
        } else {
            // Revoking exact-alarm access must not cancel the widget's next refresh.
            alarm.set(AlarmManager.RTC, endsAt, operation)
        }
    }

    private companion object {
        const val ACTION_BOUNDARY = "com.teamodoro.widget.PHASE_BOUNDARY"
    }
}
