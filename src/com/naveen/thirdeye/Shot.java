package com.naveen.thirdeye;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Bitmap;
import android.graphics.ColorSpace;
import android.hardware.HardwareBuffer;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/** One small screenshot as base64 JPEG. Android 11 and newer only. */
final class Shot {
    private Shot() {}

    static String take(AccessibilityService s) throws InterruptedException {
        final CountDownLatch l = new CountDownLatch(1);
        final String[] out = new String[1];
        s.takeScreenshot(0, new Executor() { public void execute(Runnable r) { new Thread(r).start(); } },
            new AccessibilityService.TakeScreenshotCallback() {
                public void onSuccess(AccessibilityService.ScreenshotResult r) {
                    try { out[0] = encode(r); } catch (Exception e) { out[0] = null; } finally { l.countDown(); }
                }
                public void onFailure(int code) { l.countDown(); }
            });
        l.await(3, TimeUnit.SECONDS);
        return out[0];
    }

    private static String encode(AccessibilityService.ScreenshotResult r) throws Exception {
        HardwareBuffer b = r.getHardwareBuffer();
        try {
            // Public since Android 10; called by name because this app is compiled against an older SDK.
            Bitmap hw = (Bitmap) Bitmap.class.getMethod("wrapHardwareBuffer", HardwareBuffer.class, ColorSpace.class).invoke(null, b, r.getColorSpace());
            Bitmap soft = hw.copy(Bitmap.Config.ARGB_8888, false);
            float k = 1000f / Math.max(soft.getWidth(), soft.getHeight());
            Bitmap small = Bitmap.createScaledBitmap(soft, Math.round(soft.getWidth() * k), Math.round(soft.getHeight() * k), true);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            small.compress(Bitmap.CompressFormat.JPEG, 65, o);
            return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
        } finally { b.close(); }
    }
}
