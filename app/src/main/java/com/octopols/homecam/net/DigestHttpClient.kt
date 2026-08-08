package com.octopols.homecam.net

import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.random.Random

/**
 * A minimal HTTP client that can satisfy the NVR's auth challenge.
 *
 * The NVR's snapshot endpoint answers an unauthenticated request with `401` and a
 * `WWW-Authenticate: Digest ...` challenge. Digest is not something `HttpURLConnection` handles on
 * its own, and embedding `user:pass@` in an `http://` URL — which works for RTSP and in a browser —
 * is ignored outright by `HttpURLConnection`. So the exchange is implemented here: probe, parse the
 * challenge, answer it.
 *
 * Scope is deliberately narrow. This is not a general HTTP stack: it does one GET against one device
 * on the LAN and returns bytes or null.
 *
 * **On MD5.** RFC 2617 Digest specifies MD5, and that is what the NVR offers — the algorithm is
 * dictated by the device, not chosen here. It is also not what protects this traffic: the session is
 * plaintext HTTP on a LAN segment, so anyone positioned to attack the hash can already read the
 * frames going past. The real controls are elsewhere — the camera network is behind CGNAT with no
 * inbound path, and remote access goes over P2P rather than an exposed port.
 */
class DigestHttpClient(
    private val user: String,
    private val password: String,
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
) {

    /**
     * GETs [url], answering a Digest or Basic challenge if one comes back.
     *
     * @return the response body, or null if the request failed for any reason. Callers are UI
     *   surfaces that need to degrade to a placeholder rather than crash, so failures are values
     *   here, not exceptions.
     */
    fun get(url: String): ByteArray? {
        val first = try {
            openAndRead(url, authorization = null)
        } catch (e: IOException) {
            Log.w(TAG, "GET failed: ${e.message}")
            return null
        }

        if (first.body != null) return first.body
        if (first.status != HttpURLConnection.HTTP_UNAUTHORIZED) return null

        val challenge = first.authenticateHeader ?: return null
        val authorization = buildAuthorization(challenge, url) ?: return null

        return try {
            openAndRead(url, authorization).body
        } catch (e: IOException) {
            Log.w(TAG, "Authenticated GET failed: ${e.message}")
            null
        }
    }

    /** Whether the endpoint answers at all — used by the health probe. */
    fun canReach(url: String): Boolean = get(url) != null

    private fun openAndRead(url: String, authorization: String?): Response {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = false
            // The NVR keeps sockets open for a long time; the app polls instead, so a lingering
            // pooled connection is just a socket the device has to hold for nothing.
            setRequestProperty("Connection", "close")
            if (authorization != null) setRequestProperty("Authorization", authorization)
        }

        try {
            val status = connection.responseCode
            val body = if (status == HttpURLConnection.HTTP_OK) {
                connection.inputStream.use { it.readBytes() }
            } else {
                // Draining the error stream lets the socket be reused or closed cleanly instead of
                // being torn down, which is what causes the occasional stall on repeated polls.
                connection.errorStream?.use { it.readBytes() }
                null
            }
            return Response(
                status = status,
                body = body,
                authenticateHeader = connection.getHeaderField(HEADER_WWW_AUTHENTICATE),
            )
        } finally {
            connection.disconnect()
        }
    }

    /** Builds the `Authorization` header value that answers [challenge]. */
    private fun buildAuthorization(challenge: String, url: String): String? {
        val scheme = challenge.substringBefore(' ', missingDelimiterValue = challenge).trim()

        if (scheme.equals("Basic", ignoreCase = true)) {
            return "Basic " + base64("$user:$password")
        }
        if (!scheme.equals("Digest", ignoreCase = true)) {
            Log.w(TAG, "Unsupported auth scheme: $scheme")
            return null
        }

        val params = parseChallenge(challenge.substringAfter(' ', missingDelimiterValue = ""))
        val realm = params["realm"] ?: return null
        val nonce = params["nonce"] ?: return null
        val opaque = params["opaque"]
        // The challenge may advertise several qop values; "auth" is the only one relevant to a GET.
        val qop = params["qop"]
            ?.split(',')
            ?.map { it.trim() }
            ?.firstOrNull { it.equals("auth", ignoreCase = true) }

        // Path plus query, exactly as sent. The channel is in the query string, so dropping it
        // would produce a hash the NVR computes differently and rejects.
        val parsed = URL(url)
        val digestUri = buildString {
            append(parsed.path)
            parsed.query?.let { append('?').append(it) }
        }

        val ha1 = md5("$user:$realm:$password")
        val ha2 = md5("GET:$digestUri")

        val nonceCount = "00000001"
        val clientNonce = randomHex()
        val response = if (qop != null) {
            md5("$ha1:$nonce:$nonceCount:$clientNonce:$qop:$ha2")
        } else {
            // Pre-RFC-2617 form. Some older Dahua firmware omits qop entirely.
            md5("$ha1:$nonce:$ha2")
        }

        return buildString {
            append("Digest ")
            append("username=\"").append(user).append("\", ")
            append("realm=\"").append(realm).append("\", ")
            append("nonce=\"").append(nonce).append("\", ")
            append("uri=\"").append(digestUri).append("\", ")
            if (qop != null) {
                append("qop=").append(qop).append(", ")
                append("nc=").append(nonceCount).append(", ")
                append("cnonce=\"").append(clientNonce).append("\", ")
            }
            append("response=\"").append(response).append("\"")
            if (opaque != null) append(", opaque=\"").append(opaque).append("\"")
        }
    }

    /**
     * Splits a challenge's comma-separated `key=value` pairs.
     *
     * Hand-rolled rather than a regex split on commas because `qop="auth,auth-int"` contains a comma
     * *inside* a quoted value — splitting naively corrupts the qop list and the hash silently
     * mismatches.
     */
    private fun parseChallenge(raw: String): Map<String, String> {
        val params = mutableMapOf<String, String>()
        val key = StringBuilder()
        val value = StringBuilder()
        var readingKey = true
        var inQuotes = false

        fun commit() {
            val k = key.toString().trim().lowercase(Locale.US)
            if (k.isNotEmpty()) params[k] = value.toString().trim().trim('"')
            key.setLength(0)
            value.setLength(0)
            readingKey = true
        }

        for (char in raw) {
            when {
                char == '"' -> {
                    inQuotes = !inQuotes
                    if (!readingKey) value.append(char)
                }
                char == '=' && readingKey && !inQuotes -> readingKey = false
                char == ',' && !inQuotes -> commit()
                readingKey -> key.append(char)
                else -> value.append(char)
            }
        }
        commit()
        return params
    }

    private fun md5(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
    }

    private fun randomHex(): String =
        (0 until 8).joinToString("") { Random.nextInt(16).toString(16) }

    private fun base64(input: String): String =
        android.util.Base64.encodeToString(
            input.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP,
        )

    private class Response(
        val status: Int,
        val body: ByteArray?,
        val authenticateHeader: String?,
    )

    private companion object {
        const val TAG = "DigestHttpClient"
        const val HEADER_WWW_AUTHENTICATE = "WWW-Authenticate"
        const val DEFAULT_CONNECT_TIMEOUT_MS = 4_000
        const val DEFAULT_READ_TIMEOUT_MS = 6_000
    }
}
