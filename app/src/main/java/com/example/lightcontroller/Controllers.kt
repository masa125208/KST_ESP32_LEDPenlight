package com.example.lightcontroller

import java.net.InetAddress
import kotlin.math.roundToInt

/** ペンライト(ESP32 SoftAP / HTTP REST) */
class PenlightController(private val host: String) : LightController {
    suspend fun call(path: String) = httpGetJson(host, path)

    override suspend fun fetchState(): LightState? {
        val it = httpGetJson(host, "/api/status") ?: return null
        return LightState(
            it.optBoolean("power", true),
            (it.optInt("brightness", 0) * 100 / 255.0).roundToInt(),
            (it.optInt("r") shl 16) or (it.optInt("g") shl 8) or it.optInt("b")
        )
    }

    override suspend fun setPower(on: Boolean): Boolean =
        httpGetJson(host, "/api/power?on=${if (on) 1 else 0}", readMs = 4000) != null

    override suspend fun setBrightness(percent: Int): Boolean =
        call("/api/brightness?value=${(percent.coerceIn(0, 100) * 255 / 100.0).roundToInt()}") != null

    override suspend fun setColor(rgb: Int): Boolean =
        call("/api/color?r=${(rgb shr 16) and 255}&g=${(rgb shr 8) and 255}&b=${rgb and 255}") != null

    override suspend fun setPreset(index: Int, rgb: Int): Boolean {
        call("/api/effect?index=0") ?: return false
        return call("/api/colorIndex?index=$index") != null
    }
}

/** ECHONET Lite 一般照明(0x0290) / UDP 3610 */
class EchonetController(
    private val transport: EchonetTransport,
    host: String,
    instance: Int
) : LightController {
    private val addr: InetAddress = InetAddress.getByName(host)
    private val deoj = 0x029000 or instance

    override suspend fun fetchState(): LightState? {
        val f = transport.request(
            addr, deoj, Echonet.ESV_GET,
            listOf(Prop(Echonet.EPC_POWER), Prop(Echonet.EPC_BRIGHTNESS), Prop(Echonet.EPC_RGB))
        ) ?: return null
        val power = f.edt(Echonet.EPC_POWER)?.let { (it[0].toInt() and 0xFF) == 0x30 }
        val br = f.edt(Echonet.EPC_BRIGHTNESS)?.let { (it[0].toInt() and 0xFF).coerceIn(0, 100) }
        val rgb = f.edt(Echonet.EPC_RGB)?.takeIf { it.size >= 3 }?.let {
            ((it[0].toInt() and 0xFF) shl 16) or ((it[1].toInt() and 0xFF) shl 8) or (it[2].toInt() and 0xFF)
        }
        if (power == null && br == null && rgb == null) return null
        return LightState(power ?: true, br ?: 100, rgb)
    }

    override suspend fun setPower(on: Boolean) = set(Echonet.EPC_POWER, intArrayOf(if (on) 0x30 else 0x31))
    override suspend fun setBrightness(percent: Int) = set(Echonet.EPC_BRIGHTNESS, intArrayOf(percent.coerceIn(0, 100)))
    override suspend fun setColor(rgb: Int) =
        set(Echonet.EPC_RGB, intArrayOf((rgb shr 16) and 255, (rgb shr 8) and 255, rgb and 255))

    private suspend fun set(epc: Int, edt: IntArray): Boolean {
        val bytes = ByteArray(edt.size) { edt[it].toByte() }
        val r = transport.request(addr, deoj, Echonet.ESV_SETC, listOf(Prop(epc, bytes)))
        return r != null && r.esv == Echonet.ESV_SETC_RES
    }
}

/** 通信なしのデモ */
class DemoController : LightController {
    private var power = true
    private var brightness = 100
    private var rgb = 0xFFFFFF
    override suspend fun fetchState() = LightState(power, brightness, rgb)
    override suspend fun setPower(on: Boolean): Boolean { power = on; return true }
    override suspend fun setBrightness(percent: Int): Boolean { brightness = percent; return true }
    override suspend fun setColor(rgb: Int): Boolean { this.rgb = rgb; return true }
}
