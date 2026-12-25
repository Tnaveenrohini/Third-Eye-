package com.naveen.thirdeye.lite;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONException;
import org.json.JSONObject;

/** Does tasks through normal Android intents only: no Accessibility, no reading of other apps. */
public class LiteActivity extends Activity {
    private static final String[] MODELS = Ai.MODELS;
    private static final String INK = "#14231F", MUTED = "#4C5B56", LEAF = "#0B6B50";
    private SharedPreferences sp;
    private EditText command, key, key2;
    private TextView status;
    private Button run;
    private TextToSpeech tts;
    private boolean ttsReady, busy;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("lite", 0);
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { public void onInit(int s) { ttsReady = s == TextToSpeech.SUCCESS; } });
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(20), dp(24), dp(20), dp(32));
        sv.addView(v);
        TextView title = text("ఏం చేయమంటారు?", 28, INK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        v.addView(title);
        command = new EditText(this);
        command.setHint("ఉదా: ఉదయం 6 గంటలకు అలారం పెట్టు");
        command.setMinLines(3);
        command.setGravity(Gravity.TOP);
        command.setTextSize(18);
        command.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        command.setPadding(dp(16), dp(14), dp(16), dp(14));
        command.setBackground(round("#FFFFFF", "#B9C7C1"));
        v.addView(command, margin(16));
        LinearLayout row = new LinearLayout(this);
        row.addView(button("తెలుగు వాయిస్", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) { listen("te-IN"); } }), half(0));
        row.addView(button("English voice", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) { listen("en-IN"); } }), half(10));
        v.addView(row, margin(12));
        run = button("చెయ్యి", LEAF, "#FFFFFF", new View.OnClickListener() { public void onClick(View x) { go(); } });
        v.addView(run, tall(10));
        status = text("", 17, INK);
        status.setTextIsSelectable(true);
        v.addView(status, margin(16));

        TextView st = text("సెట్టింగ్స్", 20, INK);
        st.setTypeface(Typeface.DEFAULT_BOLD);
        v.addView(st, margin(28));
        v.addView(text("Gemini API key", 16, INK), margin(12));
        key = new EditText(this);
        key.setHint("ఇక్కడ paste చేయండి");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (!sp.getString("key", "").isEmpty()) Secrets.put(this, Secrets.GEMINI, sp.getString("key", "")); // from version 1
        key.setText(Secrets.get(this, Secrets.GEMINI));
        key.setPadding(dp(16), dp(12), dp(16), dp(12));
        key.setBackground(round("#FFFFFF", "#B9C7C1"));
        v.addView(key, margin(8));
        v.addView(button("ఉచిత key తీసుకోండి", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) {
            start(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")));
        } }), tall(8));
        v.addView(text("ChatGPT (OpenAI) API key", 16, INK), margin(20));
        key2 = new EditText(this);
        key2.setHint("sk-… ఇక్కడ paste చేయండి");
        key2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key2.setText(Secrets.get(this, Secrets.OPENAI));
        key2.setPadding(dp(16), dp(12), dp(16), dp(12));
        key2.setBackground(round("#FFFFFF", "#B9C7C1"));
        v.addView(key2, margin(8));
        v.addView(button("OpenAI key తీసుకోండి (డబ్బు కావాలి)", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) {
            start(new Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.openai.com/api-keys")));
        } }), tall(8));
        v.addView(text("AI మోడల్ (gpt = ChatGPT)", 16, INK), margin(20));
        Spinner m = new Spinner(this);
        m.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, MODELS));
        for (int i = 0; i < MODELS.length; i++) if (MODELS[i].equals(sp.getString("model", MODELS[0]))) m.setSelection(i);
        m.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View x, int i, long id) { sp.edit().putString("model", MODELS[i]).apply(); }
            public void onNothingSelected(AdapterView<?> p) { }
        });
        m.setMinimumHeight(dp(48));
        v.addView(m);
        v.addView(text("మీరు చెప్పిన పని, మీ యాప్‌ల పేర్లు మీరు ఎంచుకున్న AI కి (Google Gemini లేదా OpenAI) వెళ్తాయి. Gemini ఉచిత ప్లాన్‌లో Google ఆ డేటాను తన ప్రొడక్ట్స్ మెరుగుపరచడానికి వాడుతుంది.", 14, MUTED), margin(16));
        setContentView(sv);
    }

    @Override protected void onPause() { super.onPause(); saveKey(); }
    @Override protected void onDestroy() { tts.shutdown(); super.onDestroy(); }
    private void saveKey() { save(key, Secrets.GEMINI); save(key2, Secrets.OPENAI); }
    private void save(EditText e, String name) {
        String k = e.getText().toString().trim();
        if (!k.equals(Secrets.get(this, name)) && !Secrets.put(this, name, k)) status.setText("Key సేవ్ కాలేదు");
    }

    private void listen(String lang) {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        try { startActivityForResult(i, 1); } catch (ActivityNotFoundException e) { say("వాయిస్ కోసం Google యాప్ కావాలి"); }
    }

    @Override protected void onActivityResult(int rq, int rs, Intent d) {
        super.onActivityResult(rq, rs, d);
        if (rq != 1 || rs != RESULT_OK || d == null) return;
        ArrayList<String> r = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (r == null || r.isEmpty()) return;
        command.setText(r.get(0));
        go(); // safe to run at once: calls and messages are only drafted, the owner presses Call or Send
    }

    private void go() {
        saveKey();
        final String c = command.getText().toString().trim();
        final String m = Ai.pick(sp.getString("model", ""), !Secrets.get(this, Secrets.GEMINI).isEmpty(), !Secrets.get(this, Secrets.OPENAI).isEmpty());
        final String k = m == null ? "" : Secrets.forModel(this, m);
        if (busy) return;
        if (c.isEmpty()) { say("ముందు పని చెప్పండి"); return; }
        if (k.isEmpty()) { say("ముందు కింద Gemini లేదా OpenAI API key పెట్టండి"); return; }
        busy = true;
        run.setEnabled(false);
        status.setText("ఆలోచిస్తున్నాను…");
        final Map<String, String> apps = apps();
        StringBuilder sb = new StringBuilder("REQUEST: ").append(c).append("\nTIME NOW: ").append(new java.text.SimpleDateFormat("EEE HH:mm", Locale.ENGLISH).format(new java.util.Date())).append("\nAPPS: ");
        int n = 0;
        for (String a : apps.keySet()) { if (n++ > 0) sb.append(", "); sb.append(a); if (n >= 250) break; }
        final String prompt = sb.toString();
        new Thread() { public void run() {
            JSONObject a = null;
            String err = null;
            try { a = ask(k, m, prompt); }
            catch (Ai.ApiException e) {
                err = Ai.explain(e, m);
            } catch (IOException e) { err = "ఇంటర్నెట్ కనెక్షన్ సమస్య."; }
            catch (JSONException e) { err = "AI జవాబు అర్థం కాలేదు. మళ్ళీ ప్రయత్నించండి."; }
            final JSONObject fa = a;
            final String fe = err;
            runOnUiThread(new Runnable() { public void run() {
                busy = false;
                if (isDestroyed()) return;
                LiteActivity.this.run.setEnabled(true);
                if (fe != null) status.setText(fe); else say(perform(fa, apps));
            } });
        } }.start();
    }

    /** A busy or used-up model is not the end: tries the other Gemini models, twice round. Runs off the main thread. */
    private JSONObject ask(String k, String first, String prompt) throws Ai.ApiException, IOException, JSONException {
        String m = first;
        int n = Ai.openai(first) ? 1 : 4;
        for (int t = 1; ; t++) {
            try { return new Ai().next(k, m, prompt); }
            catch (Ai.ApiException e) {
                boolean busyNow = e.code == 429 || e.code >= 500, noCredit = Ai.openai(m) && e.getMessage().contains("quota");
                if ((!busyNow && e.code != 404) || noCredit || (n == 1 && e.code == 404) || t >= 2 * n + (n == 1 ? 1 : 0)) throw e;
                m = Ai.after(m);
                final String now = m;
                runOnUiThread(new Runnable() { public void run() { status.setText("AI బిజీగా ఉంది. మళ్ళీ ప్రయత్నిస్తున్నాను: " + now); } });
                try { Thread.sleep(t % n == 0 ? 5000 : 500); } catch (InterruptedException x) { throw e; }
            }
        }
    }

    private Map<String, String> apps() {
        Map<String, String> m = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        PackageManager pm = getPackageManager();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (!r.activityInfo.packageName.equals(getPackageName())) m.put(r.loadLabel(pm).toString(), r.activityInfo.packageName);
        return m;
    }

    private String perform(JSONObject a, Map<String, String> apps) {
        String act = a.optString("action"), t = a.optString("text", "").trim(), to = a.optString("to", "").trim();
        String ok = a.optString("say", "").isEmpty() ? "సరే" : a.optString("say");
        String num = to.replaceAll("[^0-9+]", "");
        if (act.equals("answer")) return t.isEmpty() ? ok : t;
        if (act.equals("torch")) return torch(!t.equalsIgnoreCase("off")) ? ok : "టార్చ్ పనిచేయలేదు";
        if (act.equals("volume")) { volume(t); return ok; }
        Intent i;
        if (act.equals("open_app")) {
            String p = apps.get(t);
            if (p == null && !t.isEmpty()) for (Map.Entry<String, String> e : apps.entrySet())
                if (e.getKey().toLowerCase(Locale.ROOT).contains(t.toLowerCase(Locale.ROOT))) { p = e.getValue(); break; }
            i = p == null ? null : getPackageManager().getLaunchIntentForPackage(p);
            if (i == null) return "ఆ యాప్ దొరకలేదు: " + t;
        } else if (act.equals("youtube")) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(t)));
        } else if (act.equals("web")) {
            i = new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, t);
        } else if (act.equals("maps")) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(t)));
        } else if (act.equals("navigate")) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + Uri.encode(t)));
        } else if (act.equals("dial")) {
            i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(num)));
        } else if (act.equals("whatsapp")) {
            String d = num.replace("+", "");
            i = d.isEmpty() ? new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t).setPackage("com.whatsapp")
                : new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + d + "?text=" + Uri.encode(t)));
        } else if (act.equals("sms")) {
            i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(num))).putExtra("sms_body", t);
        } else if (act.equals("email")) {
            i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(to) + "?body=" + Uri.encode(t)));
        } else if (act.equals("alarm")) {
            int h = a.optInt("hour", -1), mi = a.optInt("minute", 0);
            if (h < 0 || h > 23 || mi < 0 || mi > 59) return "టైమ్ అర్థం కాలేదు";
            i = new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, mi)
                .putExtra(AlarmClock.EXTRA_MESSAGE, t);
        } else if (act.equals("timer")) {
            int s = a.optInt("seconds", 0);
            if (s < 1 || s > 86400) return "ఎంత సేపో అర్థం కాలేదు";
            i = new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, s).putExtra(AlarmClock.EXTRA_MESSAGE, t);
        } else if (act.equals("settings")) i = new Intent(settings(t));
        else if (act.equals("camera")) i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
        else return "ఈ పని Lite లో చేయలేను.";
        return start(i) ? ok : "దీనికి కావాల్సిన యాప్ దొరకలేదు.";
    }

    private static String settings(String t) {
        t = t.toLowerCase(Locale.ROOT);
        if (t.equals("wifi")) return Settings.ACTION_WIFI_SETTINGS;
        if (t.equals("bluetooth")) return Settings.ACTION_BLUETOOTH_SETTINGS;
        if (t.equals("internet")) return Settings.ACTION_WIRELESS_SETTINGS;
        if (t.equals("sound")) return Settings.ACTION_SOUND_SETTINGS;
        if (t.equals("display")) return Settings.ACTION_DISPLAY_SETTINGS;
        if (t.equals("battery")) return Intent.ACTION_POWER_USAGE_SUMMARY;
        if (t.equals("location")) return Settings.ACTION_LOCATION_SOURCE_SETTINGS;
        if (t.equals("storage")) return Settings.ACTION_INTERNAL_STORAGE_SETTINGS;
        if (t.equals("apps")) return Settings.ACTION_APPLICATION_SETTINGS;
        if (t.equals("date")) return Settings.ACTION_DATE_SETTINGS;
        if (t.equals("airplane")) return Settings.ACTION_AIRPLANE_MODE_SETTINGS;
        return Settings.ACTION_SETTINGS;
    }

    private boolean torch(boolean on) {
        CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        try {
            for (String id : cm.getCameraIdList()) {
                Boolean f = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (f != null && f) { cm.setTorchMode(id, on); return true; }
            }
        } catch (CameraAccessException e) { return false; }
        catch (IllegalArgumentException e) { return false; }
        return false;
    }

    private void volume(String t) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        String d = t.replaceAll("[^0-9]", "");
        if (!d.isEmpty() && d.length() <= 3) {
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(max * Math.min(100, Integer.parseInt(d)) / 100f), AudioManager.FLAG_SHOW_UI);
        } else for (int i = 0; i < 3; i++)
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, t.equalsIgnoreCase("down") ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
    }

    private boolean start(Intent i) {
        try { startActivity(i); return true; }
        catch (ActivityNotFoundException e) { return false; }
        catch (SecurityException e) { return false; }
    }

    private void say(String s) {
        status.setText(s);
        if (!ttsReady) return;
        boolean te = false;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 0x0C00 && s.charAt(i) <= 0x0C7F) te = true;
        tts.setLanguage(te ? new Locale("te", "IN") : new Locale("en", "IN"));
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "lite");
    }

    private TextView text(String s, int size, String color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.parseColor(color));
        return t;
    }
    private GradientDrawable round(String fill, String stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(fill));
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), Color.parseColor(stroke));
        return g;
    }
    private Button button(String s, String fill, String ink, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.parseColor(ink));
        b.setBackground(round(fill, LEAF));
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        return b;
    }
    private LinearLayout.LayoutParams margin(int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(top); return p; }
    private LinearLayout.LayoutParams tall(int top) { LinearLayout.LayoutParams p = margin(top); p.height = dp(54); return p; }
    private LinearLayout.LayoutParams half(int left) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(54), 1); p.leftMargin = dp(left); return p; }
}
