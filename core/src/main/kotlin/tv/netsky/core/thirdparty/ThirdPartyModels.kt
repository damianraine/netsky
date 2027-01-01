package tv.netsky.core.thirdparty

enum class ThirdPartyProvider(val displayName: String) {
    BBC("BBC iPlayer"),
    ITV("ITVX"),
    CHANNEL4("Channel 4"),
    MY5("My5"),
}

data class ThirdPartyShow(
    val provider: ThirdPartyProvider,
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    /** HTTPS page the official app understands. */
    val webUrl: String,
)

data class ThirdPartyRow(
    val title: String,
    val shows: List<ThirdPartyShow>,
)

data class ThirdPartyProviderCatalog(
    val provider: ThirdPartyProvider,
    val available: Boolean,
    val rows: List<ThirdPartyRow>,
)

data class ThirdPartyCatalogSnapshot(
    val providers: List<ThirdPartyProviderCatalog>,
    val combinedRows: List<ThirdPartyRow>,
    val fetchedAtMs: Long,
) {
    fun forProvider(provider: ThirdPartyProvider): ThirdPartyProviderCatalog? =
        providers.firstOrNull { it.provider == provider }
}