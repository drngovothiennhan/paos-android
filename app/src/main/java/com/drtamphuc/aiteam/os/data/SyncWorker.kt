package com.drtamphuc.aiteam.os.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.drtamphuc.aiteam.os.Reminders
import java.util.concurrent.TimeUnit

/** Đồng bộ nền khi có mạng; nhắc việc đến hạn chạy được cả khi mất mạng. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val daGhep = com.drtamphuc.aiteam.WidgetApiClient.canCall(applicationContext)
        val result: kotlin.Result<Unit> = if (daGhep) Repository(applicationContext).sync() else kotlin.Result.success(Unit)
        runCatching { com.drtamphuc.aiteam.os.ota.Updater.notifyIfNew(applicationContext) }
        // Lệnh giao AI Team lúc mất mạng (Chờ mạng): gửi lại đúng một lần, máy chủ chống trùng theo khoá
        if (daGhep) runCatching { HangChoGui.guiHet(applicationContext) { Api(applicationContext).post("/api/jobs", it) } }
        // D03: lượt Trợ lý chưa gửi được (mất mạng) thì gửi tiếp lên lịch sử máy chủ
        if (daGhep) runCatching { DongBoTroLy.day(applicationContext) }
        runCatching { com.drtamphuc.aiteam.os.hoc.LichGoogle.dongBo(applicationContext) }
        runCatching { com.drtamphuc.aiteam.os.ngay.KhongGian.docConLai(applicationContext) }
        if (daGhep) runCatching { com.drtamphuc.aiteam.os.hoc.LichNhac.dongBo(applicationContext) { Api(applicationContext).getArray("/api/schedules") } }
        if (daGhep) com.drtamphuc.aiteam.os.hoc.LichChung.dongBo(applicationContext)
        if (daGhep) runCatching { LuuVeMay.quet(applicationContext) }
        // Bài học cách làm đã duyệt ở AI Team
        if (daGhep) runCatching { com.drtamphuc.aiteam.os.brain.CachLam.dongBo(applicationContext, { org.json.JSONObject(Api(applicationContext).get("/api/cach-lam/goi")) }) }
        // AI trên máy ôn bài: nhận điểm, tự làm đề lúc máy rảnh và đang sạc, gửi AI Team chấm.
        if (daGhep) runCatching { com.drtamphuc.aiteam.os.brain.SoNao.onNen(applicationContext) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
        runCatching { com.drtamphuc.aiteam.os.congdong.ChoKyNang.tuCapNhatMon(applicationContext) }
        // Kênh 2: PAOS Brain (AI local) — tự tải trên Wi-Fi khi máy chủ phát hành, chỉ báo thông báo.
        runCatching { com.drtamphuc.aiteam.os.ai.ModelUpdates.check(applicationContext); com.drtamphuc.aiteam.os.ai.ModelDownloads.nen(applicationContext) }
        runCatching { com.drtamphuc.aiteam.os.congdong.CongDong.kiemTraThongBao(applicationContext) }
        runCatching { com.drtamphuc.aiteam.os.congdong.KhoCapNhat.kiemTra(applicationContext) }
        // Tín hiệu cho bộ não trung tâm (pin, đang sạc). Máy chủ chỉ lưu nguồn sếp đã bật ở Trung tâm → Dữ liệu.
        if (daGhep) runCatching {
            val d = com.drtamphuc.aiteam.os.device.Hardware.snapshot(applicationContext)
            if (d.batteryPercent >= 0) Api(applicationContext).post(
                "/api/cam-bien",
                org.json.JSONObject().put("action", "push").put("device", android.os.Build.MODEL).put("source", "apk")
                    .put("items", org.json.JSONObject().put("battery", org.json.JSONObject().put("level", d.batteryPercent).put("charging", d.charging))),
            )
        }
        // Thói quen (chỉ con số) gửi về AI Team mỗi ngày một lần để cải tiến app; bản cộng đồng không gửi.
        if (daGhep && !com.drtamphuc.aiteam.os.Edition.chuan(applicationContext)) runCatching {
            com.drtamphuc.aiteam.os.ngay.ThoiQuen.guiNeuDenHan(applicationContext, { Api(applicationContext).post("/api/paos/thoi-quen", it.put("device", android.os.Build.MODEL)) })
        }
        // Chỗ PAOS làm chưa tới gửi về AI Team để sửa; bản cộng đồng không gửi.
        if (daGhep && !com.drtamphuc.aiteam.os.Edition.chuan(applicationContext)) runCatching {
            com.drtamphuc.aiteam.os.brain.SoLoi.gui(applicationContext) { Api(applicationContext).post("/api/paos/loi", it.put("device", android.os.Build.MODEL)) }
        }
        val error = result.exceptionOrNull()
        // Bản ghi lớn chưa gửi xong (mạng yếu, hết lượt chạy nền): xin chạy lại sớm để gửi tiếp phần còn lại, không đợi 1 giờ.
        val conBanGhi = daGhep && error !is NotSignedIn && runCatching { Repository(applicationContext).conBanGhiChoGui() }.getOrDefault(false)
        return if (conBanGhi && runAttemptCount < 20) Result.retry()
        else if (error == null || error is NotSignedIn) Result.success() else Result.retry()
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Gửi ngay khi có mạng: dùng sau mỗi lần ghi trên máy. */
        fun soon(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "sync-now", ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).build(),
            )
        }

        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.enqueueUniquePeriodicWork(
                "sync", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS).setConstraints(online).build(),
            )
            wm.enqueueUniquePeriodicWork(
                "reminders", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Reminders>(3, TimeUnit.HOURS).build(),
            )
            com.drtamphuc.aiteam.os.ngay.NghiMat.hen(context)
        }
    }
}
