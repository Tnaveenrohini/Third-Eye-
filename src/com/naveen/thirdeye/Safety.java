package com.naveen.thirdeye;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Rules enforced in code, whatever the AI says. No Android classes, so it can be tested on a computer. */
final class Safety {
    private static final String[] MONEY = {
        "com.phonepe.app", "net.one97.paytm", "com.google.android.apps.nbu.paisa.user", "in.org.npci.upiapp",
        "com.dreamplug.androidapp", "com.mobikwik_new", "in.amazon.mshop.pay", "com.sbi.", "com.csam.icici",
        "com.snapwork.hdfc", "com.axis.mobile", "com.msf.kbank", "com.freecharge", "com.zerodha", "com.nextbillion.groww" };
    private static final String[] SYSTEM = {
        "com.android.packageinstaller", "com.google.android.packageinstaller", "permissioncontroller",
        "com.google.android.apps.authenticator2", "com.azure.authenticator" };
    private static final Pattern FINANCE = Pattern.compile("(^|[._])(\\w*bank\\w*|\\w*upi|upi\\w*|wallet\\w*|\\w*wallet|payments?|netbanking|yono\\w*)($|[._])");
    private static final Pattern RISK = Pattern.compile(
        "(?<![\\p{L}])(send|post|publish|upload|reply|forward|delete|remove|erase|clear all|clear data|uninstall|install|pay|buy|order|checkout|purchase|book|"
        + "subscribe|recharge|transfer|donate|call|dial|submit|confirm|allow|accept|agree|share|reset|log ?out|sign ?out|unsend|block|report|"
        + "join|update|force stop)(?![\\p{L}])|పంప|తొలగి|డిలీట్|కొను|చెల్లి|కాల్|అనుమతి|భేజ|भेज|हटा|खरीद|भुगतान|कॉल");
    private static final Pattern RISK_ID = Pattern.compile("(^|_)(send|delete|remove|pay|buy|call|dial|submit|publish|uninstall|checkout)(_|$)");
    private static final Pattern SECRET = Pattern.compile("(?i)\\b(upi pin|m-?pin|atm pin|cvv|card number|net ?banking|enter otp|enter pin|one[- ]time password)\\b");
    private static final Pattern OTP = Pattern.compile("(?i)\\b(otp|one[- ]time|verification code|security code|passcode|code is|login code)\\b|ఓటీపీ|ఒటిపి");
    private static final Pattern FORBIDDEN = Pattern.compile("(?i)(factory reset|factory data reset|erase all data|delete account|delete my account)");

    private Safety() {}

    static boolean blockedPackage(String pkg) {
        if (pkg == null) return false;
        for (String b : SYSTEM) if (pkg.toLowerCase(Locale.ROOT).contains(b)) return true;
        return moneyPackage(pkg);
    }

    /** Bank and payment apps: Third Eye turns itself off when one of these opens. */
    static boolean moneyPackage(String pkg) {
        String p = pkg.toLowerCase(Locale.ROOT);
        for (String b : MONEY) if (p.contains(b)) return true;
        return FINANCE.matcher(p).find();
    }

    /** Payment, PIN and OTP entry screens, wherever they appear (a browser, say). */
    static boolean secretScreen(List<String> labels) {
        for (String s : labels) if (s.length() <= 40 && SECRET.matcher(s).find()) return true;
        return false;
    }

    static boolean forbidden(String label) { return FORBIDDEN.matcher(label).find(); }

    static boolean needsConfirm(String label, String viewId, boolean settingsSwitch) {
        String l = label.toLowerCase(Locale.ROOT).trim();
        String id = idName(viewId);
        if (settingsSwitch) return true;
        if (l.isEmpty() && id.isEmpty()) return true;          // an unknown icon: ask
        if (RISK_ID.matcher(id).find()) return true;
        String head = l.length() <= 40 ? l : l.substring(0, 16); // long labels are content such as video titles
        return RISK.matcher(head).find();
    }

    /** Enter sends the message in chat apps, so only search and address boxes go without asking. */
    static boolean enterIsSafe(String label, String viewId) {
        String s = (label + " " + idName(viewId)).toLowerCase(Locale.ROOT);
        return s.contains("search") || s.contains("url") || s.contains("web address") || s.contains("వెతక") || s.contains("శోధ") || s.contains("खोज");
    }

    static String redact(String s) {
        if (OTP.matcher(s).find()) s = s.replaceAll("\\d[\\d -]{2,}\\d", "[hidden]");
        return s.replaceAll("(?<!\\d)(?:\\d[ -]?){12,19}(?!\\d)", "[hidden]");
    }

    static String idName(String viewId) {
        if (viewId == null) return "";
        String n = viewId.substring(viewId.lastIndexOf('/') + 1);
        return n.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }
}
