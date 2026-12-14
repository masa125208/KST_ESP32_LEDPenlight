package com.example.lightcontroller

enum class DeviceKind(val label: String) {
    PENLIGHT("ペンライト"),
    ECHONET("ECHONET Lite照明(リングライト等)"),
    DEMO("デモ")
}

data class LightDevice(
    val kind: DeviceKind,
    val host: String,
    val instance: Int = 1,
    val manual: Boolean = false
) {
    val id: String get() = "${kind.name}|$host|$instance"
    val title: String
        get() = when (kind) {
            DeviceKind.PENLIGHT -> "ペンライト"
            DeviceKind.DEMO -> "デモ(通信なし)"
            DeviceKind.ECHONET -> if (instance <= 1) "ECHONET Lite照明" else "ECHONET Lite照明 #$instance"
        }
}

data class LightState(val power: Boolean, val brightnessPercent: Int, val rgb: Int?)

data class Preset(val name: String, val rgb: Int)

val PRESETS: List<Preset> = listOf(
    Preset("レッド", 0xFF0000),
    Preset("オレンジ", 0xFF5000),
    Preset("イエロー", 0xFFC800),
    Preset("グリーン", 0x00FF00),
    Preset("シアン", 0x00C8FF),
    Preset("ブルー", 0x0000FF),
    Preset("パープル", 0x9600FF),
    Preset("ピンク", 0xFF0096),
    Preset("ホワイト", 0xFFFFFF)
)

data class UiState(
    val devices: List<LightDevice> = emptyList(),
    val scanning: Boolean = false,
    val message: String? = null,
    val selected: LightDevice? = null,
    val power: Boolean = true,
    val brightness: Int = 100,
    val rgb: Int = 0xFFFFFF
)

interface LightController {
    suspend fun fetchState(): LightState?
    suspend fun setPower(on: Boolean): Boolean
    suspend fun setBrightness(percent: Int): Boolean
    suspend fun setColor(rgb: Int): Boolean
    suspend fun setPreset(index: Int, rgb: Int): Boolean = setColor(rgb)
}
