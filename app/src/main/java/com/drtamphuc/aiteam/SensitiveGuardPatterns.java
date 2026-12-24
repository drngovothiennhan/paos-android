// TẬP TIN SINH TỰ ĐỘNG từ luat/nhay-cam.js bằng luat/tao-java-nhay-cam.js — KHÔNG sửa tay.
package com.drtamphuc.aiteam;

/** Bộ mẫu nhận diện app/màn hình/thông báo nhạy cảm (cùng nguồn với máy chủ). So khớp trên chữ đã bỏ dấu, viết thường. */
final class SensitiveGuardPatterns {
    private SensitiveGuardPatterns() {}

    /** Lớp 1: theo tên gói ứng dụng. */
    static final String[] PACKAGE_PATTERNS = {
        "vcb|vietcombank|vietinbank|bidv|agribank|techcombank|mbbank|mbmobile|acb|vpbank|tpb|sacombank|hdbank|ocb|msb|shb|seabank|eximbank|lienviet|vib|scb|abbank|namabank|bacabank|pvcom|vikki|cake\\b|timo|ubank",
        "momo|zalopay|vnpay|viettelmoney|shopeepay|payoo|moca|airpay|paypal|wise|binance|okx|bybit|coinbase|trustwallet|metamask|phantom",
        "ssi|vndirect|vps|hsc|tcbs|mirae|fpts|vietstock|stockbook|tradingview",
        "authenticator|authy|otp|2fa|keepass|bitwarden|lastpass|1password|dashlane|passwordmanager|smartotp|vneid|dichvucong|bhxh|vssid|etax|thuedientu",
        "health|suckhoe|medical|benhvien|hospital|ehr|emr|clinic|vinmec",
        "ekyc|identity|cccd|citizen|passport|banking|bank\\b|wallet|payment|finance|loan|credit|insurance|baohiem"
    };

    /** Lớp 2: theo nội dung chữ. {tên nhóm, biểu thức}. Hai nhóm "otp" và "mat-khau-pin" luôn chặn, kể cả app đã được sếp cho phép. */
    static final String[][] CONTENT_PATTERNS = {
        {"otp", "\\b(otp|ma otp|ma xac thuc|ma xac minh|ma kich hoat|verification code|one[- ]time (code|password)|ma bao mat|ma smart ?otp|ma giao dich)\\b"},
        {"mat-khau-pin", "\\b(mat khau|password|passcode|ma pin|nhap pin|pin\\b|mat ma|ma truy cap|sinh trac|van tay|khuon mat|face id|touch id)\\b"},
        {"tai-chinh", "\\b(so du|so tai khoan|stk\\b|chuyen khoan|chuyen tien|nhan tien|ghi no|ghi co|sao ke|han muc the|cvv|cvc|so the|the tin dung|the ghi no|giao dich\\b.*\\b(vnd|d\\b)|\\d[\\d.,]*\\s?(vnd|\u0111|dong)\\b)"},
        {"dinh-danh", "\\b(cccd|can cuoc cong dan|cmnd|so dinh danh|ho chieu|ma so thue|so bhxh|bao hiem xa hoi|xac thuc danh tinh|ekyc|chup (mat truoc|mat sau)|anh chan dung)\\b"},
        {"dang-nhap", "\\b(dang nhap ngan hang|xac thuc giao dich|xac nhan giao dich|ban co chac chan chuyen|quen mat khau)\\b"}
    };
}
