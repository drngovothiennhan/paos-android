package com.drtamphuc.aiteam;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Đọc & quản lý thông báo (đặc biệt Facebook, TikTok, Zalo, Messenger, Instagram, YouTube, Telegram):
 * - Lưu bộ đệm cục bộ (SharedPreferences) để Widget màn hình chính hiển thị tức thì và ổn định kể cả khi đổi tiến trình.
 * - Đồng bộ ngầm lên máy chủ AI Team (/api/phone/social) để AI tóm tắt và phân loại cho sếp.
 */
public class NotifListener extends NotificationListenerService {
    private static volatile NotifListener instance;
    private static final ArrayDeque<JSONObject> recent = new ArrayDeque<>();
    private static final String PREF_SOCIAL = "social_notifs_json";
    private static final String PREF_SOCIAL_READ_TS = "social_read_ts";
    private static final String PREF_HUB = "paos_notif_hub";
    private static final String KEY_GOM_DOC_QUYEN = "gom_doc_quyen";
    private static final ExecutorService syncExec = Executors.newSingleThreadExecutor();
    private static volatile long lastPushMs = 0L;
    // Nút "Trả lời" của từng thông báo (Messenger, WhatsApp, Telegram… có sẵn): dùng để trả lời ngay trong bóng chat.
    private static final Map<String, Notification.Action> replyActions = new java.util.LinkedHashMap<>();

    public static boolean isOn() { return instance != null; }

    /** Chế độ Gom thông báo độc quyền vào PAOS: nhận mọi thông báo app ngoài rồi ẩn bản gốc khỏi thanh trạng thái. */
    public static boolean gomDocQuyen(Context ctx) {
        if (ctx == null) return false;
        return ctx.getApplicationContext().getSharedPreferences(PREF_HUB, Context.MODE_PRIVATE).getBoolean(KEY_GOM_DOC_QUYEN, false);
    }

    public static void datGomDocQuyen(Context ctx, boolean bat) {
        if (ctx == null) return;
        ctx.getApplicationContext().getSharedPreferences(PREF_HUB, Context.MODE_PRIVATE).edit().putBoolean(KEY_GOM_DOC_QUYEN, bat).apply();
    }

    /** Luật an toàn cứng (thuần để kiểm thử): KHÔNG BAO GIỜ ẩn cuộc gọi, báo thức, thông báo đang chạy hoặc app hệ thống. */
    public static boolean nenAnThongBaoGoc(String pkg, String category, boolean ongoing, boolean clearable, String selfPkg) {
        if (pkg == null || pkg.isEmpty() || pkg.equals(selfPkg)) return false;
        if (ongoing || !clearable) return false;
        if ("android".equals(pkg) || "com.android.systemui".equals(pkg) || "com.android.phone".equals(pkg)
                || "com.android.dialer".equals(pkg) || "com.google.android.dialer".equals(pkg)
                || "com.android.incallui".equals(pkg) || "com.miui.securitycenter".equals(pkg)
                || "com.android.deskclock".equals(pkg) || "com.google.android.deskclock".equals(pkg)) {
            return false;
        }
        if (category != null) {
            if (Notification.CATEGORY_CALL.equals(category) || Notification.CATEGORY_ALARM.equals(category)
                    || Notification.CATEGORY_NAVIGATION.equals(category) || Notification.CATEGORY_TRANSPORT.equals(category)
                    || Notification.CATEGORY_PROGRESS.equals(category) || Notification.CATEGORY_SERVICE.equals(category)
                    || Notification.CATEGORY_SYSTEM.equals(category)) {
                return false;
            }
        }
        return true;
    }

    /** Gỡ một thông báo khỏi thanh trạng thái điện thoại (dùng khi sếp bấm Xóa trong bóng chat). */
    public static void xoaTrenMay(String key) {
        NotifListener self = instance;
        if (key == null || key.isEmpty()) return;
        synchronized (replyActions) { replyActions.remove(key); }
        if (self == null) return;
        try { self.cancelNotification(key); } catch (Exception ignored) { }
    }

    /** Thông báo này có nút trả lời trực tiếp không (tuỳ app và từng loại tin). */
    public static boolean coTraLoi(String key) {
        synchronized (replyActions) { return replyActions.containsKey(key); }
    }

    /** Gửi câu trả lời qua nút "Trả lời" của thông báo. false nếu app không hỗ trợ hoặc gửi lỗi. */
    public static boolean traLoi(Context ctx, String key, String text) {
        Notification.Action a;
        synchronized (replyActions) { a = replyActions.get(key); }
        if (a == null || a.actionIntent == null || text == null || text.trim().isEmpty()) return false;
        try {
            android.app.RemoteInput[] ris = a.getRemoteInputs();
            if (ris == null || ris.length == 0) return false;
            android.os.Bundle kq = new android.os.Bundle();
            for (android.app.RemoteInput r : ris) kq.putCharSequence(r.getResultKey(), text);
            android.content.Intent fill = new android.content.Intent();
            android.app.RemoteInput.addResultsToIntent(ris, fill, kq);
            a.actionIntent.send(ctx.getApplicationContext(), 0, fill);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void luuNutTraLoi(StatusBarNotification sbn) {
        try {
            List<Notification.Action> acts = new ArrayList<>();
            if (sbn.getNotification().actions != null) acts.addAll(java.util.Arrays.asList(sbn.getNotification().actions));
            // Có app chỉ khai nút trả lời cho đồng hồ, không hiện trên thông báo điện thoại.
            acts.addAll(new Notification.WearableExtender(sbn.getNotification()).getActions());
            for (Notification.Action a : acts) {
                android.app.RemoteInput[] ris = a.getRemoteInputs();
                if (ris == null || a.actionIntent == null) continue;
                boolean tuDo = false;
                for (android.app.RemoteInput r : ris) if (r.getAllowFreeFormInput()) tuDo = true;
                if (!tuDo) continue;
                synchronized (replyActions) {
                    replyActions.remove(sbn.getKey()); // đưa về cuối: đầy thì bỏ tin cũ nhất
                    replyActions.put(sbn.getKey(), a);
                    if (replyActions.size() > 80) replyActions.remove(replyActions.keySet().iterator().next());
                }
                return;
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onListenerConnected() {
        instance = this;
        WidgetLive.start(getApplicationContext());
        try {
            StatusBarNotification[] act = getActiveNotifications();
            if (act != null) {
                for (StatusBarNotification s : act) {
                    JSONObject o = toJson(s);
                    ghiCham(s);
                    if (o != null) { addRecent(o); luuNutTraLoi(s); }
                }
                persistAndBroadcast(getApplicationContext(), true);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onListenerDisconnected() { instance = null; }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        // KHÔNG xoá nút trả lời ở đây: "Gom thông báo độc quyền" tự ẩn thông báo gốc ngay khi tin tới, xoá theo thì bóng chat
        // mất luôn đường trả lời (lỗi 22/12: Zalo phải chép rồi mở app dán). Nút vẫn gửi được sau khi thông báo bị ẩn.
    }

    /** Chấm báo tin trên biểu tượng: chỉ tính tin gạt đi được, không tính nhạc, tải tệp, dịch vụ chạy nền hay thẻ gộp. */
    private void ghiCham(StatusBarNotification s) {
        Notification n = s.getNotification();
        boolean tin = s.isClearable() && !s.isOngoing() && n != null && (n.flags & Notification.FLAG_GROUP_SUMMARY) == 0
                && !Notification.CATEGORY_TRANSPORT.equals(n.category) && !Notification.CATEGORY_PROGRESS.equals(n.category);
        com.drtamphuc.aiteam.os.launcher.ChamTin.den(s.getKey(), s.getPackageName(), tin);
    }

    /** Sếp đã đọc bên app gốc (Zalo, Messenger…) hoặc gạt thông báo đi: tính là đã xem, để số đếm trên widget giảm. */
    @Override
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap ranking, int reason) {
        onNotificationRemoved(sbn);
        com.drtamphuc.aiteam.os.launcher.ChamTin.di(sbn.getKey(), reason == REASON_LISTENER_CANCEL);
        if (reason != REASON_CLICK && reason != REASON_CANCEL && reason != REASON_CANCEL_ALL && reason != REASON_APP_CANCEL && reason != REASON_APP_CANCEL_ALL) return;
        for (JSONObject o : cachedSocialList(getApplicationContext())) {
            if (!sbn.getKey().equals(o.optString("key"))) continue;
            com.drtamphuc.aiteam.os.ui.InboxStore.INSTANCE.markSocialSeen(getApplicationContext(), "s:" + o.optLong("ts", 0L) + ":" + o.optString("title").hashCode());
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        ghiCham(sbn);
        JSONObject o = toJson(sbn);
        if (o == null) return;
        luuNutTraLoi(sbn);
        addRecent(o);
        if (!"other".equals(o.optString("platform", "other"))) {
            persistAndBroadcast(getApplicationContext(), false);
            // Chống trùng: Zalo/Facebook hay đăng lại cùng 1 tin với giờ mới; chỉ báo bóng chat nếu chưa bị ẩn/đã xem và chưa báo gần đây.
            String pkg = o.optString("pkg");
            String title = o.optString("title");
            String text = o.optString("text");
            String dau = com.drtamphuc.aiteam.os.ui.InboxStore.INSTANCE.dau(pkg, title, text);
            boolean daAn = com.drtamphuc.aiteam.os.ui.InboxStore.INSTANCE.hidden(getApplicationContext()).contains(dau);
            if (!daAn && com.drtamphuc.aiteam.os.ThongBaoDedup.choPhepPhat(getApplicationContext(), pkg, title, text)) {
                String goi = pkg.isEmpty() ? "" : "pkg:" + pkg;
                FloatingBubbleService.incoming(getApplicationContext(), platformShort(o.optString("platform")) + " · " + title, text, false, goi);
            }
            if (gomDocQuyen(getApplicationContext()) && nenAnThongBaoGoc(
                    sbn.getPackageName(),
                    sbn.getNotification() != null ? sbn.getNotification().category : null,
                    sbn.isOngoing(),
                    sbn.isClearable(),
                    getPackageName())) {
                try { cancelNotification(sbn.getKey()); } catch (Exception ignored) { }
            }
        } else if (gomDocQuyen(getApplicationContext()) && nenAnThongBaoGoc(
                sbn.getPackageName(),
                sbn.getNotification() != null ? sbn.getNotification().category : null,
                sbn.isOngoing(),
                sbn.isClearable(),
                getPackageName())) {
            // App khác ngoài nhóm mạng xã hội: khi bật Gom độc quyền, vẫn lưu vào PAOS và ẩn bản gốc để chỉ mình PAOS báo.
            persistAndBroadcast(getApplicationContext(), false);
            String pkg = o.optString("pkg");
            String appTen = o.optString("app", pkg);
            String title = o.optString("title");
            String text = o.optString("text");
            if (com.drtamphuc.aiteam.os.ThongBaoDedup.choPhepPhat(getApplicationContext(), pkg, title, text)) {
                FloatingBubbleService.incoming(getApplicationContext(), appTen + " · " + title, text, false, pkg.isEmpty() ? "" : "pkg:" + pkg);
            }
            try { cancelNotification(sbn.getKey()); } catch (Exception ignored) { }
        }
    }

    private static void addRecent(JSONObject o) {
        synchronized (recent) {
            Iterator<JSONObject> it = recent.iterator();
            while (it.hasNext()) if (o.optString("key").equals(it.next().optString("key"))) it.remove();
            recent.addFirst(o);
            while (recent.size() > 60) recent.removeLast();
        }
    }

    public static String detectPlatform(String pkg, String app) {
        String s = ((pkg == null ? "" : pkg) + " " + (app == null ? "" : app)).toLowerCase(Locale.ROOT);
        if (s.contains("facebook.orca") || s.contains("facebook.mlite") || s.contains("messenger")) return "messenger";
        if (s.contains("facebook") || s.contains("com.facebook.")) return "facebook";
        if (s.contains("tiktok") || s.contains("musically") || s.contains("ugc.trill")) return "tiktok";
        if (s.contains("zalo")) return "zalo";
        if (s.contains("instagram") || s.contains("barcelona") || s.contains("threads")) return "instagram";
        if (s.contains("youtube")) return "youtube";
        if (s.contains("telegram")) return "telegram";
        if (s.contains("vn.com.oneuni")) return "truong";
        return "other";
    }

    public static String platformEmoji(String p) {
        if ("facebook".equals(p)) return "📘";
        if ("tiktok".equals(p)) return "🎵";
        if ("zalo".equals(p)) return "💬";
        if ("messenger".equals(p)) return "📨";
        if ("instagram".equals(p)) return "📸";
        if ("youtube".equals(p)) return "▶️";
        if ("telegram".equals(p)) return "✈️";
        if ("truong".equals(p)) return "🎓";
        return "🔔";
    }

    public static String platformShort(String p) {
        if ("facebook".equals(p)) return "FB";
        if ("tiktok".equals(p)) return "TikTok";
        if ("zalo".equals(p)) return "Zalo";
        if ("messenger".equals(p)) return "Mess";
        if ("instagram".equals(p)) return "IG";
        if ("youtube".equals(p)) return "YT";
        if ("telegram".equals(p)) return "TG";
        if ("truong".equals(p)) return "Trường";
        return "MXH";
    }

    private JSONObject toJson(StatusBarNotification sbn) {
        try {
            if (getPackageName().equals(sbn.getPackageName())) return null;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return null;
            if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return null;
            Bundle ex = n.extras;
            if (ex == null) return null;
            CharSequence title = ex.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence text = ex.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (text == null) text = ex.getCharSequence(Notification.EXTRA_TEXT);
            if (title == null && text == null) return null;
            String pkg = sbn.getPackageName();
            // Thông báo hệ thống của app (đang đồng bộ, đang kiểm tra tin, đang tải…) không phải tin thật: bỏ. Đo trên máy 20/12: Messenger "Đang kiểm tra tin nhắn mới".
            if (laThongBaoHeThong(title == null ? "" : title.toString(), text == null ? "" : text.toString()) || Notification.CATEGORY_PROGRESS.equals(n.category) || Notification.CATEGORY_SERVICE.equals(n.category)) return null;
            // Hiến pháp Điều 32-33: thông báo nhạy cảm (OTP, số dư, mật khẩu, định danh, app ngân hàng/ví…) bỏ ngay trên máy, không lưu, không gửi đi, không cho AI đọc
            if (SensitiveGuard.classify(pkg, title == null ? null : title.toString(), text == null ? null : text.toString(), null, false, false, null).sensitive) return null;
            String app = appLabel(pkg);
            String platform = detectPlatform(pkg, app);
            JSONObject o = new JSONObject();
            o.put("key", sbn.getKey());
            o.put("pkg", pkg);
            o.put("app", app);
            o.put("platform", platform);
            o.put("title", title == null ? "" : cut(title.toString().trim(), 90));
            o.put("text", text == null ? "" : cut(text.toString().trim(), 400));
            o.put("time", new SimpleDateFormat("HH:mm", Locale.US).format(new Date(sbn.getPostTime())));
            o.put("ts", sbn.getPostTime());
            return o;
        } catch (Exception e) {
            return null;
        }
    }

    private String appLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return pm.getApplicationLabel(ai).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    static boolean laThongBaoHeThong(String title, String text) {
        String t = (text.isEmpty() ? title : text).trim().toLowerCase(Locale.ROOT);
        return t.matches("^(đang |dang )?(kiểm tra|kiem tra|đồng bộ|dong bo|tải|tai|cập nhật|cap nhat|gửi|gui|kết nối|ket noi|tìm|tim)( tin nhắn| tin| thư| dữ liệu)?( mới)?(\\.{0,3}|…)$")
            || t.matches("^(checking for new messages|syncing|sending|uploading|downloading|connecting|updating)(\\.{0,3}|…)?$");
    }

    private static String cut(String s, int max) { return s.length() > max ? s.substring(0, max) + "…" : s; }

    private static void persistAndBroadcast(final Context ctx, boolean forcePush) {
        JSONArray social = new JSONArray();
        synchronized (recent) {
            List<JSONObject> list = new ArrayList<>(recent);
            list.sort((a, b) -> Long.compare(b.optLong("ts"), a.optLong("ts")));
            for (JSONObject o : list) {
                if ("other".equals(o.optString("platform", "other"))) continue;
                social.put(o);
                if (social.length() >= 30) break;
            }
        }
        try {
            WidgetApiClient.prefs(ctx).edit().putString(PREF_SOCIAL, social.toString()).apply();
        } catch (Exception ignored) {}
        AITeamWidgetProvider.refreshLocalOnly(ctx);

        long now = System.currentTimeMillis();
        if (!forcePush && now - lastPushMs < 5000L) return;
        lastPushMs = now;
        final JSONArray payloadItems = social;
        syncExec.execute(() -> pushSocialToServer(ctx, payloadItems));
    }

    private static void pushSocialToServer(Context ctx, JSONArray items) {
        if (!WidgetApiClient.canCall(ctx) || items.length() == 0) return;
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(WidgetApiClient.getOrigin(ctx) + "/api/phone/social").openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(6000);
            c.setReadTimeout(8000);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("X-Phone-Agent", "1");
            WidgetApiClient.auth(ctx, c);
            JSONObject body = new JSONObject();
            body.put("items", items);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            c.getResponseCode();
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static List<JSONObject> cachedSocialList(Context ctx) {
        List<JSONObject> out = new ArrayList<>();
        long readTs = WidgetApiClient.prefs(ctx).getLong(PREF_SOCIAL_READ_TS, 0L);
        long cutoff = System.currentTimeMillis() - 24L * 3600L * 1000L;
        try {
            String raw = WidgetApiClient.prefs(ctx).getString(PREF_SOCIAL, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                long ts = o.optLong("ts", 0L);
                if (ts > 0 && ts < cutoff) continue;
                if (ts > 0 && ts <= readTs) continue;
                out.add(o);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static void markAllSocialRead(Context ctx) {
        WidgetApiClient.prefs(ctx).edit().putLong(PREF_SOCIAL_READ_TS, System.currentTimeMillis()).apply();
        AITeamWidgetProvider.refreshLocalOnly(ctx);
    }

    public static String socialBannerLine(Context ctx) {
        if (!isOn()) return "🔔 MXH: Chạm để bật Quyền đọc thông báo";
        List<JSONObject> list = cachedSocialList(ctx);
        if (list.isEmpty()) return "🔔 MXH: Chưa có tin mới (FB · TikTok · Zalo · Mess)";
        Map<String, Integer> counts = new HashMap<>();
        String[] order = { "truong", "facebook", "tiktok", "zalo", "messenger", "instagram", "youtube", "telegram" };
        for (JSONObject o : list) {
            String p = o.optString("platform", "other");
            counts.put(p, (counts.containsKey(p) ? counts.get(p) : 0) + 1);
        }
        StringBuilder sb = new StringBuilder();
        for (String p : order) {
            Integer c = counts.get(p);
            if (c != null && c > 0) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(platformEmoji(p)).append(' ').append(platformShort(p)).append(' ').append(c);
            }
        }
        return sb.length() > 0 ? sb.toString() : ("🔔 MXH (" + list.size() + " mới)");
    }

    public static String socialDigestLines(Context ctx, int maxLines) {
        if (!isOn()) {
            return "Chưa cấp quyền đọc thông báo. Chạm vào đây để bật PAOS quản lý Facebook, TikTok, Zalo, Messenger.";
        }
        List<JSONObject> list = cachedSocialList(ctx);
        if (list.isEmpty()) {
            return "Mọi kênh Facebook, TikTok, Zalo, Messenger đang yên ắng. PAOS sẽ tự gom và lọc tin mới tại đây.";
        }
        StringBuilder sb = new StringBuilder();
        int n = Math.min(maxLines, list.size());
        for (int i = 0; i < n; i++) {
            JSONObject o = list.get(i);
            if (i > 0) sb.append('\n');
            String p = o.optString("platform", "other");
            String title = o.optString("title", "").trim();
            String text = o.optString("text", "").trim();
            String tm = o.optString("time", "");
            sb.append(platformEmoji(p)).append(' ');
            if (!tm.isEmpty()) sb.append(tm).append(' ');
            if (!title.isEmpty()) sb.append(title).append(": ");
            sb.append(cut(text, 68));
        }
        if (list.size() > n) {
            sb.append("\n+ ").append(list.size() - n).append(" thông báo khác · bấm ✨ Tóm tắt");
        }
        return sb.toString();
    }

    public static String buildSummarizePrompt(Context ctx) {
        List<JSONObject> list = cachedSocialList(ctx);
        if (list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("Tóm tắt ngắn gọn các thông báo mạng xã hội vừa nhận trên điện thoại (xếp tin quan trọng cần phản hồi lên đầu, tối đa 6 dòng):\n");
        int n = Math.min(18, list.size());
        for (int i = 0; i < n; i++) {
            JSONObject o = list.get(i);
            sb.append("- [").append(platformShort(o.optString("platform"))).append(' ').append(o.optString("time")).append("] ")
                    .append(o.optString("title")).append(": ").append(cut(o.optString("text"), 140)).append('\n');
        }
        return sb.toString();
    }

    /** Thông báo gần đây, mới nhất trước. Gộp cả thông báo đang hiện trên thanh trạng thái. */
    public static JSONArray latest(int limit) {
        NotifListener self = instance;
        if (self != null) {
            try {
                StatusBarNotification[] act = self.getActiveNotifications();
                if (act != null) for (StatusBarNotification s : act) {
                    JSONObject o = self.toJson(s);
                    if (o == null) continue;
                    synchronized (recent) {
                        boolean have = false;
                        for (JSONObject r : recent) if (r.optString("key").equals(o.optString("key"))) { have = true; break; }
                        if (!have) recent.add(o);
                    }
                }
            } catch (Exception ignored) { }
        }
        JSONArray out = new JSONArray();
        synchronized (recent) {
            List<JSONObject> list = new ArrayList<>(recent);
            list.sort((a, b) -> Long.compare(b.optLong("ts"), a.optLong("ts")));
            for (JSONObject o : list) {
                if (out.length() >= limit) break;
                JSONObject c = new JSONObject();
                try {
                    c.put("key", o.optString("key"));
                    c.put("pkg", o.optString("pkg"));
                    c.put("platform", o.optString("platform"));
                    c.put("app", o.optString("app"));
                    c.put("title", o.optString("title"));
                    c.put("text", o.optString("text"));
                    c.put("time", o.optString("time"));
                    c.put("ts", o.optLong("ts"));
                } catch (Exception ignored) { }
                out.put(c);
            }
        }
        return out;
    }
}
