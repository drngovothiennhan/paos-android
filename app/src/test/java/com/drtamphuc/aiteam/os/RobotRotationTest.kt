package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.RobotFace
import com.drtamphuc.aiteam.os.ui.RobotMode
import com.drtamphuc.aiteam.os.ui.RobotSelection
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RobotRotationTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val week = (0L..6).map(monday::plusDays)

    @Test fun lichTheoThuDungDuBayRobotVaLapLaiTuanSau() {
        val selection = RobotSelection(RobotMode.WEEKDAY)
        val faces = week.map(selection::resolve)
        assertEquals(7, faces.distinct().size)
        assertEquals(RobotFace.TRON, faces.first())
        assertEquals(RobotFace.VUONG, faces[1])
        assertEquals(faces, week.map { selection.resolve(it.plusWeeks(1)) })
    }

    @Test fun ngauNhienMotLichMoiMoiTuanVaOnDinhTrongNgay() {
        val selection = RobotSelection(RobotMode.RANDOM, seed = 336L)
        val weekOne = week.map(selection::resolve)
        assertEquals(7, weekOne.distinct().size)
        assertEquals(weekOne, week.map(selection.copy()::resolve))
        assertNotEquals(weekOne, week.map { selection.resolve(it.plusWeeks(1)) })
    }

    @Test fun moiCaiThiHatDaiDienPaos() {
        assertEquals(listOf(RobotFace.HAT), week.map(RobotSelection()::resolve).distinct())
        assertEquals(RobotFace.HAT, RobotFace.of("hat"))
    }

    @Test fun robotCoDinhVaMatCuDuocKhoiPhuc() {
        val selection = RobotSelection(RobotMode.FIXED, RobotFace.VUONG)
        assertEquals(listOf(RobotFace.VUONG), week.map(selection::resolve).distinct())
        assertEquals(RobotFace.TRON, RobotFace.of("tron"))
        assertEquals(RobotFace.VUONG, RobotFace.of("vuong"))
        for (id in listOf(null, "kinh", "doraemon", "meo", "tho", "cun", "tai_nghe", "unknown")) {
            assertEquals(RobotFace.TRON, RobotFace.of(id))
        }
        assertEquals(RobotMode.FIXED, RobotMode.of("unknown"))
    }
}
