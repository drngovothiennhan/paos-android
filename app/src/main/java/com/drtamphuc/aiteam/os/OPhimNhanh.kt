package com.drtamphuc.aiteam.os

import android.accessibilityservice.AccessibilityService
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.drtamphuc.aiteam.AIAccessibilityService
import com.drtamphuc.aiteam.os.ngay.PhimNong
import com.drtamphuc.aiteam.os.ui.NgheActivity

/** Ô Cài đặt nhanh cho người không muốn dùng phím cứng. */
abstract class OPhimNhanh(private val viec: PhimNong.Viec) : TileService() {
    override fun onStartListening() { super.onStartListening(); qsTile?.apply { label = viec.nhan; state = Tile.STATE_INACTIVE; updateTile() } }

    override fun onClick() {
        super.onClick()
        if (viec == PhimNong.Viec.CHEP) return mo(Intent(this, NgheActivity::class.java))
        val s = AIAccessibilityService.get() ?: return mo(Intent(this, OsActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse("paos://os/settings")))
        // Khép rèm rồi mới chụp để ảnh là màn đang xem.
        if (Build.VERSION.SDK_INT >= 31) s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) else s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        Handler(Looper.getMainLooper()).postDelayed({ PhimNong.lam(s, viec) }, 650)
    }

    private fun mo(i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 4420 + viec.ordinal, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}

class ONhoMan : OPhimNhanh(PhimNong.Viec.NHO)
class ODichMan : OPhimNhanh(PhimNong.Viec.DICH)
class OChepLoi : OPhimNhanh(PhimNong.Viec.CHEP)
