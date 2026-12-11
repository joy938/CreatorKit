package com.joy.creatorkit

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.MediaStore
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** রি-এনকোড ছাড়া (lossless) ভিডিও কাটা: কোয়ালিটি একই থাকে, কাজ খুব দ্রুত হয়। */
object Trimmer {

    fun trim(ctx: Context, src: Uri, startUs: Long, endUs: Long): Uri {
        val ex = MediaExtractor()
        ex.setDataSource(ctx, src, null)

        var rotation = 0
        val mr = MediaMetadataRetriever()
        try {
            mr.setDataSource(ctx, src)
            rotation = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (_: Exception) {
        } finally {
            try { mr.release() } catch (_: Exception) { }
        }

        val name = "trim-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".mp4"
        val cv = ContentValues()
        cv.put(MediaStore.Video.Media.DISPLAY_NAME, name)
        cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Trimmed")
        cv.put(MediaStore.Video.Media.IS_PENDING, 1)
        val out = ctx.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv)
            ?: throw IllegalStateException("ফাইল বানানো যায়নি")
        val pfd = ctx.contentResolver.openFileDescriptor(out, "rw")
            ?: throw IllegalStateException("ফাইল খোলা যায়নি")

        var muxer: MediaMuxer? = null
        var ok = false
        try {
            muxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer.setOrientationHint(rotation)

            val map = HashMap<Int, Int>()
            var maxIn = 1 shl 20
            var videoIdx = -1
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    ex.selectTrack(i)
                    map[i] = muxer.addTrack(f)
                    if (mime.startsWith("video/") && videoIdx < 0) videoIdx = i
                    if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE))
                        maxIn = maxOf(maxIn, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
            if (map.isEmpty()) throw IllegalStateException("ভিডিও বা অডিও ট্র্যাক পাওয়া যায়নি")

            // ভিডিওর আসল শুরুর কিফ্রেমের সময় (এটাই নতুন ফাইলের 0 সেকেন্ড)
            var base = -1L
            if (videoIdx >= 0) {
                val ex2 = MediaExtractor()
                try {
                    ex2.setDataSource(ctx, src, null)
                    ex2.selectTrack(videoIdx)
                    ex2.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    base = ex2.sampleTime
                } finally {
                    ex2.release()
                }
            }

            muxer.start()
            ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val buf = ByteBuffer.allocate(maxIn)
            val info = MediaCodec.BufferInfo()
            val finished = HashSet<Int>()

            while (true) {
                val ti = ex.sampleTrackIndex
                if (ti < 0) break
                val t = ex.sampleTime
                if (base < 0) base = t
                if (t > endUs) {
                    finished.add(ti)
                    if (finished.size >= map.size) break
                    ex.advance()
                    continue
                }
                val pts = t - base
                if (pts >= 0) {
                    buf.clear()
                    val size = ex.readSampleData(buf, 0)
                    if (size < 0) break
                    val flags = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0)
                        MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    buf.position(0)
                    buf.limit(size)
                    info.set(0, size, pts, flags)
                    muxer.writeSampleData(map[ti]!!, buf, info)
                }
                ex.advance()
            }
            muxer.stop()
            ok = true
        } finally {
            try { muxer?.release() } catch (_: Exception) { }
            try { pfd.close() } catch (_: Exception) { }
            ex.release()
            if (ok) {
                val done = ContentValues()
                done.put(MediaStore.Video.Media.IS_PENDING, 0)
                ctx.contentResolver.update(out, done, null, null)
            } else {
                try { ctx.contentResolver.delete(out, null, null) } catch (_: Exception) { }
            }
        }
        return out
    }
}
