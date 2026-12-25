package android.app;
public class Notification { public static class Builder {
  public Builder(android.content.Context c, String ch) {}
  public Builder setSmallIcon(int i) { return this; } public Builder setContentTitle(CharSequence s) { return this; }
  public Builder setContentText(CharSequence s) { return this; } public Builder setOngoing(boolean b) { return this; }
  public Builder setContentIntent(PendingIntent p) { return this; } public Notification build() { return null; } } }
