package com.drtamphuc.aiteam;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;

/**
 * Khung trợ lý nổi (bóng chat khi mở ra). Chạy như một Activity trong suốt thay cho cửa sổ overlay,
 * để nút Quay lại được hệ thống chuyển đúng cho Activity: thu bóng chat lại, không chớp màn.
 * Nội dung giao diện do FloatingBubbleService dựng; Activity chỉ giữ và trả lại khi đóng.
 */
public class PanelActivity extends Activity {
    static volatile PanelActivity current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        current = this;
        // Android 14+: tắt chuyển cảnh mở/đóng bằng API mới (overridePendingTransition không còn đủ)
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0);
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
        }
        FloatingBubbleService s = FloatingBubbleService.current();
        if (s == null || !s.attachPanelTo(this)) {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        // Back: thu bóng chat lại (không thoát app đang dùng)
        FloatingBubbleService s = FloatingBubbleService.current();
        if (s != null) s.collapseFromBack();
        else finish();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Người dùng về Home hoặc mở app khác: thu khung lại để bóng hiện trở lại, không mất bóng
        if (!isFinishing()) {
            FloatingBubbleService s = FloatingBubbleService.current();
            if (s != null) s.onPanelActivityGone();
        }
    }

    @Override
    protected void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0); // không hiệu ứng chuyển cảnh
    }

    /** Đóng khung trợ lý nếu đang mở. */
    static void dong() {
        PanelActivity a = current;
        if (a != null) a.finish();
    }
}
