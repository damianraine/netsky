package tv.netsky.core.text

import tv.netsky.core.util.floorMod
import kotlin.math.roundToInt

object Clocks {
    fun format(epochSec: Long, hour12: Boolean, zoneOffsetSec: Int): String {
        val local = epochSec + zoneOffsetSec
        val daySec = floorMod(local, 86_400L).toInt()
        val hour = daySec / 3_600
        val minute = (daySec % 3_600) / 60
        if (!hour12) return "%02d:%02d".format(hour, minute)
        val hour12Value = when (val wrapped = hour % 12) {
            0 -> 12
            else -> wrapped
        }
        val suffix = if (hour < 12) "AM" else "PM"
        return "%d:%02d %s".format(hour12Value, minute, suffix)
    }

    fun formatRange(startEpochSec: Long, endEpochSec: Long, hour12: Boolean, zoneOffsetSec: Int): String {
        return "${format(startEpochSec, hour12, zoneOffsetSec)} – ${format(endEpochSec, hour12, zoneOffsetSec)}"
    }
}

object Durations {
    fun format(runtimeMs: Long?): String {
        if (runtimeMs == null || runtimeMs <= 0L) return ""
        val totalMinutes = (runtimeMs / 60_000L).toInt()
        if (totalMinutes <= 0) return ""
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0 -> "${minutes}m"
            minutes == 0 -> "${hours}h"
            else -> "${hours}h ${minutes}m"
        }
    }
}

object Ratings {
    fun format(value: Float?): String? {
        if (value == null) return null
        val tenths = (value * 10f).roundToInt().coerceIn(0, 100)
        return "${tenths / 10}.${tenths % 10}"
    }
}

fun decadeLabel(year: Int?): String? {
    if (year == null || year < 1920 || year > 2100) return null
    val decade = (year / 10) * 10
    return "${decade}s"
}
