package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.VeAnh
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VeAnhTest {
    @Test fun nhanDungCauNhoVe() {
        for (q in listOf("ve anh cay cam thao", "Vẽ hình con mèo", "tạo ảnh bìa bài giảng", "em vẽ giúp anh một bức tranh")) assertTrue(q, VeAnh.la(q))
        for (q in listOf("vẽ sơ đồ tuần hoàn", "vẽ biểu đồ cân nặng", "tạo album ảnh", "về ảnh hưởng của thuốc", "chụp ảnh", "sửa ảnh này")) assertFalse(q, VeAnh.la(q))
    }
    @Test fun tomTatMotCauNhieuYThanhTungDong() {
        org.junit.Assert.assertEquals("- Họp lúc 8h sáng mai tại phòng 302\n- Mang theo báo cáo\n- Trưởng khoa chủ trì",
            com.drtamphuc.aiteam.os.brain.TroLyBrain.tomTatNgan("tóm tắt: họp lúc 8h sáng mai tại phòng 302, mang theo báo cáo, trưởng khoa chủ trì"))
    }
}
