package com.drtamphuc.aiteam.os.ai

import android.os.Build
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import kotlinx.coroutines.launch
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * AI hệ thống: Gemini Nano do Android (AICore) cài và chạy trên NPU, gọi qua ML Kit Prompt API.
 * App không tải mô hình; máy không hỗ trợ thì trả [Status.UNAVAILABLE].
 */
object SystemAi {
    enum class Status { AVAILABLE, DOWNLOADING, DOWNLOADABLE, UNAVAILABLE }

    private var client: GenerativeModel? = null

    private fun model(): GenerativeModel = client ?: Generation.getClient().also { client = it }

    suspend fun status(): Status {
        if (Build.VERSION.SDK_INT < 26) return Status.UNAVAILABLE
        return runCatching {
            when (model().checkStatus()) {
                FeatureStatus.AVAILABLE -> Status.AVAILABLE
                FeatureStatus.DOWNLOADING -> Status.DOWNLOADING
                FeatureStatus.DOWNLOADABLE -> Status.DOWNLOADABLE
                else -> Status.UNAVAILABLE
            }
        }.getOrDefault(Status.UNAVAILABLE)
    }

    /** Tên bản Nano máy đang có, vd "gemini-nano-v4". */
    suspend fun name(): String? = runCatching { model().getBaseModelName() }.getOrNull()

    /** Tiến độ tải Nano cho giao diện: null = chưa tải lần nào trong phiên này. */
    data class Progress(val done: Long, val total: Long, val finished: Boolean = false, val error: String? = null)

    val progress = kotlinx.coroutines.flow.MutableStateFlow<Progress?>(null)
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
    private var job: kotlinx.coroutines.Job? = null

    /**
     * Nhờ Android tải Nano. download() của ML Kit trả về luồng: phải theo dõi (collect) thì mới tải thật;
     * bản trước chỉ gọi mà không theo dõi nên bấm không có gì xảy ra. Chạy ở tầng app để rời màn vẫn tải tiếp.
     */
    fun requestDownload() {
        if (job?.isActive == true) return
        progress.value = Progress(0, 0)
        job = scope.launch {
            var total = 0L
            runCatching {
                model().download().collect { st ->
                    when (st) {
                        is DownloadStatus.DownloadStarted -> { total = st.bytesToDownload; progress.value = Progress(0, total) }
                        is DownloadStatus.DownloadProgress -> progress.value = Progress(st.totalBytesDownloaded, total)
                        is DownloadStatus.DownloadCompleted -> progress.value = Progress(total, total, finished = true)
                        is DownloadStatus.DownloadFailed -> progress.value = Progress(0, total, error = st.e.message ?: "Android chưa tải được Gemini Nano")
                    }
                }
            }.onFailure { progress.value = Progress(0, total, error = it.message ?: "Android chưa tải được Gemini Nano") }
        }
    }

    suspend fun ask(text: String, system: String): Flow<String> {
        val m = model()
        val withSystem = runCatching { m.isSystemPromptAvailable() }.getOrDefault(false)
        val request = if (withSystem) generateContentRequest(SystemInstruction(system), TextPart(text)) {}
        else generateContentRequest(TextPart("$system\n\n$text")) {}
        val sb = StringBuilder()
        return m.generateContentStream(request).map { r ->
            sb.append(r.candidates.firstOrNull()?.text.orEmpty())
            sb.toString()
        }
    }

    fun release() {
        runCatching { client?.close() }
        client = null
    }
}
