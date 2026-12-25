package com.naveen.thirdeye;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AgentService extends AccessibilityService {
    static volatile AgentService live;
    static final int MAX_STEPS = 30, MAX_MOVES = 60;
    private static final int IME_ENTER = 0x01020054; // android.R.id.accessibilityActionImeEnter, Android 11+
    private static final long IDLE_END = 5 * 60000L;
    private static final String LISTENING = "వింటున్నాను… పని చెప్పండి";

    private final Handler main = new Handler(Looper.getMainLooper());
    private Overlay overlay;
    private TextToSpeech tts;
    private volatile boolean ttsReady;
    private volatile Task task;
    private volatile long lastEvent;
    private Voice voice;                       // main thread only
    private volatile boolean session, textMode, typing;
    private long lastHeard;
    private volatile Pending pending;
    private final List<String> earlier = new ArrayList<String>();
    private long earlierAt;

    private static final class Pending {
        final boolean typed;
        final Overlay.Answer answer;
        Pending(boolean t, Overlay.Answer a) { typed = t; answer = a; }
    }

    private SharedPreferences prefs() { return getSharedPreferences("thirdeye", 0); }

    @Override protected void onServiceConnected() {
        live = this;
        overlay = new Overlay(this, new Runnable() { public void run() { if (task != null) stopTask(); else { endSession(); endTyping(); } } },
            new Runnable() { public void run() { typeBox(); } });
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            public void onInit(int s) { ttsReady = s == TextToSpeech.SUCCESS; }
        });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            public void onStart(String id) { }
            public void onDone(String id) { main.postDelayed(unmute, 350); }
            public void onError(String id) { main.postDelayed(unmute, 100); }
        });
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        CharSequence p = e.getPackageName();
        if (p != null && !p.toString().equals(getPackageName())) lastEvent = SystemClock.uptimeMillis();
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || p == null) return;
        // Payment apps can refuse to work while an Accessibility app is on, so step aside.
        if (Safety.moneyPackage(p.toString()) && prefs().getBoolean("autooff", true))
            turnOff("పేమెంట్ యాప్ కోసం Third Eye ఆఫ్ అయ్యింది. తర్వాత Accessibility లో ఆన్ చేయండి.");
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        stopTask();
        endSession();
        endTyping();
        live = null;
        if (overlay != null) overlay.rest(null, 0);
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    void turnOff(String why) {
        stopTask();
        endSession();
        endTyping();
        if (overlay != null) overlay.rest(null, 0);
        Toast.makeText(this, why, Toast.LENGTH_LONG).show();
        live = null;
        disableSelf();
    }

    // ---- Typing from any app ----

    private String idle() { return session ? LISTENING : textMode ? "టైప్ నొక్కి పని రాయండి" : null; }

    boolean typingMode() { return textMode; }

    void startTyping() {
        textMode = true;
        overlay.rest(idle(), 0);
    }

    void endTyping() {
        textMode = false;
        closeBox();
        if (task == null && overlay != null) overlay.rest(idle(), 0);
    }

    private void closeBox() {
        if (!typing) return;
        typing = false;
        overlay.endQuestion();
        if (voice != null) voice.resume();
    }

    /** Opens the box, or closes it when it is already open. */
    private void typeBox() {
        if (task != null) return;
        if (typing) { closeBox(); overlay.rest(idle(), 0); return; }
        typing = true;
        if (voice != null) voice.pause();
        overlay.question("ఏం చేయాలి?", new Overlay.Answer() { public void onAnswer(String t) {
            typing = false;
            if (voice != null) voice.resume();
            startTask(t);
        } });
    }

    // ---- Voice session ----

    boolean listening() { return session; }

    /** Call while the app is on screen: Android lets a microphone session begin only then. */
    boolean startSession() {
        if (session) return true;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("voice", "Third Eye వాయిస్", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "voice").setSmallIcon(R.drawable.ic_fg)
            .setContentTitle("Third Eye వింటోంది").setContentText("ఆపడానికి ఇక్కడ నొక్కండి").setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build();
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(1, n, 128 /* FOREGROUND_SERVICE_TYPE_MICROPHONE */);
            else startForeground(1, n);
        } catch (RuntimeException e) { return false; }
        session = true;
        lastHeard = SystemClock.uptimeMillis();
        voice = new Voice(this, prefs().getString("lang", "te-IN"), new Voice.Ear() {
            public void partial(String s) {
                lastHeard = SystemClock.uptimeMillis();
                if (task != null && pending == null && Commands.isStop(s)) stopTask();
                else if (task == null && !music() && !typing) { overlay.show("“" + s + "”"); overlay.rest(LISTENING, 5000); }
            }
            public void heard(String s) { onHeard(s); }
            public void problem(String s) { endSession(); overlay.show(s); overlay.rest(idle(), 5000); }
        });
        voice.start();
        overlay.show(LISTENING);
        overlay.rest(LISTENING, 0);
        main.postDelayed(idleCheck, 30000);
        return true;
    }

    void endSession() {
        if (!session) return;
        session = false;
        main.removeCallbacks(idleCheck);
        if (voice != null) { voice.stop(); voice = null; }
        stopForeground(true);
        if (task == null) overlay.rest(idle(), 0);
    }

    private final Runnable idleCheck = new Runnable() { public void run() {
        if (!session) return;
        if (task == null && SystemClock.uptimeMillis() - lastHeard > IDLE_END) endSession();
        else main.postDelayed(this, 30000);
    } };

    private final Runnable unmute = new Runnable() { public void run() { if (voice != null && !typing) voice.resume(); } };

    private boolean music() { return ((AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive(); }

    private void onHeard(String s) {
        lastHeard = SystemClock.uptimeMillis();
        boolean music = music(); // a song or video can sound like the owner, so then only "stop" or "Third Eye ..." counts
        Pending p = pending;
        if (p != null) {
            if (Commands.isStop(s)) { stopTask(); return; }
            if (music) return;
            if (p.typed) answer(p, s);
            else if (Commands.isYes(s)) answer(p, "yes");
            else if (Commands.isNo(s)) answer(p, null);
            return;
        }
        if (Commands.isStop(s)) { if (task != null) stopTask(); else overlay.rest(LISTENING, 0); return; }
        if (task != null) return;
        String w = Commands.afterWake(s);
        if (music && w == null) { overlay.rest(LISTENING, 0); return; }
        startTask(w != null ? w : s);
    }

    private void answer(Pending p, String t) { overlay.endQuestion(); p.answer.onAnswer(t); }

    private void speak(String s) {
        if (!ttsReady || !prefs().getBoolean("speak", true)) return;
        boolean telugu = false;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 0x0C00 && s.charAt(i) <= 0x0C7F) telugu = true;
        tts.setLanguage(telugu ? new Locale("te", "IN") : new Locale("en", "IN"));
        main.post(new Runnable() { public void run() {
            if (voice != null) voice.pause(); // so it doesn't hear itself
            main.removeCallbacks(unmute);
            main.postDelayed(unmute, 20000);
        } });
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "thirdeye");
    }

    // ---- Tasks ----

    boolean busy() { return task != null; }

    synchronized void startTask(String command) {
        if (task != null) return;
        overlay.wake();
        task = new Task(command);
        task.start();
    }

    void stopTask() {
        Task t = task;
        if (t != null) t.cancel();
    }

    /** Installed apps that open from the launcher, without bank and payment apps. */
    private Map<String, String> apps() {
        Map<String, String> m = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        for (ResolveInfo r : l) {
            String p = r.activityInfo.packageName;
            if (!p.equals(getPackageName()) && !Safety.blockedPackage(p)) m.put(r.loadLabel(pm).toString(), p);
        }
        return m;
    }

    private static final class Stopped extends Exception { }

    private final class Task extends Thread {
        private final String command;
        private final Ai ai = new Ai();
        private final List<String> history = new ArrayList<String>();
        private volatile boolean stop;
        private String lastTyped = "";
        private String model;

        Task(String c) { super("thirdeye-task"); command = c; }

        void cancel() { stop = true; ai.cancel(); interrupt(); }

        private void check() throws Stopped { if (stop) throw new Stopped(); }

        private void pause(long ms) throws Stopped {
            try { Thread.sleep(ms); } catch (InterruptedException e) { throw new Stopped(); }
            check();
        }

        /** Waits until the screen has been quiet for a moment. */
        private void settle(long least, long most) throws Stopped {
            long t0 = SystemClock.uptimeMillis();
            pause(least);
            while (SystemClock.uptimeMillis() - t0 < most && SystemClock.uptimeMillis() - lastEvent < 350) pause(80);
        }

        @Override public void run() {
            String end;
            try {
                Map<String, String> apps = apps();
                end = quick(apps);
                if (end == null) end = loop(apps);
            }
            catch (Stopped e) { end = "ఆపేశాను."; }
            catch (RuntimeException e) { end = stop ? "ఆపేశాను." : "లోపం వచ్చింది: " + e.getClass().getSimpleName(); }
            pending = null;
            synchronized (earlier) {
                earlier.add(command + " → " + end);
                while (earlier.size() > 4) earlier.remove(0);
                earlierAt = SystemClock.uptimeMillis();
            }
            prefs().edit().putString("last", command + "\n→ " + end).apply();
            MainActivity.remember(prefs(), command);
            overlay.endQuestion();
            overlay.passThrough(false);
            overlay.show(end);
            if (!stop) speak(end);
            overlay.rest(idle(), Math.min(20000, 5000 + end.length() * 40L)); // long answers stay long enough to read
            task = null;
        }

        /** Commands that need no AI. Returns null when the AI should handle the request. */
        private String quick(Map<String, String> apps) throws Stopped {
            Commands.Cmd c = Commands.parse(command);
            if (c == null) return null;
            overlay.show(command);
            if (c.kind.equals("back")) return performGlobalAction(GLOBAL_ACTION_BACK) ? "సరే" : "కుదరలేదు";
            if (c.kind.equals("home")) return performGlobalAction(GLOBAL_ACTION_HOME) ? "సరే" : "కుదరలేదు";
            if (c.kind.equals("recents")) return performGlobalAction(GLOBAL_ACTION_RECENTS) ? "సరే" : "కుదరలేదు";
            if (c.kind.equals("notifications")) return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) ? "సరే" : "కుదరలేదు";
            if (c.kind.equals("screenshot")) return Build.VERSION.SDK_INT >= 28 && performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) ? "సరే" : "కుదరలేదు";
            if (c.kind.equals("scroll")) return scroll(null, c.arg).equals("ok") ? "సరే" : "కుదరలేదు";
            if (c.kind.equals("torch")) return torch(c.arg.equals("on")) ? "సరే" : "టార్చ్ పనిచేయలేదు";
            if (c.kind.equals("volume")) {
                for (int i = 0; i < 3; i++) ((AudioManager) getSystemService(AUDIO_SERVICE)).adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    c.arg.equals("up") ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
                return "సరే";
            }
            if (c.kind.equals("youtube")) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(c.arg)))
                    .setPackage("com.google.android.youtube").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(i); return "YouTube లో వెతికాను"; } catch (ActivityNotFoundException e) { return null; }
            }
            String name = Commands.matchApp(apps.keySet(), c.arg);
            return name != null && openApp(name, apps).equals("ok") ? name + " తెరిచాను" : null;
        }

        private boolean torch(boolean on) {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            try {
                for (String id : cm.getCameraIdList())
                    if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) { cm.setTorchMode(id, on); return true; }
            } catch (Exception e) { return false; }
            return false;
        }

        private String loop(Map<String, String> apps) throws Stopped {
            model = Ai.pick(prefs().getString("model", ""), !Secrets.get(AgentService.this, Secrets.GEMINI).isEmpty(), !Secrets.get(AgentService.this, Secrets.OPENAI).isEmpty());
            if (model == null) return "ఈ పనికి AI కావాలి. Third Eye లో Gemini లేదా OpenAI API key పెట్టండి.";
            String key = Secrets.forModel(AgentService.this, model);
            overlay.show("మొదలు పెడుతున్నాను…");
            if (Screen.read(AgentService.this).pkg.equals(getPackageName())) { performGlobalAction(GLOBAL_ACTION_HOME); settle(700, 2000); }
            int bad = 0, moves = 0, stuck = 0;
            boolean look = false;
            String before = "";
            for (int step = 1; step <= MAX_STEPS; step++) {
                check();
                if (((KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked()) return "ఫోన్ లాక్ అయ్యింది, అందుకే ఆపేశాను.";
                Screen s = Screen.read(AgentService.this);
                String block = blocked(s);
                if (block != null) return block;
                String desc = s.describe();
                stuck = desc.equals(before) ? stuck + 1 : 0;
                before = desc;
                if (stuck >= 5) return "ముందుకు వెళ్లలేకపోతున్నాను, అందుకే ఆపేశాను.";
                if (stuck > 0) history.add("(the screen did not change)");
                String jpeg = null;
                if (Build.VERSION.SDK_INT >= 30 && prefs().getBoolean("shots", true) && (look || stuck > 0 || s.named() < 8)) {
                    try { jpeg = Shot.take(AgentService.this); } catch (InterruptedException e) { throw new Stopped(); }
                }
                JSONObject a;
                try { a = ask(key, prompt(apps, desc, jpeg != null), jpeg); }
                catch (Ai.ApiException e) { return Ai.explain(e, model); }
                catch (IOException e) { check(); return "ఇంటర్నెట్ కనెక్షన్ సమస్య. మళ్ళీ ప్రయత్నించండి."; }
                catch (JSONException e) {
                    if (++bad >= 3) return "AI జవాబు అర్థం కాలేదు. వేరే మోడల్‌తో ప్రయత్నించండి.";
                    history.add("(your last reply was not valid JSON with actions)");
                    continue;
                }
                check();
                look = false;
                JSONArray acts = a.optJSONArray("actions");
                String say = a.optString("say", "");
                if (!say.isEmpty()) overlay.show(step + ". " + say);
                for (int i = 0; i < acts.length() && i < 6; i++) {
                    JSONObject m = acts.optJSONObject(i);
                    if (m == null) break;
                    String act = m.optString("action"), text = m.optString("text", "");
                    if (act.equals("done")) {
                        // "done" straight after a move is a guess: look at the screen once more first.
                        if (i > 0) break;
                        return text.isEmpty() ? "అయిపోయింది." : text;
                    }
                    if (act.equals("fail")) return text.isEmpty() ? "ఈ పని చేయలేకపోయాను." : text;
                    if (++moves > MAX_MOVES) return "చాలా స్టెప్పులు అయ్యాయి, అందుకే ఆపేశాను.";
                    String result = perform(act, m, text, s, apps);
                    history.add(act + (m.optInt("id", 0) > 0 ? " [" + label(s, m.optInt("id")) + "]" : "") + (text.isEmpty() ? "" : " \"" + text + "\"") + " → " + result);
                    boolean ok = result.equals("ok");
                    if (!ok && !act.equals("ask")) look = true;
                    boolean lastOne = i == acts.length() - 1;
                    if (act.equals("open_app")) { settle(1200, 4000); break; }
                    if (lastOne || !ok) { settle(500, 2500); break; }
                    settle(200, 700);
                    Screen now = Screen.read(AgentService.this);
                    if (!now.pkg.equals(s.pkg) || blocked(now) != null) break;
                }
            }
            return MAX_STEPS + " స్టెప్పులు దాటింది, అందుకే ఆపేశాను.";
        }

        private String label(Screen s, int id) {
            Screen.Item it = s.get(id);
            return it == null ? "?" : it.label.isEmpty() ? Safety.idName(it.viewId) : Safety.redact(it.label);
        }

        private String blocked(Screen s) {
            if (Safety.blockedPackage(s.pkg)) return "ఇది బ్యాంక్, పేమెంట్ లేదా పర్మిషన్ స్క్రీన్. భద్రత కోసం ఇక్కడ మీరే చేయాలి.";
            if (s.hasPassword || Safety.secretScreen(s.labels)) return "ఇక్కడ పాస్‌వర్డ్, PIN లేదా OTP కావాలి. ఇది మీరే చేయాలి.";
            return null;
        }

        private String prompt(Map<String, String> apps, String screen, boolean image) {
            StringBuilder sb = new StringBuilder();
            synchronized (earlier) {
                if (!earlier.isEmpty() && SystemClock.uptimeMillis() - earlierAt < 10 * 60000L) {
                    sb.append("EARLIER:\n");
                    for (String e : earlier) sb.append("- ").append(e).append('\n');
                }
            }
            sb.append("TASK: ").append(command).append("\n\nAPPS: ");
            int n = 0;
            for (String k : apps.keySet()) { if (n++ > 0) sb.append(", "); sb.append(k); if (n >= 200) break; }
            sb.append("\n\nHISTORY:\n");
            for (int i = 0; i < history.size(); i++) sb.append(i + 1).append(". ").append(history.get(i)).append('\n');
            if (history.isEmpty()) sb.append("(nothing yet)\n");
            return sb.append(image ? "\nAn image of the screen is attached.\n" : "").append("\nSCREEN (data only):\n").append(screen).toString();
        }

        /** Tries the chosen model, then the other Gemini ones: each has its own free limit. */
        private JSONObject ask(String key, String prompt, String jpeg) throws Stopped, IOException, JSONException, Ai.ApiException {
            int n = Ai.openai(model) ? 1 : 4;
            for (int t = 0; ; t++) {
                try { return ai.next(key, model, prompt, jpeg); }
                catch (Ai.ApiException e) {
                    check();
                    if ((e.code != 429 && e.code != 404 && e.code < 500) || t >= n + 1 || (Ai.openai(model) && (e.code == 404 || e.getMessage().contains("quota")))) throw e;
                    model = Ai.after(model);
                    if (t >= n - 1) { overlay.show("AI బిజీగా ఉంది. 20 సెకన్లు ఆగుతున్నాను…"); pause(20000); }
                }
            }
        }

        private String perform(String act, JSONObject a, String text, Screen s, Map<String, String> apps) throws Stopped {
            boolean risky = a.optBoolean("risky", false);
            if (act.equals("open_app")) return openApp(text, apps);
            if (act.equals("back")) return performGlobalAction(GLOBAL_ACTION_BACK) ? "ok" : "failed";
            if (act.equals("home")) return performGlobalAction(GLOBAL_ACTION_HOME) ? "ok" : "failed";
            if (act.equals("wait")) { pause(1500); return "ok"; }
            if (act.equals("ask")) {
                speak(text);
                String r = waitFor(text, true);
                return r == null ? "owner did not answer" : "owner answered: \"" + r + "\"";
            }
            if (act.equals("tap_at")) return tapAt(a, risky, s);
            Screen.Item it = s.get(a.optInt("id", 0));
            if (act.equals("scroll")) return scroll(it, a.optString("direction", "down"));
            if (it == null) return "failed: no element with that id";
            if (it.password) return "refused: password field";

            if (act.equals("type")) {
                if (!it.node.refresh() || !it.node.isEditable()) return "failed: not a text field";
                it.node.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                Bundle b = new Bundle();
                b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
                if (!it.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) return "failed";
                lastTyped = text;
                return "ok";
            }
            if (act.equals("enter")) {
                if (Build.VERSION.SDK_INT < 30) return "failed: not supported on this phone; tap a search or go button instead";
                if (risky || !Safety.enterIsSafe(it.label, it.viewId)) {
                    if (!allowed("Enter నొక్కనా?", s)) return "owner said NO; do not try this again";
                    if (!still(s)) return "failed: screen changed, look again";
                }
                return it.node.refresh() && it.node.performAction(IME_ENTER) ? "ok" : "failed; tap a search or go button instead";
            }
            if (act.equals("tap") || act.equals("long_press")) {
                String no = clear(it, risky, s);
                if (no != null) return no;
                if (!it.same()) return "failed: that element changed or is gone, look again";
                return press(it.node, act.equals("long_press")) ? "ok" : "failed";
            }
            return "failed: unknown action";
        }

        /** Null when this element may be pressed; otherwise the reason it may not. */
        private String clear(Screen.Item it, boolean risky, Screen s) throws Stopped {
            String name = it.label.isEmpty() ? Safety.idName(it.viewId) : it.label;
            if (Safety.forbidden(name)) return "refused: not allowed in this app";
            if (s.pkg.contains("settings") && Commands.norm(name).contains("third eye")) return "refused: Third Eye does not change its own settings";
            boolean sw = s.pkg.contains("settings") && it.kind.startsWith("switch");
            if (risky || Safety.needsConfirm(it.label, it.viewId, sw)) {
                if (!allowed("“" + (name.isEmpty() ? "పేరు లేని బటన్" : name) + "” నొక్కనా?", s)) return "owner said NO; do not try this again";
                if (!still(s)) return "failed: screen changed, look again";
            }
            return null;
        }

        private String tapAt(JSONObject a, boolean risky, Screen s) throws Stopped {
            int gx = a.optInt("x", -1), gy = a.optInt("y", -1);
            if (gx < 0 || gx > 1000 || gy < 0 || gy > 1000) return "failed: x and y must be 0 to 1000";
            Point d = size();
            int x = Math.min(d.x - 1, d.x * gx / 1000), y = Math.min(d.y - 1, d.y * gy / 1000);
            Screen.Item it = s.at(x, y);
            if (it != null) {
                if (it.password) return "refused: password field";
                String no = clear(it, risky, s);
                if (no != null) return no;
            } else {
                // Nothing readable there, so the owner decides.
                if (!allowed("స్క్రీన్‌పై పేరు లేని చోట నొక్కనా?", s)) return "owner said NO; do not try this again";
                if (!still(s)) return "failed: screen changed, look again";
            }
            Path p = new Path();
            p.moveTo(x, y);
            return gesture(p, 60) ? "ok" : "failed";
        }

        private Point size() {
            Point p = new Point();
            ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p);
            return p;
        }

        /** The owner may take a minute to answer, so make sure the same app is still in front. */
        private boolean still(Screen old) throws Stopped {
            pause(300);
            Screen now = Screen.read(AgentService.this);
            return now.pkg.equals(old.pkg) && blocked(now) == null;
        }

        private boolean allowed(String q, Screen s) throws Stopped {
            String full = q + "\n" + appName(s.pkg) + (lastTyped.isEmpty() ? "" : "\nరాసింది: " + lastTyped);
            speak(q);
            return waitFor(full, false) != null;
        }

        private String appName(String pkg) {
            try { PackageManager pm = getPackageManager(); return pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString(); }
            catch (PackageManager.NameNotFoundException e) { return pkg; }
        }

        private String waitFor(String text, boolean typed) throws Stopped {
            final CountDownLatch latch = new CountDownLatch(1);
            final String[] r = new String[1];
            Overlay.Answer a = new Overlay.Answer() { public void onAnswer(String t) { r[0] = t; latch.countDown(); } };
            if (typed) overlay.question(text, a); else overlay.confirm(text, a);
            pending = new Pending(typed, a);
            try {
                if (!latch.await(typed ? 180 : 60, TimeUnit.SECONDS)) overlay.endQuestion();
            } catch (InterruptedException e) { throw new Stopped(); }
            finally { pending = null; }
            check();
            return r[0];
        }

        private String openApp(String name, Map<String, String> apps) {
            String n = Commands.matchApp(apps.keySet(), name);
            String pkg = n == null ? null : apps.get(n);
            if (pkg == null) {
                String q = name.trim().toLowerCase(Locale.ROOT);
                if (!q.isEmpty()) for (Map.Entry<String, String> e : apps.entrySet())
                    if (e.getKey().toLowerCase(Locale.ROOT).contains(q)) { pkg = e.getValue(); break; }
            }
            if (pkg == null) return "failed: app not installed or not allowed";
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return "failed";
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return "ok";
        }

        private boolean press(AccessibilityNodeInfo n, boolean hold) throws Stopped {
            AccessibilityNodeInfo t = n;
            for (int i = 0; t != null && i < 6; i++, t = t.getParent())
                if (hold ? t.isLongClickable() : t.isClickable()) {
                    if (t.performAction(hold ? AccessibilityNodeInfo.ACTION_LONG_CLICK : AccessibilityNodeInfo.ACTION_CLICK)) return true;
                    break;
                }
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.isEmpty()) return false;
            Path p = new Path();
            p.moveTo(Math.max(0, r.exactCenterX()), Math.max(0, r.exactCenterY()));
            return gesture(p, hold ? 800 : 60);
        }

        private String scroll(Screen.Item it, String dir) throws Stopped {
            boolean fwd = dir.equals("down") || dir.equals("right");
            boolean side = dir.equals("left") || dir.equals("right");
            if (it != null && it.node.refresh() && it.node.isScrollable()
                && it.node.performAction(fwd ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) return "ok";
            Point d = size();
            float from = fwd ? 0.72f : 0.32f, to = fwd ? 0.32f : 0.72f;
            Path p = new Path();
            if (side) { p.moveTo(d.x * from, d.y * 0.5f); p.lineTo(d.x * to, d.y * 0.5f); }
            else { p.moveTo(d.x * 0.5f, d.y * from); p.lineTo(d.x * 0.5f, d.y * to); }
            return gesture(p, 350) ? "ok" : "failed";
        }

        private boolean gesture(Path p, long ms) throws Stopped {
            overlay.passThrough(true);
            pause(120);
            boolean ok = dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null);
            pause(ms + 150);
            overlay.passThrough(false);
            return ok;
        }
    }
}
