package tv.netsky.app.playback

import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class NetSkyHttpDataSourceTest {
    @Test
    fun withoutPinnedLength_clearsDataSpecLength() {
        val pinned = DataSpec.Builder()
            .setUri("http://example.test/movie.mkv")
            .setPosition(900L)
            .setLength(50L)
            .build()
        val open = NetSkyHttpDataSource.withoutPinnedLength(pinned)
        assertEquals(900L, open.position)
        assertEquals(C.LENGTH_UNSET.toLong(), open.length)
    }
}