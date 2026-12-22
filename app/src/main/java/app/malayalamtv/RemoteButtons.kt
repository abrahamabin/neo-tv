package app.malayalamtv

import android.view.KeyEvent

/**
 * Settings → Remote control → Remote buttons: the remote's extra buttons, each given its own action in the
 * player. A button without a choice does what it always did.
 */
object RemoteButtons {
    /** Key code and its label. */
    val KEYS: List<Pair<Int, String>> = listOf(
        KeyEvent.KEYCODE_PROG_RED to "Red button",
        KeyEvent.KEYCODE_PROG_GREEN to "Green button",
        KeyEvent.KEYCODE_PROG_YELLOW to "Yellow button",
        KeyEvent.KEYCODE_PROG_BLUE to "Blue button",
        KeyEvent.KEYCODE_MENU to "Menu",
        KeyEvent.KEYCODE_INFO to "Info",
        KeyEvent.KEYCODE_GUIDE to "Guide",
        KeyEvent.KEYCODE_LAST_CHANNEL to "Last channel",
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "Play / Pause",
        KeyEvent.KEYCODE_MEDIA_STOP to "Stop",
        KeyEvent.KEYCODE_MEDIA_NEXT to "Next track",
        KeyEvent.KEYCODE_MEDIA_PREVIOUS to "Previous track",
        KeyEvent.KEYCODE_SEARCH to "Search",
        KeyEvent.KEYCODE_BOOKMARK to "Bookmark",
        KeyEvent.KEYCODE_CAPTIONS to "Subtitles",
        KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK to "Audio track",
        KeyEvent.KEYCODE_SETTINGS to "Settings",
        KeyEvent.KEYCODE_MEDIA_REWIND to "Rewind",
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD to "Fast forward",
    )

    const val NOTHING = "nothing"
    const val OPTIONS = "options"
    const val INFO = "info"
    const val FAVORITE = "favorite"
    const val HIDE = "hide"
    const val NEXT = "next"
    const val PREVIOUS = "previous"
    const val PLAY_PAUSE = "play_pause"
    const val RELOAD = "reload"
    const val ASPECT = "aspect"
    const val QUALITY = "quality"
    const val AUDIO = "audio"
    const val SUBTITLES = "subtitles"
    const val SLEEP = "sleep"
    const val PIP = "pip"
    const val EXIT = "exit"

    /** The actions a remote button can be given, as id to label. */
    val ACTIONS: List<Pair<String, String>> = listOf(
        NOTHING to "Nothing",
        OPTIONS to "Player options",
        INFO to "Info bar",
        FAVORITE to "Favorite",
        HIDE to "Hide channel",
        NEXT to "Next channel",
        PREVIOUS to "Previous channel",
        PLAY_PAUSE to "Play / Pause",
        RELOAD to "Reload channel",
        ASPECT to "Aspect ratio",
        QUALITY to "Quality",
        AUDIO to "Audio",
        SUBTITLES to "Subtitles",
        SLEEP to "Sleep timer",
        PIP to "Picture-in-picture",
        EXIT to "Exit player",
    )

    /** The label of [action]; [action] null means the button keeps its normal job. */
    fun label(action: String?): String =
        if (action == null) "Default" else ACTIONS.firstOrNull { it.first == action }?.second ?: "Default"

    /** The English label of the button with [keyCode], or its number when it is unknown. */
    fun keyLabel(keyCode: Int): String = KEYS.firstOrNull { it.first == keyCode }?.second ?: "Key $keyCode"
}
