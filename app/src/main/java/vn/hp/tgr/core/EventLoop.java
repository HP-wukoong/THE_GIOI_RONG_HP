package vn.hp.tgr.core;

import java.util.concurrent.LinkedBlockingQueue;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;

/** Luồng sự kiện MIDP: phím, chạm và vẽ được xử lý tuần tự như máy thật. */
public final class EventLoop implements Runnable {
    /** Độ phân giải màn game. Mặc định 240x320 (gốc); bản HP dùng màn ngang rộng. Đặt trước khi start. */
    public static int W = 320, H = 240;

    /** Xóa đen khung trước mỗi lần vẽ (màn rộng hơn bản đồ thì phần thừa không bị lưu ảnh cũ). */
    public static volatile boolean clearBeforePaint = false;

    public static void configure(int w, int h) {
        W = w;
        H = h;
    }

    private static final EventLoop INSTANCE = new EventLoop();
    public static EventLoop get() { return INSTANCE; }

    private static final int KEY_DOWN = 1, KEY_UP = 2, PTR_DOWN = 3, PTR_DRAG = 4, PTR_UP = 5, PAINT = 6;

    private final LinkedBlockingQueue<int[]> queue = new LinkedBlockingQueue<>();
    private Thread thread;
    private final Object paintLock = new Object();
    private volatile boolean paintPending;
    private long paintsDone;
    public int[] frame;
    private javax.microedition.lcdui.Graphics g;

    public synchronized void start() {
        if (thread != null) return;
        frame = new int[W * H];
        g = javax.microedition.lcdui.Graphics.forBuffer(frame, W, H);
        thread = new Thread(this, "MIDP-Event");
        thread.setDaemon(true);
        thread.start();
    }

    public void keyDown(int code) { queue.offer(new int[]{KEY_DOWN, code}); }
    public void keyUp(int code) { queue.offer(new int[]{KEY_UP, code}); }
    public void pointer(int type, int x, int y) {
        queue.offer(new int[]{type == 0 ? PTR_DOWN : type == 1 ? PTR_DRAG : PTR_UP, x, y});
    }

    public void requestPaint() {
        if (!paintPending) {
            paintPending = true;
            queue.offer(new int[]{PAINT});
        }
    }

    /** Chờ lượt vẽ đang treo xong (gọi từ luồng game). */
    public void serviceRepaints() {
        if (Thread.currentThread() == thread) {
            if (paintPending) doPaint();
            return;
        }
        synchronized (paintLock) {
            long target = paintsDone + 1;
            if (!paintPending) return;
            long deadline = System.currentTimeMillis() + 200;
            while (paintsDone < target) {
                long w = deadline - System.currentTimeMillis();
                if (w <= 0) break;
                try { paintLock.wait(w); } catch (InterruptedException e) { return; }
            }
        }
    }

    private void doPaint() {
        paintPending = false;
        Displayable d = Display.current();
        if (d instanceof Canvas) {
            g.reset();
            if (clearBeforePaint) java.util.Arrays.fill(frame, 0xFF000000);
            TextMap.beginFrame(frame);
            try {
                ((Canvas) d).callPaint(g);
            } catch (Throwable t) {
                t.printStackTrace();
            }
            TextMap.endFrame();
            Platform.get().present(frame, W, H);
        }
        synchronized (paintLock) {
            paintsDone++;
            paintLock.notifyAll();
        }
    }

    @Override
    public void run() {
        while (true) {
            int[] ev;
            try { ev = queue.take(); } catch (InterruptedException e) { return; }
            Displayable d = Display.current();
            Canvas c = d instanceof Canvas ? (Canvas) d : null;
            try {
                switch (ev[0]) {
                    case KEY_DOWN: if (c != null) c.callKeyPressed(ev[1]); break;
                    case KEY_UP: if (c != null) c.callKeyReleased(ev[1]); break;
                    case PTR_DOWN: if (c != null) c.callPointerPressed(ev[1], ev[2]); break;
                    case PTR_DRAG: if (c != null) c.callPointerDragged(ev[1], ev[2]); break;
                    case PTR_UP: if (c != null) c.callPointerReleased(ev[1], ev[2]); break;
                    case PAINT: if (paintPending) doPaint(); break;
                }
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
    }
}
