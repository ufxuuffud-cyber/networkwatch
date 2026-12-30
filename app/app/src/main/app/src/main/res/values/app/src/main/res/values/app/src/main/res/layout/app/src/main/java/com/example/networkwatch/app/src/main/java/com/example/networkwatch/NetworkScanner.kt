package com.example.networkwatch

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.*
import java.io.File
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class Device(val ip: String, val mac: String, val name: String, val isNew: Boolean)

object NetworkScanner {
    private const val PREFS = "network_watch"
    private const val KEY_KNOWN = "known_ips"
    private val PROBE_PORTS = listOf(80, 443, 22, 8080, 53)

    /** Returns the first three octets of the current Wi-Fi subnet, e.g. "192.168.1". */
    fun localSubnetPrefix(context: Context): String? {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val ip = wifi.connectionInfo.ipAddress
        if (ip == 0) return null
        return "${ip and 0xff}.${(ip shr 8) and 0xff}.${(ip shr 16) and 0xff}"
    }

    /** A host counts as alive if it accepts a connection or actively refuses one. */
    private fun isAlive(ip: String): Boolean {
        for (port in PROBE_PORTS) {
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ip, port), 400)
                    return true
                }
            } catch (_: ConnectException) {
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    /** Reads the kernel ARP table. Newer Android versions may hide most entries. */
    private fun readArp(): Map<String, String> {
        val map = HashMap<String, String>()
        try {
            File("/proc/net/arp").readLines().drop(1).forEach { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 4 && parts[3] != "00:00:00:00:00:00") {
                    map[parts[0]] = parts[3]
                }
            }
        } catch (_: Exception) {
        }
        return map
    }

    suspend fun scan(context: Context, prefix: String): List<Device> = coroutineScope {
        val alive = (1..254).map { i ->
            async(Dispatchers.IO) {
                val ip = "$prefix.$i"
                if (isAlive(ip)) ip else null
            }
        }.awaitAll().filterNotNull()

        val arp = readArp()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val known = prefs.getStringSet(KEY_KNOWN, emptySet())!!.toSet()

        val devices = alive.map { ip ->
            val name = try {
                InetAddress.getByName(ip).canonicalHostName.takeIf { it != ip } ?: "غير معروف"
            } catch (_: Exception) {
                "غير معروف"
            }
            Device(
                ip = ip,
                mac = arp[ip] ?: "غير متاح",
                name = name,
                isNew = !known.contains(ip)
            )
        }

        prefs.edit().putStringSet(KEY_KNOWN, known + alive).apply()
        devices
    }
}
