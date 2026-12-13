package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.VoicePhase
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SoftLavender
import kotlin.math.sin

@Composable
fun SkAiBackground(
    modifier: Modifier = Modifier,
    showHeroGlow: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBlack, DeepNavy, ObsidianBlack)
                )
            )
    ) {
        if (showHeroGlow) {
            Image(
                painter = painterResource(id = R.drawable.img_skai_hero_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .alpha(0.35f)
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GlassBorder,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else Modifier

    Surface(
        modifier = modifier.then(clickMod),
        shape = shape,
        color = GlassSurface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MidnightNavy.copy(alpha = 0.85f),
                            DeepNavy.copy(alpha = 0.68f)
                        )
                    )
                )
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun HolographicAvatar(
    phase: VoicePhase,
    rmsLevel: Float,
    size: Dp = 152.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "avatar_glow")
    val pulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == VoicePhase.IDLE) 2200 else 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == VoicePhase.THINKING) 2400 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val ringColor by animateColorAsState(
        targetValue = when (phase) {
            VoicePhase.IDLE -> NeonViolet
            VoicePhase.LISTENING -> HoloCyan
            VoicePhase.THINKING -> ElectricPurple
            VoicePhase.SPEAKING -> EmeraldGlow
        },
        label = "ring_color"
    )

    val dynamicScale = pulse + (if (phase == VoicePhase.LISTENING) rmsLevel * 0.12f else 0f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.42f),
                        ringColor.copy(alpha = 0.08f),
                        Color.Transparent
                    )
                ),
                radius = radius * dynamicScale
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(ringColor, HoloCyan, NeonViolet, ringColor)
                ),
                startAngle = rotation,
                sweepAngle = 260f,
                useCenter = false,
                style = Stroke(width = 4.dp.toPx()),
                topLeft = Offset(8.dp.toPx(), 8.dp.toPx()),
                size = Size(this.size.width - 16.dp.toPx(), this.size.height - 16.dp.toPx())
            )
        }
        Image(
            painter = painterResource(id = R.drawable.img_skai_avatar),
            contentDescription = "SK AI Holographic Avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size - 26.dp)
                .scale(pulse)
                .clip(CircleShape)
                .border(1.5.dp, ringColor.copy(alpha = 0.7f), CircleShape)
        )
    }
}

@Composable
fun VoiceWaveformVisualizer(
    phase: VoicePhase,
    rmsLevel: Float,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "waveform")
    val waveClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_clock"
    )

    val activeColor by animateColorAsState(
        targetValue = when (phase) {
            VoicePhase.LISTENING -> HoloCyan
            VoicePhase.THINKING -> NeonViolet
            VoicePhase.SPEAKING -> EmeraldGlow
            VoicePhase.IDLE -> SoftLavender.copy(alpha = 0.45f)
        },
        label = "wave_color"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        val barCount = 26
        val spacing = size.width / barCount
        val barWidth = spacing * 0.48f
        val maxBarHeight = size.height * 0.85f
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val baseAmplitude = when (phase) {
                VoicePhase.IDLE -> 0.14f
                VoicePhase.LISTENING -> (0.25f + rmsLevel * 0.75f)
                VoicePhase.THINKING -> 0.45f
                VoicePhase.SPEAKING -> 0.65f
            }
            val wave = kotlin.math.abs(sin(waveClock + i * 0.42f))
            val height = (maxBarHeight * baseAmplitude * (0.35f + 0.65f * wave)).coerceAtLeast(4.dp.toPx())
            val x = i * spacing + (spacing - barWidth) / 2f
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(x, centerY - height / 2f),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun VoiceStatusBadge(
    phase: VoicePhase,
    modifier: Modifier = Modifier
) {
    val (label, dotColor) = when (phase) {
        VoicePhase.IDLE -> "Ready" to SoftLavender
        VoicePhase.LISTENING -> "Listening…" to HoloCyan
        VoicePhase.THINKING -> "Thinking…" to NeonViolet
        VoicePhase.SPEAKING -> "Speaking…" to EmeraldGlow
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MidnightNavy.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = dotColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun QuickShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        borderColor = accent.copy(alpha = 0.4f),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusNoticeBanner(
    message: String,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = if (isError) CrimsonAlert else HoloCyan
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(12.dp)
        )
    }
}
