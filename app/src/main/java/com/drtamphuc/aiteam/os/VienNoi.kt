package com.drtamphuc.aiteam.os

/**
 * Nội dung viên nổi kiểu Dynamic Island cạnh bóng robot (thiết kế Next-Gen chặng 2).
 * Ưu tiên: đang ghi âm > việc chờ sếp duyệt > việc AI đang làm. Không có gì → null (thu về bóng tròn).
 */
object VienNoi {
    const val GHI_AM = "ghi-am"
    const val CHO_DUYET = "cho-duyet"
    const val DANG_LAM = "dang-lam"
    const val XONG = "xong"

    /** Số máy chủ báo gồm cả bài máy tự chấm; chỉ giữ việc mà mở Việc PAOS ra là thấy đang chạy. Không hỏi được thì giữ số cũ. Gọi ở luồng nền. */
    @JvmStatic
    fun demDangLam(c: android.content.Context, may: Int): Int = if (may <= 0) 0 else runCatching {
        val a = com.drtamphuc.aiteam.os.data.Api(c.applicationContext).getArray("/api/jobs?lite=1")
        demThay((0 until a.length()).map { a.getJSONObject(it) })
    }.getOrDefault(may)
    fun demThay(ds: List<org.json.JSONObject>): Int = com.drtamphuc.aiteam.os.ui.gomViec(ds).count { it.status in setOf("running", "working", "pending", "queued") }

    /** giayGhi < 0: không ghi âm. xong: tiêu đề tin kết quả vừa báo mà sếp chưa mở (rỗng = không có). */
    @JvmStatic
    @JvmOverloads
    fun loai(giayGhi: Int, choDuyet: Int, dangLam: Int, xong: String? = null): String? = when {
        giayGhi >= 0 -> GHI_AM
        choDuyet > 0 -> CHO_DUYET
        dangLam > 0 -> DANG_LAM
        !xong.isNullOrBlank() -> XONG
        else -> null
    }

    @JvmStatic
    @JvmOverloads
    fun noiDung(giayGhi: Int, tamDung: Boolean, choDuyet: Int, dangLam: Int, xong: String? = null): String? = when (loai(giayGhi, choDuyet, dangLam, xong)) {
        GHI_AM -> (if (tamDung) "❚❚  Tạm dừng " else "●  Ghi âm ") + dongHo(giayGhi) + "  ›"
        CHO_DUYET -> "✦  $choDuyet việc chờ duyệt  ›"
        DANG_LAM -> "●  Đang làm $dangLam việc  ›"
        XONG -> "✦  " + xong!!.trim().let { if (it.length > 16) it.take(15).trimEnd() + "…" else it } + " · Xem"
        else -> null
    }

    /** Tin kết quả công việc (mở Việc PAOS hoặc tệp Văn phòng) thì giữ lại thành viên "· Xem" sau khi thẻ tin tự ẩn. */
    @JvmStatic
    fun laTinKetQua(dich: String?): Boolean = dich != null && !dich.startsWith("pkg:") && ("/team" in dich || "/office" in dich)

    /** Còn việc đang diễn ra (không tính tin đã xong) mà sếp chưa vuốt thu gọn: bóng chưa được tự tắt. */
    @JvmStatic
    fun conSong(loai: String?, khoa: String, thuGon: String?): Boolean = loai != null && loai != XONG && khoa != thuGon

    /** Chạm viên mở đúng nơi: màn Ghi âm, màn Duyệt hoặc Việc PAOS. */
    @JvmStatic
    fun dich(loai: String?): String = when (loai) {
        GHI_AM -> "paos://os/record"
        CHO_DUYET -> "paos://os/duyet"
        else -> "paos://os/team"
    }

    @JvmStatic
    fun dongHo(giay: Int): String {
        val g = giay.coerceAtLeast(0)
        val h = g / 3600
        val m = (g % 3600) / 60
        val s = g % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    /** Vuốt ngang viên quá 40% bề rộng (tối thiểu 48px) thì thu về bóng tròn. */
    @JvmStatic
    fun vuotThuGon(dx: Float, beRong: Int): Boolean = kotlin.math.abs(dx) > maxOf(48f, beRong * 0.4f)
}
