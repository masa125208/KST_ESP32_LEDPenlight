package com.example.lightcontroller.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lightcontroller.LightViewModel
import com.example.lightcontroller.ui.theme.*

private const val CONNECTING = "接続中…"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: LightViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val selected = ui.selected

    val connecting = selected != null && ui.message == CONNECTING
    val connected = selected != null && !connecting
    val error = ui.message?.takeIf { selected != null && it != CONNECTING }

    BackHandler(enabled = selected != null) { vm.deselect() }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppBackground),
                navigationIcon = {
                    if (selected != null) IconButton(onClick = vm::deselect) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "戻る", tint = TextPrimary)
                    }
                },
                title = {
                    Column {
                        Text(
                            if (selected == null) "ライトを選択" else "ライトコントローラ",
                            fontWeight = FontWeight.SemiBold, color = TextPrimary
                        )
                        Text(
                            selected?.let { "${it.title}・${it.host}" } ?: "同じWi-Fiのライトを探します",
                            fontSize = 12.sp, color = TextSecondary
                        )
                    }
                },
                actions = {
                    if (selected != null) {
                        if (connected) IconButton(onClick = vm::refresh) {
                            Icon(Icons.Rounded.Refresh, "更新", tint = TextSecondary)
                        }
                        ConnectionPill(connected, connecting) { vm.deselect() }
                        Spacer(Modifier.width(12.dp))
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            if (selected == null) {
                DeviceListScreen(
                    state = ui,
                    onScan = vm::scan, onSelect = vm::select,
                    onDelete = vm::removeManual, onAdd = vm::addManual,
                    modifier = Modifier.weight(1f)
                )
            } else {
                if (error != null) {
                    Card(
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Text(error, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                    }
                }
                ControlScreen(
                    state = ui, connected = connected,
                    onPower = vm::setPower, onBrightness = vm::setBrightness,
                    onColor = vm::setColor, onPreset = vm::applyPreset,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
