package com.example.lightcontroller.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lightcontroller.PRESETS
import com.example.lightcontroller.UiState
import com.example.lightcontroller.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlScreen(
    state: UiState,
    connected: Boolean,
    onPower: (Boolean) -> Unit,
    onBrightness: (Int) -> Unit,
    onColor: (Int) -> Unit,
    onPreset: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val on = state.power
    val glow = rgbColor(state.rgb)

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard(title = "電源", subtitle = if (!connected) "接続中" else if (on) "点灯中" else "消灯") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                GlowRing(on = on && connected, glow = glow, enabled = connected) { onPower(!on) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceTile("ON", on, Modifier.weight(1f), connected) { onPower(true) }
                ChoiceTile("OFF", !on, Modifier.weight(1f), connected) { onPower(false) }
            }
        }

        SectionCard(title = "明るさ", subtitle = "${state.brightness}%") {
            GradientSlider(
                value = state.brightness.toFloat(), valueRange = 0f..100f,
                brush = Brush.horizontalGradient(listOf(Color(0xFF3A2C12), Amber)),
                enabled = connected && on,
                onValueChange = { onBrightness(it.toInt()) }
            )
        }

        SectionCard(title = "カラー", subtitle = "#%06X".format(state.rgb and 0xFFFFFF)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ColorWheel(
                    rgb = state.rgb, onColorChange = onColor,
                    enabled = connected && on,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val r = (state.rgb shr 16) and 255
                val g = (state.rgb shr 8) and 255
                val b = state.rgb and 255
                Text("R $r", color = Rose, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("G $g", color = Mint, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("B $b", color = Sky, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }

        SectionCard(title = "プリセット") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PRESETS.forEachIndexed { i, p ->
                    ColorSwatch(rgbColor(p.rgb), selected = (state.rgb and 0xFFFFFF) == p.rgb, enabled = connected && on) {
                        onPreset(i)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
