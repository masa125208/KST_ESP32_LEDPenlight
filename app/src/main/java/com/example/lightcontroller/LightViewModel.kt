package com.example.lightcontroller

import android.app.Application
import android.content.Context
import android.net.wifi.WifiManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LightViewModel(app: Application) : AndroidViewModel(app) {
    private val transport = EchonetTransport()
    private val discovery = Discovery(transport)
    private val prefs = app.getSharedPreferences("lights", Context.MODE_PRIVATE)

    private val _ui = MutableStateFlow(UiState(devices = loadManual()))
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var controller: LightController? = null
    private var scanJob: Job? = null
    private var workers: Job? = null
    private var brightnessCh = Channel<Int>(Channel.UNLIMITED)
    private var colorCh = Channel<Int>(Channel.UNLIMITED)

    init { scan() }

    fun scan() {
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            _ui.update { it.copy(devices = it.devices.filter { d -> d.manual }, scanning = true, message = null) }
            val net = WifiHelper.bindAndDescribe(getApplication())
            if (net == null) {
                _ui.update { it.copy(scanning = false, message = "Wi-Fiに接続されていません") }
                return@launch
            }
            val wm = getApplication<Application>().applicationContext.getSystemService("wifi") as WifiManager
            val lock = wm.createMulticastLock("lightctl")
            lock.acquire()
            try {
                transport.restart(viewModelScope, net.iface)
                discovery.scan(net) { addDevice(it) }
            } finally {
                lock.release()
            }
            _ui.update {
                it.copy(
                    scanning = false,
                    message = if (it.devices.isNotEmpty()) null
                    else "ライトが見つかりませんでした。同じWi-Fiに接続しているか確認するか、IPアドレスで追加してください"
                )
            }
        }
    }

    private fun addDevice(d: LightDevice) {
        _ui.update { s ->
            if (s.devices.any { it.id == d.id }) s
            else s.copy(devices = (s.devices + d).sortedWith(compareBy({ it.kind }, { it.host })))
        }
    }

    fun addManual(kind: DeviceKind, host: String): Boolean {
        if (!Regex("^(\\d{1,3}\\.){3}\\d{1,3}$").matches(host)) return false
        addDevice(LightDevice(kind, host, 1, true))
        saveManual()
        return true
    }

    fun removeManual(d: LightDevice) {
        _ui.update { s -> s.copy(devices = s.devices.filterNot { it.id == d.id }) }
        saveManual()
    }

    private fun saveManual() {
        val set = _ui.value.devices.filter { it.manual }.map { "${it.kind.name}|${it.host}|${it.instance}" }.toSet()
        prefs.edit().putStringSet("manual", set).apply()
    }

    private fun loadManual(): List<LightDevice> =
        (prefs.getStringSet("manual", emptySet()) ?: emptySet()).mapNotNull {
            runCatching {
                val p = it.split("|")
                LightDevice(DeviceKind.valueOf(p[0]), p[1], p[2].toInt(), true)
            }.getOrNull()
        }

    fun select(d: LightDevice) {
        deselect()
        _ui.update { it.copy(selected = d, message = "接続中…") }
        viewModelScope.launch {
            if (d.kind != DeviceKind.DEMO) {
                val net = WifiHelper.bindAndDescribe(getApplication())
                if (d.kind == DeviceKind.ECHONET && net != null && !transport.isOpen) {
                    transport.restart(viewModelScope, net.iface)
                }
            }
            val c: LightController = when (d.kind) {
                DeviceKind.PENLIGHT -> PenlightController(d.host)
                DeviceKind.ECHONET -> EchonetController(transport, d.host, d.instance)
                DeviceKind.DEMO -> DemoController()
            }
            controller = c
            startWorkers(c)
            load(c)
        }
    }

    fun deselect() {
        workers?.cancel()
        controller = null
        _ui.update { it.copy(selected = null, message = null) }
    }

    fun refresh() {
        val c = controller ?: return
        viewModelScope.launch { load(c) }
    }

    private suspend fun load(c: LightController) {
        val s = c.fetchState()
        if (s == null) report(false)
        else _ui.update {
            it.copy(message = null, power = s.power, brightness = s.brightnessPercent, rgb = s.rgb ?: it.rgb)
        }
    }

    private fun startWorkers(c: LightController) {
        brightnessCh = Channel(Channel.UNLIMITED)
        colorCh = Channel(Channel.UNLIMITED)
        val bch = brightnessCh
        val cch = colorCh
        workers = viewModelScope.launch {
            launch { for (v in bch) { report(c.setBrightness(v)); delay(40) } }
            launch { for (v in cch) { report(c.setColor(v)); delay(40) } }
        }
    }

    fun setPower(on: Boolean) {
        val c = controller ?: return
        _ui.update { it.copy(power = on) }
        viewModelScope.launch { report(c.setPower(on)) }
    }

    fun setBrightness(percent: Int) {
        if (controller == null || percent == _ui.value.brightness) return
        _ui.update { it.copy(brightness = percent) }
        brightnessCh.trySend(percent)
    }

    fun setColor(rgb: Int) {
        if (controller == null) return
        _ui.update { it.copy(rgb = rgb) }
        colorCh.trySend(rgb)
    }

    fun applyPreset(index: Int) {
        val c = controller ?: return
        val p = PRESETS[index]
        colorCh.tryReceive()
        _ui.update { it.copy(rgb = p.rgb) }
        viewModelScope.launch { report(c.setPreset(index, p.rgb)) }
    }

    fun report(ok: Boolean) {
        _ui.update { it.copy(message = if (ok) null else "デバイスから応答がありません") }
    }

    override fun onCleared() {
        transport.stop()
        super.onCleared()
    }
}
