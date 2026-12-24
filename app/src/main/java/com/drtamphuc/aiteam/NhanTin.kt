package com.drtamphuc.aiteam

import org.json.JSONObject

/**
 * Nhận thông báo từ máy chủ PAOS, viết lại 23/12/2026.
 *
 * Trước đây hai luồng cùng hỏi máy chủ và giữ CPU, Wi-Fi thức cả ngày nên máy ấm. Nay chỉ một vòng:
 * chờ dài một yêu cầu (tới 25 giây), xử lý xong mới hỏi tiếp, việc chờ duyệt đi kèm trong cùng vòng.
 * Lớp này không đụng Android để kiểm thử được mọi ca bằng đồng hồ giả.
 */
class NhanTin(private val m: May) {
    interface May {
        fun bayGio(): Long
        fun coPhien(): Boolean
        fun manSang(): Boolean
        /** Mốc tin đã nhận; âm là chưa từng nhận. */
        fun moc(): Long
        fun luuMoc(v: Long)
        @Throws(Exception::class) fun hoi(duong: String, choMs: Int): JSONObject
        fun hien(tin: JSONObject)
        fun duyet(ds: JSONObject)
        fun giuThuc(ms: Long)
        fun veWidget()
        fun ghiOk(luc: Long)
    }

    private var loi = 0
    private var duyetLuc = 0L

    /** Mạng vừa đổi hoặc màn hình vừa bật: quên các lần hỏng trước để hỏi lại ngay. */
    fun batDauLai() { loi = 0; duyetLuc = 0L }

    /** Chạy một vòng, trả số mili-giây nên nghỉ trước vòng sau. */
    fun motVong(): Long {
        if (m.manSang()) runCatching { m.veWidget() } // màn tắt thì không ai nhìn widget
        if (!m.coPhien()) return CHUA_DANG_NHAP_MS
        return try {
            val dau = m.bayGio()
            val moc = m.moc()
            var coTin = false
            if (moc < 0) m.luuMoc(m.hoi("/api/notify/feed?after=999999999", 20_000).optLong("last", 0L)) // lần đầu không báo lại tin cũ
            else {
                val j = m.hoi("/api/notify/feed?after=$moc&wait=$CHO_S", (CHO_S + 8) * 1000)
                val ds = j.optJSONArray("items")
                coTin = ds != null && ds.length() > 0
                m.giuThuc(if (coTin) 15_000 else 1_500) // có tin: đủ để hiện và rung; không có: đủ gửi lượt chờ kế tiếp
                var cao = maxOf(moc, j.optLong("last", moc))
                if (ds != null) for (i in 0 until ds.length()) {
                    val tin = ds.optJSONObject(i) ?: continue
                    cao = maxOf(cao, tin.optLong("id", cao))
                    // Một tin hỏng không được chặn các tin sau, cũng không được bắt máy hỏi lại mãi.
                    if (!NotifyPollService.quaCu(tin.optLong("t", 0L), m.bayGio())) runCatching { m.hien(tin) }
                }
                if (cao != moc) m.luuMoc(cao)
            }
            if (coTin || m.bayGio() - duyetLuc >= if (m.manSang()) DUYET_SANG_MS else DUYET_TAT_MS) {
                duyetLuc = m.bayGio()
                m.duyet(m.hoi("/api/cong/ds", 20_000))
            }
            loi = 0
            m.ghiOk(m.bayGio())
            // Máy chủ trả rỗng tức thì (bản cũ, hỏng cấu hình): không được quay vòng liên tục.
            if (!coTin && moc >= 0 && m.bayGio() - dau < 2_000) 5_000 else 0
        } catch (e: Exception) {
            loi++
            minOf(1_500L shl (loi - 1).coerceAtMost(6), if (m.manSang()) 15_000L else 60_000L)
        }
    }

    companion object {
        const val CHO_S = 25
        const val CHUA_DANG_NHAP_MS = 60_000L
        const val DUYET_SANG_MS = 12_000L
        const val DUYET_TAT_MS = 50_000L
    }
}
