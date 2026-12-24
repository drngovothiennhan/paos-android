package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.Skill
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimTriThucTest {
    private val pack = SkillPack("v", "", listOf(Skill("y", "Quy tắc y khoa", "Ghi nguồn.")), listOf(
        Passage("Duoc", "Cây thuốc họ Cúc — Cúc hoa: thanh nhiệt giải độc, tán phong, minh mục."),
        Passage("Duoc", "Cam thảo vị ngọt tính bình, quy kinh tâm phế tỳ vị, điều hoà các vị thuốc."),
        Passage("Dich-te", "Điều tra khẩu phần gồm nhớ lại 24 giờ, mô tả bữa ăn, cách nấu, nhãn mác."),
        Passage("Sinh-ly", "Hormon tiết ra gồm T4 và T3, sau vài ngày khử iod, tác dụng chậm ngày này qua ngày khác."),
    ))

    @Test fun ngoaiKhoThiRong() {
        listOf("giá vàng hôm nay bao nhiêu", "cách nấu phở bò ngon", "thời tiết Đà Lạt ngày mai thế nào", "cach nau pho bo ngon")
            .forEach { assertEquals(it, "", pack.context(it, 3000)) }
    }

    @Test fun trongKhoThiRa() {
        listOf("Cúc hoa là gì", "cho em hỏi về cúc hoa với ạ", "cuc hoa la gi", "cam thảo quy kinh nào")
            .forEach { assertTrue(it, pack.context(it, 3000).isNotEmpty()) }
        assertTrue(pack.context("Cúc hoa là gì", 3000).startsWith("[Duoc] Cây thuốc họ Cúc"))
    }
}
