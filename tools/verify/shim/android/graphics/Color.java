// Test shim: android.jar throws Stub! on Color.red/green/blue.
// Placed before android.jar on the test classpath so ColorStudio.contrastRatio runs for real.
package android.graphics;

public class Color {
    public static int red(int c) { return (c >> 16) & 0xFF; }
    public static int green(int c) { return (c >> 8) & 0xFF; }
    public static int blue(int c) { return c & 0xFF; }
}
