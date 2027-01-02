package tv.netsky.app.ui

import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlideKind
import tv.netsky.core.catalog.HeroSlides
import tv.netsky.core.model.HomeRow
import tv.netsky.core.model.MediaItem

/** Synchronous hero deck from current catalog rows (no network). */
internal fun homeHeroSlidesSync(rows: List<HomeRow>): List<HeroSlide> {
    val resume = rows.firstOrNull { it.id == "resume" }?.items.orEmpty()
    val latest = rows.filter { it.libraryId != null }.flatMap { it.items }.distinctBy { it.id }
    val built = HeroSlides.build(
        continueWatching = resume,
        becauseYouWatched = emptyList(),
        newlyAdded = latest,
        minSlides = 1,
        maxSlides = 12,
    )
    if (built.isNotEmpty()) return built
    val fallback = rows.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull() ?: return emptyList()
    return listOf(HeroSlide(fallback, HeroSlideKind.NEWLY_ADDED))
}

internal fun homeHeroSlidesEnriched(
    rows: List<HomeRow>,
    becauseYouWatched: List<Pair<MediaItem, MediaItem>>,
): List<HeroSlide> {
    val resume = rows.firstOrNull { it.id == "resume" }?.items.orEmpty()
    val latest = rows.filter { it.libraryId != null }.flatMap { it.items }.distinctBy { it.id }
    return HeroSlides.build(resume, becauseYouWatched, latest, minSlides = 1, maxSlides = 12)
}

/** Updates row contents in place; keeps order and keys stable for the session. */
internal fun mergeHomeRowsStable(current: List<HomeRow>, incoming: List<HomeRow>): List<HomeRow> {
    if (current.isEmpty()) return incoming
    val byId = incoming.associateBy { it.id }
    val merged = current.map { row -> byId[row.id] ?: row }
    val extra = incoming.filter { incomingRow -> merged.none { it.id == incomingRow.id } }
    return merged + extra
}