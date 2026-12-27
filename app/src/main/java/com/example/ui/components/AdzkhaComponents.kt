package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.NetworkType
import com.example.data.model.OnlineStatus
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateNavy
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOfflineBg
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite

val PrimaryGradientBrush = Brush.linearGradient(
    colors = listOf(ElectricBlue, CyberBlue, CyberPurple)
)

val SubtleCardGradient = Brush.verticalGradient(
    colors = listOf(SlateNavy.copy(alpha = 0.92f), DeepNavy.copy(alpha = 0.95f))
)

@Composable
fun AdzkhaApertureLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    animate: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "aperture")
    val rotation by if (animate) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rot"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }
    val pulse by if (animate) {
        transition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.85f) }
    }

    val outerBrush = androidx.compose.runtime.remember {
        Brush.sweepGradient(listOf(ElectricBlue, CyberPurple, CyanPulse, ElectricBlue))
    }

    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        // Outer ambient ring
        drawCircle(
            brush = outerBrush,
            radius = r * 0.95f,
            center = center,
            style = Stroke(width = r * 0.1f)
        )

        // Rotating dashed iris ring
        rotate(degrees = rotation, pivot = center) {
            for (i in 0 until 6) {
                rotate(degrees = i * 60f, pivot = center) {
                    drawArc(
                        color = if (i % 2 == 0) ElectricBlue else CyberPurple,
                        startAngle = 8f,
                        sweepAngle = 42f,
                        useCenter = false,
                        topLeft = Offset(center.x - r * 0.72f, center.y - r * 0.72f),
                        size = androidx.compose.ui.geometry.Size(r * 1.44f, r * 1.44f),
                        style = Stroke(width = r * 0.14f, cap = StrokeCap.Round)
                    )
                }
            }
        }

        // Core dark lens cavity
        drawCircle(
            color = ObsidianBg,
            radius = r * 0.44f,
            center = center
        )

        // Signal pulse dot
        drawCircle(
            color = CyanPulse.copy(alpha = 0.25f * pulse),
            radius = r * 0.30f * pulse,
            center = center
        )
        drawCircle(
            color = CyanPulse,
            radius = r * 0.13f,
            center = center
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = HairlineBorder,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val mod = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(SubtleCardGradient)
        .border(BorderStroke(1.dp, borderColor.copy(alpha = 0.75f)), shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Column(
        modifier = mod.padding(contentPadding),
        content = content
    )
}

@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String = "gradient_primary_button"
) {
    val shape = RoundedCornerShape(14.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(52.dp)
            .testTag(testTag)
            .background(
                brush = if (enabled) PrimaryGradientBrush else Brush.linearGradient(
                    listOf(SlateNavy, SlateNavy)
                ),
                shape = shape
            ),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = TextWhite,
            disabledContentColor = TextSecondary
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmergencyStopButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = "STOP CAMERA"
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .height(52.dp)
            .testTag("emergency_stop_camera_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = StatusError,
            contentColor = TextWhite
        ),
        border = BorderStroke(1.dp, Color(0xFFFF8A8A).copy(alpha = 0.5f))
    ) {
        Icon(Icons.Filled.StopCircle, contentDescription = text, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    pulsing: Boolean = false
) {
    val dotAlpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        val a by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
            label = "dot"
        )
        a
    } else {
        1f
    }

    Surface(
        modifier = modifier,
        color = backgroundColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = dotAlpha))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun OnlineStatusBadge(status: OnlineStatus, modifier: Modifier = Modifier) {
    when (status) {
        OnlineStatus.ONLINE -> StatusPill("ONLINE", StatusOnline, StatusOnlineBg, modifier, pulsing = false)
        OnlineStatus.STREAMING -> StatusPill("STREAMING", CyanPulse, Color(0xFF062538), modifier, pulsing = true)
        OnlineStatus.OFFLINE -> StatusPill("OFFLINE", StatusOffline, StatusOfflineBg, modifier, pulsing = false)
    }
}

@Composable
fun TelemetryChip(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color = ElectricBlue,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = DeepNavy.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                Text(value, style = MaterialTheme.typography.labelMedium, color = TextWhite, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
fun NetworkIconFor(type: NetworkType): ImageVector = when (type) {
    NetworkType.WIFI -> Icons.Filled.Wifi
    NetworkType.CELLULAR -> Icons.Filled.SignalCellularAlt
    NetworkType.ETHERNET -> Icons.Filled.Wifi
    else -> Icons.Filled.WifiOff
}

@Composable
fun BatteryIconFor(charging: Boolean): ImageVector =
    if (charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd

@Composable
fun SplashScreenOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ObsidianBg, DeepNavy, ObsidianBg)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            AdzkhaApertureLogo(size = 112.dp, animate = true)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "ADZKHA PRO",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextWhite
                )
                Text(
                    text = "REMOTE CAMERA",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricBlue
                )
            }
            Text(
                text = "CONTROL YOUR CAMERA, ANYWHERE.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            StatusPill(
                label = "MEMUAT SISTEM AMAN",
                color = StatusWarning,
                backgroundColor = StatusWarningBg,
                pulsing = true
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ElectricBlue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = ElectricBlue, modifier = Modifier.size(28.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                GradientPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    testTag = "empty_state_action"
                )
            }
        }
    }
}
