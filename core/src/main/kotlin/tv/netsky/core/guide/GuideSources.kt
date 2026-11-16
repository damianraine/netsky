package tv.netsky.core.guide

import tv.netsky.core.artwork.LogoNames
import tv.netsky.core.model.Airing
import tv.netsky.core.model.LiveChannel

/**
 * TVHeadend is the guide we trust first.
 * A free XMLTV file fills empty logos and channels that have no programmes yet.
 */
object GuideSources {
    fun mergeChannels(tvh: List<LiveChannel>, xmltv: List<LiveChannel>): List<LiveChannel> {
        if (tvh.isEmpty()) return xmltv
        val donated = xmltv.associateBy { LogoNames.utf8Snp(it.name) }
        return tvh.map { channel ->
            if (!channel.logoPath.isNullOrBlank()) {
                channel
            } else {
                val logo = donated[LogoNames.utf8Snp(channel.name)]?.logoPath
                if (logo.isNullOrBlank()) channel else channel.copy(logoPath = logo)
            }
        }
    }

    fun mergeAirings(
        tvhChannels: List<LiveChannel>,
        tvhAirings: List<Airing>,
        xmltvAirings: List<Airing>,
    ): List<Airing> {
        if (tvhChannels.isEmpty()) return xmltvAirings
        val own = tvhAirings.groupBy { it.channelId }
        val donated = xmltvAirings.groupBy { LogoNames.utf8Snp(it.channelName.orEmpty()) }
        return tvhChannels.flatMap { channel ->
            val programmes = own[channel.id].orEmpty()
            if (programmes.isNotEmpty()) {
                programmes
            } else {
                donated[LogoNames.utf8Snp(channel.name)].orEmpty().map { airing ->
                    airing.copy(channelId = channel.id, channelName = channel.name)
                }
            }
        }
    }
}
