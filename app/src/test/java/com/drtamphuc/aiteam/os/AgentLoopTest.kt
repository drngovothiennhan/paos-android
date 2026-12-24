package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.AgentLoop
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentLoopTest {
    @Test fun chiTongHopKetQuaCongCuDoc() {
        assertTrue(AgentLoop.canTongHop("tim_tri_thuc"))
        assertTrue(AgentLoop.canTongHop("doc_thong_bao"))
        assertFalse(AgentLoop.canTongHop("them_viec"))
        assertFalse(AgentLoop.canTongHop("mo_ung_dung"))
    }

    @Test fun loiNhacYeuCauTraLoiTuNhienCoNguon() {
        val p = AgentLoop.loiNhacTongHop("lịch hôm nay", "9 giờ họp khoa [Google Calendar]")
        assertTrue(p.contains("trả lời tự nhiên, ngắn gọn"))
        assertTrue(p.contains("lịch hôm nay"))
        assertTrue(p.contains("[Google Calendar]"))
    }
}
