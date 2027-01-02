package tv.netsky.app.playback

import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.netsky.core.playback.PlaybackErrorMessages
import tv.netsky.core.playback.PlaybackIoRecovery

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PlaybackIoHttpRecoveryTest {
    @Test
    fun http416AndOutOfRange_errorsPlanOneRetryThenGiveUp() {
        assertTrue(
            PlaybackIoRecovery.isIoRangeError(
                PlaybackErrorMessages.ERROR_CODE_IO_BAD_HTTP_STATUS,
                httpStatus = 416,
            ),
        )
        assertTrue(
            PlaybackIoRecovery.isIoRangeError(
                PlaybackErrorMessages.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                httpStatus = null,
            ),
        )
        var state = PlaybackIoRecovery.State()
        val (afterFirst, first) = PlaybackIoRecovery.planRecovery(
            state = state,
            lastKnownGoodMs = 600_000L,
            failurePositionMs = 605_000L,
            durationMs = 6_500_000L,
        )
        state = afterFirst
        val retry = first as PlaybackIoRecovery.Decision.Retry
        assertEquals(595_000L, retry.resumePositionMs)
        val (_, second) = PlaybackIoRecovery.planRecovery(
            state = state,
            lastKnownGoodMs = 595_000L,
            failurePositionMs = 595_000L,
            durationMs = 6_500_000L,
        )
        assertTrue(second is PlaybackIoRecovery.Decision.Retry)
        val (afterMax, third) = PlaybackIoRecovery.planRecovery(
            state = PlaybackIoRecovery.State(attempts = 2),
            lastKnownGoodMs = 590_000L,
            failurePositionMs = 590_000L,
            durationMs = 6_500_000L,
        )
        assertTrue(third is PlaybackIoRecovery.Decision.GiveUp)
        assertEquals(3, afterMax.attempts)
    }

    @Test
    fun mockWebServer416_triggersClampedRetryDecision() {
        val server = MockWebServer()
        val bytes = ByteArray(10_000) { 0x1 }
        server.enqueue(
            MockResponse()
                .setBody(okio.Buffer().write(bytes))
                .addHeader("Content-Length", "10000")
                .addHeader("Accept-Ranges", "bytes"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(416)
                .addHeader("Content-Range", "bytes */10000"),
        )
        server.start()
        try {
            val factory = NetSkyHttpDataSource.factory(OkHttpClient(), emptyMap())
            val dataSource = factory.createDataSource()
            val uri = server.url("/movie.mkv").toString()
            dataSource.open(DataSpec.Builder().setUri(uri).build())
            dataSource.read(ByteArray(4096), 0, 4096)
            dataSource.close()
            val openError = runCatching {
                dataSource.open(
                    DataSpec.Builder()
                        .setUri(uri)
                        .setPosition(9_900)
                        .setLength(200)
                        .build(),
                )
            }.exceptionOrNull()
            assertNotNull(openError)
            assertEquals(416, openError.httpStatusCode())
            val (_, decision) = PlaybackIoRecovery.planRecovery(
                state = PlaybackIoRecovery.State(),
                lastKnownGoodMs = 4_096L,
                failurePositionMs = 9_900L,
                durationMs = 7_200_000L,
            )
            assertTrue(decision is PlaybackIoRecovery.Decision.Retry)
            assertEquals(0L, (decision as PlaybackIoRecovery.Decision.Retry).resumePositionMs)
        } finally {
            server.shutdown()
        }
    }

    private fun Throwable.httpStatusCode(): Int? {
        var walk: Throwable? = this
        while (walk != null) {
            if (walk is HttpDataSource.InvalidResponseCodeException) return walk.responseCode
            walk = walk.cause
        }
        return null
    }
}