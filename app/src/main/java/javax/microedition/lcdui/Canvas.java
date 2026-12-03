package javax.microedition.lcdui;

import vn.hp.tgr.core.EventLoop;

public abstract class Canvas extends Displayable {
    public static final int UP = 1, DOWN = 6, LEFT = 2, RIGHT = 5, FIRE = 8;
    public static final int GAME_A = 9, GAME_B = 10, GAME_C = 11, GAME_D = 12;
    public static final int KEY_NUM0 = 48, KEY_NUM1 = 49, KEY_NUM2 = 50, KEY_NUM3 = 51, KEY_NUM4 = 52,
            KEY_NUM5 = 53, KEY_NUM6 = 54, KEY_NUM7 = 55, KEY_NUM8 = 56, KEY_NUM9 = 57,
            KEY_STAR = 42, KEY_POUND = 35;

    protected Canvas() { }

    protected abstract void paint(Graphics g);

    protected void keyPressed(int k) { }
    protected void keyReleased(int k) { }
    protected void keyRepeated(int k) { }
    protected void pointerPressed(int x, int y) { }
    protected void pointerReleased(int x, int y) { }
    protected void pointerDragged(int x, int y) { }
    protected void showNotify() { }
    protected void hideNotify() { }

    public final void callPaint(Graphics g) { paint(g); }
    public final void callKeyPressed(int k) { keyPressed(k); }
    public final void callKeyReleased(int k) { keyReleased(k); }
    public final void callPointerPressed(int x, int y) { pointerPressed(x, y); }
    public final void callPointerReleased(int x, int y) { pointerReleased(x, y); }
    public final void callPointerDragged(int x, int y) { pointerDragged(x, y); }
    public final void callShowNotify() { showNotify(); }
    public final void callHideNotify() { hideNotify(); }

    public final void repaint() { EventLoop.get().requestPaint(); }
    public final void repaint(int x, int y, int w, int h) { repaint(); }
    public final void serviceRepaints() { EventLoop.get().serviceRepaints(); }

    public void setFullScreenMode(boolean f) { }
    public boolean isDoubleBuffered() { return true; }
    public boolean hasPointerEvents() { return true; }
    public boolean hasPointerMotionEvents() { return true; }
    public boolean hasRepeatEvents() { return false; }

    public int getKeyCode(int action) {
        switch (action) {
            case UP: return -1;
            case DOWN: return -2;
            case LEFT: return -3;
            case RIGHT: return -4;
            case FIRE: return -5;
            case GAME_A: return KEY_NUM1;
            case GAME_B: return KEY_NUM3;
            case GAME_C: return KEY_NUM7;
            case GAME_D: return KEY_NUM9;
        }
        return 0;
    }

    public int getGameAction(int key) {
        switch (key) {
            case -1: case KEY_NUM2: return UP;
            case -2: case KEY_NUM8: return DOWN;
            case -3: case KEY_NUM4: return LEFT;
            case -4: case KEY_NUM6: return RIGHT;
            case -5: case KEY_NUM5: return FIRE;
            case KEY_NUM1: return GAME_A;
            case KEY_NUM3: return GAME_B;
            case KEY_NUM7: return GAME_C;
            case KEY_NUM9: return GAME_D;
        }
        return 0;
    }

    public String getKeyName(int k) { return "K" + k; }
}
