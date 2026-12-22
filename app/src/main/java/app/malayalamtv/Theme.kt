package app.malayalamtv

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF168A80)
val Gold = Color(0xFFFFC107)
val Ink = Color(0xFF07131A)
val CardBg = Color(0xFF102229)
val OnGlass = Color(0xFFF2F7FA)
val OnGlassMuted = Color(0xFFA9BDC7)

data class AccentChoice(val name: String, val color: Color)

val ACCENTS = listOf(
    AccentChoice("Cyan", Color(0xFF57D7F5)),
    AccentChoice("Teal", Color(0xFF22C7A9)),
    AccentChoice("Gold", Color(0xFFFFC857)),
    AccentChoice("Rose", Color(0xFFFF7FA8)),
    AccentChoice("Violet", Color(0xFFB79CFF)),
    AccentChoice("Lime", Color(0xFF9BE564)),
    AccentChoice("Emerald", Color(0xFF3DDC97)),
    AccentChoice("Coral", Color(0xFFFF8A65)),
    AccentChoice("Sky", Color(0xFF6FB6FF)),
    AccentChoice("Magenta", Color(0xFFFF6AD5)),
    AccentChoice("Amber", Color(0xFFFFB454)),
    AccentChoice("Silver", Color(0xFFD7E3EC)),
)

data class BackgroundChoice(
    val name: String,
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val glowA: Color,
    val glowB: Color,
)

val BACKGROUNDS = listOf(
    BackgroundChoice("Midnight", Color(0xFF0C1526), Color(0xFF0A1220), Color(0xFF04070D), Color(0xFF2AA8FF), Color(0xFF7A5CFF)),
    BackgroundChoice("Ocean", Color(0xFF06303F), Color(0xFF071E2C), Color(0xFF020E16), Color(0xFF2CE0C8), Color(0xFF1E7BFF)),
    BackgroundChoice("Aurora", Color(0xFF1B1035), Color(0xFF0D1226), Color(0xFF04050F), Color(0xFFFF6FB5), Color(0xFF4FD8F5)),
    BackgroundChoice("Sunset", Color(0xFF3A1B2E), Color(0xFF231226), Color(0xFF0B0713), Color(0xFFFF8A5B), Color(0xFFFF4D8D)),
    BackgroundChoice("Ember", Color(0xFF2B1410), Color(0xFF1A0D0B), Color(0xFF080403), Color(0xFFFF7A2F), Color(0xFFE0452A)),
    BackgroundChoice("Forest", Color(0xFF0B2A1E), Color(0xFF081C17), Color(0xFF030D0A), Color(0xFF3BE08A), Color(0xFF1FA0C8)),
    BackgroundChoice("Lavender", Color(0xFF241B4A), Color(0xFF171233), Color(0xFF080614), Color(0xFFA78BFA), Color(0xFFF0A6FF)),
    BackgroundChoice("Sakura", Color(0xFF3A1830), Color(0xFF25122A), Color(0xFF0D0712), Color(0xFFFF9EC4), Color(0xFFFFB88C)),
    BackgroundChoice("Graphite", Color(0xFF1C2126), Color(0xFF12161A), Color(0xFF06080A), Color(0xFF9FB4C7), Color(0xFF5E7A96)),
    BackgroundChoice("Neon", Color(0xFF04121F), Color(0xFF050B16), Color(0xFF01030A), Color(0xFF00F0FF), Color(0xFFFF2BD6)),
)

data class Appearance(
    val accent: Color,
    val accentName: String,
    val bgIndex: Int,
    val transparency: Int,
)

val LocalAppearance = compositionLocalOf { Appearance(ACCENTS[0].color, ACCENTS[0].name, 0, 20) }

@Composable
fun MalayalamTvTheme(
    accentIndex: Int = 0,
    backgroundIndex: Int = 0,
    transparency: Int = 20,
    content: @Composable () -> Unit,
) {
    val accent = ACCENTS[accentIndex.mod(ACCENTS.size)]
    val appearance = Appearance(
        accent = accent.color,
        accentName = accent.name,
        bgIndex = backgroundIndex.mod(BACKGROUNDS.size),
        transparency = transparency.coerceIn(0, 80),
    )
    val colors = darkColorScheme(
        primary = accent.color,
        onPrimary = Color(0xFF04121A),
        secondary = accent.color,
        background = Color.Transparent,
        onBackground = OnGlass,
        surface = CardBg,
        onSurface = OnGlass,
        surfaceVariant = Color(0xFF16303A),
        onSurfaceVariant = OnGlassMuted,
        error = Color(0xFFFF8A80),
    )
    CompositionLocalProvider(LocalAppearance provides appearance) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
