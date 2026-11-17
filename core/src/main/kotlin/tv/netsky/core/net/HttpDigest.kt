package tv.netsky.core.net

import java.security.MessageDigest

/**
 * HTTP Digest headers for servers that refuse Basic, which is TVHeadend's usual setting.
 * The response is the RFC 2617 MD5 calculation. The password never leaves this function except inside the hash.
 */
object HttpDigest {
    fun authorization(
        username: String,
        password: String,
        method: String,
        uri: String,
        wwwAuthenticate: String,
        cnonce: String = "netsky",
        nc: String = "00000001",
    ): String? {
        val header = wwwAuthenticate.trim()
        if (!header.startsWith("Digest", ignoreCase = true)) return null
        val params = parseParams(header.substring(6))
        val realm = params["realm"] ?: return null
        val nonce = params["nonce"] ?: return null
        val algorithm = params["algorithm"] ?: "MD5"
        if (!algorithm.equals("MD5", ignoreCase = true)) return null
        val qop = params["qop"]
            ?.split(',')
            ?.map { it.trim() }
            ?.firstOrNull { it.equals("auth", ignoreCase = true) }
        val ha1 = md5("$username:$realm:$password")
        val ha2 = md5("${method.uppercase()}:$uri")
        val response = if (qop == null) {
            md5("$ha1:$nonce:$ha2")
        } else {
            md5("$ha1:$nonce:$nc:$cnonce:$qop:$ha2")
        }
        val parts = mutableListOf(
            "username=\"${quote(username)}\"",
            "realm=\"${quote(realm)}\"",
            "nonce=\"${quote(nonce)}\"",
            "uri=\"${quote(uri)}\"",
            "algorithm=MD5",
            "response=\"$response\"",
        )
        if (qop != null) {
            parts += "qop=$qop"
            parts += "nc=$nc"
            parts += "cnonce=\"${quote(cnonce)}\""
        }
        params["opaque"]?.let { parts += "opaque=\"${quote(it)}\"" }
        return "Digest ${parts.joinToString(", ")}"
    }

    /**
     * TVHeadend 4.3 sends SHA-256 first and MD5 second. Answering the SHA-256
     * challenge with Basic is what the server calls HTTP 400.
     */
    fun md5Challenge(challenges: List<String>): String? =
        challenges.firstOrNull { header ->
            val trimmed = header.trim()
            trimmed.startsWith("Digest", ignoreCase = true) &&
                algorithm(trimmed).let { it == null || it.equals("MD5", ignoreCase = true) }
        }

    fun algorithm(header: String): String? {
        val trimmed = header.trim()
        if (!trimmed.startsWith("Digest", ignoreCase = true)) return null
        return parseParams(trimmed.substring(6))["algorithm"]
    }

    internal fun parseParams(body: String): Map<String, String> {
        val values = linkedMapOf<String, String>()
        val text = body.trim()
        var index = 0
        while (index < text.length) {
            while (index < text.length && (text[index] == ' ' || text[index] == ',')) index++
            if (index >= text.length) break
            val equals = text.indexOf('=', index)
            if (equals < 0) break
            val key = text.substring(index, equals).trim().lowercase()
            index = equals + 1
            val value = if (index < text.length && text[index] == '"') {
                val start = index + 1
                var end = start
                while (end < text.length && text[end] != '"') end++
                index = (end + 1).coerceAtMost(text.length)
                text.substring(start, end)
            } else {
                val comma = text.indexOf(',', index).let { if (it < 0) text.length else it }
                val raw = text.substring(index, comma).trim()
                index = comma
                raw
            }
            if (key.isNotEmpty()) values[key] = value
        }
        return values
    }

    private fun quote(value: String): String = value.replace("\\", "\\\\").replace("\"", "")

    internal fun md5(value: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.ISO_8859_1))
        val out = StringBuilder(digest.size * 2)
        digest.forEach { byte -> out.append("%02x".format(byte)) }
        return out.toString()
    }
}
