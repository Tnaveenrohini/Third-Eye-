package com.naveen.thirdeye;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Keeps the AI keys encrypted with a key held by the phone's Android Keystore. */
final class Secrets {
    static final String GEMINI = "key2", OPENAI = "openai2";

    private Secrets() {}

    static String forModel(Context c, String model) { return get(c, Ai.openai(model) ? OPENAI : GEMINI); }

    private static SecretKey master() throws GeneralSecurityException, java.io.IOException {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        SecretKey k = (SecretKey) ks.getKey("thirdeye", null);
        if (k != null) return k;
        KeyGenerator g = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder("thirdeye", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
        return g.generateKey();
    }

    static String get(Context c, String name) {
        SharedPreferences sp = c.getSharedPreferences("thirdeye", 0);
        String v = sp.getString(name, "");
        if (v.isEmpty()) return "";
        try {
            String[] p = v.split(":");
            Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
            x.init(Cipher.DECRYPT_MODE, master(), new GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP)));
            return new String(x.doFinal(Base64.decode(p[1], Base64.NO_WRAP)), "UTF-8");
        } catch (Exception e) { return ""; }
    }

    static boolean put(Context c, String name, String key) {
        SharedPreferences.Editor e = c.getSharedPreferences("thirdeye", 0).edit().remove("key");
        try {
            if (key.isEmpty()) { e.remove(name).apply(); return true; }
            Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
            x.init(Cipher.ENCRYPT_MODE, master());
            byte[] d = x.doFinal(key.getBytes("UTF-8"));
            e.putString(name, Base64.encodeToString(x.getIV(), Base64.NO_WRAP) + ":" + Base64.encodeToString(d, Base64.NO_WRAP)).apply();
            return true;
        } catch (Exception ex) { return false; }
    }
}
