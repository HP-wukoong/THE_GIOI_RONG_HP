package vn.hp.tgr;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

import javax.microedition.media.Manager;

import vn.hp.tgr.core.Cheat;

/** Bảng "⚙ HP": chỉnh thông số, rơi đồ, cửa hàng miễn phí, cài đặt điều khiển. */
final class HPMenu {
    private static final int BG = 0xF2141821, CARD = 0xFF1E2430, ACCENT = 0xFFFFB020, TXT = 0xFFECEFF4, SUB = 0xFF9AA3B2;

    private final MainActivity act;
    private final GameView view;
    private final SharedPreferences prefs;
    private final Runnable onClosed;
    private Dialog dlg;
    private TextView stats;
    private final float dp;

    HPMenu(MainActivity a, GameView v, SharedPreferences p, Runnable onClosed) {
        act = a;
        view = v;
        prefs = p;
        this.onClosed = onClosed;
        dp = a.getResources().getDisplayMetrics().density;
    }

    void show() {
        Cheat.paused = true;
        dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView sv = new ScrollView(act);
        LinearLayout root = col();
        root.setPadding(px(14), px(12), px(14), px(18));
        sv.addView(root);

        TextView title = new TextView(act);
        title.setText("THẾ GIỚI RỒNG · HP");
        title.setTextColor(ACCENT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);
        root.addView(small("Bản dựng lại offline · Chủ sở hữu: Nguyễn Hồ Hoài Phúc"));

        stats = new TextView(act);
        stats.setTextColor(TXT);
        stats.setTextSize(14);
        stats.setPadding(px(10), px(8), px(10), px(8));
        stats.setBackground(round(CARD, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(10);
        root.addView(stats, lp);
        refreshStats();

        if (!Cheat.inPlay()) {
            TextView w = small("⚠ Vào màn chơi rồi mở bảng này để chỉnh tiền / chỉ số nhân vật.");
            w.setTextColor(0xFFFF8A65);
            root.addView(w);
        }

        // ---------------- RƠI ĐỒ ----------------
        section(root, "RƠI ĐỒ KHI HẠ QUÁI");
        choice(root, "Tỉ lệ quái rơi đồ", new String[]{"Gốc", "25%", "50%", "75%", "100%"},
                new int[]{-1, 25, 50, 75, 100}, Cheat.dropRate, v -> Cheat.dropRate = v);
        choice(root, "Số món rơi mỗi con quái", new String[]{"1", "2", "3", "4", "5"},
                new int[]{1, 2, 3, 4, 5}, Cheat.dropCount, v -> Cheat.dropCount = v);
        choice(root, "Tiền vàng nhặt được", new String[]{"×1", "×2", "×5", "×10", "×50", "×100"},
                new int[]{1, 2, 5, 10, 50, 100}, Cheat.goldMul, v -> Cheat.goldMul = v);
        choice(root, "Số lượng vật phẩm nhặt được", new String[]{"×1", "×2", "×3", "×5", "×10"},
                new int[]{1, 2, 3, 5, 10}, Cheat.itemQty, v -> Cheat.itemQty = v);
        choice(root, "Hệ số kinh nghiệm (EXP)", new String[]{"×1", "×2", "×3", "×5", "×10", "×20"},
                new int[]{1, 2, 3, 5, 10, 20}, Cheat.expMul, v -> Cheat.expMul = v);

        // ---------------- NHÂN VẬT ----------------
        section(root, "NHÂN VẬT");
        numberRow(root, "Tiền vàng", Cheat::money, Cheat::setMoney);
        LinearLayout quick = row();
        quick.addView(btn("+10.000", () -> Cheat.setMoney(Cheat.money() + 10_000)));
        quick.addView(btn("+100.000", () -> Cheat.setMoney(Cheat.money() + 100_000)));
        quick.addView(btn("Tối đa", () -> Cheat.setMoney(999_999)));
        root.addView(quick);
        numberRow(root, "Máu tối đa (Hp)", Cheat::hpMax, Cheat::setHpMax);
        numberRow(root, "Sức mạnh (Str)", Cheat::str, v -> Cheat.setStat(7, v));
        numberRow(root, "Thể lực (Vit)", Cheat::vit, v -> Cheat.setStat(8, v));
        numberRow(root, "Nhanh nhẹn (Agi)", Cheat::agi, v -> Cheat.setStat(9, v));
        LinearLayout r2 = row();
        r2.addView(btn("Hồi đầy Hp/Mp", Cheat::heal));
        r2.addView(btn("+10 điểm tiềm năng", () -> Cheat.addStatPoints(10)));
        r2.addView(btn("+1000 EXP", () -> Cheat.addExp(1000)));
        root.addView(r2);
        toggle(root, "Bất tử (máu luôn đầy)", Cheat.godMode, v -> Cheat.godMode = v);
        toggle(root, "Mp luôn đầy (dùng kỹ năng thoải mái)", Cheat.infiniteMp, v -> Cheat.infiniteMp = v);
        toggle(root, "Khóa tiền tối thiểu 500.000", Cheat.lockMoney, v -> Cheat.lockMoney = v);

        section(root, "MUA TRANG BỊ");
        root.addView(small("• Có tiền thì vào Menu game → cửa hàng / thợ rèn mua & rèn trang bị như bình thường.\n"
                + "• Mục \"Cheat Game\" trong Menu game nhận ngay, không còn hộp thoại SMS của bản crack."));

        section(root, "TỐC ĐỘ");
        choice(root, "Tốc độ game", new String[]{"Chậm", "Thường", "Nhanh", "Rất nhanh"},
                new int[]{150, 100, 70, 45}, Cheat.speedPct, v -> Cheat.speedPct = v);
        LinearLayout r3 = row();
        r3.addView(btn("Lưu game ngay", () -> { Cheat.requestSave(); toast("Sẽ lưu khi tiếp tục chơi"); }));
        root.addView(r3);

        section(root, "NÚT CẢM ỨNG");
        Button edit = btn("✎  Chỉnh nút: di chuyển · cỡ · độ mờ · gán chức năng", () -> {
            close();
            act.startEditMode();
        });
        edit.setBackground(round(0xFF2B3A55, 10));
        root.addView(edit, new LinearLayout.LayoutParams(-1, px(48)));
        choice(root, "Độ rõ tất cả nút", new String[]{"30%", "50%", "70%", "85%", "100%"},
                new int[]{30, 50, 70, 85, 100}, Math.round(view.globalAlpha * 100), v -> {
                    view.globalAlpha = v / 100f; prefs.edit().putInt("galpha", v).apply(); view.invalidate();
                });
        toggle(root, "Cần di chuyển nổi (chạm đâu bên trái hiện cần ở đó)", view.floatingStick, v -> {
            view.floatingStick = v; prefs.edit().putBoolean("float", v).apply();
        });
        toggle(root, "Rung khi bấm nút", view.vibrate, v -> {
            view.vibrate = v; prefs.edit().putBoolean("vibrate", v).apply();
        });

        section(root, "MÀN HÌNH & ÂM THANH");
        choice(root, "Khung hình", new String[]{"Vừa khung (đúng tỉ lệ)", "Kéo giãn toàn màn", "Phóng to phủ kín"},
                new int[]{0, 1, 2}, view.scaleMode, v -> {
                    view.scaleMode = v; prefs.edit().putInt("scale", v).apply(); view.relayout();
                });
        toggle(root, "Làm mịn hình (tắt = điểm ảnh sắc nét)", view.smooth, v -> {
            view.smooth = v; prefs.edit().putBoolean("smooth", v).apply(); view.invalidate();
        });
        choice(root, "Âm lượng nhạc", new String[]{"Tắt", "25%", "50%", "75%", "100%", "Theo game"},
                new int[]{0, 25, 50, 75, 100, -1}, prefs.getInt("vol", -1), v -> {
                    prefs.edit().putInt("vol", v).apply(); Manager.masterVolume = v; Manager.Registry.refreshVolume();
                });

        section(root, "HƯỚNG DẪN");
        root.addView(small("• Cần bên trái: đi 4 hướng · Kiếm: đánh · ×3: đánh liên tục khi giữ\n"
                + "• 4 nút sét: kỹ năng gán ở phím 1 / 3 / 7 / 9 (gán trong Menu game → Kỹ năng)\n"
                + "• Lọ đỏ / xanh: vật phẩm nhanh ★ / # (số = số lượng còn)\n"
                + "• Cánh rồng: biến hình (phím 0) · ≡ Menu/Chọn · ↶ Quay lại · ⚙ bảng này\n"
                + "• Chạm thẳng vào chữ trên màn: lời thoại = qua câu, \"Đồng Ý / Quay Lại\" = bấm nút đó,\n"
                + "  mục trong danh sách = chọn mục đó · Ở menu cũng dùng cần + nút kiếm (OK) được\n"
                + "• Tay cầm Bluetooth / bàn phím: WASD, J đánh, Q/E phím mềm, 0–9"));

        Button close = btn("▶  TIẾP TỤC CHƠI", this::close);
        close.setTextSize(16);
        close.setBackground(round(ACCENT, 12));
        close.setTextColor(0xFF1A1A1A);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, px(52));
        cl.topMargin = px(18);
        root.addView(close, cl);

        dlg.setContentView(sv);
        dlg.setOnDismissListener(d -> {
            Cheat.save();
            Cheat.paused = false;
            onClosed.run();
        });
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(round(BG, 18));
            w.setLayout(Math.min(act.getResources().getDisplayMetrics().widthPixels - px(16), px(560)),
                    (int) (act.getResources().getDisplayMetrics().heightPixels * 0.86f));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.55f);
        }
        dlg.show();
    }

    void close() { if (dlg != null) dlg.dismiss(); }

    private void refreshStats() {
        if (!Cheat.inPlay()) { stats.setText("Chưa vào màn chơi"); return; }
        stats.setText(String.format(java.util.Locale.ROOT,
                "💰 Vàng: %,d    ⭐ Cấp: %d\n❤ Hp: %d / %d    💧 Mp: %d\n⚔ Str %d · Vit %d · Agi %d · Điểm: %d",
                Cheat.money(), Cheat.level(), Cheat.hp(), Cheat.hpMax(), Cheat.mp(),
                Cheat.str(), Cheat.vit(), Cheat.agi(), Cheat.statPoints()));
    }

    // ================= dựng giao diện =================
    interface IntSet { void set(int v); }
    interface IntGet { int get(); }
    interface BoolSet { void set(boolean v); }

    private void section(LinearLayout root, String t) {
        TextView tv = new TextView(act);
        tv.setText(t);
        tv.setTextColor(ACCENT);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(18);
        lp.bottomMargin = px(4);
        root.addView(tv, lp);
    }

    private TextView small(String t) {
        TextView tv = new TextView(act);
        tv.setText(t);
        tv.setTextColor(SUB);
        tv.setTextSize(12);
        tv.setPadding(0, px(4), 0, px(2));
        return tv;
    }

    private LinearLayout col() {
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setPadding(0, px(3), 0, px(3));
        return l;
    }

    private Button btn(String t, Runnable r) {
        Button b = new Button(act);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextColor(TXT);
        b.setTextSize(13);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(px(6), px(8), px(6), px(8));
        b.setBackground(round(CARD, 10));
        b.setOnClickListener(v -> {
            try { r.run(); } catch (Throwable e) { toast("Lỗi: " + e.getMessage()); }
            refreshStats();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(px(3), 0, px(3), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void choice(LinearLayout root, String label, String[] names, int[] vals, int cur, IntSet set) {
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(TXT);
        tv.setTextSize(14);
        tv.setPadding(0, px(6), 0, px(2));
        root.addView(tv);
        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = row();
        hs.addView(r);
        ArrayList<Button> bs = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int v = vals[i];
            Button b = new Button(act);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextSize(13);
            b.setMinWidth(px(52));
            b.setMinimumWidth(px(52));
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setPadding(px(10), px(7), px(10), px(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, 0, px(6), 0);
            r.addView(b, lp);
            bs.add(b);
            b.setOnClickListener(x -> {
                set.set(v);
                for (int j = 0; j < bs.size(); j++) style(bs.get(j), vals[j] == v);
                Cheat.save();
            });
        }
        for (int i = 0; i < vals.length; i++) style(bs.get(i), vals[i] == cur);
        root.addView(hs);
    }

    private void style(Button b, boolean on) {
        b.setBackground(round(on ? ACCENT : CARD, 18));
        b.setTextColor(on ? 0xFF1A1A1A : TXT);
    }

    private void toggle(LinearLayout root, String label, boolean cur, BoolSet set) {
        Switch s = new Switch(act);
        s.setText(label);
        s.setTextColor(TXT);
        s.setTextSize(14);
        s.setChecked(cur);
        s.setPadding(0, px(8), 0, px(8));
        s.setOnCheckedChangeListener((v, on) -> { set.set(on); Cheat.save(); refreshStats(); });
        root.addView(s, new LinearLayout.LayoutParams(-1, -2));
    }

    private void numberRow(LinearLayout root, String label, IntGet get, IntSet set) {
        LinearLayout r = row();
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(TXT);
        tv.setTextSize(14);
        r.addView(tv, new LinearLayout.LayoutParams(0, -2, 1.1f));
        EditText e = new EditText(act);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        int v0 = 0;
        try { v0 = get.get(); } catch (Throwable ignored) { }
        e.setText(String.valueOf(v0));
        e.setTextColor(TXT);
        e.setTextSize(14);
        e.setSelectAllOnFocus(true);
        e.setBackground(round(0xFF0F131A, 8));
        e.setPadding(px(8), px(6), px(8), px(6));
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(0, -2, 1.2f);
        el.setMargins(px(4), 0, px(4), 0);
        r.addView(e, el);
        Button b = btn("Đặt", () -> {
            String t = e.getText().toString().trim();
            if (t.isEmpty()) return;
            long v = Long.parseLong(t.length() > 10 ? t.substring(0, 10) : t);
            set.set((int) Math.min(v, 99_999_999L));
            toast(label + ": " + v);
        });
        r.addView(b, new LinearLayout.LayoutParams(0, -2, 0.6f));
        root.addView(r);
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(px(radiusDp));
        return g;
    }

    private void toast(String s) { Toast.makeText(act, s, Toast.LENGTH_SHORT).show(); }

    private int px(float d) { return Math.round(d * dp); }
}
