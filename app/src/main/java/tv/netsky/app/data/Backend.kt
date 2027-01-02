package tv.netsky.app.data

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tv.netsky.core.NetSkyInfo
import tv.netsky.core.artwork.Pictures
import tv.netsky.core.catalog.EndSeasonWarning
import tv.netsky.core.catalog.Bonfire
import tv.netsky.core.catalog.Christmas
import tv.netsky.core.catalog.Halloween
import tv.netsky.core.catalog.HouseCalendar
import tv.netsky.core.catalog.LiveGuide
import tv.netsky.core.catalog.SeasonalShelves
import tv.netsky.core.catalog.WatchedThisYear
import tv.netsky.core.catalog.OnDemandCatalog
import tv.netsky.core.catalog.RetroInput
import tv.netsky.core.catalog.RetroPlanner
import tv.netsky.core.catalog.SurfShows
import tv.netsky.core.guide.GuideSources
import tv.netsky.core.guide.Xmltv
import tv.netsky.core.jellyfin.JellyfinAuthHeader
import tv.netsky.core.plex.PlexHeaders
import tv.netsky.core.plex.PlexParsing
import tv.netsky.core.plex.PlexUrls
import tv.netsky.core.jellyfin.JellyfinDiscovery
import tv.netsky.core.jellyfin.JellyfinParsing
import tv.netsky.core.jellyfin.JellyfinPlayback
import tv.netsky.core.jellyfin.JellyfinPlaybackReport
import tv.netsky.core.jellyfin.JellyfinUrls
import tv.netsky.core.jellyfin.PlaybackReportKind
import tv.netsky.core.jellyfin.JellyfinItemPages
import tv.netsky.core.jellyfin.JellyfinNamePages
import tv.netsky.core.jellyfin.ParsedItems
import tv.netsky.core.jellyfin.StreamRequest
import tv.netsky.core.jellyfin.jellyfinItemTypes
import tv.netsky.core.plex.PlexPages
import kotlinx.serialization.json.JsonElement
import tv.netsky.core.model.Airing
import tv.netsky.app.BuildConfig
import tv.netsky.core.model.CollectionKind
import tv.netsky.core.model.Credit
import tv.netsky.core.model.PersonProfile
import tv.netsky.core.tmdb.CreditsMerge
import tv.netsky.core.model.DiscoveredServer
import tv.netsky.core.model.GuideSnapshot
import tv.netsky.core.model.LiveChannel
import tv.netsky.core.model.HomeRow
import tv.netsky.core.model.LibraryPage
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.NetSkySettings
import tv.netsky.core.model.OnDemandHome
import tv.netsky.core.model.PlayKind
import tv.netsky.core.model.RetroChannel
import tv.netsky.core.model.ServerKind
import tv.netsky.core.model.ServerVault
import tv.netsky.core.model.StoredJellyfin
import tv.netsky.core.model.StoredTvHeadend
import tv.netsky.core.model.isVideo
import tv.netsky.core.model.safeJellyfinPort
import tv.netsky.core.model.safeTvhPort
import tv.netsky.core.model.safeWindowHours
import tv.netsky.core.model.toOptions
import tv.netsky.core.net.BasicAuth
import tv.netsky.core.net.SignInText
import tv.netsky.core.net.Ipv4Subnets
import tv.netsky.core.net.LogRedactor
import tv.netsky.core.net.ServerAddress
import tv.netsky.core.showcase.ShowcaseCatalog
import tv.netsky.core.store.SettingsCodec
import tv.netsky.core.store.VaultCodec
import tv.netsky.core.tvheadend.TvHeadendParsing
import tv.netsky.core.tvheadend.TvHeadendUrls
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URI
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

private val Context.settingsDataStore by preferencesDataStore("netsky_settings")

class FriendlyException(message: String) : Exception(message)

class AuthHolder {
    @Volatile var jellyfinHost: String? = null
    @Volatile var jellyfinPort: Int = -1
    @Volatile var jellyfinHeader: String? = null
    @Volatile var embyToken: String? = null
    @Volatile var tvhHost: String? = null
    @Volatile var tvhPort: Int = -1
    @Volatile var tvhHeader: String? = null
    @Volatile var tvhUser: String? = null
    @Volatile var tvhPassword: String? = null

    fun prepareTv(baseUrl: String, username: String, password: String) {
        val user = SignInText.clean(username)
        val secret = SignInText.clean(password)
        tvhHost = hostOf(baseUrl)
        tvhPort = portOf(baseUrl, 9981)
        tvhUser = user.ifBlank { null }
        tvhPassword = secret
        // TVHeadend's usual login is Digest. A Basic header sent up front is often answered with HTTP 400.
        tvhHeader = null
    }
}

class VaultStore(context: Context) {
    private val file = File(context.noBackupFilesDir, "vault.bin")
    private val copy = File(context.noBackupFilesDir, "vault.copy")

    fun read(): ServerVault {
        if (file.exists() && file.length() >= 16) {
            try {
                return VaultCodec.decode(decrypt(file.readBytes()).decodeToString())
            } catch (_: Exception) {
                // The keystore key can change. Fall through to the copy.
            }
        }
        if (!copy.exists()) return ServerVault()
        return try {
            VaultCodec.decode(copy.readText())
        } catch (_: Exception) {
            ServerVault()
        }
    }

    fun write(vault: ServerVault) {
        val plain = VaultCodec.encode(vault).encodeToByteArray()
        file.parentFile?.mkdirs()
        try {
            file.writeBytes(encrypt(plain))
        } catch (_: Exception) {
            // Some televisions have no working keystore. The copy keeps the sign-in.
        }
        try {
            copy.writeBytes(plain)
        } catch (_: Exception) {
            // The session still lives in memory for this launch.
        }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val body = cipher.doFinal(plain)
        return byteArrayOf('N'.code.toByte(), 'S'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte(), iv.size.toByte()) +
            iv + body
    }

    private fun decrypt(blob: ByteArray): ByteArray {
        require(blob.size > 5 && blob[0] == 'N'.code.toByte())
        val ivLength = blob[4].toInt() and 0xFF
        val iv = blob.copyOfRange(5, 5 + ivLength)
        val body = blob.copyOfRange(5 + ivLength, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(body)
    }

    private companion object {
        const val ALIAS = "netsky.vault"
    }
}

class SettingsStore(context: Context, scope: CoroutineScope) {
    private val data = context.applicationContext.settingsDataStore
    private val key = stringPreferencesKey("json")
    val settings: StateFlow<NetSkySettings> = data.data
        .map { SettingsCodec.decode(it[key]) }
        .stateIn(scope, SharingStarted.Eagerly, NetSkySettings())

    suspend fun update(block: (NetSkySettings) -> NetSkySettings) {
        data.edit { prefs ->
            prefs[key] = SettingsCodec.encode(block(SettingsCodec.decode(prefs[key])))
        }
    }
}

class Session(private val vaultStore: VaultStore, private val auth: AuthHolder) {
    private val state = MutableStateFlow(initial())
    val vault: StateFlow<ServerVault> = state.asStateFlow()

    fun deviceId(): String = state.value.deviceId

    fun update(block: (ServerVault) -> ServerVault) {
        val next = block(state.value)
        state.value = next
        vaultStore.write(next)
        push(next)
    }

    private fun initial(): ServerVault {
        val saved = vaultStore.read()
        val ready = if (saved.deviceId.isBlank()) saved.copy(deviceId = UUID.randomUUID().toString()) else saved
        if (ready != saved) vaultStore.write(ready)
        push(ready)
        return ready
    }

    private fun push(vault: ServerVault) {
        auth.jellyfinHost = vault.jellyfin?.baseUrl?.let(::hostOf)
        auth.jellyfinPort = vault.jellyfin?.baseUrl?.let { portOf(it, 8096) } ?: -1
        auth.jellyfinHeader = vault.jellyfin?.accessToken?.let { token ->
            JellyfinAuthHeader.build(vault.deviceId, token = token)
        }
        auth.embyToken = vault.jellyfin?.accessToken?.takeIf { vault.jellyfin?.product == "emby" }
        val tv = vault.tvheadend
        if (tv != null) {
            auth.prepareTv(tv.baseUrl, tv.username.orEmpty(), tv.password.orEmpty())
        } else {
            auth.tvhHost = null
            auth.tvhPort = -1
            auth.tvhHeader = null
            auth.tvhUser = null
            auth.tvhPassword = null
        }
    }
}

class LibraryCache {
    private val items = linkedMapOf<String, MediaItem>()
    fun remember(list: List<MediaItem>) {
        list.forEach { items[it.id] = it }
    }
    fun get(id: String): MediaItem? = items[id]
}

data class PlaybackSpec(
    val title: String,
    val subtitle: String?,
    val url: String,
    val headers: Map<String, String>,
    val startMs: Long,
    val kind: PlayKind,
    val itemId: String? = null,
    val mediaSourceId: String? = null,
    val directPlay: Boolean = true,
    val playSessionId: String? = null,
    val subtitles: List<tv.netsky.core.jellyfin.RemoteSubtitle> = emptyList(),
    val audio: List<tv.netsky.core.jellyfin.AudioChoice> = emptyList(),
    val runtimeMs: Long? = null,
    val channelId: String? = null,
    val localFile: String? = null,
    val chapters: List<tv.netsky.core.jellyfin.ChapterMark> = emptyList(),
    val upNext: MediaItem? = null,
    /** Live programme window, so the seek ball can sit on the guide times. */
    val liveStartSec: Long? = null,
    val liveEndSec: Long? = null,
    /** Set while a Surf channel is playing, so the next listing starts on its own. */
    val surfChannel: Int? = null,
    val surfSlotStartMs: Long? = null,
    val endSeasonWarning: EndSeasonWarning.Level? = null,
    val container: String? = null,
    val audioStreamIndex: Int? = null,
    val alternateAudioStreamIndices: List<Int> = emptyList(),
) {
    override fun toString(): String = "PlaybackSpec(title=$title, kind=$kind)"
}

data class ZapStop(val id: String, val name: String, val programme: String?)

class PlaybackPad {
    private val state = MutableStateFlow<PlaybackSpec?>(null)
    val current: StateFlow<PlaybackSpec?> = state.asStateFlow()
    var liveStops: List<ZapStop> = emptyList()
    /** Guide position to restore after leaving a channel. */
    var guideChannelId: String? = null
    var guideEpochSec: Long? = null
    var guideBouquet: String? = null
    var liveGuide: tv.netsky.core.model.GuideSnapshot? = null
    var surfChannels: List<RetroChannel> = emptyList()
    fun play(spec: PlaybackSpec) {
        state.value = spec
    }
}

class Backend(
    context: Context,
    private val session: Session,
    private val settings: SettingsStore,
    val auth: AuthHolder,
    val http: OkHttpClient,
    private val seriesStore: SeriesStore,
) {
    private companion object {
        const val GUIDE_PAST_SEC = 2 * 3600L
        const val GUIDE_AHEAD_SEC = 18 * 3600L
        const val GUIDE_EVENT_CAP = 4_000
    }
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val probe = http.newBuilder()
        .connectTimeout(1_200, TimeUnit.MILLISECONDS)
        .readTimeout(1_200, TimeUnit.MILLISECONDS)
        .callTimeout(2_500, TimeUnit.MILLISECONDS)
        .build()
    private val tmdb = TmdbGateway(http, BuildConfig.TMDB_API_KEY)
    private val creditsCache = ConcurrentHashMap<String, List<Credit>>()

    fun remembered(): List<DiscoveredServer> {
        val vault = session.vault.value
        val saved = mutableListOf<DiscoveredServer>()
        vault.jellyfin?.let { server ->
            saved += DiscoveredServer(ServerKind.JELLYFIN, server.serverId.ifBlank { server.baseUrl }, server.serverName, server.baseUrl, null, false)
        }
        vault.tvheadend?.let { server ->
            saved += DiscoveredServer(ServerKind.TVHEADEND, "tvh:${server.baseUrl}", server.serverName, server.baseUrl, null, true)
        }
        return saved
    }

    suspend fun discover(onProgress: (String) -> Unit): List<DiscoveredServer> = withContext(Dispatchers.IO) {
        suspend fun report(message: String) = withContext(Dispatchers.Main) { onProgress(message) }
        val found = linkedMapOf<String, DiscoveredServer>()
        remembered().forEach { found[it.id] = it }
        report(if (found.isEmpty()) "asking who is JellyfinServer" else "checking the servers from last time")
        session.vault.value.jellyfin?.baseUrl?.let { base -> probeJellyfin(base, http)?.let { found[it.id] = it } }
        session.vault.value.tvheadend?.baseUrl?.let { base -> probeTvHeadend(base, http)?.let { found[it.id] = it } }
        discoverJellyfin().forEach { found.putIfAbsent(it.id, it) }
        val config = settings.settings.value.discovery
        if (config.probeTvHeadend || config.probeJellyfinHttp) {
            val hosts = localHosts()
            report("knocking on ${hosts.size} doors, politely")
            val gate = Semaphore(24)
            val probed = coroutineScope {
                hosts.map { host ->
                    async {
                        gate.withPermit {
                            val hits = mutableListOf<DiscoveredServer>()
                            if (config.probeJellyfinHttp) probeJellyfin("http://$host:${config.safeJellyfinPort()}")?.let(hits::add)
                            if (config.probeTvHeadend) probeTvHeadend("http://$host:${config.safeTvhPort()}")?.let(hits::add)
                            hits
                        }
                    }
                }.awaitAll()
            }
            probed.flatten().forEach { found.putIfAbsent(it.id, it) }
        }
        found.values.toList()
    }

    suspend fun connectJellyfin(baseUrl: String, username: String, password: String, remember: Boolean): StoredJellyfin =
        connectLibrary(baseUrl, username, password, remember, product = "jellyfin")

    suspend fun connectEmby(baseUrl: String, username: String, password: String, remember: Boolean): StoredJellyfin =
        connectLibrary(baseUrl, username, password, remember, product = "emby")

    suspend fun connectPlex(baseUrl: String, username: String, password: String, remember: Boolean): StoredJellyfin =
        withContext(Dispatchers.IO) {
            val name = SignInText.clean(username)
            val secret = SignInText.clean(password)
            if (name.isBlank() || secret.isBlank()) throw FriendlyException("Plex needs the account name and password.")
            val device = session.deviceId()
            val raw = postForm(PlexUrls.signIn(), PlexHeaders.signInBody(name, secret), PlexHeaders.signIn(device))
            val login = PlexParsing.parseSignIn(raw)
                ?: throw FriendlyException("Plex did not hand over a session. Check the account name and password.")
            val typed = baseUrl.trim()
            val base = if (typed.isEmpty()) {
                val found = runCatching {
                    PlexParsing.parseResources(get(PlexUrls.resources(), PlexHeaders.api(device, login.token)))
                }.getOrDefault(emptyList())
                found.firstOrNull()?.uri
                    ?: throw FriendlyException("Plex signed in, but no media server was found. Type the server address, usually http://the-computer:32400.")
            } else {
                ServerAddress.normalizeBaseUrl(typed, 32400, settings.settings.value.allowInsecureHttp)
                    ?: throw FriendlyException("That address does not look usable.")
            }
            val headers = PlexHeaders.api(device, login.token)
            val machine = runCatching { PlexParsing.machineId(get(PlexUrls.identity(base), headers)) }.getOrNull()
                ?: throw FriendlyException("Plex signed in, but $base did not answer. Check the address and that the server is switched on.")
            val stored = StoredJellyfin(
                baseUrl = base,
                serverName = "Plex",
                serverId = machine,
                userId = login.userId,
                username = login.username.ifBlank { name },
                accessToken = login.token,
                remember = remember,
                product = "plex",
            )
            session.update { it.copy(jellyfin = stored, preview = false, offline = false) }
            stored
        }

    private suspend fun connectLibrary(
        baseUrl: String,
        username: String,
        password: String,
        remember: Boolean,
        product: String,
    ): StoredJellyfin = withContext(Dispatchers.IO) {
        val base = ServerAddress.normalizeBaseUrl(baseUrl, allowHttp = settings.settings.value.allowInsecureHttp)
            ?: throw FriendlyException("That address does not look usable.")
        val name = SignInText.clean(username)
        val secret = SignInText.clean(password)
        val label = if (product == "emby") "Emby" else "Jellyfin"
        val headers = jellyfinHeaders(null).toMutableMap()
        headers["Content-Type"] = "application/json"
        if (product == "emby") {
            headers["X-Emby-Authorization"] = headers.getValue("Authorization").replace("MediaBrowser", "Emby")
        }
        val raw = post(
            JellyfinUrls.authenticate(base),
            """{"Username":${jsonString(name)},"Pw":${jsonString(secret)}}""",
            headers,
        )
        val login = JellyfinParsing.parseLogin(raw) ?: throw FriendlyException("$label did not hand over a session.")
        val info = runCatching { JellyfinParsing.parsePublicInfo(get(JellyfinUrls.publicInfo(base), headers)) }.getOrNull()
        val stored = StoredJellyfin(
            baseUrl = base,
            serverName = info?.name ?: label,
            serverId = info?.id ?: login.serverId,
            userId = login.userId,
            username = login.username.ifBlank { name },
            accessToken = login.accessToken,
            remember = remember,
            product = product,
        )
        session.update { it.copy(jellyfin = stored, preview = false, offline = false) }
        stored
    }

    suspend fun connectTvHeadend(baseUrl: String, username: String, password: String, remember: Boolean): StoredTvHeadend =
        withContext(Dispatchers.IO) {
            val base = ServerAddress.normalizeBaseUrl(baseUrl, 9981, settings.settings.value.allowInsecureHttp)
                ?: throw FriendlyException("That address does not look usable.")
            val name = SignInText.clean(username)
            val secret = SignInText.clean(password)
            auth.prepareTv(base, name, secret)
            try {
                val code = try {
                    probeCode(TvHeadendUrls.serverInfo(base), emptyMap(), http)
                } catch (error: Exception) {
                    throw FriendlyException(tvhWhy(error, base))
                }
                if (code == 401 && name.isBlank()) {
                    throw FriendlyException("TVHeadend at $base wants a username and password. Create one in the TVHeadend web page, then sign in here.")
                }
                if (code == 401) {
                    throw FriendlyException("TVHeadend refused that name or password at $base. Digest sign-in was tried. Check the user, the password, and that the user may use the web interface.")
                }
                if (code == 403) {
                    throw FriendlyException("This TVHeadend user is not allowed to use the API at $base. Enable web interface access for the user.")
                }
                if (code !in 200..299) throw FriendlyException("TVHeadend at $base answered HTTP $code.")
                try {
                    loadTvhChannels(base)
                } catch (error: FriendlyException) {
                    val detail = error.message.orEmpty()
                    if (detail.contains("401")) {
                        throw FriendlyException("The address answered, but that name or password cannot open the channel list at $base. Password length is ${secret.length}.")
                    }
                    if (detail.contains("403")) {
                        throw FriendlyException("This user cannot view channels at $base. In TVHeadend, allow the user to view channels and the web interface.")
                    }
                    throw error
                }
                val info = TvHeadendParsing.parseServerInfo(get(TvHeadendUrls.serverInfo(base)), "TVHeadend")
                    ?: throw FriendlyException("TVHeadend at $base answered, but not in a way NetSky understands.")
                val stored = StoredTvHeadend(base, info.name, name.ifBlank { null }, secret.ifBlank { null }, remember)
                session.update { it.copy(tvheadend = stored, preview = false, offline = false) }
                stored
            } catch (error: Exception) {
                session.update { it }
                if (error is FriendlyException) throw error
                throw FriendlyException(tvhWhy(error, base))
            }
        }

    suspend fun onDemand(): OnDemandHome = withContext(Dispatchers.IO) {
        tv.netsky.app.ui.TvUxTestHooks.onDemandHome?.invoke()?.let { return@withContext it }
        val session = requireJellyfin()
        if (session.product == "plex") return@withContext plexHome(session)
        val settings = settings.settings.value.onDemand
        val headers = jellyfinHeaders(session.accessToken)
        val libraries = JellyfinParsing.parseLibraries(get(JellyfinUrls.views(session.baseUrl, session.userId), headers))
        val resume = JellyfinParsing.parseItems(get(JellyfinUrls.resume(session.baseUrl, session.userId, 16), headers)).items
        val next = JellyfinParsing.parseItems(get(JellyfinUrls.nextUp(session.baseUrl, session.userId, 16), headers)).items
        val latest = libraries.filter { it.kind.isVideo && it.id !in settings.hiddenLibraryIds }.associate { library ->
            library.id to JellyfinParsing.parseItems(
                get(JellyfinUrls.latest(session.baseUrl, session.userId, library.id, 20), headers),
            ).items
        }
        val pool = resume + next + latest.values.flatten()
        var rows = OnDemandCatalog.build(libraries, resume, next, latest, settings)
        val clock = java.util.Calendar.getInstance()
        val month = clock.get(java.util.Calendar.MONTH) + 1
        val day = clock.get(java.util.Calendar.DAY_OF_MONTH)
        val year = clock.get(java.util.Calendar.YEAR)
        val seasonal = mutableListOf<MediaItem>()
        if (HouseCalendar.showChristmas(month, day)) {
            seasonal += runCatching { festive(session, headers, ::episodes) }.getOrDefault(emptyList())
        }
        if (HouseCalendar.showHalloween(month, day)) {
            seasonal += runCatching { themed(session, headers, listOf("Halloween"), "Halloween", Halloween::matches) }.getOrDefault(emptyList())
        }
        if (HouseCalendar.showBonfire(month, day)) {
            seasonal += runCatching { themed(session, headers, listOf("Bonfire"), "Bonfire", Bonfire::matches) }.getOrDefault(emptyList())
        }
        val dressed = pool + seasonal
        val lead = mutableListOf<HomeRow>()
        if (HouseCalendar.showChristmas(month, day)) lead += Christmas.rows(dressed, year)
        if (HouseCalendar.showHalloween(month, day)) {
            SeasonalShelves.row("halloween", "Halloween", dressed, year, Halloween::matches)?.let { lead += it }
        }
        if (HouseCalendar.showBonfire(month, day)) {
            SeasonalShelves.row("bonfire", "Bonfire Night", dressed, year, Bonfire::matches)?.let { lead += it }
        }
        rows = OnDemandCatalog.arrange(lead + rows, settings.homeOrder)
        val movieGenres = runCatching {
            jellyfinAllGenreNames(session, headers, "Movie")
        }.getOrDefault(emptyList())
        val showGenres = runCatching {
            jellyfinAllGenreNames(session, headers, "Series")
        }.getOrDefault(emptyList())
        OnDemandHome(
            serverName = session.serverName,
            libraries = libraries,
            rows = rows,
            preview = false,
            movieGenres = movieGenres,
            showGenres = showGenres,
        )
    }

    suspend fun collection(name: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext plexSearch(stored, name)
        val headers = jellyfinHeaders(stored.accessToken)
        val fetched = when {
            name.equals("Christmas", ignoreCase = true) -> festive(stored, headers, ::episodes)
            name.equals("Christmas TV", ignoreCase = true) -> Christmas.orderedTv(festive(stored, headers, ::episodes))
            name.equals("Christmas Movies", ignoreCase = true) -> Christmas.orderedMovies(festive(stored, headers, ::episodes))
            name.equals("Halloween", ignoreCase = true) ->
                themed(stored, headers, listOf("Halloween"), "Halloween", Halloween::matches)
            name.equals("Bonfire", ignoreCase = true) || name.equals("Bonfire Night", ignoreCase = true) ->
                themed(stored, headers, listOf("Bonfire"), "Bonfire", Bonfire::matches)
            name.equals("Movies", ignoreCase = true) -> jellyfinAllByType(stored, headers, "Movie")
            name.equals("TV", ignoreCase = true) -> jellyfinAllByType(stored, headers, "Series")
            name.startsWith("movie:") ->
                jellyfinAllByGenre(stored, headers, name.substringAfter(":"), "Movie")
            name.startsWith("series:") ->
                jellyfinAllByGenre(stored, headers, name.substringAfter(":"), "Series")
            else -> jellyfinAllByGenre(stored, headers, name)
        }
        fetched.distinctBy { it.id }
    }

    /** Theme song on the detail screen. Jellyfin's theme audio, then any audio file in the folder. */
    fun themeAudio(itemId: String): Pair<String, Map<String, String>>? {
        val stored = session.vault.value.jellyfin ?: return null
        if (stored.product == "plex" || stored.accessToken.isNullOrBlank() || itemId.isBlank()) return null
        val headers = jellyfinHeaders(stored.accessToken)
        val fromTheme = runCatching {
            JellyfinParsing.themeSongId(get(JellyfinUrls.themeMedia(stored.baseUrl, itemId, stored.userId), headers))
        }.getOrNull()
        val audioId = fromTheme ?: runCatching {
            JellyfinParsing.parseItems(get(JellyfinUrls.folderAudio(stored.baseUrl, stored.userId, itemId), headers)).items
                .firstOrNull { it.id.isNotBlank() }?.id
        }.getOrNull()
        if (audioId.isNullOrBlank()) return null
        return JellyfinUrls.audioPlayback(stored.baseUrl, audioId) to headers
    }

    suspend fun similarItems(itemId: String, limit: Int = 12): List<MediaItem> = withContext(Dispatchers.IO) {
        val delayMs = tv.netsky.app.ui.TvUxTestHooks.similarItemsDelayMs
        if (delayMs > 0) delay(delayMs)
        tv.netsky.app.ui.TvUxTestHooks.similarItemsHandler?.invoke(itemId, limit)?.let { return@withContext it }
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext emptyList()
        val headers = jellyfinHeaders(stored.accessToken)
        runCatching {
            JellyfinParsing.parseItems(
                get(JellyfinUrls.similar(stored.baseUrl, stored.userId, itemId, limit), headers),
            ).items.filter { it.type == MediaType.MOVIE || it.type == MediaType.SERIES }
        }.getOrDefault(emptyList())
    }

    suspend fun itemsFeaturingPerson(personId: String, movies: Boolean): List<MediaItem> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex" || personId.isBlank()) return@withContext emptyList()
        val types = if (movies) "Movie" else "Series"
        val headers = jellyfinHeaders(stored.accessToken)
        jellyfinAllByPerson(stored, headers, personId, types)
    }

    suspend fun fetchPerson(personId: String): tv.netsky.core.model.PersonProfile? = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex" || personId.isBlank()) return@withContext null
        val headers = jellyfinHeaders(stored.accessToken)
        runCatching {
            JellyfinParsing.parsePerson(get(JellyfinUrls.person(stored.baseUrl, stored.userId, personId), headers))
        }.getOrNull()
    }

    suspend fun fetchPersonProfile(personId: String, fallbackName: String, tmdbPersonId: String?): tv.netsky.core.model.PersonProfile? =
        withContext(Dispatchers.IO) {
            if (personId.isNotBlank() && !CreditsMerge.isTmdbOnly(personId)) {
                fetchPerson(personId)?.copy(tmdbPersonId = tmdbPersonId)
            } else {
                val tmdbId = tmdbPersonId ?: personId.removePrefix("tmdb:").takeIf { CreditsMerge.isTmdbOnly(personId) }
                tmdbId?.let { tmdb.personProfile(it) } ?: PersonProfile(id = personId, name = fallbackName)
            }
        }

    suspend fun genreNames(movie: Boolean): List<String> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext emptyList()
        val types = if (movie) "Movie" else "Series"
        runCatching {
            jellyfinAllGenreNames(stored, jellyfinHeaders(stored.accessToken), types)
        }.getOrDefault(emptyList())
    }

    suspend fun browseRecent(movie: Boolean, limit: Int = 24): List<MediaItem> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext emptyList()
        val types = if (movie) "Movie" else "Series"
        val headers = jellyfinHeaders(stored.accessToken)
        runCatching {
            JellyfinParsing.parseItems(
                get(JellyfinUrls.recentByType(stored.baseUrl, stored.userId, types, limit), headers),
            ).items
        }.getOrDefault(emptyList())
    }

    suspend fun genrePick(movie: Boolean, genre: String, limit: Int = 24): List<MediaItem> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext emptyList()
        val types = if (movie) "Movie" else "Series"
        val headers = jellyfinHeaders(stored.accessToken)
        val page = runCatching {
            JellyfinParsing.parseItems(
                get(JellyfinUrls.byGenreRated(stored.baseUrl, stored.userId, genre, types, limit, 0), headers),
            ).items
        }.getOrDefault(emptyList())
        tv.netsky.core.catalog.GenreShelf.rank(page).take(limit)
    }

    suspend fun fetchItem(itemId: String): MediaItem? = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") {
            return@withContext PlexParsing.metadata(get(PlexUrls.metadata(stored.baseUrl, itemId), plexHeaders(stored))).firstOrNull()
        }
        JellyfinParsing.parseItem(get(JellyfinUrls.item(stored.baseUrl, stored.userId, itemId), jellyfinHeaders(stored.accessToken)))
    }

    suspend fun itemCredits(item: MediaItem): List<Credit> = withContext(Dispatchers.IO) {
        creditsCache[item.id]?.let { cached ->
            if (cached.isNotEmpty() || item.people.isEmpty()) return@withContext cached
            creditsCache.remove(item.id)
        }
        var merged = item.people
        if (item.type == MediaType.EPISODE) {
            val seriesId = item.seriesId?.takeIf { it.isNotBlank() }
            if (seriesId != null) {
                val seriesPeople = fetchItem(seriesId)?.people.orEmpty()
                merged = CreditsMerge.union(seriesPeople, merged)
            }
        }
        if (tmdb.enabled()) {
            var tmdbShowId = item.tmdbId?.toString()
            if (tmdbShowId.isNullOrBlank()) {
                item.imdbId?.let { tmdb.tmdbIdForImdb(it) }?.let { tmdbShowId = it }
            }
            if (item.type == MediaType.EPISODE && tmdbShowId.isNullOrBlank()) {
                item.seriesId?.let { fetchItem(it) }?.let { series ->
                    tmdbShowId = series.tmdbId?.toString() ?: series.imdbId?.let { tmdb.tmdbIdForImdb(it) }
                }
            }
            if (!tmdbShowId.isNullOrBlank()) {
                val kind = if (item.type == MediaType.MOVIE) MediaType.MOVIE else MediaType.SERIES
                tmdb.creditsFor(tmdbShowId!!, kind)?.let { lines ->
                    merged = CreditsMerge.merge(merged, lines)
                }
            }
        }
        creditsCache[item.id] = merged
        merged
    }

    suspend fun resolveJellyfinPersonId(name: String): String? = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex" || name.isBlank()) return@withContext null
        val headers = jellyfinHeaders(stored.accessToken)
        val hits = runCatching {
            JellyfinParsing.parsePersonSummaries(get(JellyfinUrls.personsSearch(stored.baseUrl, name), headers))
        }.getOrDefault(emptyList())
        hits.firstOrNull { it.second.equals(name, ignoreCase = true) }?.first
            ?: hits.firstOrNull()?.first
    }

    suspend fun setPlayed(item: MediaItem, played: Boolean): MediaItem = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") {
            runCatching { get(PlexUrls.scrobble(stored.baseUrl, item.id, played), plexHeaders(stored)) }
            val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            return@withContext item.copy(played = played, lastPlayedYear = if (played) year else null, resumePositionMs = if (played) null else item.resumePositionMs)
        }
        val url = JellyfinUrls.played(stored.baseUrl, stored.userId, item.id)
        val headers = jellyfinHeaders(stored.accessToken)
        if (played) post(url, "{}", headers) else delete(url, headers)
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        item.copy(played = played, lastPlayedYear = if (played) year else null, resumePositionMs = if (played) null else item.resumePositionMs)
    }

    suspend fun setFavorite(item: MediaItem, favorite: Boolean): MediaItem = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") {
            val flag = if (favorite) "1" else "0"
            runCatching {
                putEmpty(
                    "${stored.baseUrl.trimEnd('/')}/library/metadata/${tv.netsky.core.net.FormEncoding.encode(item.id)}?favorite=$flag",
                    plexHeaders(stored),
                )
            }
            return@withContext item.copy(favorite = favorite)
        }
        val url = JellyfinUrls.favorite(stored.baseUrl, stored.userId, item.id)
        val headers = jellyfinHeaders(stored.accessToken)
        if (favorite) post(url, "{}", headers) else delete(url, headers)
        item.copy(favorite = favorite)
    }

    suspend fun openItem(item: MediaItem, startMs: Long): PlaybackSpec = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext plexPlay(stored, item, startMs)
        val warning = endSeasonWarningFor(item, startMs)
        val playback = settings.settings.value.playback
        val direct = playback.preferDirectPlay
        val headers = jellyfinHeaders(stored.accessToken)
        val bitrate = playback.maxBitrateMbps.coerceAtLeast(40) * 1_000_000
        val choice = runCatching {
            val raw = post(
                JellyfinUrls.playbackInfo(stored.baseUrl, item.id),
                JellyfinPlayback.requestJson(stored.userId, if (direct) 0L else startMs, bitrate),
                headers,
            )
            JellyfinPlayback.choose(raw, stored.baseUrl, item.id, direct, startMs)
        }.getOrNull()
        val upNext = nextEpisode(stored, item, headers)
        if (choice != null) {
            val (headline, line) = playbackNames(item)
            return@withContext PlaybackSpec(
                title = headline,
                subtitle = line,
                url = choice.url,
                headers = headers,
                startMs = if (direct || choice.direct) startMs.coerceAtLeast(0) else choice.startMs,
                kind = PlayKind.ON_DEMAND,
                itemId = item.id,
                mediaSourceId = choice.mediaSourceId ?: item.mediaSourceId,
                directPlay = direct || choice.direct,
                playSessionId = choice.playSessionId,
                subtitles = choice.subtitles,
                audio = choice.audio,
                runtimeMs = item.runtimeMs,
                chapters = choice.chapters,
                upNext = upNext,
                endSeasonWarning = warning,
                container = choice.container,
                audioStreamIndex = choice.audioStreamIndex,
                alternateAudioStreamIndices = choice.alternateAudioStreamIndices,
            )
        }
        val (headline, line) = playbackNames(item)
        PlaybackSpec(
            title = headline,
            subtitle = line,
            url = JellyfinUrls.stream(
                StreamRequest(
                    baseUrl = stored.baseUrl,
                    itemId = item.id,
                    mediaSourceId = item.mediaSourceId,
                    startMs = if (direct) 0L else startMs,
                    compatible = !direct,
                ),
            ),
            headers = headers,
            startMs = if (direct) startMs else 0L,
            kind = PlayKind.ON_DEMAND,
            itemId = item.id,
            mediaSourceId = item.mediaSourceId,
            directPlay = direct,
            playSessionId = UUID.randomUUID().toString(),
            runtimeMs = item.runtimeMs,
            upNext = upNext,
            endSeasonWarning = warning,
        )
    }

    private suspend fun endSeasonWarningFor(item: MediaItem, startMs: Long): EndSeasonWarning.Level? {
        val seriesId = item.seriesId?.takeIf { it.isNotBlank() } ?: return null
        val bundle = seriesStore.peek(seriesId)
        val seasons = bundle?.seasons?.takeIf { it.isNotEmpty() } ?: seasons(seriesId)
        val episodes = bundle?.episodes?.takeIf { it.isNotEmpty() } ?: episodes(seriesId)
        if (episodes.isEmpty()) return null
        val status = bundle?.series?.seriesStatus
            ?: runCatching { fetchItem(seriesId)?.seriesStatus }.getOrNull()
        return EndSeasonWarning.level(item, seasons, episodes, status, startMs)
    }

    private fun playbackNames(item: MediaItem): Pair<String, String?> {
        if (item.type != MediaType.EPISODE) return item.title to null
        val season = item.seasonNumber
        val episode = item.episodeNumber
        val code = if (season != null && episode != null) {
            "S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
        } else {
            null
        }
        val line = listOfNotNull(code, item.title, aired(item.premiere)).joinToString(" - ")
        return (item.seriesName ?: item.title) to line.ifBlank { null }
    }

    private fun aired(iso: String?): String? {
        val parts = iso?.split("-") ?: return null
        if (parts.size < 3) return null
        val day = parts[2].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull()?.minus(1)?.let { index ->
            arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec").getOrNull(index)
        } ?: return null
        return "$day $month ${parts[0]}"
    }

    private fun nextEpisode(stored: StoredJellyfin, item: MediaItem, headers: Map<String, String>): MediaItem? {
        if (item.type != MediaType.EPISODE) return null
        val seriesId = item.seriesId?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val episodes = JellyfinParsing.parseItems(
                get(JellyfinUrls.episodes(stored.baseUrl, stored.userId, seriesId), headers),
            ).items
            val index = episodes.indexOfFirst { it.id == item.id }
            if (index < 0) episodes.firstOrNull() else episodes.getOrNull(index + 1)
        }.getOrNull()
    }

    suspend fun reportPlayback(spec: PlaybackSpec, kind: PlaybackReportKind, positionMs: Long, paused: Boolean = false) {
        val itemId = spec.itemId ?: return
        if (spec.localFile != null) return
        if (!tv.netsky.core.catalog.SurfPlayback.reportsPlaybackToBackend(spec.kind, spec.surfChannel)) return
        val stored = session.vault.value.jellyfin ?: return
        if (stored.product == "plex") {
            val state = when {
                kind == PlaybackReportKind.STOP -> "stopped"
                paused -> "paused"
                else -> "playing"
            }
            val key = tv.netsky.core.net.FormEncoding.encode("/library/metadata/$itemId")
            val url = stored.baseUrl.trimEnd('/') +
                "/:/timeline?ratingKey=${tv.netsky.core.net.FormEncoding.encode(itemId)}" +
                "&key=$key&state=$state&time=$positionMs&duration=${spec.runtimeMs ?: 0L}"
            withContext(Dispatchers.IO) {
                runCatching { get(url, plexHeaders(stored)) }
                if (kind == PlaybackReportKind.STOP && WatchedThisYear.finished(positionMs, spec.runtimeMs)) {
                    runCatching { get(PlexUrls.scrobble(stored.baseUrl, itemId, true), plexHeaders(stored)) }
                }
            }
            return
        }
        val sessionId = spec.playSessionId ?: return
        val body = JellyfinPlaybackReport.body(
            itemId = itemId,
            mediaSourceId = spec.mediaSourceId,
            positionMs = positionMs,
            playSessionId = sessionId,
            kind = kind,
            paused = paused,
            directPlay = spec.directPlay,
        )
        val url = stored.baseUrl.trimEnd('/') + "/" + JellyfinPlaybackReport.path(kind)
        withContext(Dispatchers.IO) {
            runCatching { post(url, body, jellyfinHeaders(stored.accessToken)) }
            if (kind == PlaybackReportKind.STOP && WatchedThisYear.finished(positionMs, spec.runtimeMs)) {
                runCatching { post(JellyfinUrls.played(stored.baseUrl, stored.userId, itemId), "{}", jellyfinHeaders(stored.accessToken)) }
            }
        }
    }

    private suspend fun festive(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        loadEpisodes: suspend (String) -> List<MediaItem>,
    ): List<MediaItem> {
        val found = mutableListOf<MediaItem>()
        listOf("Christmas", "Xmas", "Holiday").forEach { genre ->
            found += runCatching { jellyfinAllByGenre(stored, headers, genre) }.getOrDefault(emptyList())
        }
        listOf("Christmas", "Xmas", "Claus").forEach { query ->
            found += runCatching { jellyfinAllSearch(stored, headers, query) }.getOrDefault(emptyList())
        }
        Christmas.extraMovieSearches.forEach { query ->
            found += runCatching { jellyfinAllSearch(stored, headers, query) }.getOrDefault(emptyList())
        }
        val seriesIds = linkedSetOf<String>()
        Christmas.extraTvSearches.forEach { query ->
            val hits = runCatching { jellyfinAllSearch(stored, headers, query) }.getOrDefault(emptyList())
            found += hits
            hits.filter { it.type == MediaType.SERIES }.forEach { series ->
                seriesIds += series.id
            }
        }
        seriesIds.forEach { seriesId ->
            found += runCatching { loadEpisodes(seriesId) }.getOrDefault(emptyList())
        }
        return found.filter { Christmas.matches(it) || Christmas.isMovieCandidate(it) || Christmas.isTvSpecial(it) }
            .distinctBy { it.id }
    }

    private fun themed(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        genres: List<String>,
        query: String,
        matches: (MediaItem) -> Boolean,
    ): List<MediaItem> {
        val found = mutableListOf<MediaItem>()
        genres.forEach { genre ->
            found += runCatching { jellyfinAllByGenre(stored, headers, genre) }.getOrDefault(emptyList())
        }
        found += runCatching { jellyfinAllSearch(stored, headers, query) }.getOrDefault(emptyList())
        return found.filter(matches).distinctBy { it.id }
    }

    suspend fun library(libraryId: String, kind: CollectionKind, start: Int): LibraryPage = withContext(Dispatchers.IO) {
        val session = requireJellyfin()
        val raw = get(
            JellyfinUrls.libraryItems(session.baseUrl, session.userId, libraryId, kind.jellyfinItemTypes(), start, 60),
            jellyfinHeaders(session.accessToken),
        )
        JellyfinParsing.page(raw, start)
    }

    suspend fun seasons(seriesId: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireJellyfin()
        if (session.product == "plex") {
            return@withContext PlexParsing.metadata(get(PlexUrls.children(session.baseUrl, seriesId), plexHeaders(session)))
                .filter { it.type == MediaType.SEASON }
                .sortedBy { it.seasonNumber ?: 0 }
        }
        JellyfinParsing.parseItems(
            get(JellyfinUrls.seasons(session.baseUrl, session.userId, seriesId), jellyfinHeaders(session.accessToken)),
        ).items.sortedBy { it.seasonNumber ?: 0 }
    }

    suspend fun episodes(seriesId: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireJellyfin()
        if (session.product == "plex") {
            return@withContext PlexParsing.metadata(get(PlexUrls.leaves(session.baseUrl, seriesId), plexHeaders(session)))
                .filter { it.type == MediaType.EPISODE }
        }
        JellyfinParsing.parseItems(
            get(JellyfinUrls.episodes(session.baseUrl, session.userId, seriesId), jellyfinHeaders(session.accessToken)),
        ).items
    }

    suspend fun shelf(
        kind: String,
        onPage: ((List<MediaItem>, Boolean) -> Unit)? = null,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") {
            val all = plexShelf(stored, kind)
            onPage?.invoke(all, true)
            return@withContext all
        }
        Log.i("NetSky", "browse shelf start kind=$kind")
        val items = jellyfinAllByType(stored, jellyfinHeaders(stored.accessToken), kind, onPage = onPage)
        Log.i("NetSky", "browse shelf done kind=$kind count=${items.size}")
        items
    }

    suspend fun libraryFingerprint(itemTypes: String): tv.netsky.core.catalog.CatalogRefresh.LibraryFingerprint =
        withContext(Dispatchers.IO) {
            val stored = requireJellyfin()
            val headers = jellyfinHeaders(stored.accessToken)
            val raw = get(JellyfinUrls.libraryFingerprint(stored.baseUrl, stored.userId, itemTypes), headers)
            JellyfinParsing.parseLibraryFingerprint(raw)
        }

    suspend fun favorites(): List<MediaItem> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext plexFavorites(stored)
        jellyfinAllFavorites(stored, jellyfinHeaders(stored.accessToken))
    }

    suspend fun segments(itemId: String?): List<tv.netsky.core.jellyfin.SegmentMark> = withContext(Dispatchers.IO) {
        if (itemId.isNullOrBlank()) return@withContext emptyList()
        val stored = session.vault.value.jellyfin ?: return@withContext emptyList()
        runCatching {
            JellyfinParsing.parseSegments(
                get(JellyfinUrls.segments(stored.baseUrl, itemId), jellyfinHeaders(stored.accessToken)),
            )
        }.getOrDefault(emptyList())
    }

    suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val session = requireJellyfin()
        if (session.product == "plex") return@withContext plexSearch(session, query)
        jellyfinAllSearch(session, jellyfinHeaders(session.accessToken), query)
    }

    suspend fun guide(): GuideSnapshot = withContext(Dispatchers.IO) {
        val stored = session.vault.value.tvheadend ?: throw FriendlyException("No TVHeadend yet.")
        val channels = TvHeadendParsing.applyBouquetNames(loadTvhChannels(stored.baseUrl), loadTvhTags(stored.baseUrl))
        val now = System.currentTimeMillis() / 1000
        val from = now - GUIDE_PAST_SEC
        val until = now + GUIDE_AHEAD_SEC
        val events = loadTvhEvents(stored.baseUrl, from, until)
        val xml = loadXmltv()
        val mergedChannels = GuideSources.mergeChannels(channels, xml?.channels.orEmpty())
        val xmlAirings = xml?.airings.orEmpty().asSequence()
            .filter { it.endEpochSec > from && it.startEpochSec < until }
            .map { it.brief() }
            .take(GUIDE_EVENT_CAP)
            .toList()
        val mergedEvents = GuideSources.mergeAirings(mergedChannels, events, xmlAirings)
        LiveGuide.assemble(
            serverName = stored.serverName,
            channels = mergedChannels,
            airings = mergedEvents,
            sort = settings.settings.value.live.sort,
            windowStartSec = now - GUIDE_PAST_SEC,
            windowEndSec = now + GUIDE_AHEAD_SEC,
            preview = false,
        )
    }

    suspend fun retro(onProgress: (String) -> Unit = {}): List<RetroChannel> = withContext(Dispatchers.IO) {
        val stored = requireJellyfin()
        if (stored.product == "plex") return@withContext plexRetro(stored, onProgress)
        val headers = jellyfinHeaders(stored.accessToken)
        val libraries = JellyfinParsing.parseLibraries(get(JellyfinUrls.views(stored.baseUrl, stored.userId), headers))
            .filter { it.kind.isVideo }
        val items = linkedMapOf<String, List<MediaItem>>()
        libraries.forEach { library ->
            val collected = when (library.kind) {
                CollectionKind.MOVIES -> allLibraryItems(stored, headers, library.id, "Movie")
                CollectionKind.SHOWS -> episodesForEveryShow(stored, headers, library.id, onProgress)
                else -> {
                    val movies = allLibraryItems(stored, headers, library.id, "Movie")
                    val shows = episodesForEveryShow(stored, headers, library.id, onProgress)
                    (movies + shows).distinctBy { it.id }
                }
            }
            items[library.id] = collected
        }
        val extras = surfShows(stored, headers)
        if (extras.isNotEmpty()) items["surf-shows"] = extras
        val clock = java.util.Calendar.getInstance()
        RetroPlanner.build(
            RetroInput(
                libraries = libraries,
                itemsByLibrary = items,
                options = settings.settings.value.retro.toOptions(),
                seasons = tv.netsky.core.catalog.HouseCalendar.surfStations(
                    clock.get(java.util.Calendar.MONTH) + 1,
                    clock.get(java.util.Calendar.DAY_OF_MONTH),
                ),
            ),
        )
    }

    private fun surfShows(stored: StoredJellyfin, headers: Map<String, String>): List<MediaItem> {
        val found = mutableListOf<MediaItem>()
        fun episodesOf(series: MediaItem): List<MediaItem> {
            val episodes = runCatching {
                JellyfinParsing.parseItems(
                    get(JellyfinUrls.episodes(stored.baseUrl, stored.userId, series.id), headers),
                ).items
            }.getOrDefault(emptyList())
            if (series.genres.isEmpty()) return episodes
            return episodes.map { episode ->
                val extra = series.genres.filter { genre -> episode.genres.none { it.equals(genre, ignoreCase = true) } }
                if (extra.isEmpty()) episode else episode.copy(genres = episode.genres + extra)
            }
        }
        val hits = runCatching {
            jellyfinAllSeriesSearch(stored, headers, "Friends", maxItems = 32)
        }.getOrDefault(emptyList())
        hits.filter { it.type == MediaType.SERIES }.forEach { series ->
            if (SurfShows.friends(series.title)) found += episodesOf(series)
        }
        val comedy = runCatching {
            jellyfinAllByGenre(stored, headers, "Comedy", "Series", maxItems = 32)
        }.getOrDefault(emptyList())
        comedy.filter { it.type == MediaType.SERIES }.take(8).forEach { series ->
            if (SurfShows.friends(series.title) || SurfShows.inbetweeners(series.title)) return@forEach
            found += episodesOf(series)
        }
        return found.distinctBy { it.id }
    }

    /**
     * Episodes grouped by show, then shared out so a show at the end of the alphabet is not dropped
     * to make room for the A's. One failed show is skipped. The rest of the library still airs.
     */
    private suspend fun episodesForEveryShow(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        libraryId: String,
        onProgress: (String) -> Unit,
    ): List<MediaItem> {
        val series = tv.netsky.core.catalog.SurfCatalogue.byLetter(
            allLibraryItems(stored, headers, libraryId, "Series")
                .filter { it.id.isNotBlank() }
                .distinctBy { it.id },
        )
        if (series.isEmpty()) return emptyList()
        withContext(Dispatchers.Main) { onProgress("Loading shows 0 of ${series.size}") }
        val perShow = MutableList<List<MediaItem>?>(series.size) { null }
        val gate = Semaphore(4)
        val done = java.util.concurrent.atomic.AtomicInteger()
        coroutineScope {
            series.mapIndexed { index, show ->
                async {
                    gate.withPermit {
                        val raw = runCatching {
                            jellyfinAllSeriesEpisodes(stored, headers, show.id)
                        }.getOrDefault(emptyList())
                        if (raw.isNotEmpty()) {
                            perShow[index] = raw.map { episode ->
                                val named = if (episode.seriesName.isNullOrBlank()) episode.copy(seriesName = show.title) else episode
                                val withSeries = if (named.seriesId.isNullOrBlank()) named.copy(seriesId = show.id) else named
                                val extra = show.genres.filter { genre -> withSeries.genres.none { it.equals(genre, ignoreCase = true) } }
                                val tagged = if (extra.isEmpty()) withSeries else withSeries.copy(genres = withSeries.genres + extra)
                                tagged.copy(overview = null, people = emptyList())
                            }
                        }
                        val count = done.incrementAndGet()
                        if (count == 1 || count == series.size || count % 8 == 0) {
                            withContext(Dispatchers.Main) { onProgress("Loading shows $count of ${series.size}") }
                        }
                    }
                }
            }.awaitAll()
        }
        return tv.netsky.core.catalog.SurfCatalogue.fairEpisodes(perShow.filterNotNull())
    }

    /** Walks a Jellyfin library until the server runs out, instead of the first page. */
    private fun allLibraryItems(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        libraryId: String,
        itemTypes: String,
        cap: Int = Int.MAX_VALUE,
    ): List<MediaItem> = jellyfinAllLibraryItems(stored, headers, libraryId, itemTypes, cap)

    private fun jellyfinFetchPage(
        headers: Map<String, String>,
        urlFor: (start: Int, limit: Int) -> String,
    ): (Int, Int) -> ParsedItems? = { start, limit ->
        runCatching {
            JellyfinParsing.parseItems(get(urlFor(start, limit), headers))
        }.getOrNull()
    }

    private fun jellyfinAllLibraryItems(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        libraryId: String,
        itemTypes: String,
        maxItems: Int = Int.MAX_VALUE,
    ): List<MediaItem> = JellyfinItemPages.collect(maxItems = maxItems) { start, limit ->
        jellyfinFetchPage(headers) { s, l ->
            JellyfinUrls.libraryItems(stored.baseUrl, stored.userId, libraryId, itemTypes, s, l)
        }(start, limit)
    }

    private fun jellyfinAllByType(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        itemTypes: String,
        maxItems: Int = Int.MAX_VALUE,
        onPage: ((List<MediaItem>, Boolean) -> Unit)? = null,
    ): List<MediaItem> = JellyfinItemPages.collect(maxItems = maxItems, onPage = onPage) { start, limit ->
        jellyfinFetchPage(headers) { s, l ->
            JellyfinUrls.byType(stored.baseUrl, stored.userId, itemTypes, l, s)
        }(start, limit)
    }

    private fun jellyfinAllByGenre(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        genre: String,
        itemTypes: String = "Movie,Series,Episode",
        maxItems: Int = Int.MAX_VALUE,
    ): List<MediaItem> = JellyfinItemPages.collect(maxItems = maxItems) { start, limit ->
        jellyfinFetchPage(headers) { s, l ->
            JellyfinUrls.byGenre(stored.baseUrl, stored.userId, genre, itemTypes, l, s)
        }(start, limit)
    }

    private fun jellyfinAllByPerson(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        personId: String,
        itemTypes: String,
        maxItems: Int = Int.MAX_VALUE,
    ): List<MediaItem> = JellyfinItemPages.collect(maxItems = maxItems) { start, limit ->
        jellyfinFetchPage(headers) { s, l ->
            JellyfinUrls.byPerson(stored.baseUrl, stored.userId, personId, itemTypes, l, s)
        }(start, limit)
    }

    private fun jellyfinAllSearch(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        query: String,
        maxItems: Int = Int.MAX_VALUE,
    ): List<MediaItem> {
        if (query.isBlank()) return emptyList()
        return JellyfinItemPages.collect(maxItems = maxItems) { start, limit ->
            jellyfinFetchPage(headers) { s, l ->
                JellyfinUrls.search(stored.baseUrl, stored.userId, query, l, s)
            }(start, limit)
        }
    }

    private fun jellyfinAllSeriesSearch(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        query: String,
        maxItems: Int = Int.MAX_VALUE,
    ): List<MediaItem> {
        if (query.isBlank()) return emptyList()
        return JellyfinItemPages.collect(maxItems = maxItems) { start, limit ->
            jellyfinFetchPage(headers) { s, l ->
                JellyfinUrls.seriesSearch(stored.baseUrl, stored.userId, query, l, s)
            }(start, limit)
        }
    }

    private fun jellyfinAllFavorites(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        maxItems: Int = Int.MAX_VALUE,
    ): List<MediaItem> = JellyfinItemPages.collect(maxItems = maxItems) { start, limit ->
        jellyfinFetchPage(headers) { s, l ->
            JellyfinUrls.favorites(stored.baseUrl, stored.userId, l, s)
        }(start, limit)
    }

    private fun jellyfinAllGenreNames(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        itemTypes: String,
    ): List<String> = JellyfinNamePages.collect { start, limit ->
        runCatching {
            JellyfinParsing.parseNameList(
                get(JellyfinUrls.genreList(stored.baseUrl, stored.userId, itemTypes, start, limit), headers),
            )
        }.getOrNull()
    }

    private fun jellyfinAllSeriesEpisodes(
        stored: StoredJellyfin,
        headers: Map<String, String>,
        seriesId: String,
    ): List<MediaItem> = JellyfinItemPages.collect { start, limit ->
        jellyfinFetchPage(headers) { s, l ->
            JellyfinUrls.seriesEpisodes(stored.baseUrl, stored.userId, seriesId, s, l)
        }(start, limit)
    }

    fun downloadRequest(item: MediaItem): Pair<String, Map<String, String>> {
        val stored = requireJellyfinBlocking()
        if (stored.product == "plex") {
            val part = item.mediaSourceId ?: throw FriendlyException("Plex did not give a file for this title.")
            return PlexUrls.stream(stored.baseUrl, part, stored.accessToken.orEmpty()) to plexHeaders(stored)
        }
        val url = JellyfinUrls.stream(
            StreamRequest(stored.baseUrl, item.id, item.mediaSourceId, startMs = 0, compatible = false),
        )
        return url to jellyfinHeaders(stored.accessToken)
    }

    fun jellyfinPlay(item: MediaItem, startMs: Long): PlaybackSpec {
        val stored = requireJellyfinBlocking()
        val direct = settings.settings.value.playback.preferDirectPlay
        val url = JellyfinUrls.stream(
            StreamRequest(
                baseUrl = stored.baseUrl,
                itemId = item.id,
                mediaSourceId = item.mediaSourceId,
                startMs = startMs,
                compatible = !direct,
            ),
        )
        return PlaybackSpec(
            title = item.title,
            subtitle = item.seriesName,
            url = url,
            headers = jellyfinHeaders(stored.accessToken),
            startMs = startMs,
            kind = PlayKind.ON_DEMAND,
        )
    }

    fun livePlay(
        channelId: String,
        name: String,
        programme: String?,
        startsAt: Long? = null,
        endsAt: Long? = null,
    ): PlaybackSpec {
        val stored = session.vault.value.tvheadend ?: throw FriendlyException("No TVHeadend yet.")
        val profile = settings.settings.value.live.streamProfile.trim()
            .takeUnless { it.isEmpty() || it.equals("pass", ignoreCase = true) }
        val url = TvHeadendUrls.stream(stored.baseUrl, channelId, profile)
        return PlaybackSpec(
            title = name,
            subtitle = programme,
            url = url,
            headers = emptyMap(),
            startMs = 0,
            kind = PlayKind.LIVE,
            channelId = channelId,
            liveStartSec = startsAt,
            liveEndSec = endsAt,
        )
    }

    fun personUrls(person: tv.netsky.core.model.Credit): List<String> {
        person.imageUrl?.takeIf { it.isNotBlank() }?.let { return listOf(it) }
        val base = session.vault.value.jellyfin?.baseUrl ?: return emptyList()
        if (person.id.isBlank() || CreditsMerge.isTmdbOnly(person.id)) return emptyList()
        return listOf(
            tv.netsky.core.jellyfin.JellyfinUrls.image(base, person.id, tv.netsky.core.jellyfin.ImageKind.PRIMARY, person.imageTag, 240),
        )
    }

    fun logoUrls(item: MediaItem): List<String> {
        val base = session.vault.value.jellyfin?.baseUrl ?: return emptyList()
        val tag = item.logoTag?.takeIf { it.isNotBlank() } ?: return emptyList()
        return listOf(tv.netsky.core.jellyfin.JellyfinUrls.image(base, item.id, tv.netsky.core.jellyfin.ImageKind.LOGO, tag, 800))
    }

    fun posterUrls(item: MediaItem): List<String> {
        val stored = session.vault.value.jellyfin ?: return emptyList()
        if (stored.product == "plex") return plexArt(stored, item.primaryTag)
        return Pictures.posters(stored.baseUrl, item)
    }

    fun showPosterUrls(item: MediaItem): List<String> {
        val stored = session.vault.value.jellyfin ?: return emptyList()
        if (stored.product == "plex") return plexArt(stored, item.seriesPrimaryTag ?: item.primaryTag)
        return Pictures.showPoster(stored.baseUrl, item)
    }

    fun showBackdropUrls(item: MediaItem): List<String> {
        val stored = session.vault.value.jellyfin ?: return emptyList()
        if (stored.product == "plex") return plexArt(stored, item.backdropTag ?: item.seriesPrimaryTag)
        return Pictures.showBackdrop(stored.baseUrl, item)
    }

    fun backdropUrls(item: MediaItem): List<String> {
        val stored = session.vault.value.jellyfin ?: return emptyList()
        if (stored.product == "plex") return plexArt(stored, item.backdropTag ?: item.primaryTag)
        return Pictures.backdrops(stored.baseUrl, item)
    }

    private fun plexArt(stored: StoredJellyfin, path: String?): List<String> =
        listOfNotNull(PlexUrls.image(stored.baseUrl, path, stored.accessToken.orEmpty()))

    private fun plexHeaders(stored: StoredJellyfin): Map<String, String> =
        PlexHeaders.api(session.deviceId(), stored.accessToken.orEmpty())

    private fun plexHome(stored: StoredJellyfin): OnDemandHome {
        val headers = plexHeaders(stored)
        val libraries = PlexParsing.sections(get(PlexUrls.sections(stored.baseUrl), headers))
        val deck = runCatching { PlexParsing.metadata(get(PlexUrls.onDeck(stored.baseUrl), headers)) }.getOrDefault(emptyList())
        val resume = deck.filter { (it.resumePositionMs ?: 0L) > 15_000 }
        val next = deck.filter { it.type == MediaType.EPISODE && (it.resumePositionMs ?: 0L) <= 15_000 }
        val latest = libraries.associate { library ->
            val type = if (library.kind == tv.netsky.core.model.CollectionKind.MOVIES) 1 else 2
            library.id to runCatching {
                PlexParsing.metadata(get(PlexUrls.page(stored.baseUrl, library.id, type, 0, 20), headers))
            }.getOrDefault(emptyList())
        }
        val rows = OnDemandCatalog.build(libraries, resume, next, latest, settings.settings.value.onDemand)
        return OnDemandHome(stored.serverName, libraries, rows, preview = false)
    }

    private fun plexShelf(stored: StoredJellyfin, kind: String): List<MediaItem> {
        val movies = kind.equals("Movie", ignoreCase = true)
        val type = if (movies) 1 else 2
        return plexLibraries(stored).flatMap { library ->
            val include = when (library.kind) {
                CollectionKind.MOVIES -> movies
                CollectionKind.SHOWS -> !movies
                CollectionKind.MIXED, CollectionKind.HOME -> true
                else -> false
            }
            if (!include) emptyList() else plexCollect(stored, library.id, type)
        }.distinctBy { it.id }
    }

    private fun plexFavorites(stored: StoredJellyfin): List<MediaItem> =
        plexLibraries(stored).flatMap { library ->
            val types = when (library.kind) {
                CollectionKind.MOVIES -> listOf(1)
                CollectionKind.SHOWS -> listOf(2)
                else -> listOf(1, 2)
            }
            types.flatMap { type ->
                plexCollect(stored, library.id, type, favorite = true)
            }
        }.distinctBy { it.id }

    private fun plexSearch(stored: StoredJellyfin, query: String): List<MediaItem> {
        if (query.isBlank()) return emptyList()
        return runCatching {
            PlexParsing.searchHits(get(PlexUrls.search(stored.baseUrl, query), plexHeaders(stored)))
        }.getOrDefault(emptyList())
    }

    private fun plexPlay(stored: StoredJellyfin, item: MediaItem, startMs: Long): PlaybackSpec {
        val fresh = runCatching {
            PlexParsing.metadata(get(PlexUrls.metadata(stored.baseUrl, item.id), plexHeaders(stored))).firstOrNull()
        }.getOrNull() ?: item
        val part = fresh.mediaSourceId ?: item.mediaSourceId
            ?: throw FriendlyException("Plex did not give a file for this title.")
        val upNext = if (fresh.type == MediaType.EPISODE) {
            val seriesId = fresh.seriesId
            if (seriesId.isNullOrBlank()) null else runCatching {
                val leaves = PlexParsing.metadata(get(PlexUrls.leaves(stored.baseUrl, seriesId), plexHeaders(stored)))
                    .filter { it.type == MediaType.EPISODE }
                val index = leaves.indexOfFirst { it.id == fresh.id }
                if (index < 0) leaves.firstOrNull() else leaves.getOrNull(index + 1)
            }.getOrNull()
        } else {
            null
        }
        val (headline, line) = playbackNames(fresh)
        return PlaybackSpec(
            title = headline,
            subtitle = line,
            url = PlexUrls.stream(stored.baseUrl, part, stored.accessToken.orEmpty()),
            headers = plexHeaders(stored),
            startMs = startMs,
            kind = PlayKind.ON_DEMAND,
            itemId = fresh.id,
            mediaSourceId = part,
            directPlay = true,
            runtimeMs = fresh.runtimeMs,
            upNext = upNext,
            playSessionId = "plex",
        )
    }

    private suspend fun plexRetro(stored: StoredJellyfin, onProgress: (String) -> Unit): List<RetroChannel> {
        val libraries = plexLibraries(stored).filter { it.kind.isVideo }
        val items = linkedMapOf<String, List<MediaItem>>()
        libraries.forEachIndexed { index, library ->
            withContext(Dispatchers.Main) { onProgress("Loading ${library.name} (${index + 1} of ${libraries.size})") }
            items[library.id] = when (library.kind) {
                CollectionKind.MOVIES -> plexCollect(stored, library.id, 1)
                CollectionKind.SHOWS -> plexCollect(stored, library.id, 4)
                else -> (plexCollect(stored, library.id, 1) + plexCollect(stored, library.id, 4)).distinctBy { it.id }
            }
        }
        return RetroPlanner.build(
            RetroInput(
                libraries = libraries,
                itemsByLibrary = items,
                options = settings.settings.value.retro.toOptions(),
            ),
        )
    }

    private fun plexLibraries(stored: StoredJellyfin): List<tv.netsky.core.model.Library> =
        PlexParsing.sections(get(PlexUrls.sections(stored.baseUrl), plexHeaders(stored)))

    private fun plexCollect(
        stored: StoredJellyfin,
        section: String,
        type: Int,
        maxItems: Int = Int.MAX_VALUE,
        favorite: Boolean = false,
    ): List<MediaItem> {
        val headers = plexHeaders(stored)
        return PlexPages.collect(maxItems = maxItems) { start, size ->
            val suffix = if (favorite) "&favorite=1" else ""
            val raw = runCatching {
                get(PlexUrls.page(stored.baseUrl, section, type, start, size) + suffix, headers)
            }.getOrNull() ?: return@collect null
            val items = PlexParsing.metadata(raw)
            PlexPages.Page(items, PlexParsing.total(raw), start)
        }
    }

    private fun requireJellyfin(): StoredJellyfin {
        val stored = session.vault.value.jellyfin ?: throw FriendlyException("No library server is connected.")
        if (stored.accessToken.isNullOrBlank()) throw FriendlyException("Sign in again. The key was not kept.")
        return stored
    }

    private fun requireJellyfinBlocking(): StoredJellyfin = requireJellyfin()

    private fun loadXmltv(): tv.netsky.core.guide.XmltvGuide? {
        val url = settings.settings.value.live.xmltvUrl.trim()
        if (url.isEmpty()) return null
        return try {
            Xmltv.parse(get(url))
        } catch (_: Exception) {
            null
        }
    }

    private fun discoverJellyfin(): List<DiscoveredServer> {
        val lock = wifi?.createMulticastLock("netsky")?.apply { setReferenceCounted(false); acquire() }
        val socket = DatagramSocket(null)
        return try {
            socket.reuseAddress = true
            socket.broadcast = true
            socket.bind(InetSocketAddress(0))
            val message = JellyfinDiscovery.MESSAGE.toByteArray()
            socket.send(DatagramPacket(message, message.size, InetAddress.getByName("255.255.255.255"), JellyfinDiscovery.PORT))
            val found = mutableListOf<DiscoveredServer>()
            val deadline = System.currentTimeMillis() + 1200
            val buffer = ByteArray(2048)
            while (System.currentTimeMillis() < deadline && found.size < 8) {
                socket.soTimeout = (deadline - System.currentTimeMillis()).toInt().coerceAtLeast(50)
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    JellyfinDiscovery.parse(text)?.let { found += it }
                } catch (_: SocketTimeoutException) {
                    break
                }
            }
            found.distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        } finally {
            socket.close()
            if (lock?.isHeld == true) lock.release()
        }
    }

    private fun localHosts(): List<String> {
        val hosts = linkedSetOf<String>()
        val interfaces = try {
            NetworkInterface.getNetworkInterfaces().toList()
        } catch (_: Exception) {
            emptyList()
        }
        interfaces.forEach { nif ->
            nif.interfaceAddresses.forEach { address ->
                val ip = address.address
                if (ip is Inet4Address && !ip.isLoopbackAddress) {
                    val host = ip.hostAddress ?: return@forEach
                    hosts += Ipv4Subnets.hosts(host, address.networkPrefixLength.toInt(), limit = 254)
                }
            }
        }
        return hosts.toList()
    }

    /** True when a saved library server answers. If there is no library, live TV is enough. */
    fun savedServersAnswer(): Boolean {
        val library = session.vault.value.jellyfin?.takeIf { !it.accessToken.isNullOrBlank() }
        if (library != null) {
            return if (library.product == "plex") {
                runCatching {
                    PlexParsing.machineId(get(PlexUrls.identity(library.baseUrl), plexHeaders(library), probe)) != null
                }.getOrDefault(false)
            } else {
                probeJellyfin(library.baseUrl, probe) != null
            }
        }
        val tv = session.vault.value.tvheadend ?: return false
        val code = runCatching { probeCode(TvHeadendUrls.serverInfo(tv.baseUrl), emptyMap(), probe) }.getOrNull()
        return code == 200 || code == 401 || code == 400
    }

    private fun probeJellyfin(base: String, client: OkHttpClient = probe): DiscoveredServer? {
        return try {
            val info = JellyfinParsing.parsePublicInfo(get(JellyfinUrls.publicInfo(base), client = client)) ?: return null
            DiscoveredServer(ServerKind.JELLYFIN, info.id.ifBlank { base }, info.name, base, info.version, true)
        } catch (_: Exception) {
            null
        }
    }

    private fun probeTvHeadend(base: String, client: OkHttpClient = probe): DiscoveredServer? {
        return try {
            val code = probeCode(TvHeadendUrls.serverInfo(base), emptyMap(), client)
            if (code == 401 || code == 400) {
                return DiscoveredServer(ServerKind.TVHEADEND, "tvh:$base", "TVHeadend", base, null, true)
            }
            if (code !in 200..299) return null
            val info = TvHeadendParsing.parseServerInfo(get(TvHeadendUrls.serverInfo(base), client = client), base) ?: return null
            TvHeadendParsing.discovered(info, base, false)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadTvhTags(base: String): Map<String, String> = runCatching {
        TvHeadendParsing.tagNames(pageEntries(base, "/api/channeltag/grid"))
    }.getOrDefault(emptyMap())

    private fun loadTvhChannels(base: String): List<LiveChannel> {
        val root = base.trimEnd('/')
        val failures = mutableListOf<String>()
        fun take(label: String, block: () -> String): String? = try {
            block()
        } catch (error: FriendlyException) {
            failures += "$label: ${error.message}"
            null
        }
        val grid = try {
            TvHeadendParsing.channelsFrom(pageEntries(base, "/api/channel/grid")).distinctBy { it.id }
        } catch (error: FriendlyException) {
            failures += "channel grid: ${error.message}"
            emptyList()
        }
        if (grid.isNotEmpty()) return grid
        val listed = take("channel list") { tvhRead(Request.Builder().url("$root/api/channel/list").get()) }
        TvHeadendParsing.parseChannels(listed.orEmpty()).takeIf { it.isNotEmpty() }?.let { return it }
        val playlist = take("playlist") { tvhRead(Request.Builder().url("$root/playlist/channels").get()) }
        TvHeadendParsing.parsePlaylist(playlist.orEmpty()).takeIf { it.isNotEmpty() }?.let { return it }
        val exported = take("xmltv") { tvhRead(Request.Builder().url("$root/xmltv").get()) }
        val fromXml = exported?.takeIf { it.trimStart().startsWith("<") }?.let { runCatching { Xmltv.parse(it) }.getOrNull() }?.channels.orEmpty()
        if (fromXml.isNotEmpty()) return fromXml
        val user = auth.tvhUser ?: "none"
        val length = auth.tvhPassword?.length ?: 0
        val why = failures.distinct().joinToString("; ").ifBlank { "The web user needs permission to view channels." }
        throw FriendlyException(
            "TVHeadend at $base did not return a channel list for user $user (password length $length). $why If that length is not the password you typed, sign in again.",
        )
    }

    private fun loadTvhEvents(base: String, from: Long, until: Long): List<Airing> {
        val filter = tv.netsky.core.net.FormEncoding.encode(
            """[{"field":"stop","type":"numeric","value":"$from","comparison":"gt"},{"field":"start","type":"numeric","value":"$until","comparison":"lt"}]""",
        )
        val filtered = runCatching {
            pageAirings(base, "/api/epg/events/grid", "filter=$filter")
        }.getOrDefault(emptyList())
        if (filtered.isNotEmpty()) return filtered
        return runCatching {
            pageAirings(base, "/api/epg/events/grid", maxPages = 4)
        }.getOrDefault(emptyList()).filter { it.endEpochSec > from && it.startEpochSec < until }
    }

    /** One page becomes listings, then the raw page is dropped. The whole database is never kept. */
    private fun pageAirings(
        base: String,
        path: String,
        extra: String = "",
        pageSize: Int = 100,
        maxPages: Int = 40,
    ): List<Airing> {
        val found = linkedMapOf<String, Airing>()
        var start = 0
        var guard = 0
        while (guard < maxPages && found.size < GUIDE_EVENT_CAP) {
            guard++
            val query = buildString {
                append("start=$start&limit=$pageSize")
                if (extra.isNotBlank()) append('&').append(extra)
            }
            val body = try {
                tvhGet(base, "$path?$query")
            } catch (error: FriendlyException) {
                if (found.isNotEmpty()) break
                throw error
            }
            val page = TvHeadendParsing.parseGrid(body)
            if (page.entries.isEmpty()) break
            val before = found.size
            for (airing in TvHeadendParsing.eventsFrom(page.entries)) {
                if (found.size >= GUIDE_EVENT_CAP) break
                found.putIfAbsent(airing.id, airing.brief())
            }
            if (found.size == before) break
            if (page.total in 1..found.size) break
            start += page.entries.size
            if (page.entries.size < pageSize && page.total <= found.size) break
        }
        return found.values.toList()
    }

    /**
     * The GET that used to return channels. TVHeadend's own default page is about 50 rows,
     * so this walks start/limit instead of posting a form the server answers with HTTP 400.
     */
    private fun pageEntries(
        base: String,
        path: String,
        extra: String = "",
        pageSize: Int = 50,
        maxPages: Int = 200,
    ): List<JsonElement> {
        return try {
            walkGrid(base, path, extra, pageSize, maxPages)
        } catch (error: FriendlyException) {
            if (pageSize == 50) throw error
            val pages = (maxPages.toLong() * pageSize / 50L).toInt().coerceIn(200, 2_000)
            walkGrid(base, path, extra, 50, pages)
        }
    }

    private fun walkGrid(
        base: String,
        path: String,
        extra: String,
        pageSize: Int,
        maxPages: Int,
    ): List<JsonElement> {
        val all = mutableListOf<JsonElement>()
        var start = 0
        var guard = 0
        while (guard < maxPages) {
            guard++
            val query = buildString {
                append("start=$start&limit=$pageSize")
                if (extra.isNotBlank()) append('&').append(extra)
            }
            val body = try {
                tvhGet(base, "$path?$query")
            } catch (error: FriendlyException) {
                if (all.isNotEmpty() || extra.isNotBlank()) {
                    if (all.isEmpty()) throw error
                    break
                }
                val bare = runCatching { tvhGet(base, path) }.getOrNull() ?: throw error
                return TvHeadendParsing.parseGrid(bare).entries
            }
            val page = TvHeadendParsing.parseGrid(body)
            if (page.entries.isEmpty()) break
            val fresh = page.entries.filter { it !in all }
            if (fresh.isEmpty()) break
            all += fresh
            if (page.total in 1..all.size) break
            start += page.entries.size
            if (page.entries.size < pageSize && page.total <= all.size) break
        }
        return all
    }

    private fun Airing.brief(): Airing {
        val shortSubtitle = subtitle?.take(120)
        val shortDescription = description?.take(240)
        return if (shortSubtitle == subtitle && shortDescription == description) this else copy(
            subtitle = shortSubtitle,
            description = shortDescription,
        )
    }

    private fun tvhGet(base: String, pathAndQuery: String): String {
        val root = base.trimEnd('/')
        return tvhRead(Request.Builder().url("$root$pathAndQuery").get())
    }

    private fun tvhRead(seed: Request.Builder): String {
        seed.header("Accept", "*/*")
        seed.header("User-Agent", NetSkyInfo.USER_AGENT)
        val request = seed.build()
        val first = tvhCall(request)
        if (tvhUsable(first)) return first.body
        val user = auth.tvhUser
        // A 400 is the server rejecting the request. Sending Basic on top of that is the
        // digest-only failure, so only a 401 with no header yet may try Basic.
        if (!user.isNullOrBlank() && first.code == 401 && request.header("Authorization") == null) {
            val basic = request.newBuilder()
                .header("Authorization", BasicAuth.header(user, auth.tvhPassword.orEmpty()))
                .build()
            val second = tvhCall(basic)
            if (tvhUsable(second)) return second.body
            throw FriendlyException("HTTP ${second.code} ${second.path} after HTTP ${first.code}")
        }
        throw FriendlyException("HTTP ${first.code} ${first.path}")
    }

    private fun tvhCall(request: Request): TvhBody {
        http.newCall(request).execute().use { response ->
            return TvhBody(response.code, response.body.string(), response.request.url.encodedPath)
        }
    }

    private fun tvhUsable(answer: TvhBody): Boolean {
        if (answer.code !in 200..299) return false
        val trimmed = answer.body.trimStart()
        return trimmed.startsWith("{") || trimmed.startsWith("[") || trimmed.startsWith("<") ||
            trimmed.startsWith("#EXTM3U", ignoreCase = true) || trimmed.startsWith("#EXTINF", ignoreCase = true)
    }

    private data class TvhBody(val code: Int, val body: String, val path: String)

    private fun tryGet(url: String): String? = try {
        get(url)
    } catch (error: FriendlyException) {
        val message = error.message.orEmpty()
        if (message.contains("400") || message.contains("404") || message.contains("403")) null else throw error
    }

    private fun jellyfinHeaders(token: String?): Map<String, String> {
        val headers = mutableMapOf("Authorization" to JellyfinAuthHeader.build(session.deviceId(), token = token))
        val stored = session.vault.value.jellyfin
        if (stored?.product == "emby" && !token.isNullOrBlank()) headers["X-Emby-Token"] = token
        return headers
    }

    private fun tvhHeaders(username: String?, password: String?): Map<String, String> {
        if (username.isNullOrBlank()) return emptyMap()
        return mapOf("Authorization" to BasicAuth.header(username, password.orEmpty()))
    }

    private fun get(url: String, headers: Map<String, String> = emptyMap(), client: OkHttpClient = http): String =
        execute(Request.Builder().url(url).get(), headers, client)

    private fun post(url: String, json: String, headers: Map<String, String>): String =
        execute(
            Request.Builder().url(url).post(json.toRequestBody("application/json".toMediaType())),
            headers,
            http,
        )

    private fun postForm(url: String, body: String, headers: Map<String, String>): String =
        execute(
            Request.Builder().url(url).post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType())),
            headers,
            http,
        )

    private fun putEmpty(url: String, headers: Map<String, String>): String =
        execute(Request.Builder().url(url).put(ByteArray(0).toRequestBody(null)), headers, http)

    private fun delete(url: String, headers: Map<String, String>): String =
        execute(Request.Builder().url(url).delete(), headers, http)

    private fun execute(seed: Request.Builder, headers: Map<String, String>, client: OkHttpClient): String {
        headers.forEach { (name, value) -> seed.header(name, value) }
        seed.header("Accept", "application/json")
        seed.header("User-Agent", NetSkyInfo.USER_AGENT)
        try {
            client.newCall(seed.build()).execute().use { response ->
                val body = response.body.string()
                Log.i("NetSky", LogRedactor.redact("${response.request.method} ${response.request.url} -> ${response.code}"))
                if (!response.isSuccessful) throw FriendlyException(httpMessage(response.code, response.request.url.encodedPath))
                return body
            }
        } catch (error: FriendlyException) {
            throw error
        } catch (_: SocketTimeoutException) {
            throw FriendlyException("The server took too long to answer.")
        } catch (_: Exception) {
            throw FriendlyException("Could not reach the server.")
        }
    }

    private fun probeCode(url: String, headers: Map<String, String>, client: OkHttpClient = probe): Int {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> builder.header(name, value) }
        client.newCall(builder.build()).execute().use { return it.code }
    }

    private fun tvhWhy(error: Exception, base: String): String {
        val detail = error.message?.replace('\n', ' ')?.trim().orEmpty()
        return when {
            error is java.net.SocketTimeoutException || detail.contains("timeout", ignoreCase = true) ->
                "TVHeadend at $base did not answer in time. Check the address and that port 9981 is open."
            detail.contains("Failed to connect", ignoreCase = true) ||
                detail.contains("Connection refused", ignoreCase = true) ||
                detail.contains("ECONNREFUSED", ignoreCase = true) ->
                "Nothing is accepting connections at $base. Is TVHeadend running, and is port 9981 open on the LAN?"
            detail.contains("cleartext", ignoreCase = true) ->
                "The device blocked plain http to $base."
            detail.contains("Unable to resolve", ignoreCase = true) || detail.contains("UnknownHost", ignoreCase = true) ->
                "That TVHeadend address could not be found: $base."
            else -> "TVHeadend at $base did not connect. ${detail.take(160).ifBlank { "The device gave no further detail." }}"
        }
    }

    private fun httpMessage(code: Int, path: String = ""): String {
        val where = path.takeIf { it.isNotBlank() }?.let { " for $it" }.orEmpty()
        return when (code) {
            400 -> "The server answered HTTP 400$where. It rejected the request. On TVHeadend that is usually a guide call or a stream profile the server does not have."
            401 -> "The username or password was not accepted$where."
            403 -> "This account is not allowed to see that$where."
            else -> "The server answered HTTP $code$where."
        }
    }
}

fun hostOf(url: String): String? = runCatching { URI(url).host }.getOrNull()

fun portOf(url: String, fallback: Int): Int {
    val uri = runCatching { URI(url) }.getOrNull() ?: return fallback
    if (uri.port in 1..65535) return uri.port
    return if (uri.scheme.equals("https", ignoreCase = true)) 443 else fallback
}

private fun jsonString(value: String): String = buildString {
    append('"')
    value.forEach { character ->
        when (character) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            else -> append(character)
        }
    }
    append('"')
}

fun explain(error: Throwable): String = when (error) {
    is FriendlyException -> error.message ?: "Something went sideways."
    else -> "Something went sideways."
}

fun previewHome(settings: NetSkySettings): OnDemandHome {
    val base = ShowcaseCatalog.home(settings.onDemand)
    val clock = java.util.Calendar.getInstance()
    val month = clock.get(java.util.Calendar.MONTH) + 1
    val day = clock.get(java.util.Calendar.DAY_OF_MONTH)
    if (!HouseCalendar.showChristmas(month, day)) return base
    val year = clock.get(java.util.Calendar.YEAR)
    val pool = base.rows.flatMap { it.items } + ShowcaseCatalog.christmasPool()
    val lead = Christmas.rows(pool.distinctBy { it.id }, year)
    return base.copy(rows = OnDemandCatalog.arrange(lead + base.rows, settings.onDemand.homeOrder))
}

fun previewGuide(settings: NetSkySettings): GuideSnapshot = ShowcaseCatalog.guide(System.currentTimeMillis() / 1000, settings)

fun previewRetro(settings: NetSkySettings): List<RetroChannel> {
    val clock = java.util.Calendar.getInstance()
    return ShowcaseCatalog.retro(
        settings.retro,
        clock.get(java.util.Calendar.MONTH) + 1,
        clock.get(java.util.Calendar.DAY_OF_MONTH),
    )
}
