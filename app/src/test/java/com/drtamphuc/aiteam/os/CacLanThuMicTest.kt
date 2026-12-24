package com.drtamphuc.aiteam.os

import android.media.MediaRecorder
import com.drtamphuc.aiteam.os.record.CheDoThu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mở micro không được vì một lựa chọn thì phải tự thử cách khác, không bỏ cuộc ngay. */
class CacLanThuMicTest {
    @Test fun kieuGiongNoiThuLaiBangMicThuongRoiCauHinhNhe() {
        val l = CheDoThu.cacLanThu(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        assertEquals(4, l.size)
        assertEquals(MediaRecorder.AudioSource.VOICE_RECOGNITION, l[0].nguon)
        assertEquals(listOf(48_000, 44_100, 44_100, 16_000), l.map { it.tanSo })
        assertTrue(l.drop(2).all { it.nguon == MediaRecorder.AudioSource.MIC })
    }

    @Test fun kieuMicThuongKhongLapLai() {
        val l = CheDoThu.cacLanThu(MediaRecorder.AudioSource.MIC)
        assertEquals(3, l.size)
        assertTrue(l.all { it.nguon == MediaRecorder.AudioSource.MIC })
        assertEquals(l.size, l.toSet().size)
    }
}
