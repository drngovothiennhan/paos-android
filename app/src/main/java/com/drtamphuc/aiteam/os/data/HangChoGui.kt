package com.drtamphuc.aiteam.os.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hàng chờ gửi khi mất mạng (trạng thái "Chờ mạng"): lệnh giao AI Team được giữ trên máy kèm khoá chống trùng,
 * có mạng thì gửi lại đúng một lần (máy chủ nhận khoá trùng thì trả lại việc cũ, không tạo việc mới).
 */
object HangChoGui {
    private const val P = "paos_hang_cho_gui"
    private const val K = "ds"
    private const val TOI_DA = 20

    data class Muc(val lenh: String, val khoa: String, val luc: Long, val cuoc: String?)

    fun ds(ctx: Context): List<Muc> {
        val a = runCatching { JSONArray(ctx.getSharedPreferences(P, 0).getString(K, "[]")) }.getOrElse { JSONArray() }
        return (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { Muc(it.optString("lenh"), it.optString("khoa"), it.optLong("luc"), it.optString("cuoc").ifBlank { null }) }
        }.filter { it.lenh.isNotBlank() && it.khoa.isNotBlank() }
    }

    private fun luu(ctx: Context, ds: List<Muc>) {
        val a = JSONArray()
        ds.takeLast(TOI_DA).forEach { a.put(JSONObject().put("lenh", it.lenh).put("khoa", it.khoa).put("luc", it.luc).put("cuoc", it.cuoc ?: "")) }
        ctx.getSharedPreferences(P, 0).edit().putString(K, a.toString()).apply()
    }

    fun them(ctx: Context, lenh: String, khoa: String, cuoc: String?, now: Long = System.currentTimeMillis()) {
        val cu = ds(ctx).filter { it.khoa != khoa }
        luu(ctx, cu + Muc(lenh, khoa, now, cuoc))
    }

    /** Gửi hết hàng chờ, không bỏ mục nào (không làm mất lệnh đã báo lưu). Trả số mục đã gửi được. */
    fun guiHet(ctx: Context, post: (JSONObject) -> JSONObject): Int {
        var ok = 0
        val conLai = mutableListOf<Muc>()
        for (m in ds(ctx)) {
            val body = JSONObject().put("command", m.lenh).put("nguon", "tro-ly").put("maKhach", m.khoa)
            if (runCatching { post(body).optString("id").isNotBlank() }.getOrDefault(false)) ok++ else conLai += m
        }
        luu(ctx, conLai)
        return ok
    }
}
