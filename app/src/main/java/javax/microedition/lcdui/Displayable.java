package javax.microedition.lcdui;

import java.util.Vector;

import vn.hp.tgr.core.EventLoop;

public abstract class Displayable {
    final Vector<Command> commands = new Vector<>();
    CommandListener listener;
    private String title;

    public int getWidth() { return EventLoop.W; }
    public int getHeight() { return EventLoop.H; }
    public void addCommand(Command c) { if (!commands.contains(c)) commands.addElement(c); }
    public void removeCommand(Command c) { commands.removeElement(c); }
    public void setCommandListener(CommandListener l) { listener = l; }
    public boolean isShown() { return Display.current() == this; }
    public String getTitle() { return title; }
    public void setTitle(String t) { title = t; }
    public void setTicker(Object t) { }
    protected void sizeChanged(int w, int h) { }
}
