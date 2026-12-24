package com.drtamphuc.aiteam.os

import android.app.Application
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.SyncWorker

class OsApp : Application() {
    val repository by lazy { Repository(this) }

    override fun onCreate() {
        super.onCreate()
        com.drtamphuc.aiteam.os.data.NhatKyGui.khoiTao(this)
        SyncWorker.schedule(this)
        com.drtamphuc.aiteam.os.ngay.NhoNhanh.cho(this)
        Report.installCrashCatcher(this)
        com.drtamphuc.aiteam.os.ui.LinhVat.nap(this)
        // Trạng thái robot tạo ở snapshot chung, trước mọi giao diện Compose (tránh văng "state created after the snapshot").
        runCatching { com.drtamphuc.aiteam.os.ui.RobotLook.load(this) }
        // Cùng lý do cho mọi object giữ trạng thái giao diện: khởi tạo ngay ở đây, không để lần đầu rơi vào giữa lúc vẽ danh sách.
        runCatching {
            listOf(com.drtamphuc.aiteam.os.ui.Look, com.drtamphuc.aiteam.os.ui.Handoff, com.drtamphuc.aiteam.os.ui.VeDau, com.drtamphuc.aiteam.os.ui.PinTick,
                com.drtamphuc.aiteam.os.ui.DockLayout, com.drtamphuc.aiteam.os.ui.HomeLayout, com.drtamphuc.aiteam.os.ui.HomeProfile, com.drtamphuc.aiteam.os.ui.DichThongBao,
                com.drtamphuc.aiteam.os.ui.LichMayState, com.drtamphuc.aiteam.os.ui.CanKetNoi, com.drtamphuc.aiteam.os.ui.HuongPc, com.drtamphuc.aiteam.os.ui.BriefingPrefs,
                com.drtamphuc.aiteam.os.ui.HocState).forEach { it.hashCode() }
        }
    }
}
