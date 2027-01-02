package tv.netsky.core.playback

/**
 * Recovery when progressive HTTP reads land past the end (416 / IO_READ_POSITION_OUT_OF_RANGE),
 * often after a reconnect with a stale length or byte range.
 */
object PlaybackIoRecovery {
    const val ERROR_IO_READ_POSITION_OUT_OF_RANGE = PlaybackErrorMessages.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
    const val ERROR_IO_BAD_HTTP_STATUS = PlaybackErrorMessages.ERROR_CODE_IO_BAD_HTTP_STATUS
    const val MAX_ATTEMPTS = 2
    const val REWIND_MS = 5_000L

    data class State(val attempts: Int = 0)

    sealed interface Decision {
        data class Retry(val resumePositionMs: Long) : Decision
        data object GiveUp : Decision
    }

    fun isIoRangeError(errorCode: Int, httpStatus: Int?): Boolean =
        errorCode == ERROR_IO_READ_POSITION_OUT_OF_RANGE ||
            (errorCode == ERROR_IO_BAD_HTTP_STATUS && httpStatus == 416)

    fun shouldAttemptRecovery(userWantsPlayback: Boolean, errorCode: Int, httpStatus: Int?): Boolean =
        userWantsPlayback && isIoRangeError(errorCode, httpStatus)

    fun planRecovery(
        state: State,
        lastKnownGoodMs: Long,
        failurePositionMs: Long,
        durationMs: Long?,
    ): Pair<State, Decision> {
        val nextAttempt = state.attempts + 1
        if (nextAttempt > MAX_ATTEMPTS) {
            return state.copy(attempts = nextAttempt) to Decision.GiveUp
        }
        val resume = PlaybackStartPosition.afterIoRangeFailure(
            lastKnownGoodMs = lastKnownGoodMs,
            failurePositionMs = failurePositionMs,
            durationMs = durationMs,
        )
        return State(attempts = nextAttempt) to Decision.Retry(resume)
    }
}