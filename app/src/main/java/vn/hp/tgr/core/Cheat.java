package vn.hp.tgr.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.Properties;

/** Thông số tùy chỉnh bản HP cho Thế Giới Rồng + đọc/ghi chỉ số nhân vật. */
public final class Cheat {
    // ---- rơi đồ ----
    public static volatile int goldMul = 1;     // vàng nhặt được ×
    public static volatile int itemQty = 1;     // số lượng vật phẩm nhặt ×
    public static volatile int dropRate = -1;   // % quái rơi đồ, -1 = gốc
    public static volatile int dropCount = 1;   // số món rơi mỗi con quái
    public static volatile int expMul = 1;
    // ---- nhân vật ----
    public static volatile boolean godMode;
    public static volatile boolean infiniteMp;
    public static volatile boolean lockMoney;
    public static volatile int lockMoneyValue = 500_000;
    // ---- khác ----
    public static volatile int speedPct = 100;  // % thời gian chờ mỗi khung (nhỏ = nhanh)
    public static volatile boolean paused;
    private static volatile boolean saveRequested;
    private static long lastTick;

    private Cheat() { }

    // ================= truy cập nhân vật =================
    private static Field fCanvas, fState, fWorld, fPlayer;

    /** Canvas chính (lớp b). */
    static Object canvas() throws Exception {
        Object mid = Game.get("jdev.CatMID", "a");
        if (mid == null) return null;
        if (fCanvas == null) {
            fCanvas = Game.cls("jdev.CatMID").getDeclaredField("c");
            fCanvas.setAccessible(true);
        }
        return fCanvas.get(mid);
    }

    /** Nhân vật (lớp t) hoặc null nếu chưa vào game. */
    public static Object player() {
        try {
            Object b = canvas();
            if (b == null) return null;
            if (fWorld == null) {
                fWorld = Game.cls("b").getDeclaredField("as");
                fWorld.setAccessible(true);
                fPlayer = Game.cls("d").getDeclaredField("u");
                fPlayer.setAccessible(true);
            }
            Object d = fWorld.get(b);
            return d == null ? null : fPlayer.get(d);
        } catch (Throwable e) {
            return null;
        }
    }

    /** true khi đang ở màn chơi (b.t == 101). */
    public static boolean inPlay() {
        try {
            Object b = canvas();
            if (b == null) return false;
            if (fState == null) {
                fState = Game.cls("b").getDeclaredField("t");
                fState.setAccessible(true);
            }
            return fState.getByte(b) == 101 && player() != null;
        } catch (Throwable e) {
            return false;
        }
    }

    private static Object pf(String name) throws Exception {
        Object p = player();
        if (p == null) return null;
        Field f = null;
        for (Class<?> c = p.getClass(); c != null && f == null; c = c.getSuperclass()) {
            try { f = c.getDeclaredField(name); } catch (NoSuchFieldException ignored) { }
        }
        f.setAccessible(true);
        return f.get(p);
    }

    private static void pset(String name, Object v) throws Exception {
        Object p = player();
        if (p == null) return;
        Field f = null;
        for (Class<?> c = p.getClass(); c != null && f == null; c = c.getSuperclass()) {
            try { f = c.getDeclaredField(name); } catch (NoSuchFieldException ignored) { }
        }
        f.setAccessible(true);
        f.set(p, v);
    }

    private static short[] T() { try { return (short[]) pf("T"); } catch (Throwable e) { return null; } }

    public static int money() { try { Object v = pf("s"); return v == null ? 0 : (Integer) v; } catch (Throwable e) { return 0; } }
    public static void setMoney(int v) { try { pset("s", Math.max(0, Math.min(999_999, v))); } catch (Throwable ignored) { } }

    public static int hp() { short[] t = T(); return t == null ? 0 : t[3]; }
    public static int hpMax() { short[] t = T(); return t == null ? 0 : t[5]; }
    public static int mp() { short[] t = T(); return t == null ? 0 : t[20]; }
    public static int str() { short[] t = T(); return t == null ? 0 : t[7]; }
    public static int vit() { short[] t = T(); return t == null ? 0 : t[8]; }
    public static int agi() { short[] t = T(); return t == null ? 0 : t[9]; }

    public static int level() {
        try { byte[] u = (byte[]) pf("U"); return u == null ? 0 : u[5]; } catch (Throwable e) { return 0; }
    }

    public static int statPoints() {
        try { Object v = pf("A"); return v == null ? 0 : ((Number) v).intValue(); } catch (Throwable e) { return 0; }
    }

    public static void addStatPoints(int n) {
        try {
            Object v = pf("A");
            if (v instanceof Short) pset("A", (short) Math.min(9999, ((Short) v) + n));
            else if (v instanceof Integer) pset("A", Math.min(9999, ((Integer) v) + n));
            else if (v instanceof Byte) pset("A", (byte) Math.min(127, ((Byte) v) + n));
        } catch (Throwable ignored) { }
    }

    /** Số lượng vật phẩm gán ở phím tắt ★ (slot 4) / # (slot 5); -1 nếu trống. */
    public static int hotkeyCount(int slot) {
        try {
            byte[] c = (byte[]) pf("c");
            byte[][] g = (byte[][]) pf("g");
            if (c == null || g == null || c[slot] < 0 || c[slot] >= g.length) return -1;
            return g[c[slot]][2];
        } catch (Throwable e) {
            return -1;
        }
    }

    public static void setHpMax(int v) {
        short[] t = T();
        if (t == null) return;
        t[5] = (short) Math.max(1, Math.min(32000, v));
        t[3] = t[5];
    }

    public static void setStat(int idx, int v) {
        short[] t = T();
        if (t != null) t[idx] = (short) Math.max(0, Math.min(255, v));
    }

    public static void heal() {
        short[] t = T();
        if (t == null) return;
        t[3] = t[5];
        t[20] = (short) mpCap();
    }

    private static int mpCap() {
        try {
            Object b = canvas();
            Field fs = Game.cls("b").getDeclaredField("S");
            fs.setAccessible(true);
            byte[] s = (byte[]) fs.get(b);
            return s != null && s.length > 0 && s[0] != 0 ? 200 : 100;
        } catch (Throwable e) {
            return 100;
        }
    }

    public static void addExp(int v) {
        Object p = player();
        if (p == null) return;
        try { Game.method("t", "a", int.class, boolean.class).invoke(p, v, true); } catch (Throwable ignored) { }
    }

    // ================= nhịp game =================
    static void onTick() {
        long now = System.currentTimeMillis();
        if (now - lastTick < 60) return;
        lastTick = now;
        try {
            if (!inPlay()) return;
            if (saveRequested) {
                saveRequested = false;
                saveNow();
            }
            short[] t = T();
            if (t == null) return;
            if (godMode && t[3] < t[5]) t[3] = t[5];
            if (infiniteMp) {
                int cap = mpCap();
                if (t[20] < cap) t[20] = (short) cap;
            }
            if (lockMoney && money() < lockMoneyValue) setMoney(lockMoneyValue);
        } catch (Throwable ignored) { }
    }

    public static void requestSave() { saveRequested = true; }

    /** Lưu game bằng hàm lưu gốc: new r(d).b(). */
    static void saveNow() {
        try {
            Object b = canvas();
            if (fWorld == null) player();
            Object d = fWorld.get(b);
            if (d == null) return;
            Class<?> r = Game.cls("r");
            Object saver = r.getDeclaredConstructor(Game.cls("d")).newInstance(d);
            java.lang.reflect.Method m = r.getDeclaredMethod("b");
            m.setAccessible(true);
            m.invoke(saver);
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

    // ================= lưu thiết lập =================
    private static File file() { return new File(Platform.get().dataDir(), "hp_thong_so.properties"); }

    public static void load() {
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(file())) { p.load(in); } catch (Exception e) { return; }
        goldMul = gi(p, "goldMul", goldMul);
        itemQty = gi(p, "itemQty", itemQty);
        dropRate = gi(p, "dropRate", dropRate);
        dropCount = gi(p, "dropCount", dropCount);
        expMul = gi(p, "expMul", expMul);
        godMode = gb(p, "godMode", godMode);
        infiniteMp = gb(p, "infiniteMp", infiniteMp);
        lockMoney = gb(p, "lockMoney", lockMoney);
        speedPct = gi(p, "speedPct", speedPct);
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("goldMul", "" + goldMul);
        p.setProperty("itemQty", "" + itemQty);
        p.setProperty("dropRate", "" + dropRate);
        p.setProperty("dropCount", "" + dropCount);
        p.setProperty("expMul", "" + expMul);
        p.setProperty("godMode", "" + godMode);
        p.setProperty("infiniteMp", "" + infiniteMp);
        p.setProperty("lockMoney", "" + lockMoney);
        p.setProperty("speedPct", "" + speedPct);
        try (FileOutputStream out = new FileOutputStream(file())) { p.store(out, "The Gioi Rong HP"); } catch (Exception ignored) { }
    }

    private static int gi(Properties p, String k, int d) {
        try { return Integer.parseInt(p.getProperty(k, "" + d).trim()); } catch (Exception e) { return d; }
    }

    private static boolean gb(Properties p, String k, boolean d) {
        String v = p.getProperty(k);
        return v == null ? d : Boolean.parseBoolean(v.trim());
    }
}
