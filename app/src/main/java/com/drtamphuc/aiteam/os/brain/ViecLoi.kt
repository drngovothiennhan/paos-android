package com.drtamphuc.aiteam.os.brain

import java.text.Normalizer

/**
 * Vòng đời việc giao AI Team phía app (Kế hoạch 2.35.2, Giai đoạn 1).
 * - Khoá chống trùng gửi kèm mỗi lệnh: bấm Gửi hai lần hoặc gửi lại sau mất mạng chỉ tạo một việc trên máy chủ.
 * - Nhận ra câu hỏi tiến độ ("việc tôi vừa giao đến đâu rồi", "PAOS đang làm gì") và lệnh tạm dừng / chạy tiếp.
 * - Dựng câu trả lời tiến độ từ /api/jobs/tien-do, không gọi AI.
 */
object ViecLoi {
    // Đ/đ không tách dấu khi NFD: phải đổi tay, nếu không "đến đâu", "đổi hạn" có dấu không khớp luật.
    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D')
        .replace('đ', 'd').replace('Đ', 'D').lowercase().trim()

    /** Cùng lệnh, cùng cuộc, trong cùng một phút → cùng khoá. */
    fun khoaGui(lenh: String, cuoc: String?, now: Long = System.currentTimeMillis()): String =
        "tl-" + Integer.toHexString((lenh.trim() + "|" + (cuoc ?: "")).hashCode()) + "-" + (now / 60_000L).toString(36)

    private val HOI_GON = Regex("^(em |paos )?(dang )?(lam )?(den|toi) dau( roi)?( em| vay| the)?\\W*$|^(xong chua|sao roi|the nao roi)( em| vay)?\\W*$")
    private val TIEN_DO = Regex("((viec|vu) .*(vua giao|hom qua|dang lam|den dau|toi dau|xong chua|the nao roi))|(paos|em|ai team|doi) (dang|con) lam gi|tien do( viec)?|dang lam den dau")
    // C01: "sửa/đổi việc vừa giao…" là lệnh sửa gửi AI Team, không phải câu hỏi tiến độ.
    private val SUA_VIEC = Regex("^(?:(?:anh|em|hay|giup)\\s+)*(sua|doi|thay|chinh|cap nhat|bo sung|them vao|huy|xoa|dung)\\b")
    fun hoiTienDo(q: String) = fold(q.lowercase()).let { (TIEN_DO.containsMatchIn(it) || HOI_GON.matches(it)) && !SUA_VIEC.containsMatchIn(it) }
    fun hoiHomQua(q: String) = Regex("\\bhom qua\\b").containsMatchIn(fold(q))
    /** D01: lời dặn nhớ lâu dài / sở thích → AI Team (@@LAUDAI), không ghi chú trên máy. */
    fun laGhiNhoSoThich(q: String): Boolean = fold(q.lowercase()).let { f ->
        Regex("^(?:(?:hay|giup|anh|em)\\s+)*(ghi nho|nho giup|nho lau dai|luon nho)\\b").containsMatchIn(f) && Regex("\\b(so thich|lau dai|tu nay|ve sau|mai mai|luon)\\b").containsMatchIn(f) }
    fun laTamDung(q: String) = Regex("^(tam dung|tam ngung|dung tam|pause)( (viec|lai|di|nay))*\\W*$").matches(fold(q))
    fun laChayTiep(q: String) = Regex("^(chay tiep|lam tiep|tiep tuc)( (viec|di|nhe|lai))*\\W*$").matches(fold(q))
    // C10: lệnh hủy việc đang chạy trên AI Team (không nhầm sang hủy tài khoản / hủy lịch).
    fun laHuyViec(q: String) = Regex("^(?:(?:hay|giup|anh|em)\\s+)*(huy|ngung|dung|bo|cancel)\\s+(viec|tac vu|lenh)(?:\\s+(nay|nay di|di|vua giao|dang chay|dang lam|giup anh|giup toi))*\\W*$").matches(fold(q))

    /** C06: nhận diện lỗi mất kết nối mạng để hiện thông báo tiếng Việt thân thiện, không lộ chuỗi Java thô. */
    fun laLoiMang(t: Throwable?): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur is java.net.UnknownHostException || cur is java.net.ConnectException ||
                cur is java.net.SocketTimeoutException || cur is java.net.NoRouteToHostException ||
                cur is java.net.SocketException) return true
            val m = cur.message?.lowercase() ?: ""
            if (m.contains("unable to resolve host") || m.contains("failed to connect") || m.contains("network is unreachable")) return true
            cur = cur.cause; depth++
        }
        return false
    }

    fun loiMangThanThien(t: Throwable?, choKetQua: Boolean = false): String =
        if (laLoiMang(t)) {
            if (choKetQua) "Đang mất mạng — có mạng lại em tự cập nhật kết quả ngay."
            else "Đang mất mạng, chưa kết nối được AI Team."
        } else (t?.message?.takeIf { it.isNotBlank() }?.take(120) ?: "Không kết nối được máy chủ.")

    data class TienDo(
        val lenh: String, val nhan: String, val soBuoc: Int, val soXong: Int,
        val buocCuoiXong: String, val dangCho: String, val tep: List<String>,
    )

    /** Tên việc gọn cho câu trả lời: một dòng, cắt ở ranh giới từ, bỏ dấu ngoặc/phẩy treo ở cuối, thêm "…". */
    fun tenGon(lenh: String, toiDa: Int = 70): String {
        val mot = lenh.replace(Regex("\\s+"), " ").trim()
        if (mot.length <= toiDa) return mot
        val cat = mot.take(toiDa).substringBeforeLast(' ').ifBlank { mot.take(toiDa) }
        return cat.trimEnd(' ', ',', ';', ':', '(', '[', '-', '&') + "…"
    }

    fun traLoiTienDo(ds: List<TienDo>): String {
        if (ds.isEmpty()) return "Chưa có việc nào giao AI Team gần đây."
        fun mot(t: TienDo): String {
            val p = mutableListOf("«${tenGon(t.lenh)}»: ${t.nhan}.")
            if (t.soBuoc > 1) p += "Xong ${t.soXong}/${t.soBuoc} bước" + (if (t.buocCuoiXong.isNotBlank()) " (bước cuối xong: ${t.buocCuoiXong})." else ".")
            if (t.dangCho.isNotBlank()) p += t.dangCho
            if (t.tep.isNotEmpty()) p += "Tệp: " + t.tep.take(3).joinToString(", ")
            return p.joinToString(" ")
        }
        val dau = "Việc gần nhất " + mot(ds[0])
        val con = ds.drop(1).take(2)
        return if (con.isEmpty()) dau else dau + "\n\nTrước đó:\n" + con.joinToString("\n") { "• " + mot(it) }
    }

    /**
     * Chống treo (20/12): mỗi lượt có hạn từng chặng App → Máy chủ → AI Team → Sếp. Quá hạn thì nói thật đang kẹt ở đâu và cho gửi lại,
     * không quay "PAOS đang thực hiện…" mãi. Chờ có lý do (duyệt, hạn mức, tạm dừng, chờ mạng) không tính là treo.
     */
    data class TinhTrang(val nhan: String, val treo: Boolean)
    const val HAN_GUI_MS = 15_000L
    const val HAN_GUI_TREO_MS = 60_000L
    const val HAN_IM_LANG_MS = 120_000L
    fun thoiLuong(ms: Long): String { val g = (ms / 1000).coerceAtLeast(0); return if (g < 60) "$g giây" else "${g / 60} phút" + (if (g % 60 > 0) " ${g % 60} giây" else "") }
    fun tinhTrangLuot(status: String, trangThai: String, phase: String, lyDo: String, batDau: Long, nhipAt: Long, hanChot: Long, now: Long): TinhTrang {
        val tuoi = (now - batDau).coerceAtLeast(0)
        if (status == "sending") return when {
            tuoi >= HAN_GUI_TREO_MS -> TinhTrang("Chưa gửi được tới AI Team sau ${thoiLuong(tuoi)}. Lệnh vẫn giữ nguyên, anh bấm Gửi lại.", true)
            tuoi >= HAN_GUI_MS -> TinhTrang("Đang gửi tới AI Team… (${thoiLuong(tuoi)})", false)
            else -> TinhTrang("Đang gửi…", false)
        }
        if (status == "await") return TinhTrang(lyDo.ifBlank { "Chờ Sếp duyệt" }, false)
        val t = fold(trangThai.lowercase())
        if (listOf("cho han muc", "tam dung", "cho sep", "cho mang").any { t.contains(it) }) return TinhTrang(lyDo.ifBlank { trangThai }, false)
        val imLang = now - maxOf(nhipAt, batDau)
        if ((hanChot > 0 && now > hanChot + 30_000) || imLang > HAN_IM_LANG_MS)
            return TinhTrang("AI Team chưa phản hồi sau ${thoiLuong(imLang)}" + (if (lyDo.isNotBlank()) " ($lyDo)" else "") + ". Anh bấm Gửi lại hoặc nhờ AI khác.", true)
        return TinhTrang(phase.ifBlank { "PAOS đang thực hiện…" } + " · " + thoiLuong(tuoi), false)
    }

    /** Lượt do app tự trả lời (Brain, hướng dẫn, tiến độ, chờ mạng…): máy chủ không có, khi đồng bộ phải giữ lại đúng chỗ. */
    val TIEN_TO_MAY = listOf("brain-", "chomang-", "huongdan-", "khoa-", "tiendo-")
    fun laLuotMay(id: String) = TIEN_TO_MAY.any { id.startsWith(it) }

    /**
     * Lượt đã gửi nhưng nằm ở luồng khác luồng đang theo dõi. Hỏi tiếp sau một việc chạy song song thì máy chủ xếp câu hỏi vào luồng
     * của việc đó, nên mã việc không phải mã luồng: phải hỏi máy chủ việc nằm ở luồng nào. Đo 22/12: đã xong 49 giây mà app báo chưa gửi được.
     */
    fun <T> nhatLuotLac(lac: List<String>, id: (T) -> String, doc: (String) -> List<T>, luongCua: (String) -> String): List<T> {
        val daDoc = HashMap<String, List<T>>()
        fun lay(luong: String) = daDoc.getOrPut(luong) { runCatching { doc(luong) }.getOrDefault(emptyList()) }
        return lac.mapNotNull { m ->
            lay(m).firstOrNull { id(it) == m }
                ?: runCatching { luongCua(m) }.getOrNull()?.takeIf { it.isNotBlank() && it != m }?.let { l -> lay(l).firstOrNull { id(it) == m } }
        }
    }

    /** Ghép danh sách máy chủ vừa đọc (moi) với danh sách đang hiện (cu): lượt của app chen lại sau lượt máy chủ đứng trước nó. */
    fun <T> ghepLuot(cu: List<T>, moi: List<T>, giu: (T) -> Boolean = { false }, id: (T) -> String): List<T> {
        val idMoi = moi.map(id).toSet()
        val out = moi.toMutableList()
        var truoc: String? = null
        val chen = mutableListOf<Pair<String?, T>>()
        for (t in cu) {
            val k = id(t)
            if ((laLuotMay(k) || giu(t)) && k !in idMoi) chen += truoc to t else if (k in idMoi) truoc = k
        }
        for ((sau, t) in chen) {
            val viTri = if (sau == null) 0 else out.indexOfFirst { id(it) == sau } + 1
            // Sau lượt máy chủ đó có thể đã có lượt máy chen trước: đặt cuối cụm lượt máy để giữ thứ tự cũ.
            var p = if (viTri <= 0 && sau != null) out.size else viTri
            while (p < out.size && laLuotMay(id(out[p]))) p++
            out.add(p, t)
        }
        return out
    }
}
