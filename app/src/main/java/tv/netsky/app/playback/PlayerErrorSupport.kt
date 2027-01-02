package tv.netsky.app.playback

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource

fun PlaybackException.httpStatusCode(): Int? {
    var walk: Throwable? = cause
    while (walk != null) {
        if (walk is HttpDataSource.InvalidResponseCodeException) return walk.responseCode
        walk = walk.cause
    }
    return null
}

fun PlaybackException.userMessage(): String =
    tv.netsky.core.playback.PlaybackErrorMessages.message(errorCode, errorCodeName, httpStatusCode())