package com.drtamphuc.aiteam.os.data

import android.content.Context
import androidx.room.withTransaction
import com.drtamphuc.aiteam.os.widget.OsWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Nguồn dữ liệu duy nhất cho giao diện: ghi xuống máy trước, đồng bộ sau. */
class Repository(private val context: Context) {
    private val db = OsDb.get(context)
    val dao = db.dao()
    private val api = Api(context)
    private val prefs = context.getSharedPreferences("os_sync", Context.MODE_PRIVATE)

    val lastSync: Long get() = prefs.getLong("last_ok", 0)
    val lastError: String? get() = prefs.getString("last_error", null)

    fun recordingFile(name: String) = File(File(context.filesDir, "recordings").apply { mkdirs() }, name)

    suspend fun saveNote(id: String?, text: String): String {
        val old = id?.let { dao.note(it) }
        val ma = old?.id ?: (Note.LOCAL_PREFIX + UUID.randomUUID())
        dao.put(
            Note(
                id = ma,
                text = text,
                baseHash = old?.baseHash,
                dirty = true,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) runCatching { SyncWorker.soon(context) }
        return ma
    }

    /** Xoá hẳn một bản ghi âm: tệp trên máy và dòng trong danh sách. */
    suspend fun xoaGhiAm(file: String) {
        runCatching { recordingFile(file).delete() }
        dao.dropRecording(file)
    }

    suspend fun deleteNote(id: String) {
        val old = dao.note(id) ?: return
        if (old.isLocalOnly) dao.dropNote(id) else dao.put(old.copy(deleted = true, dirty = true))
        if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) runCatching { SyncWorker.soon(context) }
    }

    suspend fun addTask(title: String, due: String): String {
        val ma = Note.LOCAL_PREFIX + UUID.randomUUID()
        dao.put(Task(ma, title.trim(), due, done = false, dirty = true))
        // Thêm từ đâu (chat, giọng nói, màn Việc) cũng được nhắc đúng giờ; hẹn trùng tên và giờ thì chỉ giữ một.
        com.drtamphuc.aiteam.os.ngay.Nhac.henViec(context, title.trim(), due)
        OsWidget.refresh(context)
        if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) runCatching { SyncWorker.soon(context) }
        return ma
    }

    /** Cùng một thư có thể đến qua thông báo và chia sẻ. Chỉ ghi một lần sau khi duyệt. */
    suspend fun addTaskFromMail(title: String, due: String): Boolean {
        val name = title.trim()
        require(name.isNotEmpty())
        val added = db.withTransaction {
            if (dao.titlesDue(due).any { it.trim().equals(name, ignoreCase = true) }) return@withTransaction false
            dao.put(Task(Note.LOCAL_PREFIX + UUID.randomUUID(), name, due, done = false, dirty = true))
            true
        }
        if (added) OsWidget.refresh(context)
        return added
    }

    suspend fun completeTask(task: Task) {
        if (dao.setTaskDone(task.id, true) == 0) return
        // Đánh dấu xong ở đâu (Trang chủ, Việc, widget) thì màn Khép ngày cũng thấy.
        com.drtamphuc.aiteam.os.ngay.Ngay.ghiXong(context, task.title)
        OsWidget.refresh(context)
        if (!com.drtamphuc.aiteam.os.Edition.chuan(context)) runCatching { SyncWorker.soon(context) }
    }

    suspend fun reopenTask(task: Task) {
        if (dao.setTaskDone(task.id, false) == 0) return
        com.drtamphuc.aiteam.os.ngay.Ngay.boXong(context, task.title)
        OsWidget.refresh(context)
    }

    suspend fun doiHan(task: Task, han: String) {
        dao.setTaskDue(task.id, han)
        com.drtamphuc.aiteam.os.ngay.Nhac.huyViec(context, task.title, task.due)
        com.drtamphuc.aiteam.os.ngay.Nhac.henViec(context, task.title, han)
        OsWidget.refresh(context)
    }

    /** Mã việc đã xoá trên máy nhưng máy chủ chưa nhận: gửi ở lượt đồng bộ tới, và không để lượt kéo mang nó về lại. */
    private fun choXoa(): Set<String> = prefs.getStringSet("viec_cho_xoa", null).orEmpty()
    private val khoaXoa = Any()
    private fun doiChoXoa(doi: (Set<String>) -> Set<String>) = synchronized(khoaXoa) { prefs.edit().putStringSet("viec_cho_xoa", doi(choXoa()).toSet()).apply() }

    suspend fun xoaViec(task: Task) {
        // Việc có thể vừa đổi mã sau khi đồng bộ: tìm theo cả mã cũ.
        val that = dao.task(task.id) ?: dao.allTasks().firstOrNull { it.localId == task.id } ?: return
        if (!that.isLocalOnly) doiChoXoa { it + that.id }
        dao.dropTask(that.id)
        com.drtamphuc.aiteam.os.ngay.Nhac.huyViec(context, that.title, that.due)
        OsWidget.refresh(context)
    }

    /** Hoàn tác xoá. Máy chủ đã kịp xoá thì tạo lại như việc mới. */
    suspend fun khoiPhucViec(task: Task) {
        val conTrenMayChu = task.isLocalOnly || task.id in choXoa()
        doiChoXoa { it - task.id }
        dao.put(if (conTrenMayChu) task else task.copy(id = Note.LOCAL_PREFIX + UUID.randomUUID(), localId = null, dirty = true))
        com.drtamphuc.aiteam.os.ngay.Nhac.henViec(context, task.title, task.due)
        OsWidget.refresh(context)
    }

    /** Gỡ một việc vừa thêm nhầm (chưa đồng bộ đi đâu). */
    suspend fun boViec(id: String) {
        dao.dropTask(id)
        OsWidget.refresh(context)
    }

    /** Đẩy thay đổi trên máy rồi kéo bản mới. Lỗi giữ nguyên dữ liệu cục bộ để lần sau thử lại. */
    suspend fun sync(): Result<Unit> = withContext(Dispatchers.IO) {
        lock.withLock {
            // Mỗi bước độc lập: ghi chú lỗi không được chặn bản ghi âm (trước đây một lỗi đầu chuỗi làm kẹt "Chờ gửi").
            // Ghi âm đi trước vì là thứ người dùng chờ kết quả (biên bản) nhất.
            val loi = ArrayList<Throwable>()
            for (buoc in listOf<suspend () -> Unit>({ pushNotes() }, { pullNotes() }, { syncTasks() }, { pullMemories() })) {
                try { buoc() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { loi += e }
            }
            val result: Result<Unit> = if (loi.isEmpty()) Result.success(Unit) else Result.failure(loi.firstOrNull { it is NotSignedIn } ?: loi.first())
            prefs.edit().apply {
                if (result.isSuccess) putLong("last_ok", System.currentTimeMillis()).remove("last_error")
                else putString("last_error", result.exceptionOrNull()?.message ?: "Không kết nối được máy chủ")
            }.apply()
            OsWidget.refresh(context)
            result
        }.also {
            // Bản ghi lớn qua 4G yếu có thể gửi hàng chục phút: chạy riêng, không bắt ghi chú/việc/Sổ tay chờ,
            // và lỗi gửi bản ghi không làm Trang chủ báo nhầm "Chưa nối máy chủ" (lý do hiện ở màn Cuộc họp).
            // Đang có lượt khác gửi thì bỏ qua lượt này.
            if (recLock.tryLock()) try {
                try { pushRecordings(); prefs.edit().remove("rec_error").apply() }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: NotSignedIn) { prefs.edit().putString("last_error", e.message).apply(); OsWidget.refresh(context); return@withContext Result.failure(e) }
                catch (e: Throwable) { prefs.edit().putString("rec_error", e.message ?: e.javaClass.simpleName).apply() }
            } finally { recLock.unlock() }
        }
    }

    /** Còn bản ghi chưa lên máy chủ (để lượt chạy nền xin chạy lại sớm). */
    suspend fun conBanGhiChoGui(): Boolean = withContext(Dispatchers.IO) { dao.pendingRecordings().isNotEmpty() }

    /** Mã tải lên cố định cho một tệp (đổi khi tệp đổi cỡ), để gửi tiếp đúng chỗ qua nhiều lượt đồng bộ. */
    private fun maTaiLen(ten: String, f: File): String =
        "r-" + ten.replace(Regex("[^A-Za-z0-9_-]"), "").takeLast(40).ifEmpty { "ghi" } + "-" + f.length().toString(36)

    private suspend fun pushNotes() {
        for (n in dao.allNotes().filter { it.dirty }) {
            if (n.deleted) {
                // Bị từ chối = bản trên máy chủ đã được sửa: bỏ lệnh xoá, lượt kéo sẽ lấy bản mới về.
                try {
                    api.post("/api/ghi-chu/xoa", JSONObject().put("id", n.id).put("hashGoc", n.baseHash))
                } catch (_: Rejected) {
                }
                dao.dropNote(n.id)
                continue
            }
            val body = JSONObject().put("text", n.text)
            if (!n.isLocalOnly) body.put("id", n.id).put("hashGoc", n.baseHash)
            val r = api.post("/api/ghi-chu/luu", body)
            val newId = r.getString("id")
            // Sếp có thể đã sửa tiếp trong lúc đang gửi: giữ bản mới, chỉ cập nhật mã và băm.
            val current = dao.note(n.id) ?: continue
            val unchanged = current.updatedAt == n.updatedAt
            if (newId != n.id) { dao.dropNote(n.id); com.drtamphuc.aiteam.os.note.KhoGhi.doiMa(context, n.id, newId) }
            dao.put(current.copy(id = newId, baseHash = r.getString("hash"), dirty = !unchanged))
        }
    }

    private suspend fun pullNotes() {
        val items = api.getObject("/api/ghi-chu").getJSONArray("items")
        val remote = (0 until items.length()).map { items.getJSONObject(it) }
        val stamps = remote.associate { it.getString("id") to it.optDouble("suaLuc").toLong() }
        val plan = SyncRules.plan(dao.allNotes(), remote.map { SyncRules.Remote(it.getString("id"), it.getString("hash")) })
        for (id in plan.pull) {
            val d = api.getObject(api.noteQuery(id))
            if (dao.note(id)?.dirty == true) continue
            dao.put(Note(id, d.getString("text"), d.getString("hash"), dirty = false, updatedAt = stamps[id] ?: 0))
        }
        plan.drop.forEach { dao.note(it)?.let { n -> com.drtamphuc.aiteam.os.note.KhoGhi.mayKhacXoa(context, n.id, n.text) }; dao.dropNote(it) }
    }

    private suspend fun createRemoteTask(t: Task): Task? {
        val item = api.post("/api/cam-ket", JSONObject().put("action", "add")
            .put("viec", t.title).put("han", t.due).apply { if (t.due.isBlank()) put("hanChuaNeu", true) }).getJSONObject("item")
        val id = item.getString("id")
        // Lưu ID trước khi gửi trạng thái. Mất mạng sau đây sẽ không thêm lần nữa.
        return db.withTransaction {
            val current = dao.task(t.id) ?: return@withTransaction null
            val existing = dao.task(id) // máy chủ có thể trả lại việc trùng tên và hạn
            val merged = current.copy(
                id = id, localId = t.id,
                done = current.done || existing?.done == true && existing.dirty,
                dirty = current.done || existing?.dirty == true,
                due = if (current.due == t.due && existing?.dueDirty == true) existing.due else current.due,
                dueDirty = current.due != t.due || existing?.dueDirty == true,
            )
            dao.put(merged)
            dao.dropTask(t.id)
            merged
        }
    }

    private suspend fun syncTasks() {
        for (id in choXoa()) {
            try { api.post("/api/cam-ket", JSONObject().put("action", "delete").put("id", id)) } catch (_: Rejected) { /* máy chủ không còn việc này */ }
            doiChoXoa { it - id }
        }
        for (snapshot in dao.allTasks().filter { it.pendingSync }) {
            try {
                val t = if (snapshot.isLocalOnly) createRemoteTask(snapshot) ?: continue else snapshot
                // Chỉ gửi trường được sửa. Nếu người dùng vừa sửa tiếp, không xóa cờ của lần mới.
                if (t.dueDirty) {
                    api.post("/api/cam-ket", JSONObject().put("action", "update").put("id", t.id).put("han", t.due).apply { if (t.due.isBlank()) put("hanChuaNeu", true) })
                    dao.confirmDue(t.id, t.due)
                }
                if (t.dirty) {
                    api.post("/api/cam-ket", JSONObject().put("action", "done").put("id", t.id).put("xong", t.done))
                    dao.confirmDone(t.id, t.done)
                }
            } catch (e: Rejected) {
                // Máy chủ có trả lời, chỉ không nhận một thay đổi: giữ việc lại chờ gửi, không báo cả app mất kết nối, không chặn việc khác.
                android.util.Log.w("PAOS", "viec bi tu choi: ${e.message}")
            }
        }
        // Danh sách chỉ gồm việc mở sẽ làm mất ID cần dùng khi bấm Hoàn tác.
        val ds = api.getObject("/api/cam-ket?tat=1").getJSONArray("ds")
        val remote = (0 until ds.length()).map { i ->
            val o = ds.getJSONObject(i)
            Task(o.getString("id"), o.getString("viec"), o.optString("han"), o.optBoolean("xong"))
        }.associateBy { it.id }
        db.withTransaction {
            val local = dao.allTasks().associateBy { it.id }
            for ((id, server) in remote) {
                if (id in choXoa()) continue // vừa xoá trong lúc đang kéo
                val here = local[id]
                val next = here?.copy(
                    title = server.title,
                    due = if (here.dueDirty) here.due else server.due,
                    done = if (here.dirty) here.done else server.done,
                ) ?: server
                if (next != here) dao.put(next)
            }
            local.values.filter { !it.isLocalOnly && !it.pendingSync && it.id !in remote }.forEach { dao.dropTask(it.id) }
        }
    }

    private suspend fun pushRecordings() {
        runCatching { com.drtamphuc.aiteam.os.record.GuiDoan.donCu(context) }
        var loiDau: Throwable? = null
        for (r in dao.pendingRecordings()) {
            try {
                val f = recordingFile(r.file)
                if (!f.isFile || f.length() == 0L) {
                    dao.put(r.copy(uploaded = true, error = "Mất tệp ghi âm"))
                    continue
                }
                val bh = com.drtamphuc.aiteam.os.lesson.LessonStore.find(context, r.title, r.startedAt)
                if (bh == null) api.uploadMeetingTungPhan(f, maTaiLen(r.file, f), r.title, r.marks)
                else uploadLesson(f, r, bh)
                dao.put(r.copy(uploaded = true, error = null))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: NotSignedIn) { throw e
            } catch (e: Throwable) {
                // Một bản lỗi không chặn các bản sau; ghi lý do để màn Cuộc họp báo "Gửi lỗi, sẽ thử lại".
                if (loiDau == null) loiDau = e
                runCatching { dao.put(r.copy(error = e.message ?: e.javaClass.simpleName)) }
            }
        }
        loiDau?.let { throw it }
    }

    /** Cuộc họp: gửi PDF (nếu có) và âm thanh, rồi báo kết thúc để máy chủ chép lời và tóm tắt. Mỗi bước nhớ lại để thử lại không gửi trùng. */
    private fun uploadLesson(f: File, r: Recording, start: com.drtamphuc.aiteam.os.lesson.LessonStore.Meta) {
        val st = com.drtamphuc.aiteam.os.lesson.LessonStore
        var m = start.copy(audio = start.audio ?: r.file, ketThuc = true, dur = if (start.dur > 0) start.dur else r.seconds)
        st.save(context, m)
        if (m.pdfFile != null && m.pdfId == null) {
            val pf = st.pdf(context, m.pdfFile)
            if (pf.isFile) { m = m.copy(pdfId = api.uploadPdf(pf).getString("pdf")); st.save(context, m) }
        }
        // Đã gửi cuốn chiếu từng đoạn trong lúc ghi: chỉ cần báo tổng số đoạn, máy chủ ghép biên bản ngay.
        // Máy chủ thiếu đoạn (409) hoặc bản cũ chưa hỗ trợ (404) → gửi cả tệp như trước. Lỗi mạng → để lượt sau thử lại
        // (máy chủ trả lại đúng ghi chú cũ nếu lần trước đã nhận, không tạo trùng).
        val phien = m.phien
        if (m.noteId == null && phien != null && m.tongDoan > 0) {
            val gd = com.drtamphuc.aiteam.os.record.GuiDoan
            val id = try {
                gd.guiConLai(context, phien, api::uploadDoan)
                api.hopTuDoan(phien, m.tongDoan, r.title, r.marks)
            } catch (_: Rejected) { null }
            if (id != null) { m = m.copy(noteId = id); st.save(context, m) }
            gd.quen(context, phien)
        }
        if (m.noteId == null) { m = m.copy(noteId = api.uploadMeetingTungPhan(f, maTaiLen(r.file, f), r.title, r.marks).getString("id")); st.save(context, m) }
        val trang = org.json.JSONArray(m.pages.map { org.json.JSONObject().put("s", it.first).put("p", it.second) })
        api.post("/api/buoi-hoc/ket-thuc", org.json.JSONObject().put("id", m.noteId).put("pdf", m.pdfId ?: org.json.JSONObject.NULL)
            .put("trang", trang).put("ghiChu", ghiChuGuiKem(m)).put("danhDau", org.json.JSONArray(r.marks)))
        st.markDone(context, m)
    }

    /** Ghi chú tay + mốc ghi nhanh + chữ/nét đã ghi trên PDF, để bản tóm tắt AI biết người học chú ý chỗ nào. */
    fun ghiChuGuiKem(m: com.drtamphuc.aiteam.os.lesson.LessonStore.Meta): String {
        val tl = m.pdfFile?.let { runCatching { com.drtamphuc.aiteam.os.ui.note.GhiBuoi.tomLuoc(context, it) }.getOrDefault("") }.orEmpty()
        return listOf(m.ghiChuDayDu(), tl).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    /** Trí nhớ đã duyệt: trên máy luôn ở dạng mã hoá, chỉ mở khi đọc. */
    fun nho(): kotlinx.coroutines.flow.Flow<List<Memory>> = dao.memories().map { ds -> ds.mapNotNull(ChuKin::mo) }

    private suspend fun pullMemories() {
        val items = api.getObject("/api/memory/duyet").getJSONArray("items")
        val list = (0 until items.length()).map { items.getJSONObject(it) }.filterNot { it.optBoolean("off") }.map {
            Memory(it.getString("id"), it.optString("text"), it.optString("title"), it.optString("approvedAt"))
        }
        dao.clearMemories()
        dao.putMemories(list.mapNotNull(ChuKin::dong))
    }

    private companion object { val lock = Mutex(); val recLock = Mutex() }
}
