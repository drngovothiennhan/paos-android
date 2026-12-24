package com.drtamphuc.aiteam.os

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
import androidx.work.WorkerParameters
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.data.OsDb
import java.time.LocalDate
import java.time.LocalTime

/** Một thông báo mỗi ngày cho việc đến hạn hoặc trễ, lấy từ dữ liệu trên máy. */
class Reminders(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        // Mỗi ngày một lần sao lưu ra thư mục người dùng đã chọn (không cần mạng).
        if (System.currentTimeMillis() - com.drtamphuc.aiteam.os.util.SaoLuu.lanCuoi(ctx) > 20 * 3_600_000L) runCatching { com.drtamphuc.aiteam.os.util.SaoLuu.tuDong(ctx) }
        val today = LocalDate.now()
        val prefs = ctx.getSharedPreferences("os_sync", Context.MODE_PRIVATE)
        if (LocalTime.now().hour !in 7..21 || prefs.getString("reminded_on", "") == today.toString()) return Result.success()
        val due = OsDb.get(ctx).dao().openTasksNow().filter { (DueDates.daysLeft(it.due, today) ?: 99) <= 1 }
        if (due.isEmpty()) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        if (Build.VERSION.SDK_INT >= 26) {
            // Kênh có rung (kênh cũ "tasks_due" không rung, Android không cho sửa nên thay kênh mới).
            val nm = ctx.getSystemService(NotificationManager::class.java)
            runCatching { nm.deleteNotificationChannel("tasks_due") }
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Việc đến hạn", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true); vibrationPattern = longArrayOf(0, 220, 140, 220)
            })
        }
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, OsActivity::class.java).setData(Uri.parse("aiteam://os/tasks")),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val lines = due.take(5).joinToString("\n") { "• ${it.title} — ${DueDates.label(it.due, today)}" }
        NotificationManagerCompat.from(ctx).notify(
            4201,
            NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.lu_list_todo)
                .setContentTitle("${due.size} việc cần làm").setContentText(due.first().title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
        prefs.edit().putString("reminded_on", today.toString()).apply()
        return Result.success()
    }

    private companion object { const val CHANNEL = "tasks_due_rung" }
}
