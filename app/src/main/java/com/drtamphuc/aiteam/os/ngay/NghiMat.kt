package com.drtamphuc.aiteam.os.ngay

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.os.Process
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.drtamphuc.aiteam.os.Edition
import org.json.JSONObject
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Nhắc nghỉ khi lướt mạng xã hội quá lâu, và biết người dùng hay xem kênh nào để hỏi thăm cho đúng.
 * Chỉ dùng thời lượng mở ứng dụng (quyền "Truy cập dữ liệu sử dụng" do người dùng tự bật) và tên kênh đang phát ở thanh thông báo.
 * Không đọc màn hình, không biết đang xem bài nào. Mọi số liệu nằm trên máy, tắt là xoá.
 */
object NghiMat {
    private val APP = mapOf("com.zhiliaoapp.musically" to "TikTok", "com.ss.android.ugc.trill" to "TikTok", "com.facebook.katana" to "Facebook",
        "com.instagram.android" to "Instagram", "com.google.android.youtube" to "YouTube", "com.instagram.barcelona" to "Threads", "com.twitter.android" to "X")
    const val LAU = 45
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("paos_nghi_mat", Context.MODE_PRIVATE)
    fun bat(c: Context) = prefs(c).getBoolean("bat", true) && !Edition.chuan(c)
    fun datBat(c: Context, b: Boolean) { prefs(c).edit().putBoolean("bat", b).apply { if (!b) remove("kenh") }.apply(); if (b) hen(c) else runCatching { WorkManager.getInstance(c.applicationContext).cancelUniqueWork("nghi-mat") } }

    fun coQuyen(c: Context): Boolean = runCatching {
        c.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun hen(c: Context) = runCatching {
        if (bat(c)) WorkManager.getInstance(c.applicationContext).enqueueUniquePeriodicWork("nghi-mat", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<NghiMatWorker>(15, TimeUnit.MINUTES).build())
    }

    data class Moc(val luc: Long, val goi: String, val mo: Boolean)
    data class Luot(val phut: Int, val ten: String)

    /** Số phút lướt liền mạch tính tới lúc này: rời ra dưới 5 phút vẫn là một mạch, nghỉ lâu hơn thì tính lại từ đầu. */
    fun lienMach(ds: List<Moc>, bayGio: Long, ten: Map<String, String> = APP): Luot? {
        var dau = 0L; var goi = ""
        val khuc = mutableListOf<Triple<Long, Long, String>>()
        ds.sortedBy { it.luc }.forEach { m ->
            if (m.mo) { if (goi.isNotEmpty()) khuc += Triple(dau, m.luc, goi); goi = m.goi; dau = m.luc } else if (m.goi == goi) { khuc += Triple(dau, m.luc, goi); goi = "" }
        }
        if (goi.isNotEmpty()) khuc += Triple(dau, bayGio, goi)
        val luot = khuc.filter { it.third in ten && it.second > it.first }
        var cuoi = bayGio; var tong = 0L; val theo = mutableMapOf<String, Long>()
        for ((a, b, g) in luot.asReversed()) {
            if (cuoi - b > 5 * 60_000L) break
            tong += b - a; theo.merge(ten.getValue(g), b - a) { x, y -> x + y }; cuoi = a
        }
        val nhieu = theo.maxByOrNull { it.value } ?: return null
        return Luot((tong / 60_000).toInt(), nhieu.key)
    }

    /** Nhắc nhiều nhất ba lần một ngày, cách nhau hai tiếng; đêm khuya thì nhắc sớm hơn. */
    fun nenNhac(l: Luot?, luc: LocalDateTime, lanCuoi: LocalDateTime?, homNay: Int): Boolean =
        l != null && l.phut >= (if (luc.hour >= 23 || luc.hour < 5) 25 else LAU) && homNay < 3 && (lanCuoi == null || lanCuoi.plusHours(2).isBefore(luc))

    fun loi(l: Luot, xung: String, luc: LocalDateTime, mai: String?): Pair<String, String> = when {
        luc.hour >= 23 || luc.hour < 5 -> "Khuya rồi $xung" to "Mình lướt ${l.ten} ${l.phut} phút rồi${mai?.let { ", mai còn $it" }.orEmpty()}. Cất máy ngủ nhé, việc gì em giữ cho."
        else -> "Nghỉ mắt chút $xung ơi" to "${l.phut} phút liền trên ${l.ten} rồi. Đứng dậy đi một vòng rồi mình xem tiếp."
    }

    // ── Kênh hay xem ──
    fun themKenh(cu: String?, kenh: String, tua: String): String {
        val j = runCatching { JSONObject(cu ?: "{}") }.getOrDefault(JSONObject())
        val o = j.optJSONObject(kenh) ?: JSONObject()
        if (o.optString("cuoi") == tua) return j.toString() // cùng một video, không đếm lại
        j.put(kenh.take(60), JSONObject().put("n", o.optInt("n") + 1).put("cuoi", tua.take(120)))
        if (j.length() > 60) j.keys().asSequence().toList().minByOrNull { j.getJSONObject(it).optInt("n") }?.let { j.remove(it) }
        return j.toString()
    }
    fun hayXem(s: String?): String? = runCatching { JSONObject(s ?: "{}").let { j -> j.keys().asSequence().maxByOrNull { j.getJSONObject(it).optInt("n") }?.takeIf { j.getJSONObject(it).optInt("n") >= 4 } } }.getOrNull()
    fun hayXem(c: Context): String? = if (bat(c)) hayXem(prefs(c).getString("kenh", null)) else null

    internal fun ghiKenh(c: Context) = runCatching {
        c.getSystemService(MediaSessionManager::class.java).getActiveSessions(ComponentName(c, com.drtamphuc.aiteam.NotifListener::class.java)).filter { it.packageName in APP }.forEach { s ->
            val kenh = s.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty().trim(); val tua = s.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty().trim()
            if (kenh.isNotEmpty() && tua.isNotEmpty()) prefs(c).edit().putString("kenh", themKenh(prefs(c).getString("kenh", null), kenh, tua)).apply()
        }
    }

    private fun docMoc(c: Context, bayGio: Long): List<Moc> {
        val e = c.getSystemService(UsageStatsManager::class.java).queryEvents(bayGio - 4 * 3600_000L, bayGio)
        val x = UsageEvents.Event(); val ds = mutableListOf<Moc>()
        while (e.hasNextEvent()) { e.getNextEvent(x)
            when (x.eventType) { UsageEvents.Event.ACTIVITY_RESUMED -> ds += Moc(x.timeStamp, x.packageName, true); UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> ds += Moc(x.timeStamp, x.packageName, false) } }
        return ds
    }

    internal fun xet(c: Context, luc: LocalDateTime = LocalDateTime.now()) {
        ghiKenh(c)
        if (!coQuyen(c)) return
        val l = lienMach(docMoc(c, System.currentTimeMillis()), System.currentTimeMillis())
        val p = prefs(c); val ngay = luc.toLocalDate().toString()
        val lan = if (p.getString("ngay", "") == ngay) p.getInt("lan", 0) else 0
        val cuoi = p.getString("cuoi", null)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        if (!nenNhac(l, luc, cuoi, lan)) return
        val mai = com.drtamphuc.aiteam.os.hoc.NhipHoc.tai(c).ngay(if (luc.hour < 5) luc.toLocalDate() else luc.toLocalDate().plusDays(1)).firstOrNull()?.let { "${it.mon} lúc ${com.drtamphuc.aiteam.os.hoc.ThoiKhoaBieu.phut(it.bd)}" }
        val (t, n) = loi(l!!, Edition.xung(c), luc, mai)
        Nhac.bao(c, 5190, t, n, "assistant")
        p.edit().putString("ngay", ngay).putInt("lan", lan + 1).putString("cuoi", luc.toString()).apply()
    }
}

class NghiMatWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result { if (NghiMat.bat(applicationContext)) runCatching { NghiMat.xet(applicationContext) }; return Result.success() }
}
