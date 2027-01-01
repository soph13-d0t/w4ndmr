package com.w4ndmr.app.downloader

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

object StreamMuxer {

    fun mux(videoFile: File, audioFile: File, outputFile: File) {
        if (!videoFile.isFile || videoFile.length() == 0L) {
            throw IOException("Missing video track")
        }
        if (!audioFile.isFile || audioFile.length() == 0L) {
            throw IOException("Missing audio track")
        }

        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrack = findTrack(videoExtractor, "video/")
            val audioTrack = findTrack(audioExtractor, "audio/")
            val videoHasAudio = findTrack(videoExtractor, "audio/") >= 0
            if (videoTrack < 0) throw IOException("Downloaded video has no video track")
            if (audioTrack < 0 && !videoHasAudio) {
                throw IOException("Downloaded audio has no audio track")
            }

            outputFile.parentFile?.mkdirs()
            outputFile.delete()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outputVideoTrack = muxer.addTrack(videoExtractor.getTrackFormat(videoTrack))
            val outputAudioTrack = if (videoHasAudio) {
                -1
            } else {
                muxer.addTrack(audioExtractor.getTrackFormat(audioTrack))
            }

            muxer.start()
            copyTrack(videoExtractor, videoTrack, muxer, outputVideoTrack)
            if (outputAudioTrack >= 0) {
                copyTrack(audioExtractor, audioTrack, muxer, outputAudioTrack)
            }
            muxer.stop()
        } finally {
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun findTrack(extractor: MediaExtractor, mimePrefix: String): Int {
        for (index in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(mimePrefix, ignoreCase = true)) return index
        }
        return -1
    }

    private fun copyTrack(
        extractor: MediaExtractor,
        track: Int,
        muxer: MediaMuxer,
        outputTrack: Int
    ) {
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val declaredSize = runCatching {
            format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
        }.getOrDefault(0)
        val buffer = ByteBuffer.allocateDirect(declaredSize.coerceAtLeast(8 * 1024 * 1024))
        val info = MediaCodec.BufferInfo()
        while (true) {
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            val sampleFlags = extractor.sampleFlags
            if (sampleFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED != 0) {
                throw IOException("Encrypted tracks cannot be muxed")
            }
            val bufferFlags = if (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                MediaCodec.BUFFER_FLAG_KEY_FRAME
            } else {
                0
            }
            info.set(0, size, extractor.sampleTime, bufferFlags)
            muxer.writeSampleData(outputTrack, buffer, info)
            extractor.advance()
        }
        extractor.unselectTrack(track)
    }
}
