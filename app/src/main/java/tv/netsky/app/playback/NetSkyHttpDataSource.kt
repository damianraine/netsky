package tv.netsky.app.playback

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import okhttp3.OkHttpClient

/**
 * Progressive Jellyfin direct streams: never pin [DataSpec.length] from an earlier response so
 * reopen/range requests after a buffer retry cannot read past a stale Content-Length.
 */
@UnstableApi
object NetSkyHttpDataSource {
    fun factory(http: OkHttpClient, defaultRequestProperties: Map<String, String>): DataSource.Factory {
        val upstream = OkHttpDataSource.Factory(http)
            .setDefaultRequestProperties(defaultRequestProperties)
        return DataSource.Factory {
            UnsetLengthDataSource(upstream.createDataSource())
        }
    }

    fun withoutPinnedLength(dataSpec: DataSpec): DataSpec =
        dataSpec.buildUpon().setLength(C.LENGTH_UNSET.toLong()).build()

    private class UnsetLengthDataSource(private val upstream: DataSource) : DataSource {
        override fun addTransferListener(transferListener: TransferListener) {
            upstream.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long = upstream.open(withoutPinnedLength(dataSpec))

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = upstream.read(buffer, offset, length)

        override fun getUri() = upstream.uri

        override fun getResponseHeaders() = upstream.responseHeaders

        override fun close() = upstream.close()
    }
}