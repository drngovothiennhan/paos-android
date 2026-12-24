package com.drtamphuc.aiteam.os.record

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.drtamphuc.aiteam.os.data.Api
import com.drtamphuc.aiteam.os.data.NotSignedIn
import com.drtamphuc.aiteam.os.data.Rejected
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Gửi cuốn chiếu: cuộc họp/buổi học ghi theo đoạn 3 phút; đoạn nào đóng xong được gửi ngay lên máy chủ để chép lời
 * trong lúc vẫn đang họp. Bấm Dừng thì máy chủ chỉ còn chép đoạn cuối, biên bản ra sau vài phút thay vì chờ cả buổi.
 *
 * Mỗi đoạn đã đóng được giữ một bản (liên kết cứng, không tốn thêm chỗ) trong gui-doan/<phiên>/ để việc ghép tệp
 * trên máy xoá đoạn gốc cũng không làm mất bản chờ gửi. Đoạn nào không đóng trọn (app bị tắt) thì không gửi:
 * máy chủ báo thiếu (409) và app tự gửi cả tệp như cách cũ, không mất nội dung.
 */
/** Cách gửi một đoạn lên máy chủ (thật: Api.uploadDoan; kiểm thử: giả lập). */
typealias GuiLen = (tep: File, phien: String, stt: Int, bd: Int, ten: String) -> Any?

object GuiDoan {
    const val XONG = 0
    const val BO = 1
    const val THU_LAI = 2
    private const val GIU_TOI_DA_MS = 3L * 24 * 3600_000

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("gui_doan", Context.MODE_PRIVATE)
    private fun thuMuc(c: Context, phien: String) = File(File(c.applicationContext.filesDir, "gui-doan"), phien)
    fun tepGui(c: Context, phien: String, stt: Int) = File(thuMuc(c, phien), "%03d.m4a".format(stt))

    @Synchronized private fun doc(c: Context, phien: String): JSONObject? =
        prefs(c).getString(phien, null)?.let { runCatching { JSONObject(it) }.getOrNull() }

    @Synchronized private fun sua(c: Context, phien: String, f: (JSONObject) -> Unit) {
        val j = doc(c, phien) ?: return
        f(j)
        prefs(c).edit().putString(phien, j.toString()).apply()
    }

    @Synchronized fun batDau(c: Context, phien: String, ten: String) {
        if (doc(c, phien) != null) return
        prefs(c).edit().putString(phien, JSONObject().put("ten", ten).put("luc", System.currentTimeMillis()).put("d", JSONObject()).toString()).apply()
    }

    /** Máy ghi vừa mở đoạn [stt] bắt đầu ở giây [bd] của buổi. */
    fun moDoan(c: Context, phien: String, stt: Int, bd: Int, tep: String) = sua(c, phien) { j ->
        j.getJSONObject("d").put(stt.toString(), JSONObject().put("bd", bd).put("tep", tep))
    }

    /** Đoạn [stt] đã đóng trọn: giữ một bản chờ gửi rồi xếp lượt gửi khi có mạng. */
    fun dongDoan(c: Context, phien: String, stt: Int, goc: File) {
        val x = doc(c, phien)?.optJSONObject("d")?.optJSONObject(stt.toString()) ?: return
        if (!goc.isFile || goc.length() < 1000) return
        val dich = tepGui(c, phien, stt)
        val coBan = runCatching {
            dich.parentFile?.mkdirs(); dich.delete()
            // Liên kết cứng (không tốn thêm chỗ); máy/ổ không hỗ trợ thì chép.
            runCatching { android.system.Os.link(goc.absolutePath, dich.absolutePath) }
            if (!dich.isFile || dich.length() != goc.length()) goc.copyTo(dich, overwrite = true)
            dich.isFile
        }.getOrDefault(false)
        if (!coBan) return
        sua(c, phien) { j -> j.getJSONObject("d").put(stt.toString(), x.put("dong", true)) }
        WorkManager.getInstance(c).enqueueUniqueWork(
            "doan-$phien-$stt", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<GuiDoanWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .setInputData(workDataOf("phien" to phien, "stt" to stt))
                .build(),
        )
    }

    /** Tổng số đoạn đã mở của phiên (máy chủ cần đủ 1..tổng mới ghép). */
    fun tong(c: Context, phien: String): Int =
        doc(c, phien)?.optJSONObject("d")?.keys()?.asSequence()?.mapNotNull { it.toIntOrNull() }?.maxOrNull() ?: 0

    /** Số đoạn đã gửi xong / đã đóng, để màn hình báo tiến độ. */
    fun tienDo(c: Context, phien: String): Pair<Int, Int> {
        val d = doc(c, phien)?.optJSONObject("d") ?: return 0 to 0
        val ds = d.keys().asSequence().map { d.getJSONObject(it) }.toList()
        return ds.count { it.optBoolean("gui") } to ds.count { it.optBoolean("dong") }
    }

    /** Gửi một đoạn. Trả XONG (đã có trên máy chủ), BO (không gửi được và sẽ không thử nữa) hoặc THU_LAI (lỗi mạng). */
    fun guiMot(c: Context, phien: String, stt: Int, gui: GuiLen): Int {
        val j = doc(c, phien) ?: return BO
        val x = j.optJSONObject("d")?.optJSONObject(stt.toString()) ?: return BO
        if (x.optBoolean("gui")) return XONG
        val f = tepGui(c, phien, stt)
        if (!f.isFile) return BO
        return try {
            gui(f, phien, stt, x.optInt("bd"), j.optString("ten"))
            sua(c, phien) { k -> k.getJSONObject("d").optJSONObject(stt.toString())?.put("gui", true) }
            f.delete()
            XONG
        } catch (_: NotSignedIn) { BO
        } catch (_: Rejected) { f.delete(); BO
        } catch (_: IOException) { THU_LAI }
    }

    /** Trước khi chốt biên bản: gửi nốt các đoạn đã đóng mà chưa gửi. Lỗi mạng thì ném ra để lượt đồng bộ sau thử lại. */
    fun guiConLai(c: Context, phien: String, gui: GuiLen) {
        val d = doc(c, phien)?.optJSONObject("d") ?: return
        val cho = d.keys().asSequence().mapNotNull { it.toIntOrNull() }.sorted()
            .filter { d.getJSONObject(it.toString()).let { x -> x.optBoolean("dong") && !x.optBoolean("gui") } }.toList()
        for (stt in cho) if (guiMot(c, phien, stt, gui) == THU_LAI) throw IOException("Chưa gửi được đoạn $stt lên máy chủ")
    }

    @Synchronized fun quen(c: Context, phien: String) {
        prefs(c).edit().remove(phien).apply()
        thuMuc(c, phien).deleteRecursively()
    }

    /** Dọn phiên quá 3 ngày chưa chốt được (máy chủ không nhận, đổi máy chủ…) để không chiếm bộ nhớ. */
    fun donCu(c: Context) {
        val bay = System.currentTimeMillis() - GIU_TOI_DA_MS
        for ((k, v) in prefs(c).all) {
            val luc = runCatching { JSONObject(v as String).optLong("luc") }.getOrDefault(0L)
            if (luc < bay) quen(c, k)
        }
        val conLai = prefs(c).all.keys
        File(c.applicationContext.filesDir, "gui-doan").listFiles()?.filter { it.name !in conLai }?.forEach { it.deleteRecursively() }
    }
}

class GuiDoanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val phien = inputData.getString("phien") ?: return Result.success()
        val stt = inputData.getInt("stt", 0)
        return when (GuiDoan.guiMot(applicationContext, phien, stt, Api(applicationContext)::uploadDoan)) {
            GuiDoan.THU_LAI -> if (runAttemptCount < 6) Result.retry() else Result.success()
            else -> Result.success()
        }
    }
}
