package com.drtamphuc.aiteam.os.brain

import java.security.MessageDigest
import java.text.Normalizer

/**
 * Đơn vị của Bộ não PAOS (docs/paos/CHUAN-NAO-PAOS.md, paos-nao/1).
 * Hạt = một đoạn tri thức chuẩn hóa 40–800 ký tự. Nhánh = 1 024 hạt. Tán = 1 024 nhánh.
 * Thuần Kotlin để kiểm thử; không phụ thuộc Android.
 */
object HatNao {
    const val MIN_KY_TU = 40
    const val MAX_KY_TU = 800
    const val HAT_MOI_NHANH = 1024
    const val NHANH_MOI_TAN = 1024
    /** Chi phí quy ước (KiB) để tính hạn mức. */
    const val KIB_MOI_HAT = 1
    const val KIB_VECTOR_MOI_HAT = 2

    // Float16 little-endian hoặc Int8 có dấu. Các hàng dùng chung bộ đệm.
    class Vector(val data:ByteArray, val offset:Int, val dim:Int, val half:Boolean) {
        fun cosine(q:FloatArray):Double {
            if (dim != q.size || offset < 0 || offset.toLong()+dim*(if(half) 2L else 1L)>data.size) return 0.0
            var dot = 0.0
            var a = 0.0
            var b = 0.0
            for (i in q.indices) {
                val x = if (!half) data[offset+i].toDouble() else {
                    val j = offset+2*i
                    val h = (data[j].toInt() and 255) or (data[j+1].toInt() shl 8)
                    val exp = (h ushr 10) and 31
                    if (exp == 31) return 0.0
                    val m = (h and 1023) + if (exp == 0) 0 else 1024
                    Math.scalb(if (h < 0) -m.toDouble() else m.toDouble(),maxOf(1,exp)-25)
                }
                val y = q[i].toDouble()
                dot += x*y
                a += x*x
                b += y*y
            }
            return (dot / kotlin.math.sqrt(a*b)).takeIf { it.isFinite() } ?: 0.0
        }
    }

    data class Hat(val id: String, val nguon: String, val nhom: String, val text: String, val thuTu: Int = 0)

    enum class CapMay(val nhanh: Int, val nhan: String) {
        YEU(8, "Máy yếu"), TRUNG_BINH(48, "Máy trung bình"), MANH(256, "Máy mạnh");
        val hat get() = nhanh * HAT_MOI_NHANH
    }

    /** Cấp máy theo RAM (byte). Quy ước: dưới 3 GB yếu, dưới 6 GB trung bình, còn lại mạnh. */
    fun capMay(totalRamBytes: Long): CapMay = when {
        totalRamBytes < 3L * 1024 * 1024 * 1024 -> CapMay.YEU
        totalRamBytes < 6L * 1024 * 1024 * 1024 -> CapMay.TRUNG_BINH
        else -> CapMay.MANH
    }

    /** NFC, gộp khoảng trắng, cắt hai đầu. */
    fun chuanHoa(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC).replace(Regex("\\s+"), " ").trim()

    fun id(nguon: String, textChuan: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest((nguon + "\n" + textChuan).toByteArray(Charsets.UTF_8))
        return md.take(6).joinToString("") { "%02x".format(it) }
    }

    /** Cắt văn bản dài thành các hạt, ưu tiên ngắt ở cuối câu hoặc dấu cách. Bỏ đoạn ngắn hơn [MIN_KY_TU]. */
    fun tach(nguon: String, nhom: String, vanBan: String): List<Hat> {
        val out = mutableListOf<String>()
        val doan = vanBan.split(Regex("\\n\\s*\\n")).map(::chuanHoa).filter { it.isNotEmpty() }
        for (d in doan) {
            var rest = d
            while (rest.length > MAX_KY_TU) {
                val cut = rest.take(MAX_KY_TU)
                var at = maxOf(cut.lastIndexOf(". "), cut.lastIndexOf("; "), cut.lastIndexOf("? "), cut.lastIndexOf("! "))
                if (at < MAX_KY_TU / 2) at = cut.lastIndexOf(' ')
                if (at < MAX_KY_TU / 2) at = MAX_KY_TU - 1
                out += rest.substring(0, at + 1).trim()
                rest = rest.substring(at + 1).trim()
            }
            if (rest.isNotEmpty()) out += rest
        }
        return out.filter { it.length >= MIN_KY_TU }.mapIndexed { i, t -> Hat(id(nguon, t), nguon, nhom, t, i) }
    }

    /** "3 nhánh 120 hạt", "5 hạt", "2 tán 10 nhánh". */
    fun hienThi(soHat: Long): String {
        if (soHat < HAT_MOI_NHANH) return "$soHat hạt"
        val nhanhTong = soHat / HAT_MOI_NHANH
        val hatLe = soHat % HAT_MOI_NHANH
        val tan = nhanhTong / NHANH_MOI_TAN
        val nhanh = nhanhTong % NHANH_MOI_TAN
        return buildList {
            if (tan > 0) add("$tan tán")
            if (nhanh > 0) add("$nhanh nhánh")
            if (hatLe > 0 && tan == 0L) add("$hatLe hạt")
        }.joinToString(" ")
    }

    /** Dung lượng quy ước (KiB). */
    fun kib(soHat: Long, coVector: Boolean) = soHat * (KIB_MOI_HAT + if (coVector) KIB_VECTOR_MOI_HAT else 0)

    /**
     * Hợp nhất theo id (trùng thì giữ bản sau) rồi áp hạn mức: quá hạn mức thì bỏ hạt cuối danh sách.
     * Trả về (danh sách giữ lại, số hạt bị bỏ vì quá hạn mức).
     */
    fun apHanMuc(hat: List<Hat>, hanMuc: Int): Pair<List<Hat>, Int> {
        val byId = LinkedHashMap<String, Hat>()
        hat.forEach { byId.remove(it.id); byId[it.id] = it }
        val all = byId.values.toList()
        return if (all.size <= hanMuc) all to 0 else all.take(hanMuc) to (all.size - hanMuc)
    }
}
