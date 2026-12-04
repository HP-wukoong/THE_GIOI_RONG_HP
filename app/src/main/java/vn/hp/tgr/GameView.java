package vn.hp.tgr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.io.InputStream;
import java.util.HashMap;

import vn.hp.tgr.core.EventLoop;

/** Màn game toàn màn hình + lớp nút cảm ứng tùy biến (kiểu Ninja School Online). */
final class GameView extends View {
    interface Listener {
        void onOpenMenu();
        void onSelect(Controls.Ctl c);
    }

    static final int K_UP = -1, K_DOWN = -2, K_LEFT = -3, K_RIGHT = -4;

    private Bitmap screen;
    private int[] pending;
    private boolean hasPending;
    private final Rect src = new Rect();
    private final RectF gameRect = new RectF();
    private final Paint bmpPaint = new Paint();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ps = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spr = new Paint();
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());

    Controls controls;
    float globalAlpha = 0.85f;
    boolean smooth;
    boolean vibrate = true;
    boolean floatingStick;
    boolean editMode;
    Controls.Ctl selected;
    /** Game chỉ nhận 1 phím mỗi lúc: nhả phím này thì bấm lại phím còn đang giữ. */
    boolean singleKey = true;
    /** Cần điều khiển 4 hướng (game đi 4 hướng). */
    boolean fourWay = true;
    /** 0 = vừa khung giữ tỉ lệ, 1 = kéo giãn toàn màn, 2 = phóng to phủ kín (cắt mép). */
    int scaleMode;
    private final java.util.ArrayList<Integer> held = new java.util.ArrayList<>();

    private final SparseArray<Controls.Ctl> owner = new SparseArray<>();
    private final SparseArray<int[]> stickKeys = new SparseArray<>();
    private final int[] keyCount = new int[64];
    private int gamePointer = -1;
    private float dragDx, dragDy;
    private int pinchA = -1, pinchB = -1;
    private float pinchStart, pinchSize;

    private final HashMap<String, Bitmap> sprites = new HashMap<>();
    private long lastInfo;
    private int hpCount, mpCount, weaponIcon = 1;

    GameView(Context c, Listener l) {
        super(c);
        listener = l;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setBackgroundColor(Color.BLACK);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setFakeBoldText(true);
        ps.setStyle(Paint.Style.STROKE);
        spr.setFilterBitmap(false);
    }

    void initScreen(int w, int h) {
        screen = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        pending = new int[w * h];
        src.set(0, 0, w, h);
        layoutGame(getWidth(), getHeight());
    }

    // ================= khung hình =================
    void submit(int[] frame, int w, int h) {
        if (pending == null || pending.length != frame.length) return;
        synchronized (this) {
            System.arraycopy(frame, 0, pending, 0, pending.length);
            hasPending = true;
        }
        postInvalidateOnAnimation();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        layoutGame(w, h);
    }

    private void layoutGame(int w, int h) {
        if (screen == null || w == 0) return;
        if (scaleMode == 1) {
            gameRect.set(0, 0, w, h);
            return;
        }
        float sx = w / (float) screen.getWidth(), sy = h / (float) screen.getHeight();
        float s = scaleMode == 2 ? Math.max(sx, sy) : Math.min(sx, sy);
        float gw = screen.getWidth() * s, gh = screen.getHeight() * s;
        gameRect.set((w - gw) / 2f, (h - gh) / 2f, (w + gw) / 2f, (h + gh) / 2f);
    }

    void relayout() {
        layoutGame(getWidth(), getHeight());
        invalidate();
    }

    float aspect() { return getHeight() == 0 ? 2f : getWidth() / (float) getHeight(); }
    private float shortSide() { return Math.min(getWidth(), getHeight()); }
    private float cxPx(Controls.Ctl c) { return c.cx * getWidth(); }
    private float cyPx(Controls.Ctl c) { return c.cy * getHeight(); }
    private float rPx(Controls.Ctl c) { return c.size * shortSide() / 2f; }

    // ================= vẽ =================
    @Override
    protected void onDraw(Canvas c) {
        if (screen == null) return;
        synchronized (this) {
            if (hasPending) {
                screen.setPixels(pending, 0, screen.getWidth(), 0, 0, screen.getWidth(), screen.getHeight());
                hasPending = false;
            }
        }
        bmpPaint.setFilterBitmap(smooth);
        c.drawBitmap(screen, src, gameRect, bmpPaint);
        if (controls == null) return;
        refreshInfo();
        for (Controls.Ctl k : controls.list) {
            int a = (int) (255 * Math.max(0.08f, Math.min(1f, k.alpha * globalAlpha)));
            if (editMode) a = Math.max(a, 150);
            float r = rPx(k) * 1.3f;
            int save = c.saveLayerAlpha(cxPx(k) - r, cyPx(k) - r, cxPx(k) + r, cyPx(k) + r, a);
            if (k.joystick) drawStick(c, k);
            else drawButton(c, k);
            c.restoreToCount(save);
            if (editMode) drawEditMark(c, k);
        }
        if (editMode) {
            txt.setTextSize(dp(13));
            txt.setColor(0xFFFFC107);
            txt.setShadowLayer(dp(3), 0, 0, Color.BLACK);
            c.drawText("Kéo để di chuyển · Chạm để chọn · Hai ngón để phóng to / thu nhỏ",
                    getWidth() / 2f, getHeight() * 0.42f, txt);
            txt.clearShadowLayer();
        }
    }

    private void drawEditMark(Canvas c, Controls.Ctl k) {
        ps.setShader(null);
        ps.setStrokeWidth(dp(2));
        ps.setColor(k == selected ? 0xFFFFC107 : 0x99FFFFFF);
        ps.setPathEffect(k == selected ? null : new DashPathEffect(new float[]{dp(6), dp(5)}, 0));
        c.drawCircle(cxPx(k), cyPx(k), rPx(k) + dp(5), ps);
        ps.setPathEffect(null);
        txt.setTextSize(dp(11));
        txt.setColor(Color.WHITE);
        txt.setShadowLayer(dp(2), 0, 0, Color.BLACK);
        String n = k.joystick ? "Di chuyển" : Controls.func(k.func).name;
        c.drawText(n, cxPx(k), cyPx(k) + rPx(k) + dp(18), txt);
        txt.clearShadowLayer();
    }

    private void refreshInfo() {
        long now = System.currentTimeMillis();
        if (now - lastInfo < 400) return;
        lastInfo = now;
        hpCount = vn.hp.tgr.core.Cheat.hotkeyCount(4);
        mpCount = vn.hp.tgr.core.Cheat.hotkeyCount(5);
    }

    private void bronzeDisc(Canvas c, float x, float y, float r, boolean down) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(x, y - r * 0.3f, r * 1.2f,
                down ? new int[]{0xFF4A5E70, 0xFF1C2834} : new int[]{0xFF2E3B48, 0xFF0D141B},
                null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
        float rim = Math.max(dp(2), r * 0.09f);
        ps.setStrokeWidth(rim);
        ps.setShader(new LinearGradient(x, y - r, x, y + r,
                new int[]{0xFFF3D592, 0xFFB07A2E, 0xFF6B4416}, null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r - rim / 2f, ps);
        ps.setShader(null);
        ps.setStrokeWidth(Math.max(1, rim * 0.3f));
        ps.setColor(0xAA000000);
        c.drawCircle(x, y, r - rim * 1.1f, ps);
        if (down) {
            p.setColor(0x33FFE6A0);
            c.drawCircle(x, y, r * 0.92f, p);
        }
    }

    private void drawButton(Canvas c, Controls.Ctl k) {
        float x = cxPx(k), y = cyPx(k), r = rPx(k) * (k.down ? 0.94f : 1f);
        Controls.Func f = Controls.func(k.func);
        bronzeDisc(c, x, y, r, k.down);
        float ir = r * 0.62f;
        switch (f.id) {
            case "attack": sword(c, x, y, ir); break;
            case "turbo": sword(c, x, y, ir * 0.85f); badge(c, x + r * 0.45f, y + r * 0.55f, r, "×3"); break;
            case "sk1": skill(c, x, y, ir, 0xFF6EC6FF, "1"); break;
            case "sk2": skill(c, x, y, ir, 0xFFFF8A50, "3"); break;
            case "sk3": skill(c, x, y, ir, 0xFFB388FF, "7"); break;
            case "sk4": skill(c, x, y, ir, 0xFF69F0AE, "9"); break;
            case "it1":
                flask(c, x, y, ir, 0xFFE53935);
                if (hpCount >= 0) badge(c, x + r * 0.42f, y + r * 0.55f, r, String.valueOf(hpCount));
                break;
            case "it2":
                flask(c, x, y, ir, 0xFF1E88E5);
                if (mpCount >= 0) badge(c, x + r * 0.42f, y + r * 0.55f, r, String.valueOf(mpCount));
                break;
            case "transform": wing(c, x, y, ir); break;
            case "left": arrow(c, x, y, ir * 0.7f, 180); break;
            case "right": arrow(c, x, y, ir * 0.7f, 0); break;
            case "up": arrow(c, x, y, ir * 0.7f, 90); break;
            case "down": arrow(c, x, y, ir * 0.7f, 270); break;
            case "menu": hamburger(c, x, y, ir * 0.75f); break;
            case "back": backArrow(c, x, y, ir * 0.75f); break;
            case "panel": gear(c, x, y, ir * 0.72f); break;
            default:
                txt.setTextSize(ir * 1.2f);
                txt.setColor(0xFFF3D592);
                c.drawText(f.name.replace("Phím ", ""), x, y + ir * 0.42f, txt);
        }
    }

    /** Thanh kiếm chéo. */
    private void sword(Canvas c, float x, float y, float r) {
        c.save();
        c.rotate(-45, x, y);
        p.setShader(new LinearGradient(x - r * 0.12f, 0, x + r * 0.12f, 0,
                new int[]{0xFFE8F4FF, 0xFF9DB4C8}, null, Shader.TileMode.CLAMP));
        Path blade = new Path();
        blade.moveTo(x, y - r * 1.05f);
        blade.lineTo(x + r * 0.16f, y - r * 0.8f);
        blade.lineTo(x + r * 0.16f, y + r * 0.35f);
        blade.lineTo(x - r * 0.16f, y + r * 0.35f);
        blade.lineTo(x - r * 0.16f, y - r * 0.8f);
        blade.close();
        c.drawPath(blade, p);
        p.setShader(null);
        p.setColor(0xFFD4A548);
        c.drawRect(x - r * 0.5f, y + r * 0.35f, x + r * 0.5f, y + r * 0.5f, p);
        p.setColor(0xFF6B4416);
        c.drawRect(x - r * 0.1f, y + r * 0.5f, x + r * 0.1f, y + r * 0.9f, p);
        p.setColor(0xFFD4A548);
        c.drawCircle(x, y + r * 0.98f, r * 0.12f, p);
        c.restore();
    }

    /** Kỹ năng: quầng sáng màu + tia sét + số phím. */
    private void skill(Canvas c, float x, float y, float r, int color, String key) {
        p.setShader(new RadialGradient(x, y, r, new int[]{color, color & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
        Path bolt = new Path();
        bolt.moveTo(x + r * 0.15f, y - r * 0.75f);
        bolt.lineTo(x - r * 0.35f, y + r * 0.1f);
        bolt.lineTo(x - r * 0.02f, y + r * 0.1f);
        bolt.lineTo(x - r * 0.18f, y + r * 0.75f);
        bolt.lineTo(x + r * 0.38f, y - r * 0.12f);
        bolt.lineTo(x + r * 0.05f, y - r * 0.12f);
        bolt.close();
        p.setColor(0xFFFFFFFF);
        c.drawPath(bolt, p);
        badge(c, x + r * 0.62f, y + r * 0.85f, r * 1.4f, key);
    }

    /** Lọ thuốc. */
    private void flask(Canvas c, float x, float y, float r, int color) {
        p.setColor(0xFFCFD8DC);
        c.drawRect(x - r * 0.18f, y - r * 0.85f, x + r * 0.18f, y - r * 0.45f, p);
        p.setColor(0xFF8D6E63);
        c.drawRect(x - r * 0.22f, y - r * 0.95f, x + r * 0.22f, y - r * 0.8f, p);
        p.setShader(new RadialGradient(x - r * 0.2f, y + r * 0.05f, r * 0.8f,
                new int[]{0xFFFFFFFF, color, 0xFF000000 | (color & 0x7F7F7F)}, new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y + r * 0.15f, r * 0.62f, p);
        p.setShader(null);
    }

    /** Đôi cánh rồng (biến hình). */
    private void wing(Canvas c, float x, float y, float r) {
        glyphPaint();
        p.setColor(0xFFF3D592);
        for (int s = -1; s <= 1; s += 2) {
            Path w = new Path();
            w.moveTo(x, y + r * 0.1f);
            w.quadTo(x + s * r * 0.4f, y - r * 0.9f, x + s * r, y - r * 0.6f);
            w.lineTo(x + s * r * 0.75f, y - r * 0.15f);
            w.lineTo(x + s * r * 0.85f, y + r * 0.2f);
            w.lineTo(x + s * r * 0.45f, y + r * 0.15f);
            w.lineTo(x + s * r * 0.4f, y + r * 0.55f);
            w.close();
            c.drawPath(w, p);
        }
        c.drawCircle(x, y + r * 0.2f, r * 0.16f, p);
    }

    private void drawStick(Canvas c, Controls.Ctl k) {
        float x = cxPx(k), y = cyPx(k), r = rPx(k);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(x, y, r, new int[]{0xCC0E2A33, 0xEE0A1218}, null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
        ps.setStrokeWidth(Math.max(dp(2), r * 0.05f));
        ps.setShader(new LinearGradient(x, y - r, x, y + r,
                new int[]{0xFFF3D592, 0xFFB07A2E, 0xFF6B4416}, null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r * 0.97f, ps);
        ps.setShader(null);
        ps.setStrokeWidth(Math.max(1, r * 0.015f));
        ps.setColor(0x6650D0E0);
        c.drawCircle(x, y, r * 0.72f, ps);
        for (int i = 0; i < 4; i++) {
            boolean on = (i == 0 && isDown(K_RIGHT)) || (i == 1 && isDown(K_UP))
                    || (i == 2 && isDown(K_LEFT)) || (i == 3 && isDown(K_DOWN));
            double a = Math.toRadians(-i * 90);
            float ax = x + (float) Math.cos(a) * r * 0.84f, ay = y + (float) Math.sin(a) * r * 0.84f;
            p.setColor(on ? 0xFFFFE08A : 0xFFB89A62);
            Path t = new Path();
            float s = r * 0.12f;
            t.moveTo(ax + (float) Math.cos(a) * s, ay + (float) Math.sin(a) * s);
            t.lineTo(ax + (float) Math.cos(a + 2.3) * s, ay + (float) Math.sin(a + 2.3) * s);
            t.lineTo(ax + (float) Math.cos(a - 2.3) * s, ay + (float) Math.sin(a - 2.3) * s);
            t.close();
            c.drawPath(t, p);
        }
        float kx = k.down ? k.knobX : x, ky = k.down ? k.knobY : y;
        bronzeDisc(c, kx, ky, r * 0.36f, k.down);
        shuriken(c, kx, ky, r * 0.2f);
    }

    private void shuriken(Canvas c, float x, float y, float r) {
        Path s = new Path();
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45 - 90);
            float rr = (i % 2 == 0) ? r : r * 0.32f;
            float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
            if (i == 0) s.moveTo(px, py); else s.lineTo(px, py);
        }
        s.close();
        p.setShader(new LinearGradient(x, y - r, x, y + r, new int[]{0xFFE0E6EC, 0xFF7C8A96}, null, Shader.TileMode.CLAMP));
        c.drawPath(s, p);
        p.setShader(null);
        p.setColor(0xFF1B252E);
        c.drawCircle(x, y, r * 0.18f, p);
    }

    private void drawSprite(Canvas c, Bitmap b, float x, float y, float box) {
        if (b == null) return;
        float s = box / Math.max(b.getWidth(), b.getHeight());
        float w = b.getWidth() * s, h = b.getHeight() * s;
        c.drawBitmap(b, null, new RectF(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f), spr);
    }

    /** Ảnh bình: dải 3 khung 13x15, lấy khung to nhất. */
    private void drawPotion(Canvas c, Bitmap b, float x, float y, float box) {
        if (b == null) return;
        Rect s = new Rect(0, 30, 13, 45);
        float sc = box * 1.25f / 15f;
        c.drawBitmap(b, s, new RectF(x - 6.5f * sc, y - 7.5f * sc, x + 6.5f * sc, y + 7.5f * sc), spr);
    }

    private void badge(Canvas c, float x, float y, float r, String t) {
        txt.setTextSize(Math.max(dp(9), r * 0.36f));
        txt.setStyle(Paint.Style.STROKE);
        txt.setStrokeWidth(dp(3));
        txt.setColor(0xFF000000);
        c.drawText(t, x, y, txt);
        txt.setStyle(Paint.Style.FILL);
        txt.setColor(Color.WHITE);
        c.drawText(t, x, y, txt);
    }

    private void glyphPaint() {
        ps.setShader(null);
        ps.setColor(0xFFF3D592);
        ps.setStrokeCap(Paint.Cap.ROUND);
        ps.setStrokeJoin(Paint.Join.ROUND);
    }

    private void chevrons(Canvas c, float x, float y, float r, int deg) {
        glyphPaint();
        ps.setStrokeWidth(r * 0.2f);
        double a = Math.toRadians(-deg);
        for (int i = 0; i < 2; i++) {
            float off = (i == 0 ? -0.22f : 0.22f) * r;
            float cx = x - (float) Math.cos(a) * off, cy = y - (float) Math.sin(a) * off;
            Path t = new Path();
            t.moveTo(cx + (float) Math.cos(a + 2.3) * r * 0.55f, cy + (float) Math.sin(a + 2.3) * r * 0.55f);
            t.lineTo(cx + (float) Math.cos(a) * r * 0.2f, cy + (float) Math.sin(a) * r * 0.2f);
            t.lineTo(cx + (float) Math.cos(a - 2.3) * r * 0.55f, cy + (float) Math.sin(a - 2.3) * r * 0.55f);
            c.drawPath(t, ps);
        }
    }

    private void arrow(Canvas c, float x, float y, float r, int deg) {
        glyphPaint();
        ps.setStrokeWidth(Math.max(dp(1.5f), r * 0.22f));
        double a = Math.toRadians(-deg);
        float hx = x + (float) Math.cos(a) * r, hy = y + (float) Math.sin(a) * r;
        c.drawLine(x - (float) Math.cos(a) * r, y - (float) Math.sin(a) * r, hx, hy, ps);
        Path t = new Path();
        t.moveTo(hx + (float) Math.cos(a + 2.5) * r * 0.6f, hy + (float) Math.sin(a + 2.5) * r * 0.6f);
        t.lineTo(hx, hy);
        t.lineTo(hx + (float) Math.cos(a - 2.5) * r * 0.6f, hy + (float) Math.sin(a - 2.5) * r * 0.6f);
        c.drawPath(t, ps);
    }

    private void hamburger(Canvas c, float x, float y, float r) {
        glyphPaint();
        ps.setStrokeWidth(r * 0.24f);
        for (int i = -1; i <= 1; i++) c.drawLine(x - r * 0.75f, y + i * r * 0.55f, x + r * 0.75f, y + i * r * 0.55f, ps);
    }

    private void backArrow(Canvas c, float x, float y, float r) {
        glyphPaint();
        ps.setStrokeWidth(r * 0.22f);
        RectF o = new RectF(x - r * 0.7f, y - r * 0.55f, x + r * 0.8f, y + r * 0.85f);
        c.drawArc(o, 200, 250, false, ps);
        float hx = x - r * 0.62f, hy = y - r * 0.05f;
        c.drawLine(hx, hy, hx - r * 0.05f, hy - r * 0.55f, ps);
        c.drawLine(hx, hy, hx + r * 0.5f, hy - r * 0.15f, ps);
    }

    private void gear(Canvas c, float x, float y, float r) {
        glyphPaint();
        ps.setStrokeWidth(r * 0.22f);
        c.drawCircle(x, y, r * 0.55f, ps);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45);
            c.drawLine(x + (float) Math.cos(a) * r * 0.75f, y + (float) Math.sin(a) * r * 0.75f,
                    x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, ps);
        }
        p.setColor(0xFFF3D592);
        c.drawCircle(x, y, r * 0.16f, p);
    }

    private Bitmap sprite(String path) {
        if (sprites.containsKey(path)) return sprites.get(path);
        Bitmap b = null;
        try (InputStream in = getContext().getAssets().open("game/" + path)) {
            b = BitmapFactory.decodeStream(in);
        } catch (Exception ignored) { }
        sprites.put(path, b);
        return b;
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    // ================= phím =================
    private boolean isDown(int key) {
        int i = idx(key);
        return i >= 0 && keyCount[i] > 0;
    }

    private static int idx(int key) {
        if (key < 0 && key >= -10) return -key;
        if (key >= 35 && key <= 57) return 11 + key - 35;
        return -1;
    }

    private void press(int key) {
        int i = idx(key);
        if (i < 0) return;
        if (keyCount[i]++ == 0) {
            held.remove(Integer.valueOf(key));
            held.add(key);
            if (singleKey) syncSingle(); else EventLoop.get().keyDown(key);
        }
    }

    private void release(int key) {
        int i = idx(key);
        if (i < 0 || keyCount[i] == 0) return;
        if (--keyCount[i] == 0) {
            held.remove(Integer.valueOf(key));
            if (singleKey) syncSingle(); else EventLoop.get().keyUp(key);
        }
    }

    /** Phím đang "nhấn" trong game (chế độ 1 phím). */
    private int sentKey;

    /**
     * Game chỉ nhớ 1 phím: nhả phím nào cũng làm mất phím đang giữ, và bấm lại đúng phím đó
     * thì game bỏ qua. Nên chỉ gửi khi phím trên cùng thay đổi: nhả phím cũ TRƯỚC rồi mới bấm phím mới.
     */
    private void syncSingle() {
        int top = held.isEmpty() ? 0 : held.get(held.size() - 1);
        if (top == sentKey) return;
        if (sentKey != 0) EventLoop.get().keyUp(sentKey);
        if (top != 0) EventLoop.get().keyDown(top);
        sentKey = top;
    }

    void releaseAll() {
        for (int i = owner.size() - 1; i >= 0; i--) endControl(owner.valueAt(i), owner.keyAt(i), true);
        owner.clear();
        stickKeys.clear();
        held.clear();
        if (singleKey && sentKey != 0) {
            EventLoop.get().keyUp(sentKey);
            sentKey = 0;
            java.util.Arrays.fill(keyCount, 0);
        }
        for (int i = 0; i < keyCount.length; i++) {
            if (keyCount[i] > 0) {
                int key = i <= 10 ? -i : i - 11 + 35;
                EventLoop.get().keyUp(key);
            }
            keyCount[i] = 0;
        }
        if (controls != null) for (Controls.Ctl k : controls.list) k.down = false;
        stopTurbo();
        invalidate();
    }

    private void haptic() {
        if (vibrate) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    // ---- đánh liên tục ----
    private boolean turboOn, turboPhase;
    private final Runnable turboTick = new Runnable() {
        @Override public void run() {
            if (!turboOn) return;
            if (turboPhase) release(-5); else press(-5);
            turboPhase = !turboPhase;
            main.postDelayed(this, 90);
        }
    };

    private void stopTurbo() {
        if (!turboOn) return;
        turboOn = false;
        main.removeCallbacks(turboTick);
        if (turboPhase) release(-5);
        turboPhase = false;
    }

    // ================= chạm =================
    private Controls.Ctl hit(float x, float y) {
        if (controls == null) return null;
        Controls.Ctl best = null;
        float bestD = Float.MAX_VALUE;
        for (Controls.Ctl k : controls.list) {
            float d = (float) Math.hypot(x - cxPx(k), y - cyPx(k));
            float lim = rPx(k) * (k.joystick ? 1.25f : 1.1f) + dp(4);
            if (d <= lim && d / lim < bestD) { best = k; bestD = d / lim; }
        }
        if (best == null && floatingStick && !editMode
                && x < getWidth() * 0.42f && y > getHeight() * 0.3f) {
            for (Controls.Ctl k : controls.list) {
                if (k.joystick && !k.down) {
                    k.cx = x / getWidth();
                    k.cy = y / getHeight();
                    return k;
                }
            }
        }
        return best;
    }

    private int[] stickDir(Controls.Ctl k, float x, float y) {
        float cx = cxPx(k), cy = cyPx(k), r = rPx(k);
        float dx = x - cx, dy = y - cy;
        float d = (float) Math.hypot(dx, dy);
        float lim = r * 0.7f;
        if (d > lim) { dx *= lim / d; dy *= lim / d; }
        k.knobX = cx + dx;
        k.knobY = cy + dy;
        if (d < r * 0.16f) { k.lastDir = 0; return new int[0]; }
        if (fourWay) {
            float ddx = x - cx, ddy = y - cy;
            float ax = Math.abs(ddx), ay = Math.abs(ddy);
            // giữ hướng đang đi cho tới khi lệch rõ sang trục kia (tránh giật ở góc chéo)
            if (k.lastDir == K_LEFT || k.lastDir == K_RIGHT) {
                if (ay > ax * 1.35f) k.lastDir = ddy > 0 ? K_DOWN : K_UP;
                else k.lastDir = ddx > 0 ? K_RIGHT : K_LEFT;
            } else if (k.lastDir == K_UP || k.lastDir == K_DOWN) {
                if (ax > ay * 1.35f) k.lastDir = ddx > 0 ? K_RIGHT : K_LEFT;
                else k.lastDir = ddy > 0 ? K_DOWN : K_UP;
            } else {
                k.lastDir = ax >= ay ? (ddx > 0 ? K_RIGHT : K_LEFT) : (ddy > 0 ? K_DOWN : K_UP);
            }
            return new int[]{k.lastDir};
        }
        double ang = Math.toDegrees(Math.atan2(-(y - cy), x - cx));
        if (ang < 0) ang += 360;
        int sector = (int) (((ang + 22.5) % 360) / 45);
        switch (sector) {
            case 0: return new int[]{K_RIGHT};
            case 1: return new int[]{K_UP, K_RIGHT};
            case 2: return new int[]{K_UP};
            case 3: return new int[]{K_UP, K_LEFT};
            case 4: return new int[]{K_LEFT};
            case 5: return new int[]{K_DOWN, K_LEFT};
            case 6: return new int[]{K_DOWN};
            default: return new int[]{K_DOWN, K_RIGHT};
        }
    }

    private void setStick(int pid, int[] keys) {
        int[] old = stickKeys.get(pid);
        if (old == null) old = new int[0];
        boolean changed = false;
        for (int k : keys) if (!has(old, k)) { press(k); changed = true; }
        for (int k : old) if (!has(keys, k)) release(k);
        if (changed) haptic();
        stickKeys.put(pid, keys);
    }

    private static boolean has(int[] a, int v) {
        for (int x : a) if (x == v) return true;
        return false;
    }

    private void beginControl(Controls.Ctl k, int pid, float x, float y) {
        owner.put(pid, k);
        k.down = true;
        if (k.joystick) {
            setStick(pid, stickDir(k, x, y));
            return;
        }
        Controls.Func f = Controls.func(k.func);
        haptic();
        if (f.special == 1) return;
        if (f.turbo) {
            turboOn = true;
            turboPhase = false;
            main.removeCallbacks(turboTick);
            main.post(turboTick);
            return;
        }
        for (int key : f.keys) press(key);
    }

    private void endControl(Controls.Ctl k, int pid, boolean cancel) {
        k.down = false;
        if (k.joystick) {
            k.lastDir = 0;
            int[] old = stickKeys.get(pid);
            if (old != null) for (int key : old) release(key);
            stickKeys.remove(pid);
            return;
        }
        Controls.Func f = Controls.func(k.func);
        if (f.special == 1) {
            if (!cancel) listener.onOpenMenu();
            return;
        }
        if (f.turbo) { stopTurbo(); return; }
        for (int i = f.keys.length - 1; i >= 0; i--) release(f.keys[i]);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (editMode) return editTouch(e);
        int act = e.getActionMasked(), ai = e.getActionIndex();
        switch (act) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int pid = e.getPointerId(ai);
                float x = e.getX(ai), y = e.getY(ai);
                Controls.Ctl k = hit(x, y);
                if (k != null && !k.down) beginControl(k, pid, x, y);
                else if (gamePointer < 0 && gameRect.contains(x, y)) {
                    gamePointer = pid;
                    tapX = x; tapY = y; tapT = System.currentTimeMillis();
                    EventLoop.get().pointer(0, gx(x), gy(y));
                }
                break;
            }
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int pid = e.getPointerId(i);
                    Controls.Ctl k = owner.get(pid);
                    if (k != null && k.joystick) setStick(pid, stickDir(k, e.getX(i), e.getY(i)));
                    else if (pid == gamePointer) EventLoop.get().pointer(1, gx(e.getX(i)), gy(e.getY(i)));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL: {
                int pid = e.getPointerId(ai);
                Controls.Ctl k = owner.get(pid);
                if (k != null) {
                    owner.remove(pid);
                    endControl(k, pid, act == MotionEvent.ACTION_CANCEL);
                }
                if (pid == gamePointer) {
                    gamePointer = -1;
                    float ux = e.getX(ai), uy = e.getY(ai);
                    EventLoop.get().pointer(2, gx(ux), gy(uy));
                    if (act != MotionEvent.ACTION_CANCEL && Math.hypot(ux - tapX, uy - tapY) < dp(18)
                            && System.currentTimeMillis() - tapT < 700) {
                        tapGame(gx(tapX), gy(tapY));
                    }
                }
                if (act != MotionEvent.ACTION_POINTER_UP) {
                    for (int i = owner.size() - 1; i >= 0; i--) endControl(owner.valueAt(i), owner.keyAt(i), true);
                    owner.clear();
                    gamePointer = -1;
                }
                break;
            }
        }
        invalidate();
        return true;
    }

    // ---- chạm thẳng vào lựa chọn trên màn game ----
    private float tapX, tapY;
    private long tapT;

    private void tapGame(int x, int y) {
        int[] keys = vn.hp.tgr.core.TapSelect.resolve(x, y);
        if (keys == null || keys.length == 0) return;
        haptic();
        for (int i = 0; i < keys.length; i++) {
            final int k = keys[i];
            main.postDelayed(() -> press(k), i * 150L);
            main.postDelayed(() -> release(k), i * 150L + 80);
        }
    }

    // ---- chế độ chỉnh nút ----
    private boolean editTouch(MotionEvent e) {
        int act = e.getActionMasked(), ai = e.getActionIndex();
        switch (act) {
            case MotionEvent.ACTION_DOWN: {
                float x = e.getX(), y = e.getY();
                Controls.Ctl k = hit(x, y);
                selected = k;
                listener.onSelect(k);
                if (k != null) { dragDx = cxPx(k) - x; dragDy = cyPx(k) - y; }
                pinchA = e.getPointerId(0);
                pinchB = -1;
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                if (selected != null && pinchB < 0) {
                    pinchB = e.getPointerId(ai);
                    pinchStart = spread(e);
                    pinchSize = selected.size;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (selected == null) break;
                if (pinchB >= 0 && e.findPointerIndex(pinchB) >= 0 && e.findPointerIndex(pinchA) >= 0) {
                    float s = spread(e);
                    if (pinchStart > 1) selected.size = clamp(pinchSize * s / pinchStart, 0.05f, 0.6f);
                } else {
                    int i = e.findPointerIndex(pinchA);
                    if (i >= 0) {
                        selected.cx = clamp((e.getX(i) + dragDx) / getWidth(), 0.02f, 0.98f);
                        selected.cy = clamp((e.getY(i) + dragDy) / getHeight(), 0.03f, 0.97f);
                    }
                }
                listener.onSelect(selected);
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getPointerId(ai) == pinchB) pinchB = -1;
                else if (e.getPointerId(ai) == pinchA) { pinchA = pinchB; pinchB = -1; }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pinchA = pinchB = -1;
                break;
        }
        invalidate();
        return true;
    }

    private float spread(MotionEvent e) {
        int a = e.findPointerIndex(pinchA), b = e.findPointerIndex(pinchB);
        if (a < 0 || b < 0) return 0;
        return (float) Math.hypot(e.getX(a) - e.getX(b), e.getY(a) - e.getY(b));
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    private int gx(float x) {
        int w = screen.getWidth();
        return Math.max(0, Math.min(w - 1, (int) ((x - gameRect.left) * w / gameRect.width())));
    }

    private int gy(float y) {
        int h = screen.getHeight();
        return Math.max(0, Math.min(h - 1, (int) ((y - gameRect.top) * h / gameRect.height())));
    }

    // ================= bàn phím / tay cầm vật lý =================
    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        int k = map(code);
        if (k == 0) return super.onKeyDown(code, e);
        if (e.getRepeatCount() == 0) press(k);
        return true;
    }

    @Override
    public boolean onKeyUp(int code, KeyEvent e) {
        int k = map(code);
        if (k == 0) return super.onKeyUp(code, e);
        release(k);
        return true;
    }

    private static int map(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_W: return K_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_S: return K_DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_A: return K_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_D: return K_RIGHT;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_J: return -5;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_K: case KeyEvent.KEYCODE_SPACE: return K_UP;
            case KeyEvent.KEYCODE_BUTTON_START: case KeyEvent.KEYCODE_Q: return -6;
            case KeyEvent.KEYCODE_BUTTON_SELECT: case KeyEvent.KEYCODE_E: return -7;
            case KeyEvent.KEYCODE_BUTTON_L1: return 42;
            case KeyEvent.KEYCODE_BUTTON_R1: return 35;
            case KeyEvent.KEYCODE_BUTTON_X: return 48;
        }
        if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) return 48 + code - KeyEvent.KEYCODE_0;
        return 0;
    }
}
