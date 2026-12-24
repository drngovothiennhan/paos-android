package com.drtamphuc.aiteam.os.lesson

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Giải mã đoạn m4a → 16 kHz đơn âm → [LamSach] → m4a 48 kbps. Chạy nền trước khi gửi đi chép lời:
 * tiếng nhỏ được nâng lên, ồn nền hạ xuống, tệp còn nhẹ hơn bản gốc. Lỗi ở bất kỳ bước nào thì trả null để dùng tệp gốc.
 */
object AmThanh {
    fun lamSach(nguon: File, dich: File): File? = runCatching {
        val pcm = giaiMa(nguon)
        if (pcm.size < LamSach.TAN_SO) return null // dưới 1 giây thì không đáng
        maHoa(LamSach.xuLy(pcm), dich)
        dich.takeIf { it.length() > 1024 }
    }.getOrNull()

    private fun giaiMa(f: File): ShortArray {
        val ex = MediaExtractor(); ex.setDataSource(f.absolutePath)
        val t = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
        ex.selectTrack(t)
        val fmt = ex.getTrackFormat(t)
        val dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        dec.configure(fmt, null, null, 0); dec.start()
        val ra = GrowShorts()
        var tanGoc = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE); var kenh = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val info = MediaCodec.BufferInfo()
        var vaoXong = false; var raXong = false
        var chuyen = Chuyen(tanGoc, kenh, ra)
        try {
            while (!raXong) {
                if (!vaoXong) {
                    val i = dec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val b = dec.getInputBuffer(i)!!
                        val n = ex.readSampleData(b, 0)
                        if (n < 0) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); vaoXong = true }
                        else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = dec.dequeueOutputBuffer(info, 10_000)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = dec.outputFormat
                        tanGoc = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE); kenh = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        chuyen = Chuyen(tanGoc, kenh, ra)
                    }
                    o >= 0 -> {
                        val b = dec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN)
                        b.position(info.offset); b.limit(info.offset + info.size)
                        chuyen.day(b.asShortBuffer())
                        dec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) raXong = true
                    }
                }
            }
        } finally { runCatching { dec.stop() }; dec.release(); ex.release() }
        return ra.mang()
    }

    private class GrowShorts {
        private var a = ShortArray(1 shl 20); private var n = 0
        fun them(v: Short) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v }
        fun mang() = a.copyOf(n)
    }

    /** Đa kênh → đơn âm, lọc thấp, đổi về 16 kHz (nội suy tuyến tính), đẩy dần vào bộ đệm. */
    private class Chuyen(tanGoc: Int, private val kenh: Int, private val ra: GrowShorts) {
        private val buoc = tanGoc / LamSach.TAN_SO.toDouble()
        private val thap = if (tanGoc > LamSach.TAN_SO) LamSach.Biquad.thongThap(LamSach.TAN_SO * 0.45, tanGoc.toDouble()) else null
        private var acc = 0.0; private var truoc = 0.0
        fun day(s: java.nio.ShortBuffer) {
            while (s.remaining() >= kenh) {
                var tong = 0.0; repeat(kenh) { tong += s.get() }
                val x = thap?.loc(tong / kenh) ?: (tong / kenh)
                while (acc < 1.0) { ra.them((truoc + (x - truoc) * acc).toInt().coerceIn(-32768, 32767).toShort()); acc += buoc }
                acc -= 1.0; truoc = x
            }
        }
    }

    private fun maHoa(pcm: ShortArray, dich: File) {
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, LamSach.TAN_SO, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 48_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        enc.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); enc.start()
        val mux = MediaMuxer(dich.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1; var daCoMux = false
        val info = MediaCodec.BufferInfo()
        var vi = 0; var vaoXong = false; var raXong = false
        try {
            while (!raXong) {
                if (!vaoXong) {
                    val i = enc.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val b = enc.getInputBuffer(i)!!.order(ByteOrder.LITTLE_ENDIAN); b.clear()
                        val soMau = minOf((b.capacity() / 2), pcm.size - vi)
                        if (soMau <= 0) { enc.queueInputBuffer(i, 0, 0, vi * 1_000_000L / LamSach.TAN_SO, MediaCodec.BUFFER_FLAG_END_OF_STREAM); vaoXong = true }
                        else {
                            repeat(soMau) { b.putShort(pcm[vi + it]) }
                            enc.queueInputBuffer(i, 0, soMau * 2, vi * 1_000_000L / LamSach.TAN_SO, 0); vi += soMau
                        }
                    }
                }
                val o = enc.dequeueOutputBuffer(info, 10_000)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = mux.addTrack(enc.outputFormat); mux.start(); daCoMux = true }
                    o >= 0 -> {
                        val b = enc.getOutputBuffer(o)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && daCoMux) { b.position(info.offset); b.limit(info.offset + info.size); mux.writeSampleData(track, b, info) }
                        enc.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) raXong = true
                    }
                }
            }
        } finally {
            runCatching { enc.stop() }; enc.release()
            runCatching { if (daCoMux) mux.stop() }; runCatching { mux.release() }
        }
    }
}
