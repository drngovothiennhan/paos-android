package com.drtamphuc.aiteam.os.ai

import java.text.Normalizer

/**
 * Bàn phím tiếng Việt kiểu Telex tự bỏ dấu cả tên tiếng Anh: "excel" thành "ễcl", "word" thành "ửod".
 * Trả lại đúng chữ trước khi hiểu lệnh, để người dùng không phải tắt bộ gõ. Chỉ sửa những chữ không có trong tiếng Việt.
 */
object SuaGo {
    private val CHU = mapOf("ễcl" to "Excel", "ẽcel" to "Excel", "êxcl" to "Excel", "ửod" to "Word", "ưỏd" to "Word", "ưord" to "Word", "ửd" to "Word",
        "pơẻpoint" to "PowerPoint", "pởepoint" to "PowerPoint", "pơerpoint" to "PowerPoint", "poẻpoint" to "PowerPoint", "powẻpoint" to "PowerPoint",
        "dõc" to "docx", "facebôk" to "Facebook", "gôgle" to "Google", "zôm" to "Zoom", "ưìi" to "wifi", "ưifi" to "wifi", "téams" to "Teams", "páo" to "PAOS")
    private val TU = Regex("[\\p{L}\\p{Mn}]+")
    fun sua(cau: String): String {
        val c = Normalizer.normalize(cau, Normalizer.Form.NFC)
        // "páo" chỉ sửa khi viết hoa cả chữ, vì có thể là tên riêng.
        return TU.replace(c) { m -> CHU[m.value.lowercase()]?.takeIf { it != "PAOS" || m.value == "PÁO" } ?: m.value }
    }
}
