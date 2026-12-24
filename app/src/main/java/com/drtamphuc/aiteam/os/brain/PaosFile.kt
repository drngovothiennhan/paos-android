package com.drtamphuc.aiteam.os.brain

import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Gói Bộ não `.paos` (docs/paos/CHUAN-NAO-PAOS.md, chuẩn "paos/1"): ZIP gồm manifest.json,
 * tùy chọn hat.jsonl (tri thức), kynang/ (các tệp .json kỹ năng paos-kynang/1), vec.bin.
 * Phần đọc/kiểm là Kotlin thuần để kiểm thử; phần lưu ở [PaosKho].
 */
object PaosFile {
    const val CHUAN = "paos/1"
    const val MAX_BYTE = 16 * 1024 * 1024
    const val MAX_KY_NANG = 64

    data class Manifest(val ten: String, val tacGia: String, val phienBan: String, val id: String)
    data class Goi(val manifest: Manifest, val hat: List<HatNao.Hat>, val kyNang: List<String>, val dongHong: Int, val vec: ByteArray?, val dim:Int, val half:Boolean)
    sealed interface Ket { data class Ok(val goi: Goi) : Ket; data class Loi(val lyDo: String) : Ket }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Đọc và kiểm toàn bộ gói. Sai chuẩn, sai mã băm, tên tệp lạ hoặc đường dẫn có ".." thì từ chối cả gói. */
    fun doc(bytes: ByteArray): Ket {
        if (bytes.size > MAX_BYTE) return Ket.Loi("Gói quá lớn (tối đa 16 MB)")
        if (bytes.size < 4 || bytes[0] != 'P'.code.toByte() || bytes[1] != 'K'.code.toByte()) return Ket.Loi("Không phải tệp .paos (ZIP) hợp lệ")
        val tep = linkedMapOf<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (e.isDirectory) continue
                    val n = e.name
                    if (n.contains("..") || n.startsWith("/") || n.contains("\\")) return Ket.Loi("Tên tệp trong gói không an toàn: $n")
                    val ok = n == "manifest.json" || n == "hat.jsonl" || n == "vec.bin" || (n.startsWith("kynang/") && n.count { it == '/' } == 1 && n.endsWith(".json"))
                    if (!ok) continue // bỏ tên lạ, không báo lỗi
                    val d = z.readBytes()
                    if (d.size > MAX_BYTE) return Ket.Loi("Tệp $n quá lớn")
                    tep[n] = d
                }
            }
        } catch (e: Exception) { return Ket.Loi("Không phải tệp .paos (ZIP) hợp lệ") }
        val mb = tep["manifest.json"] ?: return Ket.Loi("Thiếu manifest.json")
        val m = runCatching { JSONObject(mb.toString(Charsets.UTF_8)) }.getOrElse { return Ket.Loi("manifest.json không hợp lệ") }
        if (m.optString("chuan") != CHUAN) return Ket.Loi("Sai chuẩn (cần \"$CHUAN\")")
        val ten = m.optString("ten").trim()
        if (ten.isEmpty()) return Ket.Loi("Gói thiếu tên")
        val id = m.optString("id").ifBlank { ten.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') }
        if (!Regex("[a-z0-9-]{1,48}").matches(id)) return Ket.Loi("id gói chỉ gồm a-z, 0-9, gạch nối (tối đa 48)")
        val mh = m.optJSONObject("sha256")
        if (mh != null) for (k in mh.keys()) {
            val d = tep[k] ?: return Ket.Loi("manifest khai tệp không có trong gói: $k")
            if (!sha(d).equals(mh.optString(k), ignoreCase = true)) return Ket.Loi("Sai mã băm của $k — gói bị hỏng hoặc bị sửa")
        }
        var hong = 0
        val hat = mutableListOf<HatNao.Hat>()
        tep["hat.jsonl"]?.toString(Charsets.UTF_8)?.lineSequence()?.filter { it.isNotBlank() }?.forEachIndexed { i, line ->
            val o = runCatching { JSONObject(line) }.getOrNull()
            val t = o?.optString("text")?.let(HatNao::chuanHoa).orEmpty()
            if (o == null || t.length < HatNao.MIN_KY_TU || t.length > HatNao.MAX_KY_TU) { hong++; return@forEachIndexed }
            val nguon = o.optString("nguon").ifBlank { id }
            hat += HatNao.Hat(HatNao.id(nguon, t), nguon, o.optString("nhom"), t, i)
        }
        val kn = tep.filterKeys { it.startsWith("kynang/") }.values.map { it.toString(Charsets.UTF_8) }
        if (kn.size > MAX_KY_NANG) return Ket.Loi("Quá $MAX_KY_NANG kỹ năng trong một gói")
        kn.forEach { t -> (KyNang.parse(t) as? KyNang.Companion.Ket.Loi)?.let { return Ket.Loi("Kỹ năng trong gói không hợp lệ: ${it.lyDo}") } }
        if (hat.isEmpty() && kn.isEmpty()) return Ket.Loi("Gói không có tri thức hay kỹ năng nào")
        val meta = m.optJSONObject("vector")
        val dim = meta?.optInt("chieu",1024) ?: 1024
        val type = meta?.optString("kieu","float16") ?: "float16"
        val half = type == "float16"
        val vec = tep["vec.bin"]?.takeIf {
            dim in 1..4096 && type in setOf("float16","int8") && it.size.toLong() == (hat.size+hong)*dim.toLong()*(if(half) 2 else 1)
        }
        return Ket.Ok(Goi(Manifest(ten, m.optString("tacGia"), m.optString("phienBan"), id), HatNao.apHanMuc(hat.distinctBy { it.id }, Int.MAX_VALUE).first, kn, hong, vec, dim, half))
    }
}

/** Nơi lưu hạt của các gói đã nạp (filesDir/paos/<id>.jsonl) + danh sách gói. */
object PaosKho {
    data class Muc(val id: String, val ten: String, val soHat: Int, val soKyNang: Int, val phienBan: String)

    private fun dir(c: Context) = File(c.filesDir, "paos").apply { mkdirs() }
    private fun prefs(c: Context) = c.getSharedPreferences("paos_goi", Context.MODE_PRIVATE)

    fun danhSach(c: Context): List<Muc> = runCatching {
        val j = org.json.JSONArray(prefs(c).getString("ds", "[]"))
        (0 until j.length()).map { j.getJSONObject(it) }.map { Muc(it.optString("id"), it.optString("ten"), it.optInt("hat"), it.optInt("kn"), it.optString("pb")) }
    }.getOrDefault(emptyList())

    private fun ghiDs(c: Context, l: List<Muc>) {
        val a = org.json.JSONArray(); l.forEach { a.put(JSONObject().put("id", it.id).put("ten", it.ten).put("hat", it.soHat).put("kn", it.soKyNang).put("pb", it.phienBan)) }
        prefs(c).edit().putString("ds", a.toString()).apply()
    }

    /** Nạp gói; trả thông báo kết quả (không phân biệt lỗi/thành công, đủ để hiện cho người dùng). Hạt vượt hạn mức máy bị bỏ và báo số lượng. */
    fun nap(c: Context, bytes: ByteArray, hanMuc: Int): String {
        val g = when (val r = PaosFile.doc(bytes)) { is PaosFile.Ket.Ok -> r.goi; is PaosFile.Ket.Loi -> return "Không nạp được: ${r.lyDo}" }
        val daCo = danhSach(c).filter { it.id != g.manifest.id }.sumOf { it.soHat }
        val (giu, bo) = HatNao.apHanMuc(g.hat, (hanMuc - daCo).coerceAtLeast(0))
        val kyNangLoi = mutableListOf<String>()
        var kyNangOk = 0
        g.kyNang.forEach { t -> KyNangKho.nap(c, t)?.let { kyNangLoi += it } ?: run { kyNangOk++ } }
        val f = File(dir(c), "${g.manifest.id}.jsonl")
        val v = File(dir(c),"${g.manifest.id}.vec")
        v.delete()
        f.writeText(giu.joinToString("\n") { JSONObject().put("row",it.thuTu).put("dim",g.dim).put("half",g.half).put("nguon", it.nguon).put("nhom", it.nhom).put("text", it.text).toString() })
        g.vec?.let { v.writeBytes(it) }
        ghiDs(c, danhSach(c).filter { it.id != g.manifest.id } + Muc(g.manifest.id, g.manifest.ten, giu.size, kyNangOk, g.manifest.phienBan))
        com.drtamphuc.aiteam.os.ai.SkillPack.invalidate()
        return buildString {
            append("Đã nạp “${g.manifest.ten}”: ${giu.size} hạt tri thức, $kyNangOk kỹ năng.")
            if (bo > 0) append(" Bỏ $bo hạt vì vượt hạn mức của máy.")
            if (g.dongHong > 0) append(" Bỏ ${g.dongHong} dòng hỏng.")
            if (kyNangLoi.isNotEmpty()) append(" Kỹ năng không nạp được: ${kyNangLoi.first()}.")
        }
    }

    /** Gỡ gói: xóa hạt của gói. (Kỹ năng đã nạp gỡ riêng ở thẻ kỹ năng.) */
    fun go(c: Context, id: String) {
        require(Regex("[a-z0-9-]{1,48}").matches(id))
        File(dir(c), "$id.vec").delete()
        File(dir(c), "$id.jsonl").delete()
        ghiDs(c, danhSach(c).filter { it.id != id })
        com.drtamphuc.aiteam.os.ai.SkillPack.invalidate()
    }

    /** Hạt của mọi gói đã nạp, dạng (nguồn, nội dung) để tìm kiếm. */
    fun passages(c: Context) = dir(c).listFiles { f -> f.extension == "jsonl" }.orEmpty().flatMap { f ->
        val bytes = runCatching { File(f.parentFile, f.nameWithoutExtension + ".vec").readBytes() }.getOrNull()
        f.useLines { lines -> lines.mapNotNull { line ->
            val j = runCatching { JSONObject(line) }.getOrNull() ?: return@mapNotNull null
            val dim = j.optInt("dim")
            val half = j.optBoolean("half")
            val v = bytes?.let { HatNao.Vector(it,j.optInt("row")*dim*(if(half) 2 else 1),dim,half) }
            com.drtamphuc.aiteam.os.ai.Passage(j.optString("nguon"),j.optString("text"),v)
        }.toList() }
    }

    fun hat(c: Context): List<Pair<String, String>> = runCatching {
        dir(c).listFiles { f -> f.name.endsWith(".jsonl") }.orEmpty().flatMap { f ->
            f.readLines().mapNotNull { l -> runCatching { JSONObject(l) }.getOrNull()?.let { it.optString("nguon", f.nameWithoutExtension) to it.optString("text") } }
        }
    }.getOrDefault(emptyList())
}
