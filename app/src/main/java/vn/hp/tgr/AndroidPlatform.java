package vn.hp.tgr;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import vn.hp.tgr.core.Platform;

/** Cài đặt nền tảng trên Android. */
final class AndroidPlatform extends Platform {
    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    volatile GameView view;
    volatile Activity activity;

    private final Paint[] paints = new Paint[6];

    AndroidPlatform(Context c) {
        app = c.getApplicationContext();
    }

    @Override
    public InputStream openResource(String path) {
        if (path == null) return null;
        while (path.startsWith("/")) path = path.substring(1);
        try {
            return app.getAssets().open("game/" + path);
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public int[] decodeImage(byte[] data, int off, int len, int[] wh) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        o.inPremultiplied = false;
        o.inScaled = false;
        Bitmap b = BitmapFactory.decodeByteArray(data, off, len, o);
        if (b == null) return null;
        wh[0] = b.getWidth();
        wh[1] = b.getHeight();
        int[] px = new int[wh[0] * wh[1]];
        b.getPixels(px, 0, wh[0], 0, 0, wh[0], wh[1]);
        b.recycle();
        return px;
    }

    private synchronized Paint paint(int style, int size) {
        int idx = ((style & 1) != 0 ? 3 : 0) + (size == 8 ? 0 : size == 16 ? 2 : 1);
        Paint p = paints[idx];
        if (p == null) {
            p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextSize(size == 8 ? 11f : size == 16 ? 16f : 13f);
            p.setTypeface((style & 1) != 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            paints[idx] = p;
        }
        return p;
    }

    @Override
    public int fontHeight(int style, int size) {
        Paint.FontMetricsInt m = paint(style, size).getFontMetricsInt();
        return m.descent - m.ascent;
    }

    @Override
    public int fontBaseline(int style, int size) {
        return -paint(style, size).getFontMetricsInt().ascent;
    }

    @Override
    public int stringWidth(String s, int style, int size) {
        return (int) Math.ceil(paint(style, size).measureText(s));
    }

    @Override
    public synchronized int[] renderText(String s, int style, int size, int color, int[] wh) {
        Paint p = paint(style, size);
        Paint.FontMetricsInt m = p.getFontMetricsInt();
        int w = Math.max(1, (int) Math.ceil(p.measureText(s)));
        int h = Math.max(1, m.descent - m.ascent);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        p.setColor(0xFF000000 | color);
        c.drawText(s, 0, -m.ascent, p);
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        b.recycle();
        wh[0] = w;
        wh[1] = h;
        return px;
    }

    @Override
    public File dataDir() {
        return app.getFilesDir();
    }

    @Override
    public Audio createAudio(byte[] data, String type) {
        try {
            String ext = type != null && type.contains("wav") ? ".wav" : type != null && type.contains("mpeg") ? ".mp3" : ".mid";
            File f = new File(app.getCacheDir(), "nhac_" + Integer.toHexString(java.util.Arrays.hashCode(data)) + ext);
            if (!f.exists()) {
                try (FileOutputStream o = new FileOutputStream(f)) { o.write(data); }
            }
            return new MidiAudio(f);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    @Override
    public void present(int[] frame, int w, int h) {
        GameView v = view;
        if (v != null) v.submit(frame, w, h);
    }

    @Override
    public void exit() {
        main.post(() -> {
            Activity a = activity;
            if (a != null) a.finishAndRemoveTask();
            android.os.Process.killProcess(android.os.Process.myPid());
        });
    }

    /** Phát nhạc MIDI bằng MediaPlayer (bộ tổng hợp Sonivox có sẵn trên Android). */
    private final class MidiAudio implements Audio {
        private MediaPlayer mp;
        private final File file;
        private boolean loop;
        private float vol = 1f;

        MidiAudio(File f) { file = f; }

        private MediaPlayer mp() {
            if (mp == null) {
                try {
                    mp = new MediaPlayer();
                    mp.setDataSource(file.getAbsolutePath());
                    mp.prepare();
                    mp.setLooping(loop);
                    mp.setVolume(vol, vol);
                } catch (Exception e) {
                    e.printStackTrace();
                    mp = null;
                }
            }
            return mp;
        }

        @Override public synchronized void start() {
            MediaPlayer m = mp();
            if (m != null && !m.isPlaying()) m.start();
        }

        @Override public synchronized void stop() {
            if (mp != null && mp.isPlaying()) mp.pause();
        }

        @Override public synchronized void close() {
            if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; }
        }

        @Override public synchronized void setLoop(boolean l) {
            loop = l;
            if (mp != null) mp.setLooping(l);
        }

        @Override public synchronized void setVolume(int level) {
            vol = Math.max(0, Math.min(100, level)) / 100f;
            if (mp != null) mp.setVolume(vol, vol);
        }
    }
}
