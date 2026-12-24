package com.drtamphuc.aiteam.os.ota

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/** Nhận kết quả cài từ PackageInstaller: cần xác nhận thì mở hộp xác nhận; lỗi thì báo về máy chủ. */
/** Bản mới vừa thay xong (app tự cập nhật): báo "Đã cập nhật PAOS x". */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching { Updater.baoDaCapNhat(context) }
        // Bản mới có thể đổi số hiệu các ô trên widget: vẽ lại đầy đủ để màn hình chính không giữ ảnh cũ ở sai chỗ.
        runCatching { com.drtamphuc.aiteam.os.widget.OsWidget.boQuaGioiHan(); com.drtamphuc.aiteam.os.widget.OsWidget.lamMoiTatCa(context) }
    }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    // Đang mở app thì bật hộp xác nhận ngay; chạy nền (tự cập nhật) thì báo một chạm.
                    if (android.app.ActivityManager.RunningAppProcessInfo().also { android.app.ActivityManager.getMyMemoryState(it) }.importance <= android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) runCatching { context.startActivity(Intent(confirm).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    else Updater.baoCanXacNhan(context, confirm)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "lỗi cài"
                com.drtamphuc.aiteam.os.Report.send(context.applicationContext, "cai-ket-qua", msg)
                Updater.markFailed(msg)
            }
        }
    }
}
