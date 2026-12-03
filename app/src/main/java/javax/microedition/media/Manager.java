package javax.microedition.media;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import javax.microedition.media.control.VolumeControl;

import vn.hp.tgr.core.Platform;

public final class Manager {
    public static final String TONE_DEVICE_LOCATOR = "device://tone";
    public static final String MIDI_DEVICE_LOCATOR = "device://midi";

    /** Âm lượng chung do app điều chỉnh (0..100), -1 = theo game. */
    public static volatile int masterVolume = -1;
    public static volatile boolean muted;

    private Manager() { }

    public static Player createPlayer(InputStream in, String type) throws IOException, MediaException {
        if (in == null) throw new MediaException("null stream");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        return new Impl(bo.toByteArray(), type);
    }

    public static Player createPlayer(String locator) throws IOException, MediaException {
        throw new MediaException("Không hỗ trợ " + locator);
    }

    public static String[] getSupportedContentTypes(String p) { return new String[]{"audio/midi", "audio/x-wav"}; }
    public static String[] getSupportedProtocols(String c) { return new String[0]; }
    public static void playTone(int note, int dur, int vol) { }

    static final class Impl implements Player, VolumeControl {
        private final byte[] data;
        private final String type;
        private Platform.Audio audio;
        private int state = UNREALIZED;
        private boolean loop;
        private int level = 100;
        private boolean mute;

        Impl(byte[] data, String type) { this.data = data; this.type = type; }

        private void ensure() {
            if (audio == null) {
                audio = Platform.get().createAudio(data, type);
                if (audio != null) { audio.setLoop(loop); applyVol(); }
            }
        }

        private void applyVol() {
            if (audio == null) return;
            int v = mute || muted ? 0 : (masterVolume >= 0 ? masterVolume : level);
            audio.setVolume(v);
        }

        public void realize() { if (state < REALIZED) state = REALIZED; }
        public void prefetch() { realize(); ensure(); state = PREFETCHED; }
        public void start() { prefetch(); if (audio != null) audio.start(); state = STARTED; Registry.current = this; }
        public void stop() { if (audio != null) audio.stop(); if (state == STARTED) state = PREFETCHED; }
        public void deallocate() { stop(); if (audio != null) { audio.close(); audio = null; } state = REALIZED; }
        public void close() { deallocate(); state = CLOSED; if (Registry.current == this) Registry.current = null; }
        public void setLoopCount(int c) { loop = c < 0 || c > 1; if (audio != null) audio.setLoop(loop); }
        public int getState() { return state; }
        public long getDuration() { return TIME_UNKNOWN; }
        public long getMediaTime() { return 0; }
        public long setMediaTime(long t) { return 0; }
        public String getContentType() { return type; }
        public void addPlayerListener(PlayerListener l) { }
        public void removePlayerListener(PlayerListener l) { }
        public Control[] getControls() { return new Control[]{this}; }
        public Control getControl(String t) { return t != null && t.endsWith("VolumeControl") ? this : null; }

        public int setLevel(int l) { level = Math.max(0, Math.min(100, l)); applyVol(); return level; }
        public int getLevel() { return level; }
        public void setMute(boolean m) { mute = m; applyVol(); }
        public boolean isMuted() { return mute; }

        void refresh() { applyVol(); }
        void pauseForApp(boolean p) {
            if (audio == null) return;
            if (p) audio.stop(); else if (state == STARTED) audio.start();
        }
    }

    /** Cho app tạm dừng / cập nhật âm lượng nhạc nền đang phát. */
    public static final class Registry {
        static volatile Impl current;
        public static void refreshVolume() { Impl c = current; if (c != null) c.refresh(); }
        public static void appPaused(boolean p) { Impl c = current; if (c != null) c.pauseForApp(p); }
    }
}
