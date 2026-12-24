package com.drtamphuc.aiteam.os

/**
 * Địa chỉ được tin: chỉ https của drtamphuc.com. Dùng cho mọi địa chỉ đến từ bên ngoài app (liên kết ghép đôi,
 * Intent mở WebView) để trang web hay app khác không đổi được máy chủ hoặc mở trang lạ có cầu nối điều khiển.
 */
object LienKet {
    @JvmStatic
    fun tinCay(url: String?): Boolean {
        val u = runCatching { java.net.URI(url.orEmpty()) }.getOrNull() ?: return false
        val host = u.host?.lowercase() ?: return false
        return u.scheme.equals("https", ignoreCase = true) && u.rawUserInfo == null &&
            (host == "drtamphuc.com" || host.endsWith(".drtamphuc.com"))
    }

    /**
     * Google trả người dùng về https://ai.drtamphuc.com/api/google/callback?state=paos_ws_…. Android mở thẳng liên kết đó bằng app
     * (app nhận mọi địa chỉ của máy chủ), nên app phải tự đi nốt bước cuối thay vì hiện trang web (23/12: hiện "phiên đã hết hạn").
     */
    @JvmStatic
    fun veTuGoogle(url: String?): Boolean {
        if (!tinCay(url)) return false
        val u = java.net.URI(url.orEmpty())
        val q = u.rawQuery.orEmpty().split('&')
        return u.path in setOf("/api/google/callback", "/cong-dong/google-workspace/callback") && q.any { it.startsWith("state=paos_ws_") }
    }

    /** Lấy liên kết vào app từ trang máy chủ trả về. Chỉ nhận đúng dạng cong-dong?token=…(&g_code=…). */
    @JvmStatic
    fun lienKetVao(trang: String): String? =
        Regex("(?:intent|aiteam)://(cong-dong\\?token=[A-Za-z0-9_%-]{20,240}(?:&(?:amp;)?g_code=[A-Za-z0-9_%-]{12,240})?)").find(trang)
            ?.let { "aiteam://" + it.groupValues[1].replace("&amp;", "&") }

    /** Ghép đôi chỉ nhận khi không đổi máy chủ hoặc đổi sang địa chỉ được tin. */
    @JvmStatic
    fun ghepDuoc(origin: String?): Boolean = origin.isNullOrEmpty() || tinCay(origin)
}
