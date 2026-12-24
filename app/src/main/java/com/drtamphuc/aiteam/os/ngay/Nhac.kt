package com.drtamphuc.aiteam.os.ngay

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Edition
import com.drtamphuc.aiteam.os.OsActivity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Nhắc của vòng một ngày. Máy đã ghép máy chủ riêng nhận tin chào sáng và khép ngày từ máy chủ (chạm là mở đúng màn),
 * nên máy chỉ tự nhắc khi là bản chuẩn: không báo hai lần.
 */
object Nhac {
    private const val KENH = "paos_nhip_ngay"

    internal fun bao(c: Context, id: Int, tieu: String, noi: String, duong: String, nut: Pair<String, Intent>? = null, nutNhan: Pair<String, PendingIntent>? = null, yen: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(KENH, "Nhịp ngày và giờ hẹn", NotificationManager.IMPORTANCE_HIGH))
        val mo = PendingIntent.getActivity(
            c, id, Intent(c, OsActivity::class.java).setData(Uri.parse("aiteam://os/$duong")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        runCatching {
            NotificationManagerCompat.from(c).notify(id, NotificationCompat.Builder(c, KENH).setSmallIcon(R.drawable.lu_list_todo)
                .setContentTitle(tieu).setContentText(noi).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(mo).setAutoCancel(true).apply {
                    nut?.let { (chu, y) -> addAction(0, chu, PendingIntent.getActivity(c, id + 100_000, y, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)) }
                    nutNhan?.let { (chu, y) -> addAction(0, chu, y) }
                    if ('\n' in noi) setStyle(NotificationCompat.BigTextStyle().bigText(noi))
                    if (yen) setSilent(true).setTimeoutAfter(8000)
                }.build())
        }
    }

    /** Mở khoá lần đầu buổi sáng: mời vào màn Sáng nay (mỗi ngày một lần). */
    @JvmStatic fun moKhoa(context: Context) = moKhoa(context, LocalDateTime.now())

    fun moKhoa(context: Context, luc: LocalDateTime) {
        val c = context.applicationContext
        if (!Edition.chuan(c) || !Ngay.nenMoSang(c, luc)) return
        val p = c.getSharedPreferences("paos_ngay", Context.MODE_PRIVATE)
        if (p.getString("bao_sang", "") == luc.toLocalDate().toString()) return
        p.edit().putString("bao_sang", luc.toLocalDate().toString()).apply()
        bao(c, 4601, "Sáng nay của bạn đã sẵn", "Xem lịch, việc chính và thẻ ôn trong 2 phút.", "sang")
    }

    /** Hẹn nhắc khép ngày 21:30 kế tiếp. */
    fun henKhep(context: Context, luc: LocalDateTime = LocalDateTime.now()) {
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            "khep-ngay", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<KhepWorker>().setInitialDelay(Ngay.phutToi(luc, 21, 30), TimeUnit.MINUTES).build(),
        )
    }

    /** Việc có giờ cụ thể: nhắc đúng giờ (hạn chỉ có ngày thì đã có nhắc việc hằng ngày). */
    /** Xoá việc thì thôi nhắc. */
    fun huyViec(context: Context, tieu: String, han: String) {
        runCatching { WorkManager.getInstance(context.applicationContext).run { cancelUniqueWork("hen:$han:$tieu"); cancelUniqueWork("truoc:$han:$tieu") } }
    }

    fun henViec(context: Context, tieu: String, han: String, luc: LocalDateTime = LocalDateTime.now(), truoc: Long = 0) {
        val den = runCatching { LocalDateTime.parse(han, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) }.getOrNull() ?: return
        val phut = ChronoUnit.MINUTES.between(luc, den) - truoc
        if (phut < 0) return
        // Hẹn nhắc hỏng (hệ thống chặn WorkManager) thì việc vẫn phải lưu được.
        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                (if (truoc > 0) "truoc:" else "hen:") + "$han:$tieu", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<HenWorker>().setInitialDelay(phut, TimeUnit.MINUTES).setInputData(workDataOf("tieu" to tieu, "han" to han, "truoc" to truoc)).build(),
            )
        }
    }
}

/** Lời nhắc tối: có lịch mai thì nói luôn buổi đầu tiên, khỏi phải mở app mới biết. */
internal fun loiKhep(mai: List<com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.Buoi>): String {
    val b = mai.firstOrNull() ?: return "Việc nào xong, việc nào dời? Một phút thôi."
    return "Mai ${if (b.thi) "thi" else "học"} ${b.mon} lúc ${com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.phut(b.bd)}" + b.cho().let { if (it.isBlank()) "" else ", $it" } + (if (mai.size > 1) ", và ${mai.size - 1} buổi nữa" else "") + ". Xem việc còn lại một phút nhé."
}

class KhepWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        val luc = LocalDateTime.now()
        // Máy ngủ sâu có thể chạy trễ sang hôm sau: quá khuya thì bỏ qua.
        if (Edition.chuan(c) && luc.hour >= 20 && !Ngay.daKhep(c, luc.toLocalDate())) Nhac.bao(c, 4602, "Khép ngày", loiKhep(com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(c).ngay(luc.toLocalDate().plusDays(1))), "khep")
        WorkManager.getInstance(c).enqueueUniqueWork(
            "khep-ngay", ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<KhepWorker>().setInitialDelay(Ngay.phutToi(if (luc.hour == 21 && luc.minute in 25..29) luc.withMinute(30) else luc, 21, 30), TimeUnit.MINUTES).build(),
        )
        return Result.success()
    }
}

class HenWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val tieu = inputData.getString("tieu") ?: return Result.success()
        val han = inputData.getString("han").orEmpty()
        // Đã làm xong, đã dời hoặc đã xoá thì thôi.
        val con = com.drtamphuc.aiteam.os.data.OsDb.get(applicationContext).dao().openTasksNow().any { it.title == tieu && it.due == han }
        val truoc = inputData.getLong("truoc", 0)
        val con2 = if (truoc >= 60) "${truoc / 60} giờ" else "$truoc phút"
        if (con) Nhac.bao(applicationContext, 4700 + (tieu.hashCode() and 0xff), if (truoc > 0) "Còn $con2: $tieu" else "Đến giờ: $tieu", han.drop(11) + " · chạm để mở Việc", "tasks")
        return Result.success()
    }
}
