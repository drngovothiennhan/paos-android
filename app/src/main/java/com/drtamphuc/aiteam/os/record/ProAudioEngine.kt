package com.drtamphuc.aiteam.os.record

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Bộ xử lý âm thanh số (DSP) thời gian thực cho PAOS:
 * 1) Lọc thông cao Biquad 85 Hz: loại bỏ tiếng ù nền, quạt, điều hòa, rung bàn.
 * 2) Ước lượng nhiễu nền thích ứng + Cổng lọc ồn mềm (Adaptive Noise Gate): giảm tạp âm giữa các câu, không cắt cụt âm đầu.
 * 3) Tự động cân bằng âm lượng Xa/Gần (Adaptive AGC + Soft Limiter): khuếch đại giọng nói ở xa tới +18 dB, chống vỡ tiếng khi nói sát micro.
 */
class BoXuLyAmThanh(sampleRate: Int, private val cheDoXa: Boolean = false) {
    // 2nd-order Butterworth High-Pass Filter @ 85 Hz
    private val b0: Float
    private val b1: Float
    private val b2: Float
    private val a1: Float
    private val a2: Float
    private var x1 = 0f
    private var x2 = 0f
    private var y1 = 0f
    private var y2 = 0f

    // Adaptive noise floor & AGC state
    private var noiseFloor = 0.008f
    private var agcGain = if (cheDoXa) 2.2f else 1.4f
    private var gateGain = 1.0f
    private val targetRms = if (cheDoXa) 0.16f else 0.14f
    private val maxGain = if (cheDoXa) 8.0f else 5.5f // up to +18 dB for far speakers
    private val minGain = 0.45f

    init {
        val f0 = 85.0
        val w0 = 2.0 * PI * f0 / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / sqrt(2.0)
        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW0) / 2.0 / a0).toFloat()
        b1 = (-(1.0 + cosW0) / a0).toFloat()
        b2 = ((1.0 + cosW0) / 2.0 / a0).toFloat()
        a1 = (-2.0 * cosW0 / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    /** Xử lý tại chỗ một khung mẫu PCM 16-bit và trả về biên độ đỉnh (0..32767) để vẽ sóng âm. */
    fun xuLy(samples: ShortArray, count: Int): Int {
        if (count <= 0) return 0
        var sumSq = 0.0
        val fbuf = FloatArray(count)

        // Bước 1: High-pass 85 Hz loại bỏ ù nền
        for (i in 0 until count) {
            val x = samples[i] / 32768f
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x
            y2 = y1; y1 = y
            fbuf[i] = y
            sumSq += (y * y).toDouble()
        }

        val rms = sqrt(sumSq / count).toFloat()

        // Bước 2: Cập nhật mức nhiễu nền thích ứng (chậm khi có tiếng nói, nhanh hơn khi yên tĩnh)
        noiseFloor = if (rms < noiseFloor * 1.4f) {
            noiseFloor * 0.92f + rms * 0.08f
        } else {
            noiseFloor * 0.996f + rms * 0.004f
        }.coerceIn(0.002f, 0.06f)

        // Bước 3: Cổng lọc ồn mềm (Noise Gate)
        val threshold = noiseFloor * 2.1f
        val targetGate = when {
            rms >= threshold -> 1.0f
            rms <= noiseFloor * 0.9f -> 0.14f
            else -> 0.14f + 0.86f * ((rms - noiseFloor * 0.9f) / (threshold - noiseFloor * 0.9f)).coerceIn(0f, 1f)
        }
        val gateRate = if (targetGate > gateGain) 0.45f else 0.10f // attack nhanh, release mượt
        gateGain += (targetGate - gateGain) * gateRate

        // Bước 4: Tự động cân bằng Xa / Gần (AGC) — chỉ tăng gain khi có tiếng nói thật
        if (rms > threshold * 0.85f) {
            val desired = (targetRms / max(rms, 0.005f)).coerceIn(minGain, maxGain)
            val rate = if (desired < agcGain) 0.25f else 0.07f // hạ nhanh khi nói sát mic, nâng mượt khi nói xa
            agcGain += (desired - agcGain) * rate
        }

        val totalGain = agcGain * gateGain
        var peak = 0
        // Bước 5: Áp dụng gain + Soft Limiter (tanh) chống vỡ tiếng tuyệt đối
        for (i in 0 until count) {
            val boosted = fbuf[i] * totalGain
            val limited = if (abs(boosted) > 0.85f) tanh(boosted.toDouble()).toFloat() else boosted
            val s = (limited * 32767f).toInt().coerceIn(-32768, 32767)
            samples[i] = s.toShort()
            val a = abs(s)
            if (a > peak) peak = a
        }
        return peak
    }
}

/**
 * Máy ghi âm chất lượng cao dùng AudioRecord + Hardware DSP (NS/AGC/AEC) + Software DSP [BoXuLyAmThanh] + MediaCodec AAC-LC (.m4a).
 * Hỗ trợ tạm dừng/tiếp tục mượt, đo biên độ trực tiếp và tự giải phóng tài nguyên an toàn.
 */
class ProAudioRecorder(
    private val outputPath: String,
    private val audioSource: Int,
    private val sampleRate: Int = 48_000,
    private val bitRate: Int = 160_000,
    private val cheDoXa: Boolean = false,
) {
    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile var maxAmplitude: Int = 0
        private set

    private var audioRecord: AudioRecord? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    private var aec: AcousticEchoCanceler? = null
    private var worker: Thread? = null

    @SuppressLint("MissingPermission")
    fun start() {
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        require(minBuf > 0) { "Không hỗ trợ tần số $sampleRate Hz" }
        val bufSize = max(minBuf * 2, sampleRate / 10 * 2) // >= 100ms buffer
        val rec = AudioRecord(
            audioSource,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufSize,
        )
        require(rec.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord không khởi tạo được với nguồn $audioSource" }
        audioRecord = rec

        // Kích hoạt bộ lọc phần cứng (Hardware DSP) nếu máy hỗ trợ
        val sid = rec.audioSessionId
        runCatching {
            if (NoiseSuppressor.isAvailable()) ns = NoiseSuppressor.create(sid)?.apply { enabled = true }
        }
        runCatching {
            if (AutomaticGainControl.isAvailable()) agc = AutomaticGainControl.create(sid)?.apply { enabled = true }
        }
        runCatching {
            if (AcousticEchoCanceler.isAvailable()) aec = AcousticEchoCanceler.create(sid)?.apply { enabled = true }
        }

        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        rec.startRecording()
        running = true

        val dsp = BoXuLyAmThanh(sampleRate, cheDoXa)
        val frameSamples = 1024
        val pcmShort = ShortArray(frameSamples)
        val pcmBytes = ByteArray(frameSamples * 2)

        worker = Thread({
            var trackIndex = -1
            var muxerStarted = false
            var totalSamples = 0L
            val info = MediaCodec.BufferInfo()
            try {
                while (running) {
                    val read = rec.read(pcmShort, 0, frameSamples)
                    if (read <= 0) continue
                    if (paused) {
                        maxAmplitude = 0
                        continue
                    }
                    maxAmplitude = dsp.xuLy(pcmShort, read)
                    ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcmShort, 0, read)
                    val byteCount = read * 2
                    val ptsUs = totalSamples * 1_000_000L / sampleRate
                    totalSamples += read

                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            inBuf.put(pcmBytes, 0, min(byteCount, inBuf.remaining()))
                            codec.queueInputBuffer(inIdx, 0, min(byteCount, inBuf.capacity()), ptsUs, 0)
                        }
                    }
                    drainCodec(codec, muxer, info, false, { trackIndex }, { trackIndex = it }, { muxerStarted }, { muxerStarted = it })
                }
                // Gửi cờ EOS để đóng tệp AAC sạch
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val ptsUs = totalSamples * 1_000_000L / sampleRate
                    codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                }
                drainCodec(codec, muxer, info, true, { trackIndex }, { trackIndex = it }, { muxerStarted }, { muxerStarted = it })
            } catch (_: Throwable) {
            } finally {
                runCatching { rec.stop() }
                runCatching { rec.release() }
                runCatching { ns?.release() }
                runCatching { agc?.release() }
                runCatching { aec?.release() }
                runCatching { codec.stop() }
                runCatching { codec.release() }
                if (muxerStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
        }, "PAOS-ProAudio").apply {
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    private fun drainCodec(
        codec: MediaCodec,
        muxer: MediaMuxer,
        info: MediaCodec.BufferInfo,
        eos: Boolean,
        getTrack: () -> Int,
        setTrack: (Int) -> Unit,
        isStarted: () -> Boolean,
        setStarted: (Boolean) -> Unit,
    ) {
        var loops = 0
        while (loops < 32) {
            loops++
            val outIdx = codec.dequeueOutputBuffer(info, if (eos) 10_000L else 0L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) return else return
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!isStarted()) {
                        setTrack(muxer.addTrack(codec.outputFormat))
                        muxer.start()
                        setStarted(true)
                    }
                }
                outIdx >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && isStarted()) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        muxer.writeSampleData(getTrack(), outBuf, info)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                }
            }
        }
    }

    fun pause() { paused = true }
    fun resume() { paused = false }

    fun stopAndRelease(): Boolean {
        running = false
        runCatching { worker?.join(3000) }
        worker = null
        audioRecord = null
        return java.io.File(outputPath).let { it.exists() && it.length() > 1024L }
    }
}

/** Chuẩn hóa câu nhận diện giọng nói tiếng Việt (bỏ lặp thừa, viết hoa đầu câu, chuyển lệnh dấu câu khi ghi chú). */
object LamSachGiongNoi {
    fun chuanHoa(raw: String, choGhiChu: Boolean = false): String {
        var t = raw.trim().replace(Regex("\\s+"), " ")
        if (t.isEmpty()) return ""
        if (choGhiChu) {
            t = t.replace(Regex("(?i)\\s*xuống dòng\\s*"), "\n")
                .replace(Regex("(?i)\\s+phẩy\\s+"), ", ")
                .replace(Regex("(?i)\\s+chấm hỏi\\b"), "?")
                .replace(Regex("(?i)\\s+chấm than\\b"), "!")
                .replace(Regex("(?i)\\s+hai chấm\\s*"), ": ")
                .replace(Regex("(?i)\\s+chấm\\s+"), ". ")
        }
        return t.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
