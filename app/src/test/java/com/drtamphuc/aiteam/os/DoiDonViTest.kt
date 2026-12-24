package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.brain.DoiDonVi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lỗi thật 23/12 trên OPPO: "2 inch bang bao nhieu cm" bị trả lời bằng tài liệu băng cuộn. */
class DoiDonViTest {
    @Test fun doiDung() = mapOf(
        "2 inch bang bao nhieu cm" to "2 inch = 5,08 cm.", "1 inch bằng mấy cm?" to "1 inch = 2,54 cm.", "5 km bằng bao nhiêu m" to "5 km = 5.000 m.",
        "đổi 100 độ F sang độ C" to "100 °F = 37,7778 °C.", "37,5 độ c là bao nhiêu độ f" to "37,5 °C = 99,5 °F.", "1.500 g bằng bao nhiêu kg" to "1.500 g = 1,5 kg.",
        "3 ngày có mấy giờ" to "3 ngày = 72 giờ.", "bao nhiêu cm trong 1 feet" to "1 feet = 30,48 cm.", "2 GB là bao nhiêu MB" to "2 GB = 2.048 MB.", "500mg ra g" to "500 mg = 0,5 g.",
        "36 km/h bằng bao nhiêu m/s" to "36 km/h = 10 m/s.", "nửa lít bằng bao nhiêu ml" to "0,5 lít = 500 ml.", "2 lạng là bao nhiêu gam" to "2 lạng = 200 g.", "5 mcg bằng bao nhiêu mg" to "5 mcg = 0,005 mg.",
    ).forEach { (q, a) -> assertEquals(q, a, DoiDonVi.traLoi(q)) }

    @Test fun khongNhanNham() = listOf("băng cuộn 5 cm dùng thế nào", "2 kg bằng bao nhiêu m", "mai mấy giờ học", "3 ngày nữa là thứ mấy", "1 cm bằng bao nhiêu cm", "uống 500 mg ra sao", "5 giờ họp ở đâu",
        "cam thảo 5 g bằng bao nhiêu", "tuần này có mấy ngày học", "Mua 2 kg cam").forEach { assertNull(it, DoiDonVi.traLoi(it)) }
}
