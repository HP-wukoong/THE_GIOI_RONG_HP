package javax.microedition.midlet;

import vn.hp.tgr.core.Platform;

public abstract class MIDlet {
    protected MIDlet() { }

    protected abstract void startApp() throws MIDletStateChangeException;
    protected abstract void pauseApp();
    protected abstract void destroyApp(boolean unconditional) throws MIDletStateChangeException;

    public final void callStartApp() throws MIDletStateChangeException { startApp(); }
    public final void callPauseApp() { pauseApp(); }
    public final void callDestroyApp() {
        try { destroyApp(true); } catch (Throwable ignored) { }
    }

    public final void notifyDestroyed() { Platform.get().exit(); }
    public final void notifyPaused() { }
    public final void resumeRequest() { }
    public final boolean platformRequest(String url) { return false; }
    public final String getAppProperty(String key) {
        if ("MIDlet-Name".equals(key)) return "Ninja School 3";
        if ("MIDlet-Version".equals(key)) return "1.3";
        if ("MIDlet-Vendor".equals(key)) return "TeaMobi";
        return null;
    }
    public final int checkPermission(String p) { return 1; }
}
