package com.drtamphuc.aiteam;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.view.accessibility.AccessibilityNodeInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * "Nhận lệnh": giữ một đường hỏi lệnh tới máy chủ AI Team (/api/phone/poll), làm lệnh rồi gửi kết quả (/api/phone/result).
 * Chạy dạng dịch vụ có thông báo cố định để sếp luôn thấy và tắt được bất cứ lúc nào.
 */
public class PhoneAgentService extends Service {
    public static final String PREF_ON = "phone_agent_on";
    public static final String PREF_USER_OFF = "phone_agent_user_off";
    private static final String CH_RUN = "aiteam_phone_run";
    private static final String CH_ASK = "aiteam_phone_ask";
    private static final int NOTI_ID = 9201;
    private static final String ACTION_STOP = "com.drtamphuc.aiteam.PHONE_STOP";
    static final String ACTION_CONFIRM = "com.drtamphuc.aiteam.PHONE_CONFIRM";

    /** Nút có chữ như thế này thì phải hỏi sếp trước khi bấm. So khớp trên chữ đã bỏ dấu, viết thường. */
    private static final Pattern SENSITIVE = Pattern.compile(
            "\\b(gui|send|thanh toan|pay|payment|chuyen tien|chuyen khoan|transfer|xac nhan|confirm|mua|buy|dat hang|order|checkout|"
            + "xoa|delete|remove|go cai dat|uninstall|dang bai|dang tin|post|publish|share|chia se|goi dien|goi thoai|goi video|call|quay so|dong y|accept|agree|"
            + "cho phep|allow|cap quyen|install|dang xuat|logout|sign out|ket ban|nap tien|rut tien|tra tien|dat lich|book)\\b");

    private static volatile Thread worker;
    private static volatile boolean running;
    private static final Map<String, CountDownLatch> asks = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> answers = new ConcurrentHashMap<>();
    public static volatile String lastStatus = "Chưa bật";

    // ---------- bật / tắt ----------
    public static void start(Context ctx) {
        WidgetApiClient.prefs(ctx).edit().putBoolean(PREF_ON, true).putBoolean(PREF_USER_OFF, false).apply();
        Intent i = new Intent(ctx, PhoneAgentService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    public static void stop(Context ctx) {
        WidgetApiClient.prefs(ctx).edit().putBoolean(PREF_ON, false).putBoolean(PREF_USER_OFF, true).apply();
        running = false;
        ctx.stopService(new Intent(ctx, PhoneAgentService.class));
        lastStatus = "Đã tắt";
    }

    public static boolean isRunning() { return running && worker != null && worker.isAlive(); }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        WidgetLive.start(getApplicationContext());
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stop(this);
            stopSelf();
            return START_NOT_STICKY;
        }
        ensureChannels(this);
        Notification n = buildRunNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTI_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTI_ID, n);
        }
        if (!isRunning()) {
            running = true;
            worker = new Thread(this::loop, "aiteam-phone");
            worker.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    private Notification buildRunNotification() {
        Intent stopI = new Intent(this, PhoneAgentService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 301, stopI, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent open = new Intent(this, PhoneSetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent openPi = PendingIntent.getActivity(this, 302, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? new Notification.Builder(this, CH_RUN) : new Notification.Builder(this);
        b.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("PAOS đang nhận lệnh điện thoại")
                .setContentText("Đội AI có thể mở app, đặt báo thức, đọc màn hình khi bạn ra lệnh. Chạm để xem.")
                .setOngoing(true)
                .setContentIntent(openPi);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            b.addAction(new Notification.Action.Builder(null, "Tắt nhận lệnh", stopPi).build());
        }
        return b.build();
    }

    static void ensureChannels(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH_RUN) == null) {
            nm.createNotificationChannel(new NotificationChannel(CH_RUN, "PAOS nhận lệnh", NotificationManager.IMPORTANCE_LOW));
        }
        if (nm.getNotificationChannel(CH_ASK) == null) {
            NotificationChannel ask = new NotificationChannel(CH_ASK, "PAOS xin phép", NotificationManager.IMPORTANCE_HIGH);
            ask.setDescription("Hỏi bạn trước khi AI bấm nút Gửi, Thanh toán, Xoá…");
            nm.createNotificationChannel(ask);
        }
    }

    // ---------- vòng hỏi lệnh ----------
    private void loop() {
        long backoff = 3000;
        while (running) {
            deviceId(this);
            String token = WidgetApiClient.getToken(this);
            String cookie = sessionCookie(this);
            if ((token == null || token.isEmpty()) && cookie.isEmpty()) {
                lastStatus = "Chưa đăng nhập: mở app PAOS và đăng nhập một lần";
                sleep(15000);
                continue;
            }
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(WidgetApiClient.getOrigin(this) + "/api/phone/poll").openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(40000);
                authHeaders(c, token, cookie);
                c.setRequestProperty("X-Phone-Caps", caps().toString());
                int code = c.getResponseCode();
                if (code != 200) {
                    lastStatus = code == 403 || code == 401 ? "Phiên đăng nhập hết hạn: mở app PAOS đăng nhập lại" : "Máy chủ trả lỗi " + code;
                    sleep(backoff);
                    backoff = Math.min(backoff * 2, 60000);
                    continue;
                }
                JSONObject resp = new JSONObject(readAll(c.getInputStream()));
                lastStatus = "Đang kết nối · " + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new java.util.Date());
                backoff = 3000;
                JSONArray items = resp.optJSONArray("items");
                if (items != null) for (int i = 0; i < items.length() && running; i++) {
                    JSONObject it = items.getJSONObject(i);
                    JSONObject result;
                    try {
                        result = execute(it.optString("action"), it.optJSONObject("args") == null ? new JSONObject() : it.optJSONObject("args"));
                    } catch (Exception e) {
                        result = fail("Lỗi trên điện thoại: " + e.getMessage());
                    }
                    result.put("id", it.optString("id"));
                    postResult(token, result);
                }
            } catch (Exception e) {
                lastStatus = "Mất kết nối, đang thử lại… (" + e.getClass().getSimpleName() + ")";
                sleep(backoff);
                backoff = Math.min(backoff * 2, 60000);
            } finally {
                if (c != null) c.disconnect();
            }
        }
    }

    /** Lấy phiên đăng nhập riêng của AI Team (cookie aiteam_sess) mà app đã lưu khi sếp đăng nhập. */
    static String sessionCookie(Context ctx) {
        try {
            String all = android.webkit.CookieManager.getInstance().getCookie(WidgetApiClient.getOrigin(ctx));
            if (all == null) return "";
            for (String part : all.split(";")) {
                String p = part.trim();
                if (p.startsWith("aiteam_sess=")) return p;
            }
        } catch (Exception ignored) { }
        return "";
    }

    private static volatile String deviceId = "";

    /** Mã riêng của máy này (tạo một lần), để máy chủ phân biệt điện thoại với máy tính bảng. */
    static String deviceId(Context ctx) {
        if (!deviceId.isEmpty()) return deviceId;
        android.content.SharedPreferences p = WidgetApiClient.prefs(ctx);
        String id = p.getString("device_id", "");
        if (id == null || id.isEmpty()) {
            id = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            p.edit().putString("device_id", id).apply();
        }
        deviceId = id;
        return id;
    }

    static boolean isTablet(Context ctx) {
        return ctx.getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    private static void authHeaders(HttpURLConnection c, String token, String cookie) {
        if (!deviceId.isEmpty()) c.setRequestProperty("X-Device-Id", deviceId);
        if (token != null && !token.isEmpty()) c.setRequestProperty("X-Widget-Token", token);
        if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
        c.setRequestProperty("X-Phone-Agent", "1");
        c.setRequestProperty("X-AI-Team", "1");
    }

    /** Tự bật nhận lệnh sau khi đăng nhập, trừ khi sếp đã chủ động tắt. */
    public static void autoStart(Context ctx) {
        if (WidgetApiClient.prefs(ctx).getBoolean(PREF_USER_OFF, false)) return;
        if (isRunning()) return;
        if (sessionCookie(ctx).isEmpty() && WidgetApiClient.getToken(ctx).isEmpty()) return;
        try { start(ctx); } catch (Exception ignored) { }
    }

    private void postResult(String token, JSONObject result) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(WidgetApiClient.getOrigin(this) + "/api/phone/result").openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            authHeaders(c, token, sessionCookie(this));
            try (OutputStream os = c.getOutputStream()) { os.write(result.toString().getBytes(StandardCharsets.UTF_8)); }
            c.getResponseCode();
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private JSONObject caps() {
        JSONObject o = new JSONObject();
        try {
            o.put("model", Build.MANUFACTURER + " " + Build.MODEL);
            o.put("kind", isTablet(this) ? "tablet" : "phone");
            o.put("name", WidgetApiClient.prefs(this).getString("device_name", ""));
            o.put("android", Build.VERSION.RELEASE);
            o.put("accessibility", AIAccessibilityService.isOn());
            o.put("notifications", NotifListener.isOn());
            o.put("photos", hasPhotoPermission());
            o.put("overlay", canOpenApps(this));
        } catch (Exception ignored) { }
        return o;
    }

    // ---------- làm lệnh ----------
    private JSONObject execute(String action, JSONObject a) throws Exception {
        // Hiến pháp Điều 33: đang ở ứng dụng nhạy cảm thì AI Team ngừng bấm/gõ/cuộn/chụp (phím back/home vẫn được để thoát ra)
        if ("tap".equals(action) || "type".equals(action) || "scroll".equals(action) || "screenshot".equals(action)) {
            AIAccessibilityService gs = AIAccessibilityService.get();
            if (gs != null) { String why = gs.guardReason(); if (why != null) return fail(why); }
        }
        switch (action) {
            case "info": return info();
            case "open_app": return openApp(a.optString("name"));
            case "open_url": return openUrl(a.optString("url"));
            case "alarm": return alarm(a);
            case "timer": return timer(a);
            case "calendar": return calendar(a);
            case "notifications": return notifications(a.optInt("limit", 20));
            case "screen": return withA11y(s -> ok(s.dumpScreen()));
            case "tap": return tap(a);
            case "type": return withA11y(s -> {
                String err = s.type(a.optInt("index", -1), a.optString("text"));
                return err == null ? ok("Đã gõ chữ vào ô.") : fail(err);
            });
            case "scroll": return withA11y(s -> s.scroll(!"up".equals(a.optString("direction", "down"))) ? ok("Đã cuộn.") : fail("Không cuộn được."));
            case "key": return withA11y(s -> s.key(a.optString("key")) ? ok("Đã bấm phím " + a.optString("key") + ".") : fail("Phím không hợp lệ: dùng back, home, recents, notifications."));
            case "screenshot": return screenshot(a.optInt("maxSide", 1600));
            case "photos": return photos(a.optInt("limit", 10));
            case "send_photo": return sendPhoto(a.optLong("id", -1));
            case "download": return download(a);
            default: return fail("Điện thoại chưa biết lệnh: " + action + ". Có thể cần cập nhật app PAOS.");
        }
    }

    interface A11yJob { JSONObject run(AIAccessibilityService s) throws Exception; }

    private JSONObject withA11y(A11yJob job) throws Exception {
        AIAccessibilityService s = AIAccessibilityService.get();
        if (s == null) return fail("Chưa bật Trợ năng cho PAOS: Cài đặt → Trợ năng → Ứng dụng đã tải xuống → PAOS → Bật.");
        return job.run(s);
    }

    private JSONObject info() throws Exception {
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        int pct = bm == null ? -1 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        JSONObject c = caps();
        StringBuilder sb = new StringBuilder();
        sb.append("Máy: ").append(c.optString("model")).append(" · Android ").append(c.optString("android")).append('\n');
        if (pct >= 0) sb.append("Pin: ").append(pct).append("%\n");
        sb.append("Trợ năng (đọc màn hình, bấm, gõ): ").append(c.optBoolean("accessibility") ? "đã bật" : "CHƯA bật").append('\n');
        sb.append("Đọc thông báo: ").append(c.optBoolean("notifications") ? "đã bật" : "CHƯA bật").append('\n');
        sb.append("Xem ảnh trong máy: ").append(c.optBoolean("photos") ? "đã cho phép" : "CHƯA cho phép").append('\n');
        sb.append("Mở app khi đang chạy nền: ").append(c.optBoolean("overlay") ? "được" : "CHƯA cho phép (cần quyền hiển thị trên ứng dụng khác)");
        return ok(sb.toString());
    }

    private void launch(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    static boolean canOpenApps(Context ctx) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(ctx);
    }

    private String bgNote() {
        return canOpenApps(this) ? "" : " (Lưu ý: chưa cấp quyền \"Hiển thị trên ứng dụng khác\" nên Android có thể không cho mở khi app đang chạy nền.)";
    }

    private JSONObject openApp(String name) {
        if (name == null || name.trim().isEmpty()) return fail("Thiếu tên app.");
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(q, 0);
        String want = fold(name);
        ResolveInfo best = null;
        int bestScore = 0;
        StringBuilder near = new StringBuilder();
        for (ResolveInfo ri : apps) {
            String label = fold(String.valueOf(ri.loadLabel(pm)));
            int score = label.equals(want) ? 3 : label.startsWith(want) ? 2 : label.contains(want) || want.contains(label) && label.length() > 2 ? 1 : 0;
            if (score > bestScore) { bestScore = score; best = ri; }
        }
        if (best == null) {
            for (ResolveInfo ri : apps) {
                if (near.length() > 600) break;
                near.append(ri.loadLabel(pm)).append(", ");
            }
            return fail("Không thấy app tên \"" + name + "\". Các app có trong máy: " + near);
        }
        SensitiveGuard.Result sg = SensitiveGuard.byPackage(best.activityInfo.packageName, null);
        if (sg.sensitive) return fail("Không mở " + best.loadLabel(pm) + " thay bạn: " + sg.message());
        Intent i = pm.getLaunchIntentForPackage(best.activityInfo.packageName);
        if (i == null) return fail("App này không mở được từ bên ngoài.");
        launch(i);
        return ok("Đã mở " + best.loadLabel(pm) + "." + bgNote());
    }

    private JSONObject openUrl(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return fail("Địa chỉ phải bắt đầu bằng http:// hoặc https://");
        launch(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        return ok("Đã mở " + url + bgNote());
    }

    private JSONObject alarm(JSONObject a) {
        int h = a.optInt("hour", -1), m = a.optInt("minute", 0);
        if (h < 0 || h > 23 || m < 0 || m > 59) return fail("Giờ báo thức không hợp lệ (hour 0–23, minute 0–59).");
        Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, h)
                .putExtra(AlarmClock.EXTRA_MINUTES, m)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        if (!a.optString("label").isEmpty()) i.putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label"));
        if (i.resolveActivity(getPackageManager()) == null) return fail("Máy không có app Đồng hồ nhận lệnh đặt báo thức.");
        launch(i);
        return ok(String.format(Locale.US, "Đã đặt báo thức %02d:%02d%s.", h, m, a.optString("label").isEmpty() ? "" : " (" + a.optString("label") + ")") + bgNote());
    }

    private JSONObject timer(JSONObject a) {
        int sec = a.optInt("seconds", 0);
        if (sec <= 0 || sec > 86400) return fail("Thời gian hẹn giờ phải từ 1 giây tới 24 giờ.");
        Intent i = new Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, sec)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        if (!a.optString("label").isEmpty()) i.putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label"));
        if (i.resolveActivity(getPackageManager()) == null) return fail("Máy không có app Đồng hồ nhận lệnh hẹn giờ.");
        launch(i);
        return ok("Đã hẹn giờ " + (sec >= 60 ? (sec / 60) + " phút" + (sec % 60 > 0 ? " " + (sec % 60) + " giây" : "") : sec + " giây") + "." + bgNote());
    }

    private JSONObject calendar(JSONObject a) throws Exception {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        long start = f.parse(a.optString("start")).getTime();
        long end = a.optString("end").isEmpty() ? start + 3600000L : f.parse(a.optString("end")).getTime();
        Intent i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                .putExtra(CalendarContract.Events.TITLE, a.optString("title", "Lịch hẹn"))
                .putExtra(CalendarContract.Events.DESCRIPTION, a.optString("note"));
        launch(i);
        return ok("Đã mở màn hình thêm lịch \"" + a.optString("title") + "\". Bạn bấm Lưu trên điện thoại để hoàn tất." + bgNote());
    }

    private JSONObject notifications(int limit) throws Exception {
        if (!NotifListener.isOn()) return fail("Chưa cho PAOS đọc thông báo: Cài đặt → Thông báo → Quyền truy cập thông báo → PAOS → Bật.");
        JSONArray arr = NotifListener.latest(Math.max(1, Math.min(limit, 60)));
        JSONObject r = ok(arr.length() == 0 ? "Không có thông báo mới." : "Có " + arr.length() + " thông báo gần đây.");
        r.put("data", arr);
        return r;
    }

    private JSONObject tap(JSONObject a) throws Exception {
        AIAccessibilityService s = AIAccessibilityService.get();
        if (s == null) return withA11y(x -> null);
        if (a.has("xr") && a.has("yr")) {
            if (!a.optBoolean("_user", false)) return fail("Bấm theo vị trí chỉ dành cho người dùng bấm trên ảnh màn hình. AI hãy chạy 'screen' rồi bấm theo số thứ tự.");
            int[] wh = s.realSize();
            int x = (int) Math.round(Math.max(0, Math.min(1, a.optDouble("xr", 0.5))) * (wh[0] - 1));
            int y = (int) Math.round(Math.max(0, Math.min(1, a.optDouble("yr", 0.5))) * (wh[1] - 1));
            boolean done = a.optBoolean("long", false) ? s.longPressAt(x, y) : s.tapAt(x, y);
            Thread.sleep(350);
            return done ? ok("Đã chạm (" + x + ", " + y + ").") : fail("Chạm không được.");
        }
        int idx = a.optInt("index", -1);
        String text = a.optString("text");
        AccessibilityNodeInfo n = s.find(idx, text);
        if (n == null) return fail(idx >= 0 ? "Không còn phần tử số " + idx + " (màn hình đã đổi, chạy 'screen' lại)." : "Không thấy chữ \"" + text + "\" trên màn hình.");
        String label = AIAccessibilityService.describeNode(n);
        if (label.isEmpty() && n.getParent() != null) label = AIAccessibilityService.describeNode(n.getParent());
        if (SENSITIVE.matcher(fold(label)).find()) {
            if (!askUser("AI muốn bấm \"" + cut(label, 60) + "\"", "Bấm Cho phép nếu bạn muốn AI bấm nút này.")) {
                return fail("Bạn không cho phép bấm \"" + label + "\" (hoặc chưa trả lời trong 60 giây). Dừng lại, không bấm.");
            }
        }
        boolean done = s.click(n);
        Thread.sleep(700);
        return done ? ok("Đã bấm \"" + cut(label, 80) + "\". Chạy 'screen' để xem màn hình mới.") : fail("Bấm không được.");
    }

    private JSONObject download(JSONObject a) throws Exception {
        String rel = a.optString("url");
        if (!rel.startsWith("/f/")) return fail("Đường dẫn file không hợp lệ.");
        String name = a.optString("name", "file").replaceAll("[\\\\/:*?\"<>|]", "_");
        if (name.isEmpty()) name = "file";
        android.app.DownloadManager dm = (android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (dm == null) return fail("Máy này không có trình tải file của Android.");
        android.app.DownloadManager.Request r = new android.app.DownloadManager.Request(Uri.parse(WidgetApiClient.getOrigin(this) + rel));
        String cookie = sessionCookie(this);
        if (!cookie.isEmpty()) r.addRequestHeader("Cookie", cookie);
        String tok = WidgetApiClient.getToken(this);
        if (tok != null && !tok.isEmpty()) r.addRequestHeader("X-Widget-Token", tok);
        r.setTitle(name);
        r.setDescription("PAOS gửi từ máy tính");
        r.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        r.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, "AI Team/" + name);
        long id = dm.enqueue(r);
        // chờ tối đa ~40 giây để báo kết quả thật (file lớn thì báo đang tải)
        for (int i = 0; i < 80; i++) {
            Thread.sleep(500);
            android.app.DownloadManager.Query q = new android.app.DownloadManager.Query().setFilterById(id);
            try (Cursor c = dm.query(q)) {
                if (c == null || !c.moveToFirst()) continue;
                int st = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS));
                if (st == android.app.DownloadManager.STATUS_SUCCESSFUL) return ok("Đã lưu \"" + name + "\" vào Download/AI Team trên máy.");
                if (st == android.app.DownloadManager.STATUS_FAILED) {
                    int why = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_REASON));
                    return fail("Tải file không được (mã " + why + ")." + (why == 401 || why == 403 ? " Máy này cần đăng nhập lại app PAOS." : ""));
                }
            }
        }
        return ok("Đang tải \"" + name + "\" về Download/PAOS (file lớn, xem tiến độ trên thanh thông báo).");
    }

    private JSONObject screenshot(int maxSide) throws Exception {
        AIAccessibilityService s = AIAccessibilityService.get();
        if (s == null) return withA11y(x -> null);
        StringBuilder err = new StringBuilder();
        byte[] jpg = s.screenshotJpeg(err, Math.max(480, Math.min(maxSide, 2400)));
        if (jpg == null) return fail(err.toString());
        JSONObject r = ok("Đã chụp màn hình điện thoại.");
        r.put("imageBase64", Base64.encodeToString(jpg, Base64.NO_WRAP));
        r.put("fileName", "man-hinh-dien-thoai");
        return r;
    }

    private boolean hasPhotoPermission() {
        if (Build.VERSION.SDK_INT >= 33) return checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        return true;
    }

    private JSONObject photos(int limit) throws Exception {
        if (!hasPhotoPermission()) return fail("Chưa cho PAOS xem ảnh: mở app AI Team → Điện thoại → Cho xem ảnh.");
        JSONArray arr = new JSONArray();
        String[] cols = { MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATE_ADDED, MediaStore.Images.Media.SIZE };
        try (Cursor c = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cols, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")) {
            SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US);
            while (c != null && c.moveToNext() && arr.length() < Math.max(1, Math.min(limit, 50))) {
                JSONObject o = new JSONObject();
                o.put("id", c.getLong(0));
                o.put("name", c.getString(1));
                o.put("date", f.format(new java.util.Date(c.getLong(2) * 1000L)));
                o.put("kb", c.getLong(3) / 1024);
                arr.put(o);
            }
        }
        JSONObject r = ok(arr.length() == 0 ? "Không có ảnh nào." : arr.length() + " ảnh mới nhất (dùng send_photo với id để gửi về máy tính).");
        r.put("data", arr);
        return r;
    }

    private JSONObject sendPhoto(long id) throws Exception {
        if (!hasPhotoPermission()) return fail("Chưa cho PAOS xem ảnh: mở app AI Team → Điện thoại → Cho xem ảnh.");
        if (id < 0) return fail("Thiếu id ảnh (chạy 'photos' trước).");
        Uri uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
        BitmapFactory.Options opt = new BitmapFactory.Options();
        opt.inJustDecodeBounds = true;
        try (InputStream is = getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(is, null, opt); }
        int sample = 1;
        while (Math.max(opt.outWidth, opt.outHeight) / sample > 3200) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        Bitmap bmp;
        try (InputStream is = getContentResolver().openInputStream(uri)) { bmp = BitmapFactory.decodeStream(is, null, o2); }
        if (bmp == null) return fail("Không đọc được ảnh này.");
        JSONObject r = ok("Đã gửi ảnh về máy tính.");
        r.put("imageBase64", Base64.encodeToString(toJpeg(bmp, 1600), Base64.NO_WRAP));
        r.put("fileName", "anh-dien-thoai-" + id);
        return r;
    }

    // ---------- hỏi sếp trước khi bấm nút nhạy cảm ----------
    private boolean askUser(String title, String text) {
        String id = Long.toString(System.nanoTime(), 36);
        CountDownLatch latch = new CountDownLatch(1);
        asks.put(id, latch);
        int notiId = 9300 + (int) (Math.random() * 600);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Intent yes = new Intent(this, ConfirmReceiver.class).setAction(ACTION_CONFIRM).putExtra("id", id).putExtra("ok", true).putExtra("noti", notiId);
        Intent no = new Intent(this, ConfirmReceiver.class).setAction(ACTION_CONFIRM).putExtra("id", id).putExtra("ok", false).putExtra("noti", notiId);
        PendingIntent yesPi = PendingIntent.getBroadcast(this, notiId * 2, yes, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent noPi = PendingIntent.getBroadcast(this, notiId * 2 + 1, no, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? new Notification.Builder(this, CH_ASK) : new Notification.Builder(this);
        b.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setDeleteIntent(noPi)
                .setPriority(Notification.PRIORITY_HIGH)
                .setDefaults(Notification.DEFAULT_ALL);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            b.addAction(new Notification.Action.Builder(null, "Cho phép", yesPi).build());
            b.addAction(new Notification.Action.Builder(null, "Không", noPi).build());
        }
        nm.notify(notiId, b.build());
        boolean ok = false;
        try {
            if (latch.await(60, TimeUnit.SECONDS)) ok = Boolean.TRUE.equals(answers.get(id));
        } catch (InterruptedException ignored) { }
        asks.remove(id);
        answers.remove(id);
        nm.cancel(notiId);
        return ok;
    }

    public static class ConfirmReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context ctx, Intent i) {
            String id = i.getStringExtra("id");
            if (id == null) return;
            answers.put(id, i.getBooleanExtra("ok", false));
            CountDownLatch l = asks.get(id);
            if (l != null) l.countDown();
            NotificationManager nm = (NotificationManager) ctx.getSystemService(NOTIFICATION_SERVICE);
            nm.cancel(i.getIntExtra("noti", 0));
        }
    }

    public static class BootReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context ctx, Intent i) {
            if (WidgetApiClient.prefs(ctx).getBoolean(PREF_ON, false)) {
                try { start(ctx); } catch (Exception ignored) { }
            }
        }
    }

    // ---------- tiện ích ----------
    static JSONObject ok(String text) {
        JSONObject o = new JSONObject();
        try { o.put("ok", true); o.put("text", text); } catch (Exception ignored) { }
        return o;
    }

    static JSONObject fail(String err) {
        JSONObject o = new JSONObject();
        try { o.put("ok", false); o.put("error", err); } catch (Exception ignored) { }
        return o;
    }

    public static String fold(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    static String cut(String s, int max) { return s.length() > max ? s.substring(0, max) + "…" : s; }

    public static byte[] toJpeg(Bitmap bmp, int maxSide) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        float k = Math.min(1f, (float) maxSide / Math.max(w, h));
        Bitmap b = k < 1f ? Bitmap.createScaledBitmap(bmp, Math.round(w * k), Math.round(h * k), true) : bmp;
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 82, bos);
        return bos.toByteArray();
    }

    private static String readAll(InputStream is) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }

    private static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) { } }
}
