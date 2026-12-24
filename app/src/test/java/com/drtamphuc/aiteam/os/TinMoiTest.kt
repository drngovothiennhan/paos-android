package com.drtamphuc.aiteam.os

import org.junit.Assert.assertNotNull
import com.drtamphuc.aiteam.os.ai.TaoTep
import com.drtamphuc.aiteam.os.ai.SuaGo
import com.drtamphuc.aiteam.os.ai.Providers
import com.drtamphuc.aiteam.os.ai.TinMoi
import org.junit.Assert.*
import org.junit.Test

class TinMoiTest {
    @Test fun nhanCauThoiTiet() {
        listOf("thời tiết hôm nay thế nào", "thoi tiet Sai Gon hom nay the nao", "mai có mưa không", "dự báo ngày mai ở Đà Lạt").forEach { assertTrue(it, TinMoi.hoiThoiTiet(it)) }
        listOf("viết bài về thời tiết", "thời tiết ảnh hưởng bệnh khớp ra sao", "giá vàng hôm nay", "soạn tin báo trời mưa").forEach { assertFalse(it, TinMoi.hoiThoiTiet(it)) }
        assertEquals("Đà Lạt", TinMoi.noi("dự báo ở Đà Lạt")!!.first); assertNull(TinMoi.noi("thời tiết hôm nay"))
    }
    @Test fun dungCauThoiTiet() {
        val j = """{"current":{"temperature_2m":27.6,"weather_code":2},"daily":{"weather_code":[63,0],"temperature_2m_max":[31.6,33.0],"temperature_2m_min":[23.7,24.1],"precipitation_probability_max":[70,5]}}"""
        val a = TinMoi.doiThoiTiet(j, "Hà Nội", false, true)!!
        assertTrue(a, a.contains("mưa vừa, 24–32°C, khả năng mưa 70%") && a.contains("Lúc này 28°C") && a.contains("áo mưa") && !a.contains("Ở nơi khác"))
        assertTrue(TinMoi.doiThoiTiet(j, "Hà Nội", true, false)!!.let { it.startsWith("Ngày mai") && it.contains("trời quang, 24–33°C") && it.contains("Ở nơi khác") })
        assertNull(TinMoi.doiThoiTiet("{}", "Hà Nội", false, true))
    }
    @Test fun docTin() {
        val ds = TinMoi.docRss("<rss><item><title><![CDATA[Giá vàng & USD]]></title><link>https://a.vn/1</link><pubDate>Wed</pubDate></item><item><title>B &quot;x&quot;</title><link>javascript:1</link></item></rss>")
        assertEquals(listOf("Giá vàng & USD", "B \"x\""), ds.map { it.tieuDe }); assertEquals("", ds[1].url)
        assertTrue(TinMoi.vanBan(ds).contains("[Giá vàng & USD](https://a.vn/1)"))
    }
    @Test fun lyDoNoiRo() {
        val G = Providers.Nha.GEMINI
        assertTrue(Providers.lyDo(G, 429, "Quota").contains("hết lượt")); assertTrue(Providers.lyDo(G, 401, null).contains("một phút"))
        assertTrue(Providers.lyDo(G, 400, "API key not valid").contains("từ chối"))
        assertFalse(Providers.lyDo(G, 403, "Key AQ.abcDEF_123-x bad").contains("abcDEF"))
    }

    @Test fun giaVangVaTyGiaCoSo() {
        listOf("giá vàng hôm nay", "gia vang hom nay", "tỷ giá đô la", "tỷ giá hôm nay", "giá USD hôm nay").forEach { assertTrue(it, TinMoi.hoiGia(it)) }
        listOf("dự đoán giá vàng tuần tới", "có nên mua vàng SJC không", "viết bài về tỷ giá", "tỷ giá là gì", "nhắc tôi xem giá vàng lúc 8 giờ").forEach { assertFalse(it, TinMoi.hoiGia(it)) }
        val v = TinMoi.docVang("""{"time":"05:00","date":"2026-12-24","prices":{"XAUUSD":{"buy":3623.6,"sell":3624.3},"SJL1L10":{"buy":130500000,"sell":134500000,"change_sell":-500000}}}""")!!
        assertTrue(v, v.contains("05:00 ngày 24/12") && v.contains("Vàng miếng SJC: mua 130,5, bán 134,5 (giảm 0,5)") && v.contains("3.624 USD"))
        assertNull(TinMoi.docVang("{}"))
        val x = """<Exrate CurrencyCode="USD" CurrencyName="US DOLLAR" Buy="25,840.00" Transfer="25,870.00" Sell="26,250.00" /><Exrate CurrencyCode="JPY" CurrencyName="YEN" Buy="155.13" Transfer="156.70" Sell="165.82" />"""
        assertTrue(TinMoi.docTyGia(x, "tỷ giá đô la")!!.let { it.contains("mua 25.840, chuyển khoản 25.870, bán 26.250") && !it.contains("Yên") })
        assertTrue(TinMoi.docTyGia(x, "tỷ giá hôm nay")!!.contains("Yên Nhật: mua 155,13")); assertNull(TinMoi.docTyGia("", "tỷ giá"))
    }
    @Test fun banPhimTelexKhongLamHongLenh() {
        assertEquals("tao file Excel chi tieu", SuaGo.sua("tao file ễcl chi tieu")); assertEquals("Hỏi PAOS", SuaGo.sua("Hỏi PÁO")); assertEquals("anh Páo", SuaGo.sua("anh Páo"))
        assertEquals("Lễ cưới của Ửng", SuaGo.sua("Lễ cưới của Ửng"))
        assertNotNull(TaoTep.yeuCau(SuaGo.sua("tao file ễcl chi tieu 3 dong"), emptyList(), null))
    }
}
