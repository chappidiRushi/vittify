package com.reddy.vittify.webcompanion.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.Inet4Address
import java.net.InetAddress
import javax.inject.Inject
import javax.inject.Singleton

data class LanInterfaceInfo(
    val ipv4Address: Inet4Address,
    val hostAddress: String,
    val prefixLength: Int,
)

/**
 * Enforces local-Wi-Fi-only execution by resolving the active Wi-Fi IPv4 interface
 * and validating that remote client sockets belong to the local network.
 */
@Singleton
class LanNetworkGuard @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun resolveActiveWifiIpv4(): LanInterfaceInfo? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val activeNetwork = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return null
        }
        val linkProps = cm.getLinkProperties(activeNetwork) ?: return null
        val ipv4Link = linkProps.linkAddresses
            .firstOrNull { link ->
                val addr = link.address
                addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress
            } ?: return null

        val ipv4 = ipv4Link.address as Inet4Address
        val host = ipv4.hostAddress ?: return null
        return LanInterfaceInfo(
            ipv4Address = ipv4,
            hostAddress = host,
            prefixLength = ipv4Link.prefixLength,
        )
    }

    fun isAllowedLanClient(remoteIp: String, interfaceInfo: LanInterfaceInfo): Boolean {
        val cleaned = remoteIp.substringBefore('%').removePrefix("::ffff:")
        val parsed = runCatching { InetAddress.getByName(cleaned) }.getOrNull() ?: return false
        if (parsed.isLoopbackAddress) return true
        if (parsed !is Inet4Address || !parsed.isSiteLocalAddress) return false

        return sameSubnet(
            local = interfaceInfo.ipv4Address.address,
            remote = parsed.address,
            prefixLength = interfaceInfo.prefixLength.coerceIn(8, 30),
        )
    }

    private fun sameSubnet(local: ByteArray, remote: ByteArray, prefixLength: Int): Boolean {
        if (local.size != 4 || remote.size != 4) return false
        val mask = if (prefixLength == 0) 0 else (-1 shl (32 - prefixLength))
        val localInt = bytesToInt(local) and mask
        val remoteInt = bytesToInt(remote) and mask
        return localInt == remoteInt
    }

    private fun bytesToInt(b: ByteArray): Int =
        ((b[0].toInt() and 0xFF) shl 24) or
            ((b[1].toInt() and 0xFF) shl 16) or
            ((b[2].toInt() and 0xFF) shl 8) or
            (b[3].toInt() and 0xFF)
}
