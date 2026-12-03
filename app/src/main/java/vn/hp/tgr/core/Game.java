package vn.hp.tgr.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;

/**
 * Truy cập biến tĩnh của game gốc (lớp tên ngắn a,b,h,q... trong default package).
 * Bảng tên biến xem docs/BIEN_GAME.md.
 */
public final class Game {
    private static final HashMap<String, Field> FIELDS = new HashMap<>();
    private static final HashMap<String, Method> METHODS = new HashMap<>();

    private Game() { }

    public static Class<?> cls(String n) {
        try {
            return Class.forName(n, false, Game.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    public static Field field(String cls, String name) {
        String k = cls + "." + name;
        Field f = FIELDS.get(k);
        if (f == null) {
            try {
                f = cls(cls).getDeclaredField(name);
                f.setAccessible(true);
            } catch (NoSuchFieldException e) {
                throw new RuntimeException(k, e);
            }
            FIELDS.put(k, f);
        }
        return f;
    }

    public static Method method(String cls, String name, Class<?>... types) {
        StringBuilder k = new StringBuilder(cls).append('.').append(name);
        for (Class<?> t : types) k.append(',').append(t.getName());
        Method m = METHODS.get(k.toString());
        if (m == null) {
            try {
                m = cls(cls).getDeclaredMethod(name, types);
                m.setAccessible(true);
            } catch (NoSuchMethodException e) {
                throw new RuntimeException(k.toString(), e);
            }
            METHODS.put(k.toString(), m);
        }
        return m;
    }

    public static int getInt(String cls, String name) {
        try { return field(cls, name).getInt(null); } catch (Exception e) { return 0; }
    }

    public static void setInt(String cls, String name, int v) {
        try { field(cls, name).setInt(null, v); } catch (Exception e) { e.printStackTrace(); }
    }

    public static boolean getBool(String cls, String name) {
        try { return field(cls, name).getBoolean(null); } catch (Exception e) { return false; }
    }

    public static void setBool(String cls, String name, boolean v) {
        try { field(cls, name).setBoolean(null, v); } catch (Exception e) { e.printStackTrace(); }
    }

    public static Object get(String cls, String name) {
        try { return field(cls, name).get(null); } catch (Exception e) { return null; }
    }

    public static void set(String cls, String name, Object v) {
        try { field(cls, name).set(null, v); } catch (Exception e) { e.printStackTrace(); }
    }

    public static Object call(String cls, String name, Class<?>[] types, Object... args) {
        try {
            return method(cls, name, types).invoke(null, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof RuntimeException) throw (RuntimeException) c;
            throw new RuntimeException(c);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** true khi đang ở màn chơi (q.B == 1) và đã tải xong. */
    public static boolean inPlay() {
        try { return getInt("q", "B") == 1; } catch (Throwable t) { return false; }
    }
}
