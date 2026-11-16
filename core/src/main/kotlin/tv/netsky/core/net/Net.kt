package tv.netsky.core.net

import java.net.URI
import java.net.URLEncoder

/**
 * Turns whatever a person typed into a base URL NetSky can store.
 * Passwords embedded in the URL are rejected so they are not written into logs or bookmarks.
 */
object ServerAddress {
    fun normalizeBaseUrl(
        input: String,
        defaultPort: Int? = null,
        allowHttp: Boolean = true,
    ): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        if (trimmed.length > 300) return null
        val assumedScheme = !trimmed.contains("://")
        val withScheme = if (assumedScheme) "http://$trimmed" else trimmed
        val scheme = withScheme.substringBefore("://").lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (scheme == "http" && !allowHttp) return null
        val uri = try {
            URI(withScheme)
        } catch (_: Exception) {
            return null
        }
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        if (host.length > 253) return null
        if (uri.userInfo != null) return null
        val portPart = when {
            uri.port != -1 -> ":${uri.port}"
            assumedScheme && defaultPort != null && defaultPort in 1..65535 -> ":$defaultPort"
            else -> ""
        }
        val path = (uri.rawPath ?: "").trimEnd('/')
        if (path.contains("..")) return null
        return "$scheme://$host$portPart$path"
    }
}

/**
 * Local-network host lists for the TVHeadend and Jellyfin port probes.
 * Scans are capped at a single /24 so a wide interface prefix cannot fan out across a campus network.
 */
object Ipv4Subnets {
    fun ipv4ToLong(address: String): Long? {
        val parts = address.split('.')
        if (parts.size != 4) return null
        val numbers = parts.map { part ->
            if (part.isEmpty() || part.length > 3 || part.any { !it.isDigit() }) return null
            val value = part.toIntOrNull() ?: return null
            if (value !in 0..255) return null
            value
        }
        return ((numbers[0].toLong() shl 24) or
            (numbers[1].toLong() shl 16) or
            (numbers[2].toLong() shl 8) or
            numbers[3].toLong()) and 0xFFFF_FFFFL
    }

    fun longToIpv4(value: Long): String {
        val bits = value and 0xFFFF_FFFFL
        return listOf(
            (bits ushr 24) and 0xFF,
            (bits ushr 16) and 0xFF,
            (bits ushr 8) and 0xFF,
            bits and 0xFF,
        ).joinToString(".")
    }

    fun broadcast(address: String, prefixLength: Int): String? {
        val ip = ipv4ToLong(address) ?: return null
        val prefix = prefixLength.coerceIn(0, 32)
        val mask = mask(prefix)
        val network = ip and mask
        val broadcast = network or (mask.inv() and 0xFFFF_FFFFL)
        return longToIpv4(broadcast)
    }

    /**
     * Hosts worth probing. Prefixes wider than /24 are narrowed to the /24 that contains [address].
     * The device's own address is skipped. .1 and .2 are returned first because small servers often live there.
     */
    fun hosts(address: String, prefixLength: Int, limit: Int = 254): List<String> {
        if (limit <= 0) return emptyList()
        val ip = ipv4ToLong(address) ?: return emptyList()
        val prefix = prefixLength.coerceIn(0, 32)
        val effective = maxOf(prefix, 24)
        val mask = mask(effective)
        val network = ip and mask
        val broadcast = network or (mask.inv() and 0xFFFF_FFFFL)
        val first = network + 1
        val last = broadcast - 1
        if (first > last) return emptyList()
        val result = LinkedHashSet<String>()
        fun offer(candidate: Long) {
            if (result.size >= limit) return
            if (candidate !in first..last || candidate == ip) return
            result.add(longToIpv4(candidate))
        }
        offer(network + 1)
        offer(network + 2)
        var cursor = first
        while (cursor <= last && result.size < limit) {
            offer(cursor)
            cursor++
        }
        return result.toList()
    }

    private fun mask(prefix: Int): Long {
        if (prefix <= 0) return 0L
        if (prefix >= 32) return 0xFFFF_FFFFL
        return (0xFFFF_FFFFL shl (32 - prefix)) and 0xFFFF_FFFFL
    }
}

object LogRedactor {
    private val querySecret = Regex("(?i)(api[_-]?key|access[_-]?token|token|password|passwd|pw)=([^&\\s]+)")
    private val jsonSecret = Regex("(?i)\"(Pw|Password|AccessToken|Token|api_key)\"\\s*:\\s*\"[^\"]*\"")
    private val authHeader = Regex("(?i)authorization:\\s*\\S+")
    private val basic = Regex("(?i)basic\\s+[A-Za-z0-9+/=]+")

    fun redact(message: String): String {
        var value = querySecret.replace(message) { "${it.groupValues[1]}=***" }
        value = jsonSecret.replace(value) { match ->
            val key = match.groupValues[1]
            "\"$key\":\"***\""
        }
        value = authHeader.replace(value, "Authorization: ***")
        value = basic.replace(value, "Basic ***")
        return value
    }
}

object BasicAuth {
    fun header(username: String, password: String): String {
        val raw = "$username:$password".encodeToByteArray()
        return "Basic ${base64(raw)}"
    }

    internal fun base64(data: ByteArray): String {
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var index = 0
        while (index < data.size) {
            val b0 = data[index].toInt() and 0xFF
            val b1 = if (index + 1 < data.size) data[index + 1].toInt() and 0xFF else 0
            val b2 = if (index + 2 < data.size) data[index + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(table[(triple ushr 18) and 63])
            out.append(table[(triple ushr 12) and 63])
            if (index + 1 < data.size) out.append(table[(triple ushr 6) and 63]) else out.append('=')
            if (index + 2 < data.size) out.append(table[triple and 63]) else out.append('=')
            index += 3
        }
        return out.toString()
    }
}

object FormEncoding {
    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
