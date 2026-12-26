package com.callmelonk.dual;

import android.app.Presentation;
import android.content.Context;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.*;
import android.widget.FrameLayout;
import android.graphics.Canvas;
import android.graphics.RectF;
import com.unity3d.player.UnityPlayerActivity;

/** Activity cua game: man hinh phu va tay cam. Khong co man hinh phu thi Unity ve thang ra man nhu cu. */
public class DualActivity extends UnityPlayerActivity implements DisplayManager.DisplayListener {
    private DisplayManager dm;
    private Mirror mirror;
    private Presentation bottom;
    private boolean started, resumed;
    private int owner;               // ai dang giu ngon tay: 0 khong, 1 man tren, 2 man duoi, 3 tay cam
    private final float[] pt = new float[2];
    private long downTime;
    private Pad pad;
    private SurfaceView main;
    private View over, overBottom;
    private boolean duo; private int duoFinger;   // duoFinger: bit 0/1 = cham cua nguoi 1/2 da giao cho Duo

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            pad = new Pad(new PadHost());
            over = new Over(this, new Pad.Map() { public boolean map(RectF r) {
                float g = over.getHeight() / 1080f, o = over.getWidth() / 2f - 960 * g; r.set(r.left * g + o, r.top * g, r.right * g + o, r.bottom * g); return true; } });
            addContentView(over, new ViewGroup.LayoutParams(-1, -1));
        }
        if (getIntent().getBooleanExtra("mot_man", false) || second() == null) return;   // mot_man: de thu duong mot man hinh tren may hai man
        Point p = new Point(); getWindowManager().getDefaultDisplay().getRealSize(p);
        Mirror m = new Mirror(Math.max(p.x, p.y), Math.min(p.x, p.y));
        if (!m.ok()) { m.release(); return; }
        mirror = m;
        SurfaceView v = new SurfaceView(this);
        mUnityPlayer.displayChanged(0, m.input);          // bo khung ve rieng cua Unity
        main = v;
        mUnityPlayer.addView(v, 0, new ViewGroup.LayoutParams(-1, -1));
        v.getHolder().addCallback(new Holder(0));
        dm.registerDisplayListener(this, null);
    }

    /** Bat, tat che do 2 nguoi: kho luu rieng, man tren xoay nguoc. */
    private void setDuo(boolean on) {
        if (mirror == null || on && !Duo.start(getExternalFilesDir(null).getAbsolutePath())) return;
        if (!on) Duo.stop();
        duo = on; duoFinger = 0; mirror.flip = on; mirror.tall(on); mUnityPlayer.displayChanged(0, mirror.input); over.setRotation(on ? 180 : 0); over.invalidate(); if (overBottom != null) overBottom.invalidate();
    }

    /** pt dang nam tren nut 2 nguoi o menu chinh thi doi che do. */
    private boolean modeTap() {
        if (pad == null || mirror == null || mirror.seen != Layouts.HOME) return false;
        float g = mirror.gh / 1080f; if (!Duo.BUTTON.contains((pt[0] - mirror.gw / 2f) / g + 960, pt[1] / g)) return false;
        setDuo(!duo); return true;
    }

    /** Cham trong tran o che do 2 nguoi. Nguoi nay khong phai cho nguoi kia nha tay. pt la toa do khung game. */
    private boolean duoTouch(int p, int action, boolean mapped) {
        if (!duo) return false;
        int bit = 1 << p;
        if (action == MotionEvent.ACTION_DOWN) {
            duoFinger &= ~bit;
            float g = mirror.gh / 1080f; int w = Duo.winner();
            boolean no = w >= 2 && w - 2 != p;    // chua toi luot
            if (mapped && mirror.seen == Layouts.HOME) { Duo.open(p); no |= Duo.CLOSED.contains((pt[0] - mirror.gw / 2f) / g + 960, pt[1] / g); }
            if (no) { duoFinger |= bit; return true; }
            if (mapped && mirror.seen == Layouts.BATTLE && Duo.tap(p, (pt[0] - mirror.gw / 2f) / g + 960, pt[1] / g)) duoFinger |= bit;
        }
        return (duoFinger & bit) != 0;
    }

    /** Lop trong suot ve con tro tay cam; khong nhan cham. */
    private final class Over extends View {
        final Pad.Map m; Over(Context c, Pad.Map m) { super(c); this.m = m; }
        @Override protected void onDraw(Canvas c) {
            if (mirror != null) {
                if (mirror.seen == Layouts.HOME) Duo.button(c, m, duo); else if (duo) Duo.paint(c, m, this == over ? 0 : 1, mirror.seen);
                postInvalidateDelayed(duo ? 66 : 250);
            }
            if (!duo || this == over) pad.paint(c, m);
        }
    }

    private final class PadHost implements Pad.Host {
        public SurfaceView surface() { if (main == null) main = find(mUnityPlayer); return main; }
        public void repaint() { over.invalidate(); if (overBottom != null) overBottom.invalidate(); }
        public boolean touch(int a, float x, float y) {
            if (a == MotionEvent.ACTION_DOWN ? owner != 0 : owner != 3) return false;
            float w = mirror != null ? mirror.gw : mUnityPlayer.getWidth(), ht = mirror != null ? mirror.gh : mUnityPlayer.getHeight(), g = ht / 1080f;
            pt[0] = x * g + w / 2 - 960 * g; pt[1] = y * g;
            if (duo && mirror != null && duoTouch(0, a, true)) return true;
            long t = android.os.SystemClock.uptimeMillis();
            if (a == MotionEvent.ACTION_DOWN) { owner = 3; downTime = t; }
            send(t, a);
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) owner = 0;
            return true;
        }
    }

    private static SurfaceView find(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i); if (v instanceof SurfaceView) return (SurfaceView) v;
            if (v instanceof ViewGroup) { SurfaceView s = find((ViewGroup) v); if (s != null) return s; }
        }
        return null;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { return pad != null && pad.key(e) || super.dispatchKeyEvent(e); }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return pad != null && pad.motion(e) || super.dispatchGenericMotionEvent(e); }

    /** Cham man duoi thi Android gui phim cho cua so o man do, nen cua so nay chuyen phim tay cam ve game. */
    private final class Bottom extends Presentation {
        Bottom(Display d) { super(DualActivity.this, d, android.R.style.Theme_Black_NoTitleBar_Fullscreen); }
        @Override public boolean dispatchKeyEvent(KeyEvent e) {
            if (pad != null && pad.key(e)) return true;
            if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) return DualActivity.super.dispatchKeyEvent(e);
            return super.dispatchKeyEvent(e);
        }
        @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return pad != null && pad.motion(e) || super.dispatchGenericMotionEvent(e); }
    }

    /** Man hinh phu gan lien tren may cam tay. Bo qua TV, man hinh roi va truong hop game dang mo o man phu. */
    private Display second() {
        if (getWindowManager().getDefaultDisplay().getDisplayId() != Display.DEFAULT_DISPLAY) return null;
        for (Display d : dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            DisplayMetrics m = new DisplayMetrics(); d.getRealMetrics(m);
            double in = Math.hypot(m.widthPixels / Math.max(1, m.xdpi), m.heightPixels / Math.max(1, m.ydpi));
            Log.i(Mirror.TAG, "display " + d.getDisplayId() + " " + d.getName() + " " + m.widthPixels + "x" + m.heightPixels + " " + in + " inch");
            if (in < 9) return d;
        }
        return null;
    }

    private final class Holder implements SurfaceHolder.Callback {
        final int i; Holder(int i) { this.i = i; }
        public void surfaceCreated(SurfaceHolder h) {}
        public void surfaceChanged(SurfaceHolder h, int f, int w, int ht) {
            if (mirror == null) return;
            mirror.setWindow(i, h.getSurface(), w, ht);
            if (i == 0) mUnityPlayer.displayChanged(0, mirror.input);
        }
        public void surfaceDestroyed(SurfaceHolder h) { if (mirror != null) mirror.setWindow(i, null, 0, 0); }
    }

    private void showBottom() {
        if (mirror == null || !started || bottom != null) return;
        Display d = second(); if (d == null) return;
        Presentation p = new Bottom(d);
        Window w = p.getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        SurfaceView v = new SurfaceView(p.getContext());
        v.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        v.getHolder().addCallback(new Holder(1));
        v.setOnTouchListener(new View.OnTouchListener() { public boolean onTouch(View x, MotionEvent e) { touchBottom(e); return true; } });
        FrameLayout f = new FrameLayout(p.getContext()); f.addView(v, new FrameLayout.LayoutParams(-1, -1));
        if (pad != null) {
            overBottom = new Over(p.getContext(), new Pad.Map() { public boolean map(RectF r) { return mirror != null && mirror.unmap(r); } });
            f.addView(overBottom, new FrameLayout.LayoutParams(-1, -1));
        }
        p.setContentView(f); p.setCancelable(false);
        try { p.show(); bottom = p; } catch (WindowManager.InvalidDisplayException e) { Log.w(Mirror.TAG, "man phu vua mat", e); }
    }

    private void hideBottom() { if (bottom != null) { bottom.dismiss(); bottom = null; overBottom = null; } release(); }

    private void touchBottom(MotionEvent e) {
        int a = e.getActionMasked();
        if (duo && duoTouch(1, a, a == MotionEvent.ACTION_DOWN && mirror.map(e.getX(), e.getY(), pt))) return;
        if (a == MotionEvent.ACTION_DOWN) {
            if (pad != null) pad.sleep();
            if (owner != 0 || !mirror.map(e.getX(), e.getY(), pt) || modeTap()) return;
            half = duo && Duo.twin() ? mirror.gh : 0; owner = 2; downTime = e.getDownTime(); send(e.getEventTime(), a);
        } else if (owner == 2) {
            if (a == MotionEvent.ACTION_MOVE) { if (mirror.map(e.getX(), e.getY(), pt)) send(e.getEventTime(), a); }
            else if (a == MotionEvent.ACTION_UP) { mirror.map(e.getX(), e.getY(), pt); send(e.getEventTime(), a); owner = 0; }
            else if (a == MotionEvent.ACTION_CANCEL) release();
        }
    }

    private void release() {
        if (owner == 2) { send(android.os.SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL); owner = 0; }
    }

    private float half;              // chon the: cham cua nguoi 2 vao nua duoi khung hinh, noi camera 2 ve
    private void send(long t, int action) {
        MotionEvent m = MotionEvent.obtain(downTime, t, action, pt[0], pt[1] + (owner == 2 ? half : 0), 0);
        m.setSource(InputDevice.SOURCE_TOUCHSCREEN); mUnityPlayer.injectEvent(m); m.recycle();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (duo) {
            android.graphics.Matrix r = new android.graphics.Matrix(); r.setRotate(180, mUnityPlayer.getWidth() / 2f, mUnityPlayer.getHeight() / 2f);
            e.transform(r); pt[0] = e.getX() * mirror.gw / mUnityPlayer.getWidth(); pt[1] = e.getY() * mirror.gh / mUnityPlayer.getHeight();
            if (duoTouch(0, e.getActionMasked(), true)) return true;
        } else if (mirror != null) { pt[0] = e.getX() * mirror.gw / mUnityPlayer.getWidth(); pt[1] = e.getY() * mirror.gh / mUnityPlayer.getHeight(); }
        if (pad != null && e.getActionMasked() == MotionEvent.ACTION_DOWN) pad.sleep();
        if (mirror != null || pad != null) {
            if (owner >= 2) return true;
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { if (owner == 0 && modeTap()) return true; owner = 1; }
            else if (owner != 1) return true;
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) owner = 0;
        }
        return super.dispatchTouchEvent(e);
    }

    // Cham man duoi co the keo tieu diem sang man do; dung de Unity tuong nguoi choi da roi game.
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f || bottom != null && resumed); }
    @Override protected void onResume() { resumed = true; super.onResume(); showBottom(); }
    @Override protected void onPause() { resumed = false; if (pad != null) pad.stop(); super.onPause(); }
    @Override protected void onStart() { super.onStart(); started = true; showBottom(); }
    @Override protected void onStop() { started = false; hideBottom(); super.onStop(); }
    @Override protected void onDestroy() {
        hideBottom();
        if (mirror != null) dm.unregisterDisplayListener(this);
        super.onDestroy();
        if (mirror != null) { mirror.release(); mirror = null; }
    }
    @Override public void onDisplayAdded(int id) { showBottom(); }
    @Override public void onDisplayRemoved(int id) { if (bottom != null && bottom.getDisplay().getDisplayId() == id) hideBottom(); }
    @Override public void onDisplayChanged(int id) {}
}
