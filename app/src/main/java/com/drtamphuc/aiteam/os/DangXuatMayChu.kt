package com.drtamphuc.aiteam.os

import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import com.drtamphuc.aiteam.WidgetApiClient
import java.net.HttpURLConnection
import java.net.URL

/** Đăng xuất máy chủ trên riêng máy này: thu hồi phiên ở máy chủ, xoá phiên và mã ghép trên máy, dừng nhận lệnh. Ghi chú, việc trên máy vẫn còn. */
object DangXuatMayChu {
    /** Tên cookie của chuỗi "a=1; b=2". */
    internal fun tenCookie(chuoi: String?): List<String> = chuoi.orEmpty().split(';').map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }.distinct()

    /** Gọi ở luồng nền. true: máy chủ đã thu hồi phiên; false: đã xoá trên máy, máy chủ chưa phản hồi. */
    fun lam(c: Context): Boolean {
        val app = c.applicationContext
        val goc = WidgetApiClient.getOrigin(app)
        val thuHoi = runCatching {
            (URL("$goc/logout").openConnection() as HttpURLConnection).run {
                instanceFollowRedirects = false; connectTimeout = 6000; readTimeout = 8000
                WidgetApiClient.auth(app, this)
                try { responseCode in 200..399 } finally { disconnect() }
            }
        }.getOrDefault(false)
        xoaTrenMay(app, goc)
        return thuHoi
    }

    internal fun xoaTrenMay(app: Context, goc: String) {
        // Dừng trước khi xoá để vòng nhận lệnh không ghi phiên cũ lại
        val p = WidgetApiClient.prefs(app); val tuTat = p.getBoolean("phone_agent_user_off", false)
        runCatching { com.drtamphuc.aiteam.PhoneAgentService.stop(app) }
        // stop() ghi "người dùng tự tắt"; đăng xuất không phải tự tắt, nên đăng nhập lại thì vẫn tự nhận lệnh như trước
        p.edit().putBoolean("phone_agent_user_off", tuTat).commit()
        runCatching { app.stopService(Intent(app, com.drtamphuc.aiteam.NotifyPollService::class.java)) }
        p.edit().remove("token").commit()
        app.getSharedPreferences("aiteam_auth", Context.MODE_PRIVATE).edit().clear().commit()
        runCatching {
            val cm = CookieManager.getInstance()
            for (t in tenCookie(cm.getCookie(goc))) for (duoi in listOf("", "; Domain=" + URL(goc).host)) cm.setCookie(goc, "$t=; Path=/; Max-Age=0; Secure$duoi")
            cm.flush()
        }
        runCatching { com.drtamphuc.aiteam.os.widget.OsWidget.refresh(app) }
    }
}
