package com.drtamphuc.aiteam.os.util

import org.junit.Assert.*
import org.junit.Test

/** Bảng Excel do Đội AI tạo chỉ có công thức, mở trong app thấy dòng tổng trống (24/12). */
class TinhOTest {
    private val t = TinhO(mapOf("C3" to 2_500_000.0, "C4" to 1_350_000.0, "C5" to 1_120_000.0, "D3" to 2.0, "E1" to 0.0),
        mapOf("C6" to "SUM(C3:C5)", "C7" to "C6*8%", "C8" to "=\$C\$6+C7", "F1" to "F2", "F2" to "F1+1", "G1" to "VLOOKUP(A1,B1:C3,2)", "G2" to "ROUND(AVERAGE(C3:C5),-3)",
            "G3" to "C3/E1", "G4" to "Trang2!A1", "G5" to "-(D3+1)^2", "G6" to "A3+1", "G7" to "SUM(C3,C4;10)", "G8" to "COUNTA(A3:C4)", "G9" to "MAX(Z1:Z3)"), setOf("A3"))
    @Test fun tinhDung() {
        assertEquals(4_970_000.0, t.o("C6")!!, .001); assertEquals(397_600.0, t.o("C7")!!, .001); assertEquals(5_367_600.0, t.o("C8")!!, .001)
        assertEquals(1_657_000.0, t.o("G2")!!, .001); assertEquals(3_850_010.0, t.o("G7")!!, .001); assertEquals(3.0, t.o("G8")!!, .0); assertEquals(0.0, t.o("G9")!!, .0); assertEquals(9.0, t.o("G5")!!, .0)
    }
    @Test fun khongTinhDuocThiThoiKhongDoan() = listOf("F1", "G1", "G3", "G4", "G6").forEach { assertNull(it, t.o(it)) }
}
