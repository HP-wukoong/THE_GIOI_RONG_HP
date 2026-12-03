package javax.microedition.lcdui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;

import vn.hp.tgr.core.Platform;

public class Image {
    final int[] argb;
    final int w, h;
    private final boolean mutable;

    private static final HashMap<String, Image> CACHE = new HashMap<>();

    Image(int[] argb, int w, int h, boolean mutable) {
        this.argb = argb;
        this.w = w;
        this.h = h;
        this.mutable = mutable;
    }

    public static Image createImage(String name) throws IOException {
        if (name == null) throw new NullPointerException();
        synchronized (CACHE) {
            Image c = CACHE.get(name);
            if (c != null) return c;
        }
        InputStream in = Platform.get().openResource(name);
        if (in == null) throw new IOException("Không có ảnh " + name);
        Image im;
        try {
            im = createImage(in);
        } finally {
            in.close();
        }
        synchronized (CACHE) { CACHE.put(name, im); }
        return im;
    }

    public static Image createImage(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        byte[] d = bo.toByteArray();
        return createImage(d, 0, d.length);
    }

    public static Image createImage(byte[] data, int off, int len) {
        int[] wh = new int[2];
        int[] px = Platform.get().decodeImage(data, off, len, wh);
        if (px == null) throw new IllegalArgumentException("Ảnh hỏng");
        return new Image(px, wh[0], wh[1], false);
    }

    public static Image createImage(int w, int h) {
        int[] px = new int[w * h];
        java.util.Arrays.fill(px, 0xFFFFFFFF);
        return new Image(px, w, h, true);
    }

    public static Image createImage(Image src) {
        return new Image(src.argb.clone(), src.w, src.h, false);
    }

    public static Image createImage(Image src, int x, int y, int w, int h, int transform) {
        boolean swap = transform >= 4;
        int dw = swap ? h : w, dh = swap ? w : h;
        int[] px = new int[dw * dh];
        Graphics g = new Graphics(px, dw, dh);
        g.blit(src.argb, src.w, src.h, x, y, w, h, transform, 0, 0, dw, dh);
        return new Image(px, dw, dh, false);
    }

    public static Image createRGBImage(int[] rgb, int w, int h, boolean alpha) {
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) px[i] = alpha ? rgb[i] : (rgb[i] | 0xFF000000);
        return new Image(px, w, h, false);
    }

    public Graphics getGraphics() {
        if (!mutable) throw new IllegalStateException();
        return new Graphics(argb, w, h);
    }

    public int getWidth() { return w; }
    public int getHeight() { return h; }
    public boolean isMutable() { return mutable; }

    public void getRGB(int[] out, int offset, int scan, int x, int y, int ww, int hh) {
        for (int j = 0; j < hh; j++)
            System.arraycopy(argb, (y + j) * w + x, out, offset + j * scan, ww);
    }
}
