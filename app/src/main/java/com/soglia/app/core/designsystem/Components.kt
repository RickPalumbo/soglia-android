package com.soglia.app.core.designsystem

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soglia.app.core.model.EncouragementTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val appIconCache = object : LinkedHashMap<String, Bitmap>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 120
}

@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ObsidianSurfaceElevated,
    borderColor: Color = ObsidianOutlineSubtle,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(18.dp), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(18.dp), content = content)
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accentColor
        )
    }
}

/**
 * Lightweight animated ambient aurora backdrop rendered with Compose Canvas radial gradients.
 * Zero RenderEffect/shaders — stays silky smooth and battery-friendly across API 26+.
 */
@Composable
fun AmbientAuroraBackground(
    primaryGlow: Color,
    secondaryGlow: Color,
    modifier: Modifier = Modifier,
    intensity: Float = 0.16f,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "aurora_bg")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift"
    )

    Box(modifier = modifier.background(ObsidianBackground)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val orb1Center = Offset(
                x = w * (0.22f + 0.14f * cos(drift)),
                y = h * (0.14f + 0.06f * sin(drift))
            )
            val orb2Center = Offset(
                x = w * (0.82f + 0.12f * sin(drift * 0.8f)),
                y = h * (0.34f + 0.08f * cos(drift * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = intensity), Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.78f
                ),
                center = orb1Center,
                radius = w * 0.78f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = intensity * 0.78f), Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.68f
                ),
                center = orb2Center,
                radius = w * 0.68f
            )
        }
        content()
    }
}

/**
 * Centerpiece orbital focus progress hero with breathing glow, gradient sweep arc,
 * orbiting tip indicator, and subtle floating particles when active.
 */
@Composable
fun FocusOrbHero(
    accentColor: Color,
    secondaryColor: Color,
    progress: Float,
    isActive: Boolean,
    size: Dp = 236.dp,
    centerContent: @Composable () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "focus_orb")
    val breath by transition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 3400 else 4400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )
    val particlePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_particles"
    )
    val smoothProgress by animateFloatAsState(
        targetValue = if (isActive) progress.coerceIn(0f, 1f) else 0f,
        animationSpec = SogliaMotion.spatialSpring(),
        label = "orb_progress"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = diameter / 2f

            // Ambient breathing core glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = (if (isActive) 0.24f else 0.16f) * breath),
                        secondaryColor.copy(alpha = 0.08f * breath),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius * breath
                ),
                center = center,
                radius = outerRadius * breath
            )

            // Subtle floating light motes when active
            if (isActive) {
                val moteCount = 6
                for (i in 0 until moteCount) {
                    val t = (particlePhase + i / moteCount.toFloat()) % 1f
                    val angle = (i * 60f + t * 48f) * (PI / 180.0)
                    val dist = outerRadius * (0.52f + 0.34f * t)
                    val moteAlpha = sin(t * PI).toFloat() * 0.55f
                    val pos = Offset(
                        x = center.x + (dist * cos(angle)).toFloat(),
                        y = center.y + (dist * sin(angle)).toFloat()
                    )
                    drawCircle(
                        color = (if (i % 2 == 0) accentColor else secondaryColor).copy(alpha = moteAlpha),
                        radius = (2.5.dp.toPx() * (0.7f + 0.5f * (1f - t))),
                        center = pos
                    )
                }
            }

            // Track ring
            val ringRadius = outerRadius * 0.78f
            val strokePx = 10.dp.toPx()
            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

            drawCircle(
                color = ObsidianSurfaceHighest.copy(alpha = 0.85f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx)
            )

            if (isActive) {
                val sweep = (smoothProgress * 360f).coerceAtLeast(4f)
                drawArc(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.0f to accentColor,
                            0.55f to secondaryColor,
                            1.0f to accentColor
                        ),
                        center = center
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Orbiting glowing dot at arc tip
                val tipRad = ((-90f + sweep) * PI / 180.0)
                val tip = Offset(
                    x = center.x + (ringRadius * cos(tipRad)).toFloat(),
                    y = center.y + (ringRadius * sin(tipRad)).toFloat()
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.35f * breath),
                    radius = 12.dp.toPx(),
                    center = tip
                )
                drawCircle(
                    color = TextPrimary,
                    radius = 5.dp.toPx(),
                    center = tip
                )
            } else {
                // Idle calm pulsing halo ring
                drawCircle(
                    color = accentColor.copy(alpha = 0.45f * breath),
                    radius = ringRadius * (0.94f + 0.04f * breath),
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }
        centerContent()
    }
}

/**
 * Calm pulsing breathing ring rendered natively with Compose Canvas.
 */
@Composable
fun BreathingRing(
    accentColor: Color,
    size: Dp = 188.dp,
    cycleDurationMs: Int = 4000,
    centerContent: @Composable () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "breathing_ring")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.24f * pulse),
                        accentColor.copy(alpha = 0.06f * pulse),
                        Color.Transparent
                    )
                ),
                radius = radius * pulse
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = radius * 0.86f,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.72f),
                radius = radius * 0.70f * (0.90f + 0.10f * pulse),
                style = Stroke(width = 3.5.dp.toPx())
            )
        }
        centerContent()
    }
}

/**
 * Encouraging live status banner tied to how long the current focus block has been active.
 */
@Composable
fun EncouragementCard(
    tier: EncouragementTier,
    message: String,
    subtitle: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerColor.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedContent(
                targetState = tier to message,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "encouragement_text"
            ) { (_, msg) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Loads and caches a real app icon drawable as Compose ImageBitmap so non-technical users
 * recognize apps instantly without reading raw package names.
 */
@Composable
fun AppIconAvatar(
    packageName: String,
    appName: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = appIconCache[packageName], key1 = packageName) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val w = drawable.intrinsicWidth.coerceIn(64, 128)
                val h = drawable.intrinsicHeight.coerceIn(64, 128)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bmp)
                drawable.setBounds(0, 0, w, h)
                drawable.draw(canvas)
                synchronized(appIconCache) { appIconCache[packageName] = bmp }
                bmp
            }.getOrNull()
        }
    }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = appName,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        val initial = appName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurfaceHighest),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = EmeraldFocus
            )
        }
    }
}

fun formatDurationCompact(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> String.format("%dh %02dm", hours, minutes)
        minutes > 0L -> String.format("%d:%02d", minutes, seconds)
        else -> String.format("%ds", seconds)
    }
}

fun formatElapsedHuman(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        totalMinutes > 0L -> "$totalMinutes min"
        else -> "< 1 min"
    }
}

fun formatMinutesHuman(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
