package tv.netsky.app

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import tv.netsky.core.net.BasicAuth
import tv.netsky.core.net.HttpDigest
import tv.netsky.app.data.AuthHolder
import tv.netsky.app.data.Backend
import tv.netsky.app.data.CatalogHub
import tv.netsky.app.data.JellyfinLibrarySocket
import tv.netsky.app.data.LibraryCache
import tv.netsky.app.data.OfflineShelf
import tv.netsky.app.data.PlaybackPad
import tv.netsky.app.data.SeriesStore
import tv.netsky.app.data.Session
import tv.netsky.app.data.SettingsStore
import tv.netsky.app.data.ShelfStore
import tv.netsky.app.data.ThirdPartyHub
import tv.netsky.app.data.ThirdPartyLaunch
import tv.netsky.app.data.VaultStore
import tv.netsky.app.data.WhatsNewHub
import tv.netsky.app.data.WishlistStore
import tv.netsky.app.BuildConfig
import tv.netsky.app.ui.NetSkyRoot
import tv.netsky.app.ui.NetSkyTheme
import java.util.concurrent.TimeUnit

class NetSkyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        SingletonImageLoader.setSafe(object : SingletonImageLoader.Factory {
            override fun newImageLoader(context: android.content.Context): ImageLoader = container.imageLoader
        })
    }
}

class AppContainer(context: android.content.Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val auth = AuthHolder()
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor(auth))
        .authenticator(TvHeadendAuthenticator(auth))
        .build()
    val session = Session(VaultStore(context), auth)
    val settings = SettingsStore(context, scope)
    val cache = LibraryCache()
    val shelves = ShelfStore(context)
    val series = SeriesStore(context)
    val offline = OfflineShelf(context)
    val playback = PlaybackPad()
    val playStatus = PlayStatus()
    val playerKeys = PlayerKeys()
    val backend = Backend(context, session, settings, auth, http, series)
    val librarySocket = JellyfinLibrarySocket(scope, session.deviceId(), http)
    val catalog = CatalogHub(scope, backend, shelves, session, librarySocket, cache)
    val thirdParty = ThirdPartyHub(scope, http, ThirdPartyLaunch.isAmazonTv(context))
    val wishlist = WishlistStore(context)
    val whatsNew = WhatsNewHub(scope, http, settings, catalog, BuildConfig.TMDB_API_KEY)
    val imageLoader: ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(http)) }
        .crossfade(true)
        .build()
}

private class TvHeadendAuthenticator(private val auth: AuthHolder) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        val attempt = earlierResponses(response)
        if (attempt >= 4) return null
        val user = auth.tvhUser ?: return null
        if (response.request.url.host != auth.tvhHost) return null
        if (auth.tvhPort > 0 && response.request.url.port != auth.tvhPort) return null
        val challenges = response.headers("WWW-Authenticate")
        val digest = HttpDigest.md5Challenge(challenges)
        val basic = challenges.firstOrNull { it.startsWith("Basic", ignoreCase = true) }
        val path = response.request.url.encodedPath.ifBlank { "/" }
        val query = response.request.url.encodedQuery
        val full = if (query.isNullOrEmpty()) path else "$path?$query"
        val digestHeader = if (digest != null) {
            HttpDigest.authorization(
                username = user,
                password = auth.tvhPassword.orEmpty(),
                method = response.request.method,
                uri = if (attempt == 1) full else path,
                wwwAuthenticate = digest,
                cnonce = java.lang.Long.toHexString(System.nanoTime()),
                nc = "0000000$attempt",
            )
        } else {
            null
        }
        // Basic is only sent when the server asked for it. A Digest server answers Basic with HTTP 400.
        val header = digestHeader ?: if (basic != null && digest == null) {
            BasicAuth.header(user, auth.tvhPassword.orEmpty())
        } else {
            null
        } ?: return null
        return response.request.newBuilder().header("Authorization", header).build()
    }

    private fun earlierResponses(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}

private class AuthInterceptor(private val auth: AuthHolder) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        val port = request.url.port
        val onLibrary = auth.jellyfinHost.equals(host, ignoreCase = true) && auth.jellyfinPort == port
        val header = when {
            auth.tvhHost.equals(host, ignoreCase = true) && auth.tvhPort == port -> auth.tvhHeader
            onLibrary -> auth.jellyfinHeader
            else -> null
        }
        val builder = request.newBuilder()
        if (header != null && request.header("Authorization") == null) builder.header("Authorization", header)
        val emby = auth.embyToken
        if (onLibrary && !emby.isNullOrBlank() && request.header("X-Emby-Token") == null) {
            builder.header("X-Emby-Token", emby)
        }
        return chain.proceed(builder.build())
    }
}

class PlayStatus {
    private val busy = MutableStateFlow(false)
    private val failure = MutableStateFlow<String?>(null)
    val opening: StateFlow<Boolean> = busy.asStateFlow()
    val error: StateFlow<String?> = failure.asStateFlow()

    fun begin() {
        busy.value = true
        failure.value = null
    }

    fun finish() {
        busy.value = false
    }

    fun fail(message: String) {
        failure.value = message
    }

    fun dismiss() {
        failure.value = null
    }
}

class PlayerKeys {
    @Volatile var onKey: ((android.view.KeyEvent) -> Boolean)? = null
}

class MainActivity : ComponentActivity() {
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val sink = (application as NetSkyApp).container.playerKeys.onKey
        if (sink?.invoke(event) == true) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as NetSkyApp).container
        setContent {
            NetSkyTheme {
                NetSkyRoot(container)
            }
        }
    }
}
