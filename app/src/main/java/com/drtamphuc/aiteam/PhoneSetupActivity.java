package com.drtamphuc.aiteam;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Màn hình "Điện thoại": bật/tắt nhận lệnh và mở từng quyền, mỗi dòng có trạng thái rõ ràng. */
public class PhoneSetupActivity extends Activity {
    private LinearLayout box;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { render(); ui.postDelayed(this, 3000); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.parseColor("#0F1716"));
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(18);
        box.setPadding(p, p, p, p);
        sv.addView(box);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(tick);
    }

    private void render() {
        box.removeAllViews();
        title("PAOS · Điện thoại");
        note("Cho đội AI làm việc trên điện thoại này khi bạn ra lệnh (từ app, máy tính hay Telegram). Nút Gửi, Thanh toán, Xoá… luôn hỏi sếp trước khi bấm.");

        boolean paired = !WidgetApiClient.getToken(this).isEmpty();
        boolean on = PhoneAgentService.isRunning();
        row("1. Ghép đôi với máy chủ", paired, paired ? "Đã ghép đôi" : "Mở PAOS → Đội AI → Kích hoạt Widget", paired ? null : v -> openApp());
        row("2. Nhận lệnh", on, on ? PhoneAgentService.lastStatus : "Đang tắt", v -> {
            if (PhoneAgentService.isRunning()) PhoneAgentService.stop(this);
            else {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 11);
                }
                PhoneAgentService.start(this);
            }
            ui.postDelayed(this::render, 600);
        });
        boolean congKhai = com.drtamphuc.aiteam.os.Edition.congKhai(this);
        boolean a11y = AIAccessibilityService.isOn();
        if (!congKhai) row("3. Trợ năng: đọc màn hình, bấm, gõ", a11y, a11y ? "Đã bật" : "Chạm → chọn PAOS → Bật", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        boolean notif = NotifListener.isOn();
        if (!congKhai) row("4. Đọc thông báo (chỉ đọc)", notif, notif ? "Đã bật" : "Chạm → bật PAOS", v -> {
            Intent i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
            if (Build.VERSION.SDK_INT >= 30) {
                Intent d = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS);
                d.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, NotifListener.class).flattenToString());
                try { startActivity(d); return; } catch (Exception ignored) { }
            }
            startActivity(i);
        });
        boolean photos = hasPhotos();
        row("5. Xem ảnh trong máy", photos, photos ? "Đã cho phép" : "Chạm để cho phép", v -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES}, 12);
            else if (Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 12);
        });
        boolean overlay = PhoneAgentService.canOpenApps(this);
        row("6. Mở app khi đang chạy nền", overlay, overlay ? "Đã cho phép" : "Chạm → bật \"Hiển thị trên ứng dụng khác\"", v -> {
            if (Build.VERSION.SDK_INT >= 23) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        });
        row("7. Không bị tắt khi tiết kiệm pin", ignoresBattery(), ignoresBattery() ? "Đã tắt tối ưu pin" : "Chạm → chọn Không giới hạn", v -> {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            }
        });
        note("Xiaomi/Redmi: vào thêm Cài đặt → Ứng dụng → PAOS → Tự khởi chạy: Bật, và Tiết kiệm pin: Không hạn chế, để điện thoại không tự tắt việc nhận lệnh.");
        note("Muốn dừng ngay: kéo thanh thông báo → \"Tắt nhận lệnh\", hoặc tắt Trợ năng của PAOS.");
    }

    private boolean hasPhotos() {
        if (Build.VERSION.SDK_INT >= 33) return checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= 23) return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        return true;
    }

    private boolean ignoresBattery() {
        if (Build.VERSION.SDK_INT < 23) return true;
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void openApp() {
        Intent i = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
        i.setAction(Intent.ACTION_VIEW);
        i.setData(Uri.parse("aiteam://os/team"));
        startActivity(i);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 12 && (res.length == 0 || res[0] != PackageManager.PERMISSION_GRANTED)) {
            Toast.makeText(this, "Chưa cho phép. Có thể bật trong Cài đặt → Ứng dụng → PAOS → Quyền.", Toast.LENGTH_LONG).show();
        }
        render();
    }

    // ---------- giao diện đơn giản ----------
    private void title(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(Color.parseColor("#2DD4BF"));
        v.setTextSize(21);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(v);
    }

    private void note(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(Color.parseColor("#8AA39D"));
        v.setTextSize(13);
        v.setPadding(0, dp(8), 0, dp(8));
        box.addView(v);
    }

    private void row(String name, boolean good, String status, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(12);
        r.setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#17231F"));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor(good ? "#1F7A6C" : "#5A3B22"));
        r.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        r.setLayoutParams(lp);

        TextView dot = new TextView(this);
        dot.setText(good ? "✓" : "!");
        dot.setTextColor(Color.parseColor(good ? "#2DD4BF" : "#F59E0B"));
        dot.setTextSize(18);
        dot.setTypeface(Typeface.DEFAULT_BOLD);
        dot.setPadding(0, 0, dp(12), 0);
        r.addView(dot);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView n = new TextView(this);
        n.setText(name);
        n.setTextColor(Color.parseColor("#EDF5F3"));
        n.setTextSize(15);
        TextView s = new TextView(this);
        s.setText(status);
        s.setTextColor(Color.parseColor(good ? "#8AA39D" : "#F5B65B"));
        s.setTextSize(12.5f);
        col.addView(n);
        col.addView(s);
        r.addView(col);

        if (click != null) {
            Button bt = new Button(this);
            bt.setText(name.startsWith("2.") ? (good ? "Tắt" : "Bật") : (good ? "Mở" : "Bật"));
            bt.setAllCaps(false);
            bt.setOnClickListener(click);
            r.addView(bt);
        }
        box.addView(r);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
