package com.drtamphuc.aiteam;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Nhận chữ hoặc file được chia sẻ từ app khác. Chữ → màn "Nội dung vừa nhận" trong PAOS; file → gửi thẳng về máy tính (thư mục uploads/dien-thoai). */
public class ShareLauncherActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent in = getIntent();
        List<Uri> files = new ArrayList<>();
        if (in != null && Intent.ACTION_SEND.equals(in.getAction())) {
            Uri u = in.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) files.add(u);
        } else if (in != null && Intent.ACTION_SEND_MULTIPLE.equals(in.getAction())) {
            ArrayList<Uri> list = in.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (list != null) files.addAll(list);
        }
        // "Lưu vào PAOS": chép ảnh ngay khi còn quyền đọc của lượt chia sẻ, đọc chữ ở luồng nền.
        if (!files.isEmpty() && in.getComponent() != null && in.getComponent().getClassName().endsWith("LuuVaoPaos")) {
            final Context app = getApplicationContext();
            // Chép ở luồng nền nhưng giữ màn này mở tới khi chép xong: đóng sớm là mất quyền đọc ảnh.
            new Thread(() -> {
                final List<String> ids = new ArrayList<>();
                for (Uri u : files) {
                    String id = com.drtamphuc.aiteam.os.ngay.KhongGian.INSTANCE.chepAnh(app, u, nameOf(app, u));
                    if (id != null) ids.add(id);
                }
                // Ở nguyên app đang xem: nhớ xong thì báo một dòng, có việc sẽ hiện thẻ nhỏ. Máy chặn thông báo thì mở PAOS để người dùng thấy kết quả.
                final boolean coBao = androidx.core.app.NotificationManagerCompat.from(app).areNotificationsEnabled();
                runOnUiThread(() -> {
                    String em = com.drtamphuc.aiteam.os.Edition.INSTANCE.chuan(app) ? "PAOS" : "Em";
                    Toast.makeText(app, ids.isEmpty() ? "Chưa lưu được ảnh. Hãy thử chia sẻ lại." : ids.size() < files.size() ? "Chỉ lưu được " + ids.size() + "/" + files.size() + " ảnh." : em + " nhớ rồi", Toast.LENGTH_SHORT).show();
                    if (!coBao) {
                        Intent mo = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
                        mo.setData(Uri.parse("paos://app/khong-gian"));
                        mo.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(mo);
                    }
                    finish();
                });
                for (String id : ids) { com.drtamphuc.aiteam.os.ngay.NhoNhanh.INSTANCE.docVaBao(app, id); com.drtamphuc.aiteam.os.ngay.HieuAnh.INSTANCE.tuDong(app, id); }
            }, "paos-khong-gian").start();
            return;
        }
        if (!files.isEmpty()) {
            final Context app = getApplicationContext();
            Toast.makeText(app, "Đang gửi " + files.size() + " file về máy tính…", Toast.LENGTH_SHORT).show();
            new Thread(() -> upload(app, files), "aiteam-share").start();
            finish();
            return;
        }
        CharSequence text = in == null ? null : in.getCharSequenceExtra(Intent.EXTRA_TEXT);
        String chu = text == null ? "" : text.toString();
        // Intent chỉ chở được khoảng vài trăm KB.
        if (chu.length() > 100_000) chu = chu.substring(0, 100_000);
        if (!chu.trim().isEmpty() && in.getComponent() != null && in.getComponent().getClassName().endsWith("LuuVaoPaos")) {
            final Context app = getApplicationContext(); final String noiDung = chu;
            final CharSequence de = in.getCharSequenceExtra(Intent.EXTRA_SUBJECT);
            new Thread(() -> {
                String day = de == null || de.toString().trim().isEmpty() || noiDung.contains(de) ? noiDung : de + "\n" + noiDung;
                String id = com.drtamphuc.aiteam.os.ngay.KhongGian.INSTANCE.themChu(app, day, "");
                String em = com.drtamphuc.aiteam.os.Edition.INSTANCE.chuan(app) ? "PAOS" : "Em";
                new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app, id == null ? "Chưa lưu được, hãy thử chia sẻ lại." : em + " nhớ rồi", Toast.LENGTH_SHORT).show());
                if (id != null) { com.drtamphuc.aiteam.os.ngay.NhoNhanh.INSTANCE.docVaBao(app, id); com.drtamphuc.aiteam.os.ngay.HieuAnh.INSTANCE.tuDong(app, id); }
            }, "paos-khong-gian").start();
            finish();
            return;
        }
        Intent launch = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
        launch.setData(Uri.parse("paos://app/nhan"));
        launch.putExtra("chiaSeChu", chu);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(launch);
        finish();
    }

    private static String nameOf(Context ctx, Uri u) {
        String n = null;
        try (Cursor c = ctx.getContentResolver().query(u, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (c != null && c.moveToFirst()) n = c.getString(0);
        } catch (Exception ignored) { }
        if (n == null || n.isEmpty()) n = u.getLastPathSegment();
        return n == null || n.isEmpty() ? "file" : n;
    }

    private static void upload(Context ctx, List<Uri> files) {
        int ok = 0;
        String err = "";
        String cookie = PhoneAgentService.sessionCookie(ctx);
        for (Uri u : files) {
            HttpURLConnection c = null;
            try {
                String name = nameOf(ctx, u);
                c = (HttpURLConnection) new URL(WidgetApiClient.getOrigin(ctx) + "/api/upload?to=dien-thoai&name=" + URLEncoder.encode(name, "UTF-8")).openConnection();
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setChunkedStreamingMode(64 * 1024);
                c.setConnectTimeout(15000);
                c.setReadTimeout(120000);
                c.setRequestProperty("X-AI-Team", "1");
                if (!cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
                try (InputStream is = ctx.getContentResolver().openInputStream(u); OutputStream os = c.getOutputStream()) {
                    byte[] b = new byte[64 * 1024];
                    int r;
                    while (is != null && (r = is.read(b)) > 0) os.write(b, 0, r);
                }
                int code = c.getResponseCode();
                if (code == 200) ok++;
                else err = code == 401 ? "cần đăng nhập app PAOS" : code == 413 ? "file quá lớn (tối đa 50 MB)" : "máy chủ báo lỗi " + code;
            } catch (Exception e) {
                err = "mất kết nối";
            } finally {
                if (c != null) c.disconnect();
            }
        }
        final String msg = ok == files.size() ? "Đã gửi " + ok + " file về máy tính (Kho file → dien-thoai)."
                : "Gửi được " + ok + "/" + files.size() + " file: " + err + ".";
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show());
    }
}
