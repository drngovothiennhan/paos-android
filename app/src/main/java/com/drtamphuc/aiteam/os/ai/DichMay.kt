package com.drtamphuc.aiteam.os.ai

import com.drtamphuc.aiteam.os.ui.SuaChu
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Dịch ngay trên máy: không cần khóa AI, không gửi chữ đi đâu. Lần đầu mỗi thứ tiếng tải một gói khoảng 30 MB. */
object DichMay {
    val TEN = linkedMapOf("vi" to "Tiếng Việt", "en" to "Tiếng Anh", "zh" to "Tiếng Trung", "ja" to "Tiếng Nhật", "ko" to "Tiếng Hàn", "fr" to "Tiếng Pháp")

    /** Đoán thứ tiếng bằng mặt chữ. */
    fun doan(s: String): String {
        val kana = s.count { it in '\u3040'..'\u30ff' }; val hangul = s.count { it in '\uac00'..'\ud7af' }; val han = s.count { it in '\u4e00'..'\u9fff' }
        val chu = s.count { it.isLetter() }.coerceAtLeast(1)
        return when {
            hangul * 4 > chu -> "ko"
            kana * 6 > chu -> "ja"
            (han + kana) * 4 > chu -> "zh"
            SuaChu.laTiengViet(s) -> "vi"
            else -> "en"
        }
    }

    /** Số, giờ, mã, một hai ký tự: dịch chỉ làm rối. */
    fun canDich(s: String): Boolean = s.count { it.isLetter() } >= 2 && !Regex("""(?i)\S+@\S+|https?://\S+|[\w.-]+\.(com|vn|net|org)\S*""").matches(s.trim())

    private val DAU_VIET = Regex("(?i)[ăâđêôơưạảãàáấầẩẫậắằẳẵặẹẻẽèéếềểễệỉịĩìíọỏõòóốồổỗộớờởỡợụủũùúứừửữựỳỵỷỹý]")
    /** Khối chữ đã đúng tiếng đích chưa. Tiêu đề ngắn như "Weekly study plan" không có từ nối nên phải nhìn dấu tiếng Việt, không đoán. */
    fun dungTieng(s: String, sang: String) = if (sang == "vi") DAU_VIET.containsMatchIn(s) && doan(s) == "vi" else doan(s) == sang

    /** Tải sẵn gói dịch khi có Wi-Fi để lần đầu bấm Dịch là có ngay. Không dùng dữ liệu di động. */
    fun napSan(ds: List<String>) = ds.forEach { m -> runCatching { RemoteModelManager.getInstance().download(goi(m), DownloadConditions.Builder().requireWifi().build()) } }

    /** Cụm từ ngành y mà máy dịch hay dịch sang nghĩa thường; chỉ thay khi bản gốc đúng là cụm đó. */
    private val THUAT_NGU = listOf(
        Triple("case report", listOf("báo cáo vụ án", "báo cáo trường hợp"), "báo cáo ca bệnh"),
        Triple("case study", listOf("nghiên cứu vụ án"), "nghiên cứu ca bệnh"),
        Triple("chief complaint", listOf("khiếu nại chính", "khiếu nại trưởng", "đơn khiếu nại chính"), "lý do vào viện"),
        Triple("physical examination", listOf("kiểm tra thể chất", "kiểm tra vật lý"), "khám lâm sàng"),
        Triple("physical exam", listOf("kiểm tra thể chất", "kiểm tra vật lý", "bài kiểm tra thể chất"), "khám lâm sàng"),
        Triple("clinical trial", listOf("thử nghiệm phòng khám"), "thử nghiệm lâm sàng"),
        Triple("ward round", listOf("vòng phường", "vòng khu phố"), "đi buồng bệnh"),
    )
    fun chinhY(goc: String, dich: String): String {
        val g = goc.lowercase(); var ra = dich
        for ((en, sai, dung) in THUAT_NGU) if (en in g) for (s in sai) ra = Regex(Regex.escape(s), RegexOption.IGNORE_CASE).replace(ra) { m -> if (m.value.first().isUpperCase()) dung.replaceFirstChar(Char::uppercase) else dung }
        return ra
    }

    private fun goi(m: String) = TranslateRemoteModel.Builder(m).build()

    suspend fun daCo(m: String): Boolean = withContext(Dispatchers.IO) { runCatching { Tasks.await(RemoteModelManager.getInstance().isModelDownloaded(goi(m)), 5, TimeUnit.SECONDS) }.getOrDefault(false) }

    /** Dịch từng đoạn, giữ đúng thứ tự. [taiGoi] được gọi khi phải tải gói ngôn ngữ lần đầu. */
    suspend fun dich(ds: List<String>, tu: String, sang: String, taiGoi: () -> Unit = {}): List<String> {
        if (tu == sang || ds.isEmpty()) return ds
        if (!daCo(tu) || !daCo(sang)) taiGoi()
        return withContext(Dispatchers.IO) {
            val may = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(tu).setTargetLanguage(sang).build())
            try {
                try { Tasks.await(may.downloadModelIfNeeded(DownloadConditions.Builder().build()), 120, TimeUnit.SECONDS) }
                catch (e: Exception) { error("Chưa tải được gói dịch ${TEN[tu] ?: tu}. Cần có mạng ở lần đầu, sau đó dịch được cả khi mất mạng.") }
                ds.map { d -> if (!canDich(d)) d else runCatching { chinhY(d, Tasks.await(may.translate(d), 20, TimeUnit.SECONDS)) }.getOrDefault(d) }
            } finally { may.close() }
        }
    }
}
