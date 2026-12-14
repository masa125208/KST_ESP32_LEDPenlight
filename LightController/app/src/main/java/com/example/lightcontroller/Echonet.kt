package com.example.lightcontroller

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.*
import java.io.ByteArrayOutputStream
import java.net.*
import java.util.concurrent.atomic.AtomicInteger

class Prop(val epc: Int, val edt: ByteArray = ByteArray(0))

class Frame(
    val from: InetAddress, val tid: Int, val seoj: Int, val deoj: Int, val esv: Int, val props: List<Prop>
) {
    fun edt(epc: Int): ByteArray? = props.firstOrNull { it.epc == epc && it.edt.isNotEmpty() }?.edt
}

object Echonet {
    const val PORT = 3610
    const val MULTICAST_ADDR = "224.0.23.0"
    const val NODE_PROFILE = 0x0EF001
    const val CLASS_GENERAL_LIGHTING = 0x0290
    const val EPC_POWER = 0x80
    const val EPC_BRIGHTNESS = 0xB0
    const val EPC_RGB = 0xC0
    const val EPC_INSTANCE_LIST_NOTIFY = 0xD5
    const val EPC_INSTANCE_LIST = 0xD6
    const val ESV_SETC = 0x61
    const val ESV_GET = 0x62
    const val ESV_SETC_RES = 0x71
    const val ESV_GET_RES = 0x72
    const val ESV_INF = 0x73
    const val ESV_SETC_SNA = 0x51

    fun buildFrame(tid: Int, deoj: Int, esv: Int, props: List<Prop>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x10); out.write(0x81)
        out.write((tid shr 8) and 255); out.write(tid and 255)
        out.write(0x05); out.write(0xFF); out.write(0x01)               // SEOJ: コントローラ 05FF01
        out.write((deoj shr 16) and 255); out.write((deoj shr 8) and 255); out.write(deoj and 255)
        out.write(esv)
        out.write(props.size)
        for (p in props) { out.write(p.epc); out.write(p.edt.size); out.write(p.edt) }
        return out.toByteArray()
    }

    fun parse(buf: ByteArray, len: Int, from: InetAddress): Frame? {
        if (len < 12) return null
        fun u(i: Int) = buf[i].toInt() and 0xFF
        if (u(0) != 0x10 || u(1) != 0x81) return null
        val tid = (u(2) shl 8) or u(3)
        val seoj = (u(4) shl 16) or (u(5) shl 8) or u(6)
        val deoj = (u(7) shl 16) or (u(8) shl 8) or u(9)
        val esv = u(10)
        val opc = u(11)
        val props = ArrayList<Prop>()
        var pos = 12
        for (i in 0 until opc) {
            if (pos + 2 > len) return null
            val epc = u(pos); val pdc = u(pos + 1); pos += 2
            if (pos + pdc > len) return null
            props.add(Prop(epc, buf.copyOfRange(pos, pos + pdc)))
            pos += pdc
        }
        return Frame(from, tid, seoj, deoj, esv, props)
    }
}

class EchonetTransport {
    private var socket: MulticastSocket? = null
    private var job: Job? = null
    private val tid = AtomicInteger(0)
    private val _frames = MutableSharedFlow<Frame>(0, 128, BufferOverflow.DROP_OLDEST)
    val frames: SharedFlow<Frame> = _frames

    val isOpen: Boolean get() = socket?.isClosed == false
    fun nextTid(): Int = tid.incrementAndGet() and 0xFFFF

    suspend fun restart(scope: CoroutineScope, iface: String?) {
        stop()
        val s = withContext(Dispatchers.IO) { runCatching { open(iface) }.getOrNull() } ?: return
        socket = s
        job = scope.launch(Dispatchers.IO) {
            val buf = ByteArray(1500)
            while (isActive && !s.isClosed) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    s.receive(pkt)
                    Echonet.parse(buf, pkt.length, pkt.address)?.let { _frames.emit(it) }
                } catch (e: Exception) {
                    if (s.isClosed) break
                }
            }
        }
    }

    fun stop() {
        runCatching { socket?.close() }
        job?.cancel()
        socket = null
        job = null
    }

    fun open(iface: String?): MulticastSocket {
        val s = MulticastSocket(null as SocketAddress?)
        s.reuseAddress = true
        try { s.bind(InetSocketAddress(Echonet.PORT)) } catch (e: Exception) { s.bind(InetSocketAddress(0)) }
        val ni = iface?.let { runCatching { NetworkInterface.getByName(it) }.getOrNull() }
        runCatching {
            val g = InetAddress.getByName(Echonet.MULTICAST_ADDR)
            if (ni != null) {
                s.networkInterface = ni
                s.joinGroup(InetSocketAddress(g, Echonet.PORT), ni)
            } else s.joinGroup(g)
        }
        return s
    }

    suspend fun sendTo(addr: InetAddress, data: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { socket!!.send(DatagramPacket(data, data.size, addr, Echonet.PORT)) }
    }

    /** 送信→同一TID・同一送信元のフレームを待つ。timeoutMs(既定700)で再送、retries(既定2)回まで。 */
    suspend fun request(
        host: InetAddress, deoj: Int, esv: Int, props: List<Prop>,
        timeoutMs: Long = 700, retries: Int = 2
    ): Frame? {
        repeat(retries) {
            val t = nextTid()
            val data = Echonet.buildFrame(t, deoj, esv, props)
            val res = withTimeoutOrNull(timeoutMs) {
                _frames
                    .onSubscription { sendTo(host, data) }
                    .first { it.tid == t && it.from == host }
            }
            if (res != null) return res
        }
        return null
    }
}
