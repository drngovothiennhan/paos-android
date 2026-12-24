package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.InboxFilter
import com.drtamphuc.aiteam.os.ui.InboxItem
import com.drtamphuc.aiteam.os.ui.filterInbox
import org.junit.Assert.assertEquals
import org.junit.Test

class InboxFilterTest {
    private val items = listOf(
        InboxItem("p:1", "PAOS", "Việc xong", "Đã lưu tài liệu", 30, seen = false),
        InboxItem("s:2", "Facebook", "Tin mới", "Nội dung", 20, seen = false),
        InboxItem("p:3", "PAOS", "Đã xem", "Thông báo cũ", 10, seen = true),
    )

    @Test fun phanLoaiHopThuKhongLamMatMucDangMo() {
        assertEquals(listOf("p:1", "s:2", "p:3"), filterInbox(items, InboxFilter.ALL).map { it.key })
        assertEquals(listOf("p:1", "s:2"), filterInbox(items, InboxFilter.NEW).map { it.key })
        assertEquals(listOf("p:1", "s:2", "p:3"), filterInbox(items, InboxFilter.NEW, "p:3").map { it.key })
        assertEquals(listOf("p:1", "p:3"), filterInbox(items, InboxFilter.PAOS).map { it.key })
        assertEquals(listOf("s:2"), filterInbox(items, InboxFilter.DEVICE).map { it.key })
    }
}
