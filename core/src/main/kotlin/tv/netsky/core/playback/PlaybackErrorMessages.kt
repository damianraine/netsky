package tv.netsky.core.playback

/** User-facing copy for ExoPlayer [androidx.media3.common.PlaybackException] codes (integers keep :core JVM-only). */
object PlaybackErrorMessages {
    const val ERROR_CODE_IO_NETWORK_CONNECTION_FAILED = 2001
    const val ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT = 2002
    const val ERROR_CODE_IO_FILE_NOT_FOUND = 2003
    const val ERROR_CODE_IO_BAD_HTTP_STATUS = 2004
    const val ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE = 2008
    const val ERROR_CODE_DECODER_INIT_FAILED = 4001
    const val ERROR_CODE_DECODING_FAILED = 4003
    const val ERROR_CODE_DECODING_FORMAT_UNSUPPORTED = 4004

    fun message(errorCode: Int, errorCodeName: String, httpStatus: Int? = null): String = when (errorCode) {
        ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
            "The stream ended unexpectedly while reading. Try again, or resume from a little earlier."
        ERROR_CODE_IO_BAD_HTTP_STATUS -> when (httpStatus) {
            416 -> "The server rejected where playback tried to continue (past the end of the file)."
            404 -> "That file is not on the server anymore."
            403 -> "The server would not allow this stream."
            in 500..599 -> "The server had a problem serving this file."
            else -> "The server refused the stream."
        }
        ERROR_CODE_IO_FILE_NOT_FOUND -> "That file is not on the server anymore."
        ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        -> "The stream did not connect. Check the network and try again."
        ERROR_CODE_DECODER_INIT_FAILED,
        ERROR_CODE_DECODING_FAILED,
        ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackRecovery.ERROR_AUDIO_TRACK_INIT_FAILED,
        -> "This television could not keep decoding that file, even after retries."
        else -> "Playback stopped (${humanize(errorCodeName)})."
    }

    private fun humanize(errorCodeName: String): String =
        errorCodeName.removePrefix("ERROR_CODE_")
            .lowercase()
            .replace('_', ' ')
}