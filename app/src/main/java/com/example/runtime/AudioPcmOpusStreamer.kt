package com.example.runtime

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.example.data.model.MusicFilterPreset
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusEncoder
import io.github.jaredmdobson.concentus.OpusSignal
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Decodes a legal HTTPS audio stream (MP3, AAC, M4A, OGG, FLAC, WAV) via Android MediaExtractor + MediaCodec,
 * resamples to Discord's native 48 kHz stereo PCM, and encodes 20 ms (960 samples/ch) Opus frames
 * using pure-Java Concentus.
 */
class AudioPcmOpusStreamer {

    companion object {
        const val DISCORD_SAMPLE_RATE = 48_000
        const val DISCORD_CHANNELS = 2
        const val FRAME_SAMPLES_PER_CHANNEL = 960 // 20ms at 48kHz
        const val FRAME_DURATION_NS = 20_000_000L
    }

    @Volatile
    var isPaused: Boolean = false

    @Volatile
    var volumePercent: Int = 75

    @Volatile
    var filterPreset: MusicFilterPreset = MusicFilterPreset.NONE

    @Volatile
    private var stopped: Boolean = false

    @Volatile
    private var pendingSeekSec: Int? = null

    fun requestStop() {
        stopped = true
    }

    fun requestSeek(seconds: Int) {
        pendingSeekSec = seconds.coerceAtLeast(0)
    }

    /**
     * Streams encoded Opus frames into [onOpusFrame] until EOF, stop, or error.
     */
    fun streamUrl(
        streamUrl: String,
        onDurationKnown: (Int) -> Unit,
        onProgressSec: (Int) -> Unit,
        onSpeakingChanged: (Boolean) -> Unit,
        onOpusFrame: (ByteArray) -> Unit
    ) {
        stopped = false
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(streamUrl, mapOf("User-Agent" to "ReXTerBotStudio/1.0"))
            var audioTrackIdx = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    trackFormat = fmt
                    break
                }
            }
            val format = trackFormat ?: throw IllegalStateException("No decodable audio track found in stream.")
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            extractor.selectTrack(audioTrackIdx)

            if (format.containsKey(MediaFormat.KEY_DURATION)) {
                val durUs = format.getLong(MediaFormat.KEY_DURATION)
                if (durUs > 0L) onDurationKnown((durUs / 1_000_000L).toInt())
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            var srcSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else DISCORD_SAMPLE_RATE
            var srcChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else DISCORD_CHANNELS

            val opusEncoder = OpusEncoder(DISCORD_SAMPLE_RATE, DISCORD_CHANNELS, OpusApplication.OPUS_APPLICATION_AUDIO).apply {
                bitrate = 96_000
                signalType = OpusSignal.OPUS_SIGNAL_MUSIC
                complexity = 5
            }

            val stereoAccumulator = ShortArray(FRAME_SAMPLES_PER_CHANNEL * DISCORD_CHANNELS)
            var accIndex = 0
            val opusOutBuf = ByteArray(4000)

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var speakingActive = false
            var nextFrameNano = System.nanoTime()
            var lastReportedSec = -1
            var srcFracPos = 0.0

            while (!stopped && !outputDone) {
                val seekSec = pendingSeekSec
                if (seekSec != null) {
                    pendingSeekSec = null
                    extractor.seekTo(seekSec * 1_000_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                    inputDone = false
                    accIndex = 0
                    srcFracPos = 0.0
                    nextFrameNano = System.nanoTime()
                }

                if (isPaused) {
                    if (speakingActive) {
                        repeat(5) { onOpusFrame(DiscordVoicePacketCrypto.OPUS_SILENCE_FRAME) }
                        onSpeakingChanged(false)
                        speakingActive = false
                    }
                    Thread.sleep(50L)
                    nextFrameNano = System.nanoTime()
                    continue
                }

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.get(chunk)

                            val ptsSec = (bufferInfo.presentationTimeUs / 1_000_000L).toInt().coerceAtLeast(0)
                            if (ptsSec != lastReportedSec) {
                                lastReportedSec = ptsSec
                                onProgressSec(ptsSec)
                            }

                            val pcmShorts = ShortArray(chunk.size / 2)
                            ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcmShorts)
                            val safeChannels = srcChannels.coerceIn(1, 2)
                            val srcFrames = pcmShorts.size / safeChannels
                            if (srcFrames > 0) {
                                val step = srcSampleRate.toDouble() / DISCORD_SAMPLE_RATE.toDouble()
                                val volGain = (volumePercent.coerceIn(0, 100) / 100.0) * when (filterPreset) {
                                    MusicFilterPreset.BASSBOOST -> 1.15
                                    MusicFilterPreset.LOFI -> 0.88
                                    else -> 1.0
                                }

                                while (!stopped && srcFracPos < srcFrames) {
                                    val i0 = srcFracPos.toInt().coerceIn(0, srcFrames - 1)
                                    val i1 = (i0 + 1).coerceAtMost(srcFrames - 1)
                                    val frac = srcFracPos - i0

                                    val left0 = pcmShorts[i0 * safeChannels].toDouble()
                                    val left1 = pcmShorts[i1 * safeChannels].toDouble()
                                    val right0 = if (safeChannels == 2) pcmShorts[i0 * 2 + 1].toDouble() else left0
                                    val right1 = if (safeChannels == 2) pcmShorts[i1 * 2 + 1].toDouble() else left1

                                    val lSample = ((left0 + (left1 - left0) * frac) * volGain)
                                        .roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                                    val rSample = ((right0 + (right1 - right0) * frac) * volGain)
                                        .roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

                                    stereoAccumulator[accIndex++] = lSample
                                    stereoAccumulator[accIndex++] = rSample

                                    if (accIndex >= stereoAccumulator.size) {
                                        accIndex = 0
                                        if (!speakingActive) {
                                            speakingActive = true
                                            onSpeakingChanged(true)
                                        }
                                        val encodedLen = opusEncoder.encode(
                                            stereoAccumulator,
                                            0,
                                            FRAME_SAMPLES_PER_CHANNEL,
                                            opusOutBuf,
                                            0,
                                            opusOutBuf.size
                                        )
                                        if (encodedLen > 0) {
                                            val frame = opusOutBuf.copyOf(encodedLen)
                                            val waitNs = nextFrameNano - System.nanoTime()
                                            if (waitNs > 1_000_000L) {
                                                Thread.sleep(waitNs / 1_000_000L, (waitNs % 1_000_000L).toInt())
                                            }
                                            nextFrameNano += FRAME_DURATION_NS
                                            onOpusFrame(frame)
                                        }
                                    }
                                    srcFracPos += step
                                }
                                srcFracPos -= srcFrames
                                if (srcFracPos < 0.0) srcFracPos = 0.0
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }
                }
            }

            if (speakingActive) {
                repeat(5) { onOpusFrame(DiscordVoicePacketCrypto.OPUS_SILENCE_FRAME) }
                onSpeakingChanged(false)
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
