package tv.netsky.core.model

import kotlinx.serialization.Serializable

enum class ServerKind { JELLYFIN, EMBY, PLEX, TVHEADEND }

enum class MediaType { MOVIE, SERIES, EPISODE, SEASON, COLLECTION, LIBRARY, OTHER }

@Serializable
enum class CollectionKind { MOVIES, SHOWS, MUSIC, BOOKS, HOME, MIXED }

val CollectionKind.isVideo: Boolean
    get() = this == CollectionKind.MOVIES || this == CollectionKind.SHOWS || this == CollectionKind.MIXED

enum class ChannelSort { NUMBER, NAME }

enum class PosterStyle { POSTER, THUMB }

/** Cinema is black and white. Harbour is deep blue. Ember is a warm dark room. */
@Serializable
enum class ThemeStyle { CINEMA, HARBOUR, EMBER }

@Serializable
enum class RetroChannelKind { LIBRARY, GENRE, DECADE, SERIES, SHORTS, EPICS, SURPRISE }

@Serializable
enum class TeletextColor { YELLOW, CYAN, GREEN, MAGENTA, WHITE, RED, BLUE }

enum class PlayKind { ON_DEMAND, LIVE, RETRO }

@Serializable
data class MediaItem(
    val id: String,
    val title: String,
    val type: MediaType,
    val overview: String? = null,
    val year: Int? = null,
    val runtimeMs: Long? = null,
    val communityRating: Float? = null,
    val officialRating: String? = null,
    val genres: List<String> = emptyList(),
    val primaryTag: String? = null,
    val backdropTag: String? = null,
    val thumbTag: String? = null,
    val logoTag: String? = null,
    val seriesName: String? = null,
    val seriesId: String? = null,
    /** Jellyfin SeriesPrimaryImageTag, so the show poster is not the episode still. */
    val seriesPrimaryTag: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val parentId: String? = null,
    val childCount: Int? = null,
    val resumePositionMs: Long? = null,
    val playedPercentage: Float? = null,
    val mediaSourceId: String? = null,
    val artworkSeed: Int = 0,
    val played: Boolean = false,
    val favorite: Boolean = false,
    /** Year of Jellyfin's LastPlayedDate, when the server sent one. */
    val lastPlayedYear: Int? = null,
    /** PremiereDate, yyyy-MM-dd, when the server sent one. */
    val premiere: String? = null,
    /** Jellyfin Status on a series — Continuing, Ended, and so on. */
    val seriesStatus: String? = null,
    val people: List<Credit> = emptyList(),
    val tmdbId: String? = null,
    val imdbId: String? = null,
    /** Short picture facts for the detail page. Empty on shelf rows. */
    val resolution: String? = null,
    val videoCodec: String? = null,
    val audioLabel: String? = null,
    val subtitleLabel: String? = null,
    val subtitleExtra: Int = 0,
    /** TMDB id from Jellyfin ProviderIds when the server sends it. */
    val tmdbId: Int? = null,
)

@Serializable
data class Credit(
    val id: String = "",
    val name: String,
    val role: String? = null,
    val imageTag: String? = null,
    /** TMDB person id when the row came from metadata outside Jellyfin. */
    val tmdbPersonId: String? = null,
    /** Full image URL (for example TMDB w185 profile art). */
    val imageUrl: String? = null,
)

@Serializable
data class PersonProfile(
    val id: String,
    val name: String,
    val overview: String? = null,
    val birthDate: String? = null,
    val birthPlace: String? = null,
    val deathDate: String? = null,
    val imageTag: String? = null,
    val tmdbPersonId: String? = null,
    val imageUrl: String? = null,
)

/** Title from TMDB filmography that is not matched to a library item. */
@Serializable
data class KnownForTitle(
    val tmdbId: String,
    val title: String,
    val year: Int? = null,
    val mediaKind: String,
)

@Serializable
data class Library(
    val id: String,
    val name: String,
    val kind: CollectionKind,
)

@Serializable
data class HomeRow(
    val id: String,
    val title: String,
    val items: List<MediaItem>,
    val libraryId: String? = null,
)

@Serializable
data class OnDemandHome(
    val serverName: String,
    val libraries: List<Library>,
    val rows: List<HomeRow>,
    val preview: Boolean,
    val movieGenres: List<String> = emptyList(),
    val showGenres: List<String> = emptyList(),
)

data class LibraryPage(
    val items: List<MediaItem>,
    val total: Int,
    val start: Int,
)

/** Seasons and episodes kept on the device, so a series opens on the right episode. */
@Serializable
data class SeriesBundle(
    val seriesId: String,
    val series: MediaItem? = null,
    val seasons: List<MediaItem> = emptyList(),
    val episodes: List<MediaItem> = emptyList(),
)

@Serializable
data class LiveChannel(
    val id: String,
    val numberLabel: String,
    val sortNumber: Double,
    val name: String,
    val logoPath: String? = null,
    /** Bouquet names from TVHeadend channel tags. */
    val bouquets: List<String> = emptyList(),
)

@Serializable
data class Airing(
    val id: String,
    val channelId: String,
    val title: String,
    val subtitle: String? = null,
    val description: String? = null,
    val startEpochSec: Long,
    val endEpochSec: Long,
    val genre: String? = null,
    val channelName: String? = null,
    /** Relative or absolute picture from TVHeadend or a free guide file. Never a bundled poster. */
    val imagePath: String? = null,
) {
    val durationSec: Long get() = (endEpochSec - startEpochSec).coerceAtLeast(0)

    fun progress(nowEpochSec: Long): Float {
        val span = durationSec.coerceAtLeast(1)
        return ((nowEpochSec - startEpochSec).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }
}

data class NowAndNext(
    val now: Airing?,
    val next: Airing?,
)

@Serializable
data class GuideChannel(
    val channel: LiveChannel,
    val airings: List<Airing>,
) {
    fun nowAndNext(nowEpochSec: Long): NowAndNext = LiveGuideMath.nowNext(airings, nowEpochSec)
}

@Serializable
data class GuideSnapshot(
    val serverName: String,
    val channels: List<GuideChannel>,
    val windowStartEpochSec: Long,
    val windowEndEpochSec: Long,
    val preview: Boolean,
)

@Serializable
data class RetroChannel(
    val number: Int,
    val page: Int,
    val name: String,
    val tagline: String,
    val kind: RetroChannelKind,
    val color: TeletextColor,
    val items: List<MediaItem>,
)

data class BroadcastSlot(
    val item: MediaItem,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val offsetMs: Long,
)

data class DiscoveredServer(
    val kind: ServerKind,
    val id: String,
    val name: String,
    val baseUrl: String,
    val version: String? = null,
    val needsPassword: Boolean = false,
)

/**
 * What is safe to keep after the user decides whether NetSky should remember sign-in.
 * Tokens and passwords are never included in [toString].
 */
@Serializable
data class StoredJellyfin(
    val baseUrl: String,
    val serverName: String,
    val serverId: String,
    val userId: String,
    val username: String,
    val accessToken: String? = null,
    val remember: Boolean = true,
    /** jellyfin, emby, or plex. Older saved servers are Jellyfin. */
    val product: String = "jellyfin",
) {
    override fun toString(): String {
        val tokenState = if (accessToken.isNullOrBlank()) "absent" else "stored"
        return "StoredJellyfin(server=$serverName, user=$username, url=$baseUrl, remember=$remember, token=$tokenState)"
    }
}

@Serializable
data class StoredTvHeadend(
    val baseUrl: String,
    val serverName: String,
    val username: String? = null,
    val password: String? = null,
    val remember: Boolean = true,
) {
    override fun toString(): String {
        val secret = if (password.isNullOrBlank()) "absent" else "stored"
        return "StoredTvHeadend(server=$serverName, user=$username, url=$baseUrl, remember=$remember, password=$secret)"
    }
}

@Serializable
data class ServerVault(
    val jellyfin: StoredJellyfin? = null,
    val tvheadend: StoredTvHeadend? = null,
    val preview: Boolean = false,
    val offline: Boolean = false,
    val deviceId: String = "",
    val dismissedServerIds: List<String> = emptyList(),
) {
    fun withoutForgottenSecrets(): ServerVault = copy(
        jellyfin = jellyfin?.let { if (it.remember) it else it.copy(accessToken = null) },
        tvheadend = tvheadend?.let { if (it.remember) it else it.copy(password = null) },
    )

    override fun toString(): String =
        "ServerVault(preview=$preview, offline=$offline, jellyfin=$jellyfin, tvheadend=$tvheadend)"
}

@Serializable
data class OnDemandSettings(
    val showRatings: Boolean = true,
    val showOverviews: Boolean = true,
    val continueWatching: Boolean = true,
    val nextUp: Boolean = true,
    val posterStyle: PosterStyle = PosterStyle.POSTER,
    val hiddenLibraryIds: List<String> = emptyList(),
    val resumeThresholdMs: Long = 15_000,
    /** Home row ids, top to bottom. Empty keeps Continue Watching, Next Up, then the libraries. */
    val homeOrder: List<String> = emptyList(),
)

@Serializable
data class LiveSettings(
    val windowHours: Int = 4,
    val showLogos: Boolean = true,
    val showChannelNumbers: Boolean = true,
    val sort: ChannelSort = ChannelSort.NUMBER,
    /** Empty uses TVHeadend's own default profile. "pass" is rejected with HTTP 400 when that profile does not exist. */
    val streamProfile: String = "",
    /**
     * Folder of a free logo pack (for example a picon dump you host on the LAN).
     * Empty means channel icons come only from TVHeadend or the free guide file.
     */
    val freeLogoBaseUrl: String = "",
    /** Optional XMLTV file or URL. Used when TVHeadend has no icon or no programmes. */
    val xmltvUrl: String = "",
)

@Serializable
data class RetroSettings(
    val scanlines: Boolean = true,
    val chromatic: Boolean = true,
    val crtIntensity: Float = 0.45f,
    val osdSeconds: Int = 4,
    val autoZap: Boolean = false,
    val autoZapSeconds: Int = 90,
    val groupByLibrary: Boolean = true,
    val groupByGenre: Boolean = true,
    val groupByDecade: Boolean = true,
    val seriesMarathons: Boolean = false,
    val includeShorts: Boolean = true,
    val includeEpics: Boolean = true,
    val includeSurprise: Boolean = true,
    val maxItemsPerChannel: Int = 40,
    val maxGenreChannels: Int = 8,
    val minEpisodesForMarathon: Int = 2,
    /** When this is set, Surf blocks start from this moment instead of the clock. */
    val surfEpochMs: Long = 0,
)

@Serializable
data class PlaybackSettings(
    val preferDirectPlay: Boolean = true,
    val rememberPosition: Boolean = true,
    val subtitleScale: Float = 1.15f,
    /** Megabits per second asked of Jellyfin when it has to transcode. High keeps the picture sharp. */
    val maxBitrateMbps: Int = 120,
    /** Empty keeps downloads in the app's private folder. */
    val downloadDirectory: String = "",
)

@Serializable
data class DiscoverySettings(
    val scanOnLaunch: Boolean = true,
    val probeTvHeadend: Boolean = true,
    val probeJellyfinHttp: Boolean = true,
    val tvheadendPort: Int = 9981,
    val jellyfinPort: Int = 8096,
)

@Serializable
data class WhatsNewSettings(
    /** Overrides BuildConfig.TMDB_API_KEY when non-empty. */
    val tmdbApiKeyOverride: String = "",
    val jellyseerrUrl: String = "",
    val jellyseerrApiKey: String = "",
)

@Serializable
data class NetSkySettings(
    val onDemand: OnDemandSettings = OnDemandSettings(),
    val live: LiveSettings = LiveSettings(),
    val retro: RetroSettings = RetroSettings(),
    val playback: PlaybackSettings = PlaybackSettings(),
    val discovery: DiscoverySettings = DiscoverySettings(),
    val whatsNew: WhatsNewSettings = WhatsNewSettings(),
    val allowInsecureHttp: Boolean = true,
    val hour12: Boolean = false,
    val theme: ThemeStyle = ThemeStyle.CINEMA,
)

data class RetroOptions(
    val groupByLibrary: Boolean = true,
    val groupByGenre: Boolean = true,
    val groupByDecade: Boolean = true,
    val seriesMarathons: Boolean = false,
    val includeShorts: Boolean = true,
    val includeEpics: Boolean = true,
    val includeSurprise: Boolean = true,
    val maxItemsPerChannel: Int = 40,
    val maxGenreChannels: Int = 8,
    val minEpisodesForMarathon: Int = 2,
)

fun RetroSettings.toOptions(): RetroOptions = RetroOptions(
    groupByLibrary = groupByLibrary,
    groupByGenre = groupByGenre,
    groupByDecade = groupByDecade,
    seriesMarathons = seriesMarathons,
    includeShorts = includeShorts,
    includeEpics = includeEpics,
    includeSurprise = includeSurprise,
    maxItemsPerChannel = maxItemsPerChannel.coerceIn(1, 8_000),
    maxGenreChannels = maxGenreChannels.coerceIn(0, 24),
    minEpisodesForMarathon = minEpisodesForMarathon.coerceIn(1, 20),
)

fun DiscoverySettings.safeTvhPort(): Int = tvheadendPort.takeIf { it in 1..65535 } ?: 9981

fun DiscoverySettings.safeJellyfinPort(): Int = jellyfinPort.takeIf { it in 1..65535 } ?: 8096

fun LiveSettings.safeWindowHours(): Int = windowHours.coerceIn(1, 48)

fun RetroSettings.safeOsdSeconds(): Int = osdSeconds.coerceIn(1, 30)

fun RetroSettings.safeAutoZapSeconds(): Int = autoZapSeconds.coerceIn(15, 600)

fun RetroSettings.safeCrt(): Float = crtIntensity.coerceIn(0f, 1f)

/** Pure helpers that do not need the guide assembler, kept beside the models they serve. */
object LiveGuideMath {
    fun nowNext(airings: List<Airing>, nowEpochSec: Long): NowAndNext {
        val sorted = airings.sortedBy { it.startEpochSec }
        val current = sorted.firstOrNull { nowEpochSec >= it.startEpochSec && nowEpochSec < it.endEpochSec }
        val upcoming = if (current != null) {
            sorted.firstOrNull { it.startEpochSec >= current.endEpochSec }
        } else {
            sorted.firstOrNull { it.startEpochSec > nowEpochSec }
        }
        return NowAndNext(current, upcoming)
    }
}
