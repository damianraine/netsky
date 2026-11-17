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
import tv.netsky.app.data.LibraryCache
import tv.netsky.app.data.OfflineShelf
import tv.netsky.app.data.PlaybackPad
import tv.netsky.app.data.Session
import tv.netsky.app.data.SettingsStore
import tv.netsky.app.data.ShelfStore
import tv.netsky.app.data.VaultStore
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
    val offline = OfflineShelf(context)
    val playback = PlaybackPad()
    val backend = Backend(context, session, settings, auth, http)
    val imageLoader: ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(http)) }
        .crossfade(true)
        .build()
}

private class TvHeadendAuthenticator(private val auth: AuthHolder) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (earlierResponses(response) >= 2) return null
        val user = auth.tvhUser ?: return null
        if (response.request.url.host != auth.tvhHost) return null
        val challenge = response.headers("WWW-Authenticate").firstOrNull { it.isNotBlank() } ?: return null
        val uri = response.request.url.let { url ->
            val query = url.encodedQuery
            if (query.isNullOrEmpty()) url.encodedPath else "${url.encodedPath}?$query"
        }
        val header = when {
            challenge.startsWith("Digest", ignoreCase = true) -> HttpDigest.authorization(
                username = user,
                password = auth.tvhPassword.orEmpty(),
                method = response.request.method,
                uri = uri,
                wwwAuthenticate = challenge,
                cnonce = java.lang.Long.toHexString(System.nanoTime()),
            )
            challenge.startsWith("Basic", ignoreCase = true) -> BasicAuth.header(user, auth.tvhPassword.orEmpty())
            else -> null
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
        val header = when (request.url.host) {
            auth.jellyfinHost -> auth.jellyfinHeader
            auth.tvhHost -> auth.tvhHeader
            else -> null
        }
        val next = if (header != null && request.header("Authorization") == null) {
            request.newBuilder().header("Authorization", header).build()
        } else {
            request
        }
        return chain.proceed(next)
    }
}

class MainActivity : ComponentActivity() {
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
