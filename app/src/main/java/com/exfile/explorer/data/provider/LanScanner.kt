package com.exfile.explorer.data.provider

import com.exfile.explorer.model.ProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

data class DiscoveredLanDevice(
    val ip: String,
    val hostname: String,
    val providerType: ProviderType,
    val port: Int
)

/**
 * Fast concurrent LAN scanner for SMB (445), Synology (5000/5001), FTP (21), SFTP (22), and WebDAV (5005/5006).
 */
object LanScanner {

    fun getLocalSubnetPrefix(): String? {
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        return ip.substringBeforeLast('.')
                    }
                }
            }
        }
        return null
    }

    suspend fun scanLan(targetType: ProviderType? = null): List<DiscoveredLanDevice> = withContext(Dispatchers.IO) {
        val prefix = getLocalSubnetPrefix() ?: return@withContext emptyList()
        val portsToCheck = when (targetType) {
            ProviderType.SMB, ProviderType.OPENMEDIAVAULT -> listOf(445 to targetType, 22 to targetType)
            ProviderType.SYNOLOGY_DSM, ProviderType.SYNOLOGY_DRIVE -> listOf(5001 to targetType, 5000 to targetType)
            ProviderType.FTP, ProviderType.FTPS -> listOf(21 to targetType)
            ProviderType.SFTP, ProviderType.SSH -> listOf(22 to targetType)
            ProviderType.WEBDAV -> listOf(5006 to ProviderType.WEBDAV, 5005 to ProviderType.WEBDAV, 443 to ProviderType.WEBDAV)
            else -> listOf(
                445 to ProviderType.SMB,
                5001 to ProviderType.SYNOLOGY_DSM,
                21 to ProviderType.FTP,
                22 to ProviderType.SFTP
            )
        }

        val results = mutableListOf<DiscoveredLanDevice>()
        // Scan in batches of 32 hosts to stay fast and avoid socket exhaustion on STB
        for (batchStart in 1..254 step 32) {
            val batchEnd = minOf(254, batchStart + 31)
            val batchHits = coroutineScope {
                (batchStart..batchEnd).map { hostNum ->
                    async {
                        val ip = "$prefix.$hostNum"
                        val found = mutableListOf<DiscoveredLanDevice>()
                        for ((port, type) in portsToCheck) {
                            if (isPortOpen(ip, port, 220)) {
                                val host = runCatching {
                                    val name = InetAddress.getByName(ip).hostName
                                    if (name == ip) ip else name
                                }.getOrDefault(ip)
                                found += DiscoveredLanDevice(ip, host, type, port)
                                break
                            }
                        }
                        found
                    }
                }.awaitAll().flatten()
            }
            results += batchHits
        }
        results
    }

    private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }
}
