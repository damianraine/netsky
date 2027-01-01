package tv.netsky.core.thirdparty

class ThirdPartyCatalogService(
    private val bbc: BbcIblCatalogSource,
    private val itv: ItvxCatalogSource,
    private val channel4: Channel4CatalogSource,
    private val my5: My5CoronaCatalogSource,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var cached: ThirdPartyCatalogSnapshot? = null

    companion object {
        const val CACHE_MS = 4 * 60 * 60 * 1000L
    }

    suspend fun snapshot(force: Boolean = false): ThirdPartyCatalogSnapshot {
        val existing = cached
        if (!force && existing != null && now() - existing.fetchedAtMs < CACHE_MS) return existing
        val fresh = loadAll()
        cached = fresh
        return fresh
    }

    private suspend fun loadAll(): ThirdPartyCatalogSnapshot {
        val providers = listOf(
            loadSafely(ThirdPartyProvider.BBC) { bbc.load() },
            loadSafely(ThirdPartyProvider.ITV) { itv.load() },
            loadSafely(ThirdPartyProvider.CHANNEL4) { channel4.load() },
            loadSafely(ThirdPartyProvider.MY5) { my5.load() },
        )
        return ThirdPartyCatalogSnapshot(
            providers = providers,
            combinedRows = buildCombined(providers),
            fetchedAtMs = now(),
        )
    }

    private suspend fun loadSafely(
        provider: ThirdPartyProvider,
        block: suspend () -> ThirdPartyProviderCatalog,
    ): ThirdPartyProviderCatalog =
        runCatching { block() }.getOrElse { error ->
            ThirdPartyProviderCatalog(
                provider = provider,
                available = false,
                rows = emptyList(),
                errorMessage = error.message ?: "Could not load ${provider.displayName}.",
            )
        }

    private fun buildCombined(providers: List<ThirdPartyProviderCatalog>): List<ThirdPartyRow> {
        val popular = providers.flatMap { catalog ->
            catalog.rows.firstOrNull()?.shows?.take(6).orEmpty()
        }.distinctBy { it.provider.name + ":" + it.id }

        val rows = mutableListOf<ThirdPartyRow>()
        if (popular.isNotEmpty()) rows += ThirdPartyRow("Popular across channels", popular)
        val trending = providers.flatMap { it.rows }.firstOrNull { it.title.contains("New", true) }?.shows
            ?: providers.flatMap { it.rows.flatMap { row -> row.shows } }.distinctBy { it.id }.take(18)
        rows += ThirdPartyRow("New & trending", trending)
        rows += mergeCategory("Drama", providers) { title -> title.contains("drama", true) }
        rows += mergeCategory("Comedy", providers) { title -> title.contains("comedy", true) }
        rows += mergeCategory("Documentaries", providers) { title -> title.contains("document", true) || title.contains("factual", true) }
        rows += mergeCategory("Kids", providers) { title -> title.contains("kid", true) || title.contains("milkshake", true) || title.contains("children", true) }
        return rows.filter { it.shows.isNotEmpty() }
    }

    private fun mergeCategory(
        label: String,
        providers: List<ThirdPartyProviderCatalog>,
        rowFilter: (String) -> Boolean,
    ): ThirdPartyRow {
        val shows = providers.flatMap { catalog ->
            catalog.rows.filter { rowFilter(it.title) }.flatMap { it.shows }
        }.distinctBy { it.provider.name + ":" + it.id }
        return ThirdPartyRow(label, shows)
    }
}