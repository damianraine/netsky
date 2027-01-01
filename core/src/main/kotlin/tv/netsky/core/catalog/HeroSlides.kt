package tv.netsky.core.catalog

import tv.netsky.core.model.MediaItem

enum class HeroSlideKind {
    CONTINUE,
    BECAUSE_YOU_WATCHED,
    NEWLY_ADDED,
}

data class HeroSlide(
    val item: MediaItem,
    val kind: HeroSlideKind,
    /** When [kind] is [HeroSlideKind.BECAUSE_YOU_WATCHED], the recently watched seed title. */
    val becauseOfTitle: String? = null,
)

/** Builds an interleaved, de-duplicated hero deck for the home banner. */
object HeroSlides {
    private const val MIN_SLIDES = 8
    private const val MAX_SLIDES = 12

    fun build(
        continueWatching: List<MediaItem>,
        becauseYouWatched: List<Pair<MediaItem, MediaItem>>,
        newlyAdded: List<MediaItem>,
        minSlides: Int = MIN_SLIDES,
        maxSlides: Int = MAX_SLIDES,
    ): List<HeroSlide> {
        val target = maxSlides.coerceAtLeast(minSlides.coerceAtLeast(1))
        val seen = mutableSetOf<String>()
        val out = mutableListOf<HeroSlide>()

        fun take(item: MediaItem?, kind: HeroSlideKind, becauseOf: String? = null): Boolean {
            if (item == null || item.id.isBlank() || item.id in seen) return false
            seen += item.id
            out += HeroSlide(item, kind, becauseOf)
            return true
        }

        val continues = continueWatching.filter { (it.resumePositionMs ?: 0L) >= 15_000 }
        val because = becauseYouWatched
        val latest = newlyAdded

        var ci = 0
        var bi = 0
        var li = 0
        while (out.size < target) {
            val before = out.size
            when {
                ci < continues.size -> {
                    take(continues[ci], HeroSlideKind.CONTINUE)
                    ci++
                }
                bi < because.size -> {
                    val pair = because[bi]
                    bi++
                    take(pair.first, HeroSlideKind.BECAUSE_YOU_WATCHED, pair.second.title)
                }
                li < latest.size -> {
                    take(latest[li], HeroSlideKind.NEWLY_ADDED)
                    li++
                }
                else -> break
            }
            if (out.size == before) break
        }

        continues.drop(ci).forEach { if (out.size < target) take(it, HeroSlideKind.CONTINUE) }
        because.drop(bi).forEach { pair -> if (out.size < target) take(pair.first, HeroSlideKind.BECAUSE_YOU_WATCHED, pair.second.title) }
        latest.drop(li).forEach { if (out.size < target) take(it, HeroSlideKind.NEWLY_ADDED) }

        return out.take(target)
    }
}