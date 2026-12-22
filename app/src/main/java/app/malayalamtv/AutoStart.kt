package app.malayalamtv

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast

/** "Start the app when the TV turns on": Android 10 and newer need "Display over other apps" for this. */
object AutoStart {
    fun askPermissionIfNeeded(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)) return
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "This TV does not let apps start at start-up", Toast.LENGTH_LONG).show()
        }
    }
}

/** Opens the app at boot when the viewer turned "Start the app when the TV turns on" on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val store = ChannelStore(context.applicationContext)
        // The daily refresh alarm does not survive a restart, so set it again.
        DailyRefresh.schedule(context, store)
        if (!store.autoStartOnBoot) return
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
