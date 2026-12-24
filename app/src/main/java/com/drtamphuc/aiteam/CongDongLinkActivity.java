package com.drtamphuc.aiteam;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

/** Nhận aiteam://cong-dong?token=…(&g_code=…) từ trang đăng nhập Google rồi mở lại app. */
public class CongDongLinkActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri data = getIntent() != null ? getIntent().getData() : null;
        if (data != null && com.drtamphuc.aiteam.os.LienKet.veTuGoogle(data.toString())) { diNotGoogle(data.toString()); return; }
        final String token = data != null ? data.getQueryParameter("token") : null;
        final String hCode = data != null ? data.getQueryParameter("h_code") : null;
        final String gCode = data != null ? data.getQueryParameter("g_code") : null;
        final boolean coToken = token != null && token.matches("[A-Za-z0-9_-]{20,200}");
        final boolean coGCode = gCode != null && gCode.matches("[A-Za-z0-9_-]{12,200}");
        final boolean coHCode = hCode != null && hCode.matches("[A-Za-z0-9_-]{12,200}");
        if (coToken || coGCode || coHCode) {
            new Thread(() -> {
                String msg;
                try {
                    if (coToken) {
                        com.drtamphuc.aiteam.os.congdong.CongDong.INSTANCE.nhanTuLienKet(getApplicationContext(), token);
                    }
                    if (coHCode) {
                        com.drtamphuc.aiteam.os.congdong.CongDong.INSTANCE.nhanTuHiu(getApplicationContext(), hCode);
                        msg = "Đã nối HIU TMC với tài khoản PAOS.";
                    } else if (coGCode) {
                        com.drtamphuc.aiteam.os.google.GoogleHeSinhThai.INSTANCE.doiMaTuLienKet(getApplicationContext(), gCode);
                        msg = "Đã kết nối 1 tài khoản Google cho PAOS.";
                    } else {
                        msg = "Đã đăng nhập tài khoản PAOS.";
                    }
                } catch (Exception e) { msg = "Không đăng nhập được: " + e.getMessage(); }
                final String m = msg;
                final String dest = coGCode ? "https://x/cong-cu" : "https://x/tai-khoan";
                runOnUiThread(() -> {
                    Toast.makeText(this, m, Toast.LENGTH_LONG).show();
                    startActivity(new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP).setData(Uri.parse(dest)));
                    finish();
                });
            }).start();
        } else finish();
    }

    /** Google vừa trả về: hỏi máy chủ lấy phiên rồi vào thẳng PAOS, không qua trang web nào. */
    private void diNotGoogle(final String url) {
        Toast.makeText(this, "Đang vào PAOS…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String ve = null, loi = "Google chưa vào được. Bấm \"Tiếp tục với Google\" lại nhé.";
            java.net.HttpURLConnection con = null;
            try {
                con = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                con.setInstanceFollowRedirects(false);
                con.setConnectTimeout(10000);
                con.setReadTimeout(25000);
                con.setRequestProperty("User-Agent", "PAOS Android");
                int ma = con.getResponseCode();
                if (ma == 302 || ma == 303) ve = con.getHeaderField("Location"); // đăng nhập web HIU TMC: trả về đúng trang đó
                else if (ma == 200) {
                    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                    byte[] b = new byte[8192]; int n; java.io.InputStream in = con.getInputStream();
                    while ((n = in.read(b)) > 0 && o.size() < 200000) o.write(b, 0, n);
                    ve = com.drtamphuc.aiteam.os.LienKet.lienKetVao(o.toString("UTF-8"));
                }
            } catch (Exception e) {
                loi = "Mạng chưa ổn nên chưa vào được. Bấm \"Tiếp tục với Google\" lại nhé.";
            } finally { if (con != null) con.disconnect(); }
            final String di = ve, bao = loi;
            runOnUiThread(() -> {
                try {
                    if (di != null && di.startsWith("aiteam://cong-dong?")) startActivity(new Intent(this, CongDongLinkActivity.class).setData(Uri.parse(di)));
                    else if (di != null && di.startsWith("https://")) {
                        Intent w = new Intent(Intent.ACTION_VIEW, Uri.parse(di)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        w.setSelector(new Intent(Intent.ACTION_VIEW, Uri.parse("http://")).addCategory(Intent.CATEGORY_BROWSABLE));
                        startActivity(w);
                    } else {
                        Toast.makeText(this, bao, Toast.LENGTH_LONG).show();
                        startActivity(new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP).setData(Uri.parse("https://x/tai-khoan")));
                    }
                } catch (Exception ignored) { }
                finish();
            });
        }).start();
    }
}
