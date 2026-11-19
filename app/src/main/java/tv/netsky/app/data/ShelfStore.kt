package tv.netsky.app.data

import android.content.Context
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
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

    fun browse(movies: Boolean): List<MediaItem> =
        read("browse-${if (movies) "movies" else "shows"}.json", ListSerializer(MediaItem.serializer())) ?: emptyList()

    fun saveBrowse(movies: Boolean, items: List<MediaItem>) =
        write("browse-${if (movies) "movies" else "shows"}.json", items, ListSerializer(MediaItem.serializer()))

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
