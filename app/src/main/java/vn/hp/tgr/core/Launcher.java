package vn.hp.tgr.core;

import javax.microedition.midlet.MIDlet;

/** Khởi động MIDlet gốc MAIN của Ninja School 3. */
public final class Launcher {
    public static final String MAIN = "jdev.CatMID";
    private static MIDlet midlet;

    private Launcher() { }

    public static synchronized MIDlet start(Platform p) {
        if (midlet != null) return midlet;
        Platform.set(p);
        Cheat.load();
        EventLoop.get().start();
        try {
            midlet = (MIDlet) Game.cls(MAIN).getDeclaredConstructor().newInstance();
            midlet.callStartApp();
        } catch (Exception e) {
            throw new RuntimeException("Không khởi động được game", e);
        }
        return midlet;
    }

    public static MIDlet midlet() { return midlet; }
}
