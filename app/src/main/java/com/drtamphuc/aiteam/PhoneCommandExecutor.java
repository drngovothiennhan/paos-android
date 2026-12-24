package com.drtamphuc.aiteam;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.view.accessibility.AccessibilityNodeInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Bộ phân tích và thực thi lệnh thao tác điện thoại tiếng Việt tự nhiên, dùng chung AIAccessibilityService:
 * - Mở ứng dụng cài trên điện thoại ("Mở Zalo", "Mở Chrome", "Mở YouTube"...)
 * - Thao tác màn hình qua Trợ năng ("Quay lại", "Màn hình chính", "Cuộn xuống", "Cuộn lên", "Bấm ...", "Gõ ...", "Khoá màn hình")
 */
public class PhoneCommandExecutor {
    public static String fold(String s) {
        if (s == null) return "";
        String norm = Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D');
        return norm.toLowerCase(Locale.ROOT).trim();
    }

    public static boolean looksLikePhoneCommand(String raw) {
        String f = fold(raw);
        return f.equals("back") || f.equals("home") || f.equals("recents") || f.equals("notifications")
                || f.equals("lock") || f.equals("scroll_down") || f.equals("scroll_up")
                || f.equals("quay lai") || f.equals("ve man hinh chinh") || f.equals("man hinh chinh")
                || f.equals("da nhiem") || f.equals("mo thong bao") || f.equals("keo thong bao")
                || f.equals("cuon xuong") || f.equals("cuon len") || f.equals("khoa man hinh")
                || f.startsWith("mo ") || f.startsWith("bam ") || f.startsWith("nhan ")
                || f.startsWith("chon ") || f.startsWith("go ") || f.startsWith("nhap ");
    }

    public static String listInstalledAppsJson(Context ctx) {
        try {
            PackageManager pm = ctx.getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN, null);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
            List<JSONObject> items = new ArrayList<>();
            for (ResolveInfo ri : list) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (pkg == null || pkg.equals(ctx.getPackageName())) continue;
                CharSequence lbl = ri.loadLabel(pm);
                String name = lbl != null ? lbl.toString().trim() : pkg;
                if (name.isEmpty()) continue;
                JSONObject o = new JSONObject();
                o.put("name", name);
                o.put("pkg", pkg);
                items.add(o);
            }
            Collections.sort(items, (a, b) -> a.optString("name").compareToIgnoreCase(b.optString("name")));
            JSONArray arr = new JSONArray();
            for (JSONObject o : items) arr.put(o);
            return arr.toString();
        } catch (Exception e) {
            return "[]";
        }
    }

    public static boolean launchPackage(Context ctx, String pkg) {
        try {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String launchByName(Context ctx, String query) {
        String q = fold(query);
        if (q.isEmpty()) return "Thiếu tên ứng dụng cần mở";
        try {
            PackageManager pm = ctx.getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN, null);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
            ResolveInfo exact = null, partial = null;
            for (ResolveInfo ri : list) {
                if (ri.activityInfo == null) continue;
                CharSequence lbl = ri.loadLabel(pm);
                String name = lbl != null ? lbl.toString().trim() : "";
                String fn = fold(name);
                if (fn.equals(q)) { exact = ri; break; }
                if (partial == null && (fn.contains(q) || q.contains(fn))) partial = ri;
            }
            ResolveInfo hit = exact != null ? exact : partial;
            if (hit != null && launchPackage(ctx, hit.activityInfo.packageName)) {
                return "Đã mở " + hit.loadLabel(pm);
            }
            return "Không tìm thấy ứng dụng \"" + query + "\" trên điện thoại";
        } catch (Exception e) {
            return "Không mở được ứng dụng: " + e.getMessage();
        }
    }

    public static String execute(Context ctx, String rawCmd) {
        if (rawCmd == null || rawCmd.trim().isEmpty()) return "Thiếu lệnh thao tác";
        String raw = rawCmd.trim();
        String f = fold(raw);

        if (f.startsWith("mo ") && !f.equals("mo thong bao")) {
            return launchByName(ctx, raw.substring(3).trim());
        }

        AIAccessibilityService svc = AIAccessibilityService.get();
        if (svc == null) {
            return "Chưa bật quyền Trợ năng PAOS (vào tab Thiết bị → Điện thoại → bật Trợ năng)";
        }

        if (f.equals("back") || f.equals("quay lai")) return svc.key("back") ? "Đã quay lại" : "Không thực hiện được";
        if (f.equals("home") || f.equals("man hinh chinh") || f.equals("ve man hinh chinh")) return svc.key("home") ? "Đã về màn hình chính" : "Không thực hiện được";
        if (f.equals("recents") || f.equals("da nhiem")) return svc.key("recents") ? "Đã mở đa nhiệm" : "Không thực hiện được";
        if (f.equals("notifications") || f.equals("mo thong bao") || f.equals("keo thong bao")) return svc.key("notifications") ? "Đã kéo thanh thông báo" : "Không thực hiện được";
        if (f.equals("lock") || f.equals("khoa man hinh")) return svc.key("lock") ? "Đã khoá màn hình" : "Máy chưa hỗ trợ khoá qua Trợ năng";
        // Hiến pháp Điều 33: các thao tác bên dưới (cuộn/bấm/gõ) bị chặn khi đang ở ứng dụng nhạy cảm; back/home/recents/khoá vẫn được để thoát ra
        String guardWhy = svc.guardReason();
        if (guardWhy != null) return guardWhy;
        if (f.equals("scroll_down") || f.equals("cuon xuong")) return svc.scroll(true) ? "Đã cuộn xuống" : "Không cuộn được";
        if (f.equals("scroll_up") || f.equals("cuon len")) return svc.scroll(false) ? "Đã cuộn lên" : "Không cuộn được";
        if (f.startsWith("bam ") || f.startsWith("nhan ") || f.startsWith("chon ")) {
            String target = raw.replaceFirst("^(?i)(bấm|bam|nhấn|nhan|chọn|chon)\\s+", "").trim();
            AccessibilityNodeInfo node = svc.find(-1, target);
            return (node != null && svc.click(node))
                    ? ("Đã bấm \"" + target + "\"")
                    : ("Không thấy nút \"" + target + "\" trên màn hình hiện tại");
        }
        if (f.startsWith("go ") || f.startsWith("nhap ")) {
            String txt = raw.replaceFirst("^(?i)(gõ|go|nhập|nhap)\\s+", "").trim();
            String err = svc.type(-1, txt);
            return err == null ? "Đã nhập chữ vào ô đang chọn" : err;
        }
        return "Lệnh chưa khớp thao tác màn hình chuẩn";
    }
}
