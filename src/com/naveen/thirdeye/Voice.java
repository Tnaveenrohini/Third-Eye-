package com.naveen.thirdeye;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;

/** Keeps listening, sentence after sentence, until stopped. Main thread only. */
final class Voice {
    interface Ear {
        void partial(String s);
        void heard(String s);
        void problem(String s);
    }

    private final Context ctx;
    private final String lang;
    private final Ear ear;
    private final Handler h = new Handler(Looper.getMainLooper());
    private SpeechRecognizer rec;
    private boolean on, paused;
    private int errors;
    private final Runnable again = new Runnable() { public void run() { begin(); } };

    Voice(Context c, String lang, Ear e) { ctx = c; this.lang = lang; ear = e; }

    void start() { on = true; paused = false; begin(); }

    void stop() { on = false; h.removeCallbacks(again); drop(); }

    void pause() { paused = true; h.removeCallbacks(again); if (rec != null) rec.cancel(); }

    void resume() { if (on && paused) { paused = false; retry(150); } }

    private void drop() { if (rec != null) { rec.destroy(); rec = null; } }

    private void retry(long ms) { h.removeCallbacks(again); if (on && !paused) h.postDelayed(again, ms); }

    private void begin() {
        if (!on || paused) return;
        if (rec == null) {
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { ear.problem("ఈ ఫోన్‌లో వాయిస్ గుర్తింపు లేదు. Google యాప్ కావాలి."); return; }
            rec = SpeechRecognizer.createSpeechRecognizer(ctx);
            rec.setRecognitionListener(new L());
        }
        rec.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName()));
    }

    private static String first(Bundle b) {
        ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return l == null || l.isEmpty() || l.get(0) == null ? "" : l.get(0).trim();
    }

    private final class L implements RecognitionListener {
        public void onResults(Bundle b) {
            if (!on || paused) return;
            errors = 0;
            String s = first(b);
            retry(150);
            if (!s.isEmpty()) ear.heard(s);
        }
        public void onPartialResults(Bundle b) {
            String s = first(b);
            if (on && !paused && !s.isEmpty()) ear.partial(s);
        }
        public void onError(int e) {
            if (!on || paused) return;
            if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) { retry(250); return; }
            if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { ear.problem("మైక్రోఫోన్ అనుమతి లేదు."); return; }
            if (e == 12 || e == 13) { ear.problem("ఈ భాషలో వాయిస్ గుర్తింపు ఈ ఫోన్‌లో లేదు."); return; }
            if (++errors > 6) { ear.problem("వాయిస్ పనిచేయడం లేదు (లోపం " + e + ")."); return; }
            drop();
            retry(1000L * errors);
        }
        public void onReadyForSpeech(Bundle b) { }
        public void onBeginningOfSpeech() { }
        public void onRmsChanged(float v) { }
        public void onBufferReceived(byte[] b) { }
        public void onEndOfSpeech() { }
        public void onEvent(int t, Bundle b) { }
    }
}
