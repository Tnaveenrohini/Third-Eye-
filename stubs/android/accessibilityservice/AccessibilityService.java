package android.accessibilityservice;
public abstract class AccessibilityService extends android.app.Service {
    public static final int GLOBAL_ACTION_BACK = 1, GLOBAL_ACTION_HOME = 2, GLOBAL_ACTION_RECENTS = 3, GLOBAL_ACTION_NOTIFICATIONS = 4, GLOBAL_ACTION_TAKE_SCREENSHOT = 9;
    public abstract void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent e);
    public abstract void onInterrupt();
    protected void onServiceConnected() {}
    public java.util.List<android.view.accessibility.AccessibilityWindowInfo> getWindows() { return null; }
    public final boolean performGlobalAction(int a) { return false; }
    public final boolean dispatchGesture(GestureDescription g, GestureResultCallback c, android.os.Handler h) { return false; }
    public final void disableSelf() {}
    public final void startForeground(int id, android.app.Notification n, int type) {}
    public void takeScreenshot(int d, java.util.concurrent.Executor e, TakeScreenshotCallback c) {}
    public abstract static class GestureResultCallback {}
    public interface TakeScreenshotCallback { void onSuccess(ScreenshotResult r); void onFailure(int code); }
    public static final class ScreenshotResult {
        public android.hardware.HardwareBuffer getHardwareBuffer() { return null; }
        public android.graphics.ColorSpace getColorSpace() { return null; }
    }
    public final android.os.IBinder onBind(android.content.Intent i) { return null; }
}
