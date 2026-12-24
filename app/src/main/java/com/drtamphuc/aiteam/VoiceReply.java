package com.drtamphuc.aiteam;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;

/** Đọc to câu trả lời của AI Team bằng giọng tiếng Việt của Android (sau khi sếp nói lệnh từ widget). */
final class VoiceReply {
    private static TextToSpeech tts;

    static String plain(String md) {
        String s = md == null ? "" : com.drtamphuc.aiteam.os.ui.LoiNoi.ngatDong(md);
        s = s.replaceAll("```[\\s\\S]*?```", " ");
        s = s.replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1");
        s = s.replaceAll("[#*_`>|]+", " ");
        s = s.replaceAll("(?m)^\\s*[-•]\\s+", "");
        s = s.replaceAll("[\\t ]+", " ").replaceAll("\\n{2,}", "\n").trim();
        s = com.drtamphuc.aiteam.os.ui.LoiNoi.doc(s);
        if (s.length() > 600) {
            int cut = s.lastIndexOf('.', 600);
            s = s.substring(0, cut > 200 ? cut + 1 : 600) + " Chi tiết xem trong thông báo.";
        }
        return s;
    }

    static void speak(Context ctx, String text) {
        final String say = plain(text);
        if (say.isEmpty()) return;
        final Context app = ctx.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
                final TextToSpeech[] ref = new TextToSpeech[1];
                ref[0] = new TextToSpeech(app, status -> {
                    TextToSpeech t = ref[0];
                    if (status != TextToSpeech.SUCCESS || t == null) return;
                    try { t.setLanguage(new Locale("vi", "VN")); } catch (Exception ignored) { }
                    t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String id) { }
                        @Override public void onDone(String id) { shut(t); }
                        @Override public void onError(String id) { shut(t); }
                    });
                    t.speak(say, TextToSpeech.QUEUE_FLUSH, new Bundle(), "aiteam-reply");
                });
                tts = ref[0];
            } catch (Exception ignored) { }
        });
    }

    private static void shut(TextToSpeech t) {
        new Handler(Looper.getMainLooper()).post(() -> {
            try { t.shutdown(); } catch (Exception ignored) { }
            if (tts == t) tts = null;
        });
    }
}
