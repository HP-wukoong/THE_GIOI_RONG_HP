package javax.microedition.lcdui;

import javax.microedition.midlet.MIDlet;

public class Display {
    private static final Display INSTANCE = new Display();
    private static volatile Displayable current;

    public static Display getDisplay(MIDlet m) { return INSTANCE; }
    public static Displayable current() { return current; }

    public void setCurrent(Displayable d) {
        if (d == null) return;
        // Hộp nhập chữ (TextBox) không dùng trong bản offline: bỏ qua, giữ màn game.
        if (!(d instanceof Canvas)) return;
        Displayable old = current;
        current = d;
        if (old != d) {
            if (old instanceof Canvas) ((Canvas) old).callHideNotify();
            ((Canvas) d).callShowNotify();
            ((Canvas) d).repaint();
        }
    }

    public void setCurrent(Alert a, Displayable next) { setCurrent(next); }
    public Displayable getCurrent() { return current; }
    public boolean vibrate(int ms) { return false; }
    public boolean flashBacklight(int ms) { return false; }
    public int numColors() { return 1 << 24; }
    public boolean isColor() { return true; }
    public void callSerially(Runnable r) { new Thread(r).start(); }
}
