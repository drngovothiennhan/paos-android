package com.drtamphuc.aiteam.os.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/**
 * Lịch sử các cuộc trò chuyện với Trợ lý: lưu từng cuộc để xem lại và tiếp tục, tách khỏi danh sách Việc PAOS.
 * Phần thuần (không phụ thuộc giao diện) nằm ở đây để kiểm thử.
 */
object LichSuTroLy {
    const val TOI_DA = 60

    data class Luot(val hoi: String, val dap: String)
    /** [kieu] = "may" (AI trên máy) hoặc "chu" (qua máy chủ; [thread] để nối tiếp đúng cuộc đó). */
    data class Cuoc(val id: String, val tieuDe: String, val luc: Long, val kieu: String, val thread: String?, val luot: List<Luot>) {
        val maGoc get() = if (kieu == "chu") id.removeSuffix("-m") else id
    }

    fun tieuDe(hoi: String): String {
        val d = hoi.trim().lineSequence().firstOrNull().orEmpty().trim()
        return if (d.isBlank()) "Cuộc trò chuyện" else if (d.length <= 48) d else d.take(47).trimEnd() + "…"
    }

    /** Thêm hoặc thay cuộc cùng mã; cuộc chưa có lượt nào thì bỏ; mới nhất lên đầu; giữ tối đa [TOI_DA]. */
    fun luu(ds: List<Cuoc>, c: Cuoc): List<Cuoc> {
        if (c.luot.isEmpty()) return ds
        return (ds.filterNot { it.id == c.id } + c).sortedByDescending { it.luc }.take(TOI_DA)
    }

    fun xoa(ds: List<Cuoc>, id: String) = ds.filterNot { it.id == id }

    /** Chỉ khôi phục hai phần cùng mã cuộc. Cùng kênh không có nghĩa là dùng chung ngữ cảnh. */
    internal fun cungCuoc(ds: List<Cuoc>, c: Cuoc): Pair<Cuoc?, Cuoc?> {
        val conLai = ds.firstOrNull { it.maGoc == c.maGoc && it.kieu != c.kieu }
        return if (c.kieu == "may") c to conLai else conLai to c
    }

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()

    fun tim(ds: List<Cuoc>, q: String): List<Cuoc> {
        val k = fold(q.trim()); if (k.isEmpty()) return ds
        return ds.filter { c -> fold(c.tieuDe).contains(k) || c.luot.any { fold(it.hoi).contains(k) || fold(it.dap).contains(k) } }
    }

    fun json(ds: List<Cuoc>): String = JSONArray(ds.map { c ->
        JSONObject().put("id", c.id).put("t", c.tieuDe).put("l", c.luc).put("k", c.kieu).put("th", c.thread ?: "")
            .put("d", JSONArray(c.luot.map { JSONArray(listOf(it.hoi, it.dap)) }))
    }).toString()

    fun doc(s: String): List<Cuoc> = runCatching {
        val a = JSONArray(s)
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            val d = o.getJSONArray("d")
            Cuoc(o.getString("id"), o.getString("t"), o.getLong("l"), o.getString("k"), o.optString("th").ifBlank { null },
                (0 until d.length()).map { d.getJSONArray(it) }.map { Luot(it.getString(0), it.getString(1)) })
        }
    }.getOrDefault(emptyList())

    internal fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_lich_su_tro_ly", Context.MODE_PRIVATE)
    fun tai(c: Context): List<Cuoc> = doc(prefs(c).getString("ds", "[]") ?: "[]")
    internal fun kenh(c: Context) = KenhDuAn.doc(prefs(c).getString("kenh", null))

    @Synchronized internal fun datTenKenh(c: Context, ten: String, id: String? = null): String? {
        val (moi, ma) = kenh(c).datTen(ten, id) ?: return null
        prefs(c).edit().putString("kenh", moi.json()).apply()
        return ma
    }

    @Synchronized internal fun xepKenh(c: Context, cuoc: Cuoc, id: String) {
        if (tai(c).none { it.id == cuoc.id }) return
        prefs(c).edit().putString("kenh", kenh(c).xep(cuoc.maGoc, id).json()).apply()
    }

    @JvmOverloads
    @Synchronized fun ghi(c: Context, c2: Cuoc, kenhMoi: String = "") {
        if (c2.luot.isEmpty()) return
        val cu = tai(c)
        val ds = luu(cu, c2)
        val k = kenh(c)
        val moi = if (kenhMoi.isNotEmpty() && cu.none { it.maGoc == c2.maGoc }) k.xep(c2.maGoc, kenhMoi) else k
        prefs(c).edit().putString("ds", json(ds)).putString("kenh", moi.giu(ds).json()).apply()
        // D03: lượt đám mây xong thì xếp gửi lên máy chủ (laptop/PWA đọc tiếp).
        if (c2.kieu == "chu") runCatching { com.drtamphuc.aiteam.os.data.DongBoTroLy.ghiNhan(c, c2) }
    }

    /** D03: gộp lượt kéo từ máy chủ vào danh sách (không đẩy ngược lên). */
    @Synchronized internal fun gopTuMayChu(c: Context, doi: (List<Cuoc>) -> List<Cuoc>) {
        val cu = tai(c)
        val ds = doi(cu)
        if (ds == cu) return
        prefs(c).edit().putString("ds", json(ds)).putString("kenh", kenh(c).giu(ds).json()).apply()
    }

    @Synchronized fun bo(c: Context, id: String) {
        val ds = xoa(tai(c), id)
        prefs(c).edit().putString("ds", json(ds)).putString("kenh", kenh(c).giu(ds).json()).apply()
    }
}
