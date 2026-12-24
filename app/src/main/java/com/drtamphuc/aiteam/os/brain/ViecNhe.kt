package com.drtamphuc.aiteam.os.brain

import java.text.Normalizer

/**
 * Việc nhẹ của AI trên máy: xếp thông báo, gom việc để nhắc, ghép thói quen vào ngữ cảnh.
 * Việc cần trí tuệ (soạn, tóm tắt, giải thích, chuyên môn) PAOS Brain không tự làm mà trả @@GIAO để app chuyển AI Team.
 * Khuôn các khối chữ dưới đây trùng với tools/xuat-du-lieu-brain.js (mục 17): đổi ở đây phải đổi ở đó.
 */
object ViecNhe {
    const val GIAO = "@@GIAO"
    fun laGiao(tra: String) = tra.trimStart().startsWith(GIAO)

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd').replace('Đ', 'D').lowercase()

    private val GAP = Regex("\\b(han chot|het han|den han|qua han|hop|khan|gap|lich truc|so y te|phong giao vu|nha truong|bao mat|dang nhap la|ma xac nhan|otp|canh bao|thanh toan|hoc phi|nop)\\b")
    private val NGUOI = Regex("\\b(zalo|messenger|tin nhan|sms|dien thoai|goi nho|cuoc goi|gmail|email)\\b")
    /** Người khác tương tác trực tiếp với mình (bình luận bài của mình, gắn thẻ, nhắc tên, trả lời, gọi). */
    private val TUONG_TAC = Regex("\\b(binh luan ve|gan the ban|nhac den ban|nhac ten ban|tra loi (ban|binh luan)|da gui cho ban|moi ban|loi moi ket ban|cuoc goi nho|goi nho)\\b")
    /** Bảng tin: bạn bè vừa đăng, khoảnh khắc, thả cảm xúc — không cần xem trước dù đến từ Zalo/Messenger (ca thật 20/12). */
    private val BANG_TIN = Regex("\\b(vua dang|da dang|khoanh khac moi|vao nhat ky|bay to cam xuc|da thich|tha tim|cap nhat anh|story moi|dang truc tiep)\\b")
    private val RAC = Regex("\\b(khuyen mai|giam gia|uu dai|quang cao|sale|voucher|livestream|flash sale|qua tang|mien phi ship|deal)\\b")

    /** Điểm ưu tiên một thông báo: việc gấp > tin người gửi > thường > quảng cáo; cộng thêm thói quen bấm nguồn đó (0–3). */
    fun diem(nguon: String, tieu: String, noiDung: String, trongSo: Map<String, Int> = emptyMap()): Int {
        val f = fold("$tieu $noiDung")
        var d = 0
        if (GAP.containsMatchIn(f)) d += 5
        val bangTin = BANG_TIN.containsMatchIn(f)
        if (NGUOI.containsMatchIn(fold(nguon)) && !bangTin) d += 3
        if (TUONG_TAC.containsMatchIn(f)) d += 2
        if (bangTin) d -= 3
        if (RAC.containsMatchIn(f)) d -= 4
        return d + (trongSo[nguon] ?: 0).coerceIn(0, 3)
    }

    /** Xếp danh sách (mới nhất trước khi bằng điểm). */
    fun <T> xep(ds: List<T>, trongSo: Map<String, Int>, nguon: (T) -> String, tieu: (T) -> String, noiDung: (T) -> String, luc: (T) -> Long): List<T> =
        ds.sortedWith(compareByDescending<T> { diem(nguon(it), tieu(it), noiDung(it), trongSo) }.thenByDescending(luc))

    data class Tin(val nguon: String, val gio: String, val tieu: String, val noiDung: String)

    fun khoiThongBao(ds: List<Tin>): String = "Thông báo mới:\n" + ds.take(8).mapIndexed { i, t ->
        "${i + 1}. [${t.nguon} ${t.gio}] ${t.tieu}" + (if (t.noiDung.isNotBlank()) " — ${rutGon(t.noiDung.replace('\n', ' '), 90)}" else "")
    }.joinToString("\n")

    /** (tiêu đề, hạn yyyy-mm-dd hoặc rỗng) */
    fun khoiViec(ds: List<Pair<String, String>>): String = "Việc đang mở:\n" + ds.take(8).joinToString("\n") { (t, h) ->
        "- $t (" + (if (h.isBlank()) "không hạn" else "hạn ${h.take(10)}") + ")"
    }

    fun khoiThoiQuen(tomTat: String): String = "Thói quen ghi nhận: $tomTat"

    /** Câu hỏi về thông báo / nhắc việc / thói quen: Brain tự trả bằng các khối trên, không cần AI Team. */
    fun hoiThongBao(q: String) = !Regex("\\btin (moi (hom nay|trong ngay|nhat)|tuc)\\b").containsMatchIn(fold(q)) && Regex("\\b(thong bao|tin nhan|tin moi|noti)\\b").containsMatchIn(fold(q))
    fun hoiNhacViec(q: String) = Regex("\\b(nhac (toi|em|minh|anh|chi)? ?viec|viec (gi|nao)|can lam gi|viec hom nay|uu tien (gi|viec)|lam gi truoc)\\b").containsMatchIn(fold(q))
    fun hoiThoiQuen(q: String) = Regex("\\b(thoi quen|hay dung|hay mo|hay hoi|gio nao (toi|minh) hay)\\b").containsMatchIn(fold(q))

    // ── Trả lời thẳng khi đang nối AI Team (không gọi mô hình, không gửi đi): xếp thông báo, việc nào làm trước ──
    private val SOAN = Regex("\\b(soan|viet|gui|lap(?! lai)|tao|dang (bai|tin|len|anh|video|status|facebook)|bat|tat(?! ca)|cai dat|khong nhan)\\b")

    // ── Hỏi sổ việc: "việc nào đang quá hạn", "học phí HK2 đóng chưa" → trả lời từ sổ trên máy, cùng một đáp án mọi lần ──
    private val QUA_HAN = Regex("\\b(qua|tre) han\\b")
    private val DEN_HAN = Regex("\\b(den|toi|sap het) han\\b")
    private val VIEC_SAP = Regex("^(cac |nhung )?viec (sap|gan) (den|toi|het) han$")
    private val HOI = Regex("\\b(gi|nao|khong|chua|may|bao nhieu|xem|liet ke|danh sach)\\b|^(viec )?(dang )?(qua|tre) han$|\\?")
    private val DA_LAM = Regex("^(.*\\b(dong|nop)\\b.*?) (chua|chua nhi|chua vay|hay chua)$")
    private val BO_TU = "da dong nop tien roi chua hay toi minh em anh sep cho co la thi cai viec hoc ky nay vay nhi xong duoc bai xem".split(' ').toSet()
    private fun cauGon(q: String) = fold(q).replace(Regex("[^a-z0-9? ]"), " ").replace(Regex("\\s+"), " ").trim()

    fun laHoiSoViec(q: String): Boolean {
        val f = cauGon(q)
        if (f.length > 90 || SOAN.containsMatchIn(f) || Regex("\\b(la gi|the nao|vi sao|tai sao|bao cao|phat|quy dinh)\\b").containsMatchIn(f)) return false
        if (VIEC_SAP.matches(f)) return true
        if (DA_LAM.matches(f.trimEnd('?', ' '))) return !Regex("\\b(dong (cua|bang|goi|vai|phim|tien loi)|nop phat)\\b").containsMatchIn(f)
        return (QUA_HAN.containsMatchIn(f) || DEN_HAN.containsMatchIn(f)) && HOI.containsMatchIn(f)
    }

    fun traLoiSoViec(q: String, mo: List<Pair<String, String>>, xong: List<String>, nay: java.time.LocalDate): String {
        val f = cauGon(q).trimEnd('?', ' ')
        fun ngay(h: String) = runCatching { java.time.LocalDate.parse(h.take(10)) }.getOrNull()
        DA_LAM.find(f)?.let { m ->
            val goc = m.groupValues[1]
            val tu = goc.split(' ').filter { it.isNotBlank() && it !in BO_TU }.ifEmpty { goc.split(' ').filter { it !in setOf("da", "toi", "minh", "em", "anh", "sep") } }
            // "HK2" và "học kỳ 2" là một.
            fun ch(s: String) = cauGon(s).replace(Regex("\\bhoc (ky|ki) (\\d)"), "hk$2").split(' ').toSet()
            fun khop(t: String) = ch(t).let { x -> tu.count { it in x } * 3 >= tu.size * 2 }
            mo.filter { khop(it.first) }.takeIf { it.isNotEmpty() }?.let { ds ->
                return "Chưa đánh dấu xong trong sổ việc:\n" + ds.take(4).joinToString("\n") { (t, h) -> "- $t" + nhanHan(h, nay) } + "\nNếu đã làm rồi, nói “xong việc ${ds[0].first}” để em đóng lại."
            }
            xong.firstOrNull { khop(it) }?.let { return "Rồi. “$it” đã được đánh dấu xong trong sổ việc." }
            return "Sổ việc không còn mục nào đang mở về chuyện này. Nếu chưa làm, nói “nhắc tôi …” kèm ngày để em theo dõi."
        }
        if (QUA_HAN.containsMatchIn(f)) {
            val ds = mo.filter { ngay(it.second)?.isBefore(nay) == true }.sortedBy { it.second }
            return if (ds.isEmpty()) "Không có việc nào quá hạn." + (mo.filter { ngay(it.second) != null }.minByOrNull { it.second }?.let { " Việc gần nhất: ${it.first}${nhanHan(it.second, nay)}." } ?: "")
            else "Có ${ds.size} việc quá hạn:\n" + ds.take(10).joinToString("\n") { (t, h) -> "- $t" + nhanHan(h, nay) }
        }
        return traLoiViec(mo, nay)
    }
    private fun nhanHan(h: String, nay: java.time.LocalDate): String {
        val d = runCatching { java.time.LocalDate.parse(h.take(10)) }.getOrNull() ?: return ""
        return if (d.isBefore(nay)) " (quá hạn ${java.time.temporal.ChronoUnit.DAYS.between(d, nay)} ngày)" else " (hạn ${hanDep(h, nay)})"
    }

    /** "Hôm nay tôi cần làm gì": người hỏi muốn cả ngày của mình, không chỉ sổ việc. */
    fun hoiCaNgay(q: String): Boolean = cauGon(q).let { Regex("\\bhom nay\\b").containsMatchIn(it) && Regex("\\b(lam gi|viec gi|co gi|nhung gi)\\b").containsMatchIn(it) }

    /** "Tóm tắt các việc tuần này", "tuần sau có gì": cần cả việc lẫn lịch. "Tuần này làm được gì" là báo cáo, không thuộc đây. */
    fun laHoiViecTuan(q: String): Boolean = cauGon(q).let { t -> t.length <= 80 && Regex("\\btuan (nay|sau|toi)\\b").containsMatchIn(t) && !laHoiBaoCaoTuan(q) && !SOAN.containsMatchIn(t.replace("tom tat", "")) && // "tóm tắt" không phải lệnh "tắt"
        Regex("\\b((cac|nhung|co|con|xem|tom tat|liet ke) (cong )?viec|viec (gi|nao|can lam)|can lam gi|phai lam gi|co gi)\\b|^(cong )?viec tuan (nay|sau|toi)$").containsMatchIn(t) }

    /** [ngay]: từng ngày kèm các dòng lịch; [mo]: việc đang mở. Chỉ nêu việc có hạn trong khoảng, việc quá hạn và việc chưa đặt hạn. */
    fun traLoiTuan(ngay: List<Pair<java.time.LocalDate, List<String>>>, mo: List<Pair<String, String>>, homNay: java.time.LocalDate): String {
        if (ngay.isEmpty()) return traLoiViec(mo, homNay)
        fun han(h: String) = runCatching { java.time.LocalDate.parse(h.take(10)) }.getOrNull()
        fun ten(d: java.time.LocalDate) = (if (d == homNay) "Hôm nay" else if (d == homNay.plusDays(1)) "Ngày mai" else if (d.dayOfWeek.value == 7) "Chủ nhật" else "Thứ ${d.dayOfWeek.value + 1}") + " ${d.dayOfMonth}/${d.monthValue}"
        val khoi = ngay.mapNotNull { (d, lich) ->
            val dong = lich + mo.filter { han(it.second) == d }.map { "Việc: ${it.first}" }
            if (dong.isEmpty()) null else ten(d) + ":\n" + dong.joinToString("\n") { "- $it" } }
        val tre = mo.filter { han(it.second)?.isBefore(homNay) == true }
        val khongHan = mo.filter { han(it.second) == null }
        return buildList {
            if (tre.isNotEmpty()) add("Quá hạn, nên xử lý trước:\n" + tre.joinToString("\n") { "- ${it.first}" })
            if (khoi.isEmpty()) add("Từ ${ngay.first().first.let { "${it.dayOfMonth}/${it.monthValue}" }} đến ${ngay.last().first.let { "${it.dayOfMonth}/${it.monthValue}" }}: chưa có lịch hay việc nào có hạn.") else addAll(khoi)
            if (khongHan.isNotEmpty()) add("Chưa đặt hạn:\n" + khongHan.take(5).joinToString("\n") { "- ${it.first}" } + if (khongHan.size > 5) "\n- và ${khongHan.size - 5} việc khác" else "")
        }.joinToString("\n\n")
    }

    /** Ghép lịch học và ngày hẹn đã lưu vào câu trả lời về sổ việc. */
    fun traLoiNgay(viec: String, hocNay: List<String>, hocMai: List<String>, daLuu: List<String>): String = buildString {
        if (hocNay.isNotEmpty()) append("Lịch hôm nay:\n" + hocNay.joinToString("\n") { "- $it" } + "\n\n")
        append(if (viec.startsWith("Không có việc nào")) "Sổ việc đang trống, không có hạn nào phải lo." else viec)
        if (hocMai.isNotEmpty()) append("\n\nNgày mai, nên xem trước:\n" + hocMai.joinToString("\n") { "- $it" })
        if (daLuu.isNotEmpty()) append("\n\nNgày hẹn trong những gì đã lưu:\n" + daLuu.joinToString("\n") { "- $it" })
    }

    /** Gõ không dấu dễ bị hiểu nhầm: "dang bang" là "dạng bảng", không phải "đang bằng". */
    fun chuanCau(q: String): String = q.replace(Regex("\\bdang bang\\b", RegexOption.IGNORE_CASE), "dạng bảng")
    /** Muốn xem/xếp thông báo đang có (không phải soạn thông báo, không phải bật/tắt thông báo). */
    fun laXemThongBao(q: String) = hoiThongBao(q) && !SOAN.containsMatchIn(fold(q))
    /** Hỏi việc nào cần làm / làm trước. */
    /** "Tuần này anh làm được gì / báo cáo tuần": số liệu đếm trên máy (BaoCaoTuan), trả ngay, không gửi đi. */
    fun laHoiBaoCaoTuan(q: String): Boolean { val f = fold(q.lowercase()); return Regex("\\b(tuan nay|trong tuan|bao cao tuan|tong ket tuan)\\b").containsMatchIn(f) &&
        Regex("\\b(lam duoc|duoc gi|bao cao|tong ket|the nao|ra sao|nang suat|da lam)\\b").containsMatchIn(f) && !SOAN.containsMatchIn(f) && !Regex("\\blich\\b").containsMatchIn(f) }

    /** Đang than mệt, lo, chán: cần người nghe trước, không trả bảng việc. Khớp với core/nhan-cach.js. */
    private val TAM_SU = Regex("\\b(met|chan (qua|ghe|nan)|buon|nan qua|stress|ap luc|cang thang|lo (lang|qua|ghe)|that vong|co don|mat ngu|kho ngu|kiet suc|qua tai|bat luc|tui than|buc (minh|qua|boi)|dau dau|oai|nhieu viec qua|khong biet bat dau)\\b")
    fun laTamSu(q: String) = q.length <= 160 && TAM_SU.containsMatchIn(fold(q)) && !Regex("\\b(benh nhan|la gi|trieu chung|bai thuoc)\\b").containsMatchIn(fold(q))
    fun laHoiViecTruoc(q: String) = hoiNhacViec(q) && !SOAN.containsMatchIn(fold(q)) && !laTamSu(q) && !Regex("^(mo|vao) ").containsMatchIn(fold(q))

    fun traLoiThongBao(ds: List<Tin>): String =
        if (ds.isEmpty()) "Chưa có thông báo mới chưa đọc."
        else "Em xếp theo mức cần xem trước (việc gấp, tin người gửi, rồi tin thường; quảng cáo để cuối):\n" + ds.take(8).mapIndexed { i, t ->
            "${i + 1}. ${t.nguon} · ${t.gio}: ${boNguonLap(t.nguon, t.tieu)}" + (if (t.noiDung.isNotBlank()) " — ${rutGon(t.noiDung.replace('\n', ' '), 90)}" else "")
        }.joinToString("\n")

    /** "Zalo · 20:07: Zalo — Phúc vừa đăng…": tiêu đề lặp lại tên nguồn thì bỏ phần lặp. */
    fun boNguonLap(nguon: String, tieu: String): String {
        val t = tieu.trim()
        if (nguon.isBlank() || !t.startsWith(nguon, ignoreCase = true)) return t
        val con = t.substring(nguon.length).trimStart(' ', '—', '-', ':', '·').trim()
        return con.ifBlank { t }
    }

    /** (tiêu đề, hạn yyyy-mm-dd hoặc rỗng): quá hạn trước, rồi hôm nay, mai, hạn xa, không hạn. */
    /** Cắt ở ranh giới từ, thêm "…" khi bị cắt (không để chữ cụt như "quản lý b"). */
    fun rutGon(s: String, n: Int): String = if (s.length <= n) s else s.take(n).substringBeforeLast(' ').trimEnd(',', '.', ' ') + "…"

    fun traLoiViec(ds: List<Pair<String, String>>, homNay: java.time.LocalDate): String {
        if (ds.isEmpty()) return "Không có việc nào đang mở."
        fun ngay(h: String) = runCatching { java.time.LocalDate.parse(h.take(10)) }.getOrNull()
        val xep = ds.sortedWith(compareBy<Pair<String, String>> { ngay(it.second) == null }.thenBy { ngay(it.second) })
        val f = java.time.format.DateTimeFormatter.ofPattern("dd/MM")
        // Câu đầu trả lời thẳng "hôm nay có việc gì": số việc quá hạn / hôm nay / mai, rồi mới xếp thứ tự.
        val quaHan = ds.count { ngay(it.second)?.isBefore(homNay) == true }
        val homNayN = ds.count { ngay(it.second) == homNay }
        val mai = ds.count { ngay(it.second) == homNay.plusDays(1) }
        val tom = buildString {
            if (homNayN == 0 && quaHan == 0) append("Hôm nay không có việc đến hạn") else append("Hôm nay cần xong $homNayN việc")
            if (quaHan > 0) append(", $quaHan việc quá hạn")
            if (mai > 0) append("; mai có $mai việc")
            append(".")
        }
        return tom + "\nNên làm theo thứ tự này:\n" + xep.take(8).mapIndexed { i, (t, h) ->
            val d = ngay(h)
            val nhan = when {
                d == null -> "không hạn"
                d.isBefore(homNay) -> "quá hạn " + java.time.temporal.ChronoUnit.DAYS.between(d, homNay) + " ngày"
                d == homNay -> "hạn hôm nay"
                d == homNay.plusDays(1) -> "hạn mai"
                else -> "hạn " + d.format(f)
            }
            "${i + 1}. $t ($nhan)"
        }.joinToString("\n")
    }

    /** Mô hình trên máy trả về gần như rỗng (chỉ dòng "Tài liệu kèm theo: […]", nguồn trống…): không được hiện như một câu trả lời. */
    fun laTraLoiRong(s: String): Boolean {
        val con = s.lines().filterNot { Regex("^\\s*(tài liệu kèm theo|nguồn|tham khảo)\\s*:", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            .joinToString(" ").replace(Regex("\\[[^\\]]*\\]"), " ")
        return con.count { it.isLetter() } < 12
    }

    /** Công cụ PAOS Brain tự làm trên máy ngay cả khi có mạng (thao tác dữ liệu trên máy, không cần trí tuệ). */
    val CONG_CU_MAY = setOf("ghi_chu", "tim_ghi_chu", "xong_viec", "xem_viec", "xem_lich", "them_viec", "gio_ngay", "tinh", "dat_bao_thuc", "hen_gio")

    /** Hạn dạng người đọc: "hôm nay", "mai", "21/12" (kèm giờ nếu có), thay vì "2026-12-21". */
    fun hanDep(han: String, homNay: java.time.LocalDate = java.time.LocalDate.now()): String {
        val d = runCatching { java.time.LocalDate.parse(han.take(10)) }.getOrNull() ?: return han
        val gio = han.drop(10).trim().removePrefix("T").take(5).takeIf { Regex("\\d\\d:\\d\\d").matches(it) }?.let { " $it" }.orEmpty()
        return when (d) { homNay -> "hôm nay"; homNay.plusDays(1) -> "mai"; homNay.minusDays(1) -> "hôm qua"
            else -> "%02d/%02d".format(d.dayOfMonth, d.monthValue) + (if (d.year != homNay.year) "/${d.year}" else "") } + gio
    }
}
