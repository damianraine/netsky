package tv.netsky.app.playback

import android.content.Context
import android.os.Build
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DataSource
import tv.netsky.core.playback.PlaybackRecovery
import tv.netsky.core.playback.SubtitleSelection

@UnstableApi
object NetSkyExo {
    fun buildPlayer(
        context: Context,
        dataSourceFactory: DataSource.Factory,
        live: Boolean,
        preferSoftwareVideoDecoder: Boolean,
    ): ExoPlayer {
        val renderers = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setMediaCodecSelector(decoderSelector(preferSoftwareVideoDecoder))
        val trackSelector = DefaultTrackSelector(context).apply {
            val tuning = buildUponParameters().also { subtitleOffDefaults(it) }
            parameters = tuning
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setExceedAudioConstraintsIfNecessary(true)
                .setExceedVideoConstraintsIfNecessary(true)
                .build()
        }
        val load = if (live) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 120_000, 1_500, 3_000)
                .setBackBuffer(10 * 60_000, true)
                .build()
        } else {
            val tuning = if (PlaybackRecovery.isLikelyFireTv(Build.MANUFACTURER, Build.MODEL)) {
                PlaybackRecovery.fireTvVodLoadControlMs()
            } else {
                PlaybackRecovery.defaultVodLoadControlMs()
            }
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    tuning.minBufferMs,
                    tuning.maxBufferMs,
                    tuning.bufferForPlaybackMs,
                    tuning.bufferForPlaybackAfterRebufferMs,
                )
                .setTargetBufferBytes(tuning.targetBufferBytes)
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(tuning.backBufferMs, true)
                .build()
        }
        return ExoPlayer.Builder(context)
            .setRenderersFactory(renderers)
            .setTrackSelector(trackSelector)
            .setLoadControl(load)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .also { built ->
                built.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                built.setAudioAttributes(
                    androidx.media3.common.AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true,
                )
            }
    }

    fun subtitleOffDefaults(builder: TrackSelectionParameters.Builder) {
        builder
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setIgnoredTextSelectionFlags(SubtitleSelection.ignoredFlagsWhenOff())
            .setSelectUndeterminedTextLanguage(false)
            .setSelectTextByDefault(false)
    }

    private fun decoderSelector(preferSoftwareVideo: Boolean): MediaCodecSelector {
        if (!preferSoftwareVideo) return NoTunnelingSelector
        return MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val infos = NoTunnelingSelector.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder,
            )
            if (!mimeType.startsWith("video/")) return@MediaCodecSelector infos
            infos.sortedWith(
                compareBy<MediaCodecInfo> { !it.softwareOnly }
                    .thenBy { info ->
                        val name = info.name.lowercase()
                        when {
                            name.contains("ffmpeg") -> 0
                            name.contains("google") && name.contains("avc") -> 1
                            name.contains("c2.android.avc") -> 2
                            info.softwareOnly -> 3
                            else -> 4
                        }
                    },
            )
        }
    }

    /** Never use tunneling — Fire OS MediaTek decoders misbehave when tunnelled. */
    private object NoTunnelingSelector : MediaCodecSelector {
        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnelingDecoder: Boolean,
        ): List<MediaCodecInfo> {
            return MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                false,
            )
        }
    }
}