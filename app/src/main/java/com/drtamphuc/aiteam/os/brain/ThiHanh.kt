package com.drtamphuc.aiteam.os.brain

import android.content.Context
import com.drtamphuc.aiteam.os.ai.SkillPack
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.ui.OfficeSuite
import com.drtamphuc.aiteam.os.ui.VoiceRouter
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract

/** Thi hành một lệnh gọi công cụ đã kiểm tra. Trả dòng kết quả cho người dùng. Không có công cụ gây hậu quả (xóa/gửi/trả tiền). */
object ThiHanh {
    private val nk = com.drtamphuc.aiteam.os.ngay.NhatKy
    suspend fun chay(c: Context, repo: Repository, goi: CongCu.Goi, pack: SkillPack?, confirmed:Boolean = false): String {
        CongCu.kiemTra(goi,CongCu.TAT_CA)?.let { return it }
        if (!confirmed && goi.ten == "soan_nhap") return "Nháp cần duyệt trước khi gửi. Chưa mở ứng dụng."
        if (!confirmed && goi.ten in CongCu.CAN_XAC_NHAN) return "Cần xác nhận trong Trợ lý trên máy"
        val g = CongCu.lamSach(goi)
        return when (g.ten) {
            "mo_man_hinh", "mo_ung_dung" -> {
                val dich = g.thamSo["man"] ?: g.thamSo["ten"].orEmpty()
                if (VoiceRouter.handle(c, "mở $dich")) "Đã mở $dich" else "Em không tìm thấy $dich trên máy để mở."
            }
            "ghi_chu" -> {
                val nd = g.thamSo.getValue("noi_dung"); val ma = repo.saveNote(null, nd)
                nk.ghi(c, "Ghi chú: ${nd.take(80)}", listOf(com.drtamphuc.aiteam.os.ngay.NhatKy.Lui("ghi-chu", ma, nd)))
                "Đã ghi chú: ${g.thamSo.getValue("noi_dung").take(80)}"
            }
            "them_viec" -> {
                val ma = repo.addTask(g.thamSo.getValue("tieu_de"), g.thamSo["han"].orEmpty())
                nk.ghi(c, "Thêm việc: ${g.thamSo.getValue("tieu_de").take(80)}", listOf(com.drtamphuc.aiteam.os.ngay.NhatKy.Lui("viec-them", ma)))
                "Đã thêm việc: ${g.thamSo.getValue("tieu_de").take(80)}" + (g.thamSo["han"]?.takeIf { it.isNotBlank() }?.let { " (hạn ${ViecNhe.hanDep(it)})" } ?: "")
            }
            "tinh" -> try {
                "${Calc.hienBieuThuc(g.thamSo.getValue("bieu_thuc"))} = ${Calc.dinhDang(Calc.tinh(g.thamSo.getValue("bieu_thuc")))}"
            } catch (e: Calc.Loi) {
                "Chưa tính được: ${e.message}"
            }
            "tim_tri_thuc" -> pack?.context(g.thamSo.getValue("cau_hoi"), 1800)?.takeIf { it.isNotBlank() }
                ?: "Chưa thấy nội dung liên quan trong tri thức đã nạp."
            "nhac_lap", "dung_nhac", "xem_nhac" -> try {
                com.drtamphuc.aiteam.os.ngay.DieuNhac.lam(c, repo, CongCu.cauNhac(g).orEmpty())
                    ?: if (g.ten == "nhac_lap") "Em chưa đặt được lời nhắc lặp lại này." else "Em chưa thấy lời nhắc đó."
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { ViecLoi.loiMangThanThien(e) }
            "gio_ngay" -> LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm 'ngày' d/M/yyyy, EEEE", Locale.forLanguageTag("vi")))
            "xem_viec" -> {
                val loc = g.thamSo["loc"].orEmpty().lowercase(Locale.ROOT)
                val homNay = LocalDate.now().toString()
                val ds = repo.dao.openTasksNow().filter { t ->
                    loc != "hom_nay" || t.due.isBlank() || t.due.take(10) <= homNay
                }
                if (ds.isEmpty()) "Hiện không có việc nào đang mở."
                else "Có ${ds.size} việc đang mở:\n" + ds.take(10).joinToString("\n") { t ->
                    "• ${t.title}" + if (t.due.isNotBlank()) " (hạn ${t.due})" else ""
                }
            }
            "xong_viec" -> {
                val q = g.thamSo.getValue("tu_khoa").trim()
                val mo = repo.dao.openTasksNow()
                val chon = chonViecXong(mo.map { it.title }, q)
                val khop = if (chon.size == 1) mo[chon[0]] else null
                if (chon.isEmpty()) "Em không thấy việc nào đang mở liên quan đến $q."
                else if (khop == null) "Có ${chon.size} việc khớp «$q», em chưa đánh dấu việc nào để khỏi nhầm:\n" +
                    chon.take(6).joinToString("\n") { i -> "• ${mo[i].title}" + if (mo[i].due.isNotBlank()) " (hạn ${mo[i].due})" else "" } +
                    "\nSếp nói rõ hơn, ví dụ «xong việc ${mo[chon[0]].title}»."
                else {
                    repo.completeTask(khop)
                    nk.ghi(c, "Đánh dấu xong: ${khop.title}", listOf(com.drtamphuc.aiteam.os.ngay.NhatKy.Lui("viec-xong", khop.id)))
                    "Đã đánh dấu hoàn thành: ${khop.title}"
                }
            }
            "tim_ghi_chu" -> {
                val q = g.thamSo.getValue("tu_khoa").trim()
                val kq = boDau(q)
                val khop = repo.dao.allNotes().filter { !it.deleted && boDau(it.text).contains(kq) }
                if (khop.isEmpty()) "Em không thấy ghi chú nào về $q."
                else ketQuaGhiChu(khop.map { it.text to it.updatedAt })
            }
            "xem_lich" -> {
                val ngay = LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, d/M/yyyy", Locale.forLanguageTag("vi")))
                val lich = runCatching { LichMay.tomTat(c) }.getOrNull().orEmpty()
                if (lich.isBlank()) "Hôm nay ($ngay) chưa có sự kiện lịch nào được đồng bộ trên máy."
                else "Lịch hôm nay ($ngay):\n$lich"
            }
            "tao_tai_lieu" -> {
                val ten = g.thamSo.getValue("ten")
                val noiDung = g.thamSo.getValue("noi_dung")
                val loai = g.thamSo["loai"]?.lowercase(Locale.ROOT)?.takeIf { it == "xlsx" } ?: "docx"
                val base = c.getExternalFilesDir(null) ?: c.filesDir
                val dir = File(base, "PersonalAIOS/Documents")
                val tep = OfficeSuite.taoTaiLieu(dir, ten, loai, noiDung)
                "Đã tạo tài liệu ${tep.name} trong mục Văn phòng (${tep.length() / 1024 + 1} KB)."
            }
            "soan_nhap" -> {
                val loai = g.thamSo.getValue("loai")
                val nguoiNhan = g.thamSo["nguoi_nhan"].orEmpty()
                val noiDung = g.thamSo.getValue("noi_dung")
                val tieuDe = "[Nháp $loai" + (if (nguoiNhan.isNotBlank()) " → $nguoiNhan" else "") + "]"
                val draft = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT,noiDung)
                if (nguoiNhan.contains('@')) draft.putExtra(Intent.EXTRA_EMAIL,arrayOf(nguoiNhan))
                c.startActivity(Intent.createChooser(draft,tieuDe).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Đã mở trình chọn ứng dụng để duyệt trước khi gửi. PAOS chưa gửi nháp."
            }
            "dat_bao_thuc" -> {
                val i = Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, g.thamSo.getValue("gio").toInt())
                    .putExtra(AlarmClock.EXTRA_MINUTES, g.thamSo.getValue("phut").toInt())
                    .putExtra(AlarmClock.EXTRA_MESSAGE, g.thamSo["nhan"].orEmpty())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(i)
                "Đã mở ứng dụng Đồng hồ để đặt báo thức."
            }
            "hen_gio" -> {
                val i = Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, g.thamSo.getValue("phut").toInt() * 60)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, g.thamSo["nhan"].orEmpty())
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(i)
                "Đã mở ứng dụng Đồng hồ để xác nhận hẹn giờ."
            }
            "them_su_kien" -> {
                val batDau = LocalDateTime.parse(g.thamSo.getValue("bat_dau").replace(' ', 'T'), DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                val millis = batDau.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                val i = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, g.thamSo.getValue("tieu_de"))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, millis)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, millis + 60 * 60 * 1000L)
                    .putExtra(CalendarContract.Events.DESCRIPTION, g.thamSo["ghi_chu"].orEmpty())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(i)
                "Đã mở Lịch để xem và lưu sự kiện."
            }
            "doc_thong_bao" -> {
                val nguon = g.thamSo["nguon"].orEmpty().trim()
                val ds = com.drtamphuc.aiteam.os.ui.InboxStore.social(c, true)
                    .filter { !it.seen && (nguon.isBlank() || it.from.contains(nguon, true) || it.title.contains(nguon, true)) }
                    .sortedByDescending { it.time }.take(8)
                if (ds.isEmpty()) "Không có thông báo mạng xã hội chưa xem${if (nguon.isBlank()) "" else " từ $nguon"}."
                else "Tối đa 8 thông báo chưa xem gần nhất:\n" + ds.joinToString("\n") { "• ${it.from} — ${it.title}: ${it.text}" }
            }
            else -> "Công cụ không có trong danh mục"
        }
    }
}

private fun boDau(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase()

/**
 * Danh sách ghi chú tìm được: mới nhất trước, ghi chú trùng nội dung gộp một dòng (×n),
 * mỗi dòng kèm giờ ngày để sếp phân biệt; tối đa 5 dòng, còn lại báo số.
 */
internal fun ketQuaGhiChu(ds: List<Pair<String, Long>>, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
    val fmt = DateTimeFormatter.ofPattern("HH:mm d/M")
    val nhom = ds.sortedByDescending { it.second }
        .groupBy { it.first.replace('\n', ' ').trim().lowercase() }
        .values.toList()
    val dong = nhom.take(5).map { g ->
        val moi = g.first()
        val gio = java.time.Instant.ofEpochMilli(moi.second).atZone(zone).format(fmt)
        "• " + moi.first.replace('\n', ' ').trim().take(120) + " · $gio" + if (g.size > 1) " (×${g.size})" else ""
    }
    val dau = if (nhom.size == ds.size) "Tìm thấy ${ds.size} ghi chú:" else "Tìm thấy ${ds.size} ghi chú (${nhom.size} nội dung khác nhau):"
    val con = if (nhom.size > 5) "\n… và ${nhom.size - 5} ghi chú khác, mở Ghi chú để xem hết." else ""
    return dau + "\n" + dong.joinToString("\n") + con
}

/**
 * Chọn việc để đánh dấu xong theo từ khoá (ca thật 21/12: "xong viec nop bao cao" đánh dấu nhầm "nộp báo cáo QA146").
 * Trùng khớp nguyên tên (bỏ dấu, không phân biệt hoa thường) thắng; nếu không, chỉ chọn khi đúng một việc chứa từ khoá.
 * Trả về danh sách chỉ số: 1 phần tử = chắc chắn; nhiều = mơ hồ, cần hỏi lại; rỗng = không thấy.
 */
internal fun chonViecXong(tieuDe: List<String>, tuKhoa: String): List<Int> {
    fun chuan(x: String) = boDau(x).replace(Regex("\\s+"), " ").trim()
    val q = chuan(tuKhoa)
    if (q.isEmpty()) return emptyList()
    val dung = tieuDe.indices.filter { chuan(tieuDe[it]) == q }
    if (dung.isNotEmpty()) return listOf(dung.first())
    return tieuDe.indices.filter { chuan(tieuDe[it]).contains(q) }
}
