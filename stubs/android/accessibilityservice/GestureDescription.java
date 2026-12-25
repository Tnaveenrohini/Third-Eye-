package android.accessibilityservice;
public final class GestureDescription {
    public static class StrokeDescription { public StrokeDescription(android.graphics.Path p, long s, long d) {} }
    public static class Builder {
        public Builder addStroke(StrokeDescription s) { return this; }
        public GestureDescription build() { return null; }
    }
}
