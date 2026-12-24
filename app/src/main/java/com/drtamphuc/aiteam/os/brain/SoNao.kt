package com.drtamphuc.aiteam.os.brain

import android.content.Context
import android.os.PowerManager
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.ai.LocalAi
import com.drtamphuc.aiteam.os.ai.ModelPack
import com.drtamphuc.aiteam.os.ai.Prompt
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.ChuKin
import com.drtamphuc.aiteam.os.device.Hardware
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** Sổ học của AI trên máy: bài mẫu, đề chờ thi, bảng điểm. Mã hoá trước khi ghi, chỉ nằm trên máy này. */
object SoNao {
    /** [bai]: bài máy làm; [kiem]: bài lúc làm thử (đã đưa cho người dùng) chứ không phải thi ngầm. */
    data class De(val id: String, val viec: NaoHoc.Viec, val hoi: String, val mau: String, val luc: Long, val that: Boolean, val bai: String? = null, val nao: String = "", val dung: List<String> = emptyList(), val kiem: Boolean = false, val lai: Boolean = false)
    data class So(val bai: List<NaoHoc.Bai> = emptyList(), val de: List<De> = emptyList(), val tien: Map<NaoHoc.Viec, NaoHoc.Tien> = emptyMap(),
        val cham: String = "", val dangCham: List<String> = emptyList(), val chamLuc: Long = 0, val ngay: String = "", val luotNgay: Int = 0,
        /** Bài sai được làm lại sau khi rút kinh nghiệm: bao nhiêu bài đã sửa đúng trên bao nhiêu bài làm lại. */
        val laiDung: Int = 0, val laiTong: Int = 0) {
        fun tien(v: NaoHoc.Viec) = tien[v] ?: NaoHoc.Tien()
    }

    private const val TEP = "nao-hoc.kin"
    private const val DE_TOI_DA = 60
    private const val LUOT_NGAY = 6
    private const val GIO = 3_600_000L
    @Volatile private var nho: So? = null
    /** Tăng mỗi lần sổ đổi, để màn đang mở vẽ lại. */
    var tick by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_nao_hoc", Context.MODE_PRIVATE)
    fun bat(c: Context) = prefs(c).getBoolean("bat", true)
    fun datBat(c: Context, b: Boolean) = prefs(c).edit().putBoolean("bat", b).apply()

    @Synchronized fun tai(c: Context): So = nho ?: runCatching {
        File(c.applicationContext.filesDir, TEP).takeIf { it.exists() }?.readText()?.let(ChuKin::mo)?.let(::doc) ?: So()
    }.getOrDefault(So()).also { nho = it }

    @Synchronized fun sua(c: Context, viec: (So) -> So): So {
        val moi = viec(tai(c)); if (moi == tai(c)) return moi
        // Không mã hoá được thì chỉ giữ trong bộ nhớ, không ghi chữ trần xuống máy.
        runCatching { ChuKin.dong(ghi(moi))?.let { k -> val f = File(c.applicationContext.filesDir, "$TEP.moi"); f.writeText(k); com.drtamphuc.aiteam.os.note.thayTep(f, File(c.applicationContext.filesDir, TEP)) } }
        nho = moi; tick++
        return moi
    }
    fun xoaHet(c: Context) { sua(c) { So() }; prefs(c).edit().putLong("moc_ls", System.currentTimeMillis()).apply() }
    internal fun quenBoNho() { nho = null }

    fun viec(c: Context, cau: String): NaoHoc.Viec? {
        // "Dịch sang tiếng Anh: tôi muốn xin nghỉ học": lời nhờ nằm trước dấu hai chấm, phần sau chỉ là chữ cần xử lý.
        val dau = cau.indexOf(':').takeIf { it in 4..60 }?.let { CachLam.loai(c, cau.take(it)) }
        return (dau ?: CachLam.loai(c, cau)).let { NaoHoc.viec(cau, it?.id, it?.nhom) }
    }

    // ---- 1. Học từ AI Team ----
    private fun sach(s: String) = s.lines().joinToString("\n") { d -> d.takeWhile(Char::isWhitespace) + ThuThapCa.lamSach(d) }.trim()

    /** AI Team vừa trả lời xong một câu đứng riêng: giữ làm bài mẫu và làm đề thi. Trả true khi có học. */
    fun hocTu(c: Context, id: String, hoi: String, dap: String, nay: Long = System.currentTimeMillis()): Boolean {
        if (!bat(c)) return false
        val v = viec(c, hoi) ?: return false
        val h = sach(hoi); val d = sach(dap)
        if (d.length !in 2..3000 || d.startsWith("⚠") || "@@" in d || NaoHoc.loiCung(v, h, d) != null) return false
        val truoc = tai(c)
        if (truoc.bai.any { it.id == id }) return false
        sua(c) { s ->
            s.copy(bai = NaoHoc.themBai(s.bai, NaoHoc.Bai(id, v, h, d, nay)),
                de = (s.de.filterNot { !it.kiem && it.bai == null && NaoHoc.trung(it.hoi, h) } + De(id, v, h, d, nay, that = true)).let { catDe(it, s) })
        }
        return true
    }

    // Lời máy chủ tự sinh (lịch chạy, chấm bài, tra cứu kèm trang) không phải câu người dùng nhờ.
    private val MAY_SINH = Regex("^(Chấm bài cho AI|\\[|Tóm tắt buổi học:|Kiểm tra mail|Gom thông báo)|\\.js\\b|\\.json\\b|bo-nho/|@@")

    /** Học từ lịch sử AI Team: mọi việc đã xong ở bóng chat, máy tính, máy khác, không chỉ câu hỏi lúc màn Trợ lý đang mở. Trả số bài mới. */
    fun hocLichSu(c: Context, viec: (Boolean) -> JSONArray = { du -> Api(c).getArray(if (du) "/api/jobs?lite=0" else "/api/jobs?lite=1") }): Int {
        if (!bat(c)) return 0
        val moc = prefs(c).getLong("moc_ls", 0L)
        val a = viec(moc == 0L)
        val ds = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optString("status") == "done" && it.optLong("finishedAt") > moc }.sortedBy { it.optLong("finishedAt") }
        if (ds.isEmpty()) return 0
        val co = tai(c).bai.mapTo(HashSet()) { it.id }
        val moi = ds.mapNotNull { j ->
            val id = j.optString("id"); val hoi = j.optString("command"); val dap = j.optString("report")
            if (id.isEmpty() || id in co || j.optBoolean("truncated") || (j.optJSONArray("files")?.length() ?: 0) > 0 || (j.optJSONArray("attachments")?.length() ?: 0) > 0 || MAY_SINH.containsMatchIn(hoi)) return@mapNotNull null
            if (j.optString("followUp").isNotEmpty() && !TachViec.docLap(hoi)) return@mapNotNull null
            val v = viec(c, hoi) ?: return@mapNotNull null
            val h = sach(hoi); val d = sach(dap)
            if (d.length !in 2..3000 || d.startsWith("⚠") || "@@" in d || NaoHoc.loiCung(v, h, d) != null) null else NaoHoc.Bai(id, v, h, d, j.optLong("finishedAt"))
        }
        if (moi.isNotEmpty()) sua(c) { s -> moi.fold(s) { x, b -> x.copy(bai = NaoHoc.themBai(x.bai, b),
            de = (x.de.filterNot { !it.kiem && it.bai == null && NaoHoc.trung(it.hoi, b.hoi) } + De(b.id, b.viec, b.hoi, b.dap, b.luc, that = true)).let { catDe(it, x) }) } }
        prefs(c).edit().putLong("moc_ls", ds.last().optLong("finishedAt")).apply()
        return moi.size
    }

    // ---- Dùng bài học ngay, không đợi thi đỗ ----
    /** Câu gần như trùng một câu AI Team đã trả lời tốt: đưa lại đúng câu đó. */
    fun daHoc(c: Context, cau: String): String? {
        if (!bat(c)) return null
        val v = viec(c, cau)?.takeIf { it == NaoHoc.Viec.DICH || it == NaoHoc.Viec.GIAI_THICH || it == NaoHoc.Viec.HOI_CHUNG } ?: return null
        return tai(c).bai.filter { it.viec == v && NaoHoc.trung(it.hoi, cau) }.maxByOrNull { it.luc }?.dap
    }
    /** Điều rút ra từ bài sai và bài mẫu gần nhất, kèm vào lời nhắc khi AI trên máy trả lời. */
    fun khoiNho(c: Context, cau: String, lon: Boolean): String {
        if (!bat(c)) return ""
        val v = viec(c, cau) ?: return ""; val s = tai(c); val t = s.tien(v)
        val mau = if (NaoHoc.nenMau(t, lon, false)) NaoHoc.nhoLai(s.bai, v, cau, System.currentTimeMillis(), 2) else emptyList()
        return if (t.rut.isEmpty() && mau.isEmpty()) "" else "\n\n" + NaoHoc.loiNhac(v, "", mau, t.rut, if (lon) 2400 else 700)
    }
    private fun catDe(ds: List<De>, s: So): List<De> { var r = ds; while (r.size > DE_TOI_DA) r = r - (r.firstOrNull { it.id !in s.dangCham && !it.kiem } ?: r.first()); return r }

    // ---- 2. Máy tự làm: thi ngầm và làm thật đi chung một đường, nên điểm thi đúng với lúc làm thật ----
    fun nao(c: Context): ModelPack? = when { ModelPack.installed(c, ModelPack.PRO) -> ModelPack.PRO; ModelPack.installed(c, ModelPack.BRAIN) -> ModelPack.BRAIN; else -> null }
    private fun maNao(c: Context, p: ModelPack) = p.id + ":" + ModelPack.installedSha(c, p).take(12)

    /** Test thay chỗ gọi mô hình. */
    internal var hoiMay: suspend (Context, ModelPack, String, String, () -> Boolean) -> String = { c, p, cau, he, dung ->
        var r = ""
        LocalAi.ask(c.applicationContext, p, cau, he, noThink = true).collect { r = it; if (dung()) { LocalAi.stop(); throw CancellationException("nhuong nguoi dung") } }
        Prompt.clean(r).trim()
    }

    data class Lam(val bai: String, val dung: List<String>, val chep: Boolean = false)
    suspend fun lam(c: Context, v: NaoHoc.Viec, hoi: String, p: ModelPack, tru: String? = null, thi: Boolean = false, nay: Long = System.currentTimeMillis(), dung: () -> Boolean = { false }): Lam {
        val s = tai(c)
        val mau = if (NaoHoc.nenMau(s.tien(v), p == ModelPack.PRO, thi)) NaoHoc.nhoLai(s.bai, v, hoi, nay, if (p == ModelPack.PRO) 3 else 2, tru) else emptyList()
        val nhac = NaoHoc.loiNhac(v, if (p == ModelPack.PRO) CachLam.khoi(c, hoi) else "", mau, s.tien(v).rut, if (p == ModelPack.PRO) 4000 else 1500)
        val he = if (p == ModelPack.PRO && ModelPack.laAI(c)) TroLyBrain.heThong(LocalDate.now(), nhac, ai = true) else if (p == ModelPack.PRO) "Bạn là PAOS, trợ lý trên điện thoại. Trả lời tiếng Việt, đúng và đủ ý. Không chắc thì nói không chắc.\n\n$nhac" else TroLyBrain.heThong(LocalDate.now(), nhac)
        val bai = hoiMay(c, p, hoi, he, dung)
        return Lam(bai, mau.map { it.id }, NaoHoc.chepMau(hoi, bai, mau))
    }

    // ---- 3. Làm thật khi đã được phép ----
    fun duocLam(c: Context, cau: String): NaoHoc.Viec? {
        if (!bat(c)) return null
        val v = viec(c, cau)?.takeIf { NaoHoc.duocLam(tai(c).tien(it)) } ?: return null
        val p = nao(c) ?: return null
        return v.takeIf { tai(c).tien(v).nao == maNao(c, p) }
    }

    /** Câu trả lời của máy, hoặc null khi tự thấy chưa ổn (nơi gọi giao AI Team như thường). */
    suspend fun traLoi(c: Context, v: NaoHoc.Viec, cau: String): String? {
        val p = nao(c) ?: return null
        val l = runCatching { withTimeoutOrNull(45_000) { lam(c, v, cau, p) } }.getOrElse { if (it is CancellationException) throw it; null } ?: return null
        if (l.chep || NaoHoc.loiCung(v, cau, l.bai) != null) return null
        sua(c) { s ->
            val t = s.tien(v)
            val de = if (NaoHoc.canKiem(t)) s.de + De("thu-" + UUID.randomUUID(), v, sach(cau), "", System.currentTimeMillis(), true, sach(l.bai), t.nao, l.dung, kiem = true) else s.de
            s.copy(de = catDe(de, s), tien = s.tien + (v to t.copy(soThu = t.soThu + 1)))
        }
        return l.bai
    }

    /** Người dùng chê hoặc nhờ AI Team làm lại câu máy vừa tự làm: tính là sai ngay, không đợi chấm. */
    fun biChe(c: Context, cau: String) {
        val v = viec(c, cau) ?: return
        if (!NaoHoc.duocLam(tai(c).tien(v))) return
        val h = sach(cau)
        sua(c) { s ->
            s.copy(de = s.de.filterNot { it.kiem && it.hoi == h }, tien = s.tien + (v to NaoHoc.ghiThu(s.tien(v), NaoHoc.Ket(false, true, System.currentTimeMillis()))))
        }
    }

    // ---- 4. Ôn bài lúc rảnh ----
    /** Chỉ ôn khi máy đang sạc, mát, tắt màn hình và còn dư bộ nhớ: không giành máy và không làm nóng máy. */
    fun nenOn(sac: Boolean, nong: Int, dangDung: Boolean, trong: Long): Boolean = sac && nong == 0 && !dangDung && trong >= 2_500_000_000L

    suspend fun onNen(c: Context) {
        if (!bat(c) || Edition.chuan(c)) return
        runCatching { hocLichSu(c) }
        nhanDiem(c)
        val d = Hardware.snapshot(c); val pm = c.getSystemService(PowerManager::class.java)
        val nha = com.drtamphuc.aiteam.os.ai.GiuMoHinh.boNho(c)
        if (nenOn(d.charging, d.thermal, pm.isInteractive, nha.availMem)) { val het = System.currentTimeMillis() + 6 * 60_000L; try { on(c, 8) { pm.isInteractive || System.currentTimeMillis() > het } } finally { LocalAi.xongViecNen() } }
        guiCham(c)
    }

    /** Làm [n] đề ở việc gần được phép nhất. Trả số bài đã làm. */
    suspend fun on(c: Context, n: Int, dung: () -> Boolean = { false }): Int {
        val p = nao(c) ?: return 0
        val ma = maNao(c, p)
        sua(c) { s -> s.copy(tien = s.tien.mapValues { NaoHoc.doiNao(it.value, ma) }) }
        var lam = 0
        val cho = tai(c).let { s -> s.de.filter { it.bai == null && !it.kiem && !NaoHoc.quaSuc(s.tien(it.viec)) }.sortedWith(compareByDescending<De> { NaoHoc.tienDo(s.tien(it.viec)) }.thenBy { it.luc }) }.take(n)
        for (d in cho) {
            if (dung()) break
            val r = try { withTimeoutOrNull(90_000) { lam(c, d.viec, d.hoi, p, tru = d.id, thi = true, dung = dung) } } catch (e: CancellationException) { if (dung()) break else throw e } catch (_: Throwable) { break } ?: Lam("", emptyList())
            lam++
            val loi = if (r.chep) "chép lại bài mẫu" else NaoHoc.loiCung(d.viec, d.hoi, r.bai, d.mau)
            sua(c) { s ->
                val t = NaoHoc.doiNao(s.tien(d.viec), ma)
                if (loi != null) ketQua(s.copy(tien = s.tien + (d.viec to t)), d.copy(nao = ma, dung = r.dung), false, "Đừng để $loi.", System.currentTimeMillis())
                else s.copy(de = s.de.map { if (it.id == d.id) it.copy(bai = r.bai, nao = ma, dung = r.dung) else it }, tien = s.tien + (d.viec to t))
            }
        }
        return lam
    }

    internal fun ketQua(s: So, d: De, dat: Boolean, rut: String, nay: Long): So {
        // Bài làm lại chỉ cho biết đã sửa được chưa. Không cộng vào điểm thi, vì đề này máy đã được nhắc chỗ sai.
        if (d.lai) return s.copy(de = s.de.filterNot { it.id == d.id }, laiDung = s.laiDung + if (dat) 1 else 0, laiTong = s.laiTong + 1,
            tien = if (dat) s.tien else s.tien + (d.viec to NaoHoc.themRut(s.tien(d.viec), rut)))
        val t0 = s.tien(d.viec).let { if (d.nao.isEmpty() || d.nao == it.nao) NaoHoc.ghiCach(it, d.dung.isNotEmpty(), dat) else it }
        // Bài lúc làm thử mà quyền đã rút, hoặc bài của mô hình cũ, thì chỉ dùng để rút kinh nghiệm.
        val t1 = if ((d.kiem && !NaoHoc.duocLam(t0)) || (d.nao.isNotEmpty() && d.nao != t0.nao)) t0 else NaoHoc.ghiThi(t0, NaoHoc.Ket(dat, d.that, nay))
        val lai = if (dat || d.kiem) emptyList() else listOf(d.copy(bai = null, dung = emptyList(), lai = true))
        return s.copy(de = s.de.filterNot { it.id == d.id } + lai, bai = s.bai.map { if (it.id in d.dung) NaoHoc.cung(it, dat, nay) else it },
            tien = s.tien + (d.viec to if (dat) t1 else NaoHoc.themRut(t1, rut)))
    }

    // ---- 5. AI Team chấm, gom nhiều bài một lượt ----
    internal var gui: (Context, String) -> String = { c, de -> Api(c).post("/api/jobs", JSONObject().put("command", de).put("mode", "quick").put("imLang", true).put("maKhach", "cham-" + UUID.randomUUID())).getString("id") }
    /** Trạng thái và chữ trả lời của lượt chấm. */
    internal var xem: (Context, String) -> Pair<String, String> = { c, id -> Api(c).getObject("/api/jobs/tra?id=" + java.net.URLEncoder.encode(id, "UTF-8")).let { o -> (o.optJSONObject("viec") ?: o).let { it.optString("status") to it.optString("report") } } }

    fun guiCham(c: Context, nay: Long = System.currentTimeMillis(), ep: Boolean = false) {
        val s = tai(c); val hom = LocalDate.now().toString()
        if (s.cham.isNotEmpty() || (s.ngay == hom && s.luotNgay >= LUOT_NGAY)) return
        val cho = s.de.filter { it.bai != null }.sortedByDescending { it.kiem }.take(8)
        if (cho.isEmpty() || (!ep && cho.size < 5 && nay - cho.minOf { it.luc } < 12 * GIO)) return
        val id = runCatching { gui(c, NaoHoc.deCham(cho.map { NaoHoc.Nop(it.id, it.hoi, it.mau.ifBlank { "(không có, tự đánh giá theo yêu cầu)" }, it.bai!!) })) }.getOrNull() ?: return
        sua(c) { it.copy(cham = id, dangCham = cho.map { d -> d.id }, chamLuc = nay, ngay = hom, luotNgay = if (it.ngay == hom) it.luotNgay + 1 else 1) }
    }

    fun nhanDiem(c: Context, nay: Long = System.currentTimeMillis()) {
        val s = tai(c); if (s.cham.isEmpty()) return
        val (tt, chu) = runCatching { xem(c, s.cham) }.getOrElse { if (nay - s.chamLuc > 24 * GIO) sua(c) { it.copy(cham = "", dangCham = emptyList()) }; return }
        if (tt != "done" && tt != "error" && nay - s.chamLuc < 6 * GIO) return
        val diem = if (tt == "done") NaoHoc.docCham(chu, s.dangCham.size) else null
        val truoc = s.tien
        val sau = sua(c) { cu ->
            var m = cu.copy(cham = "", dangCham = emptyList())
            diem?.forEach { k -> m.de.firstOrNull { it.id == cu.dangCham[k.so - 1] }?.let { d -> m = ketQua(m, d, k.dat, k.rut, nay) } }
            m
        }
        NaoHoc.Viec.entries.forEach { v ->
            val a = truoc[v]?.buoc ?: NaoHoc.Buoc.DANG_HOC; val b = sau.tien(v).buoc
            if (a == b) return@forEach
            if (b == NaoHoc.Buoc.XIN_PHEP) bao(c, v, "Em xin làm thử: ${v.ten.lowercase()}", "Em làm đạt ${sau.tien(v).dung}/${sau.tien(v).thi.size} bài do AI Team chấm. Chạm để xem bài và quyết định.")
            else if (b == NaoHoc.Buoc.DANG_HOC && a != NaoHoc.Buoc.XIN_PHEP) bao(c, v, "Em xin học lại: ${v.ten.lowercase()}", "Vài bài gần đây chưa đạt nên em trả việc này cho AI Team và học thêm.")
        }
    }

    fun choPhep(c: Context, v: NaoHoc.Viec) { sua(c) { it.copy(tien = it.tien + (v to NaoHoc.choPhep(it.tien(v)))) } }
    fun deSau(c: Context, v: NaoHoc.Viec) { sua(c) { it.copy(tien = it.tien + (v to NaoHoc.deSau(it.tien(v), System.currentTimeMillis()))) } }
    fun rutQuyen(c: Context, v: NaoHoc.Viec) { sua(c) { it.copy(tien = it.tien + (v to NaoHoc.rutQuyen(it.tien(v)))) } }

    private fun bao(c: Context, v: NaoHoc.Viec, tieu: String, chu: String) { runCatching {
        val nm = c.getSystemService(android.app.NotificationManager::class.java)
        nm.createNotificationChannel(android.app.NotificationChannel("paos_nao_hoc", "PAOS tự học", android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("paos://os/nao")).setClass(c, com.drtamphuc.aiteam.os.OsActivity::class.java)
        nm.notify(4400 + v.ordinal, androidx.core.app.NotificationCompat.Builder(c, "paos_nao_hoc").setSmallIcon(R.drawable.lu_sparkles).setContentTitle(tieu).setContentText(chu)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(chu)).setAutoCancel(true)
            .setContentIntent(android.app.PendingIntent.getActivity(c, 4400 + v.ordinal, i, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)).build())
    } }

    // ---- Ghi, đọc ----
    private fun ghiKet(ds: List<NaoHoc.Ket>) = JSONArray(ds.map { JSONArray(listOf(if (it.dat) 1 else 0, if (it.that) 1 else 0, it.luc)) })
    private fun docKet(a: JSONArray?) = a?.let { x -> (0 until x.length()).map { x.getJSONArray(it) }.map { NaoHoc.Ket(it.getInt(0) == 1, it.getInt(1) == 1, it.getLong(2)) } }.orEmpty()
    private fun chuoi(a: JSONArray?) = a?.let { x -> (0 until x.length()).map { x.getString(it) } }.orEmpty()
    private inline fun <T> doi(a: JSONArray?, f: (JSONObject) -> T): List<T> = a?.let { x -> (0 until x.length()).mapNotNull { i -> runCatching { f(x.getJSONObject(i)) }.getOrNull() } }.orEmpty()

    internal fun ghi(s: So): String = JSONObject().put("ban", 1)
        .put("bai", JSONArray(s.bai.map { JSONObject().put("id", it.id).put("v", it.viec.name).put("h", it.hoi).put("d", it.dap).put("l", it.luc).put("b", it.ben).put("o", it.onLuc).put("n", it.lan) }))
        .put("de", JSONArray(s.de.map { JSONObject().put("id", it.id).put("v", it.viec.name).put("h", it.hoi).put("m", it.mau).put("l", it.luc).put("t", it.that).put("b", it.bai ?: JSONObject.NULL).put("n", it.nao).put("u", JSONArray(it.dung)).put("k", it.kiem).put("la", it.lai) }))
        .put("tien", JSONArray(s.tien.map { (v, t) -> JSONObject().put("v", v.name).put("b", t.buoc.name).put("r", t.vong).put("thi", ghiKet(t.thi)).put("thu", ghiKet(t.thu)).put("n", t.nao).put("rut", JSONArray(t.rut)).put("h", t.hoanDen).put("s", t.soThu).put("c", JSONArray(listOf(t.coMau.dung, t.coMau.tong, t.khongMau.dung, t.khongMau.tong))) }))
        .put("cham", s.cham).put("dc", JSONArray(s.dangCham)).put("cl", s.chamLuc).put("ng", s.ngay).put("ln", s.luotNgay).put("ld", s.laiDung).put("lt", s.laiTong).toString()

    internal fun doc(chu: String): So = JSONObject(chu).let { o -> So(
        doi(o.optJSONArray("bai")) { NaoHoc.Bai(it.getString("id"), NaoHoc.Viec.valueOf(it.getString("v")), it.getString("h"), it.getString("d"), it.getLong("l"), it.getDouble("b"), it.getLong("o"), it.getInt("n")) },
        doi(o.optJSONArray("de")) { De(it.getString("id"), NaoHoc.Viec.valueOf(it.getString("v")), it.getString("h"), it.getString("m"), it.getLong("l"), it.getBoolean("t"), if (it.isNull("b")) null else it.getString("b"), it.getString("n"), chuoi(it.optJSONArray("u")), it.getBoolean("k"), it.optBoolean("la")) },
        doi(o.optJSONArray("tien")) { NaoHoc.Viec.valueOf(it.getString("v")) to NaoHoc.Tien(NaoHoc.Buoc.valueOf(it.getString("b")), it.getInt("r"), docKet(it.optJSONArray("thi")), docKet(it.optJSONArray("thu")), it.getString("n"), chuoi(it.optJSONArray("rut")), it.optLong("h"), it.optInt("s"),
            it.optJSONArray("c")?.let { a -> NaoHoc.Diem(a.getInt(0), a.getInt(1)) } ?: NaoHoc.Diem(), it.optJSONArray("c")?.let { a -> NaoHoc.Diem(a.getInt(2), a.getInt(3)) } ?: NaoHoc.Diem()) }.toMap(),
        o.optString("cham"), chuoi(o.optJSONArray("dc")), o.optLong("cl"), o.optString("ng"), o.optInt("ln"), o.optInt("ld"), o.optInt("lt")) }
}
