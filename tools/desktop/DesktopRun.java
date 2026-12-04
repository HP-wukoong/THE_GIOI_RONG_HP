import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

import javax.imageio.ImageIO;

import vn.hp.tgr.core.Cheat;
import vn.hp.tgr.core.EventLoop;
import vn.hp.tgr.core.Launcher;
import vn.hp.tgr.core.Platform;

/**
 * Chạy game trên máy tính không màn hình để kiểm thử lớp giả lập.
 * java DesktopRun <thư_mục_tài_nguyên> <thư_mục_ảnh_ra> "<kịch bản>"
 * Kịch bản: các lệnh cách nhau dấu ;  ví dụ  "w3000;k-5;w500;shot menu;h-4:2000"
 *   wN = chờ N ms, kC = bấm nhả phím C, hC:N = giữ phím C N ms, shot tên = chụp màn
 */
public class DesktopRun extends Platform {
    final File res, out, data;
    volatile int[] last;

    DesktopRun(File res, File out) {
        this.res = res;
        this.out = out;
        this.data = new File(out, "data");
        data.mkdirs();
    }

    public InputStream openResource(String p) {
        if (p.startsWith("/")) p = p.substring(1);
        File f = new File(res, p);
        try { return f.isFile() ? new FileInputStream(f) : null; } catch (Exception e) { return null; }
    }

    public int[] decodeImage(byte[] d, int off, int len, int[] wh) {
        try {
            BufferedImage im = ImageIO.read(new ByteArrayInputStream(d, off, len));
            wh[0] = im.getWidth(); wh[1] = im.getHeight();
            return im.getRGB(0, 0, wh[0], wh[1], null, 0, wh[0]);
        } catch (Exception e) { return null; }
    }

    java.awt.Font font(int style, int size) {
        int px = size == 8 ? 11 : size == 16 ? 16 : 13;
        return new java.awt.Font("SansSerif", (style & 1) != 0 ? java.awt.Font.BOLD : java.awt.Font.PLAIN, px);
    }

    FontMetrics fm(int style, int size) {
        Graphics2D g = new BufferedImage(1, 1, 2).createGraphics();
        return g.getFontMetrics(font(style, size));
    }

    public int fontHeight(int st, int sz) { return fm(st, sz).getHeight(); }
    public int fontBaseline(int st, int sz) { return fm(st, sz).getAscent(); }
    public int stringWidth(String s, int st, int sz) { return fm(st, sz).stringWidth(s); }

    public int[] renderText(String s, int st, int sz, int color, int[] wh) {
        FontMetrics m = fm(st, sz);
        int w = Math.max(1, m.stringWidth(s)), h = m.getHeight();
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(font(st, sz));
        g.setColor(new Color(color));
        g.drawString(s, 0, m.getAscent());
        wh[0] = w; wh[1] = h;
        return im.getRGB(0, 0, w, h, null, 0, w);
    }

    public File dataDir() { return data; }
    public Audio createAudio(byte[] d, String t) { return null; }
    public void present(int[] f, int w, int h) { last = f.clone(); }
    public void exit() { new Throwable("EXIT").printStackTrace(System.out); System.exit(0); }

    void shot(String name) throws Exception {
        int[] f = last;
        if (f == null) { System.out.println("chưa có khung hình"); return; }
        BufferedImage im = new BufferedImage(EventLoop.W, EventLoop.H, BufferedImage.TYPE_INT_RGB);
        im.setRGB(0, 0, EventLoop.W, EventLoop.H, f, 0, EventLoop.W);
        ImageIO.write(im, "png", new File(out, name + ".png"));
        System.out.println("shot " + name);
    }

    /** "jdev.CatMID.a.c.u.s": lớp tĩnh rồi chuỗi trường đối tượng. */
    static Object resolve(String path) throws Exception {
        String[] parts = path.split("\\.");
        int i = parts.length;
        Class<?> c = null;
        int ci = 0;
        for (int n = parts.length - 1; n >= 1; n--) {
            String cn = String.join(".", java.util.Arrays.copyOfRange(parts, 0, n));
            try { c = Class.forName(cn); ci = n; break; } catch (Throwable ignored) { }
        }
        Object o = null;
        for (int k = ci; k < parts.length; k++) {
            Class<?> cc = o == null ? c : o.getClass();
            java.lang.reflect.Field f = null;
            for (Class<?> x = cc; x != null && f == null; x = x.getSuperclass()) {
                try { f = x.getDeclaredField(parts[k]); } catch (NoSuchFieldException ignored) { }
            }
            f.setAccessible(true);
            o = f.get(o);
        }
        return o;
    }

    static String show(Object v) {
        if (v instanceof int[]) return java.util.Arrays.toString((int[]) v);
        if (v instanceof short[]) return java.util.Arrays.toString((short[]) v);
        if (v instanceof byte[]) return java.util.Arrays.toString((byte[]) v);
        if (v instanceof boolean[]) return java.util.Arrays.toString((boolean[]) v);
        if (v instanceof Object[]) return java.util.Arrays.deepToString((Object[]) v);
        return String.valueOf(v);
    }

    public static void main(String[] a) throws Exception {
        DesktopRun p = new DesktopRun(new File(a[0]), new File(a[1]));
        if (a.length > 3) {
            for (String kv : a[3].split(",")) {
                String[] s = kv.split("=");
                Cheat.class.getField(s[0]).set(null, s[1].equals("true") ? (Object) true :
                        s[1].equals("false") ? (Object) false : (Object) Integer.parseInt(s[1]));
            }
        }
        String res = System.getProperty("res");
        if (res != null) { String[] r = res.split("x"); EventLoop.configure(Integer.parseInt(r[0]), Integer.parseInt(r[1])); }
        Launcher.start(p);
        EventLoop ev = EventLoop.get();
        for (String cmd : a[2].split(";")) {
            cmd = cmd.trim();
            if (cmd.isEmpty()) continue;
            if (cmd.startsWith("w")) Thread.sleep(Long.parseLong(cmd.substring(1)));
            else if (cmd.startsWith("k")) {
                int k = Integer.parseInt(cmd.substring(1));
                ev.keyDown(k); Thread.sleep(120); ev.keyUp(k); Thread.sleep(150);
            } else if (cmd.startsWith("h")) {
                String[] s = cmd.substring(1).split(":");
                int k = Integer.parseInt(s[0]);
                ev.keyDown(k); Thread.sleep(Long.parseLong(s[1])); ev.keyUp(k);
            } else if (cmd.startsWith("shot ")) p.shot(cmd.substring(5));
            else if (cmd.startsWith("d")) ev.keyDown(Integer.parseInt(cmd.substring(1)));
            else if (cmd.startsWith("u")) ev.keyUp(Integer.parseInt(cmd.substring(1)));
            else if (cmd.startsWith("print ")) {
                for (String f : cmd.substring(6).split(",")) {
                    String[] cf = f.split("\\.");
                    Object v = vn.hp.tgr.core.Game.get(cf[0], cf[1]);
                    if (v instanceof int[]) v = java.util.Arrays.toString((int[]) v);
                    if (v instanceof boolean[]) v = java.util.Arrays.toString((boolean[]) v);
                    System.out.println(f + " = " + v);
                }
            } else if (cmd.equals("testloot")) {
                Object d = resolve("jdev.CatMID.a.c.as");
                Object x = resolve("jdev.CatMID.a.c.as.x");
                java.util.Vector<?> z = (java.util.Vector<?>) resolve("jdev.CatMID.a.c.as.z");
                Object pl = vn.hp.tgr.core.Cheat.player();
                java.util.Vector<?> dd = (java.util.Vector<?>) resolve("jdev.CatMID.a.c.as.x.d");
                System.out.println("monsters=" + z.size() + " drops before=" + dd.size());
                for (Object m : z) {
                    if (m == pl) continue;
                    java.lang.reflect.Field fu = Class.forName("o").getDeclaredField("U");
                    fu.setAccessible(true);
                    byte[] u = (byte[]) fu.get(m);
                    if (u.length < 25) continue;
                    System.out.println("monster U14-19=" + u[14] + "," + u[15] + "," + u[16] + "," + u[17] + "," + u[18] + "," + u[19]);
                    vn.hp.tgr.core.Hook.loot(x, m);
                    break;
                }
                System.out.println("drops after=" + dd.size());
                for (Object o : dd) System.out.println("  drop " + java.util.Arrays.toString((short[]) o));
                System.out.println("pickup...");
                vn.hp.tgr.core.Hook.pickup(pl, 500, 4, 1, false);
                System.out.println("exp...");
                vn.hp.tgr.core.Hook.exp(pl, 100, false);
                System.out.println("done");
            } else if (cmd.startsWith("tap ")) {
                String[] xy = cmd.substring(4).split(",");
                int[] keys = vn.hp.tgr.core.TapSelect.resolve(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
                System.out.println("tap -> " + java.util.Arrays.toString(keys));
                if (keys != null) for (int k : keys) { ev.keyDown(k); Thread.sleep(70); ev.keyUp(k); Thread.sleep(120); }
            } else if (cmd.equals("texts")) {
                for (vn.hp.tgr.core.TextMap.Item t : vn.hp.tgr.core.TapSelect.lines())
                    System.out.println("  T[" + t.text + "] x=" + t.x + " y=" + t.y + " w=" + t.w + " h=" + t.h + " c=" + Integer.toHexString(t.color));
            } else if (cmd.equals("cheat")) {
                System.out.println("money=" + vn.hp.tgr.core.Cheat.money() + " hp=" + vn.hp.tgr.core.Cheat.hp() + "/" + vn.hp.tgr.core.Cheat.hpMax()
                        + " mp=" + vn.hp.tgr.core.Cheat.mp() + " lv=" + vn.hp.tgr.core.Cheat.level() + " str=" + vn.hp.tgr.core.Cheat.str()
                        + " pts=" + vn.hp.tgr.core.Cheat.statPoints() + " inPlay=" + vn.hp.tgr.core.Cheat.inPlay());
            } else if (cmd.startsWith("pi ")) {
                for (String f : cmd.substring(3).split(",")) System.out.println(f + " = " + show(resolve(f)));
            } else if (cmd.startsWith("si ")) {
                String[] kv = cmd.substring(3).split("=");
                int dot = kv[0].lastIndexOf('.');
                Object o = resolve(kv[0].substring(0, dot));
                java.lang.reflect.Field fl = o.getClass().getDeclaredField(kv[0].substring(dot + 1));
                fl.setAccessible(true);
                Class<?> t = fl.getType();
                if (t == int.class) fl.setInt(o, Integer.parseInt(kv[1]));
                else if (t == short.class) fl.setShort(o, Short.parseShort(kv[1]));
                else if (t == byte.class) fl.setByte(o, Byte.parseByte(kv[1]));
                else if (t == boolean.class) fl.setBoolean(o, Boolean.parseBoolean(kv[1]));
                else if (t == long.class) fl.setLong(o, Long.parseLong(kv[1]));
            } else if (cmd.startsWith("set ")) {
                String[] s = cmd.substring(4).split("=");
                String[] cf = s[0].split("\\.");
                vn.hp.tgr.core.Game.setInt(cf[0], cf[1], Integer.parseInt(s[1]));
            }
        }
        System.exit(0);
    }
}
