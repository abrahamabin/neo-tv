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

/** Refreshes all playlists once a day at the hour the viewer chose. The alarm also fires when the app is closed. */
object DailyRefresh {
    const val ACTION = "app.malayalamtv.DAILY_REFRESH"

    /** Sets the next alarm at the chosen hour, or cancels it when the option is off. */
    fun schedule(context: Context, store: ChannelStore) {
        val app = context.applicationContext
        val alarms = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pendingIntent(app)
        alarms.cancel(pending)
        if (!store.dailyRefreshOn) return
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
        if (!store.dailyRefreshOn || !store.languageChosen) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    store.refreshAll()
                    store.checkAliveSaved(force = false)
                }
            } finally {
                result.finish()
            }
        }
    }
}
