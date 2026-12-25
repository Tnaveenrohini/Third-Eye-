package com.naveen.thirdeye;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;

/** The visible app screen as a numbered list the AI can read. */
final class Screen {
    static final int MAX = 140;

    static final class Item {
        AccessibilityNodeInfo node;
        String label = "", viewId = "", kind = "text";
        String own = "";
        final Rect box = new Rect();
        boolean password;

        /** Still on screen and still the same thing. */
        boolean same() { return node.refresh() && node.isVisibleToUser() && (password || own(node).equals(own)); }
    }

    String pkg = "";
    boolean hasPassword;
    final List<Item> items = new ArrayList<Item>();
    final List<String> labels = new ArrayList<String>();

    static Screen read(AgentService s) {
        Screen out = new Screen();
        AccessibilityNodeInfo best = null;
        int bestScore = -1;
        List<AccessibilityWindowInfo> ws = s.getWindows();
        if (ws != null) for (AccessibilityWindowInfo w : ws) {
            // Our own STOP panel is an accessibility overlay, so the AI never sees it and can't press its buttons.
            if (w == null || w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo r = w.getRoot();
            if (r == null) continue;
            int score = (w.isFocused() ? 1000 : 0) + (w.isActive() ? 500 : 0) + w.getLayer();
            if (score > bestScore) { bestScore = score; best = r; }
        }
        if (best == null) return out;
        if (best.getPackageName() != null) out.pkg = best.getPackageName().toString();
        out.walk(best, false, 0);
        return out;
    }

    private void walk(AccessibilityNodeInfo n, boolean covered, int depth) {
        if (n == null || depth > 60 || items.size() >= MAX || !n.isVisibleToUser()) return;
        boolean pw = n.isPassword();
        if (pw) hasPassword = true;
        boolean edit = n.isEditable();
        boolean act = n.isClickable() || n.isLongClickable() || n.isCheckable();
        String own = pw ? "" : own(n);
        if (!own.isEmpty()) labels.add(own);
        boolean childCovered = covered;
        if (edit || act || n.isScrollable() || (!own.isEmpty() && !covered)) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.width() > 1 && r.height() > 1) {
                Item it = new Item();
                it.node = n;
                it.own = own;
                it.box.set(r);
                it.password = pw;
                it.viewId = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName();
                it.kind = edit ? "field" : n.isCheckable() ? (n.isChecked() ? "switch ON" : "switch OFF") : act ? "button" : n.isScrollable() ? "scrollable" : "text";
                String l = own;
                if (l.isEmpty() && act && !edit) {
                    StringBuilder sb = new StringBuilder();
                    gather(n, sb, 0);
                    l = sb.toString().trim();
                    if (!l.isEmpty()) childCovered = true;
                }
                it.label = clip(l, 160);
                items.add(it);
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), childCovered, depth + 1);
    }

    private static void gather(AccessibilityNodeInfo n, StringBuilder sb, int depth) {
        if (depth > 8) return;
        for (int i = 0; i < n.getChildCount() && sb.length() < 160; i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null || c.isPassword() || c.isClickable()) continue;
            String t = own(c);
            if (!t.isEmpty()) sb.append(t).append(" | ");
            gather(c, sb, depth + 1);
        }
    }

    private static String own(AccessibilityNodeInfo n) {
        CharSequence t = n.getText();
        CharSequence d = n.getContentDescription();
        String s = t != null && t.toString().trim().length() > 0 ? t.toString() : d == null ? "" : d.toString();
        return s.replaceAll("\\s+", " ").trim();
    }

    private static String clip(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "…"; }

    String describe() {
        StringBuilder sb = new StringBuilder("App: ").append(pkg).append('\n');
        if (items.isEmpty()) sb.append("(nothing readable on this screen)\n");
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            sb.append('[').append(i + 1).append("] ").append(it.kind);
            if (it.password) sb.append(" password (hidden)");
            else if (!it.label.isEmpty()) sb.append(" \"").append(Safety.redact(it.label)).append('"');
            if (it.label.isEmpty() && !it.viewId.isEmpty()) sb.append(" id=").append(Safety.idName(it.viewId));
            if (it.node.isFocused()) sb.append(" focused");
            if (!it.node.isEnabled()) sb.append(" disabled");
            if (it.node.isScrollable() && !it.kind.equals("scrollable")) sb.append(" scrollable");
            sb.append('\n');
        }
        return sb.toString();
    }

    int named() { int k = 0; for (Item i : items) if (!i.label.isEmpty()) k++; return k; }

    /** The smallest tappable element under a point. */
    Item at(int x, int y) {
        Item best = null;
        for (Item i : items) if (!i.kind.equals("text") && !i.kind.equals("scrollable") && i.box.contains(x, y)
            && (best == null || i.box.width() * i.box.height() < best.box.width() * best.box.height())) best = i;
        return best;
    }

    Item get(int id) { return id >= 1 && id <= items.size() ? items.get(id - 1) : null; }
}
