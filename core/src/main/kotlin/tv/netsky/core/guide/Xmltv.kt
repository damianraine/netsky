package tv.netsky.core.guide

import org.w3c.dom.Element
import org.xml.sax.InputSource
import tv.netsky.core.model.Airing
import tv.netsky.core.model.LiveChannel
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

data class XmltvGuide(
    val channels: List<LiveChannel>,
    val airings: List<Airing>,
)

/** A free XMLTV document the user pointed NetSky at. Icons and listings are taken from that file only. */
object Xmltv {
    fun parse(xml: String): XmltvGuide {
        if (xml.isBlank()) return XmltvGuide(emptyList(), emptyList())
        val document = try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = false
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
            builder.parse(InputSource(StringReader(xml)))
        } catch (_: Exception) {
            return XmltvGuide(emptyList(), emptyList())
        }
        val channels = mutableListOf<LiveChannel>()
        val namesById = mutableMapOf<String, String>()
        val channelNodes = document.getElementsByTagName("channel")
        for (index in 0 until channelNodes.length) {
            val node = channelNodes.item(index) as? Element ?: continue
            val id = node.getAttribute("id").takeIf { it.isNotBlank() } ?: continue
            val name = childText(node, "display-name") ?: id
            val icon = childAttribute(node, "icon", "src")
            namesById[id] = name
            channels += LiveChannel(
                id = id,
                numberLabel = (channels.size + 1).toString(),
                sortNumber = (channels.size + 1).toDouble(),
                name = name,
                logoPath = icon,
            )
        }
        val airings = mutableListOf<Airing>()
        val programmes = document.getElementsByTagName("programme")
        for (index in 0 until programmes.length) {
            val node = programmes.item(index) as? Element ?: continue
            val channelId = node.getAttribute("channel").takeIf { it.isNotBlank() } ?: continue
            val start = XmltvTime.parse(node.getAttribute("start")) ?: continue
            val stop = XmltvTime.parse(node.getAttribute("stop")) ?: continue
            if (stop <= start) continue
            val title = childText(node, "title") ?: continue
            airings += Airing(
                id = "xmltv:$channelId:$start",
                channelId = channelId,
                title = title,
                subtitle = childText(node, "sub-title"),
                description = childText(node, "desc"),
                startEpochSec = start,
                endEpochSec = stop,
                genre = childText(node, "category"),
                channelName = namesById[channelId],
                imagePath = childAttribute(node, "icon", "src"),
            )
        }
        return XmltvGuide(channels, airings)
    }

    private fun childText(parent: Element, tag: String): String? {
        val nodes = parent.getElementsByTagName(tag)
        if (nodes.length == 0) return null
        return nodes.item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun childAttribute(parent: Element, tag: String, attribute: String): String? {
        val nodes = parent.getElementsByTagName(tag)
        if (nodes.length == 0) return null
        val element = nodes.item(0) as? Element ?: return null
        return element.getAttribute(attribute).takeIf { it.isNotBlank() }
    }
}

object XmltvTime {
    fun parse(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val digits = value.takeWhile { it.isDigit() }
        if (digits.length < 14) return null
        val year = digits.substring(0, 4).toIntOrNull() ?: return null
        val month = digits.substring(4, 6).toIntOrNull() ?: return null
        val day = digits.substring(6, 8).toIntOrNull() ?: return null
        val hour = digits.substring(8, 10).toIntOrNull() ?: return null
        val minute = digits.substring(10, 12).toIntOrNull() ?: return null
        val second = digits.substring(12, 14).toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..60) return null
        val epoch = civilToEpoch(year, month, day, hour, minute, second)
        return epoch - offsetSeconds(value.drop(digits.length))
    }

    fun civilToEpoch(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long {
        val days = daysFromCivil(year, month, day)
        return days * 86_400L + hour * 3_600L + minute * 60L + second
    }

    fun offsetSeconds(raw: String): Long {
        val text = raw.trim()
        if (text.isEmpty() || text.equals("Z", true) || text.equals("UTC", true) || text.equals("GMT", true)) {
            return 0
        }
        val match = Regex("""([+-])(\d{2}):?(\d{2})""").find(text) ?: return 0
        val sign = if (match.groupValues[1] == "-") -1 else 1
        val hours = match.groupValues[2].toInt()
        val minutes = match.groupValues[3].toInt()
        return sign * (hours * 3_600L + minutes * 60L)
    }

    /** Howard Hinnant's civil-from-days, inverted. Days since 1970-01-01. */
    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val adjustedYear = year - if (month <= 2) 1 else 0
        val era = (if (adjustedYear >= 0) adjustedYear else adjustedYear - 399) / 400
        val yearOfEra = (adjustedYear - era * 400).toLong()
        val dayOfYear = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era.toLong() * 146_097L + dayOfEra - 719_468L
    }
}
