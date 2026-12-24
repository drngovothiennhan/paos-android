package com.drtamphuc.aiteam;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Màn giải thích Health Connect yêu cầu: app dùng dữ liệu sức khoẻ để làm gì. */
public class HealthRationaleActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        t.setPadding(p, p, p, p);
        t.setTextSize(15f);
        t.setText("PAOS chỉ ĐỌC các chỉ số bạn cho phép (bước chân, giấc ngủ, nhịp tim, huyết áp, SpO2, cân nặng) "
                + "để điền tự động vào trang sức khoẻ và giúp trợ lý AI tư vấn sát hơn.\n\n"
                + "• Dữ liệu chỉ gửi về máy chủ riêng của bạn.\n"
                + "• AI chỉ nhận một dòng tóm tắt, không nhận dữ liệu thô.\n"
                + "• Bạn có thể tắt từng nguồn hoặc xoá toàn bộ dữ liệu trong app: Đội AI → Trí nhớ & Lịch → Cảm biến & Dữ liệu sức khoẻ.");
        setContentView(t);
    }
}
