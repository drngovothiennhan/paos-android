package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.AwaitingJob
import com.drtamphuc.aiteam.os.ui.DuyetNoi
import com.drtamphuc.aiteam.os.ui.Gate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DuyetNoiTest {
    private fun g(id: String, tt: String) = Gate(id, tt, "git-push", "p", "", "r", "b", 1, "", "", "", false, 0)
    private val job = AwaitingJob("9", "việc", "")

    @Test fun congChoDuyetDungTruocRoiToiViecChoChot() {
        val m = DuyetNoi.chon(listOf(g("1", "xong"), g("2", "cho-duyet")), listOf(job), emptySet())
        assertEquals("g2", m?.id)
        assertEquals("j9", DuyetNoi.chon(listOf(g("1", "xong")), listOf(job), emptySet())?.id)
    }

    @Test fun mucDaChonDeSauThiBoQuaVaHetThiKhongHien() {
        assertEquals("j9", DuyetNoi.chon(listOf(g("2", "cho-duyet")), listOf(job), setOf("g2"))?.id)
        assertNull(DuyetNoi.chon(listOf(g("2", "cho-duyet")), listOf(job), setOf("g2", "j9")))
        assertNull(DuyetNoi.chon(emptyList(), emptyList(), emptySet()))
    }
}
