package com.example.lightcontroller.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lightcontroller.ui.theme.*

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AppSurface),
        border = BorderStroke(1.dp, AppOutline.copy(alpha = 0.45f))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    if (subtitle != null) Text(subtitle, color = TextSecondary, fontSize = 12.sp)
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
fun ConnectionPill(connected: Boolean, connecting: Boolean, onClick: () -> Unit) {
    val (label, color) = when {
        connecting -> "接続中" to Amber
        connected -> "接続済み" to Mint
        else -> "未接続" to TextSecondary
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ChoiceTile(
    label: String, selected: Boolean, modifier: Modifier = Modifier,
    enabled: Boolean = true, onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else AppSurfaceHigh
    val border = if (selected) Amber else AppOutline
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) Amber else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ColorSwatch(color: Color, selected: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .size(40.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) 3.dp else 1.dp, if (selected) TextPrimary else AppOutline, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradientSlider(
    value: Float, valueRange: ClosedFloatingPointRange<Float>, brush: Brush, enabled: Boolean,
    onValueChange: (Float) -> Unit, onValueChangeFinished: (() -> Unit)? = null
) {
    Slider(
        value = value, onValueChange = onValueChange, valueRange = valueRange,
        enabled = enabled, onValueChangeFinished = onValueChangeFinished,
        modifier = Modifier.alpha(if (enabled) 1f else 0.45f),
        thumb = {
            Box(
                Modifier.size(26.dp).shadow(4.dp, CircleShape)
                    .background(TextPrimary, CircleShape).border(3.dp, AppBackground, CircleShape)
            )
        },
        track = {
            Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(50)).background(brush))
        }
    )
}

/** 電源ボタン(点灯色でぼんやり光る) */
@Composable
fun GlowRing(on: Boolean, glow: Color, enabled: Boolean, onClick: () -> Unit) {
    val t = rememberInfiniteTransition(label = "glow")
    val pulse by t.animateFloat(
        0.85f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p"
    )
    Box(
        Modifier.size(136.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (on) drawCircle(
                Brush.radialGradient(listOf(glow.copy(alpha = 0.55f * pulse), Color.Transparent)),
                radius = size.minDimension / 2
            )
            drawCircle(
                if (on) glow else AppOutline, radius = size.minDimension * 0.33f,
                style = Stroke(width = 6.dp.toPx())
            )
        }
        Icon(
            Icons.Rounded.PowerSettingsNew, contentDescription = "電源",
            tint = if (on) glow else TextSecondary, modifier = Modifier.size(40.dp)
        )
    }
}
