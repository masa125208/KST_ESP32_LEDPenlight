package com.example.lightcontroller

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.Inet4Address
import java.net.InetAddress

class WifiNet(val addr: Inet4Address, val prefix: Int, val iface: String?) {
    /** /24〜/30 の範囲(自分自身を除く)の全ホスト */
    fun hosts(): List<String> {
        val ip = addr.address.fold(0L) { a, b -> (a shl 8) or (b.toLong() and 255) }
        val p = maxOf(prefix, 24).coerceAtMost(30)
        val mask = (0xFFFFFFFFL shl (32 - p)) and 0xFFFFFFFFL
        val network = ip and mask
        val broadcast = (0xFFFFFFFFL and mask.inv()) or network
        return ((network + 1) until broadcast).filter { it != ip }.map {
            "${(it shr 24) and 255}.${(it shr 16) and 255}.${(it shr 8) and 255}.${it and 255}"
        }
    }
}

object WifiHelper {
    /** Wi-Fiネットワークにプロセスをバインドし、IPv4アドレス情報を返す。 */
    fun bindAndDescribe(ctx: Context): WifiNet? {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return null
        val net = cm.allNetworks.firstOrNull {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: return null
        cm.bindProcessToNetwork(net)
        val lp = cm.getLinkProperties(net) ?: return null
        val la = lp.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
        return WifiNet(la.address as Inet4Address, la.prefixLength, lp.interfaceName)
    }
}

class Discovery(private val transport: EchonetTransport) {

    suspend fun scan(net: WifiNet, onFound: (LightDevice) -> Unit) = coroutineScope {
        val hosts = net.hosts()
        val pen = async { scanPenlights(hosts, onFound) }
        val ech = async { scanEchonet(hosts, onFound) }
        pen.await(); ech.await()
    }

    /** GET /api/status に effectIndex・brightness・power が揃う機器をペンライトとみなす。 */
    suspend fun scanPenlights(hosts: List<String>, onFound: (LightDevice) -> Unit) = coroutineScope {
        val sem = Semaphore(48)
        hosts.map { h ->
            async(Dispatchers.IO) {
                sem.withPermit {
                    val j = httpGetJson(h, "/api/status", 500, 800)
                    if (j != null && j.has("effectIndex") && j.has("brightness") && j.has("power")) {
                        onFound(LightDevice(DeviceKind.PENLIGHT, h))
                    }
                }
            }
        }.awaitAll()
    }

    suspend fun scanEchonet(hosts: List<String>, onFound: (LightDevice) -> Unit) = coroutineScope {
        val seen = HashSet<String>()
        fun add(host: String, inst: Int) {
            if (seen.add("$host|$inst")) onFound(LightDevice(DeviceKind.ECHONET, host, inst))
        }
        val collector = launch(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
            transport.frames.collect { f ->
                if (f.esv != Echonet.ESV_GET_RES && f.esv != Echonet.ESV_INF) return@collect
                val host = f.from.hostAddress ?: return@collect
                val cls = f.seoj shr 8
                if (cls == Echonet.CLASS_GENERAL_LIGHTING) add(host, f.seoj and 0xFF)
                if (cls == 0x0EF0) {
                    val e = f.edt(Echonet.EPC_INSTANCE_LIST_NOTIFY) ?: f.edt(Echonet.EPC_INSTANCE_LIST) ?: return@collect
                    val n = e[0].toInt() and 0xFF
                    for (i in 0 until n) {
                        val o = 1 + i * 3
                        if (o + 2 >= e.size) break
                        val c = ((e[o].toInt() and 0xFF) shl 8) or (e[o + 1].toInt() and 0xFF)
                        if (c == Echonet.CLASS_GENERAL_LIGHTING) add(host, e[o + 2].toInt() and 0xFF)
                    }
                }
            }
        }
        val nodeReq = { Echonet.buildFrame(transport.nextTid(), Echonet.NODE_PROFILE, Echonet.ESV_GET, listOf(Prop(Echonet.EPC_INSTANCE_LIST))) }
        val lightReq = { Echonet.buildFrame(transport.nextTid(), 0x029001, Echonet.ESV_GET, listOf(Prop(Echonet.EPC_POWER))) }
        val group = InetAddress.getByName(Echonet.MULTICAST_ADDR)
        repeat(2) {
            transport.sendTo(group, nodeReq())
            transport.sendTo(group, lightReq())
            delay(150)
        }
        for (h in hosts) {
            val a = InetAddress.getByName(h)
            transport.sendTo(a, nodeReq())
            transport.sendTo(a, lightReq())
            delay(2)
        }
        delay(1500)
        collector.cancel()
    }
}
