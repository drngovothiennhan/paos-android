package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.drtamphuc.aiteam.os.ngay.Nhac
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/** Nhắc trước giờ học 30 phút, chạy trên máy, không cần mạng. Luôn chỉ hẹn một buổi kế tiếp; nhắc xong hẹn buổi sau. */
object NhacHoc {
    const val SOM = 30L
    private const val TEN = "nhac-hoc"

    fun hen(context: Context, luc: LocalDateTime = LocalDateTime.now(), tuWorker: Boolean = false) {
        val c = context.applicationContext
        // Máy chặn WorkManager thì thời khoá biểu vẫn phải lưu được.
        runCatching {
            val wm = WorkManager.getInstance(c)
            val (moc, b, den) = NhipHoc.tai(c).takeIf { com.drtamphuc.aiteam.os.ui.HomeLayout.coLichHoc(c) }?.mocKe(luc) ?: run { if (!tuWorker) wm.cancelUniqueWork(TEN); return }
            wm.enqueueUniqueWork(
                TEN, if (tuWorker) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<NhacHocWorker>()
                    .setInitialDelay(tre(luc, moc), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("moc" to moc.toString(), "mon" to (if (b.thi) "Thi " else "") + b.mon, "noi" to b.cho(), "luc" to den.toString(), "ten" to b.mon, "truc" to b.truc, "link" to b.link, "dai" to b.kt - b.bd)).build(),
            )
        }
    }

    /** Làm tròn lên: cắt phần lẻ của giây thì máy nhắc sớm hơn mốc một chút, rồi lại thấy mốc đó "chưa tới" và nhắc lặp. */
    internal fun tre(luc: LocalDateTime, moc: LocalDateTime): Long = maxOf(0L, ChronoUnit.MILLIS.between(luc, moc)) + 1000

    /** Nhắc xong mốc nào thì hẹn tiếp từ sau mốc đó, dù đồng hồ máy còn kém mốc vài giây. */
    internal fun tu(luc: LocalDateTime, moc: LocalDateTime?): LocalDateTime = if (moc != null && moc.isAfter(luc) && ChronoUnit.MINUTES.between(luc, moc) < 2) moc else luc

    /** Mỗi mốc của mỗi môn chỉ nhắc một lần, kể cả khi việc hẹn bị tạo lại. true: lần đầu. */
    @Synchronized internal fun lanDau(c: Context, moc: String, mon: String): Boolean {
        val p = c.getSharedPreferences("nhac_hoc", Context.MODE_PRIVATE); val k = "$moc|$mon"
        val da = p.getString("da", "").orEmpty().lines().filter { it.isNotBlank() }
        if (k in da) return false
        p.edit().putString("da", (da + k).takeLast(12).joinToString("\n")).commit()
        return true
    }

    /** Câu nhắc; máy ngủ sâu chạy trễ quá giờ vào lớp 15 phút thì thôi (null). */
    fun cau(mon: String, noi: String, den: LocalDateTime, luc: LocalDateTime, truc: Boolean = false, dai: Int = 0): Pair<String, String>? {
        val con = ChronoUnit.MINUTES.between(luc, den)
        if (dai > 0 && -con in dai.toLong()..(dai + 60L)) return "Vừa học xong: $mon" to "Chạm để xem tóm tắt, làm thẻ ôn. Chưa ghi bài thì ghi 3 ý còn nhớ."
        if (con < -15) return null
        val gio = ThoiKhoaBieu.phut(den.hour * 60 + den.minute)
        // Nhắc thi từ tối hôm trước: còn hơn 3 giờ thì nói theo ngày, không đếm phút.
        if (con > 180) return "${if (den.toLocalDate() == luc.toLocalDate()) "Hôm nay" else "Ngày mai"}: $mon" to listOf(gio, noi, "chuẩn bị giấy tờ, xem lại giờ và phòng").filter { it.isNotBlank() }.joinToString(" · ")
        val dau = if (con > 0) "Còn $con phút: $mon" else "Đến giờ: $mon"
        return dau to listOf(gio, noi, if (mon.startsWith("Thi ")) "chúc bạn thi tốt" else if (truc) "bấm Vào lớp" else "chạm để mở màn ghi bài").filter { it.isNotBlank() }.joinToString(" · ")
    }
}

class NhacHocWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val den = runCatching { LocalDateTime.parse(inputData.getString("luc")) }.getOrNull()
        val luc = LocalDateTime.now()
        val moc = runCatching { LocalDateTime.parse(inputData.getString("moc")) }.getOrNull()
        val som = moc != null && ChronoUnit.MINUTES.between(luc, moc) >= 2 // đồng hồ vừa bị chỉnh lùi: chưa tới giờ thì hẹn lại
        if (den != null && !som && NhacHoc.lanDau(applicationContext, inputData.getString("moc") ?: den.toString(), inputData.getString("mon").orEmpty())) NhacHoc.cau(inputData.getString("mon").orEmpty(), inputData.getString("noi").orEmpty(), den, luc, inputData.getBoolean("truc", false), inputData.getInt("dai", 0))
            ?.let { (t, n) ->
                val vao = if (inputData.getBoolean("truc", false) && luc.isBefore(den.plusMinutes(15))) VaoLop.intent(applicationContext, inputData.getString("ten").orEmpty(), inputData.getString("link").orEmpty()) else null
                com.drtamphuc.aiteam.os.ngay.NhatKy.ghi(applicationContext, "Nhắc giờ học: $t")
                Nhac.bao(applicationContext, 4603, t, n, "buoi-hoc", vao?.let { "Vào lớp" to it })
            }
        NhacHoc.hen(applicationContext, NhacHoc.tu(luc, moc), tuWorker = true)
        return Result.success()
    }
}
