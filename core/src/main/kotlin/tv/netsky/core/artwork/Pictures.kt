package tv.netsky.core.artwork

import tv.netsky.core.jellyfin.ImageKind
import tv.netsky.core.jellyfin.JellyfinUrls
import tv.netsky.core.model.Airing
import tv.netsky.core.model.LiveChannel
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.net.FormEncoding
import tv.netsky.core.net.ServerAddress
import tv.netsky.core.tvheadend.TvHeadendUrls
import java.util.Locale

/**
 * Every picture NetSky shows comes from a server the user connected, or from a free pack they configured.
 * Posters, backdrops, thumbs and clearlogos are Jellyfin image URLs.
 * Channel logos prefer TVHeadend, then a free guide icon, then a free logo directory.
 * Nothing in this object draws or downloads a substitute poster.
 */
object Pictures {
    fun posters(baseUrl: String, item: MediaItem, maxWidth: Int = 440): List<String> {
        if (!usableServer(baseUrl) || item.id.isBlank()) return emptyList()
        val urls = mutableListOf<String>()
        when (item.type) {
            MediaType.EPISODE -> {
                urls += still(baseUrl, item.id, ImageKind.THUMB, item.thumbTag, maxWidth)
                urls += still(baseUrl, item.id, ImageKind.PRIMARY, item.primaryTag, maxWidth)
                item.seriesId?.takeIf { it.isNotBlank() }?.let { seriesId ->
                    urls += still(baseUrl, seriesId, ImageKind.PRIMARY, null, maxWidth)
                }
            }
            else -> {
                urls += still(baseUrl, item.id, ImageKind.PRIMARY, item.primaryTag, maxWidth)
                if (!item.thumbTag.isNullOrBlank()) {
                    urls += still(baseUrl, item.id, ImageKind.THUMB, item.thumbTag, maxWidth)
                }
            }
        }
        return urls.distinct()
    }

    /**
     * The show's poster, never the episode still.
     * Used for Next Up and Continue Watching. If the series art is missing, the card falls back to a type plate.
     */
    fun showPoster(baseUrl: String, item: MediaItem, maxWidth: Int = 440): List<String> {
        if (!usableServer(baseUrl) || item.id.isBlank()) return emptyList()
        val seriesId = item.seriesId?.takeIf { it.isNotBlank() } ?: return posters(baseUrl, item, maxWidth)
        return listOf(
            still(baseUrl, seriesId, ImageKind.PRIMARY, item.seriesPrimaryTag, maxWidth),
            still(baseUrl, seriesId, ImageKind.THUMB, null, maxWidth),
            still(baseUrl, seriesId, ImageKind.BACKDROP, null, maxWidth),
        ).distinct()
    }

    /** Series backdrop first for an episode, so a resume card is not a frame from the episode. */
    fun showBackdrop(baseUrl: String, item: MediaItem, maxWidth: Int = 1920): List<String> {
        if (!usableServer(baseUrl) || item.id.isBlank()) return emptyList()
        val seriesId = item.seriesId?.takeIf { it.isNotBlank() }
        if (seriesId == null) return backdrops(baseUrl, item, maxWidth)
        return listOf(
            still(baseUrl, seriesId, ImageKind.BACKDROP, null, maxWidth),
            still(baseUrl, seriesId, ImageKind.PRIMARY, item.seriesPrimaryTag, maxWidth),
        ).distinct()
    }

    fun backdrops(baseUrl: String, item: MediaItem, maxWidth: Int = 1920): List<String> {
        if (!usableServer(baseUrl) || item.id.isBlank()) return emptyList()
        val urls = mutableListOf<String>()
        urls += still(baseUrl, item.id, ImageKind.BACKDROP, item.backdropTag, maxWidth)
        val parent = item.seriesId?.takeIf { it.isNotBlank() } ?: item.parentId?.takeIf { it.isNotBlank() }
        if (parent != null && parent != item.id) {
            urls += still(baseUrl, parent, ImageKind.BACKDROP, null, maxWidth)
        }
        return urls.distinct()
    }

    fun clearLogos(baseUrl: String, item: MediaItem, maxWidth: Int = 700): List<String> {
        if (!usableServer(baseUrl) || item.id.isBlank()) return emptyList()
        val urls = mutableListOf(still(baseUrl, item.id, ImageKind.LOGO, item.logoTag, maxWidth))
        item.seriesId?.takeIf { it.isNotBlank() && it != item.id }?.let { seriesId ->
            urls += still(baseUrl, seriesId, ImageKind.LOGO, null, maxWidth)
        }
        return urls.distinct()
    }

    /**
     * Channel logo candidates, in the order they should be tried.
     * TVHeadend first. A free logo directory is only used when [freeLogoBase] is set.
     */
    fun channelIcons(serverBase: String, channel: LiveChannel, freeLogoBase: String?): List<String> {
        val urls = mutableListOf<String>()
        TvHeadendUrls.icon(serverBase, channel.logoPath)?.let { urls += it }
        val pack = normalizePack(freeLogoBase) ?: return urls
        val utf8 = LogoNames.utf8Snp(channel.name)
        val snp = LogoNames.snp(channel.name)
        if (utf8.isNotEmpty()) urls += "$pack/${fileName(utf8)}.png"
        if (snp.isNotEmpty() && snp != utf8) urls += "$pack/${fileName(snp)}.png"
        return urls.distinct()
    }

    fun programmeStill(serverBase: String, airing: Airing): String? {
        return TvHeadendUrls.icon(serverBase, airing.imagePath)
    }

    private fun still(baseUrl: String, itemId: String, kind: ImageKind, tag: String?, maxWidth: Int): String {
        return JellyfinUrls.image(baseUrl, itemId, kind, tag, maxWidth)
    }

    private fun usableServer(baseUrl: String): Boolean = baseUrl.isNotBlank() && !baseUrl.contains(" ")

    private fun fileName(name: String): String = FormEncoding.encode(name).replace("+", "%20")

    private fun normalizePack(freeLogoBase: String?): String? {
        val raw = freeLogoBase?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return ServerAddress.normalizeBaseUrl(raw)
    }
}

object LogoNames {
    private const val FORBIDDEN = "<>:\"/\\|?*"

    /** Picons UTF-8 service-name: lower case, system characters removed, trailing dot removed. */
    fun utf8Snp(name: String): String {
        val stripped = buildString(name.length) {
            name.lowercase(Locale.ROOT).forEach { character ->
                if (character !in FORBIDDEN) append(character)
            }
        }.trim().trimEnd('.').trim()
        return stripped
    }

    /** Classic service-name picon: lower case letters and digits only. */
    fun snp(name: String): String {
        return name.lowercase(Locale.ROOT).filter { it in 'a'..'z' || it in '0'..'9' }
    }
}
