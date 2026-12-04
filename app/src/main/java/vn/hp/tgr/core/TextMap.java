package vn.hp.tgr.core;

import java.util.ArrayList;

/**
 * Bản đồ chữ trên màn để chạm chọn: game vẽ chữ bằng drawString nhưng chỉ vẽ lại phần thay đổi,
 * nên mỗi dòng chữ được nhớ kèm "dấu vân tay" điểm ảnh vùng đó; khi chạm, chỉ giữ những dòng
 * mà điểm ảnh trên màn vẫn y như lúc vẽ (tức là chữ vẫn còn hiển thị).
 */
public final class TextMap {
    public static final class Item {
        public final String text;
        public final int x, y, w, h, color;
        long sig;
        Item(String t, int x, int y, int w, int h, int c) { text = t; this.x = x; this.y = y; this.w = w; this.h = h; color = c; }
        public int cx() { return x + w / 2; }
        public int cy() { return y + h / 2; }
    }

    private static int[] target;
    private static final ArrayList<Item> building = new ArrayList<>();
    private static final ArrayList<Item> all = new ArrayList<>();

    private TextMap() { }

    public static int[] target() { return target; }

    static void beginFrame(int[] frame) {
        target = frame;
        synchronized (building) { building.clear(); }
    }

    public static void add(String s, int x, int y, int w, int h, int c) {
        if (s == null || s.trim().isEmpty()) return;
        synchronized (building) { building.add(new Item(s, x, y, w, h, c)); }
    }

    static void endFrame() {
        int[] f = target;
        if (f == null) return;
        synchronized (all) {
            synchronized (building) {
                for (Item it : building) {
                    it.sig = sig(f, it);
                    for (int i = all.size() - 1; i >= 0; i--) {
                        Item o = all.get(i);
                        if (o.x == it.x && o.y == it.y) all.remove(i);
                    }
                    all.add(it);
                }
            }
            // bỏ những dòng đã bị vẽ đè
            for (int i = all.size() - 1; i >= 0; i--) if (sig(f, all.get(i)) != all.get(i).sig) all.remove(i);
            while (all.size() > 150) all.remove(0);
        }
    }

    private static long sig(int[] f, Item it) {
        int W = EventLoop.W;
        long h = 1125899906842597L;
        for (int y = it.y; y < it.y + it.h; y += 2) {
            int o = y * W;
            for (int x = it.x; x < it.x + it.w; x += 2) {
                int p = o + x;
                if (p >= 0 && p < f.length) h = 31 * h + f[p];
            }
        }
        return h;
    }

    /** Các dòng chữ đang hiển thị trên màn. */
    public static ArrayList<Item> visible() {
        int[] f = target;
        ArrayList<Item> out = new ArrayList<>();
        if (f == null) return out;
        synchronized (all) {
            for (Item it : all) if (sig(f, it) == it.sig) out.add(it);
        }
        return out;
    }
}
