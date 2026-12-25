package com.naveen.thirdeye.lite;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Sends the request to Gemini and returns one action. */
final class Gemini {
    static final class ApiException extends Exception {
        final int code;
        ApiException(int code, String msg) { super(msg); this.code = code; }
    }

    static final String SYSTEM =
        "You turn a phone owner's request into exactly ONE phone action. Answer with one JSON object only:\n"
        + "{\"action\":\"...\",\"text\":\"\",\"to\":\"\",\"hour\":0,\"minute\":0,\"seconds\":0,\"say\":\"very short status\"}\n"
        + "Actions:\n"
        + "open_app (text = exact name from APPS)\n"
        + "youtube (text = search words)\n"
        + "web (text = search words)\n"
        + "maps (text = place to find)\n"
        + "navigate (text = destination)\n"
        + "dial (to = phone number if given, else empty)\n"
        + "whatsapp (text = message, to = number with country code, digits only, if given; Indian 10-digit numbers get 91)\n"
        + "sms (text = message, to = number if given)\n"
        + "email (text = message, to = address if given)\n"
        + "alarm (hour 0-23, minute, text = label)\n"
        + "timer (seconds, text = label)\n"
        + "torch (text = on or off)\n"
        + "volume (text = up, down, or a number 0-100; media volume)\n"
        + "settings (text = one of wifi, bluetooth, internet, sound, display, battery, location, storage, apps, date, airplane, main)\n"
        + "camera\n"
        + "answer (text = a short reply, for questions, unclear requests, or things you cannot do)\n"
        + "The request may be in Telugu, Telugu in English letters, or English; write say and answer in the same way. "
        + "Never invent phone numbers, addresses or times. If something needed is missing, use answer to ask for it. "
        + "You cannot tap or scroll inside other apps; if the request needs that, do the closest first step and mention in say what the owner must finish.";

    private volatile HttpURLConnection open;

    void cancel() {
        final HttpURLConnection c = open;
        if (c != null) new Thread() { public void run() { c.disconnect(); } }.start();
    }

    static String requestBody(String prompt) throws JSONException {
        JSONObject sys = new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", SYSTEM)));
        JSONObject user = new JSONObject().put("role", "user").put("parts", new JSONArray().put(new JSONObject().put("text", prompt)));
        JSONObject gen = new JSONObject().put("responseMimeType", "application/json")
            .put("thinkingConfig", new JSONObject().put("thinkingLevel", "low"));
        return new JSONObject().put("systemInstruction", sys).put("contents", new JSONArray().put(user)).put("generationConfig", gen).toString();
    }

    static JSONObject parseReply(String body) throws JSONException {
        JSONArray c = new JSONObject(body).optJSONArray("candidates");
        if (c == null || c.length() == 0) throw new JSONException("no candidates");
        JSONObject content = c.getJSONObject(0).optJSONObject("content");
        JSONArray parts = content == null ? null : content.optJSONArray("parts");
        if (parts == null) throw new JSONException("empty reply");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length(); i++) {
            JSONObject p = parts.getJSONObject(i);
            if (!p.optBoolean("thought", false)) sb.append(p.optString("text", ""));
        }
        String t = sb.toString();
        int a = t.indexOf('{'), b = t.lastIndexOf('}');
        if (a < 0 || b <= a) throw new JSONException("not JSON");
        JSONObject o = new JSONObject(t.substring(a, b + 1));
        if (o.optString("action", "").isEmpty()) throw new JSONException("no action");
        return o;
    }

    JSONObject next(String key, String model, String prompt) throws IOException, JSONException, ApiException {
        HttpURLConnection c = (HttpURLConnection) new URL(
            "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent").openConnection();
        open = c;
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(60000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("x-goog-api-key", key);
            OutputStream os = c.getOutputStream();
            os.write(requestBody(prompt).getBytes("UTF-8"));
            os.close();
            int code = c.getResponseCode();
            String body = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code >= 400) {
                String m = body;
                try { m = new JSONObject(body).getJSONObject("error").getString("message"); } catch (JSONException ignored) { }
                throw new ApiException(code, m.length() > 200 ? m.substring(0, 200) : m);
            }
            return parseReply(body);
        } finally {
            open = null;
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        in.close();
        return o.toString("UTF-8");
    }
}
