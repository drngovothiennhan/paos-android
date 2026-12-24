package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.BuocTiep
import com.drtamphuc.aiteam.os.brain.ViecNhe
import com.drtamphuc.aiteam.os.ngay.KhongGian
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class KhongGianTest {
    private val nay = LocalDate.of(2026, 12, 22)

    @Test fun tieuDeBoGioVaPinOMepTrenAnhChup() {
        assertEquals("Hội thảo Đông y lâm sàng", KhongGian.tieuDe("19:28\n31\n5G\nHội thảo Đông y lâm sàng\nĐăng ký tại đây"))
        assertEquals("Ảnh chưa có chữ", KhongGian.tieuDe("19:28\n31"))
    }

    @Test fun nhatNgayHenSapToi() {
        assertEquals(LocalDate.of(2026, 12, 31), KhongGian.hanSapToi("Nộp báo cáo trước 31/12", nay))
        assertEquals(LocalDate.of(2027, 1, 5), KhongGian.hanSapToi("Hạn đăng ký 5/1", nay))
        assertNull(KhongGian.hanSapToi("Ngày 02/12 đã qua, tỉ lệ 24/7", nay))
        assertNull(KhongGian.hanSapToi("phiên bản 1/2/3", nay))
    }

    @Test fun phanLoaiVaTimKhongCanDau() {
        assertEquals("Học tập", KhongGian.loai("Bài giảng huyệt Túc tam lý", nay))
        assertEquals("Mua sắm", KhongGian.loai("Sale 50% giá còn 99.000 VND", nay))
        val ds = listOf(KhongGian.Muc("1", 0, "Bài thuốc Quy tỳ thang"), KhongGian.Muc("2", 0, "Lịch bay Đà Nẵng"))
        assertEquals(listOf("1"), KhongGian.tim(ds, "quy ty").map { it.id })
        assertEquals(2, KhongGian.tim(ds, " ").size)
    }

    @Test fun honNayCanLamGiGomCaLichHoc() {
        assertTrue(ViecNhe.hoiCaNgay("hom nay toi can lam gi"))
        val d = ViecNhe.traLoiNgay("Không có việc nào đang mở.", emptyList(), listOf("13:00 Ngoại cơ sở II"), listOf("31/12 Nộp báo cáo"))
        assertTrue(d, d.contains("Ngoại cơ sở II") && d.contains("31/12") && !d.contains("Không có việc nào đang mở"))
    }

    @Test fun diemTinKhongMoiDoVui() {
        assertTrue(BuocTiep.goiY("tom tat tin tren mang xa hoi hom nay", "x".repeat(80), emptyList()).isEmpty())
        assertTrue(BuocTiep.goiY("tom tat bai Phe", "x".repeat(80), emptyList()).isNotEmpty())
    }

    /** Màn nhận chia sẻ chép ảnh xong mới đóng: giao diện NoDisplay sẽ làm app văng. */
    @Test fun manNhanChiaSeKhongDungNoDisplay() {
        val m = java.io.File("src/main/AndroidManifest.xml").readText()
        val khoi = m.substringAfter("android:name=\".ShareLauncherActivity\"").substringBefore("</activity>")
        assertFalse(khoi.contains("NoDisplay"))
    }

    private fun thuTam() = java.nio.file.Files.createTempDirectory("kg").toFile()
    private fun muc(id: String, anh: String, chu: String = "", daDoc: Boolean = false) = KhongGian.Muc(id, 1L, chu, anh, "", daDoc)

    @Test fun ghiSoRoiMoiDonAnhThua() {
        val d = thuTam(); java.io.File(d, "a.jpg").writeText("a"); java.io.File(d, "b.jpg").writeText("b")
        KhongGian.ghiSo(d, listOf(muc("a", "a.jpg"), muc("b", "b.jpg")))
        KhongGian.ghiSo(d, listOf(muc("a", "a.jpg")))
        assertEquals(listOf("a"), KhongGian.docSo(java.io.File(d, "so.json"))!!.map { it.id })
        assertTrue(java.io.File(d, "a.jpg").exists()); assertFalse(java.io.File(d, "b.jpg").exists())
    }

    @Test fun ghiKhongDuocThiKhongXoaAnh() {
        val d = thuTam(); java.io.File(d, "a.jpg").writeText("a")
        java.io.File(d, "so.json").mkdirs(); java.io.File(d, "so.json/x").writeText("x")
        assertTrue(runCatching { KhongGian.ghiSo(d, emptyList()) }.isFailure)
        assertTrue(java.io.File(d, "a.jpg").exists())
    }

    @Test fun soHongThiCatRiengVaGiuAnh() {
        val d = thuTam(); java.io.File(d, "cu.jpg").writeText("a"); java.io.File(d, "so.json").writeText("[{hong")
        KhongGian.ghiSo(d, listOf(muc("m", "moi.jpg")))
        KhongGian.ghiSo(d, listOf(muc("m", "moi.jpg")))
        assertTrue(java.io.File(d, "cu.jpg").exists())
        java.io.File(d, "moi.jpg").writeText("a"); KhongGian.ghiSo(d, emptyList())
        assertFalse("ảnh sếp xoá phải mất hẳn", java.io.File(d, "moi.jpg").exists())
        assertTrue(d.listFiles()!!.any { it.name.startsWith("so.hong-") })
    }

    @Test fun anhDangDoThiDocTiep() {
        val ds = listOf(muc("chua", "1.jpg"), muc("trong", "2.jpg", daDoc = true), muc("co", "3.jpg", "chữ"), muc("chuoi", "", "x"))
        assertEquals(listOf("chua"), KhongGian.chuaDoc(ds).map { it.id })
    }
}
