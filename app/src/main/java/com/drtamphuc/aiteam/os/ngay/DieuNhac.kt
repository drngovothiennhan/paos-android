package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.brain.ThuThapCa
import com.drtamphuc.aiteam.os.brain.ViecNhe
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.ui.TuChay
import org.json.JSONObject
import java.text.Normalizer
import java.time.LocalDateTime

/** Nhắc nhở điều khiển bằng lời: đặt nhắc lặp, dừng, huỷ, bật lại, hỏi đang nhắc gì. Không có công tắc nào người dùng phải tìm. */
object DieuNhac {
    enum class Kieu { HUY, DUNG, BAT, XEM }
    sealed interface Lenh
    /** [tu]: chữ còn lại để tìm lời nhắc; rỗng và không [het] thì phải hỏi. [gio]: "07:00" nếu câu nói rõ giờ. */
    data class Doi(val kieu: Kieu, val tu: List<String>, val gio: String = "", val het: Boolean = false, val roNhac: Boolean = true, val homNay: Boolean = false) : Lenh
    data class Them(val viec: String, val gio: List<String>, val lap: String, val loai: String, val tuChonGio: Boolean) : Lenh

    /** Một thứ PAOS đang nhắc. [loai] = lich | viec | co (công tắc ẩn) | de-xuat. */
    data class Nguon(val loai: String, val id: String, val ten: String, val bat: Boolean = true, val gio: String = "", val goiKhac: List<String> = emptyList(), val mota: String = "")

    internal fun f(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()
    private fun gon(s: String) = f(s).replace(Regex("[^a-z0-9:/ ]"), " ").replace(Regex("\\s+"), " ").trim()

    private const val MO = "^(?:(?:paos|em|oi|giup|hay|a|cho|anh|toi|minh|chi|sep|lam on|tu nay|tu mai|thoi) )*"
    private val HUY = Regex("$MO(?:huy bo|huy|xoa|bo(?! qua)|go)\\b ?")
    private val DUNG = Regex("$MO(?:tam dung|tam ngung|tam tat|dung co|dung|ngung|tat|(?:khoi can|khoi|khong can|khong|thoi)(?= nhac))\\b ?")
    private val BAT = Regex("$MO(?:bat lai|mo lai|chay lai|nhac lai|tiep tuc|bat)\\b ?")
    private val XEM = Regex("\\b(?:(?:dang|co|dat) (?:\\w+ ){0,3}nhac (?:\\w+ ){0,2}(?:nhung )?(?:gi|viec gi|viec nao|cai gi)|(?:xem|liet ke|danh sach|co nhung) (?:\\w+ ){0,3}(?:loi nhac|nhac nho|lich nhac)|nhung loi nhac|loi nhac nao)\\b")
    private val NHAC = Regex("\\b(?:nhac nho|loi nhac|lich nhac|nhac viec|nhac|tu chay|lich tu chay)\\b")
    /** Chuyện khác dùng chung động từ: không bao giờ hiểu thành lệnh nhắc. */
    private val KHAC = Regex("\\b(?:ghi chu|ghi am|chep loi|tep|file|anh chup|hinh|video|tai khoan|cuoc goi|tin nhan|den pin|wifi|bluetooth|mang|may tinh|ung dung|app|don hang|thu muc|bai hat|bao thuc|dang lam|dang chay|viec nay|tac vu|lenh|noi|doc|quay|ghi)\\b")
    private val HET = Regex("\\b(?:tat ca|het|moi)\\b")
    private val BO = setOf("nhac", "nho", "loi", "lich", "viec", "cai", "vu", "nua", "di", "nhe", "nha", "nhen", "giup", "em", "anh", "toi", "minh", "chi", "sep", "ban", "lai", "a", "oi", "hang", "ngay", "moi", "tat", "ca", "het", "tu", "chay", "cho", "luc", "vao", "thoi", "can", "khong", "do", "nay", "kia", "la", "ve", "cua", "phai", "buoi", "sang", "trua", "chieu", "toi")
    private val HOI = Regex("\\?\\s*$|\\b(?:la gi|lam sao|the nao|tai sao|vi sao|duoc khong|co nen|co phai)\\b")
    private val LAP = Regex("\\b(?:(moi|hang) (ngay|sang|trua|chieu|toi)|(ngay|sang|trua|chieu|toi) nao cung|(?:tu )?thu (?:2|hai) (?:den|toi) (?:thu )?(?:6|sau)|(?:cac )?ngay thuong|(?:cac )?ngay di lam|(?:moi|cu) (\\d{1,2}) (?:tieng|gio)(?: mot lan)?)\\b")
    private val MAC = mapOf("sang" to "07:00", "trua" to "11:30", "chieu" to "15:00", "toi" to "20:00")

    fun hieu(cau: String, luc: LocalDateTime = LocalDateTime.now()): Lenh? {
        val goc = Normalizer.normalize(cau.trim(), Normalizer.Form.NFC)
        if (goc.length !in 4..200 || goc.contains('\n') || Regex("nhạc", RegexOption.IGNORE_CASE).containsMatchIn(goc)) return null
        val g = gon(goc)
        if (XEM.containsMatchIn(g) && !g.contains("nhac lai") && !DUNG.containsMatchIn(g)) return Doi(Kieu.XEM, emptyList())
        if (HOI.containsMatchIn(g) || goc.trim().endsWith("?")) return null
        them(goc, luc)?.let { return it }
        // "uống nước thôi không cần nhắc nữa": việc nói trước, ý dừng nói sau.
        Regex("^(.{3,60}?) (?:thoi )?(?:khoi|khong can|dung|thoi) nhac(?: nua)?(?: \\w+)?$").find(g)?.let { m -> if (!KHAC.containsMatchIn(m.groupValues[1])) tu(m.groupValues[1]).takeIf { it.isNotEmpty() }?.let { return Doi(Kieu.DUNG, it) } }
        val (kieu, m) = listOf(Kieu.BAT to BAT, Kieu.HUY to HUY, Kieu.DUNG to DUNG).firstNotNullOfOrNull { (k, r) -> r.find(g)?.let { k to it } } ?: return null
        val sauDu = g.substring(m.range.last + 1)
        // "Huỷ cái uống nước hôm nay": chỉ nói tới lời nhắc của riêng hôm nay, không đụng lời nhắc lặp mỗi ngày.
        val homNay = Regex("\\bhom nay\\b").containsMatchIn(sauDu) && kieu != Kieu.BAT
        val sau = if (homNay) sauDu.replace(Regex("\\bhom nay\\b"), " ").replace(Regex("\\s+"), " ").trim() else sauDu
        val ro = NHAC.containsMatchIn(sau) || (kieu == Kieu.BAT && m.value.contains("nhac lai"))
        // "Dừng nhắc đọc sách" là lệnh nhắc; "xoá ghi chú nhắc nộp bài" thì không.
        if (KHAC.containsMatchIn(NHAC.find(sau)?.let { sau.substring(0, it.range.first) } ?: sau)) return null
        val gio = if (Regex("\\d").containsMatchIn(sau)) NoiNhanh.han(sau, luc).second.drop(11) else ""
        val t = tu(if (gio.isBlank()) sau else NoiNhanh.han(sau, luc).first)
        val het = HET.containsMatchIn(sau) && ro
        // Chữ không dấu "tat nhac" có thể là tắt nhạc: không đoán.
        if (ro && t.isEmpty() && !het && !goc.contains("nhắc", true)) return null
        if (!ro && (t.size < 2 || goc.contains("đừng", true))) return null // "Đừng dịch câu này" là lời dặn, không phải dừng một việc đang chạy
        return Doi(kieu, t, gio, het && t.isEmpty(), ro, homNay && t.isNotEmpty())
    }

    private fun tu(s: String) = s.split(' ').filter { it.length > 1 && (it !in BO || (it == "ban" && "ban tin" in s)) && !it.contains(':') }

    private fun them(goc: String, luc: LocalDateTime): Them? {
        val fo = f(goc)
        if (fo.length != goc.length) return null
        val lap = LAP.find(fo) ?: return null
        val coNhac = Regex("\\b(?:nhac|nho nhac|bao(?= (?:anh|em|toi|minh|chi|sep|ban)\\b))\\b").containsMatchIn(fo)
        if (Regex("$MO(?:dung|khoi|huy|xoa|bo|tat|ngung)\\b").containsMatchIn(gon(goc)) || Regex("\\b(?:khoi|khong can|dung) nhac\\b").containsMatchIn(fo)) return null
        val con = StringBuilder(goc).replace(lap.range.first, lap.range.last + 1, " ").toString()
        val buoi = (lap.groupValues[2] + lap.groupValues[3]).takeIf { it in MAC }.orEmpty()
        val (chu, han) = NoiNhanh.han(if (buoi.isBlank()) con else "$buoi $con", if (buoi.isBlank()) luc.toLocalDate().atStartOfDay() else luc) // nhịp lặp: "7h15" là sáng, không phải lần 7 giờ kế tiếp
        val gio = han.drop(11)
        // Việc tự làm chỉ nhận khi câu bắt đầu bằng nhịp lặp và nói rõ giờ, để không nuốt câu trò chuyện.
        if (!coNhac && (gio.isBlank() || lap.range.first > 12)) return null
        // Nói tới một ngày cụ thể hoặc hằng tuần thì không phải nhắc mỗi ngày.
        if (Regex("\\b(?:hang tuan|moi tuan|moi thang|hang thang|cach ngay)\\b").containsMatchIn(fo)) return null
        val viec = chu.replace(Regex("(?i)^\\s*(?:(?:sang|trua|chieu|toi|sáng|trưa|chiều|tối)\\b)?[ ,]*"), "")
            .replace(Regex("(?i)^(?:(?:từ nay|tu nay|từ mai|tu mai|từ giờ|paos|em|ơi|hãy|giúp|cho)\\s+)*"), "")
            .replace(Regex("(?i)\\b(?:nhớ |hãy )?(?:nhắc nhở|nhắc|nhac|báo(?= (?:anh|em|tôi|toi|mình|minh|chị|sếp|sep|bạn)(?:\\s|$)))(?: (?:anh|em|tôi|toi|mình|minh|chị|sếp|sep|bạn))?(?: (?:là|phải|về))?(?=\\s|$)"), " ")
            .replace(Regex("(?i)\\s+(?:nhé|nha|nhen|giúp|với|đi|em|ạ|nhe)(?:\\s+(?:em|anh|nhé|nha))?[.!]?\\s*$"), "").replace(Regex("\\s+"), " ").trim(' ', ',', '.', ':', '-')
        if (viec.length < 2) return null
        val cach = lap.groupValues[4].toIntOrNull()
        val ds = when {
            cach != null -> if (cach !in 1..12) return null else (8..21 step cach).map { "%02d:00".format(it) }
            gio.isNotBlank() -> listOf(gio)
            else -> listOf(MAC[buoi] ?: "08:00")
        }
        val thuong = lap.value.contains("thu ") || lap.value.contains("thuong") || lap.value.contains("di lam")
        return Them(viec.replaceFirstChar { it.uppercase() }, ds, if (thuong) "weekdays" else "daily", if (coNhac) "nhac" else "viec", gio.isBlank() && cach == null)
    }

    /** Lời nhắc khớp lệnh. Nhiều tên khác nhau cùng khớp thì trả hết để hỏi lại, xem [phaiHoi]. */
    fun khop(l: Doi, ds: List<Nguon>): List<Nguon> {
        val hop = ds.filter { if (l.kieu == Kieu.BAT) !it.bat else it.bat || l.kieu == Kieu.HUY }
        if (l.het) return hop.filter { it.loai != "viec" }
        if (l.tu.isEmpty()) return emptyList()
        val cau = l.tu.joinToString(" ")
        val x = hop.filter { n ->
            val ten = gon(n.ten).split(' ')
            if (l.roNhac) ten.containsAll(l.tu) || n.goiKhac.any { cau.contains(it) }
            // Không nói chữ "nhắc" thì phải gọi gần trọn tên mới dám làm.
            else ten.containsAll(l.tu) && l.tu.size * 2 >= ten.count { it.length > 1 && it !in BO }
        }
            .let { x -> if (l.homNay) x.filter { it.mota.startsWith("hôm nay") } else x }
        // Có lời nhắc đúng y tên vừa nói thì huỷ đúng cái đó, không hỏi lại cả loạt tên dài hơn.
        if (l.kieu == Kieu.HUY && l.gio.isBlank()) x.filter { n -> tu(gon(n.ten)).toSet() == l.tu.toSet() }.let { if (it.isNotEmpty()) return it }
        return if (l.gio.isBlank()) x else x.filter { it.gio == l.gio }.ifEmpty { x }
    }
    fun phaiHoi(ds: List<Nguon>) = ds.filter { it.loai == "lich" || it.loai == "viec" }.map { gon(it.ten) }.distinct().size > 1

    private val CO = listOf(
        Nguon("co", "nghi-mat", "Nghỉ mắt khi lướt mạng lâu", goiKhac = listOf("nghi mat", "luot mang", "xem dien thoai lau")),
        Nguon("co", "sang", "Tự mở màn Sáng nay", goiKhac = listOf("sang nay", "man sang")),
        Nguon("co", "thoi-quen", "Học thói quen", goiKhac = listOf("thoi quen", "hoc thoi quen")),
        Nguon("co", "cau-sua", "Ghi nhớ câu bạn sửa", goiKhac = listOf("cau toi sua", "cau sua", "cau anh sua")),
    )
    private fun coBat(c: Context, id: String) = when (id) { "nghi-mat" -> NghiMat.bat(c); "sang" -> Ngay.sangBat(c); "thoi-quen" -> ThoiQuen.bat(c); else -> ThuThapCa.bat(c) }
    private fun datCo(c: Context, id: String, b: Boolean) { when (id) { "nghi-mat" -> NghiMat.datBat(c, b); "sang" -> Ngay.batSang(c, b); "thoi-quen" -> ThoiQuen.datBat(c, b); else -> ThuThapCa.datBat(c, b) } }

    private fun lich(c: Context): List<TuChay.Muc> = if (Edition.chuan(c)) emptyList() else TuChay.doc(Api(c.applicationContext).getArray("/api/schedules"))
    private fun gui(c: Context, o: JSONObject) = Api(c.applicationContext).post("/api/schedules", o)

    private fun nguon(c: Context, lich: List<TuChay.Muc>, viec: List<Task>): List<Nguon> {
        val tat = DeXuat.loaiTat(c); val luc = LocalDateTime.now()
        return lich.filter { it.lap != "once" || (it.bat && TuChay.keTiep(it, luc) != null) }.map { Nguon("lich", it.id, TuChay.tieu(it).first, it.bat, it.gio, mota = TuChay.tenLap(it.lap).lowercase() + " " + it.gio) } +
            viec.filter { !it.done && it.due.isNotBlank() }.map { Nguon("viec", it.id, it.title, true, it.due.drop(11), mota = ViecNhe.hanDep(it.due)) } +
            CO.map { it.copy(bat = coBat(c, it.id)) } + DeXuat.cacLoai().map { (k, t) -> Nguon("de-xuat", k, t, k !in tat) }
    }

    internal fun viecKhongHan(viec: List<Task>) = viec.filter { !it.done && it.due.isBlank() }.map { Nguon("viec", it.id, it.title, mota = "chưa có hạn") }

    private const val LUI = " Nhắn \"trả lại như cũ\" nếu em hiểu nhầm."
    /** Cùng một lời nhắc ở nhiều giờ thì gộp một dòng: "Uống nước, mỗi ngày 09:00, 11:00, 13:00". */
    internal fun gopGio(ds: List<Nguon>): List<Nguon> = ds.distinctBy { gon(it.ten) + it.mota }
        .groupBy { gon(it.ten) + "|" + if (it.gio.isNotBlank() && it.mota.endsWith(it.gio)) it.mota.removeSuffix(it.gio) else it.mota }
        .values.map { g -> if (g.size == 1) g[0] else g[0].copy(mota = g[0].mota + g.drop(1).joinToString("") { ", " + it.gio }) }
    private fun ke(ds: List<Nguon>) = gopGio(ds).joinToString("\n") { "- ${it.ten.lineSequence().first().let { t -> if (t.length > 60) t.take(58).trimEnd() + "…" else t }}" + (if (it.mota.isBlank()) "" else ", ${it.mota}") }

    /** Làm theo câu nói, trả lời đã làm gì. null: không phải lệnh nhắc, để chỗ khác lo. Ném lỗi mạng để nơi gọi báo. */
    suspend fun lam(c: Context, repo: Repository, cau: String): String? {
        val l = hieu(cau) ?: return null
        if (l is Them) {
            if (Edition.chuan(c)) return null
            val co = lich(c).map { it.id }.toSet()
            l.gio.forEach { gui(c, JSONObject().put("action", "add").put("time", it).put("repeat", l.lap).put("kind", l.loai).put("text", l.viec)) }
            val moi = lich(c).filter { it.id !in co }
            if (moi.isNotEmpty()) NhatKy.ghi(c, "Đặt nhắc: ${l.viec}", moi.map { NhatKy.Lui("lich-them", it.id) })
            val khi = (if (l.lap == "weekdays") "thứ Hai đến thứ Sáu" else "mỗi ngày") + ", " + l.gio.joinToString(", ")
            return (if (moi.isEmpty()) "Em đang ${if (l.loai == "viec") "làm" else "nhắc"} việc này rồi: " else if (l.loai == "viec") "Em nhớ rồi, em sẽ tự làm: " else "Em nhớ rồi, em sẽ nhắc: ") + "${l.viec}, $khi." +
                (if (l.tuChonGio) " Chưa thấy giờ nên em chọn ${l.gio[0]}, muốn giờ khác cứ nói em." else "") + (if (moi.isEmpty()) "" else " Khi nào thôi thì nói \"đừng nhắc ${l.viec.replaceFirstChar { it.lowercase() }} nữa\".")
        }
        l as Doi
        // Công tắc và việc nằm trên máy; lịch lặp cần mạng, mất mạng vẫn làm được phần trên máy.
        var loiMang: Throwable? = null
        val lich = runCatching { lich(c) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; loiMang = it }.getOrDefault(emptyList())
        val ds = nguon(c, lich, repo.dao.openTasksNow())
        if (l.kieu == Kieu.XEM) {
            val x = ds.filter { it.bat && (it.loai == "lich" || it.loai == "viec") }
            val tat = ds.filter { !it.bat && it.id != "cau-sua" }
            return (if (x.isEmpty()) "Hiện em chưa giữ lời nhắc nào có giờ." else "Em đang nhắc:\n" + ke(x)) + (if (tat.isEmpty()) "" else "\nĐang tạm nghỉ:\n" + ke(tat)) +
                (if (loiMang != null) "\nChưa có mạng nên em chưa xem được lịch lặp." else "")
        }
        // Huỷ mà không thấy lời nhắc có giờ thì tìm tiếp trong việc chưa có hạn: người dùng coi cả hai là "việc em đang giữ".
        val k = khop(l, ds).ifEmpty { if (l.kieu == Kieu.HUY && !l.het) khop(l, viecKhongHan(repo.dao.openTasksNow())) else emptyList() }
        if (k.isEmpty()) {
            if (!l.roNhac) return null
            loiMang?.let { throw it }
            val co = ds.filter { (if (l.kieu == Kieu.BAT) !it.bat else it.bat) && (l.kieu == Kieu.BAT || it.loai == "lich" || it.loai == "viec") }
            if (co.isEmpty()) return if (l.kieu == Kieu.BAT) "Em không có lời nhắc nào đang tạm nghỉ." else "Em đang không giữ lời nhắc nào như vậy."
            return (if (l.tu.isEmpty()) "Mình ${if (l.kieu == Kieu.BAT) "nhắc lại" else "dừng"} việc nào ạ?\n" else "Em chưa thấy lời nhắc đó. Em đang giữ:\n") + ke(gopGio(co).take(8))
        }
        if (!l.het && phaiHoi(k)) return "Có ${gopGio(k).size} lời nhắc khớp, mình chọn việc nào ạ?\n" + ke(gopGio(k).take(8))
        val lui = k.mapNotNull { n -> lamMot(c, repo, l.kieu, n, lich, l.roNhac) }
        if (k.any { it.loai == "viec" } && !Edition.chuan(c)) com.drtamphuc.aiteam.os.data.SyncWorker.soon(c)
        if (lui.isEmpty()) return null
        val ten = k.map { it.ten }.distinctBy { gon(it) }
        val chu = if (ten.size > 3) "${ten.size} lời nhắc" else if (k.size == 1 && k[0].mota.isNotBlank()) "${ten[0]}, ${k[0].mota}" else ten.joinToString(", ")
        val dau = when (l.kieu) { Kieu.BAT -> "Em nhắc lại rồi"; Kieu.HUY -> "Em huỷ rồi"; else -> "Em thôi nhắc rồi" }
        NhatKy.ghi(c, "$dau: $chu".removePrefix("Em ").replaceFirstChar { it.uppercase() }, lui)
        return "$dau: $chu." + (if ((l.kieu == Kieu.DUNG || l.roNhac) && k.any { it.loai == "viec" }) " Việc vẫn còn trong sổ." else "") + LUI
    }

    private suspend fun lamMot(c: Context, repo: Repository, k: Kieu, n: Nguon, lich: List<TuChay.Muc>, chiNhac: Boolean): NhatKy.Lui? = when (n.loai) {
        "co" -> { val b = k == Kieu.BAT; datCo(c, n.id, b); NhatKy.Lui("nhac-co", n.id, if (b) "tat" else "bat") }
        "de-xuat" -> { val b = k == Kieu.BAT; DeXuat.datTat(c, n.id, !b); NhatKy.Lui("nhac-dx", n.id, if (b) "tat" else "bat") }
        "viec" -> repo.dao.task(n.id)?.let { t ->
            if (k == Kieu.HUY && !chiNhac) { repo.xoaViec(t); NhatKy.Lui("viec-huy", t.id, JSONObject().put("t", t.title).put("d", t.due).toString()) } else { repo.doiHan(t, ""); NhatKy.Lui("viec-han", t.id, t.due) } }
        else -> lich.firstOrNull { it.id == n.id }?.let { m ->
            if (k == Kieu.HUY) { gui(c, JSONObject().put("action", "delete").put("id", m.id))
                NhatKy.Lui("lich-huy", m.id, JSONObject().put("action", "add").put("time", m.gio).put("repeat", m.lap).put("kind", m.loai).put("text", m.chu).apply { m.ngay?.let { put("date", it.toString()) } }.toString()) }
            else { gui(c, JSONObject().put("action", "toggle").put("id", m.id)); NhatKy.Lui("lich-bat", m.id, if (k == Kieu.BAT) "tat" else "bat") }
        }
    }

    val KIEU_LUI = setOf("nhac-co", "nhac-dx", "viec-huy", "lich-them", "lich-huy", "lich-bat")
    /** Trả lại một bước do [lam] ghi. */
    suspend fun traLai(c: Context, repo: Repository, l: NhatKy.Lui): Boolean = runCatching {
        when (l.kieu) {
            "nhac-co" -> datCo(c, l.id, l.cu == "bat")
            "nhac-dx" -> DeXuat.datTat(c, l.id, l.cu != "bat")
            "viec-huy" -> JSONObject(l.cu).let { repo.addTask(it.getString("t"), it.optString("d")) }
            "lich-them" -> gui(c, JSONObject().put("action", "delete").put("id", l.id))
            "lich-huy" -> gui(c, JSONObject(l.cu))
            // Chỉ lật khi trạng thái còn đúng như lúc PAOS để lại.
            "lich-bat" -> lich(c).firstOrNull { it.id == l.id && it.bat != (l.cu == "bat") }?.let { gui(c, JSONObject().put("action", "toggle").put("id", l.id)) } ?: return false
        }
        true
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault(false)
}
