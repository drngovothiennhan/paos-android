package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Lỗi văng 2.23.6 (báo lỗi 14/12): chỉ mục tra tri thức của gói thật (~5.200 đoạn) làm tràn 256 MB bộ nhớ app. */
class TriThucBoNhoTest {
    private fun dangDung(): Long {
        val r = Runtime.getRuntime()
        repeat(4) { System.gc(); Thread.sleep(50) }
        return r.totalMemory() - r.freeMemory()
    }

    @Test fun chiMucGoiCoThatKhongNgonBoNho() {
        val rd = Random(7)
        val am = listOf("cúc", "hoa", "thanh", "nhiệt", "giải", "độc", "tán", "phong", "quy", "kinh", "tâm", "phế", "tỳ", "vị", "huyết", "khí")
        val tu = List(4000) { am[it % 16] + am[(it / 16) % 16].take(2) + (it / 256) }
        val doan = List(5200) { i -> Passage("Nguon${i % 20}", List(60) { tu[rd.nextInt(tu.size)] }.joinToString(" ")) } +
            Passage("Duoc", "Cây thuốc họ Cúc — Cúc hoa: thanh nhiệt giải độc, tán phong, minh mục.")
        val pack = SkillPack("v", "", emptyList(), doan)
        val truoc = dangDung()
        // Hỏi có dấu và không dấu để dựng đủ cả hai chỉ mục.
        assertTrue(pack.context("Cúc hoa minh mục", 3000).contains("Cúc hoa:"))
        assertTrue(pack.context("cuc hoa minh muc", 3000).contains("Cúc hoa:"))
        val them = (dangDung() - truoc) / 1_000_000
        println("Chỉ mục tri thức chiếm $them MB")
        assertTrue("Chỉ mục chiếm $them MB", them < 30)
        assertTrue(pack.passages.size == 5201)
    }
}
