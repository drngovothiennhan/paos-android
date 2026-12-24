package com.drtamphuc.aiteam.os.data

import android.content.Context
import com.drtamphuc.aiteam.os.ui.LichSuTroLy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * D03 · Đồng bộ lịch sử Trợ lý (phần qua máy chủ) với `/api/tro-ly/lich-su`, để laptop/PWA đọc tiếp và máy khác kéo về.
 * - Chỉ cuộc kiểu "chu" (đám mây). Lượt AI trên máy trả lời lúc mất mạng được gộp vào cuộc chính khi có mạng lại rồi mới gửi.
 * - Mã lượt cố định theo cuộc + thứ tự: `<khoá cuộc>:<i>:h|d` ⇒ gửi lại bao nhiêu lần máy chủ cũng chỉ giữ một.
 * - Gửi lỗi (mất mạng) thì để trong hàng chờ trên máy, lần ghi sau hoặc SyncWorker gửi tiếp.
 * Bản chuẩn (không nối máy chủ) không làm gì.
 */
object DongBoTroLy {
    const val TK = "chu"
    const val TOI_DA_CHO = 1000
    private const val GIAN_CACH_KEO_MS = 60_000L

    data class LuotGui(val id: String, val vai: String, val chu: String, val luc: Long, val viec: String?)
    data class LuotNhan(val id: String, val vai: String, val chu: String, val luc: Long, val viec: String?)
    data class Nhom(val khoa: String, val thread: String?, val luot: List<LichSuTroLy.Luot>, val luc: Long)

    private val MA_LUOT = Regex("""^([A-Za-z0-9_-]+):(\d+):([hd])$""")

    /** Khoá cuộc an toàn cho mã lượt máy chủ ([A-Za-z0-9_.:-]{6,80}). */
    fun khoa(maGoc: String): String = maGoc.replace(Regex("[^A-Za-z0-9_-]"), "_").take(60).ifBlank { "cuoc" }

    /** Lượt cần gửi của một cuộc đám mây, bắt đầu từ lượt thứ [tu]. Lượt chưa có trả lời thì chưa gửi. */
    fun luotCanGui(c: LichSuTroLy.Cuoc, tu: Int = 0): List<LuotGui> {
        if (c.kieu != "chu") return emptyList()
        val k = khoa(c.maGoc)
        return c.luot.withIndex().drop(tu.coerceAtLeast(0)).filter { it.value.hoi.isNotBlank() && it.value.dap.isNotBlank() }.flatMap { (i, l) ->
            listOf(
                LuotGui("$k:$i:h", "nguoi", l.hoi, c.luc + 2L * i, c.thread),
                LuotGui("$k:$i:d", "tro-ly", l.dap, c.luc + 2L * i + 1, c.thread),
            )
        }
    }

    fun jsonGui(ds: List<LuotGui>, thietBi: String): JSONObject = JSONObject().put("tk", TK).put("thietBi", thietBi.take(40))
        .put("luot", JSONArray(ds.map { l -> JSONObject().put("id", l.id).put("vai", l.vai).put("chu", l.chu).put("luc", l.luc).apply { l.viec?.takeIf { it.isNotBlank() }?.let { put("viec", it.take(40)) } } }))

    private fun luuCho(ds: List<LuotGui>): String = JSONArray(ds.map { l ->
        JSONObject().put("id", l.id).put("vai", l.vai).put("chu", l.chu).put("luc", l.luc).put("viec", l.viec ?: "")
    }).toString()

    private fun docCho(s: String?): List<LuotGui> = runCatching {
        val a = JSONArray(s ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it) }.map { LuotGui(it.getString("id"), it.getString("vai"), it.getString("chu"), it.optLong("luc"), it.optString("viec").ifBlank { null }) }
    }.getOrDefault(emptyList())

    /** Thêm vào hàng chờ, bỏ mã đã có, giữ tối đa [TOI_DA_CHO] lượt mới nhất. */
    fun themCho(cho: List<LuotGui>, moi: List<LuotGui>): List<LuotGui> {
        val co = cho.map { it.id }.toHashSet()
        return (cho + moi.filter { co.add(it.id) }).takeLast(TOI_DA_CHO)
    }

    fun docLuot(j: JSONObject?): List<LuotNhan> {
        val a = j?.optJSONArray("luot") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val id = o.optString("id"); val vai = o.optString("vai"); val chu = o.optString("chu")
            if (id.isBlank() || vai !in setOf("nguoi", "tro-ly") || chu.isBlank()) null
            else LuotNhan(id, vai, chu, o.optLong("luc"), o.optString("viec").takeUnless { it.isBlank() || it == "null" })
        }
    }

    /**
     * Gom lượt máy chủ thành từng cuộc. Mã theo mẫu của app → đúng cuộc, đúng thứ tự.
     * Mã lạ (thiết bị khác) → gom theo `viec` (mã luồng), không có thì vào nhóm "khac", ghép hỏi–đáp theo thời gian.
     */
    fun gom(ds: List<LuotNhan>): List<Nhom> {
        data class Vi(val khoa: String, val thuTu: Long, val laHoi: Boolean, val l: LuotNhan)
        val vi = ds.map { l ->
            val m = MA_LUOT.matchEntire(l.id)
            if (m != null) Vi(m.groupValues[1], m.groupValues[2].toLong(), m.groupValues[3] == "h", l)
            else Vi(l.viec?.let { khoa(it) } ?: "khac", -1, l.vai == "nguoi", l)
        }
        return vi.groupBy { it.khoa }.map { (k, xs) ->
            val luot = ArrayList<LichSuTroLy.Luot>()
            val theoMa = xs.filter { it.thuTu >= 0 }.groupBy { it.thuTu }.toSortedMap()
            for ((_, cap) in theoMa) {
                val h = cap.firstOrNull { it.laHoi }?.l?.chu; val d = cap.firstOrNull { !it.laHoi }?.l?.chu
                if (!h.isNullOrBlank() && !d.isNullOrBlank()) luot += LichSuTroLy.Luot(h, d)
            }
            var hoi: String? = null
            for (x in xs.filter { it.thuTu < 0 }.sortedBy { it.l.luc }) {
                if (x.laHoi) hoi = x.l.chu else if (hoi != null) { luot += LichSuTroLy.Luot(hoi, x.l.chu); hoi = null }
            }
            Nhom(k, xs.firstNotNullOfOrNull { it.l.viec }, luot, xs.maxOf { it.l.luc })
        }.filter { it.luot.isNotEmpty() }
    }

    /** Hợp hai danh sách lượt: giữ thứ tự trên máy, thêm lượt máy chủ chưa có (so cả câu hỏi lẫn trả lời). */
    fun gopLuot(may: List<LichSuTroLy.Luot>, chu: List<LichSuTroLy.Luot>): List<LichSuTroLy.Luot> {
        val co = may.toHashSet()
        val them = chu.filter { co.add(it) }
        return if (them.isEmpty()) may else may + them
    }

    /** Gộp các nhóm vào danh sách cuộc trên máy. Cuộc mới (bắt đầu ở thiết bị khác) được thêm với mã "<khoá>-m". */
    fun gopCuoc(ds: List<LichSuTroLy.Cuoc>, nhom: List<Nhom>): List<LichSuTroLy.Cuoc> {
        var kq = ds
        for (g in nhom) {
            val cu = kq.firstOrNull { it.kieu == "chu" && khoa(it.maGoc) == g.khoa }
            val moi = if (cu != null) {
                val luot = gopLuot(cu.luot, g.luot)
                if (luot == cu.luot && (cu.thread != null || g.thread == null)) continue
                cu.copy(luot = luot, thread = cu.thread ?: g.thread)
            } else LichSuTroLy.Cuoc(g.khoa + "-m", LichSuTroLy.tieuDe(g.luot.first().hoi), g.luc, "chu", g.thread, g.luot)
            kq = LichSuTroLy.luu(kq, moi)
        }
        return kq
    }

    // ───────── Phần chạy trên máy (lưu hàng chờ, gọi máy chủ) ─────────

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_dong_bo_tro_ly", Context.MODE_PRIVATE)
    private fun coMayChu(c: Context) = !com.drtamphuc.aiteam.os.Edition.chuan(c)

    /** Gọi từ LichSuTroLy.ghi sau mỗi lượt đám mây xong: xếp lượt mới vào hàng chờ rồi gửi nền. */
    fun ghiNhan(c: Context, cuoc: LichSuTroLy.Cuoc) {
        if (cuoc.kieu != "chu" || !coMayChu(c)) return
        val app = c.applicationContext
        synchronized(this) {
            val p = prefs(app)
            val k = "gui_" + khoa(cuoc.maGoc)
            val da = p.getInt(k, 0).let { if (it > cuoc.luot.size) 0 else it }
            val moi = luotCanGui(cuoc, da)
            if (moi.isEmpty() && da == cuoc.luot.size) return
            p.edit().putString("cho", luuCho(themCho(docCho(p.getString("cho", null)), moi))).putInt(k, cuoc.luot.size).apply()
        }
        scope.launch { runCatching { day(app) } }
    }

    /** Gửi hết hàng chờ (chạy trên luồng nền). Trả số lượt máy chủ đã nhận hoặc đã có. */
    fun day(c: Context): Int {
        if (!coMayChu(c)) return 0
        val api = Api(c.applicationContext)
        var tong = 0
        repeat(10) {
            val lo = synchronized(this) { docCho(prefs(c).getString("cho", null)).take(200) }
            if (lo.isEmpty()) return tong
            val r = try { api.post("/api/tro-ly/lich-su", jsonGui(lo, android.os.Build.MODEL ?: "android")) }
            catch (e: Rejected) {
                // Máy chủ từ chối hẳn (dữ liệu sai): bỏ lô này để không kẹt hàng chờ mãi.
                synchronized(this) { val ids = lo.map { it.id }.toHashSet(); prefs(c).edit().putString("cho", luuCho(docCho(prefs(c).getString("cho", null)).filter { it.id !in ids })).apply() }
                return tong
            }
            if (!r.optBoolean("ok", true)) return tong
            tong += r.optInt("nhan") + r.optInt("trung")
            synchronized(this) {
                val ids = lo.map { it.id }.toHashSet()
                prefs(c).edit().putString("cho", luuCho(docCho(prefs(c).getString("cho", null)).filter { it.id !in ids })).apply()
            }
        }
        return tong
    }

    /**
     * Kéo lượt mới từ máy chủ và gộp vào lịch sử trên máy (chạy trên luồng nền). Mở danh sách lịch sử là gọi;
     * cách nhau ít nhất 60 giây trừ khi [ep]. Trả số cuộc được thêm/cập nhật.
     */
    fun keo(c: Context, ep: Boolean = false): Int {
        if (!coMayChu(c)) return 0
        val p = prefs(c)
        val now = System.currentTimeMillis()
        synchronized(this) {
            if (!ep && now - p.getLong("keo_luc", 0L) < GIAN_CACH_KEO_MS) return 0
            p.edit().putLong("keo_luc", now).apply()
        }
        runCatching { day(c) }
        val moc = p.getLong("moc", 0L)
        val j = Api(c.applicationContext).getObject("/api/tro-ly/lich-su?tk=$TK&sau=$moc&n=500")
        val nhom = gom(docLuot(j))
        var doi = 0
        if (nhom.isNotEmpty()) LichSuTroLy.gopTuMayChu(c) { ds ->
            val kq = gopCuoc(ds, nhom)
            doi = kq.count { it !in ds }
            kq
        }
        synchronized(this) {
            val e = p.edit().putLong("moc", maxOf(moc, j.optLong("moc", moc)))
            // Lượt vừa kéo về đã có trên máy chủ: đánh dấu đã gửi để không gửi lại dưới mã khác.
            LichSuTroLy.tai(c).filter { it.kieu == "chu" }.forEach { cuoc ->
                if (nhom.any { it.khoa == khoa(cuoc.maGoc) }) e.putInt("gui_" + khoa(cuoc.maGoc), cuoc.luot.size)
            }
            e.apply()
        }
        return doi
    }
}
