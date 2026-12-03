package javax.microedition.lcdui;

public class TextBox extends Screen {
    private String text;

    public TextBox(String title, String text, int max, int constraints) {
        setTitle(title);
        this.text = text == null ? "" : text;
    }

    public String getString() { return text; }
    public void setString(String s) { text = s == null ? "" : s; }
    public int size() { return text.length(); }
}
