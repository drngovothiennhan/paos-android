package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.Canh
import com.drtamphuc.aiteam.os.widget.NenKinhWidget
import com.drtamphuc.aiteam.os.widget.OsWidget
import com.drtamphuc.aiteam.os.ui.Expr
import com.drtamphuc.aiteam.os.ui.InboxStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Widget: khoá cảnh ổn định để không gửi lại ảnh khi chỉ đổi chữ. */
class HieuUngWidgetTest {
    private fun mua() = Canh(intArrayOf(0xFF102030.toInt(), 0xFF203040.toInt()), mua = 3)

    @Test fun khoaCanhTheoNoiDung() {
        // Hai đối tượng Canh khác nhau nhưng cùng nội dung phải cùng khoá (Canh so sánh theo đối tượng).
        assertEquals(NenKinhWidget.khoa(mua()), NenKinhWidget.khoa(mua()))
        assertNotEquals(NenKinhWidget.khoa(mua()), NenKinhWidget.khoa(mua().copy(mua = 1)))
    }

    @Test fun robotChopMatVaDoiMiengKhiBatHieuUng() {
        // Bật: khung mở, chớp, đổi miệng (biểu cảm phụ), liếc. Tắt: 4 khung y hệt nên robot đứng yên.
        val bat = OsWidget.khungRobot(true, Expr.NGAC_NHIEN, "mo") { e, a -> "$e/${a.blink < 0.5f}/${a.look}" }
        assertEquals(listOf("mo", "NGAC_NHIEN/true/0.0", "VUI/false/0.0", "NGAC_NHIEN/false/1.0"), bat)
        assertEquals(List(4) { "mo" }, OsWidget.khungRobot(false, Expr.VUI, "mo") { _, _ -> "khac" })
        assertEquals(Expr.NGU, OsWidget.mieng(Expr.NGU))
        assertEquals(Expr.NOI, OsWidget.mieng(Expr.VUI))
    }

    @Test fun dauTinMxhKhongPhuThuocGio() {
        // Tin đăng lại với giờ mới vẫn cùng dấu: đã xoá (×) thì không hiện lại.
        assertEquals(InboxStore.dau("com.facebook.katana", "HIU", "Bình luận mới"), InboxStore.dau("com.facebook.katana", "HIU", "Bình luận mới"))
        assertNotEquals(InboxStore.dau("com.facebook.katana", "HIU", "A"), InboxStore.dau("com.facebook.katana", "HIU", "B"))
    }
}
