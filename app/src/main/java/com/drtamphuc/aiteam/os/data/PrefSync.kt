package com.drtamphuc.aiteam.os.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sở thích của sếp lưu trên máy chủ (/api/so-thich) để mọi thiết bị giống nhau:
 * kiểu giao diện, thông báo đã ẩn, gợi ý đã gạt đi. Trong máy chỉ giữ bản sao để mở app không mạng vẫn đúng.
 */
object PrefSync {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("so_thich_may_chu", Context.MODE_PRIVATE)

    /** Gợi ý của Bộ não sếp đã gạt đi (dùng chung mọi máy). */
    fun hiddenHints(c: Context): Set<String> = prefs(c).getStringSet("anGoiY", emptySet()) ?: emptySet()

    /** Thông báo sếp đã ẩn trên bất kỳ máy nào. */
    fun hiddenNotices(c: Context): Set<String> = prefs(c).getStringSet("anThongBao", emptySet()) ?: emptySet()

    /** Thông báo / tin MXH sếp đã đọc trên bất kỳ máy nào (điện thoại ↔ máy tính bảng). */
    fun seenNotices(c: Context): Set<String> = prefs(c).getStringSet("daXemThongBao", emptySet()) ?: emptySet()

    /** Mã việc / lệnh duyệt sếp đã duyệt hoặc huỷ trên bất kỳ máy nào. */
    fun approvedIds(c: Context): Set<String> = prefs(c).getStringSet("daDuyet", emptySet()) ?: emptySet()

    /** Đồng bộ tức thì từ máy chủ (dùng trong coroutine khi mở màn Thông báo / Duyệt lệnh). */
    suspend fun pullSync(c: Context): JSONObject? = runCatching {
        val j = Api(c.applicationContext).getObject("/api/so-thich")
        prefs(c).edit()
            .putStringSet("anGoiY", j.optJSONArray("anGoiY").strings())
            .putStringSet("anThongBao", j.optJSONArray("anThongBao").strings())
            .putStringSet("daXemThongBao", j.optJSONArray("daXemThongBao").strings())
            .putStringSet("daDuyet", j.optJSONArray("daDuyet").strings())
            .apply()
        j
    }.getOrNull()

    /** Lấy bản trên máy chủ, gọi [apply] với phần giao diện. Lỗi mạng thì giữ bản sao cũ. */
    fun pull(c: Context, apply: (skin: String?, mode: String?, size: String?) -> Unit) = scope.launch {
        val j = pullSync(c) ?: return@launch
        val gd = j.optJSONObject("giaoDien") ?: JSONObject()
        apply(gd.optString("skin").ifBlank { null }, gd.optString("mode").ifBlank { null }, gd.optString("size").ifBlank { null })
    }

    fun pushLook(c: Context, key: String, value: String) = post(c, JSONObject().put("giaoDien", JSONObject().put(key, value)))

    fun hideNotices(c: Context, keys: Collection<String>) {
        prefs(c).edit().putStringSet("anThongBao", hiddenNotices(c) + keys).apply()
        post(c, JSONObject().put("anThongBao", JSONArray(keys.toList())))
    }

    fun markSeenNotices(c: Context, keys: Collection<String>) {
        if (keys.isEmpty()) return
        val merged = (seenNotices(c) + keys).toList().takeLast(800).toSet()
        prefs(c).edit().putStringSet("daXemThongBao", merged).apply()
        post(c, JSONObject().put("daXemThongBao", JSONArray(keys.toList())))
    }

    fun markApproved(c: Context, id: String) {
        if (id.isBlank()) return
        val merged = (approvedIds(c) + id).toList().takeLast(800).toSet()
        prefs(c).edit().putStringSet("daDuyet", merged).apply()
        post(c, JSONObject().put("daDuyet", JSONArray(listOf(id))))
    }

    fun hideHint(c: Context, id: String) {
        prefs(c).edit().putStringSet("anGoiY", hiddenHints(c) + id).apply()
        post(c, JSONObject().put("anGoiY", JSONArray(listOf(id))))
    }

    private fun post(c: Context, body: JSONObject) = scope.launch { runCatching { Api(c.applicationContext).post("/api/so-thich", body) } }

    private fun JSONArray?.strings(): Set<String> = (0 until (this?.length() ?: 0)).mapNotNull { this?.optString(it) }.filter { it.isNotBlank() }.toSet()
}
