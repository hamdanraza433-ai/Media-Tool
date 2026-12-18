package com.mediaflow.downloader.util

import android.util.Log
import okhttp3.Dns
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

/**
 * Resilient DNS resolver for Pocket Studio.
 * 1. Checks in-memory cache for previously resolved hosts.
 * 2. Tries standard system DNS.
 * 3. Falls back to Google DoH (8.8.8.8 / 8.8.4.4) and Cloudflare DoH (1.1.1.1).
 * 4. Falls back to built-in known IPs for platforms that suffer regional ISP DNS blocking.
 */
object FallbackDns : Dns {
    private const val TAG = "PocketStudio-DNS"
    private val cache = ConcurrentHashMap<String, List<InetAddress>>()

    // Known static fallback IPs for critical CDNs frequently blocked by regional ISPs
    private val KNOWN_FALLBACK_IPS = mapOf(
        "cdn.syndication.twimg.com" to listOf("199.232.80.159", "151.101.140.159"),
        "video.twimg.com" to listOf("199.232.80.158", "140.248.128.158"),
        "pbs.twimg.com" to listOf("199.232.80.159", "140.248.128.159"),
        "api.fxtwitter.com" to listOf("104.21.32.221", "172.67.185.127"),
        "api.vxtwitter.com" to listOf("104.21.28.188", "172.67.142.185")
    )

    override fun lookup(hostname: String): List<InetAddress> {
        // 1. In-memory cache
        cache[hostname]?.let { return it }

        // 2. Try System DNS
        try {
            val systemAddresses = Dns.SYSTEM.lookup(hostname)
            if (systemAddresses.isNotEmpty()) {
                cache[hostname] = systemAddresses
                return systemAddresses
            }
        } catch (e: Exception) {
            Log.w(TAG, "System DNS failed for $hostname: ${e.message}. Attempting DoH fallback...")
        }

        // 3. Fallback to DNS-over-HTTPS via direct IP addresses (no DNS lookup needed to reach 8.8.8.8)
        val dohAddresses = resolveViaDoh(hostname)
        if (dohAddresses.isNotEmpty()) {
            cache[hostname] = dohAddresses
            Log.i(TAG, "Resolved $hostname via DoH: $dohAddresses")
            return dohAddresses
        }

        // 4. Static fallback for known blocked CDNs
        val staticIps = KNOWN_FALLBACK_IPS[hostname.lowercase()]
        if (!staticIps.isNullOrEmpty()) {
            val addresses = staticIps.mapNotNull { ip ->
                try {
                    val bytes = ip.split(".").map { it.toInt().toByte() }.toByteArray()
                    InetAddress.getByAddress(hostname, bytes)
                } catch (e: Exception) {
                    null
                }
            }
            if (addresses.isNotEmpty()) {
                cache[hostname] = addresses
                Log.i(TAG, "Resolved $hostname via static CDN map: $addresses")
                return addresses
            }
        }

        throw UnknownHostException("Could not resolve host: $hostname (tried System DNS, DoH, and static fallback)")
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        val dohEndpoints = listOf(
            "https://8.8.8.8/resolve?name=$hostname&type=A",
            "https://8.8.4.4/resolve?name=$hostname&type=A",
            "https://1.1.1.1/dns-query?name=$hostname&type=A"
        )

        for (endpoint in dohEndpoints) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL(endpoint)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3000
                    setRequestProperty("Accept", "application/dns-json")
                    setRequestProperty("User-Agent", "Mozilla/5.0 PocketStudio/1.1")
                }

                if (conn.responseCode == 200) {
                    val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(jsonStr)
                    val answers = json.optJSONArray("Answer")
                    if (answers != null && answers.length() > 0) {
                        val addresses = mutableListOf<InetAddress>()
                        for (i in 0 until answers.length()) {
                            val ans = answers.getJSONObject(i)
                            val type = ans.optInt("type", 0)
                            val data = ans.optString("data", "")
                            // Type 1 is A record (IPv4 address)
                            if (type == 1 && data.matches(Regex("""^\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}$"""))) {
                                try {
                                    val bytes = data.split(".").map { it.toInt().toByte() }.toByteArray()
                                    addresses.add(InetAddress.getByAddress(hostname, bytes))
                                } catch (ignored: Exception) {}
                            }
                        }
                        if (addresses.isNotEmpty()) return addresses
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "DoH lookup at $endpoint failed for $hostname: ${e.message}")
            } finally {
                conn?.disconnect()
            }
        }
        return emptyList()
    }
}
