package vn.hp.tgr.core;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;
import java.util.Vector;

/**
 * Các điểm móc được tools/patch_classes.py chèn vào bytecode game gốc Thế Giới Rồng.
 * Mọi hàm (trừ res) chạy trên luồng game.
 */
public final class Hook {
    private static final Random RND = new Random();
    private static Method lootM, pickupM, expM;
    private static Field dropsF;

    private Hook() { }

    public static InputStream res(Class<?> c, String path) {
        return Platform.get().openResource(path);
    }

    /**
     * Thay hộp thoại "mua qua SMS" của bản crack: không hiện hộp thoại, coi như đã đồng ý (miễn phí).
     * Dùng cho mục Cheat Game, hồi sinh, mở rương, mở khóa chương...
     */
    public static boolean sms(Object world, int idx, String code, int price, int type) {
        return true;
    }

    /** Thay một lời gọi không cần thiết (vd. kiểm tra chống giả lập). */
    public static void skip(Object o) { }

    /** Thay Thread.sleep trong nhịp khung hình b.b(int). */
    public static void sleep(long ms) throws InterruptedException {
        Thread.sleep(Math.max(1, ms * Cheat.speedPct / 100));
        Cheat.onTick();
        while (Cheat.paused) {
            Thread.sleep(50);
            Cheat.onTick();
        }
    }

    // ---------- rơi đồ khi quái chết: x.a(o) ----------
    public static void loot(Object x, Object mon) {
        try {
            if (lootM == null) {
                lootM = Game.method("x", "a", Game.cls("o"));
                dropsF = Game.cls("x").getDeclaredField("d");
                dropsF.setAccessible(true);
            }
            Vector<?> drops = (Vector<?>) dropsF.get(x);
            int want = Math.max(1, Cheat.dropCount);
            int rate = Cheat.dropRate;
            for (int i = 0; i < want; i++) {
                if (rate < 0) {               // như gốc: mỗi lượt 1 lần tung xúc xắc
                    lootM.invoke(x, mon);
                    continue;
                }
                if (RND.nextInt(100) >= rate) continue;
                int before = drops.size();
                for (int t = 0; t < 25 && drops.size() == before; t++) lootM.invoke(x, mon);
            }
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

    // ---------- nhặt đồ: t.a(id, loại, số lượng, hiện chữ) ----------
    public static boolean pickup(Object player, int id, int type, int qty, boolean show) {
        try {
            if (pickupM == null) pickupM = Game.method("t", "a", int.class, int.class, int.class, boolean.class);
            if (type == 4) {               // vàng: id = số vàng
                id = (int) Math.min(999_999L, (long) id * Cheat.goldMul);
            } else if (qty > 0) {
                qty = Math.min(99, qty * Cheat.itemQty);
            }
            return (Boolean) pickupM.invoke(player, id, type, qty, show);
        } catch (Throwable e) {
            e.printStackTrace();
            return false;
        }
    }

    // ---------- kinh nghiệm: t.a(int, boolean) ----------
    public static void exp(Object player, int v, boolean raw) {
        try {
            if (expM == null) expM = Game.method("t", "a", int.class, boolean.class);
            expM.invoke(player, (int) Math.min(5_000_000L, (long) v * Cheat.expMul), raw);
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }
}
