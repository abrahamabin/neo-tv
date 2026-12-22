package app.malayalamtv.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.malayalamtv.BACKGROUNDS
import app.malayalamtv.LocalAppearance

/** The liquid-glass wallpaper: soft gradient with slow drifting coloured orbs behind every screen. */
@Composable
fun GlassBackground(modifier: Modifier = Modifier) {
    val appearance = LocalAppearance.current
    val spec = BACKGROUNDS[appearance.bgIndex.mod(BACKGROUNDS.size)]
    // The orbs move very slowly, so step the drift about once per second instead of
    // redrawing every frame. This keeps the full-screen gradient cheap on weak TV boxes.
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = SystemClock.uptimeMillis()
        while (true) {
            delay(900L)
            elapsedMs = SystemClock.uptimeMillis() - start
        }
    }
    val t1 = pingPong(elapsedMs / 26000f)
    val t2 = pingPong(elapsedMs / 34000f)
    val t3 = pingPong(elapsedMs / 22000f)
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(spec.top, spec.middle, spec.bottom))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Big, soft orbs. Their soft edge is the "blur" that the glass panels pick up.
            drawOrb(
                color = spec.glowA.copy(alpha = 0.44f),
                center = Offset(w * (0.10f + 0.05f * t1), h * (0.12f + 0.08f * t2)),
                radius = w * 0.74f,
            )
            drawOrb(
                color = spec.glowB.copy(alpha = 0.38f),
                center = Offset(w * (0.90f - 0.05f * t2), h * (0.74f - 0.08f * t1)),
                radius = w * 0.80f,
            )
            drawOrb(
                color = lerp(spec.glowA, spec.glowB, 0.5f).copy(alpha = 0.20f),
                center = Offset(w * (0.46f + 0.10f * t3), h * (0.42f + 0.12f * t1)),
                radius = w * 0.58f,
            )
            drawOrb(
                color = Color.White.copy(alpha = 0.06f),
                center = Offset(w * (0.30f + 0.10f * t2), h * (0.06f + 0.05f * t3)),
                radius = w * 0.36f,
            )
        }
    }
}

private fun pingPong(x: Float): Float {
    val m = x % 2f
    return if (m <= 1f) m else 2f - m
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOrb(color: Color, center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, color.copy(alpha = color.alpha * 0.45f), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

/**
 * Frosted liquid-glass panel: translucent fill, soft tint from the backdrop (the "blurred" glow),
 * a diagonal sheen, and a bright rim that fades to the accent colour at the bottom edge.
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), strong: Boolean = false): Modifier {
    val appearance = LocalAppearance.current
    val spec = BACKGROUNDS[appearance.bgIndex.mod(BACKGROUNDS.size)]
    val accent = appearance.accent
    val solidity = 1f - appearance.transparency / 100f
    val alpha = ((if (strong) 0.36f else 0.20f) + (if (strong) 0.36f else 0.28f) * solidity).coerceIn(0.14f, 0.92f)
    val sheen = (if (strong) 0.17f else 0.12f) * (0.35f + 0.65f * solidity)
    val frost = 0.30f + 0.50f * (1f - solidity)
    val base = Color(0xFF0B1626).copy(alpha = alpha)
    return this
        .clip(shape)
        .drawWithCache {
            val w = size.width
            val h = size.height
            val fill = Brush.verticalGradient(
                listOf(base.copy(alpha = base.alpha * 0.90f), base, base.copy(alpha = base.alpha * 0.94f)),
                startY = 0f,
                endY = h,
            )
            // Soft glow from behind the panel, like a blurred backdrop.
            val frostA = Brush.radialGradient(
                colors = listOf(spec.glowA.copy(alpha = frost * 0.34f), Color.Transparent),
                center = Offset(w * 0.06f, h * 0.04f),
                radius = maxOf(w, h) * 0.80f,
            )
            val frostB = Brush.radialGradient(
                colors = listOf(spec.glowB.copy(alpha = frost * 0.28f), Color.Transparent),
                center = Offset(w * 0.96f, h * 0.94f),
                radius = maxOf(w, h) * 0.85f,
            )
            // Diagonal light streak across the top-left corner.
            val streak = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = sheen),
                    Color.White.copy(alpha = sheen * 0.22f),
                    Color.White.copy(alpha = 0.012f),
                ),
                start = Offset(0f, 0f),
                end = Offset(w * 0.72f, h * 0.85f),
            )
            // Inner edge light that fakes the bent light near the glass rim.
            val innerRim = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.Transparent,
                    accent.copy(alpha = 0.10f),
                ),
                startY = 0f,
                endY = h,
            )
            onDrawBehind {
                drawRect(fill)
                drawRect(frostA)
                drawRect(frostB)
                drawRect(streak)
                drawRect(innerRim)
            }
        }
        .border(
            width = if (strong) 1.4.dp else 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (strong) 0.55f else 0.40f),
                    Color.White.copy(alpha = 0.10f),
                    accent.copy(alpha = 0.28f),
                ),
                startY = 0f,
                endY = Float.POSITIVE_INFINITY,
            ),
            shape = shape,
        )
}

/** A glass icon button with a clear focus ring for the TV remote. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val accent = LocalAppearance.current.accent
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = CircleShape,
        color = if (focused) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) accent else Color.White.copy(alpha = 0.16f),
        ),
        interactionSource = interaction,
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (focused) accent else if (enabled) tint else tint.copy(alpha = 0.4f),
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

/** A pill-shaped tappable row in the glass style. */
@Composable
fun GlassRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = focused || pressed
    val activeAnim by animateFloatAsState(if (active) 1f else 0f, animationSpec = tween(150), label = "rowActive")
    val pressScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.975f
            focused -> 1.012f
            else -> 1f
        },
        animationSpec = tween(150),
        label = "rowPress",
    )
    val accent = LocalAppearance.current.accent
    val base = if (onClick != null) {
        modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val fill = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.075f + 0.05f * activeAnim),
                        Color.White.copy(alpha = 0.02f + 0.02f * activeAnim),
                    ),
                )
                val glow = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.30f * activeAnim), accent.copy(alpha = 0.08f * activeAnim)),
                )
                val shine = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f * activeAnim), Color.Transparent),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.6f, h),
                )
                onDrawBehind {
                    drawRect(fill)
                    if (activeAnim > 0.01f) {
                        drawRect(glow)
                        drawRect(shine)
                    }
                }
            }
            .border(
                width = (1f + activeAnim).dp,
                brush = if (active) {
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.78f), accent, accent.copy(alpha = 0.62f)),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f)),
                    )
                },
                shape = shape,
            )
            .clickable(interactionSource = interaction, indication = null) { onClick() }
    } else {
        modifier.glass(shape, strong = false)
    }
    androidx.compose.foundation.layout.Box(base) { content() }
}

/** Secondary text colour in the glass theme. */
@Composable
fun mutedColor(): Color = MaterialTheme.colorScheme.onSurfaceVariant
