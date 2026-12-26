package com.unity3d.player;
/** Chi de bien dich; ban that nam trong classes.dex cua game. */
public class UnityPlayer extends android.widget.FrameLayout {
    public UnityPlayer(android.content.Context c) { super(c); }
    public boolean displayChanged(int display, android.view.Surface s) { return false; }
    public boolean injectEvent(android.view.InputEvent e) { return false; }
}
