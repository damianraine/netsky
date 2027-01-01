package tv.netsky.app.data

import android.content.Context
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import tv.netsky.core.catalog.BrowseCache
import tv.netsky.core.catalog.CatalogRefresh
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.model.GuideSnapshot
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.OnDemandHome
import tv.netsky.core.model.RetroChannel
import java.io.File

/** Last menus, so the shelves are on screen while Jellyfin is asked again. */
class ShelfStore(context: Context) {
    private val dir = File(context.filesDir, "shelves").apply { mkdirs() }

    fun home(): OnDemandHome? = read("home.json", OnDemandHome.serializer())
    fun saveHome(value: OnDemandHome) = write("home.json", value, OnDemandHome.serializer())

    fun browse(movies: Boolean): List<MediaItem> {
        val items = read(browseFile(movies), ListSerializer(MediaItem.serializer())) ?: return emptyList()
        if (BrowseCache.truncatedSnapshot(items)) {
            File(dir, browseFile(movies)).delete()
            return emptyList()
        }
        return items
    }

    fun saveBrowse(movies: Boolean, items: List<MediaItem>) =
        write(browseFile(movies), items, ListSerializer(MediaItem.serializer()))

    private fun browseFile(movies: Boolean): String = "browse-v2-${if (movies) "movies" else "shows"}.json"

    fun catalogMeta(): CatalogMeta =
        read("catalog-meta.json", CatalogMeta.serializer()) ?: CatalogMeta()

    fun saveCatalogMeta(meta: CatalogMeta) = write("catalog-meta.json", meta, CatalogMeta.serializer())

    fun guide(): GuideSnapshot? {
        val file = File(dir, "guide.json")
        if (file.length() > 2_500_000L) {
            file.delete()
            return null
        }
        return read("guide.json", GuideSnapshot.serializer())
    }
    fun saveGuide(value: GuideSnapshot) = write("guide.json", value, GuideSnapshot.serializer())

    fun retro(): List<RetroChannel> =
        read("retro.json", ListSerializer(RetroChannel.serializer())) ?: emptyList()

    fun saveRetro(channels: List<RetroChannel>) =
        write("retro.json", channels, ListSerializer(RetroChannel.serializer()))

    fun forgetRetro() {
        File(dir, "retro.json").delete()
    }

    private fun <T> read(name: String, serial: KSerializer<T>): T? {
        val file = File(dir, name)
        if (!file.exists() || file.length() == 0L) return null
        return try {
            NetSkyJson.json.decodeFromString(serial, file.readText())
        } catch (_: Exception) {
            null
        }
    }

    private fun <T> write(name: String, value: T, serial: KSerializer<T>) {
        try {
            File(dir, name).writeText(NetSkyJson.json.encodeToString(serial, value))
        } catch (_: Exception) {
            // The screen still shows whatever is already in memory.
        }
    }
}

@kotlinx.serialization.Serializable
data class CatalogMeta(
    val homeFetchedAtMs: Long = 0L,
    val moviesFetchedAtMs: Long = 0L,
    val showsFetchedAtMs: Long = 0L,
    val moviesFingerprint: CatalogRefresh.LibraryFingerprint? = null,
    val showsFingerprint: CatalogRefresh.LibraryFingerprint? = null,
)
