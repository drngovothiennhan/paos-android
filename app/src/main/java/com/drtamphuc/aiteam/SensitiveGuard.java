package com.drtamphuc.aiteam;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Chặn nhạy cảm (Hiến pháp Điều 32-33): bất kỳ ứng dụng, màn hình hoặc thông báo nào có dấu hiệu nhạy cảm
 * (ngân hàng, ví, chứng khoán, quản lý mật khẩu, xác thực 2 lớp, định danh, sức khoẻ; OTP, mật khẩu/PIN, số dư/số thẻ, CCCD; ô mật khẩu)
 * thì AI Team ngừng đọc, ngừng điều khiển, ngừng chuyển tiếp. Mặc định ĐÓNG (thấy dấu hiệu là chặn).
 * Thuần Java, không phụ thuộc Android để kiểm thử được trên máy tính.
 */
public final class SensitiveGuard {
    private SensitiveGuard() {}

    public static final class Result {
        public final boolean sensitive;
        public final String layer;
        public final String reason;
        Result(boolean s, String l, String r) { sensitive = s; layer = l; reason = r; }
        public String message() {
            return "ĐÃ TẠM NGƯNG: đang ở ứng dụng hoặc màn hình nhạy cảm (" + reason + "). PAOS không đọc, không bấm, không gõ, không chụp. "
                    + "Bạn tự làm việc này; thoát khỏi màn hình đó thì PAOS làm việc lại bình thường.";
        }
    }

    private static final Result OK = new Result(false, "", "");
    private static final Pattern[] PKG = new Pattern[SensitiveGuardPatterns.PACKAGE_PATTERNS.length];
    private static final Pattern[] CONTENT = new Pattern[SensitiveGuardPatterns.CONTENT_PATTERNS.length];
    private static final String[] CONTENT_NAME = new String[SensitiveGuardPatterns.CONTENT_PATTERNS.length];
    static {
        for (int i = 0; i < PKG.length; i++) PKG[i] = Pattern.compile(SensitiveGuardPatterns.PACKAGE_PATTERNS[i]);
        for (int i = 0; i < CONTENT.length; i++) {
            CONTENT_NAME[i] = SensitiveGuardPatterns.CONTENT_PATTERNS[i][0];
            CONTENT[i] = Pattern.compile(SensitiveGuardPatterns.CONTENT_PATTERNS[i][1]);
        }
    }

    /** Bỏ dấu tiếng Việt, đ→d, chữ thường. */
    public static String fold(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.replace('đ', 'd').replace('Đ', 'd').toLowerCase(Locale.ROOT);
    }

    /** Chỉ theo tên gói (nhanh, dùng trước mỗi thao tác điều khiển). */
    public static Result byPackage(String pkg, Set<String> userAllow) {
        String p = fold(pkg);
        if (p.isEmpty()) return OK;
        if (userAllow != null) for (String a : userAllow) if (fold(a).equals(p)) return OK;
        for (Pattern r : PKG) if (r.matcher(p).find()) return new Result(true, "goi", "ứng dụng nhạy cảm");
        return OK;
    }

    /**
     * Đầy đủ: cấu trúc (ô mật khẩu, cửa sổ cấm chụp), nội dung chữ, tên gói.
     * OTP / mật khẩu / PIN và ô mật khẩu luôn chặn, KHÔNG ai được cho phép.
     */
    public static Result classify(String pkg, String title, String text, String screenText, boolean hasPasswordField, boolean flagSecure, Set<String> userAllow) {
        if (hasPasswordField) return new Result(true, "cau-truc", "có ô mật khẩu");
        if (flagSecure) return new Result(true, "cau-truc", "cửa sổ cấm chụp màn hình");
        StringBuilder sb = new StringBuilder();
        if (title != null) sb.append(title).append(" \n ");
        if (text != null) sb.append(text).append(" \n ");
        if (screenText != null) sb.append(screenText);
        String content = fold(sb.toString());
        for (int i = 0; i < CONTENT.length; i++) {
            String name = CONTENT_NAME[i];
            if (("otp".equals(name) || "mat-khau-pin".equals(name)) && CONTENT[i].matcher(content).find()) return new Result(true, "noi-dung", name);
        }
        Result byPkg = byPackage(pkg, userAllow);
        if (byPkg.sensitive) return byPkg;
        boolean allowed = false;
        if (userAllow != null) { String p = fold(pkg); for (String a : userAllow) if (fold(a).equals(p)) allowed = true; }
        if (!allowed) {
            for (int i = 0; i < CONTENT.length; i++) if (CONTENT[i].matcher(content).find()) return new Result(true, "noi-dung", CONTENT_NAME[i]);
        }
        return OK;
    }
}
