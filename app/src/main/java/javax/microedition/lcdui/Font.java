package javax.microedition.lcdui;

import vn.hp.tgr.core.Platform;

public class Font {
    public static final int FACE_SYSTEM = 0, FACE_MONOSPACE = 32, FACE_PROPORTIONAL = 64;
    public static final int STYLE_PLAIN = 0, STYLE_BOLD = 1, STYLE_ITALIC = 2, STYLE_UNDERLINED = 4;
    public static final int SIZE_SMALL = 8, SIZE_MEDIUM = 0, SIZE_LARGE = 16;
    public static final int FONT_STATIC_TEXT = 0, FONT_INPUT_TEXT = 1;

    final int face, style, size;
    private static Font def;

    private Font(int face, int style, int size) {
        this.face = face;
        this.style = style;
        this.size = size;
    }

    public static Font getFont(int face, int style, int size) { return new Font(face, style, size); }
    public static Font getFont(int spec) { return getDefaultFont(); }

    public static Font getDefaultFont() {
        if (def == null) def = new Font(FACE_SYSTEM, STYLE_PLAIN, SIZE_MEDIUM);
        return def;
    }

    public int getFace() { return face; }
    public int getStyle() { return style; }
    public int getSize() { return size; }
    public boolean isPlain() { return style == 0; }
    public boolean isBold() { return (style & STYLE_BOLD) != 0; }
    public boolean isItalic() { return (style & STYLE_ITALIC) != 0; }
    public boolean isUnderlined() { return (style & STYLE_UNDERLINED) != 0; }

    public int getHeight() { return Platform.get().fontHeight(style, size); }
    public int getBaselinePosition() { return Platform.get().fontBaseline(style, size); }
    public int stringWidth(String s) { return Platform.get().stringWidth(s, style, size); }
    public int charWidth(char c) { return stringWidth(String.valueOf(c)); }
    public int charsWidth(char[] c, int off, int len) { return stringWidth(new String(c, off, len)); }
    public int substringWidth(String s, int off, int len) { return stringWidth(s.substring(off, off + len)); }
}
