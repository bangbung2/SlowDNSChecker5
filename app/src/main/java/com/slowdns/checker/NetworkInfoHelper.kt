package com.slowdns.checker

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import java.net.Inet4Address

data class NetInfo(
    val transport: String,
    val operator: String?,
    val interfaceName: String?,
    val localIps: List<String>,
    val gateway: String?,
    val dnsServers: List<String>,
    val privateDns: String?
)

/** Deteksi DNS bawaan provider (DHCP/operator) lewat ConnectivityManager. */
object NetworkInfoHelper {

    @Suppress("DEPRECATION")
    private fun pickNetwork(cm: ConnectivityManager): Network? {
        // Utamakan jaringan non-VPN supaya yang terbaca adalah DNS asli provider,
        // bukan DNS milik VPN yang sedang aktif.
        val candidates = cm.allNetworks.filter {
            val c = cm.getNetworkCapabilities(it)
            c != null &&
                c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }
        val active = cm.activeNetwork
        return candidates.firstOrNull { it == active } ?: candidates.firstOrNull() ?: active
    }

    fun collect(ctx: Context): NetInfo? {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = pickNetwork(cm) ?: return null
        val lp = cm.getLinkProperties(net) ?: return null
        val caps = cm.getNetworkCapabilities(net)

        val transport = when {
            caps == null -> "Unknown"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Lainnya"
        }

        val operator = if (transport == "Seluler") {
            (ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)
                ?.networkOperatorName?.takeIf { it.isNotBlank() }
        } else null

        val ips = lp.linkAddresses.map { it.address }
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }
        val gateway = lp.routes.firstOrNull { it.isDefaultRoute && it.gateway != null }
            ?.gateway?.hostAddress?.substringBefore('%')
        val dns = lp.dnsServers.mapNotNull { it.hostAddress?.substringBefore('%') }

        var privateDns: String? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && lp.isPrivateDnsActive) {
            privateDns = lp.privateDnsServerName ?: "Otomatis"
        }

        return NetInfo(transport, operator, lp.interfaceName, ips, gateway, dns, privateDns)
    }
}
