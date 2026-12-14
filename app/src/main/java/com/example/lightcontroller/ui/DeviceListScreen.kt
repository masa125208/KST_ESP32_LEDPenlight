package com.example.lightcontroller.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lightcontroller.*
import com.example.lightcontroller.ui.theme.*

/** 接続前のデバイス選択画面(全画面) */
@Composable
fun DeviceListScreen(
    state: UiState,
    onScan: () -> Unit,
    onSelect: (LightDevice) -> Unit,
    onDelete: (LightDevice) -> Unit,
    onAdd: (DeviceKind, String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var showAdd by remember { mutableStateOf(false) }

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onScan, enabled = !state.scanning,
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)
            ) {
                if (state.scanning) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = TextSecondary)
                } else Icon(Icons.Rounded.Search, null)
                Spacer(Modifier.width(8.dp))
                Text(if (state.scanning) "検索中" else "再スキャン")
            }
            OutlinedButton(
                onClick = { showAdd = true },
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("デバイスを追加")
            }
        }

        state.message?.let {
            Text(it, color = if (state.scanning) TextSecondary else Rose, fontSize = 13.sp)
        }

        if (state.devices.isEmpty() && state.scanning) {
            Text("検索中…", color = TextSecondary, fontSize = 13.sp)
        }
        state.devices.forEach { d -> DeviceCard(d, d.title, d.host, onSelect, onDelete) }

        HorizontalDivider(color = AppOutline.copy(alpha = 0.5f))
        DeviceCard(LightDevice(DeviceKind.DEMO, "-"), "デモ画面を見る", "ネットワーク不要", onSelect, onDelete)
        Spacer(Modifier.height(24.dp))
    }

    if (showAdd) AddDeviceDialog(onDismiss = { showAdd = false }, onAdd = onAdd)
}

@Composable
private fun DeviceCard(
    d: LightDevice, title: String, subtitle: String,
    onSelect: (LightDevice) -> Unit, onDelete: (LightDevice) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppSurface)
            .border(1.dp, AppOutline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable { onSelect(d) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (d.kind == DeviceKind.DEMO) Icons.Rounded.Lightbulb else Icons.Rounded.Router, null, tint = Amber)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        if (d.manual) {
            IconButton(onClick = { onDelete(d) }) { Icon(Icons.Rounded.Delete, "削除", tint = TextSecondary) }
        } else {
            Icon(Icons.Rounded.ChevronRight, null, tint = TextSecondary)
        }
    }
}

@Composable
private fun AddDeviceDialog(onDismiss: () -> Unit, onAdd: (DeviceKind, String) -> Boolean) {
    var kind by remember { mutableStateOf(DeviceKind.PENLIGHT) }
    var host by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        title = { Text("デバイスを追加", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(DeviceKind.PENLIGHT, DeviceKind.ECHONET).forEach {
                        ChoiceTile(
                            if (it == DeviceKind.PENLIGHT) "ペンライト" else "ECHONET Lite",
                            kind == it, Modifier.weight(1f)
                        ) { kind = it }
                    }
                }
                OutlinedTextField(
                    value = host, onValueChange = { host = it; error = false },
                    label = { Text("IPアドレス(例: 192.168.4.1)") }, singleLine = true, isError = error,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (onAdd(kind, host.trim())) onDismiss() else error = true }) { Text("追加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } }
    )
}
