package tv.netsky.core.thirdparty

/**
 * Package and web URL candidates for launching official catch-up apps.
 * Fire TV builds often use the same package id as phone/tablet; Amazon-only ids are listed as fallbacks.
 */
data class ThirdPartyLaunchTarget(
    val webUrl: String,
    val androidPackages: List<String>,
    val amazonPackages: List<String> = androidPackages,
    val playStoreId: String,
    val amazonAsin: String? = null,
)

object ThirdPartyDeepLinks {
    fun target(show: ThirdPartyShow): ThirdPartyLaunchTarget = when (show.provider) {
        ThirdPartyProvider.BBC -> ThirdPartyLaunchTarget(
            webUrl = show.webUrl,
            androidPackages = listOf("bbc.iplayer.android", "com.bbc.iplayer"),
            amazonPackages = listOf("bbc.iplayer.android", "com.bbc.iplayer"),
            playStoreId = "bbc.iplayer.android",
            amazonAsin = "B00BD9685O",
        )
        ThirdPartyProvider.ITV -> ThirdPartyLaunchTarget(
            webUrl = show.webUrl,
            androidPackages = listOf("air.ITVAndroid.Player", "air.ITVAndroid.ITVHub"),
            amazonPackages = listOf("air.ITVAndroid.Player", "air.ITVBPlayer"),
            playStoreId = "air.ITVAndroid.Player",
            amazonAsin = "B07N9TQ3C8",
        )
        ThirdPartyProvider.CHANNEL4 -> ThirdPartyLaunchTarget(
            webUrl = show.webUrl,
            androidPackages = listOf("com.channel4.ondemand", "com.channel4.ondemand.quickbox"),
            amazonPackages = listOf("com.channel4.ondemand"),
            playStoreId = "com.channel4.ondemand",
            amazonAsin = "B00D83GR8G",
        )
        ThirdPartyProvider.MY5 -> ThirdPartyLaunchTarget(
            webUrl = show.webUrl,
            androidPackages = listOf("com.mobileiq.demand5", "com.channel5.my5", "com.my5"),
            amazonPackages = listOf("com.mobileiq.demand5", "com.channel5.my5"),
            playStoreId = "com.mobileiq.demand5",
            amazonAsin = "B00CJJ1OES",
        )
    }

    fun bbcProgrammeIntentUrls(pid: String): List<String> = listOf(
        "bbciplayer://play/$pid",
        "https://www.bbc.co.uk/iplayer/episodes/$pid",
    )
}