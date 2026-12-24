package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.widget.BangTinWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Widget không có việc: bảng tin RSS đổi theo phút, mất mạng thì mẹo có sẵn. */
class BangTinWidgetTest {
    private val rss = """<?xml version="1.0"?><rss><channel><title>VnExpress</title>
        <item><title><![CDATA[Ăn sáng đủ chất giúp &quot;tỉnh&quot; cả ngày]]></title>
        <description><![CDATA[<a href="x"><img src="y"></a></br>Bữa sáng cân đối giúp làm việc hiệu quả.]]></description>
        <pubDate>Mon, 21 Dec 2026 08:00:00 +0700</pubDate><link>https://vnexpress.net/an-sang.html</link></item>
        <item><title>Không có đường dẫn</title><link></link></item>
        <item><title>Tin thứ hai</title><link>https://vnexpress.net/b.html</link></item>
        </channel></rss>"""

    @Test fun docRssBoTheHtmlVaTinLoi() {
        val ds = BangTinWidget.docRss(rss, "VnExpress")
        assertEquals(2, ds.size)
        assertEquals("Ăn sáng đủ chất giúp \"tỉnh\" cả ngày", ds[0].tieuDe)
        assertEquals("Bữa sáng cân đối giúp làm việc hiệu quả.", ds[0].moTa)
        assertEquals("https://vnexpress.net/an-sang.html", ds[0].link)
        assertTrue(ds[0].ts > 0)
        assertEquals(0L, ds[1].ts)
    }

    @Test fun chonDoiTheoPhutVaRongThiNull() {
        val ds = BangTinWidget.docRss(rss, "VnExpress")
        assertNull(BangTinWidget.chon(emptyList()))
        val a = BangTinWidget.chon(ds, 0L); val b = BangTinWidget.chon(ds, 60_000L)
        assertTrue(a != b)
        assertTrue(BangTinWidget.meo(0L) != BangTinWidget.meo(60_000L))
    }

    @Test fun thoiGianTruoc() {
        val now = 10L * 24 * 3600_000
        assertEquals("5 phút trước", BangTinWidget.truoc(now - 5 * 60_000, now))
        assertEquals("3 giờ trước", BangTinWidget.truoc(now - 3 * 3600_000, now))
        assertEquals("", BangTinWidget.truoc(0, now))
    }

    @Test fun meoKhongCoLieuThuoc() {
        assertTrue(BangTinWidget.MEO.none { Regex("(?i)\\b(mg|viên|liều|gam)\\b").containsMatchIn(it) })
    }
}
