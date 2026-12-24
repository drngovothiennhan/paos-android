package com.drtamphuc.aiteam;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class WidgetApiClient {
    private static final String PREFS = "aiteam_prefs";
    private static final String DEFAULT_ORIGIN = "https://ai.drtamphuc.com";

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void savePair(Context ctx, String token, String origin) {
        SharedPreferences.Editor ed = prefs(ctx).edit();
        if (token != null && !token.isEmpty()) ed.putString("token", token);
        if (origin != null && !origin.isEmpty()) ed.putString("origin", origin);
        ed.apply();
    }

    public static String getOrigin(Context ctx) {
        String o = prefs(ctx).getString("origin", DEFAULT_ORIGIN);
        return (o == null || o.isEmpty()) ? DEFAULT_ORIGIN : o.replaceAll("/+$", "");
    }

    public static String getToken(Context ctx) {
        return prefs(ctx).getString("token", "");
    }

    /** Đã đăng nhập app (phiên riêng) hoặc đã ghép đôi kiểu cũ. */
    public static boolean canCall(Context ctx) {
        String t = getToken(ctx);
        return (t != null && !t.isEmpty()) || !PhoneAgentService.sessionCookie(ctx).isEmpty();
    }

    /** Gắn mã ghép đôi (nếu có) và phiên đăng nhập cho mọi lệnh gọi máy chủ từ widget. */
    public static void auth(Context ctx, HttpURLConnection c) {
        String t = getToken(ctx);
        if (t != null && !t.isEmpty()) c.setRequestProperty("X-Widget-Token", t);
        String ck = PhoneAgentService.sessionCookie(ctx);
        if (!ck.isEmpty()) c.setRequestProperty("Cookie", ck);
        c.setRequestProperty("X-AI-Team", "1");
        try { c.setRequestProperty("X-Device-Id", PhoneAgentService.deviceId(ctx)); } catch (Exception ignored) { }
    }

    public static JSONObject fetchSummaryJson(Context ctx) {
        if (!canCall(ctx)) return null;
        HttpURLConnection conn = null;
        try {
            URL url = new URL(getOrigin(ctx) + "/api/widget/summary");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(6000);
            auth(ctx, conn);
            conn.setRequestProperty("Accept", "application/json");
            if (conn.getResponseCode() != 200) return null;
            return new JSONObject(readAll(conn.getInputStream()));
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static String fetchSummaryLine(Context ctx) {
        if (!canCall(ctx)) {
            return prefs(ctx).getString("cached_summary", "Mở app PAOS và đăng nhập một lần để widget hoạt động.");
        }
        try {
            JSONObject obj = fetchSummaryJson(ctx);
            if (obj == null) {
                return prefs(ctx).getString("cached_summary", "PAOS sẵn sàng · Chạm Nói lệnh hoặc Nhớ 00:00 để thao tác nhanh.");
            }
            String lead = obj.optString("leadName", "Claude");
            int ready = obj.optInt("readyCount", 5);
            int total = obj.optInt("totalAgents", 5);
            int leadPct = obj.optInt("leadEnergyPct", 100);
            String energyLine = "⚡ " + lead + " " + leadPct + "% · " + ready + "/" + total + " AI · ⟳ " + obj.optString("hm", "");
            SharedPreferences.Editor ed = prefs(ctx).edit().putString("cached_energy", energyLine);
            ed.putString("cached_payload", obj.toString());

            // Hôm nay: tiết khí + câu dưỡng sinh
            JSONObject tk = obj.optJSONObject("tietKhi");
            if (tk != null) {
                ed.putString("cached_today", "🌿 Tiết " + tk.optString("name") + " (ngày " + tk.optInt("dayIn", 1) + ") · " + tk.optString("tip"));
            }
            // Mail chưa đọc
            JSONObject mail = obj.optJSONObject("mail");
            String mailChip = "📬 Chưa nối mail";
            if (mail != null && !mail.optBoolean("none", false)) {
                if (!mail.optString("error", "").isEmpty()) mailChip = "📬 Lỗi đọc mail";
                else if (mail.optBoolean("ready", false)) {
                    int un = mail.optInt("unread", 0), imp = mail.optInt("importantCount", 0);
                    mailChip = un == 0 ? "📬 Hộp thư sạch" : ("📬 " + un + " thư" + (imp > 0 ? " · " + imp + " đáng xem" : ""));
                } else mailChip = "📬 Đang đọc mail…";
            }
            ed.putString("cached_mail", mailChip);
            ed.putInt("cached_outbox", obj.optInt("outbox", 0));
            ed.apply();

            StringBuilder sb = new StringBuilder();
            JSONArray up = obj.optJSONArray("upcoming");
            if (up != null && up.length() > 0) {
                JSONObject s0 = up.getJSONObject(0);
                sb.append("⏰ ").append(s0.optString("time")).append(" · ").append(s0.optString("text"));
                if (up.length() > 1) sb.append(" (+").append(up.length() - 1).append(")");
            } else {
                JSONArray scheds = obj.optJSONArray("schedules");
                if (scheds != null && scheds.length() > 0) sb.append("✓ Đã xong lịch nhắc hôm nay");
            }
            JSONArray running = obj.optJSONArray("running");
            if (running != null && running.length() > 0) {
                JSONObject j0 = running.getJSONObject(0);
                if (sb.length() > 0) sb.append("\n");
                sb.append("⚙️ ").append(j0.optString("agent", "AI")).append(": ").append(j0.optString("cmd"));
                if (!j0.isNull("pct")) sb.append(" · ").append(j0.optInt("pct")).append("%");
                if (running.length() > 1) sb.append(" (+").append(running.length() - 1).append(" việc)");
            }
            JSONArray daily = obj.optJSONArray("daily");
            if (daily != null && daily.length() > 0) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("🧠 00:00: ").append(daily.getJSONObject(0).optString("text"));
                if (daily.length() > 1) sb.append(" (+").append(daily.length() - 1).append(")");
            }
            int water = obj.optInt("water", 0);
            int waterGoal = obj.optInt("waterGoal", 8);
            int scrMin = obj.optInt("screenMin", 0);
            if (sb.length() > 0) sb.append("\n");
            sb.append("💧 ").append(water).append('/').append(waterGoal).append(" cốc · 📱 ").append(scrMin).append("p hôm nay");
            String summary = sb.toString();
            prefs(ctx).edit().putString("cached_summary", summary).apply();
            return summary;
        } catch (Exception e) {
            return prefs(ctx).getString("cached_summary", "PAOS sẵn sàng · Chạm nút bên dưới để ra lệnh hoặc ghi nhớ.");
        }
    }

    public static JSONObject postQuick(Context ctx, String action, String text, String imageBase64) throws Exception {
        if (!canCall(ctx)) {
            throw new IllegalStateException("NO_TOKEN");
        }
        HttpURLConnection conn = null;
        try {
            URL url = new URL(getOrigin(ctx) + "/api/widget/quick");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(50000);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            auth(ctx, conn);

            JSONObject payload = new JSONObject();
            payload.put("action", action);
            payload.put("text", text);
            payload.put("command", text);
            if ("ask".equals(action)) payload.put("waitMs", 42000);
            if ("wait".equals(action)) { payload.put("id", text); payload.put("waitMs", 42000); }
            if (imageBase64 != null && !imageBase64.isEmpty()) {
                payload.put("imageBase64", imageBase64);
            }
            byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
            }
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String resp = readAll(is);
            if (code < 200 || code >= 300) {
                throw new RuntimeException("HTTP " + code + ": " + resp);
            }
            return new JSONObject(resp);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
        }
        return sb.toString().trim();
    }
}
