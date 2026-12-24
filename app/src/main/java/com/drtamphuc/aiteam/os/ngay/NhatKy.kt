package com.drtamphuc.aiteam.os.ngay

import android.content.Context
import com.drtamphuc.aiteam.os.data.Note
import com.drtamphuc.aiteam.os.data.Repository
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** "PAOS đã làm gì hôm nay": mỗi việc PAOS tự làm trên máy ghi một dòng, kèm cách trả lại như cũ khi có thể. Chỉ nằm trên máy, giữ 3 ngày. */
object NhatKy {
    /** Một bước trả lại: [kieu] = viec-them | viec-han | viec-xong | ghi-chu; [cu] = hạn cũ hoặc nội dung ghi chú. */
    data class Lui(val kieu: String, val id: String, val cu: String = "")
    data class Muc(val id: String, val luc: Long, val chu: String, val lui: List<Lui>, val daLui: Boolean = false)

    private const val TOI_DA = 80
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_nhat_ky", Context.MODE_PRIVATE)

    fun tai(c: Context): List<Muc> = runCatching {
        val a = JSONArray(prefs(c).getString("ds", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            val l = o.optJSONArray("l") ?: JSONArray()
            Muc(o.getString("i"), o.getLong("t"), o.getString("c"), (0 until l.length()).map { l.getJSONObject(it) }.map { Lui(it.getString("k"), it.getString("i"), it.optString("c")) }, o.optBoolean("x"))
        }
    }.getOrDefault(emptyList())

    fun homNay(c: Context, nay: LocalDate = LocalDate.now(), z: ZoneId = ZoneId.systemDefault()) =
        tai(c).filter { Instant.ofEpochMilli(it.luc).atZone(z).toLocalDate() == nay }.sortedByDescending { it.luc }
            // Cùng một lời báo lặp lại trong ngày thì kể một lần.
            .distinctBy { if (it.lui.isEmpty()) it.chu else it.id }

    @Synchronized private fun luu(c: Context, ds: List<Muc>) {
        val a = JSONArray()
        ds.sortedByDescending { it.luc }.filter { it.luc > System.currentTimeMillis() - 3 * 86_400_000L }.take(TOI_DA).forEach { m ->
            a.put(JSONObject().put("i", m.id).put("t", m.luc).put("c", m.chu).put("x", m.daLui)
                .put("l", JSONArray().apply { m.lui.forEach { put(JSONObject().put("k", it.kieu).put("i", it.id).put("c", it.cu)) } }))
        }
        prefs(c).edit().putString("ds", a.toString()).apply()
    }

    @Synchronized fun ghi(c: Context, chu: String, lui: List<Lui> = emptyList(), luc: Long = System.currentTimeMillis()): Muc {
        val m = Muc("$luc-${(chu + lui).hashCode()}", luc, chu.replace('\n', ' ').trim().take(160), lui)
        runCatching { luu(c, listOf(m) + tai(c).filter { it.id != m.id }) }
        return m
    }

    /** Trả lại như cũ. false: mọi thứ liên quan đã bị xoá hoặc sửa nơi khác. */
    suspend fun hoanTac(c: Context, repo: Repository, m: Muc): Boolean {
        var duoc = false
        for (l in m.lui) {
            if (l.kieu in DieuNhac.KIEU_LUI) { if (DieuNhac.traLai(c, repo, l)) duoc = true; continue }
            if (l.kieu == "ghi-chu") {
                val n = repo.dao.note(l.id) ?: repo.dao.allNotes().firstOrNull { !it.deleted && it.text == l.cu } ?: continue
                // Đã sửa thêm thì không xoá chữ của người dùng.
                if (n.text == l.cu) { repo.deleteNote(n.id); duoc = true }
                continue
            }
            val t = repo.dao.task(l.id) ?: repo.dao.allTasks().firstOrNull { it.localId == l.id } ?: continue
            when (l.kieu) {
                "viec-them" -> repo.xoaViec(t)
                "viec-han" -> repo.doiHan(t, l.cu)
                "viec-xong" -> repo.reopenTask(t)
                else -> continue
            }
            duoc = true
        }
        if (duoc) luu(c, tai(c).map { if (it.id == m.id) it.copy(daLui = true) else it })
        if (duoc) com.drtamphuc.aiteam.os.brain.SoLoi.ghi(c, "hoan_tac", m.chu)
        return duoc
    }

    fun luiGhiChu(n: Note) = Lui("ghi-chu", n.id, n.text)
}
