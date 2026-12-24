package com.drtamphuc.aiteam.os.ai

import com.drtamphuc.aiteam.os.brain.TroLyBrain
import com.drtamphuc.aiteam.os.brain.ViecNhe

/**
 * Tự chọn giữa hai mô hình trên máy (sếp duyệt 22/12/2026):
 * BRAIN (PAOS Brain lite, 1.7B) cho lệnh ngắn, điều khiển app, ghi chú, việc, lịch, định tuyến; PRO (PAOS Brain Pro, Gemma 4 E2B) cho tri thức mở và văn bản dài.
 * Phần thuần, không dùng Android, để kiểm thử.
 */
object ChonNao {
    enum class Nao { BRAIN, PRO }

    private const val CAU_DAI = 160

    fun chon(q: String, coBrain: Boolean, coPro: Boolean, tay: Nao? = null, coTep: Boolean = false, motNao: Boolean = false): Nao? {
        if (tay == Nao.BRAIN && coBrain) return Nao.BRAIN
        if (tay == Nao.PRO && coPro) return Nao.PRO
        // PAOS A.I. đã học cả lệnh lẫn việc chữ: một bộ não trả lời hết cho nhất quán.
        if (motNao && coPro) return Nao.PRO
        if (!coBrain || !coPro) return if (coBrain) Nao.BRAIN else if (coPro) Nao.PRO else null
        // Kê đơn/chẩn đoán: BRAIN đã huấn luyện từ chối đúng cách, không đẩy sang mô hình trả lời tự do.
        if (TroLyBrain.laKeDonHoacChanDoan(q)) return Nao.BRAIN
        if (coTep || TroLyBrain.laTomTat(q) || TroLyBrain.laSoanNhap(q)) return Nao.PRO
        if (TroLyBrain.laLenhRaRa(q) && q.length <= CAU_DAI) return Nao.BRAIN
        return if (q.length > CAU_DAI || PhanLuong.canTriTue(q) || TroLyBrain.hoiKienThuc(q)) Nao.PRO else Nao.BRAIN
    }

    /** BRAIN trả @@GIAO mà không giao đi được (mất mạng, AI Team bận, chưa nối): PRO làm thay, trừ câu kê đơn/chẩn đoán. */
    fun lamThay(q: String, traLoi: String, dang: Nao, coPro: Boolean, giaoDuoc: Boolean): Boolean =
        dang == Nao.BRAIN && coPro && !giaoDuoc && ViecNhe.laGiao(traLoi) && !TroLyBrain.laKeDonHoacChanDoan(q)
}
