package com.drtamphuc.aiteam.os.ui

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Màn Xem máy tính không được xoay theo cảm biến (21/12: cầm nghiêng máy thì lật qua lại liên tục). */
class XemMayTinhXoayTest {
    @Test fun tatXoayNgangThiKhoaDoc() =
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, huongXemMayTinh(false))

    @Test fun batXoayNgangThiChiXoayTrongHaiChieuNgang() =
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, huongXemMayTinh(true))

    // 21/12: khoá hướng nằm ở OsActivity, theo màn hiện tại; rời Xem máy tính thì trả hệ thống tự quyết
    @Test fun manPcBatNgang() =
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, huongTheoMan(true, true))

    @Test fun manPcTatNgang() =
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, huongTheoMan(true, false))

    @Test fun roiManPcThiTraTuDo() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, huongTheoMan(false, true))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, huongTheoMan(false, false))
    }

    @Test fun luaChonSongNgoaiMan() {
        HuongPc.ngang = true
        assertEquals(true, HuongPc.ngang)
        HuongPc.ngang = false
    }
}
