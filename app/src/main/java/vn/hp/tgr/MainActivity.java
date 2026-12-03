package vn.hp.tgr;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import javax.microedition.media.Manager;

import vn.hp.tgr.core.Cheat;
import vn.hp.tgr.core.EventLoop;
import vn.hp.tgr.core.Launcher;

public final class MainActivity extends Activity implements GameView.Listener {
    private static AndroidPlatform platform;
    private static boolean started;

    private GameView view;
    private SharedPreferences prefs;
    private HPMenu menu;
    private LinearLayout editTop, editPanel;
    private TextView editTitle;
    private SeekBar sizeBar, alphaBar;
    private boolean landscape;
    private float aspect;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("hp", MODE_PRIVATE);
        landscape = true; // game gốc màn ngang 320x240
        setRequestedOrientation(landscape ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        // Độ phân giải game theo tỉ lệ màn hình thật -> phủ kín toàn màn.
        Point real = realSize();
        int lo = Math.min(real.x, real.y), hi = Math.max(real.x, real.y);
        aspect = landscape ? hi / (float) lo : lo / (float) hi;
        // Thế Giới Rồng vẽ cố định 320x240 (đã thử màn rộng: bản đồ lệch, hộp thoại mất).

        view = new GameView(this, this);
        view.initScreen(EventLoop.W, EventLoop.H);
        view.globalAlpha = prefs.getInt("galpha", 85) / 100f;
        view.smooth = prefs.getBoolean("smooth", false);
        view.vibrate = prefs.getBoolean("vibrate", true);
        view.floatingStick = prefs.getBoolean("float", false);
        view.scaleMode = prefs.getInt("scale", 0);
        view.controls = Controls.load(prefs, aspect);

        FrameLayout root = new FrameLayout(this);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        buildEditUi(root);
        setContentView(root);
        hideBars();

        Manager.masterVolume = prefs.getInt("vol", -1);
        if (platform == null) platform = new AndroidPlatform(this);
        platform.activity = this;
        platform.view = view;
        Launcher.start(platform);
        started = true;
        view.requestFocus();
    }

    private Point realSize() {
        Point pt = new Point();
        if (Build.VERSION.SDK_INT >= 30) {
            Rect r = getWindowManager().getMaximumWindowMetrics().getBounds();
            pt.set(r.width(), r.height());
        } else {
            getWindowManager().getDefaultDisplay().getRealSize(pt);
        }
        return pt;
    }

    private void hideBars() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) hideBars();
    }

    // ================= bảng HP =================
    @Override
    public void onOpenMenu() {
        if (view.editMode) return;
        view.releaseAll();
        if (menu == null) menu = new HPMenu(this, view, prefs, () -> { hideBars(); view.requestFocus(); });
        menu.show();
    }

    @Override
    public void onBackPressed() {
        if (view.editMode) { finishEditMode(); return; }
        onOpenMenu();
    }

    /** Khởi động lại toàn bộ game (đổi độ phân giải/hướng). Lưu game trước. */
    void restartGame() {
        Cheat.requestSave();
        Cheat.paused = false;
        view.postDelayed(() -> {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            PendingIntent pi = PendingIntent.getActivity(this, 7, i,
                    PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            am.set(AlarmManager.RTC, System.currentTimeMillis() + 400, pi);
            finishAndRemoveTask();
            android.os.Process.killProcess(android.os.Process.myPid());
        }, 600);
    }

    // ================= chỉnh nút =================
    private void buildEditUi(FrameLayout root) {
        float dp = getResources().getDisplayMetrics().density;
        editTop = new LinearLayout(this);
        editTop.setOrientation(LinearLayout.HORIZONTAL);
        editTop.setPadding(px(8), px(6), px(8), px(6));
        editTop.setBackground(round(0xE0141821, 14));
        editTop.addView(tbtn("+ Thêm nút", v -> addButton()));
        editTop.addView(tbtn("↺ Mặc định", v -> confirm("Đưa tất cả nút về vị trí mặc định?", () -> {
            view.controls = Controls.defaults(aspect);
            view.selected = null;
            onSelect(null);
            view.invalidate();
        })));
        Button done = tbtn("✓ Xong", v -> finishEditMode());
        done.setBackground(round(0xFFFFB020, 10));
        done.setTextColor(0xFF1A1A1A);
        editTop.addView(done);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tl.topMargin = px(10);
        root.addView(editTop, tl);

        editPanel = new LinearLayout(this);
        editPanel.setOrientation(LinearLayout.VERTICAL);
        editPanel.setPadding(px(12), px(8), px(12), px(8));
        editPanel.setBackground(round(0xE8141821, 14));
        editTitle = new TextView(this);
        editTitle.setTextColor(0xFFFFB020);
        editTitle.setTextSize(14);
        editPanel.addView(editTitle);
        LinearLayout r1 = new LinearLayout(this);
        r1.addView(tbtn("Đổi chức năng", v -> pickFunction()));
        r1.addView(tbtn("Nhân bản", v -> duplicate()));
        r1.addView(tbtn("Xóa nút", v -> deleteSelected()));
        editPanel.addView(r1);
        sizeBar = slider(editPanel, "Cỡ nút", 5, 60, v -> {
            if (view.selected != null) { view.selected.size = v / 100f; view.invalidate(); }
        });
        alphaBar = slider(editPanel, "Độ rõ", 10, 100, v -> {
            if (view.selected != null) { view.selected.alpha = v / 100f; view.invalidate(); }
        });
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(px(330), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        pl.bottomMargin = px(10);
        root.addView(editPanel, pl);
        editTop.setVisibility(View.GONE);
        editPanel.setVisibility(View.GONE);
    }

    void startEditMode() {
        view.releaseAll();
        Cheat.paused = true;
        view.editMode = true;
        view.selected = null;
        editTop.setVisibility(View.VISIBLE);
        onSelect(null);
        view.invalidate();
    }

    private void finishEditMode() {
        view.editMode = false;
        view.selected = null;
        view.controls.save(prefs, aspect);
        editTop.setVisibility(View.GONE);
        editPanel.setVisibility(View.GONE);
        Cheat.paused = false;
        view.invalidate();
    }

    @Override
    public void onSelect(Controls.Ctl c) {
        if (!view.editMode) return;
        if (c == null) { editPanel.setVisibility(View.GONE); return; }
        editPanel.setVisibility(View.VISIBLE);
        editTitle.setText(c.joystick ? "Cần di chuyển" : "Nút: " + Controls.func(c.func).name);
        sizeBar.setProgress(Math.round(c.size * 100) - 5);
        alphaBar.setProgress(Math.round(c.alpha * 100) - 10);
        // đẩy bảng lên trên nếu nút đang ở nửa dưới
        FrameLayout.LayoutParams pl = (FrameLayout.LayoutParams) editPanel.getLayoutParams();
        int g = (c.cy > 0.55f ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL;
        if (pl.gravity != g) {
            pl.gravity = g;
            pl.topMargin = c.cy > 0.55f ? px(70) : 0;
            pl.bottomMargin = c.cy > 0.55f ? 0 : px(10);
            editPanel.setLayoutParams(pl);
        }
    }

    private void addButton() {
        String[] names = new String[Controls.FUNCS.length];
        for (int i = 0; i < names.length; i++) names[i] = Controls.FUNCS[i].name;
        new AlertDialog.Builder(this).setTitle("Thêm nút chức năng").setItems(names, (d, which) -> {
            Controls.Ctl c = new Controls.Ctl();
            c.func = Controls.FUNCS[which].id;
            c.cx = 0.5f;
            c.cy = 0.5f;
            c.size = 0.12f;
            view.controls.list.add(c);
            view.selected = c;
            onSelect(c);
            view.invalidate();
        }).show();
    }

    private void pickFunction() {
        Controls.Ctl c = view.selected;
        if (c == null || c.joystick) return;
        String[] names = new String[Controls.FUNCS.length];
        int cur = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = Controls.FUNCS[i].name;
            if (Controls.FUNCS[i].id.equals(c.func)) cur = i;
        }
        new AlertDialog.Builder(this).setTitle("Gán chức năng").setSingleChoiceItems(names, cur, (d, which) -> {
            c.func = Controls.FUNCS[which].id;
            onSelect(c);
            view.invalidate();
            d.dismiss();
        }).show();
    }

    private void duplicate() {
        Controls.Ctl c = view.selected;
        if (c == null || c.joystick) return;
        Controls.Ctl n = c.copy();
        n.cx = Math.max(0.05f, c.cx - 0.08f);
        view.controls.list.add(n);
        view.selected = n;
        onSelect(n);
        view.invalidate();
    }

    private void deleteSelected() {
        Controls.Ctl c = view.selected;
        if (c == null) return;
        if (c.joystick) {
            confirm("Xóa cần di chuyển? (có thể lấy lại bằng Mặc định)", () -> removeSel(c));
        } else removeSel(c);
    }

    private void removeSel(Controls.Ctl c) {
        view.controls.list.remove(c);
        view.selected = null;
        onSelect(null);
        view.invalidate();
    }

    private void confirm(String msg, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(msg)
                .setPositiveButton("Đồng ý", (d, w) -> yes.run())
                .setNegativeButton("Hủy", null).show();
    }

    interface IntCb { void on(int v); }

    private SeekBar slider(LinearLayout parent, String label, int min, int max, IntCb cb) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(0xFFECEFF4);
        t.setTextSize(13);
        row.addView(t, new LinearLayout.LayoutParams(px(64), -2));
        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int v, boolean user) { if (user) cb.on(v + min); }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        row.addView(s, new LinearLayout.LayoutParams(0, px(36), 1f));
        parent.addView(row);
        return s;
    }

    private Button tbtn(String t, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(0xFFECEFF4);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(px(12), px(6), px(12), px(6));
        b.setBackground(round(0xFF2B3A55, 10));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(px(4), px(2), px(4), px(2));
        b.setLayoutParams(lp);
        return b;
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(px(r));
        return g;
    }

    private int px(float d) { return Math.round(d * getResources().getDisplayMetrics().density); }

    // ================= vòng đời =================
    @Override
    protected void onPause() {
        super.onPause();
        view.releaseAll();
        Cheat.requestSave();
        Cheat.paused = true;
        Manager.Registry.appPaused(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideBars();
        if (!view.editMode) Cheat.paused = false;
        Manager.Registry.appPaused(false);
    }

    @Override
    protected void onDestroy() {
        if (platform != null && platform.activity == this) {
            platform.view = null;
            platform.activity = null;
        }
        super.onDestroy();
    }
}
