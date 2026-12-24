# Cầu nối JavaScript và lớp do hệ thống gọi theo tên phải giữ nguyên.
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
-keep class com.drtamphuc.aiteam.** { *; }
-dontwarn org.json.**

# AI chạy trên máy: thư viện LiteRT-LM không kèm luật giữ lớp, mã máy (JNI) gọi lớp Java theo tên.
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn com.google.ai.edge.**

# Toàn bộ ML Kit (Quét chữ Vision OCR + Common + GenAI Nano) & bộ nạp ComponentRegistrar qua reflection
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.odml.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep @com.google.android.gms.common.annotation.KeepName class *
-keepclassmembers class * { @com.google.android.gms.common.annotation.KeepName *; }
-keepnames class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.odml.**

# WorkManager tạo InputMerger bằng reflection (hàm dựng không tham số). R8 chế độ đầy đủ xoá mất hàm dựng
# → mọi việc một lần (gửi ngay, nhắc hẹn giờ, khép ngày) hỏng "Could not create Input Merger" (thấy thật trên máy, 2.33.2).
-keep class * extends androidx.work.InputMerger { public <init>(); }
-keep class androidx.work.OverwritingInputMerger { public <init>(); }
-keep class androidx.work.ArrayCreatingInputMerger { public <init>(); }
