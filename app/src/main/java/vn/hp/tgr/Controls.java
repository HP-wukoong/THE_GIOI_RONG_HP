package vn.hp.tgr;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** Mô hình nút điều khiển cảm ứng: chức năng, vị trí, cỡ, độ mờ. Lưu dạng JSON. */
final class Controls {

    /** Chức năng gán được cho nút. */
    static final class Func {
        final String id, name;
        final int[] keys;      // phím MIDP gửi khi giữ nút
        final boolean turbo;   // tự bấm lặp khi giữ
        final int special;     // 0 = phím; 1 = mở bảng HP
        Func(String id, String name, int[] keys, boolean turbo, int special) {
            this.id = id; this.name = name; this.keys = keys; this.turbo = turbo; this.special = special;
        }
    }

    static final Func[] FUNCS = {
            new Func("attack", "Đánh", new int[]{-5}, false, 0),
            new Func("turbo", "Đánh liên tục", new int[]{-5}, true, 0),
            new Func("sk1", "Kỹ năng 1 (phím 1)", new int[]{49}, false, 0),
            new Func("sk2", "Kỹ năng 2 (phím 3)", new int[]{51}, false, 0),
            new Func("sk3", "Kỹ năng 3 (phím 7)", new int[]{55}, false, 0),
            new Func("sk4", "Kỹ năng 4 (phím 9)", new int[]{57}, false, 0),
            new Func("it1", "Vật phẩm nhanh ★", new int[]{42}, false, 0),
            new Func("it2", "Vật phẩm nhanh #", new int[]{35}, false, 0),
            new Func("transform", "Biến hình rồng (phím 0)", new int[]{48}, false, 0),
            new Func("menu", "Menu / Chọn", new int[]{-6}, false, 0),
            new Func("back", "Quay lại", new int[]{-7}, false, 0),
            new Func("up", "Lên", new int[]{-1}, false, 0),
            new Func("down", "Xuống", new int[]{-2}, false, 0),
            new Func("left", "Sang trái", new int[]{-3}, false, 0),
            new Func("right", "Sang phải", new int[]{-4}, false, 0),
            new Func("panel", "Bảng HP ⚙", new int[0], false, 1),
            new Func("k2", "Phím 2", new int[]{50}, false, 0),
            new Func("k4", "Phím 4", new int[]{52}, false, 0),
            new Func("k5", "Phím 5", new int[]{53}, false, 0),
            new Func("k6", "Phím 6", new int[]{54}, false, 0),
            new Func("k8", "Phím 8", new int[]{56}, false, 0),
    };

    static Func func(String id) {
        for (Func f : FUNCS) if (f.id.equals(id)) return f;
        return FUNCS[0];
    }

    /** Một nút. Toạ độ tâm theo tỉ lệ màn (0..1), cỡ = đường kính / cạnh ngắn màn. */
    static final class Ctl {
        boolean joystick;
        String func = "attack";
        float cx, cy, size, alpha = 1f;
        // trạng thái chạy
        boolean down;
        float knobX, knobY;
        int lastDir;

        Ctl copy() {
            Ctl c = new Ctl();
            c.joystick = joystick; c.func = func; c.cx = cx; c.cy = cy; c.size = size; c.alpha = alpha;
            return c;
        }
    }

    final ArrayList<Ctl> list = new ArrayList<>();

    private static Ctl btn(String f, float cx, float cy, float size) {
        Ctl c = new Ctl();
        c.func = f; c.cx = cx; c.cy = cy; c.size = size;
        return c;
    }

    /** Bố cục mặc định, kích thước vừa phải hơn ảnh mẫu. aspect = rộng / cao của màn. */
    static Controls defaults(float aspect) {
        Controls k = new Controls();
        float W = Math.max(aspect, 1f), H = 1f; // đơn vị = chiều cao màn (màn ngang)
        Ctl joy = new Ctl();
        joy.joystick = true;
        joy.size = 0.36f;
        joy.cx = (0.07f + joy.size / 2f) / W;
        joy.cy = (H - 0.07f - joy.size / 2f) / H;
        k.list.add(joy);

        float atk = 0.22f;
        float ax = W - 0.06f - atk / 2f, ay = H - 0.09f - atk / 2f;
        k.list.add(btn("attack", ax / W, ay / H, atk));
        float sk = 0.13f, r = atk / 2f + sk / 2f + 0.04f;
        String[] arc = {"sk1", "sk2", "sk3", "sk4"};
        double[] ang = {180, 212, 244, 276};
        for (int i = 0; i < arc.length; i++) {
            double a = Math.toRadians(ang[i]);
            float x = ax + (float) Math.cos(a) * r, y = ay + (float) Math.sin(a) * r;
            k.list.add(btn(arc[i], x / W, y / H, sk));
        }
        float pot = 0.115f;
        float py = ay - r - sk / 2f - 0.07f - pot / 2f;
        k.list.add(btn("it1", (W - 0.05f - pot / 2f) / W, py / H, pot));
        k.list.add(btn("it2", (W - 0.05f - pot * 1.7f) / W, (py + 0.03f) / H, pot));
        k.list.add(btn("transform", (0.07f + pot / 2f) / W, (H - 0.07f - 0.36f - 0.06f - pot / 2f) / H, pot));

        float top = 0.085f, tsz = 0.10f;
        k.list.add(btn("back", (W - 0.04f - tsz / 2f) / W, top, tsz));
        k.list.add(btn("menu", (W - 0.06f - tsz * 1.5f) / W, top, tsz));
        k.list.add(btn("panel", (W - 0.08f - tsz * 2.5f) / W, top, tsz * 0.9f));
        return k;
    }

    // ================= lưu / đọc =================
    String toJson() {
        JSONArray a = new JSONArray();
        try {
            for (Ctl c : list) {
                JSONObject o = new JSONObject();
                o.put("j", c.joystick);
                o.put("f", c.func);
                o.put("x", (double) c.cx);
                o.put("y", (double) c.cy);
                o.put("s", (double) c.size);
                o.put("a", (double) c.alpha);
                a.put(o);
            }
        } catch (Exception ignored) { }
        return a.toString();
    }

    static Controls fromJson(String s) {
        Controls k = new Controls();
        try {
            JSONArray a = new JSONArray(s);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Ctl c = new Ctl();
                c.joystick = o.optBoolean("j");
                c.func = o.optString("f", "attack");
                c.cx = (float) o.optDouble("x", 0.5);
                c.cy = (float) o.optDouble("y", 0.5);
                c.size = (float) o.optDouble("s", 0.12);
                c.alpha = (float) o.optDouble("a", 1);
                k.list.add(c);
            }
        } catch (Exception e) {
            return null;
        }
        return k.list.isEmpty() ? null : k;
    }

    static String key(boolean land) { return land ? "tgr_layout_ngang_v1" : "tgr_layout_doc_v1"; }

    static Controls load(SharedPreferences p, float aspect) {
        String s = p.getString(key(aspect >= 1f), null);
        Controls k = s == null ? null : fromJson(s);
        return k != null ? k : defaults(aspect);
    }

    void save(SharedPreferences p, float aspect) {
        p.edit().putString(key(aspect >= 1f), toJson()).apply();
    }
}
