package vn.hp.tgr.core;

import java.io.File;
import java.io.InputStream;

/** Lớp nền tảng: Android hoặc desktop (để test) cài đặt các hàm này. */
public abstract class Platform {
    private static Platform inst;

    public static Platform get() { return inst; }
    public static void set(Platform p) { inst = p; }

    /** path dạng "/bg/bg00.png" hoặc "bg/bg00.png". Trả null nếu không có. */
    public abstract InputStream openResource(String path);

    /** Giải mã PNG -> ARGB. wh[0]=w, wh[1]=h. */
    public abstract int[] decodeImage(byte[] data, int off, int len, int[] wh);

    public abstract int fontHeight(int style, int size);
    public abstract int fontBaseline(int style, int size);
    public abstract int stringWidth(String s, int style, int size);
    /** Vẽ chữ ra ảnh ARGB kích thước wh (tự tính). */
    public abstract int[] renderText(String s, int style, int size, int color, int[] wh);

    public abstract File dataDir();

    public abstract Audio createAudio(byte[] data, String type);

    /** Gửi khung hình 240x320 đã vẽ xong ra màn hình. */
    public abstract void present(int[] frame, int w, int h);

    public abstract void exit();

    public interface Audio {
        void start();
        void stop();
        void close();
        void setLoop(boolean loop);
        void setVolume(int level0to100);
    }
}
