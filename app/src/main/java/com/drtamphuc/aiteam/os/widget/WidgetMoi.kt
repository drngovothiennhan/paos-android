package com.drtamphuc.aiteam.os.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.Lunar
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.OsApp
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.device.LichMay
import com.drtamphuc.aiteam.os.ngay.GomTin
import com.drtamphuc.aiteam.os.ui.InboxStore
import com.drtamphuc.aiteam.os.util.TraSom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Bộ widget gọn: chỉ chữ và hình tĩnh, không ảnh lớn, nên màn hình chính lật trang không bị khựng. */
sealed class WidgetMoi(private val loai: Loai) : AppWidgetProvider() {
    enum class Loai { GIO, VIEC, LENH, GOM }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = chay(context) { ve(it, loai) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, o: android.os.Bundle) = chay(context) { ve(it, loai) }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("viec").orEmpty()
        when (intent.action) {
            XONG -> chay(context) { c -> OsDb.get(c).dao().task(id)?.let { doi(c, it, true) } }
            HOAN -> chay(context) { c -> OsDb.get(c).dao().task(id)?.let { doi(c, it, false) } }
            XEM_HET -> chay(context) { c -> InboxStore.markSocialSeen(c, InboxStore.social(c).filter { !it.seen }.map { it.key }); ve(c, Loai.GOM) }
            else -> super.onReceive(context, intent)
        }
    }

    private fun chay(context: Context, viec: suspend (Context) -> Unit) {
        val xong = TraSom.hen(goAsync()); val c = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch { try { runCatching { viec(c) } } finally { xong.run() } }
    }

    private suspend fun doi(c: Context, t: Task, xong: Boolean) {
        val kho = (c as? OsApp)?.repository ?: return
        vuaXong = if (xong) t.id to t.title else null
        if (xong) kho.completeTask(t) else kho.reopenTask(t)
        ve(c, Loai.VIEC)
        // Dòng Hoàn tác tự ẩn sau ít giây; máy cho app ngủ trước đó thì lần vẽ kế sẽ ẩn.
        if (xong) CoroutineScope(Dispatchers.IO).launch { delay(8_000); if (vuaXong?.first == t.id) { vuaXong = null; runCatching { ve(c, Loai.VIEC) } } }
    }

    companion object {
        const val XONG = "com.drtamphuc.aiteam.WM_XONG"
        const val HOAN = "com.drtamphuc.aiteam.WM_HOAN"
        const val XEM_HET = "com.drtamphuc.aiteam.WM_XEM_HET"
        private const val SO_HANG = 6
        @Volatile internal var vuaXong: Pair<String, String>? = null
        private val khoa = Mutex()
        private val HANG = intArrayOf(R.id.wm_h0, R.id.wm_h1, R.id.wm_h2, R.id.wm_h3, R.id.wm_h4, R.id.wm_h5)
        private val TEN = intArrayOf(R.id.wm_t0, R.id.wm_t1, R.id.wm_t2, R.id.wm_t3, R.id.wm_t4, R.id.wm_t5)
        private val PHU = intArrayOf(R.id.wm_d0, R.id.wm_d1, R.id.wm_d2, R.id.wm_d3, R.id.wm_d4, R.id.wm_d5)
        private val TICK = intArrayOf(R.id.wm_x0, R.id.wm_x1, R.id.wm_x2, R.id.wm_x3, R.id.wm_x4, R.id.wm_x5)
        private val THAN = intArrayOf(R.id.wm_b0, R.id.wm_b1, R.id.wm_b2, R.id.wm_b3, R.id.wm_b4, R.id.wm_b5)
        private val SO = intArrayOf(R.id.wm_s0, R.id.wm_s1, R.id.wm_s2, R.id.wm_s3, R.id.wm_s4, R.id.wm_s5)

        private fun lop(l: Loai): Class<*> = when (l) { Loai.GIO -> WidgetGio::class.java; Loai.VIEC -> WidgetViec::class.java; Loai.LENH -> WidgetLenh::class.java; Loai.GOM -> WidgetGom::class.java }

        suspend fun veHet(c: Context) = Loai.entries.forEach { runCatching { ve(c, it) } }

        suspend fun ve(c: Context, l: Loai) = khoa.withLock {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, lop(l)))
            if (ids.isEmpty()) return@withLock
            // Cao bao nhiêu thì hiện bấy nhiêu dòng trọn vẹn, không để dòng bị cắt nửa.
            when (l) {
                Loai.GIO -> gio(c).let { v -> ids.forEach { m.updateAppWidget(it, v) } }
                Loai.LENH -> lenh(c).let { v -> ids.forEach { m.updateAppWidget(it, v) } }
                Loai.VIEC -> { val ds = xepViec(OsDb.get(c).dao().openTasksNow()); ids.forEach { m.updateAppWidget(it, viec(c, ds, soHang(cao(m, it), 40, if (vuaXong != null) 98 else 62), vuaXong)) } }
                Loai.GOM -> { val ds = nhomTin(c); ids.forEach { m.updateAppWidget(it, gom(c, ds, soHang(cao(m, it), 48, 60))) } }
            }
        }

        private fun cao(m: AppWidgetManager, id: Int) = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 200
        internal fun soHang(caoDp: Int, hang: Int, dau: Int) = ((caoDp - dau) / hang).coerceIn(1, SO_HANG)

        /** Việc có hạn gần nhất lên trước, việc không hạn xuống cuối. */
        internal fun xepViec(ds: List<Task>) = ds.filter { !it.done }.sortedBy { it.due.ifBlank { "9999" } }

        private fun nhomTin(c: Context) = GomTin.gom(InboxStore.mocDaXem(c).let { moc -> InboxStore.social(c).filter { !it.seen && it.time > moc } }.map { GomTin.Tin(it.key, it.from, it.title, it.text, it.time, it.seen) })

        private fun mo(c: Context, duong: String, ma: Int, nghe: Boolean = false) = PendingIntent.getActivity(c, 7000 + ma,
            Intent(c, OsActivity::class.java).setData(Uri.parse("aiteam://os/$duong")).putExtra("ngoai", true).apply { if (nghe) putExtra("nghe", true) }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        private fun bao(c: Context, l: Loai, viec: String, id: String = "") = PendingIntent.getBroadcast(c, 7100,
            Intent(c, lop(l)).setAction(viec).setData(Uri.parse("paos-widget://$viec/${Uri.encode(id)}")).putExtra("viec", id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        internal suspend fun gio(c: Context, luc: Long = System.currentTimeMillis()): RemoteViews {
            val ngay = Instant.ofEpochMilli(luc).atZone(ZoneId.systemDefault()).toLocalDate()
            val lich = runCatching { LichMay.trongNgay(c, ngay) }.getOrDefault(emptyList()).filter { !it.caNgay && it.batDau > luc }.minByOrNull { it.batDau }
            val viec = if (lich == null) runCatching { xepViec(OsDb.get(c).dao().openTasksNow()) }.getOrDefault(emptyList()).firstOrNull { it.due.isNotBlank() && it.due.take(10) <= ngay.toString() } else null
            return RemoteViews(c.packageName, R.layout.wm_gio).also {
                it.setTextViewText(R.id.wm_am, Lunar.label(Lunar.of(ngay.dayOfMonth, ngay.monthValue, ngay.year)).substringBefore(", năm"))
                it.setTextViewText(R.id.wm_sap_toi, sapToi(lich?.let { e -> e.batDau to e.tieu }, viec?.title))
                it.setOnClickPendingIntent(R.id.wm_goc, mo(c, "home", 1))
                it.setOnClickPendingIntent(R.id.wm_sap_toi, mo(c, if (lich != null) "lich" else if (viec != null) "tasks" else "home", 2))
            }
        }

        internal fun sapToi(lich: Pair<Long, String>?, viec: String?): String = when {
            lich != null -> Instant.ofEpochMilli(lich.first).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm")) + "  " + lich.second
            viec != null -> "Cần làm: $viec"
            else -> "Hôm nay không còn lịch"
        }

        internal fun lenh(c: Context) = RemoteViews(c.packageName, R.layout.wm_lenh).also {
            it.setOnClickPendingIntent(R.id.wm_go, mo(c, "assistant", 3))
            it.setOnClickPendingIntent(R.id.wm_noi, mo(c, "noi", 4))
            it.setOnClickPendingIntent(R.id.wm_ghi, mo(c, "notes", 5))
            it.setOnClickPendingIntent(R.id.wm_quet, mo(c, "scan", 6))
        }

        internal fun viec(c: Context, ds: List<Task>, hang: Int, vua: Pair<String, String>? = null, nay: LocalDate = LocalDate.now()) = RemoteViews(c.packageName, R.layout.wm_viec).also { v ->
            v.setTextViewText(R.id.wm_ten, if (ds.isEmpty()) "Việc cần làm" else "${ds.size} việc cần làm")
            v.setOnClickPendingIntent(R.id.wm_goc, mo(c, "tasks", 7))
            v.setOnClickPendingIntent(R.id.wm_nut_dau, mo(c, "tasks", 7))
            v.setViewVisibility(R.id.wm_trong, if (ds.isEmpty()) View.VISIBLE else View.GONE)
            for (i in 0 until SO_HANG) {
                val t = ds.getOrNull(i).takeIf { i < hang }
                v.setViewVisibility(HANG[i], if (t == null) View.GONE else View.VISIBLE)
                if (t == null) continue
                v.setTextViewText(TEN[i], t.title)
                v.setViewVisibility(PHU[i], if (t.due.isBlank()) View.GONE else View.VISIBLE)
                if (t.due.isNotBlank()) v.setTextViewText(PHU[i], com.drtamphuc.aiteam.os.brain.ViecNhe.hanDep(t.due, nay).replaceFirstChar { it.uppercase() })
                v.setContentDescription(TICK[i], "Xong việc ${t.title}")
                v.setOnClickPendingIntent(TICK[i], bao(c, Loai.VIEC, XONG, t.id))
                v.setOnClickPendingIntent(THAN[i], mo(c, "tasks", 7))
            }
            v.setViewVisibility(R.id.wm_hoan, if (vua == null) View.GONE else View.VISIBLE)
            if (vua != null) { v.setTextViewText(R.id.wm_hoan, "Hoàn tác: ${vua.second}"); v.setOnClickPendingIntent(R.id.wm_hoan, bao(c, Loai.VIEC, HOAN, vua.first)) }
        }

        internal fun gom(c: Context, ds: List<GomTin.Nhom>, hang: Int) = RemoteViews(c.packageName, R.layout.wm_gom).also { v ->
            val can = ds.count { it.muc == GomTin.Muc.CAN }
            v.setTextViewText(R.id.wm_ten, if (can > 0) "$can mục cần xem trước" else if (ds.isEmpty()) "Thông báo" else "${ds.sumOf { it.moi }} tin mới")
            v.setOnClickPendingIntent(R.id.wm_goc, mo(c, "inbox", 8))
            v.setViewVisibility(R.id.wm_nut_dau, if (ds.isEmpty()) View.GONE else View.VISIBLE)
            v.setOnClickPendingIntent(R.id.wm_nut_dau, bao(c, Loai.GOM, XEM_HET))
            v.setViewVisibility(R.id.wm_trong, if (ds.isEmpty()) View.VISIBLE else View.GONE)
            for (i in 0 until SO_HANG) {
                val n = ds.getOrNull(i).takeIf { i < hang }
                v.setViewVisibility(HANG[i], if (n == null) View.GONE else View.VISIBLE)
                if (n == null) continue
                v.setTextViewText(TEN[i], n.dau.tieu.ifBlank { n.dau.nguon })
                v.setTextViewText(PHU[i], listOf(n.dau.nguon, n.dau.chu).filter { it.isNotBlank() }.distinct().joinToString(" · "))
                v.setTextViewText(SO[i], if (n.moi > 1) "${n.moi}" else "")
            }
        }
    }
}

class WidgetGio : WidgetMoi(WidgetMoi.Loai.GIO)
class WidgetViec : WidgetMoi(WidgetMoi.Loai.VIEC)
class WidgetLenh : WidgetMoi(WidgetMoi.Loai.LENH)
class WidgetGom : WidgetMoi(WidgetMoi.Loai.GOM)
