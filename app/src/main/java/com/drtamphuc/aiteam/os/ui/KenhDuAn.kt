package com.drtamphuc.aiteam.os.ui

import org.json.JSONObject
import java.text.Normalizer
import java.util.UUID

/** Chỉ lưu quan hệ giữa các mã trên máy. Không sao chép lời thoại hay đưa tên kênh vào yêu cầu AI. */
internal data class KenhDuAn(
    val ten: Map<String, String> = emptyMap(),
    val gan: Map<String, String> = emptyMap(),
) {
    fun tenHopLe(nhap: String, dangSua: String? = null): String? {
        val s = Normalizer.normalize(nhap.replace(Regex("\\s+"), " ").trim(), Normalizer.Form.NFC)
        if (s.length !in 1..48 || s.any { it.isISOControl() }) return null
        if (s.equals("Mọi thứ", true) || s.equals("Chưa xếp", true)) return null
        return s.takeUnless { ten.any { (id, cu) -> id != dangSua && s.equals(cu, true) } }
    }

    fun datTen(nhap: String, dangSua: String? = null): Pair<KenhDuAn, String>? {
        if (dangSua != null && dangSua !in ten) return null
        val hopLe = tenHopLe(nhap, dangSua) ?: return null
        val id = dangSua ?: UUID.randomUUID().toString()
        return copy(ten = ten + (id to hopLe)) to id
    }

    /** null = mọi thứ, chuỗi rỗng = chưa xếp. */
    fun loc(ds: List<LichSuTroLy.Cuoc>, kenh: String?, tuKhoa: String) =
        LichSuTroLy.tim(if (kenh == null) ds else ds.filter { gan[it.maGoc].orEmpty() == kenh }, tuKhoa)

    fun xep(ma: String, kenh: String): KenhDuAn = when {
        kenh.isEmpty() -> copy(gan = gan - ma)
        kenh in ten -> copy(gan = gan + (ma to kenh))
        else -> this
    }

    fun giu(ds: List<LichSuTroLy.Cuoc>): KenhDuAn {
        val con = ds.mapTo(hashSetOf()) { it.maGoc }
        return copy(gan = gan.filterKeys { it in con })
    }

    fun json(): String = JSONObject().put("ten", JSONObject(ten)).put("gan", JSONObject(gan)).toString()

    companion object {
        fun doc(s: String?): KenhDuAn = runCatching {
            val o = JSONObject(s ?: "{}")
            fun bang(k: String): Map<String, String> {
                val b = o.optJSONObject(k) ?: return emptyMap()
                return b.keys().asSequence().associateWith { b.getString(it) }
            }
            val ten = bang("ten")
            KenhDuAn(ten, bang("gan").filterValues { it in ten })
        }.getOrDefault(KenhDuAn())
    }
}
