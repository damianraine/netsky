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
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import tv.netsky.app.data.AuthHolder
import tv.netsky.app.data.Backend
import tv.netsky.app.data.LibraryCache
import tv.netsky.app.data.PlaybackPad
import tv.netsky.app.data.Session
import tv.netsky.app.data.SettingsStore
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
        .build()
    val session = Session(VaultStore(context), auth)
    val settings = SettingsStore(context, scope)
    val cache = LibraryCache()
    val playback = PlaybackPad()
    val backend = Backend(context, session, settings, auth, http)
    val imageLoader: ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(http)) }
        .crossfade(true)
        .build()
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
