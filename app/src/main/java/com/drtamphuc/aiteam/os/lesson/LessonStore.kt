package com.drtamphuc.aiteam.os.lesson

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Dữ liệu một cuộc họp: PDF, trang theo thời gian, ghi chú tay, ghi nhanh có mốc giờ, tệp ghi âm.
 * Lưu thành JSON NGAY từ lúc bắt đầu và sau mỗi thay đổi: thoát app, tắt màn hình hay dừng từ thông báo vẫn không mất,
 * vào lại thì khôi phục đúng PDF đang xem. Cuộc họp được giữ lại trên máy để xem lại (thư viện "Đã lưu").
 */
object LessonStore {
    /** Một mốc ghi nhanh: giây trong bản ghi, trang PDF lúc đó, loại (quan-trong, dinh-nghia, cau-hoi, thi, ghi) và chữ. */
    data class GhiNhanh(val s: Int, val p: Int?, val loai: String, val chu: String)

    data class Meta(
        val token: String,
        val title: String,
        /** Lúc bấm bắt đầu (ms); khớp với bản ghi âm theo tiêu đề và thời điểm. */
        val t0: Long,
        val pdfFile: String?,
        /** (giây từ lúc ghi, số trang bắt đầu hiện) */
        val pages: List<Pair<Int, Int>>,
        val notes: String,
        val pdfId: String? = null,
        val noteId: String? = null,
        /** Đã gửi lên máy chủ xong (bản chủ máy chủ). */
        val done: Boolean = false,
        val ghi: List<GhiNhanh> = emptyList(),
        /** Tên tệp ghi âm (trong thư mục ghi âm của app). */
        val audio: String? = null,
        /** Độ dài bản ghi (giây), có khi đã kết thúc. */
        val dur: Int = 0,
        /** Đã bấm Kết thúc (hoặc dừng ghi âm từ thông báo). */
        val ketThuc: Boolean = false,
        /** Bản tóm tắt/phân tích làm trên máy hoặc bằng AI của người dùng (Markdown). */
        val tomTat: String? = null,
        /** Lời giảng đã chuyển thành văn bản trên máy (khóa AI của người dùng), sửa tay được. */
        val loiChep: String? = null,
        /** Các đoạn ghi âm chưa ghép (ghi theo đoạn để app bị tắt giữa chừng không mất cả buổi). */
        val doan: List<String> = emptyList(),
        /** Câu trả lời của trợ giảng, giữ lại để mở lại không phải hỏi lần nữa. */
        val giang: Map<String, String> = emptyMap(),
        /** Mã phiên gửi cuốn chiếu (mỗi đoạn 3 phút gửi lên máy chủ ngay khi ghi xong); null = gửi cả tệp lúc cuối. */
        val phien: String? = null,
        /** Tổng số đoạn của phiên cuốn chiếu (chốt lúc bấm Dừng). */
        val tongDoan: Int = 0,
    ) {
        /** Ghi chú gửi kèm cho AI: ghi chú tay + các mốc ghi nhanh có giờ và trang. */
        fun ghiChuDayDu(): String = listOf(notes.trim(), ghi.joinToString("\n") { it.dong() }.let { if (it.isBlank()) "" else "Mốc ghi nhanh trong buổi:\n$it" })
            .filter { it.isNotBlank() }.joinToString("\n\n")
    }

    val LOAI = linkedMapOf("quan-trong" to "⭐ Quan trọng", "dinh-nghia" to "📖 Định nghĩa", "thi" to "📝 Sẽ thi", "cau-hoi" to "❓ Cần hỏi lại", "ghi" to "✏️ Ghi")
    fun tenLoai(l: String) = LOAI[l] ?: l
    fun moc(s: Int) = "%d:%02d".format(s / 60, s % 60).let { if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else it }
    fun GhiNhanh.dong() = "- [${moc(s)}${p?.let { " · tr.$it" } ?: ""}] ${tenLoai(loai)}" + (if (chu.isNotBlank()) ": $chu" else "")

    private fun dir(context: Context) = File(context.filesDir, "lesson").apply { mkdirs() }
    fun pdf(context: Context, name: String) = File(dir(context), name)
    fun ghiChuPdf(context: Context, pdfName: String) = File(dir(context), "$pdfName.ghichu.json")
    /** Nét và chữ của trình ghi chú mới. Tệp cũ ở trên chỉ đọc để mang dữ liệu sang, không ghi đè. */
    fun netBuoi(context: Context, pdfName: String) = File(dir(context), "$pdfName.net.json")
    private fun file(context: Context, token: String) = File(dir(context), "$token.json")
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("buoi_hoc", Context.MODE_PRIVATE)

    fun toJson(m: Meta): JSONObject {
        val j = JSONObject().put("token", m.token).put("title", m.title).put("t0", m.t0).put("notes", m.notes).put("done", m.done)
            .put("pages", JSONArray(m.pages.map { JSONObject().put("s", it.first).put("p", it.second) }))
            .put("ghi", JSONArray(m.ghi.map { g -> JSONObject().put("s", g.s).put("l", g.loai).put("c", g.chu).also { o -> g.p?.let { o.put("p", it) } } }))
            .put("dur", m.dur).put("kt", m.ketThuc)
        m.pdfFile?.let { j.put("pdfFile", it) }; m.pdfId?.let { j.put("pdfId", it) }; m.noteId?.let { j.put("noteId", it) }
        m.audio?.let { j.put("audio", it) }; m.tomTat?.let { j.put("tomTat", it) }; m.loiChep?.let { j.put("loiChep", it) }
        if (m.doan.isNotEmpty()) j.put("doan", JSONArray(m.doan))
        if (m.giang.isNotEmpty()) j.put("giang", JSONObject(m.giang))
        m.phien?.let { j.put("phien", it) }
        if (m.tongDoan > 0) j.put("tongDoan", m.tongDoan)
        return j
    }

    fun fromJson(j: JSONObject): Meta {
        val pa = j.optJSONArray("pages") ?: JSONArray()
        val gh = j.optJSONArray("ghi") ?: JSONArray()
        return Meta(
            j.getString("token"), j.getString("title"), j.getLong("t0"), j.optString("pdfFile").ifBlank { null },
            (0 until pa.length()).map { pa.getJSONObject(it).let { o -> o.getInt("s") to o.getInt("p") } },
            j.optString("notes"), j.optString("pdfId").ifBlank { null }, j.optString("noteId").ifBlank { null }, j.optBoolean("done"),
            (0 until gh.length()).map { gh.getJSONObject(it) }.map { GhiNhanh(it.optInt("s"), if (it.has("p")) it.optInt("p") else null, it.optString("l"), it.optString("c")) },
            j.optString("audio").ifBlank { null }, j.optInt("dur"),
            // Bản cũ (trước 2.21) chỉ lưu tệp khi đã kết thúc.
            if (j.has("kt")) j.optBoolean("kt") else true,
            j.optString("tomTat").ifBlank { null },
            j.optString("loiChep").ifBlank { null },
            j.optJSONArray("doan")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
            j.optJSONObject("giang")?.let { o -> o.keys().asSequence().associateWith { o.getString(it) } }.orEmpty(),
            phien = j.optString("phien").ifBlank { null },
            tongDoan = j.optInt("tongDoan"),
        )
    }

    fun save(context: Context, m: Meta) {
        val f = file(context, m.token)
        val t = File(f.parentFile, f.name + ".tmp")
        t.writeText(toJson(m).toString())
        if (!t.renameTo(f)) { f.delete(); if (!t.renameTo(f)) { t.copyTo(f, overwrite = true); t.delete() } }
    }

    /** Lưu phần người dùng sửa; phần bản ghi âm do dịch vụ ghi âm quản lý nên lấy theo bản mới nhất trên máy. */
    fun luuNoiDung(context: Context, m: Meta): Meta {
        val cu = get(context, m.token) ?: return m.also { save(context, it) }
        return m.copy(audio = cu.audio, doan = cu.doan, dur = cu.dur, ketThuc = cu.ketThuc).also { save(context, it) }
    }

    /**
     * Chốt bản ghi của một buổi: ghép bản ghi cũ (nếu ghi tiếp) với các đoạn mới thành một tệp.
     * [ghep] bỏ qua đoạn hỏng và trả false nếu không đọc được đoạn nào; khi đó giữ nguyên tệp để không mất gì.
     */
    fun chot(m: Meta, thuMuc: File, ghep: (List<File>, File) -> Boolean): Meta {
        if (m.doan.isEmpty()) return m.copy(ketThuc = true)
        val nguon = (listOfNotNull(m.audio) + m.doan).map { File(thuMuc, it) }.filter { it.isFile && it.length() > 0 }
        if (nguon.isEmpty()) return m.copy(ketThuc = true, doan = emptyList())
        val dich = File(thuMuc, "hop-${System.currentTimeMillis()}.m4a")
        if (!runCatching { ghep(nguon, dich) }.getOrDefault(false) || dich.length() == 0L) {
            dich.delete()
            return m.copy(ketThuc = true, doan = emptyList(), audio = m.audio ?: nguon.first().name)
        }
        nguon.forEach { it.delete() }
        return m.copy(ketThuc = true, doan = emptyList(), audio = dich.name)
    }

    /** Chỗ đang xem dở (màn, tab, trang, giây nghe), để thoát ra vào lại đúng chỗ. */
    private fun cho(c: Context) = c.applicationContext.getSharedPreferences("buoi_hoc_ui", Context.MODE_PRIVATE)
    fun nho(c: Context, khoa: String, so: Int) = cho(c).edit().putInt(khoa, so).apply()
    fun nhoChu(c: Context, khoa: String, chu: String?) = cho(c).edit().apply { if (chu.isNullOrEmpty()) remove(khoa) else putString(khoa, chu); if (khoa == "xem") putLong("xemLuc", System.currentTimeMillis()) }.apply()
    /** Buổi đang xem dở trong vòng một giờ thì mở lại đúng chỗ; lâu hơn thì bắt đầu từ màn chính, không rơi vào buổi cũ. */
    fun buoiDangXem(c: Context, luc: Long = System.currentTimeMillis()): String? = chu(c, "xem")?.takeIf { luc - cho(c).getLong("xemLuc", 0L) < 3_600_000L && get(c, it) != null }
    fun so(c: Context, khoa: String, macDinh: Int = 0) = cho(c).getInt(khoa, macDinh)
    fun chu(c: Context, khoa: String): String? = cho(c).getString(khoa, null)

    fun get(context: Context, token: String): Meta? = file(context, token).takeIf { it.isFile }?.let { read(it) }

    private fun read(f: File): Meta? = runCatching { fromJson(JSONObject(f.readText())) }.getOrNull()

    /** Cuộc họp đang diễn ra (đã bắt đầu, chưa kết thúc). */
    fun dangHoc(context: Context): Meta? = prefs(context).getString("dang", null)?.let { get(context, it) }?.takeIf { !it.ketThuc }
    fun datDangHoc(context: Context, token: String?) = prefs(context).edit().apply { if (token == null) remove("dang") else putString("dang", token) }.apply()

    /** Mọi cuộc họp đã lưu, mới nhất trước. */
    fun all(context: Context): List<Meta> =
        dir(context).listFiles { f -> f.extension == "json" && !f.name.endsWith(".ghichu.json") }.orEmpty()
            .mapNotNull { read(it) }.sortedByDescending { it.t0 }

    /** Cuộc họp chưa gửi khớp với bản ghi âm (cùng tiêu đề, bắt đầu cách nhau dưới 3 phút). */
    fun find(context: Context, title: String, startedAt: Long): Meta? =
        all(context).filter { !it.done && it.title == title && kotlin.math.abs(it.t0 - startedAt) < 180_000 }
            .minByOrNull { kotlin.math.abs(it.t0 - startedAt) }

    /** Gửi lên máy chủ xong. Giữ PDF và ghi chú trên máy để còn xem lại. */
    fun markDone(context: Context, m: Meta) {
        save(context, (get(context, m.token) ?: m).copy(done = true, pdfId = m.pdfId, noteId = m.noteId))
    }

    /** Xoá hẳn một cuộc họp trên máy (PDF, nét vẽ, dữ liệu). Bản ghi âm do mục Ghi âm quản lý. */
    fun xoa(context: Context, m: Meta) {
        m.pdfFile?.let { runCatching { pdf(context, it).delete() }; runCatching { ghiChuPdf(context, it).delete() }; runCatching { netBuoi(context, it).delete() } }
        (get(context, m.token)?.doan ?: m.doan).forEach { File(File(context.filesDir, "recordings"), it).delete() }
        file(context, m.token).delete()
        if (prefs(context).getString("dang", null) == m.token) datDangHoc(context, null)
    }
}
