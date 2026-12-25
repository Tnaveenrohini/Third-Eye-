package com.naveen.thirdeye;
import java.util.Arrays;
import org.json.*;
public class T {
    static int bad;
    static void t(String n, boolean ok) { if (!ok) { bad++; System.out.println("FAIL " + n); } }
    public static void main(String[] a) throws Exception {
        for (String p : new String[]{"com.phonepe.app","net.one97.paytm","com.google.android.apps.nbu.paisa.user","com.sbi.lotusintouch","com.unionbankofindia.unionbank","com.android.permissioncontroller","com.google.android.permissioncontroller","com.bankofbaroda.mconnect"}) t(p, Safety.blockedPackage(p));
        for (String p : new String[]{"com.whatsapp","com.google.android.youtube","com.android.settings","com.android.chrome","com.google.android.apps.maps","com.supercell.clashofclans"}) t(p, !Safety.blockedPackage(p));
        for (String s : new String[]{"Send","Delete for everyone","Voice call","పంపండి","Place order","Install","Allow"}) t(s, Safety.needsConfirm(s, "", false));
        for (String s : new String[]{"Search","Posts","Home","Recall 2020","Settings","How I built this huge house without any help and then delete it"}) t(s, !Safety.needsConfirm(s, "", false));
        t("icon", Safety.needsConfirm("", "", false));
        t("sendid", Safety.needsConfirm("", "com.x:id/btnSend", false));
        t("searchid", !Safety.needsConfirm("", "com.x:id/menu_search", false));
        t("enter chat", !Safety.enterIsSafe("Message", "com.whatsapp:id/entry"));
        t("enter yt", Safety.enterIsSafe("Search YouTube", "x:id/search_edit_text"));
        t("otp", !Safety.redact("Your OTP is 482913").contains("482913"));
        t("card", !Safety.redact("4111 1111 1111 1111").contains("1111"));
        t("phone kept", Safety.redact("Call 9876543210").contains("9876543210"));
        t("secret", Safety.secretScreen(Arrays.asList("Hello","Enter UPI PIN")));
        t("forbid", Safety.forbidden("Factory data reset"));
        String r = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"hmm\",\"thought\":true},{\"text\":\"```json\\n{\\\"action\\\":\\\"tap\\\",\\\"id\\\":3}\\n```\"}]}}]}";
        t("parse", Ai.parseGemini(r).getJSONArray("actions").getJSONObject(0).getInt("id") == 3);
        boolean threw = false; try { Ai.parseGemini("{\"candidates\":[]}"); } catch (JSONException e) { threw = true; } t("empty", threw);
        t("body", new JSONObject(Ai.geminiBody("హలో \"x\"", "QUJD")).getJSONArray("contents").length() == 1);
        JSONObject o = new JSONObject(Ai.openaiBody("gpt-6-luna", "x", "QUJD"));
        t("oa body", o.getJSONArray("input").getJSONObject(0).getJSONArray("content").length() == 2 && o.getJSONObject("text").getJSONObject("format").getString("type").equals("json_object"));
        String or = "{\"output\":[{\"type\":\"reasoning\",\"summary\":[]},{\"type\":\"message\",\"content\":[{\"type\":\"output_text\",\"text\":\"{\\\"actions\\\":[{\\\"action\\\":\\\"home\\\"}]}\"}]}]}";
        t("oa parse", Ai.parseOpenai(or).getJSONArray("actions").getJSONObject(0).getString("action").equals("home"));
        t("pick", "gemini-3.5-flash-lite".equals(Ai.pick("", true, true)) && "gpt-6-luna".equals(Ai.pick("", false, true)) && "gemini-3.5-flash-lite".equals(Ai.pick("gpt-6-luna", true, false)) && Ai.pick("", false, false) == null);
        t("after", "gemini-3.5-flash-lite".equals(Ai.after("gemini-3.1-flash-lite")) && "gpt-6-luna".equals(Ai.after("gpt-6-luna")));
        t("quota", Ai.explain(new Ai.ApiException(429, "You exceeded your current quota"), "gpt-6-luna").contains("క్రెడిట్"));
        t("money", Safety.moneyPackage("com.phonepe.app") && !Safety.moneyPackage("com.android.permissioncontroller") && !Safety.moneyPackage("com.whatsapp"));
        java.util.List<String> apps = Arrays.asList("YouTube","WhatsApp","Chrome","Maps","Calculator","Settings","Instagram","Telegram","Play Store","Camera","Gmail","Photos","Clock","Files");
        String[][] c = {{"Open YouTube","open","YouTube"},{"యూట్యూబ్ ఓపెన్ చెయ్యి","open","YouTube"},{"youtube open cheyyi","open","YouTube"},{"వాట్సాప్ ఓపెన్ చేయండి","open","WhatsApp"},{"క్రోమ్ తెరువు","open","Chrome"},{"సెట్టింగ్స్ ఓపెన్ చెయ్","open","Settings"},{"కాలిక్యులేటర్ ఓపెన్ చెయ్యి","open","Calculator"},{"ఇన్\u200cస్టాగ్రామ్ ఓపెన్ చేయి","open","Instagram"},{"మ్యాప్స్ ఓపెన్ చెయ్యి","open","Maps"}};
        for (String[] x : c) { Commands.Cmd m = Commands.parse(x[0]); t(x[0], m != null && m.kind.equals(x[1]) && x[2].equals(Commands.matchApp(apps, m.arg))); }
        String[][] k = {{"go back","back",""},{"వెనక్కి వెళ్ళు","back",""},{"home","home",""},{"kindiki","scroll","down"},{"పైకి స్క్రోల్ చెయ్యి","scroll","up"},{"torch on chey","torch","on"},{"టార్చ్ ఆఫ్ చెయ్యి","torch","off"},{"YouTube lo Ghantasala songs vethuku","youtube","ghantasala songs"},{"యూట్యూబ్ లో ఘంటసాల పాటలు వెతుకు","youtube","ఘంటసాల పాటలు"},{"search for lofi music on youtube","youtube","lofi music"},{"వాల్యూమ్ పెంచు","volume","up"}};
        for (String[] x : k) { Commands.Cmd m = Commands.parse(x[0]); t(x[0], m != null && m.kind.equals(x[1]) && m.arg.equals(x[2])); }
        t("to ai 1", Commands.parse("Send hi to Ravi on WhatsApp") == null);
        t("to ai 2", Commands.parse("open youtube and search for songs and play the first one") == null || Commands.matchApp(apps, Commands.parse("open youtube and search for songs and play the first one").arg) == null);
        for (String x : new String[]{"stop","aagu","ఆగు","ఆపు ఆపు","please stop"}) t(x, Commands.isStop(x));
        t("not stop", !Commands.isStop("search for bus stop near me"));
        t("yes", Commands.isYes("అవును") && Commands.isYes("OK") && !Commands.isYes("yes but change the name"));
        t("no", Commands.isNo("వద్దు") && Commands.isNo("no") && !Commands.isNo("notes"));
        t("wake", "torch on".equals(Commands.afterWake("Third Eye torch on")) && "టార్చ్ ఆన్".equals(Commands.afterWake("థర్డ్ ఐ టార్చ్ ఆన్")) && Commands.afterWake("torch on") == null);
        System.out.println(bad == 0 ? "ALL OK" : bad + " failed");
        System.exit(bad);
    }
}
