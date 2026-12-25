package com.naveen.thirdeye;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Simple commands understood on the phone, without the AI. No Android classes, so it can be tested on a computer. */
final class Commands {
    static final class Cmd {
        final String kind, arg;
        Cmd(String k, String a) { kind = k; arg = a; }
    }

    private static final String DO = "(?: (?:chey|cheyi|cheyyi|cheyyandi|cheyandi|cheyyu|చెయ్|చెయ్యి|చేయి|చేయు|చెయ్యండి|చేయండి))?";
    private static final String YT = "(?:youtube|you tube|యూట్యూబ్|యుట్యూబ్)";
    private static final Pattern STOP = p("stop|cancel|aagu|agu|aapu|apu|aagipo|aapey|ఆగు|ఆపు|ఆగిపో|ఆపేయ్|ఆపెయ్|ఆపేయి|స్టాప్|క్యాన్సిల్");
    private static final Pattern YES = p("(?:yes|yeah|ok|okay|avunu|sare|haan|అవును|సరే|ఓకే|ఎస్|యస్)" + DO);
    private static final Pattern NO = p("(?:no|vaddu|odhu|kaadu|don t|వద్దు|కాదు|నో)(?: .*)?");
    private static final Pattern WAKE = Pattern.compile("^(?:hey |హే )?(?:third eye|థర్డ్ ?ఐ|తర్డ్ ?ఐ|మూడో కన్ను)\\s+(.+)$");
    private static final Pattern OPEN_A = Pattern.compile("^(?:open|launch|start)(?: the)? (.+?)(?: app)?$");
    private static final Pattern OPEN_B = Pattern.compile("^(.+?)(?: app| యాప్)? (?:open|ఓపెన్|teruvu|తెరువు|తెరవు|తెరవండి)" + DO + "$");
    private static final Pattern YT_A = Pattern.compile("^open " + YT + " and search(?: for)? (.+)$");
    private static final Pattern YT_B = Pattern.compile("^search(?: for)? (.+) (?:on|in) " + YT + "$");
    private static final Pattern YT_C = Pattern.compile("^" + YT + " ?(?:lo|లో) (.+?) (?:search|vethuku|vetuku|vethuku|సెర్చ్|వెతుకు|వెతకండి|వెతుకండి)" + DO + "$");

    private Commands() {}

    private static Pattern p(String s) { return Pattern.compile("^(?:" + s + ")$"); }

    static String norm(String s) {
        return s.replace("\u200c", "").replace("\u200d", "").toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").trim();
    }

    /** A short sentence that is, or contains, a stop word. */
    static boolean isStop(String s) {
        String[] w = norm(s).split(" ");
        if (w.length > 3) return false;
        for (String x : w) if (STOP.matcher(x).matches()) return true;
        return false;
    }

    static boolean isYes(String s) { return YES.matcher(norm(s)).matches(); }
    static boolean isNo(String s) { return NO.matcher(norm(s)).matches(); }

    /** The command after the name "Third Eye", or null when the sentence doesn't start with it. */
    static String afterWake(String s) {
        Matcher m = WAKE.matcher(norm(s));
        return m.matches() ? m.group(1) : null;
    }

    static Cmd parse(String raw) {
        String s = norm(raw);
        if (s.matches("(?:go )?(?:back|venakki|venakku|వెనక్కి|వెనక్కు|బ్యాక్)(?: (?:vellu|po|వెళ్ళు|వెళ్లు|పో))?" + DO)) return new Cmd("back", "");
        if (s.matches("(?:go )?(?:to )?(?:home|హోమ్|home screen)(?: (?:ki|కి))?(?: (?:vellu|po|వెళ్ళు|వెళ్లు|పో))?")) return new Cmd("home", "");
        if (s.matches("(?:recents|recent apps|రీసెంట్ యాప్స్)(?: open| ఓపెన్)?" + DO)) return new Cmd("recents", "");
        if (s.matches("(?:open |show )?(?:notifications|నోటిఫికేషన్స్|నోటిఫికేషన్లు)(?: (?:open|chupinchu|ఓపెన్|చూపించు))?" + DO)) return new Cmd("notifications", "");
        if (s.matches("(?:take )?(?:a )?(?:screenshot|స్క్రీన్ షాట్|స్క్రీన్షాట్)(?: (?:tiyyi|teeyi|తీయి|తియ్యి|తీయండి))?" + DO)) return new Cmd("screenshot", "");
        if (s.matches("(?:scroll |స్క్రోల్ )?(?:down|kindiki|kindaki|కిందికి|కిందకి|కిందకు|డౌన్)(?: (?:scroll|jarupu|స్క్రోల్|జరుపు))?" + DO)) return new Cmd("scroll", "down");
        if (s.matches("(?:scroll |స్క్రోల్ )?(?:up|paiki|పైకి|అప్)(?: (?:scroll|jarupu|స్క్రోల్|జరుపు))?" + DO)) return new Cmd("scroll", "up");
        if (s.matches("(?:turn on (?:the )?(?:torch|flashlight)|(?:torch|flashlight|light|టార్చ్|లైట్) (?:on|ఆన్|veyyi|వెయ్యి|వేయి)" + DO + ")")) return new Cmd("torch", "on");
        if (s.matches("(?:turn off (?:the )?(?:torch|flashlight)|(?:torch|flashlight|light|టార్చ్|లైట్) (?:off|ఆఫ్|aarpu|ఆర్పు)" + DO + ")")) return new Cmd("torch", "off");
        if (s.matches("(?:volume|sound|వాల్యూమ్|సౌండ్) (?:up|penchu|పెంచు|పెంచండి)")) return new Cmd("volume", "up");
        if (s.matches("(?:volume|sound|వాల్యూమ్|సౌండ్) (?:down|tagginchu|thagginchu|తగ్గించు|తగ్గించండి)")) return new Cmd("volume", "down");
        for (Pattern y : new Pattern[] { YT_A, YT_B, YT_C }) {
            Matcher m = y.matcher(s);
            // "... and play the first one" has more steps, so it goes to the AI.
            if (m.matches() && !m.group(1).matches(".*(?: and | then | chesi | చేసి ).*")) return new Cmd("youtube", m.group(1));
        }
        Matcher a = OPEN_A.matcher(s), b = OPEN_B.matcher(s);
        if (a.matches()) return new Cmd("open", a.group(1));
        if (b.matches()) return new Cmd("open", b.group(1));
        return null;
    }

    /** The installed app meant by a spoken name, in Telugu or Latin letters; null when none or several fit. */
    static String matchApp(Collection<String> names, String spoken) {
        String q = norm(spoken), sq = bones(q), hit = null;
        for (String n : names) if (norm(n).equals(q)) return n;
        if (sq.length() < 2) return null;
        for (String n : names) if (bones(norm(n)).equals(sq)) {
            if (hit != null) return null;
            hit = n;
        }
        return hit;
    }

    /** Only the consonant sounds, so "యూట్యూబ్" and "YouTube" come out the same. */
    static String bones(String s) {
        StringBuilder o = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            char k = 0;
            if (c >= 0x0C00 && c <= 0x0C7F) k = telugu(c);
            else if (c >= 'a' && c <= 'z') k = latin(c, i + 1 < s.length() ? s.charAt(i + 1) : ' ');
            else if (Character.isDigit(c)) k = c;
            if (k != 0 && (o.length() == 0 || o.charAt(o.length() - 1) != k)) o.append(k);
        }
        return o.toString();
    }

    private static char latin(char c, char next) {
        if ("aeiouyh".indexOf(c) >= 0) return 0;
        if (c == 'p' && next == 'h') return 'f';
        if (c == 'c' || c == 'q') return 'k';
        if (c == 'w') return 'v';
        if (c == 'z') return 's';
        if (c == 'm' || c == 'n') return 'n';
        return c;
    }

    private static char telugu(char c) {
        switch (c) {
            case 'క': case 'ఖ': case 'చ': case 'ఛ': return 'k';
            case 'గ': case 'ఘ': return 'g';
            case 'జ': case 'ఝ': return 'j';
            case 'ట': case 'ఠ': case 'త': case 'థ': return 't';
            case 'డ': case 'ఢ': case 'ద': case 'ధ': return 'd';
            case 'ణ': case 'న': case 'మ': case 'ం': case 'ఙ': case 'ఞ': return 'n';
            case 'ప': return 'p';
            case 'ఫ': return 'f';
            case 'బ': case 'భ': return 'b';
            case 'ర': case 'ఱ': return 'r';
            case 'ల': case 'ళ': return 'l';
            case 'వ': return 'v';
            case 'శ': case 'ష': case 'స': return 's';
            default: return 0;
        }
    }
}
