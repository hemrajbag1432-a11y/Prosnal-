package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.example.domain.model.AssistantCorePhase
import com.example.domain.model.AssistantCoreState
import com.example.ui.theme.ArcReactorBlue
import com.example.ui.theme.IceCyan
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.WarningAmber
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorCore(
    coreState: AssistantCoreState,
    onTapCore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState.phase) {
                    AssistantCorePhase.THINKING -> 2400
                    AssistantCorePhase.LISTENING -> 5000
                    else -> 12000
                },
                easing = LinearEasing
            )
        ),
        label = "outer_rot"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState.phase) {
                    AssistantCorePhase.THINKING -> 1800
                    AssistantCorePhase.SPEAKING -> 3800
                    else -> 9000
                },
                easing = LinearEasing
            )
        ),
        label = "inner_rot"
    )

    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val animatedRms by animateFloatAsState(
        targetValue = coreState.rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 500f),
        label = "rms_spring"
    )

    val primaryGlowColor by animateColorAsState(
        targetValue = when (coreState.phase) {
            AssistantCorePhase.IDLE -> NeonCyan
            AssistantCorePhase.LISTENING -> IceCyan
            AssistantCorePhase.THINKING -> ArcReactorBlue
            AssistantCorePhase.SPEAKING -> NeonEmerald
            AssistantCorePhase.ERROR -> WarningAmber
        },
        label = "core_color"
    )

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val diameter = min(maxWidth, maxHeight)
        val interactionSource = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .size(diameter)
                .clip(CircleShape)
                .testTag("arc_reactor_core")
                .semantics {
                    contentDescription = "Baby AI interactive core. Status: ${coreState.statusHeadline}"
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onTapCore
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension / 2f

                // Outer radial halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlowColor.copy(alpha = 0.24f + animatedRms * 0.2f),
                            ArcReactorBlue.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxRadius
                    ),
                    radius = maxRadius,
                    center = center
                )

                // Dynamic voice wave ring
                val waveRadius = maxRadius * (0.76f + animatedRms * 0.14f) *
                    (if (coreState.phase == AssistantCorePhase.IDLE) breathe else 1f)
                drawCircle(
                    color = primaryGlowColor.copy(alpha = 0.25f + animatedRms * 0.45f),
                    radius = waveRadius.coerceAtMost(maxRadius * 0.96f),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Segmented outer HUD arcs
                val outerArcRadius = maxRadius * 0.84f
                val outerTopLeft = Offset(center.x - outerArcRadius, center.y - outerArcRadius)
                val outerArcSize = Size(outerArcRadius * 2f, outerArcRadius * 2f)
                for (i in 0 until 4) {
                    drawArc(
                        color = primaryGlowColor.copy(alpha = 0.78f),
                        startAngle = outerRotation + i * 90f + 10f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerArcSize,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Counter-rotating inner tech ring
                val midRadius = maxRadius * 0.67f
                val midTopLeft = Offset(center.x - midRadius, center.y - midRadius)
                val midArcSize = Size(midRadius * 2f, midRadius * 2f)
                for (i in 0 until 6) {
                    drawArc(
                        color = ArcReactorBlue.copy(alpha = 0.88f),
                        startAngle = innerRotation + i * 60f + 8f,
                        sweepAngle = 36f,
                        useCenter = false,
                        topLeft = midTopLeft,
                        size = midArcSize,
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }

                // Radial telemetry ticks
                val tickCount = 24
                for (i in 0 until tickCount) {
                    val angleRad = Math.toRadians((i * (360.0 / tickCount)) + outerRotation * 0.35)
                    val tickInner = maxRadius * 0.54f
                    val tickExtra = if (coreState.phase == AssistantCorePhase.LISTENING ||
                        coreState.phase == AssistantCorePhase.SPEAKING
                    ) {
                        val harmonic = ((sin(angleRad * 4.0 + outerRotation * 0.1).toFloat() + 1f) * 0.5f)
                        animatedRms * maxRadius * 0.10f * harmonic
                    } else {
                        0f
                    }
                    val tickOuter = maxRadius * 0.59f + tickExtra
                    val start = Offset(
                        center.x + (cos(angleRad) * tickInner).toFloat(),
                        center.y + (sin(angleRad) * tickInner).toFloat()
                    )
                    val end = Offset(
                        center.x + (cos(angleRad) * tickOuter).toFloat(),
                        center.y + (sin(angleRad) * tickOuter).toFloat()
                    )
                    drawLine(
                        color = IceCyan.copy(alpha = if (i % 2 == 0) 0.7f else 0.32f),
                        start = start,
                        end = end,
                        strokeWidth = if (i % 2 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Inner Arc Reactor Core Sphere
                val coreRadius = maxRadius * (0.43f + animatedRms * 0.05f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            IceCyan.copy(alpha = 0.95f),
                            primaryGlowColor.copy(alpha = 0.8f),
                            ArcReactorBlue.copy(alpha = 0.45f),
                            ObsidianVoid.copy(alpha = 0.95f)
                        ),
                        center = center,
                        radius = coreRadius
                    ),
                    radius = coreRadius,
                    center = center
                )

                drawCircle(
                    color = primaryGlowColor,
                    radius = coreRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "BABY AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianVoid,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = coreState.statusHeadline,
                    style = MaterialTheme.typography.labelLarge,
                    color = ObsidianVoid,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
