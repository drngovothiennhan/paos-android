package com.drtamphuc.aiteam.os.ai

import android.content.Context
import kotlinx.coroutines.delay

/**
 * Bộ định tuyến ngay trên điện thoại (PAOS Brain V3, 0.6B): chọn nhãn chu_noi_bo/claude/codex/copilot/antigravity cho một lệnh.
 * Đo lại 22/12/2026 trên 38 câu thật: V3 đúng 24 (63%), luật máy chủ đúng 10 (26%). Vì vậy nhãn này đi kèm lệnh gửi máy chủ;
 * máy chủ vẫn áp ràng buộc cứng (y khoa, tệp, ảnh, hạn mức) lên trên. Thiếu mô hình, máy chật bộ nhớ hay quá hạn → null, máy chủ tự chọn.
 */
object OnDeviceRouter {
    data class Pick(val nhan: String, val nguon: String)

    /** Chờ tối đa trước khi gửi: lâu hơn thì người dùng thấy chậm. */
    const val HAN_GUI_MS = 1_500L
    private const val NGHI_MS = 24 * 3600_000L
    private const val TRE_LIEN = 3

    private fun prefs(c: Context) = c.getSharedPreferences("dinh_tuyen_may", Context.MODE_PRIVATE)

    internal fun nhanHopLe(raw: String?): String? = raw?.let { ModelBench.predict(it) }?.takeIf { it in ModelBench.LABELS }

    /** Máy quá chậm (trễ [TRE_LIEN] lần liền) thì nghỉ một ngày để không làm chậm từng câu. */
    internal fun nghiDen(treLien: Int, now: Long): Long = if (treLien >= TRE_LIEN) now + NGHI_MS else 0L

    /** Dùng khi gửi AI Team: chỉ hỏi nếu mô hình đã nằm sẵn trong bộ nhớ. */
    suspend fun chonNhanh(context: Context, text: String, now: Long = System.currentTimeMillis()): Pick? {
        val p = prefs(context)
        if (text.isBlank() || ModelBench.running || now < p.getLong("nghi", 0)) return null
        if (!LocalAi.dangGiu(ModelPack.PAOS)) { LocalAi.napDinhTuyen(context); return null }
        val nhan = nhanHopLe(LocalAi.dinhTuyen(text.take(600), HAN_GUI_MS))
        val tre = if (nhan == null) p.getInt("tre", 0) + 1 else 0
        val nghi = nghiDen(tre, now)
        p.edit().putInt("tre", if (nghi > 0) 0 else tre).putLong("nghi", nghi).apply()
        return nhan?.let { Pick(it, "paos") }
    }

    /** Dùng khi mất mạng và máy chưa có lite/Pro: chờ được lâu hơn, nạp mô hình nếu cần để chỉ đúng màn của PAOS. */
    suspend fun chon(context: Context, text: String): Pick? {
        if (text.isBlank() || ModelBench.running || !ModelPack.installed(context, ModelPack.PAOS)) return null
        LocalAi.napDinhTuyen(context)
        var cho = 0
        while (!LocalAi.dangGiu(ModelPack.PAOS) && cho++ < 40) delay(150)
        return nhanHopLe(LocalAi.dinhTuyen(text.take(600), 8_000L))?.let { Pick(it, "paos") }
    }
}
