package com.naveen.thirdeye;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String[] MODELS = Ai.MODELS;
    private static final String INK = "#14231F", MUTED = "#4C5B56", LEAF = "#0B6B50";
    private SharedPreferences sp;
    private EditText command, key, key2;
    private TextView last, serviceState;
    private LinearLayout setup, recent;
    private Button serviceBtn, talk, type;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("thirdeye", 0);
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(20), dp(24), dp(20), dp(32));
        sv.addView(v);

        TextView title = text("ఏం చేయమంటారు?", 28, INK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        v.addView(title);

        talk = button("", LEAF, "#FFFFFF", new View.OnClickListener() { public void onClick(View x) { talk(); } });
        talk.setTextSize(20);
        LinearLayout.LayoutParams tp = margin(16);
        tp.height = dp(76);
        v.addView(talk, tp);
        v.addView(text("మాట్లాడు నొక్కి ఏ యాప్‌లోనైనా పని చెప్పండి. “ఆగు” అంటే ఆగుతుంది. పాట లేదా వీడియో నడుస్తుంటే ముందు “థర్డ్ ఐ” అని మొదలుపెట్టండి.", 15, MUTED), margin(10));

        command = new EditText(this);
        command.setHint("ఉదా: YouTube లో ఘంటసాల పాటలు వెతుకు");
        command.setMinLines(2);
        command.setGravity(Gravity.TOP);
        command.setTextSize(18);
        command.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        command.setPadding(dp(16), dp(14), dp(16), dp(14));
        command.setBackground(round("#FFFFFF", 16, "#B9C7C1"));
        v.addView(command, margin(16));

        v.addView(button("రాసిన పని చెయ్యి", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) { go(); } }), tall(10));

        type = button("", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) {
            AgentService a = AgentService.live;
            if (a != null && a.typingMode()) { a.endTyping(); onResume(); return; }
            saveKey();
            if (!ready()) return;
            a.startTyping();
            moveTaskToBack(true);
        } });
        v.addView(type, tall(10));

        last = text("", 15, MUTED);
        last.setTextIsSelectable(true);
        v.addView(last, margin(16));

        recent = new LinearLayout(this);
        recent.setOrientation(LinearLayout.VERTICAL);
        v.addView(recent, margin(12));

        setup = new LinearLayout(this);
        setup.setOrientation(LinearLayout.VERTICAL);
        v.addView(setup, margin(28));
        TextView st = text("సెట్టింగ్స్", 20, INK);
        st.setTypeface(Typeface.DEFAULT_BOLD);
        setup.addView(st);

        serviceState = text("", 16, INK);
        setup.addView(serviceState, margin(12));
        serviceBtn = button("Accessibility ఆన్ చేయండి", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) { consent(); } });
        setup.addView(serviceBtn, tall(8));

        setup.addView(button("పేమెంట్ ముందు Third Eye ఆఫ్ చెయ్యి", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) {
            AgentService a = AgentService.live;
            if (a == null) toast("ఇప్పటికే ఆఫ్‌లో ఉంది"); else { a.turnOff("Third Eye ఆఫ్ అయ్యింది"); onResume(); }
        } }), tall(8));

        setup.addView(text("వాయిస్ భాష", 16, INK), margin(20));
        Spinner lg = new Spinner(this);
        final String[] codes = { "te-IN", "en-IN" };
        lg.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, new String[] { "తెలుగు", "English" }));
        if (sp.getString("lang", "te-IN").equals("en-IN")) lg.setSelection(1);
        lg.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View x, int i, long id) { sp.edit().putString("lang", codes[i]).apply(); }
            public void onNothingSelected(AdapterView<?> p) { }
        });
        lg.setMinimumHeight(dp(48));
        setup.addView(lg);

        setup.addView(text("Gemini API key", 16, INK), margin(20));
        key = new EditText(this);
        key.setHint("ఇక్కడ paste చేయండి");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (!sp.getString("key", "").isEmpty()) Secrets.put(this, Secrets.GEMINI, sp.getString("key", "")); // from version 1
        key.setText(Secrets.get(this, Secrets.GEMINI));
        key.setPadding(dp(16), dp(12), dp(16), dp(12));
        key.setBackground(round("#FFFFFF", 16, "#B9C7C1"));
        setup.addView(key, margin(8));
        setup.addView(button("ఉచిత key తీసుకోండి", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) {
            open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")));
        } }), tall(8));

        setup.addView(text("ChatGPT (OpenAI) API key", 16, INK), margin(20));
        key2 = new EditText(this);
        key2.setHint("sk-… ఇక్కడ paste చేయండి");
        key2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key2.setText(Secrets.get(this, Secrets.OPENAI));
        key2.setPadding(dp(16), dp(12), dp(16), dp(12));
        key2.setBackground(round("#FFFFFF", 16, "#B9C7C1"));
        setup.addView(key2, margin(8));
        setup.addView(button("OpenAI key తీసుకోండి (డబ్బు కావాలి)", "#FFFFFF", LEAF, new View.OnClickListener() { public void onClick(View x) {
            open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.openai.com/api-keys")));
        } }), tall(8));

        setup.addView(text("AI మోడల్ (gpt = ChatGPT)", 16, INK), margin(20));
        Spinner m = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, MODELS);
        m.setAdapter(ad);
        String cur = sp.getString("model", MODELS[0]);
        for (int i = 0; i < MODELS.length; i++) if (MODELS[i].equals(cur)) m.setSelection(i);
        m.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View x, int i, long id) { sp.edit().putString("model", MODELS[i]).apply(); }
            public void onNothingSelected(AdapterView<?> p) { }
        });
        m.setMinimumHeight(dp(48));
        setup.addView(m);
        check("జవాబు వాయిస్‌లో చెప్పు", "speak");
        check("అవసరమైతే స్క్రీన్‌షాట్ AI కి పంపు", "shots");
        check("పేమెంట్ యాప్ తెరిస్తే Third Eye ఆటోమేటిక్‌గా ఆఫ్", "autooff");
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        boolean on = AgentService.live != null;
        serviceState.setText(on ? "Accessibility: ఆన్‌లో ఉంది" : "Accessibility: ఆఫ్‌లో ఉంది");
        serviceBtn.setVisibility(on ? View.GONE : View.VISIBLE);
        last.setText(sp.getString("last", ""));
        AgentService s = AgentService.live;
        type.setText(s != null && s.typingMode() ? "టైప్ బాక్స్ ఆపు" : "ఏ యాప్‌లోనైనా టైప్ చెయ్యి");
        talk.setText(s != null && s.listening() ? "వినడం ఆపు" : "మాట్లాడు");
        recent.removeAllViews();
        for (final String c : sp.getString("recent", "").split("\n")) if (!c.isEmpty()) {
            TextView t = text("↻  " + c, 16, LEAF);
            t.setMinHeight(dp(48));
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setOnClickListener(new View.OnClickListener() { public void onClick(View x) { command.setText(c); command.setSelection(command.length()); } });
            recent.addView(t);
        }
    }

    private void check(String label, final String pref) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextSize(16);
        c.setMinHeight(dp(48));
        c.setChecked(sp.getBoolean(pref, true));
        c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton x, boolean on) { sp.edit().putBoolean(pref, on).apply(); }
        });
        setup.addView(c, margin(4));
    }

    /** Keeps the last five commands, newest first. */
    static synchronized void remember(SharedPreferences sp, String c) {
        c = c.replace('\n', ' ').trim();
        StringBuilder sb = new StringBuilder(c);
        int n = 1;
        for (String o : sp.getString("recent", "").split("\n")) if (!o.isEmpty() && !o.equals(c) && n++ < 5) sb.append('\n').append(o);
        sp.edit().putString("recent", sb.toString()).apply();
    }

    private boolean ready() {
        if (!sp.getBoolean("consent3", false)) { consent(); return false; }
        if (AgentService.live == null) { toast("ముందు Accessibility ఆన్ చేయండి"); return false; }
        return true;
    }

    private void talk() {
        AgentService s = AgentService.live;
        if (s != null && s.listening()) { s.endSession(); onResume(); return; }
        saveKey();
        if (!ready()) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(android.os.Build.VERSION.SDK_INT >= 33
                ? new String[] { Manifest.permission.RECORD_AUDIO, "android.permission.POST_NOTIFICATIONS" }
                : new String[] { Manifest.permission.RECORD_AUDIO }, 2);
            return;
        }
        if (s.startSession()) moveTaskToBack(true); else toast("మైక్ మొదలుపెట్టలేకపోయాను");
    }

    @Override public void onRequestPermissionsResult(int rq, String[] p, int[] g) {
        if (rq != 2 || g.length == 0) return;
        if (g[0] == PackageManager.PERMISSION_GRANTED) toast("ఇప్పుడు మాట్లాడు నొక్కండి");
        else toast("వాయిస్ కోసం మైక్రోఫోన్ అనుమతి కావాలి");
    }

    @Override protected void onPause() { super.onPause(); saveKey(); }

    private void saveKey() { save(key, Secrets.GEMINI); save(key2, Secrets.OPENAI); }

    private void save(EditText e, String name) {
        String k = e.getText().toString().trim();
        if (!k.equals(Secrets.get(this, name)) && !Secrets.put(this, name, k)) toast("Key సేవ్ కాలేదు");
    }

    private void consent() {
        new AlertDialog.Builder(this)
            .setTitle("స్క్రీన్ కంట్రోల్ అనుమతి")
            .setMessage("మీరు పని ఇచ్చినప్పుడు Third Eye, Accessibility ద్వారా స్క్రీన్ చదివి ట్యాప్, టైప్, స్క్రోల్ చేస్తుంది.\n\n"
                + "ఆ సమయంలో స్క్రీన్‌పై ఉన్న టెక్స్ట్ (మెసేజ్‌లు, పేర్లు కూడా), మీ యాప్‌ల పేర్లు, అవసరమైతే స్క్రీన్‌షాట్ మీరు ఎంచుకున్న AI కి (Google Gemini లేదా OpenAI) వెళ్తాయి. Gemini ఉచిత ప్లాన్‌లో Google ఆ డేటాను తన ప్రొడక్ట్స్ మెరుగుపరచడానికి వాడుతుంది.\n\n"
                + "బ్యాంక్, UPI యాప్‌లు, పాస్‌వర్డ్ స్క్రీన్‌లలో Third Eye ఆగిపోతుంది. మాట్లాడు ఆన్‌లో ఉన్నప్పుడు ఫోన్ వాయిస్ సర్వీస్ మీ మాటలను టెక్స్ట్‌గా మారుస్తుంది.")
            .setNegativeButton("వద్దు", null)
            .setPositiveButton("ఒప్పుకుంటున్నాను", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                sp.edit().putBoolean("consent3", true).apply();
                open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } }).show();
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (ActivityNotFoundException e) { toast("తెరవలేకపోయాను"); }
    }

    private void go() {
        saveKey();
        String c = command.getText().toString().trim();
        AgentService s = AgentService.live;
        if (c.isEmpty()) toast("ముందు పని చెప్పండి");
        else if (!ready()) return;
        else if (s.busy()) toast("ఇంకో పని నడుస్తోంది");
        else s.startTask(c);
    }

    private void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private TextView text(String s, int size, String color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.parseColor(color));
        return t;
    }

    private GradientDrawable round(String fill, int r, String stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(fill));
        g.setCornerRadius(dp(r));
        if (stroke != null) g.setStroke(dp(1), Color.parseColor(stroke));
        return g;
    }

    private Button button(String s, String fill, String ink, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.parseColor(ink));
        b.setBackground(round(fill, 16, LEAF));
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams margin(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }
    private LinearLayout.LayoutParams tall(int top) { LinearLayout.LayoutParams p = margin(top); p.height = dp(54); return p; }
}
