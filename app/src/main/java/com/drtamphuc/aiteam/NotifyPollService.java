package com.drtamphuc.aiteam;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import com.drtamphuc.aiteam.os.ThongBaoDedup;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

// Nhận thông báo cho APK (WebView không nhận được Web Push).
// Hỏi máy chủ /api/notify/feed mỗi 45 giây bằng phiên đăng nhập đã lưu, rồi hiện thông báo Android.
// Chạy dưới dạng dịch vụ tiền cảnh (có thông báo nhỏ "đang theo dõi") nên vẫn chạy khi đã đóng app.
public class NotifyPollService extends Service {
    static final String CH_FEED = "paos_thong_bao_rung";
    static final long[] RUNG = {0, 220, 140, 220};

    /** Kênh thông báo có rung + đèn (kênh cũ "aiteam_thong_bao" tạo không rung, Android không cho sửa nên thay kênh mới). */
    static void ensureFeed(NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26 || nm == null) return;
        try { nm.deleteNotificationChannel("aiteam_thong_bao"); } catch (Exception ignored) { }
        if (nm.getNotificationChannel(CH_FEED) != null) return;
        NotificationChannel c = new NotificationChannel(CH_FEED, "Thông báo từ PAOS", NotificationManager.IMPORTANCE_HIGH);
        c.setDescription("Việc đã xong, việc chờ duyệt, nhắc lịch");
        c.enableVibration(true);
        c.setVibrationPattern(RUNG);
        c.enableLights(true);
        c.setLightColor(0xFF0B6B58);
        nm.createNotificationChannel(c);
    }
    /** Kênh lặng: bóng robot đã báo thì tin chỉ nằm trong ngăn thông báo, không nổi lên thanh trạng thái, không rung. */
    static final String CH_LANG = "aiteam_tb_lang";
    static void ensureLang(NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26 || nm == null || nm.getNotificationChannel(CH_LANG) != null) return;
        NotificationChannel c = new NotificationChannel(CH_LANG, "Tin PAOS đã báo ở bóng robot", NotificationManager.IMPORTANCE_LOW);
        c.setDescription("Bóng robot đã báo nên không nổi lên thanh trạng thái");
        c.enableVibration(false);
        nm.createNotificationChannel(c);
    }
    static final String CH_FG = "aiteam_theo_doi";
    static final int FG_ID = 4411;
    static final String PREFS = "aiteam_notify";
    private android.os.PowerManager.WakeLock wake;
    private volatile boolean running = false;
    private volatile HttpURLConnection cur;          // yêu cầu hỏi dài đang chờ: ngắt để hỏi lại ngay khi đổi mạng/bật màn hình
    private volatile boolean kicked = false;
    private android.net.ConnectivityManager.NetworkCallback netCb;
    private android.content.BroadcastReceiver screenRx;
    private android.net.wifi.WifiManager.WifiLock wifiLock;
    private final Object cho = new Object();          // chỗ nghỉ giữa hai vòng; gọi dậy bằng kick()
    private NhanTin nhan;

    /**
     * Giữ CPU và Wi-Fi thức suốt ngày đêm. Trước 2.51 mặc định bật và làm máy ấm liên tục (đo 23/12: khoá thức 49 phút không nhả).
     * Nay mặc định tắt: gói tin tới tự đánh thức máy, báo thức canh gác dựng lại đường chờ nếu nó đứt. Khoá lưu mới để máy đã cài cũng về mặc định.
     */
    public static boolean nhanh(Context c) { return c.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("luon_thuc", false); }
    public static void datNhanh(Context c, boolean on) {
        c.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("luon_thuc", on).apply();
        start(c); // dựng lại để áp dụng ngay
    }

    /** Ngắt yêu cầu đang chờ để vòng hỏi dài bắt đầu lại ngay (mạng vừa đổi, màn hình vừa bật). */
    private void kick() {
        HttpURLConnection c = cur;
        synchronized (cho) { kicked = true; cho.notifyAll(); }
        if (c != null) new Thread(() -> { try { c.disconnect(); } catch (Throwable ignored) { } }).start();
    }

    private void giuThucNeuNhanh() {
        try {
            if (nhanh(this)) {
                if (wake == null) {
                    android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
                    if (pm != null) { wake = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "paos:thongbao"); wake.setReferenceCounted(false); }
                }
                if (wake != null && !wake.isHeld()) wake.acquire();
                if (wifiLock == null) {
                    android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                    if (wm != null) {
                        wifiLock = wm.createWifiLock(Build.VERSION.SDK_INT >= 29 ? android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY : android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "paos:thongbao");
                        wifiLock.setReferenceCounted(false);
                    }
                }
                if (wifiLock != null && !wifiLock.isHeld()) wifiLock.acquire();
            } else {
                if (wake != null && wake.isHeld()) wake.release();
                if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
            }
        } catch (Throwable ignored) { }
    }

    private void dangKyLangNghe() {
        try {
            if (netCb == null) {
                android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
                netCb = new android.net.ConnectivityManager.NetworkCallback() {
                    @Override public void onAvailable(android.net.Network n) { kick(); }
                    @Override public void onLost(android.net.Network n) { kick(); }
                };
                if (cm != null) cm.registerDefaultNetworkCallback(netCb);
            }
            if (screenRx == null) {
                screenRx = new android.content.BroadcastReceiver() {
                    @Override public void onReceive(Context c, Intent i) {
                        kick();
                        if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) { try { com.drtamphuc.aiteam.os.ngay.Nhac.moKhoa(c); } catch (Throwable ignored) { } }
                    }
                };
                android.content.IntentFilter f = new android.content.IntentFilter();
                f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_USER_PRESENT); f.addAction(Intent.ACTION_POWER_CONNECTED);
                registerReceiver(screenRx, f);
            }
        } catch (Throwable ignored) { }
    }

    public static void start(Context ctx) {
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(new Intent(ctx, NotifyPollService.class));
            else ctx.startService(new Intent(ctx, NotifyPollService.class));
        } catch (Throwable ignored) {
            // Không để việc bật thông báo làm sập app; lần mở sau sẽ thử lại
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            setupForeground();
        } catch (Throwable t) {
            // Android bắt buộc gọi startForeground trong 5 giây, nếu không sẽ sập: gọi tối thiểu rồi dừng dịch vụ
            try {
                startForeground(FG_ID, new NotificationCompat.Builder(this, CH_FG).setSmallIcon(R.mipmap.ic_launcher).build());
            } catch (Throwable ignored) { }
            stopSelf();
        }
    }

    private void setupForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            ensureFeed(nm);
            if (nm.getNotificationChannel(CH_FG) == null) {
                NotificationChannel c = new NotificationChannel(CH_FG, "Theo dõi thông báo", NotificationManager.IMPORTANCE_MIN);
                c.setDescription("Giữ kết nối để nhận thông báo kể cả khi đã đóng app");
                nm.createNotificationChannel(c);
            }
        }
        Notification fg = new NotificationCompat.Builder(this, CH_FG)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("PAOS đang theo dõi thông báo")
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setOngoing(true)
                .build();
        // Android 14+ bắt buộc có loại dịch vụ (khai trong manifest); thiếu là bị từ chối ngay và không nhận được thông báo nào.
        if (Build.VERSION.SDK_INT >= 34) startForeground(FG_ID, fg, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(FG_ID, fg);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        scheduleWatchdog(this);
        giuThucNeuNhanh();
        dangKyLangNghe();
        if (!running) {
            running = true;
            nhan = new NhanTin(may);
            new Thread(this::loop, "aiteam-thong-bao").start();
        } else if (quaLau(getSharedPreferences(PREFS, MODE_PRIVATE).getLong("ok_t", 0L), System.currentTimeMillis())) {
            // Canh gác gọi mà đường chờ đã im quá lâu (máy ngủ, đổi mạng): nối lại ngay, chỉ giữ máy thức vài giây.
            holdAwake(12000);
            kick();
        }
        return START_STICKY;
    }

    /** Vòng chờ bình thường báo về sau mỗi 25 giây; quá 90 giây là đường chờ đã đứt. */
    static boolean quaLau(long okT, long now) { return now - okT > 90_000L; }

    private boolean manSang() {
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    /** Giữ CPU thức một lúc ngắn để xử lý thông báo vừa về (không giữ liên tục, đỡ hao pin). */
    private void holdAwake(long ms) {
        if (nhanh(this)) return; // chế độ nhanh đã giữ CPU liên tục
        try {
            if (wake == null) {
                android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm == null) return;
                wake = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "paos:thongbao");
                wake.setReferenceCounted(false);
            }
            wake.acquire(ms);
        } catch (Throwable ignored) { }
    }

    /** Canh gác: hẹn báo thức 5 phút một lần để dựng lại dịch vụ nếu hãng máy đã tắt nó. */
    static void scheduleWatchdog(Context ctx) {
        try {
            android.app.AlarmManager am = (android.app.AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, WatchdogReceiver.class);
            int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 4412, i, fl);
            long at = System.currentTimeMillis() + (nhanh(ctx) ? 2 : 5) * 60 * 1000L;
            if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi);
            else am.set(android.app.AlarmManager.RTC_WAKEUP, at, pi);
        } catch (Throwable ignored) { }
    }

    /** Báo thức canh gác: gọi lại dịch vụ rồi hẹn vòng sau. */
    public static class WatchdogReceiver extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            NotifyPollService.start(ctx);
            scheduleWatchdog(ctx);
        }
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Vuốt xoá app khỏi đa nhiệm: một số máy tắt luôn dịch vụ → nhờ canh gác dựng lại.
        scheduleWatchdog(this);
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        running = false;
        kick();
        scheduleWatchdog(this);
        try { if (wake != null && wake.isHeld()) wake.release(); } catch (Throwable ignored) { }
        try { if (wifiLock != null && wifiLock.isHeld()) wifiLock.release(); } catch (Throwable ignored) { }
        try { if (netCb != null) ((android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCb); } catch (Throwable ignored) { }
        try { if (screenRx != null) unregisterReceiver(screenRx); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private final NhanTin.May may = new NhanTin.May() {
        private SharedPreferences sp() { return getSharedPreferences(PREFS, MODE_PRIVATE); }
        @Override public long bayGio() { return System.currentTimeMillis(); }
        @Override public boolean coPhien() { return !(PhoneAgentService.sessionCookie(NotifyPollService.this).isEmpty() && WidgetApiClient.getToken(NotifyPollService.this).isEmpty()); }
        @Override public boolean manSang() { return NotifyPollService.this.manSang(); }
        @Override public long moc() { return sp().getLong("after", -1L); }
        @Override public void luuMoc(long v) { sp().edit().putLong("after", v).apply(); }
        @Override public JSONObject hoi(String duong, int choMs) throws Exception { return fetchPath(duong, choMs); }
        @Override public void hien(JSONObject tin) { show(tin); }
        @Override public void duyet(JSONObject ds) { baoDuyet(sp(), ds); }
        @Override public void giuThuc(long ms) { holdAwake(ms); }
        @Override public void veWidget() { com.drtamphuc.aiteam.os.widget.OsWidget.refreshThrottled(NotifyPollService.this, 60000L); }
        @Override public void ghiOk(long luc) { sp().edit().putLong("ok_t", luc).apply(); }
    };

    /** Một luồng duy nhất; mọi quyết định nằm ở {@link NhanTin}. */
    private void loop() {
        while (running) {
            long nghi;
            try { nghi = nhan.motVong(); } catch (Throwable t) { nghi = 15000L; }
            synchronized (cho) {
                if (!kicked && nghi > 0 && running) { try { cho.wait(nghi); } catch (InterruptedException ignored) { } }
                if (kicked) { kicked = false; nhan.batDauLai(); }
            }
        }
    }

    private JSONObject fetchPath(String path, int readMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(WidgetApiClient.getOrigin(this) + path).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(readMs);
        String cookie = PhoneAgentService.sessionCookie(this);
        if (!cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
        String token = WidgetApiClient.getToken(this);
        if (token != null && !token.isEmpty()) c.setRequestProperty("X-Widget-Token", token);
        c.setRequestProperty("X-AI-Team", "1");
        if (path.contains("wait=")) cur = c;
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            return new JSONObject(sb.toString());
        } catch (Exception e) {
            c.disconnect(); // chỉ cắt khi hỏng; đọc trọn thì để lượt sau dùng lại đường mã hoá, đỡ tốn pin
            throw e;
        } finally {
            if (cur == c) cur = null;
        }
    }

    /** Tin đã quá 6 giờ (máy mất mạng hoặc dịch vụ vừa sống lại): chỉ nằm trong hộp Thông báo, không dồn ra màn hình. */
    static boolean quaCu(long luc, long now) { return luc > 0L && now - luc > 6 * 3600_000L; }

    private void show(JSONObject it) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String title = com.drtamphuc.aiteam.os.ngay.LichTrung.INSTANCE.lamSach(it.optString("title", "PAOS"));
        if (com.drtamphuc.aiteam.os.data.TrangThaiViec.tinNoiBo(title)) return;
        String body = com.drtamphuc.aiteam.os.ngay.LichTrung.INSTANCE.lamSach(it.optString("body", ""));
        long serverId = it.optLong("id", 0L);
        // Mã sự kiện máy chủ mới là định danh duy nhất. Khử trùng theo nội dung làm rơi hai tin
        // khác nhau nhưng tình cờ cùng tiêu đề/nội dung, và mất dấu khi Android dựng lại dịch vụ.
        if (serverId > 0L) {
            if (!com.drtamphuc.aiteam.os.ThongBaoDedup.ghiNhanServerId(this, serverId)) return;
        } else if (!com.drtamphuc.aiteam.os.ThongBaoDedup.choPhepPhat(this, "paos", title, body)) return;
        com.drtamphuc.aiteam.os.data.LuuVeMay.quetNen(this); // việc vừa xong có tệp thì lưu sẵn về máy
        String path = it.optString("url", "/");
        // Chạm thông báo → mở hộp Thông báo trong app gốc (không mở bản web); thông báo tự ẩn khỏi thanh trạng thái.
        Intent open = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
        open.setAction(Intent.ACTION_VIEW);
        // Chạm thông báo → mở thẳng nơi chứa nội dung (cuộc Việc PAOS, Duyệt, Văn phòng); không có thì mở hộp Thông báo.
        String dich = com.drtamphuc.aiteam.os.ui.DichThongBao.uri(path);
        open.setData(Uri.parse(dich));
        // Mở từ thông báo là đã xem: app đánh dấu trên máy chủ để số đếm trên widget giảm.
        open.putExtra("tbId", serverId);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(this, (int) (serverId & 0x7fffffff), open, flags);
        // Tránh trùng kênh: nếu bóng chat đang chạy nổi trên màn hình thì chỉ báo ở bóng chat (tin vẫn có trong Trung tâm thông báo).
        int cach = ThongBaoDedup.chonCachBao(this, false);
        // App đang mở: câu trả lời đã hiện trong app, không bật thêm thông báo hay bóng chat (tin vẫn có trong hộp Thông báo).
        if (cach == com.drtamphuc.aiteam.os.ThongBaoDedup.KHONG_BAO) return;
        boolean imLang = cach == com.drtamphuc.aiteam.os.ThongBaoDedup.IM_LANG;
        // Bóng robot sẽ báo tin này: thanh trạng thái không nổi/rung trùng, tin chỉ nằm lặng trong ngăn thông báo.
        boolean bongBao = !imLang && FloatingBubbleService.seHienBong(this);
        if (bongBao) { ensureLang(nm); imLang = true; }
        {
            NotificationCompat.Builder b = new NotificationCompat.Builder(this, bongBao ? CH_LANG : CH_FEED)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .setPriority(imLang ? NotificationCompat.PRIORITY_LOW : NotificationCompat.PRIORITY_HIGH);
            if (imLang) b.setSilent(true); else b.setVibrate(RUNG);
            phatNhom(this, (int) (serverId & 0x7fffffff), b);
        }
        // Tin dồn dập vào im lặng thì cũng không bật bóng chat lên (tránh nhảy liên tục).
        if (bongBao) FloatingBubbleService.incoming(this, title, body, false, dich, serverId);
    }

    static final String NHOM = "paos_nhom";
    static final int ID_TOM_NHOM = 4410;

    public static synchronized void phatNhom(Context ctx, int id, NotificationCompat.Builder b) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        ensureFeed(nm);
        int so = demTinKhac(nm, id) + 1;
        nm.notify(id, b.setGroup(NHOM).setNumber(so)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN).build());
        if (so < 2) return;
        Intent open = new Intent(ctx, com.drtamphuc.aiteam.os.OsActivity.class).setAction(Intent.ACTION_VIEW).setData(Uri.parse("aiteam://os/inbox"))
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        nm.notify(ID_TOM_NHOM, new NotificationCompat.Builder(ctx, CH_FEED)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("PAOS")
                .setContentText(so + " tin mới")
                .setGroup(NHOM).setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                .setSilent(true).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(ctx, ID_TOM_NHOM, open, flags))
                .build());
    }

    private static int demTinKhac(NotificationManager nm, int id) {
        try {
            int c = 0;
            for (android.service.notification.StatusBarNotification s : nm.getActiveNotifications()) {
                Notification n = s.getNotification();
                if (s.getId() != id && NHOM.equals(n.getGroup())
                        && (n.flags & Notification.FLAG_GROUP_SUMMARY) == 0) c++;
            }
            return c;
        } catch (Exception e) { return 0; }
    }

    /** Việc PAOS xin sếp duyệt (Cổng duyệt): báo ngay trên điện thoại, chạm là mở màn Duyệt lệnh trong app gốc. */
    private void baoDuyet(SharedPreferences sp, JSONObject j) {
        JSONArray ds = j.optJSONArray("ds");
        if (ds == null) return;
        java.util.Set<String> seen = new java.util.HashSet<>(sp.getStringSet("cong_da_bao", new java.util.HashSet<>()));
        boolean first = !sp.contains("cong_da_bao");
        java.util.Set<String> now = new java.util.HashSet<>();
        for (int i = 0; i < ds.length(); i++) {
            JSONObject it = ds.optJSONObject(i);
            if (it == null || !"cho-duyet".equals(it.optString("trangThai"))) continue;
            String id = it.optString("id");
            if (!ThongBaoDedup.duyetMoi(id, first, seen, now)) continue;
            boolean real = "deploy-that".equals(it.optString("loai"));
            String body = it.optString("tenDuAn") + (it.optString("ghiChu").isEmpty() ? "" : " · " + it.optString("ghiChu"));
            post((int) (0x40000000 | (id.hashCode() & 0x3fffffff)),
                    real ? "PAOS xin đưa lên bản thật" : "PAOS xin sếp duyệt push",
                    body, "aiteam://os/duyet");
        }
        sp.edit().putStringSet("cong_da_bao", now).apply();
    }

    private void post(int id, String title, String body, String uri) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Intent open = new Intent(this, com.drtamphuc.aiteam.os.OsActivity.class);
        open.setAction(Intent.ACTION_VIEW);
        open.setData(Uri.parse(uri));
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(this, id, open, flags);
        boolean duyet = uri != null && uri.contains("/duyet");
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CH_FEED).setVibrate(RUNG)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setPriority(NotificationCompat.PRIORITY_MAX);
        ThongBaoDedup.chonCachBao(this, true);
        // Việc chờ duyệt: bật màn Duyệt toàn màn hình khi máy khoá/đang ở app khác (không cần về trang chủ).
        if (duyet) b.setFullScreenIntent(pi, true);
        phatNhom(this, id, b);
        FloatingBubbleService.incoming(this, title, body, true, uri);
    }

    /** Nút "Gửi thử một thông báo" trong Cài đặt: kiểm tra kênh thông báo có hiện thật không. */
    public static void sendTest(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        ensureFeed(nm);
        Intent open = new Intent(ctx, com.drtamphuc.aiteam.os.OsActivity.class);
        open.setAction(Intent.ACTION_VIEW);
        open.setData(Uri.parse("aiteam://os/inbox"));
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification n = new NotificationCompat.Builder(ctx, CH_FEED).setVibrate(RUNG)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("PAOS: thông báo thử")
                .setContentText("Thấy dòng này nghĩa là thông báo của PAOS đang hoạt động.")
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(ctx, 4400, open, flags))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build();
        nm.notify(4400, n);
    }
}
