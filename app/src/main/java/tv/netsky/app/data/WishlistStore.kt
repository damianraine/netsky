package tv.netsky.app.data

import android.content.Context
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.whatsnew.PreviewKind
import tv.netsky.core.whatsnew.WishlistEntry
import java.io.File

class WishlistStore(context: Context) {
    private val file = File(context.filesDir, "whats-new-wishlist.json")
    private var entries = load()

    fun all(): List<WishlistEntry> = entries.toList()

    fun contains(kind: PreviewKind, tmdbId: Int): Boolean =
        entries.any { it.kind == kind && it.tmdbId == tmdbId }

    fun toggle(entry: WishlistEntry): Boolean {
        val idx = entries.indexOfFirst { it.kind == entry.kind && it.tmdbId == entry.tmdbId }
        if (idx >= 0) {
            entries = entries.toMutableList().also { it.removeAt(idx) }
            persist()
            return false
        }
        entries = entries + entry
        persist()
        return true
    }

    private fun load(): List<WishlistEntry> {
        if (!file.exists() || file.length() == 0L) return emptyList()
        return try {
            NetSkyJson.json.decodeFromString(ListSerializer, file.readText())
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist() {
        try {
            file.writeText(NetSkyJson.json.encodeToString(ListSerializer, entries))
        } catch (_: Exception) {
            // Wishlist stays in memory for this session.
        }
    }

    private companion object {
        val ListSerializer = kotlinx.serialization.builtins.ListSerializer(WishlistEntry.serializer())
    }
}