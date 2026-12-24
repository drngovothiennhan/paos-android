package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.Passage
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridRagTest {
    @Test fun haiTuKhoaDaoVaNhieuNguon() {
        val p = SkillPack("1","",emptyList(),listOf(
            Passage("A","Bài học: " + "x ".repeat(100) + "cốc và hợp " + "y ".repeat(500)),
            Passage("B","Chương mới: " + "z ".repeat(100) + "hợp cốc " + "w ".repeat(500))))
        val result = p.context("xin tìm vị trí của huyệt hop coc ở đâu",1500)
        assertTrue(result.length <= 1500 && "[A]" in result && "[B]" in result)
    }
    @Test fun cosineVaXepLai() {
        val query = floatArrayOf(1f,0f)
        val v = com.drtamphuc.aiteam.os.brain.HatNao.Vector(byteArrayOf(0,60,0,0),0,2,true)
        assertTrue(v.cosine(query) == 1.0)
        val p = SkillPack("1","",emptyList(),listOf(Passage("A","châm cứu tay"),Passage("B","châm cứu chân",v)))
        assertTrue(p.context("châm cứu",1500,query).startsWith("[B]"))
        assertTrue(p.context("châm cứu",1500).startsWith("[A]"))
    }

    @Test fun daoThieuMotTuVanTimDuocDoanDai() {
        val p = SkillPack("1", "", emptyList(), listOf(
            Passage("Duoc dien", "Huyệt Hợp cốc nằm ở kẽ xương bàn tay thứ nhất và thứ hai, có tác dụng trong châm cứu."),
        ))
        val result = p.context("vị trí huyệt hợp cốc châm cứu", 1500)
        assertTrue("Không tìm thấy đoạn phù hợp: $result", result.contains("Huyệt Hợp cốc"))
    }

    @Test fun khongDauVaCoDauDonSongSong() {
        val p = SkillPack("1", "", emptyList(), listOf(
            Passage("YHCT", "Huyệt Hợp cốc nằm ở kẽ xương bàn tay thứ nhất và thứ hai."),
        ))
        val khongDau = p.context("huyet hop coc", 1500)
        val coDau = p.context("vị trí huyệt hợp cốc", 1500)
        assertTrue("Không dấu: $khongDau", khongDau.contains("Huyệt Hợp cốc"))
        assertTrue("Có dấu: $coDau", coDau.contains("Huyệt Hợp cốc"))
    }

    @Test fun doanThuHaiDuocCatVaoBudgetConLai() {
        val a = "Huyệt Hợp cốc là huyệt thường dùng trong châm cứu. " + "x ".repeat(90)
        val b = "Huyệt Hợp cốc nằm ở kẽ xương bàn tay thứ nhất và thứ hai. " + "y ".repeat(90)
        val p = SkillPack("1", "", emptyList(), listOf(Passage("A", a), Passage("B", b)))
        val result = p.context("huyệt hợp cốc", 450)
        assertTrue(result.length <= 450)
        assertTrue(result.contains("[A]") && result.contains("[B]"))
    }
}
