package com.naveen.thirdeye;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The panel at the top while a task runs: status, STOP, and yes/no or typed answers. */
final class Overlay {
    interface Answer { void onAnswer(String text); } // null = no

    private final Context ctx;
    private final WindowManager wm;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable onStop, onType;
    private LinearLayout box, extra;
    private Button typeBtn;
    private TextView status;
    private WindowManager.LayoutParams lp;

    Overlay(Context c, Runnable onStop, Runnable onType) {
        ctx = c;
        this.onStop = onStop;
        this.onType = onType;
        wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
    }

    private int dp(int v) { return Math.round(v * ctx.getResources().getDisplayMetrics().density); }

    void show(final String text) {
        ui.post(new Runnable() { public void run() {
            if (box == null) build();
            status.setText(text);
            typeBtn.setVisibility(View.GONE);
        } });
    }

    private void build() {
        LinearLayout b = new LinearLayout(ctx);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(14), dp(8), dp(8), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#14231F"));
        bg.setCornerRadius(dp(18));
        b.setBackground(bg);
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        status = new TextView(ctx);
        status.setTextColor(Color.WHITE);
        status.setTextSize(15);
        status.setMaxLines(8);
        row.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        typeBtn = button("టైప్", "#0B8A66", new View.OnClickListener() { public void onClick(View v) { onType.run(); } });
        typeBtn.setVisibility(View.GONE);
        row.addView(typeBtn);
        row.addView(button("ఆపు", "#D8402B", new View.OnClickListener() { public void onClick(View v) { onStop.run(); } }));
        b.addView(row);
        extra = new LinearLayout(ctx);
        extra.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        extra.setVisibility(View.GONE);
        b.addView(extra, new LinearLayout.LayoutParams(-1, -2));
        lp = new WindowManager.LayoutParams(-1, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP;
        lp.y = dp(8);
        lp.horizontalMargin = 0.02f;
        wm.addView(b, lp);
        box = b;
    }

    private Button button(String text, String color, View.OnClickListener l) {
        Button x = new Button(ctx);
        x.setText(text);
        x.setAllCaps(false);
        x.setTextColor(Color.WHITE);
        x.setTextSize(15);
        x.setMinWidth(dp(72));
        x.setMinimumWidth(dp(72));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(color));
        g.setCornerRadius(dp(14));
        x.setBackground(g);
        x.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(48));
        p.leftMargin = dp(8);
        x.setLayoutParams(p);
        return x;
    }

    void confirm(final String text, final Answer a) {
        ui.post(new Runnable() { public void run() {
            if (box == null) build();
            status.setText(text);
            extra.removeAllViews();
            extra.setPadding(0, dp(8), 0, 0);
            extra.addView(button("వద్దు", "#55635E", answer(a, null)));
            extra.addView(button("అవును", "#0B8A66", answer(a, "yes")));
            extra.setVisibility(View.VISIBLE);
        } });
    }

    private View.OnClickListener answer(final Answer a, final String v) {
        return new View.OnClickListener() { public void onClick(View x) { closeExtra(); a.onAnswer(v); } };
    }

    void question(final String text, final Answer a) {
        ui.post(new Runnable() { public void run() {
            if (box == null) build();
            status.setText(text);
            extra.removeAllViews();
            extra.setPadding(0, dp(8), 0, 0);
            final EditText e = new EditText(ctx);
            e.setTextColor(Color.WHITE);
            e.setHintTextColor(Color.LTGRAY);
            e.setHint("జవాబు రాయండి");
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            extra.addView(e, new LinearLayout.LayoutParams(0, -2, 1));
            extra.addView(button("సరే", "#0B8A66", new View.OnClickListener() { public void onClick(View v) {
                String t = e.getText().toString().trim();
                if (t.isEmpty()) return;
                closeExtra();
                a.onAnswer(t);
            } }));
            extra.setVisibility(View.VISIBLE);
            lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            wm.updateViewLayout(box, lp);
            e.requestFocus();
            ui.postDelayed(new Runnable() { public void run() {
                ((InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(e, 0);
            } }, 250);
        } });
    }

    private void closeExtra() {
        if (box == null) return;
        extra.removeAllViews();
        extra.setVisibility(View.GONE);
        lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        wm.updateViewLayout(box, lp);
    }

    void endQuestion() { ui.post(new Runnable() { public void run() { closeExtra(); } }); }

    /** Lets our own swipe or tap pass through the panel for a moment. */
    void passThrough(final boolean on) {
        ui.post(new Runnable() { public void run() {
            if (box == null) return;
            if (on) lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            else lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            wm.updateViewLayout(box, lp);
        } });
    }

    private String idle; // shown between tasks while listening; null = remove the panel
    private final Runnable settle = new Runnable() { public void run() {
        if (idle != null) { if (box == null) build(); status.setText(idle); typeBtn.setVisibility(View.VISIBLE); return; }
        if (box == null) return;
        try { wm.removeView(box); } catch (RuntimeException ignored) { }
        box = null;
    } };

    void rest(final String idleText, final long delay) {
        ui.post(new Runnable() { public void run() {
            idle = idleText;
            ui.removeCallbacks(settle);
            ui.postDelayed(settle, delay);
        } });
    }

    void wake() { ui.post(new Runnable() { public void run() { ui.removeCallbacks(settle); } }); }
}
