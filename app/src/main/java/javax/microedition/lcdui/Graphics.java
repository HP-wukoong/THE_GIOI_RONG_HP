package javax.microedition.lcdui;

import vn.hp.tgr.core.Platform;

/** Graphics MIDP 2.0 vẽ phần mềm lên mảng ARGB. */
public class Graphics {
    public static final int HCENTER = 1, VCENTER = 2, LEFT = 4, RIGHT = 8, TOP = 16, BOTTOM = 32, BASELINE = 64;
    public static final int SOLID = 0, DOTTED = 1;

    final int[] buf;
    final int bw, bh;
    private int tx, ty;
    private int cx, cy, cw, ch; // clip tuyệt đối
    private int color = 0xFF000000;
    private Font font = Font.getDefaultFont();
    private int stroke = SOLID;

    Graphics(int[] buf, int w, int h) {
        this.buf = buf;
        this.bw = w;
        this.bh = h;
        reset();
    }

    public static Graphics forBuffer(int[] buf, int w, int h) { return new Graphics(buf, w, h); }

    public void reset() {
        tx = ty = 0;
        cx = cy = 0;
        cw = bw;
        ch = bh;
        color = 0xFF000000;
        font = Font.getDefaultFont();
        stroke = SOLID;
    }

    public void translate(int x, int y) { tx += x; ty += y; }
    public int getTranslateX() { return tx; }
    public int getTranslateY() { return ty; }

    public int getColor() { return color & 0xFFFFFF; }
    public int getRedComponent() { return (color >> 16) & 0xFF; }
    public int getGreenComponent() { return (color >> 8) & 0xFF; }
    public int getBlueComponent() { return color & 0xFF; }
    public int getGrayScale() { return (getRedComponent() + getGreenComponent() + getBlueComponent()) / 3; }
    public void setColor(int rgb) { color = 0xFF000000 | rgb; }
    public void setColor(int r, int g, int b) { setColor(((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF)); }
    public void setGrayScale(int v) { setColor(v, v, v); }
    public void setStrokeStyle(int s) { stroke = s; }
    public int getStrokeStyle() { return stroke; }
    public void setFont(Font f) { font = f == null ? Font.getDefaultFont() : f; }
    public Font getFont() { return font; }

    public int getClipX() { return cx - tx; }
    public int getClipY() { return cy - ty; }
    public int getClipWidth() { return cw; }
    public int getClipHeight() { return ch; }

    public void setClip(int x, int y, int w, int h) {
        int x1 = Math.max(0, x + tx), y1 = Math.max(0, y + ty);
        int x2 = Math.min(bw, x + tx + w), y2 = Math.min(bh, y + ty + h);
        cx = x1; cy = y1; cw = Math.max(0, x2 - x1); ch = Math.max(0, y2 - y1);
    }

    public void clipRect(int x, int y, int w, int h) {
        int x1 = Math.max(cx, x + tx), y1 = Math.max(cy, y + ty);
        int x2 = Math.min(cx + cw, x + tx + w), y2 = Math.min(cy + ch, y + ty + h);
        cx = x1; cy = y1; cw = Math.max(0, x2 - x1); ch = Math.max(0, y2 - y1);
    }

    // ---------- hình cơ bản ----------
    private void fillAbs(int x1, int y1, int x2, int y2, int c) {
        if (x1 < cx) x1 = cx;
        if (y1 < cy) y1 = cy;
        if (x2 > cx + cw) x2 = cx + cw;
        if (y2 > cy + ch) y2 = cy + ch;
        if (x1 >= x2 || y1 >= y2) return;
        for (int y = y1; y < y2; y++) {
            int o = y * bw;
            java.util.Arrays.fill(buf, o + x1, o + x2, c);
        }
    }

    private void plot(int x, int y) {
        if (x >= cx && y >= cy && x < cx + cw && y < cy + ch) buf[y * bw + x] = color;
    }

    public void fillRect(int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        x += tx; y += ty;
        fillAbs(x, y, x + w, y + h, color);
    }

    public void drawRect(int x, int y, int w, int h) {
        if (w < 0 || h < 0) return;
        x += tx; y += ty;
        fillAbs(x, y, x + w + 1, y + 1, color);
        fillAbs(x, y + h, x + w + 1, y + h + 1, color);
        fillAbs(x, y, x + 1, y + h + 1, color);
        fillAbs(x + w, y, x + w + 1, y + h + 1, color);
    }

    public void drawLine(int x1, int y1, int x2, int y2) {
        x1 += tx; y1 += ty; x2 += tx; y2 += ty;
        int dx = Math.abs(x2 - x1), dy = -Math.abs(y2 - y1);
        int sx = x1 < x2 ? 1 : -1, sy = y1 < y2 ? 1 : -1, err = dx + dy;
        int n = 0;
        while (true) {
            if (stroke == SOLID || ((n++ >> 1) & 1) == 0) plot(x1, y1);
            if (x1 == x2 && y1 == y2) break;
            int e2 = 2 * err;
            if (e2 >= dy) { err += dy; x1 += sx; }
            if (e2 <= dx) { err += dx; y1 += sy; }
        }
    }

    public void fillRoundRect(int x, int y, int w, int h, int aw, int ah) { fillRect(x, y, w, h); }
    public void drawRoundRect(int x, int y, int w, int h, int aw, int ah) { drawRect(x, y, w, h); }

    public void fillArc(int x, int y, int w, int h, int start, int arc) {
        if (w <= 0 || h <= 0) return;
        double rx = w / 2.0, ry = h / 2.0, ox = x + rx, oy = y + ry;
        boolean full = Math.abs(arc) >= 360;
        for (int py = y; py < y + h; py++) {
            for (int px = x; px < x + w; px++) {
                double ddx = (px + 0.5 - ox) / rx, ddy = (py + 0.5 - oy) / ry;
                if (ddx * ddx + ddy * ddy > 1) continue;
                if (!full && !inArc(Math.toDegrees(Math.atan2(-ddy, ddx)), start, arc)) continue;
                plot(px + tx, py + ty);
            }
        }
    }

    public void drawArc(int x, int y, int w, int h, int start, int arc) {
        if (w <= 0 || h <= 0) return;
        double rx = w / 2.0, ry = h / 2.0, ox = x + rx, oy = y + ry;
        int steps = Math.max(16, (w + h) * 2);
        boolean full = Math.abs(arc) >= 360;
        for (int i = 0; i <= steps; i++) {
            double a = (full ? 0 : start) + (full ? 360 : arc) * i / (double) steps;
            double r = Math.toRadians(a);
            plot((int) Math.round(ox + Math.cos(r) * rx) + tx, (int) Math.round(oy - Math.sin(r) * ry) + ty);
        }
    }

    private static boolean inArc(double ang, int start, int arc) {
        if (arc < 0) { start += arc; arc = -arc; }
        double a = ((ang - start) % 360 + 360) % 360;
        return a <= arc;
    }

    public void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3) {
        int minY = Math.min(y1, Math.min(y2, y3)), maxY = Math.max(y1, Math.max(y2, y3));
        for (int y = minY; y <= maxY; y++) {
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            int[][] e = {{x1, y1, x2, y2}, {x2, y2, x3, y3}, {x3, y3, x1, y1}};
            for (int[] s : e) {
                if ((y >= s[1] && y <= s[3]) || (y >= s[3] && y <= s[1])) {
                    double xx = s[1] == s[3] ? s[0] : s[0] + (double) (y - s[1]) * (s[2] - s[0]) / (s[3] - s[1]);
                    lo = Math.min(lo, xx);
                    hi = Math.max(hi, xx);
                    if (s[1] == s[3]) { lo = Math.min(lo, s[2]); hi = Math.max(hi, s[2]); }
                }
            }
            if (lo <= hi) fillAbs((int) Math.round(lo) + tx, y + ty, (int) Math.round(hi) + 1 + tx, y + 1 + ty, color);
        }
    }

    // ---------- ảnh ----------
    public void drawImage(Image img, int x, int y, int anchor) {
        if (img == null) throw new NullPointerException();
        drawRegion(img, 0, 0, img.w, img.h, 0, x, y, anchor);
    }

    public void drawRegion(Image img, int sx, int sy, int sw, int sh, int transform, int x, int y, int anchor) {
        if (img == null) throw new NullPointerException();
        if (sw <= 0 || sh <= 0) return;
        boolean swap = transform >= 4;
        int dw = swap ? sh : sw, dh = swap ? sw : sh;
        if (anchor == 0) anchor = TOP | LEFT;
        if ((anchor & HCENTER) != 0) x -= dw / 2;
        else if ((anchor & RIGHT) != 0) x -= dw;
        if ((anchor & VCENTER) != 0) y -= dh / 2;
        else if ((anchor & BOTTOM) != 0) y -= dh;
        x += tx; y += ty;
        blit(img.argb, img.w, img.h, sx, sy, sw, sh, transform, x, y, dw, dh);
    }

    void blit(int[] src, int iw, int ih, int sx, int sy, int sw, int sh, int tr, int x, int y, int dw, int dh) {
        int x1 = Math.max(x, cx), y1 = Math.max(y, cy);
        int x2 = Math.min(x + dw, cx + cw), y2 = Math.min(y + dh, cy + ch);
        if (x1 >= x2 || y1 >= y2) return;
        for (int py = y1; py < y2; py++) {
            int dy = py - y;
            int o = py * bw;
            for (int px = x1; px < x2; px++) {
                int dx = px - x;
                int ux, uy;
                switch (tr) {
                    case 0: ux = dx; uy = dy; break;                         // NONE
                    case 1: ux = dx; uy = sh - 1 - dy; break;                // MIRROR_ROT180
                    case 2: ux = sw - 1 - dx; uy = dy; break;                // MIRROR
                    case 3: ux = sw - 1 - dx; uy = sh - 1 - dy; break;       // ROT180
                    case 4: ux = dy; uy = dx; break;                         // MIRROR_ROT270
                    case 5: ux = dy; uy = sh - 1 - dx; break;                // ROT90
                    case 6: ux = sw - 1 - dy; uy = dx; break;                // ROT270
                    default: ux = sw - 1 - dy; uy = sh - 1 - dx; break;      // MIRROR_ROT90
                }
                int ix = sx + ux, iy = sy + uy;
                if (ix < 0 || iy < 0 || ix >= iw || iy >= ih) continue;
                int c = src[iy * iw + ix];
                int a = c >>> 24;
                if (a == 0) continue;
                if (a == 255) { buf[o + px] = c; continue; }
                int d = buf[o + px];
                int na = 255 - a;
                int r = (((c >> 16) & 0xFF) * a + ((d >> 16) & 0xFF) * na) / 255;
                int gg = (((c >> 8) & 0xFF) * a + ((d >> 8) & 0xFF) * na) / 255;
                int b = ((c & 0xFF) * a + (d & 0xFF) * na) / 255;
                buf[o + px] = 0xFF000000 | (r << 16) | (gg << 8) | b;
            }
        }
    }

    public void drawRGB(int[] rgb, int offset, int scan, int x, int y, int w, int h, boolean alpha) {
        int[] tmp = new int[w * h];
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) {
                int c = rgb[offset + j * scan + i];
                tmp[j * w + i] = alpha ? c : (c | 0xFF000000);
            }
        blit(tmp, w, h, 0, 0, w, h, 0, x + tx, y + ty, w, h);
    }

    public void copyArea(int sx, int sy, int w, int h, int dx, int dy, int anchor) {
        int[] tmp = new int[w * h];
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) {
                int px = sx + tx + i, py = sy + ty + j;
                tmp[j * w + i] = (px >= 0 && py >= 0 && px < bw && py < bh) ? buf[py * bw + px] : 0;
            }
        Image im = new Image(tmp, w, h, false);
        drawImage(im, dx, dy, anchor);
    }

    // ---------- chữ ----------
    public void drawString(String s, int x, int y, int anchor) {
        if (s == null) throw new NullPointerException();
        if (s.length() == 0) return;
        int[] wh = new int[2];
        int[] px = Platform.get().renderText(s, font.style, font.size, color & 0xFFFFFF, wh);
        if (px == null || wh[0] <= 0) return;
        if (anchor == 0) anchor = TOP | LEFT;
        if ((anchor & HCENTER) != 0) x -= wh[0] / 2;
        else if ((anchor & RIGHT) != 0) x -= wh[0];
        if ((anchor & BASELINE) != 0) y -= font.getBaselinePosition();
        else if ((anchor & BOTTOM) != 0) y -= wh[1];
        else if ((anchor & VCENTER) != 0) y -= wh[1] / 2;
        blit(px, wh[0], wh[1], 0, 0, wh[0], wh[1], 0, x + tx, y + ty, wh[0], wh[1]);
        if (buf == vn.hp.tgr.core.TextMap.target() || (bw == vn.hp.tgr.core.EventLoop.W && bh == vn.hp.tgr.core.EventLoop.H)) {
            // ghi lại chữ đã vẽ lên màn (chỉ phần nằm trong vùng cắt) để chạm chọn được
            int ax = Math.max(x + tx, cx), ay = Math.max(y + ty, cy);
            int bx = Math.min(x + tx + wh[0], cx + cw), by = Math.min(y + ty + wh[1], cy + ch);
            if (bx > ax && by > ay) vn.hp.tgr.core.TextMap.add(s, ax, ay, bx - ax, by - ay, color & 0xFFFFFF);
        }
    }

    public void drawSubstring(String s, int off, int len, int x, int y, int anchor) {
        drawString(s.substring(off, off + len), x, y, anchor);
    }

    public void drawChar(char c, int x, int y, int anchor) { drawString(String.valueOf(c), x, y, anchor); }

    public void drawChars(char[] d, int off, int len, int x, int y, int anchor) {
        drawString(new String(d, off, len), x, y, anchor);
    }

    public int getDisplayColor(int c) { return c & 0xFFFFFF; }
}
