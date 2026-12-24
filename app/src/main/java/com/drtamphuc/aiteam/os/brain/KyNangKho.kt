package com.drtamphuc.aiteam.os.brain

import android.content.Context
import java.io.File

/** Kho gói kỹ năng trên máy: gói lõi đi kèm app (assets/kynang) + gói người dùng nạp (filesDir/kynang). Bật/tắt từng gói. */
object KyNangKho {
    data class Muc(val kyNang: KyNang, val loi: Boolean, val bat: Boolean)

    private fun dir(c: Context) = File(c.filesDir, "kynang").apply { mkdirs() }
    private fun prefs(c: Context) = c.getSharedPreferences("kynang", Context.MODE_PRIVATE)
    private fun tat(c: Context): Set<String> = prefs(c).getStringSet("tat", emptySet()) ?: emptySet()

    fun danhSach(c: Context): List<Muc> {
        val off = tat(c)
        val loi = runCatching { c.assets.list("kynang")?.filter { it.endsWith(".json") }.orEmpty() }.getOrDefault(emptyList()).mapNotNull { n ->
            val t = runCatching { c.assets.open("kynang/$n").bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrNull() ?: return@mapNotNull null
            (KyNang.parse(t) as? KyNang.Companion.Ket.Ok)?.kyNang?.let { Muc(it, true, it.id !in off) }
        }
        val ids = loi.map { it.kyNang.id }.toSet()
        val nguoiDung = dir(c).listFiles { f -> f.name.endsWith(".json") }.orEmpty().sortedBy { it.name }.mapNotNull { f ->
            (KyNang.parse(runCatching { f.readText() }.getOrDefault("")) as? KyNang.Companion.Ket.Ok)?.kyNang
                ?.takeIf { it.id !in ids }?.let { Muc(it, false, it.id !in off) }
        }
        return loi + nguoiDung
    }

    /** Bộ kỹ năng đang bật. */
    fun bo(c: Context) = BoKyNang(danhSach(c).filter { it.bat }.map { it.kyNang })

    fun datBat(c: Context, id: String, bat: Boolean) {
        val s = tat(c).toMutableSet()
        if (bat) s.remove(id) else s.add(id)
        prefs(c).edit().putStringSet("tat", s).apply()
    }

    /** Nạp từ nội dung tệp; trả lỗi hoặc null nếu thành công. Không ghi đè gói lõi. */
    fun nap(c: Context, text: String): String? {
        val k = when (val r = KyNang.parse(text)) { is KyNang.Companion.Ket.Ok -> r.kyNang; is KyNang.Companion.Ket.Loi -> return r.lyDo }
        if (danhSach(c).any { it.loi && it.kyNang.id == k.id }) return "Trùng id với gói lõi của app: ${k.id}"
        File(dir(c), "${k.id}.json").writeText(text)
        datBat(c, k.id, true)
        return null
    }

    fun go(c: Context, id: String): Boolean = danhSach(c).firstOrNull { it.kyNang.id == id && !it.loi }?.let { File(dir(c), "$id.json").delete() } ?: false
}
