package tv.netsky.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import tv.netsky.core.NetSkyInfo
import tv.netsky.core.jellyfin.JellyfinAuthHeader
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.model.StoredJellyfin
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonPrimitive
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.random.Random

/** Listens for Jellyfin LibraryChanged and nudges the catalog to refresh. */
class JellyfinLibrarySocket(
    private val scope: CoroutineScope,
    private val deviceId: String,
    private val http: OkHttpClient,
) {
    var onLibraryChanged: (() -> Unit)? = null

    private val socketClient = http.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private var active: WebSocket? = null
    private var reconnectJob: Job? = null
    private var session: StoredJellyfin? = null
    @Volatile private var stopped = true

    fun start(stored: StoredJellyfin) {
        if (stored.product == "plex") {
            stop()
            return
        }
        val token = stored.accessToken ?: return
        if (session?.baseUrl == stored.baseUrl && session?.userId == stored.userId && session?.accessToken == token && !stopped) {
            return
        }
        stop()
        stopped = false
        session = stored
        connect(stored, token, attempt = 0)
    }

    fun stop() {
        stopped = true
        reconnectJob?.cancel()
        reconnectJob = null
        active?.close(1000, "stop")
        active = null
        session = null
    }

    private fun connect(stored: StoredJellyfin, token: String, attempt: Int) {
        if (stopped) return
        val wsBase = stored.baseUrl.trimEnd('/')
            .replace("https://", "wss://")
            .replace("http://", "ws://")
        val url = "$wsBase/socket?api_key=${java.net.URLEncoder.encode(token, Charsets.UTF_8.name())}"
        val auth = JellyfinAuthHeader.build(deviceId, NetSkyInfo.VERSION, token)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", auth)
            .header("X-Emby-Authorization", auth)
            .build()
        active = socketClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val inner = sessionStartJson(stored)
                val data = NetSkyJson.json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(inner))
                webSocket.send("""{"MessageType":"SessionsStart","Data":$data}""")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.contains("LibraryChanged", ignoreCase = true)) {
                    onLibraryChanged?.invoke()
                }
                if (text.contains("\"MessageType\":\"KeepAlive\"", ignoreCase = true)) {
                    webSocket.send("""{"MessageType":"KeepAlive"}""")
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scheduleReconnect(stored, token, attempt)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scheduleReconnect(stored, token, attempt)
            }
        })
    }

    private fun scheduleReconnect(stored: StoredJellyfin, token: String, attempt: Int) {
        if (stopped) return
        active = null
        reconnectJob?.cancel()
        val delayMs = min(60_000L, (1_000L shl min(attempt, 6)) + Random.nextLong(500))
        reconnectJob = scope.launch {
            delay(delayMs)
            if (isActive && !stopped) connect(stored, token, attempt + 1)
        }
    }

    private fun sessionStartJson(stored: StoredJellyfin): String {
        val start = SessionsStart(
            applicationVersion = NetSkyInfo.VERSION,
            deviceId = deviceId,
            deviceName = NetSkyInfo.DEVICE,
            clientName = NetSkyInfo.CLIENT,
            userId = stored.userId,
        )
        return NetSkyJson.json.encodeToString(SessionsStart.serializer(), start)
    }

    @kotlinx.serialization.Serializable
    private data class SessionsStart(
        @SerialName("ApplicationVersion") val applicationVersion: String,
        @SerialName("DeviceId") val deviceId: String,
        @SerialName("DeviceName") val deviceName: String,
        @SerialName("ClientName") val clientName: String,
        @SerialName("UserId") val userId: String,
    )
}