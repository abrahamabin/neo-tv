package app.malayalamtv

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Refreshes all playlists once a day at the hour the viewer chose, and tests the dead channel links again
 * once a day so they come back when they work. The alarm also fires when the app is closed.
 */
object DailyRefresh {
    const val ACTION = "app.malayalamtv.DAILY_REFRESH"

    /** Sets the next alarm at the chosen hour, or cancels it when the option is off. */
    fun schedule(context: Context, store: ChannelStore) {
        val app = context.applicationContext
        val alarms = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pendingIntent(app)
        alarms.cancel(pending)
        // The timer also runs without the daily refresh option while dead channels wait for a new test.
        val checkDead = store.languageChosen && store.hideDeadChannels && store.deadChannelUrls().isNotEmpty()
        if (!store.dailyRefreshOn && !checkDead) return
        val next = nextTrigger(System.currentTimeMillis(), store.dailyRefreshHour)
        // Inexact alarm: it needs no extra permission and still fires when the device sleeps.
        runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending) }
    }

    /** Milliseconds since 1970 for the next chosen hour (0–23) after [now]. */
    fun nextTrigger(now: Long, hour: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    private fun pendingIntent(app: Context): PendingIntent =
        PendingIntent.getBroadcast(
            app,
            0,
            Intent(app, DailyRefreshReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

/** Runs the daily playlist refresh when the alarm fires, then sets the alarm for the next day. */
class DailyRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val store = ChannelStore(app)
        // Sets tomorrow's alarm first, so a failed refresh still keeps the timer going.
        DailyRefresh.schedule(app, store)
        if (!store.languageChosen) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    if (store.dailyRefreshOn) {
                        store.refreshAll()
                        store.checkAliveSaved(force = false)
                    }
                    // Dead links are tested again every day, also when they were tested less than a day ago.
                    // Manually hidden channels stay hidden, because only the link status changes.
                    if (store.hideDeadChannels) store.checkDeadSaved()
                }
            } finally {
                DailyRefresh.schedule(app, store)
                result.finish()
            }
        }
    }
}
