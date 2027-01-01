package tv.netsky.core.whatsnew

import kotlinx.serialization.Serializable

enum class PreviewKind { MOVIE, TV }

@Serializable
data class PreviewItem(
    val kind: PreviewKind,
    val tmdbId: Int? = null,
    val tvmazeId: Int? = null,
    val title: String,
    val year: Int? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val releaseLabel: String? = null,
    val rating: Float? = null,
    val runtimeMinutes: Int? = null,
    val seasonCount: Int? = null,
    val genres: List<String> = emptyList(),
    val inLibrary: Boolean = false,
    val libraryItemId: String? = null,
) {
    val stableId: String
        get() = when {
            tmdbId != null -> "${kind.name.lowercase()}:tmdb:$tmdbId"
            tvmazeId != null -> "${kind.name.lowercase()}:tvmaze:$tvmazeId"
            else -> "${kind.name.lowercase()}:${title.hashCode()}"
        }
}

data class PreviewRow(
    val id: String,
    val title: String,
    val items: List<PreviewItem>,
    val tmdbPowered: Boolean = true,
)

data class PreviewCastMember(
    val name: String,
    val role: String?,
    val profilePath: String?,
)

data class PreviewDetail(
    val item: PreviewItem,
    val overview: String?,
    val genres: List<String>,
    val rating: Float?,
    val runtimeMinutes: Int?,
    val seasonCount: Int?,
    val releaseLabel: String?,
    val cast: List<PreviewCastMember>,
    val youtubeTrailerKey: String?,
    val inLibrary: Boolean,
    val libraryItemId: String?,
)

data class WhatsNewSnapshot(
    val rows: List<PreviewRow>,
    val tmdbAvailable: Boolean,
    val note: String? = null,
    val fetchedAtMs: Long,
)

@Serializable
data class WishlistEntry(
    val kind: PreviewKind,
    val tmdbId: Int,
    val title: String,
    val posterPath: String? = null,
    val year: Int? = null,
)