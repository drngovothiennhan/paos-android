package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.hoc.LichGoogle
import com.drtamphuc.aiteam.os.hoc.NhipHoc
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu
import com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi
import com.drtamphuc.aiteam.os.hoc.VaoLop
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Dặn một lần, tới buổi học thì PAOS tự làm: "mai học Ngoại, online thì vào Teams ghi chú giúp, offline thì nhắc xin tài liệu".
 * Lời dặn gắn vào đúng buổi trong lịch. Trực tuyến hay tại lớp luôn đọc lại từ lịch lúc tới giờ, không tin lúc dặn.
 */
object LoiDan {
    enum class Viec(val nhan: String) {
        VAO_LOP("vào phòng trực tuyến và ghi chú"), XIN_TAI_LIEU("nhắc xin tài liệu của thầy cô"), GHI_BAI("mở sẵn màn ghi bài"),
        HOI_CO_MAT("hỏi đã vào lớp chưa"), TIM_TAI_LIEU("tìm tài liệu của môn")
    }
    data class Dan(val ngay: LocalDate, val bd: Int, val mon: String, val cau: String, val truc: Set<Viec>, val lop: Set<Viec>, val nhac: String = "") {
        val khoa get() = "$ngay|$bd|${mon.trim().lowercase()}"
        fun viec(online: Boolean) = if (online) truc else lop
    }

    private fun f(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()
        .replace(Regex("[^a-z0-9 ,;.?]"), " ").replace(Regex("\\s+"), " ").trim()
    /** "Ngoại cơ sở II" và "ngoai co so 2" là một môn. */
    private fun tenMon(s: String) = f(s).replace(Regex("\\biii\\b"), "3").replace(Regex("\\bii\\b"), "2").replace(Regex("\\bi\\b"), "1")
        // Bàn phím Telex biến "offline" thành "ofline"; sinh viên hay viết tắt onl/off.
        .replace(Regex("\\b(of+ ?line|off+|of)\\b"), "offline").replace(Regex("\\b(onl|onl?ine?|on line|onlin)\\b"), "online")

    private val DAN = Regex("\\b(nhac (anh|toi|minh|em|chi|sep)|kiem tra (xem|giup|lai|truoc)|ghi chu (giup|cho|lai)|(tu )?(vo|vao) (team|teams|zoom|meet|phong hop)|xin tai lieu|xin slide|theo doi (buoi|lop)|tim tai lieu|chuan bi (san|truoc)|mo san|nho (la|nhac|giup))\\b")
    private val HOI = Regex("(\\?|\\b(la gi|gi khong|the nao|duoc khong|chua|may gio|o dau|nhung gi|can gi))$")
    private val HAI = Regex("\\b(online|truc tuyen) (hay|hoac) (la )?(offline|truc tiep|tai lop|tai phong)\\b|\\b(offline|truc tiep|tai lop) (hay|hoac) (la )?(online|truc tuyen)\\b")
    private val RE = Regex("(?=\\b(?:neu )?(?:online|truc tuyen|offline|truc tiep|tai lop)\\b)")
    private val LA_TRUC = Regex("^(neu )?(online|truc tuyen)\\b")
    private val LA_LOP = Regex("^(neu )?(offline|truc tiep|tai lop)\\b")

    /** Có nêu tên một môn (không có trong lịch): không được gắn đại vào buổi khác cùng ngày. */
    private val MON_KHAC = Regex("\\b(hoc|mon) (?!(online|offline|truc|tai|o|thi|nhac|nho|em|anh|minh|toi|vo|vao|neu|kiem|sang|trua|chieu|toi|hom|mai|luc|thay|co|xong|voi|cung|bai|la|do|nay|dung|thay|duoc|khong|ghi|tim|xin|chuan|mo|theo|lop|buoi|ca)\\b)[a-z]{2,}|\\bhoc (tieng )?anh van\\b")

    private fun viecTrong(doan: String): Set<Viec> = buildSet {
        if (Regex("\\b(vo|vao) (team|teams|zoom|meet|phong)\\b").containsMatchIn(doan)) add(Viec.VAO_LOP)
        if (Regex("\\bxin (thay |co )?(tai lieu|slide|bai)|lien he (thay|co|lop truong)\\b").containsMatchIn(doan)) add(Viec.XIN_TAI_LIEU)
        if (Regex("\\b(ghi chu|ghi am|ghi bai|cuoc hop)\\b").containsMatchIn(doan)) add(Viec.GHI_BAI)
        if (Regex("\\b(da|co) (vao|tham gia|den|toi|hoc)\\b.*\\b(chua|khong|lop)\\b|\\bxac nhan\\b|\\bdiem danh\\b|\\btheo doi\\b").containsMatchIn(doan)) add(Viec.HOI_CO_MAT)
        if (Regex("\\btim (them )?(tai lieu|bai|sach)\\b").containsMatchIn(doan)) add(Viec.TIM_TAI_LIEU)
    }

    /** null: không phải lời dặn gắn với một buổi học có trong lịch. */
    fun hieu(cau: String, nhip: NhipHoc, luc: LocalDateTime): Dan? {
        val t = tenMon(cau)
        if (t.length < 20 || !DAN.containsMatchIn(t) || (HOI.containsMatchIn(t) && !HAI.containsMatchIn(t) && !Regex("\\bnhac (anh|toi|minh|em|chi|sep)\\b").containsMatchIn(t))) return null
        val nay = luc.toLocalDate(); val phut = luc.hour * 60 + luc.minute
        val trongMoi = (0L..14L).flatMap { i -> nay.plusDays(i).let { n -> nhip.ngay(n).filter { !it.thi && (i > 0 || it.kt > phut) }.map { n to it } } }
        val theoMon = trongMoi.filter { (_, b) -> Regex("\\b" + Regex.escape(tenMon(b.mon)) + "\\b").containsMatchIn(t) || tenMon(b.mon).split(' ').let { w -> w.size >= 3 && t.contains(w.first() + " " + w.last() + " ") } }
        val ngay = when {
            Regex("\\b(hom nay|chieu nay|sang nay|toi nay)\\b").containsMatchIn(t) -> nay
            Regex("\\b(mai|ngay mai)\\b").containsMatchIn(t) -> nay.plusDays(1)
            else -> null
        }
        val (n, b) = when {
            theoMon.isNotEmpty() -> theoMon.firstOrNull { ngay == null || it.first == ngay } ?: return null
            // Không nêu tên môn: chỉ nhận khi nói rõ ngày, có chữ học/lớp và ngày đó đúng một buổi.
            ngay != null && Regex("\\b(hoc|lop|buoi)\\b").containsMatchIn(t) && !MON_KHAC.containsMatchIn(t) -> trongMoi.filter { it.first == ngay }.singleOrNull() ?: return null
            else -> return null
        }
        val khuc = t.replace(HAI, " ").split(RE).map { it.trim() }.filter { it.isNotEmpty() }
        val chung = khuc.filter { !LA_TRUC.containsMatchIn(it) && !LA_LOP.containsMatchIn(it) }.flatMap { viecTrong(it) }.toSet()
        val truc = chung + khuc.filter { LA_TRUC.containsMatchIn(it) }.flatMap { viecTrong(it) }
        val lop = chung + khuc.filter { LA_LOP.containsMatchIn(it) }.flatMap { viecTrong(it) } - Viec.VAO_LOP
        // Lời nhắc riêng ("nhắc anh mang ống nghe khi học Ngoại") không thuộc việc nào ở trên: giữ nguyên chữ người dùng.
        val nhac = if (truc.isEmpty() && lop.isEmpty()) Regex("(?i)nh(?:ắ|a)c\\s+(?:anh|tôi|toi|mình|minh|em|chị|chi|sếp|sep)\\s+(.+)").find(Normalizer.normalize(cau, Normalizer.Form.NFC))?.groupValues?.get(1)?.trim(' ', '.', ',')?.take(160).orEmpty() else ""
        if (truc.isEmpty() && lop.isEmpty() && nhac.isBlank()) return null
        return Dan(n, b.bd, b.mon, cau.trim().take(600), truc, lop, nhac)
    }

    private fun gio(p: Int) = ThoiKhoaBieu.phut(p)
    fun tenNgay(n: LocalDate, nay: LocalDate) = when (ChronoUnit.DAYS.between(nay, n)) { 0L -> "hôm nay"; 1L -> "mai"; else -> "${ThoiKhoaBieu.tenThu(n.dayOfWeek.value).lowercase()} ${n.dayOfMonth}/${n.monthValue}" }

    /** Lúc báo trước: hai tiếng trước giờ học, nhưng không gọi trước 6 giờ sáng. */
    fun lucTruoc(d: Dan): LocalDateTime = d.ngay.atTime(d.bd / 60, d.bd % 60).let { den -> maxOf(den.minusMinutes(120), d.ngay.atTime(6, 0)).let { if (it.isBefore(den)) it else den.minusMinutes(30) } }

    /** Câu đáp ngay khi vừa dặn: nói lại em hiểu gì, lịch đang ghi gì, và lúc nào em làm. */
    fun loiNhan(d: Dan, b: Buoi, coMayChu: Boolean, nay: LocalDate): String = buildString {
        append("Em nhớ rồi. ${b.mon} ${tenNgay(d.ngay, nay)} ${b.gio()}, lịch đang ghi ${if (b.truc) "học trực tuyến" else "học tại lớp" + (if (b.noi.isBlank()) " (chưa có phòng)" else ", ${b.noi}")}.")
        val moc = lucTruoc(d).let { gio(it.hour * 60 + it.minute) }
        val v = d.viec(b.truc)
        append("\n\n- $moc: em xem lại lịch lần nữa")
        if (Viec.XIN_TAI_LIEU in v) append(", nhắc sếp nhắn thầy cô xin tài liệu")
        if (Viec.TIM_TAI_LIEU in v) append(if (coMayChu) ", tìm sẵn tài liệu của môn" else ", mở lại bài cũ của môn")
        if (d.nhac.isNotBlank()) append(", nhắc sếp ${d.nhac}")
        append(".")
        if (v.isEmpty() && d.nhac.isBlank()) append(" Buổi này ${if (b.truc) "trực tuyến" else "tại lớp"} thì sếp muốn em làm gì ạ?")
        if (b.truc && Viec.VAO_LOP in v) append(if (!coMayChu) "\n- ${gio(b.bd)}: em nhắc sếp vào lớp. Bản này chưa nối máy chủ nên em chưa tự vào thay được."
            else if (b.link.isBlank()) "\n- ${gio(b.bd - 3)}: em vào phòng ghi chú, nhưng lịch chưa có liên kết phòng. Sếp dán giúp em ở thẻ Buổi học kế tiếp nhé."
            else "\n- ${gio(b.bd - 3)}: em vào phòng và ghi chú, tan học thì gửi tóm tắt. Phần điểm danh sếp vẫn phải tự làm.")
        if (!b.truc && Viec.GHI_BAI in v) append("\n- ${gio(b.bd - NhacTruoc)}: em mở sẵn màn ghi bài, sếp bấm một cái là ghi.")
        if (Viec.HOI_CO_MAT in v) append("\n- ${gio(b.bd + 10)}: em hỏi sếp đã vào lớp chưa.")
        val kia = d.viec(!b.truc)
        if (kia.isNotEmpty() && kia != v) append("\n\nNếu lịch đổi sang ${if (b.truc) "học tại lớp" else "trực tuyến"} thì em ${kia.joinToString(", ") { it.nhan }}.")
    }
    private const val NhacTruoc = 30

    // ── Cất trên máy ──
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_loi_dan", Context.MODE_PRIVATE)
    private fun JSONObject.tap(k: String) = optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { i -> Viec.entries.firstOrNull { it.name == a.optString(i) } }.toSet() }.orEmpty()
    fun tuChu(s: String?): List<Dan> = runCatching {
        val a = JSONArray(s ?: "[]")
        (0 until a.length()).mapNotNull { i -> runCatching { a.getJSONObject(i).let { Dan(LocalDate.parse(it.getString("n")), it.getInt("bd"), it.getString("mon"), it.optString("cau"), it.tap("truc"), it.tap("lop"), it.optString("nhac")) } }.getOrNull() }
    }.getOrDefault(emptyList())
    fun thanhChu(ds: List<Dan>) = JSONArray().apply { ds.forEach { d -> put(JSONObject().put("n", d.ngay.toString()).put("bd", d.bd).put("mon", d.mon).put("cau", d.cau).put("nhac", d.nhac)
        .put("truc", JSONArray(d.truc.map { it.name })).put("lop", JSONArray(d.lop.map { it.name }))) } }.toString()

    /** Dặn thêm cho cùng một buổi thì gộp, không mất lời dặn trước. */
    fun gop(cu: List<Dan>, moi: Dan, nay: LocalDate): List<Dan> {
        val truoc = cu.firstOrNull { it.khoa == moi.khoa }
        val g = if (truoc == null) moi else moi.copy(
            // Dặn lại có chia online/offline thì theo lần mới nhất; dặn thêm việc chung thì cộng vào.
            truc = if (moi.truc != moi.lop) moi.truc else truoc.truc + moi.truc, lop = if (moi.truc != moi.lop) moi.lop else truoc.lop + moi.lop, cau = (truoc.cau + "\n" + moi.cau).takeLast(900),
            nhac = listOf(truoc.nhac, moi.nhac).filter { it.isNotBlank() }.distinct().joinToString("; "))
        return cu.filter { it.khoa != moi.khoa && !it.ngay.isBefore(nay) } + g
    }

    fun tai(c: Context): List<Dan> = tuChu(prefs(c).getString("ds", null))
    @Synchronized fun them(c: Context, d: Dan, nay: LocalDate = LocalDate.now()): Dan { val ds = gop(tai(c), d, nay); prefs(c).edit().putString("ds", thanhChu(ds)).apply(); val g = ds.first { it.khoa == d.khoa }; hen(c, g); return g }
    @Synchronized fun bo(c: Context, khoa: String) {
        prefs(c).edit().putString("ds", thanhChu(tai(c).filter { it.khoa != khoa })).remove("vao:$khoa").remove("tim:$khoa").apply()
        runCatching { MOC.forEach { WorkManager.getInstance(c.applicationContext).cancelUniqueWork("dan:$it:$khoa") } }
    }
    fun cho(c: Context, n: LocalDate, b: Buoi): Dan? = tai(c).firstOrNull { it.ngay == n && it.mon.equals(b.mon, true) && kotlin.math.abs(it.bd - b.bd) <= 240 }

    private val MOC = listOf("truoc", "vao", "mat")
    fun lucMoc(d: Dan, moc: String): LocalDateTime = d.ngay.atTime(d.bd / 60, d.bd % 60).let { when (moc) { "truoc" -> lucTruoc(d); "vao" -> it.minusMinutes(3); else -> it.plusMinutes(10) } }

    fun hen(c: Context, d: Dan, luc: LocalDateTime = LocalDateTime.now()) {
        val den = d.ngay.atTime(d.bd / 60, d.bd % 60)
        MOC.forEach { m ->
            // Dặn sát giờ: phần báo trước chạy ngay, miễn là lớp chưa bắt đầu.
            val khi = lucMoc(d, m); val cho = ChronoUnit.SECONDS.between(luc, khi)
            if (cho < 0 && !(m == "truoc" && luc.isBefore(den)) && !(m == "vao" && luc.isBefore(den.plusMinutes(60)))) return@forEach
            runCatching {
                WorkManager.getInstance(c.applicationContext).enqueueUniqueWork("dan:$m:${d.khoa}", ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<LoiDanWorker>().setInitialDelay(maxOf(cho, 5), TimeUnit.SECONDS).setInputData(workDataOf("khoa" to d.khoa, "moc" to m)).build())
            }
        }
    }

    internal fun danhDau(c: Context, k: String): Boolean = synchronized(this) { if (prefs(c).getBoolean(k, false)) false else { prefs(c).edit().putBoolean(k, true).commit(); true } }
    internal fun goDau(c: Context, k: String) = prefs(c).edit().remove(k).apply()

    data class Bao(val tieu: String, val noi: String)
    /** Câu báo hai tiếng trước giờ học, theo đúng hình thức lịch đang ghi lúc này. */
    fun baoTruoc(d: Dan, b: Buoi): Bao {
        val v = d.viec(b.truc)
        val y = buildList {
            if (b.truc) add(if (Viec.VAO_LOP in v && b.link.isBlank()) "lịch chưa có liên kết phòng, sếp dán giúp em" else if (Viec.VAO_LOP in v) "tới giờ em vào ghi chú, sếp nhớ điểm danh" else "tới giờ em nhắc vào lớp")
            else add(b.noi.ifBlank { "lịch chưa ghi phòng, sếp hỏi lại lớp giúp" })
            if (Viec.XIN_TAI_LIEU in v) add("sếp nhắn thầy cô xin tài liệu nhé")
            if (d.nhac.isNotBlank()) add("nhớ ${d.nhac}")
        }
        return Bao("${b.mon} ${gio(b.bd)}: ${if (b.truc) "trực tuyến" else "học tại lớp"}", y.joinToString(". ").replaceFirstChar { it.uppercase() } + ".")
    }
}

/** Tới mốc thì đọc lại lịch rồi làm đúng nhánh. Lịch đổi giờ thì dời theo, buổi bị huỷ thì báo rồi thôi. */
class LoiDanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private fun bao(c: Context, id: Int, tieu: String, noi: String, duong: String, nut: Pair<String, Intent>? = null) = Edition.xung(c).let { x ->
        fun doi(s: String) = s.replace("sếp", x).replace("Sếp", x.replaceFirstChar { it.uppercase() })
        Nhac.bao(c, id, doi(tieu), doi(noi), duong, nut)
    }
    override suspend fun doWork(): Result {
        val c = applicationContext
        val khoa = inputData.getString("khoa") ?: return Result.success(); val moc = inputData.getString("moc").orEmpty()
        val d = LoiDan.tai(c).firstOrNull { it.khoa == khoa } ?: return Result.success()
        val luc = LocalDateTime.now()
        if (moc == "truoc") runCatching { LichGoogle.dongBo(c) }
        val ds = NhipHoc.tai(c).ngay(d.ngay).filter { it.mon.equals(d.mon, true) }
        val b = ds.minByOrNull { kotlin.math.abs(it.bd - d.bd) }
        val id = 5200 + (khoa.hashCode() and 0xff)
        if (b == null) { LoiDan.bo(c, khoa); if (moc == "truoc") bao(c, id, "${d.mon} không còn trong lịch", "Có thể lớp đã nghỉ hoặc dời ngày. Sếp xem lại One Uni giúp em.", "hiu-tmc"); return Result.success() }
        if (b.bd != d.bd) { val moi = d.copy(bd = b.bd); LoiDan.bo(c, khoa); LoiDan.them(c, moi); bao(c, id, "${d.mon} đổi giờ thành ${ThoiKhoaBieu.phut(b.bd)}", "Em dời lời dặn của sếp theo giờ mới.", "hiu-tmc"); return Result.success() }
        val v = d.viec(b.truc); val coMayChu = !Edition.chuan(c) && com.drtamphuc.aiteam.WidgetApiClient.canCall(c)
        val link = b.link.ifBlank { VaoLop.link(c, b.mon) }
        when (moc) {
            "truoc" -> {
                val x = LoiDan.baoTruoc(d, b.copy(link = link))
                val soan = if (LoiDan.Viec.XIN_TAI_LIEU in v) "Soạn tin" to Intent(c, OsActivity::class.java).setData(Uri.parse("aiteam://os/assistant")).putExtra("soanSan", "Soạn giúp tin nhắn ngắn, lễ phép xin thầy cô tài liệu buổi ${b.mon} hôm nay ${b.gio()}.").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP) else null
                bao(c, id, x.tieu, x.noi, "buoi-hoc", soan)
                if (LoiDan.Viec.TIM_TAI_LIEU in v && coMayChu && LoiDan.danhDau(c, "tim:$khoa")) runCatching {
                    com.drtamphuc.aiteam.os.data.Api(c).post("/api/jobs", JSONObject().put("command", "Tìm trong kho tài liệu đã nạp và biên bản các buổi trước những gì liên quan môn ${b.mon}, gom thành một trang ôn nhanh trước giờ học, ghi rõ lấy từ tài liệu nào. Không có thì nói không có.").put("mode", "quick").put("nguon", "tro-ly").put("maKhach", "dan-tim-$khoa"))
                }.onFailure { LoiDan.goDau(c, "tim:$khoa") }
            }
            "vao" -> if (b.truc && LoiDan.Viec.VAO_LOP in v && coMayChu && luc.isBefore(d.ngay.atTime(b.kt / 60, b.kt % 60))) {
                val vao = VaoLop.intent(c, b.mon, link)?.let { "Vào lớp" to it }
                if (!HopLich.hoTroBot(link)) { bao(c, id, "Em chưa vào được lớp ${b.mon}", "Lịch chưa có liên kết phòng. Sếp vào lớp trước, dán liên kết ở thẻ Buổi học là em vào ghi chú ngay.", "home", vao); return Result.success() }
                if (!LoiDan.danhDau(c, "vao:$khoa")) return Result.success()
                val het = d.ngay.atTime(b.kt / 60, b.kt % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val kq = runCatching { com.drtamphuc.aiteam.os.data.Api(c).post("/api/hop-online/tham-gia", JSONObject().put("url", link).put("ten", b.mon.take(120)).put("maxPhut", HopLich.maxPhut(het, System.currentTimeMillis()) ?: 60.0)) }
                if (kq.isFailure) {
                    LoiDan.goDau(c, "vao:$khoa")
                    if (runAttemptCount < 3) return Result.retry()
                    bao(c, id, "Em chưa vào được lớp ${b.mon}", "Máy chủ không nhận lời gọi. Sếp vào lớp và bấm ghi bài trên máy giúp em.", "buoi-hoc", vao)
                } else { NhatKy.ghi(c, "Vào lớp ${b.mon} ghi chú theo lời dặn"); bao(c, id, "Em đang vào lớp ${b.mon} để ghi chú", "Sếp nhớ tự vào điểm danh.", "assistant", vao) }
            }
            "mat" -> if (LoiDan.Viec.HOI_CO_MAT in v && com.drtamphuc.aiteam.os.lesson.LessonStore.dangHoc(c) == null)
                bao(c, id, "Sếp vào lớp ${b.mon} chưa?", if (b.truc) "Vào rồi thì yên tâm nghe, em lo phần ghi." else "Vào rồi thì bấm Ghi bài, em ghi và tóm tắt giúp.", "buoi-hoc",
                    "Ghi bài" to Intent(c, OsActivity::class.java).setData(Uri.parse("aiteam://os/buoi-hoc")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        return Result.success()
    }
}
