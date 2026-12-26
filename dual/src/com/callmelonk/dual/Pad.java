package com.callmelonk.dual;

import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.*;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Tay cam: D-pad nhay giua cac nut, can trai re con tro, A bam, B quay lai.
 * Doc khung hinh de biet dang o canh nao roi bam bang cham gia; khong sua code cua game.
 * Moi toa do tinh tren khung 1920x1080 cua game (xem tools/buttons.py).
 */
final class Pad {
    interface Host {
        SurfaceView surface();                       // be mat dang hien game o man chinh
        boolean touch(int action, float x, float y); // cham gia; false = nguoi choi dang cham that
        void repaint();
    }

    // Canh
    static final int NONE = 0, HOME = 1, OPTIONS = 2, SHOP = 3, CHOOSE = 4, BATTLE = 5, DIALOG = 6, ALMANAC = 7, INDEX = 8, LEVELS = 9, SNOW = 10, PAGE = 11;

    /** Mot cho bam duoc: tam, kich thuoc khung sang. slider: keo trai phai thay vi bam. */
    static final class T {
        final float x, y, w, h; final boolean slider; float[] poly;   // poly: vien nut nghieng (x, y, x, y...), khong co thi ve chu nhat
        T(float x, float y, float w, float h) { this(x, y, w, h, false); }
        T(float x, float y, float w, float h, boolean s) { this.x = x; this.y = y; this.w = w; this.h = h; slider = s; }
        T poly(float... p) { poly = p; return this; }
    }

    // Cac nut o man hinh chinh nam nghieng theo tranh: vien do tren anh chup.
    static final T[] HOME_T = {
        new T(1056, 268, 540, 170).poly(768, 192, 885, 188, 925, 152, 1000, 143, 1130, 148, 1175, 176, 1200, 212, 1344, 234, 1332, 375, 1314, 391, 1205, 382, 1000, 342, 772, 312),
        new T(1032, 442, 500, 120).poly(764, 332, 1306, 415, 1288, 545, 1268, 556, 770, 459),
        new T(1025, 585, 450, 120).poly(780, 482, 1268, 566, 1250, 687, 780, 586),
        new T(1007, 712, 420, 110).poly(781, 609, 1239, 710, 1218, 816, 783, 706),
        new T(1619, 367, 170, 170).poly(1548, 273, 1710, 298, 1700, 473, 1533, 440),
        new T(1825, 400, 160, 170).poly(1745, 300, 1907, 330, 1895, 502, 1730, 468),
        new T(633, 390, 170, 154), new T(682, 888, 256, 216),
        new T(925, 924, 190, 200).poly(875, 818, 1030, 852, 980, 1033, 822, 995),
        new T(1113, 890, 160, 180), new T(1231, 935, 120, 170), new T(1358, 915, 138, 180)};
    // Nut xoa file luu co y khong nam trong danh sach: muon bam phai re con tro toi.
    static final T[] OPTIONS_T = {new T(627, 824, 540, 134), new T(685, 307, 320, 56, true), new T(685, 385, 320, 56, true), new T(622, 554, 329, 56),
        new T(1210, 232, 329, 56), new T(1210, 334, 329, 56), new T(1210, 433, 329, 56)};
    static final T[] DIALOG_T = {new T(923, 850, 600, 140), new T(990, 293, 330, 52, true), new T(990, 378, 330, 52, true), new T(773, 484, 135, 58),
        new T(929, 484, 135, 58), new T(1080, 484, 135, 58), new T(924, 616, 355, 58), new T(924, 693, 354, 58)};
    static final T[] SHOP_T = {new T(352, 440, 220, 310), new T(627, 440, 220, 310), new T(901, 440, 220, 310), new T(352, 790, 220, 310), new T(627, 790, 220, 310),
        new T(901, 790, 220, 310), new T(1113, 301, 160, 165), new T(303, 71, 347, 58)};
    static final float[] COL = {522, 684, 841, 994, 1147, 1298, 1450, 1604, 1768}, ROW = {238, 406, 594, 782, 976};
    static final int SLOTS = 10;
    static final float SLOT0 = 522, SLOTW = 105, SLOTY = 88;

    private final Host host;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Bitmap bmp = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888);
    private final byte[] px = new byte[480 * 270 * 4];
    private Layouts.Probe frame;
    private boolean copying, on, free, held;       // held: A dang giu khi re con tro
    private int state = -1, scene = NONE, cand = NONE, seen;
    private List<T> list = new ArrayList<T>();
    private T cur;
    private float cx = 960, cy = 540, sx, sy;
    private int col = 0, row = 2, slot = 0;
    private boolean maybeHolding;                  // vua trong, co the game van dang cam the
    private long busyUntil, lastMove, flipped;     // flipped: vua lat trang chon man
    private int hatX, hatY; private long hatAt, keyAt;

    Pad(Host host) { this.host = host; }

    // ---------------------------------------------------------------- phim

    boolean key(KeyEvent e) {
        int k = e.getKeyCode(); boolean dpad = k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_CENTER;
        if (!dpad && !KeyEvent.isGamepadButton(k)) return false;
        boolean pad = (e.getSource() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (e.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            || (e.getSource() & InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD;
        if (dpad && !pad) return false;
        if (k == KeyEvent.KEYCODE_BUTTON_MODE) return false;
        if (e.getAction() == KeyEvent.ACTION_UP) { if (k == KeyEvent.KEYCODE_BUTTON_A || k == KeyEvent.KEYCODE_DPAD_CENTER) release(); return true; }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        boolean first = e.getRepeatCount() == 0;
        if (dpad && k != KeyEvent.KEYCODE_DPAD_CENTER) {
            if (hatX != 0 || hatY != 0) return true;   // may gui ca hai kieu: chi nghe mot
            long t = SystemClock.uptimeMillis();
            if (!first && t - keyAt < 110) return true;
            keyAt = t;
            dir(k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0, k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0);
        } else if (first) button(k);
        return true;
    }

    boolean motion(MotionEvent e) {
        if ((e.getSource() & InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK || e.getAction() != MotionEvent.ACTION_MOVE) return false;
        int x = Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_X)), y = Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_Y));
        if (x != hatX || y != hatY) {
            hatX = x; hatY = y; h.removeCallbacks(repeat);
            if (x != 0 || y != 0) { dir(x, y); h.postDelayed(repeat, 380); }
        }
        sx = dead(e.getAxisValue(MotionEvent.AXIS_X)); sy = dead(e.getAxisValue(MotionEvent.AXIS_Y));
        if (sx != 0 || sy != 0) { if (lastMove == 0) { lastMove = SystemClock.uptimeMillis(); h.post(glide); } }
        int r = Math.abs(e.getAxisValue(MotionEvent.AXIS_RZ)) > .6f ? (e.getAxisValue(MotionEvent.AXIS_RZ) > 0 ? 1 : -1) : 0;
        if (r != rs) { rs = r; h.removeCallbacks(scroller); if (r != 0) h.post(scroller); }
        return true;
    }
    private int rs;
    private final Runnable scroller = new Runnable() { public void run() { if (rs != 0) { wake(); scroll(rs * 2); h.postDelayed(this, 320); } } };
    private final Runnable repeat = new Runnable() { public void run() { dir(hatX, hatY); h.postDelayed(this, 120); } };
    private static float dead(float v) { float a = Math.abs(v); return a < .18f ? 0 : Math.signum(v) * (a - .18f) / .82f; }

    private final Runnable glide = new Runnable() { public void run() {
        long t = SystemClock.uptimeMillis(); float dt = Math.min(50, t - lastMove) / 1000f;
        if (sx == 0 && sy == 0) { lastMove = 0; return; }
        lastMove = t; wake();
        if (!free) { free = true; if (scene == BATTLE) { cx = COL[col]; cy = ROW[row]; } }
        float v = (float) Math.hypot(sx, sy), sp = 250 + 1250 * Math.min(1, v * v);
        cx = Math.max(4, Math.min(1916, cx + sx / v * Math.min(1, v) * sp * dt * 1.0f)); cy = Math.max(4, Math.min(1076, cy + sy / v * Math.min(1, v) * sp * dt));
        if (held && !host.touch(MotionEvent.ACTION_MOVE, cx, cy)) held = false;
        host.repaint(); h.postDelayed(this, 16);
    } };

    /** Lan bam dau sau khi cham man hinh chi hien con tro, tru khi canh da biet ro. */
    private boolean wake() {
        if (on) return false;
        on = true; free = false; seen = 0; scene = NONE; state = -1; h.removeCallbacks(poll); poll.run(); return true;
    }

    /** Nguoi choi cham man hinh: an con tro. */
    void sleep() {
        if (!on) return;
        if (held) { held = false; host.touch(MotionEvent.ACTION_CANCEL, cx, cy); }
        on = false; h.removeCallbacks(poll); host.repaint();
    }

    void stop() { sx = sy = 0; hatX = hatY = rs = 0; h.removeCallbacks(repeat); h.removeCallbacks(scroller); sleep(); }

    // ---------------------------------------------------------------- hanh dong

    private void dir(int dx, int dy) {
        flipped = 0;
        if (wake()) return;
        if (scene == BATTLE) {
            if (free) { free = false; near(); }
            else { col = clamp(col + dx, COL.length); row = clamp(row + dy, ROW.length); }
        } else if (list.isEmpty()) {
            free = true; cx = Math.max(4, Math.min(1916, cx + dx * 60)); cy = Math.max(4, Math.min(1076, cy + dy * 60));
        } else {
            if (!free && cur != null && cur.slider && dx != 0) { slide(cur, dx); return; }
            if (!free && cur != null && dy != 0 && cards(cur) && edge(cur, dy)) { scroll(dy); return; }
            T best = null; float bs = Float.MAX_VALUE;
            for (T t : list) {
                if (t == cur && !free) continue;
                float ax = t.x - cx, ay = t.y - cy, along = ax * dx + ay * dy;
                // Do lech ngang tinh toi mep nut, khong tinh toi tam: nut to van de cham toi.
                float side = dx != 0 ? Math.max(0, Math.abs(ay) - t.h / 2) : Math.max(0, Math.abs(ax) - t.w / 2), mid = dx != 0 ? Math.abs(ay) : Math.abs(ax);
                if (along < 12 || along < mid * .35f) continue;
                float s = along + side * 2.4f + mid * .3f;
                if (s < bs) { bs = s; best = t; }
            }
            if (best != null) focus(best);
            else if (free) snap();
        }
        host.repaint();
    }

    private void near() {
        for (int i = 1; i < COL.length; i++) if (Math.abs(COL[i] - cx) < Math.abs(COL[col] - cx)) col = i;
        for (int i = 0; i < ROW.length; i++) if (Math.abs(ROW[i] - cy) < Math.abs(ROW[row] - cy)) row = i;
    }

    private void snap() { T b = null; for (T t : list) if (b == null || Math.hypot(t.x - cx, t.y - cy) < Math.hypot(b.x - cx, b.y - cy)) b = t; if (b != null) focus(b); }

    private void focus(T t) { cur = t; free = false; cx = t.x; cy = t.y; }

    private void button(int k) {
        boolean fresh = wake();
        switch (k) {
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER:
                if (fresh) return;
                if (free) { if (host.touch(MotionEvent.ACTION_DOWN, cx, cy)) held = true; }
                else if (scene == BATTLE) plant();
                else if (cur != null && !cur.slider) tap(cur.x, cur.y);
                break;
            case KeyEvent.KEYCODE_BUTTON_B: back(); break;
            case KeyEvent.KEYCODE_BUTTON_X:
                if (scene == BATTLE) { drop(); tap(1641, 88); aim(); }
                break;
            case KeyEvent.KEYCODE_BUTTON_Y:
                if (scene == BATTLE && !fresh) aim();
                break;
            case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_BUTTON_R1: shoulder(k == KeyEvent.KEYCODE_BUTTON_L1 ? -1 : 1); break;
            case KeyEvent.KEYCODE_BUTTON_L2:
                if (scene == BATTLE && glove()) { drop(); tap(1806, 88); }
                break;
            case KeyEvent.KEYCODE_BUTTON_R2: case KeyEvent.KEYCODE_BUTTON_SELECT:
                if (scene == BATTLE) tap(219, 882);
                break;
            case KeyEvent.KEYCODE_BUTTON_START:
                if (scene == BATTLE) tap(219, 982); else if (scene == DIALOG) tap(923, 850); else if (scene == CHOOSE) tap(1024, 1008);
                break;
        }
        host.repaint();
    }

    private void release() { if (held) { held = false; host.touch(MotionEvent.ACTION_UP, cx, cy); } }

    private void back() {
        switch (scene) {
            case OPTIONS: tap(627, 824); break;
            case DIALOG: tap(923, 850); break;
            case SHOP: tap(303, 71); break;
            case CHOOSE: tap(1671, 1010); break;
            case ALMANAC: tap(1729, 1016); break;
            case INDEX: case LEVELS: case PAGE: tap(506, 1016); break;
            case SNOW: tap(185, 1016); break;
            case BATTLE: maybeHolding = true; drop(); break;
        }
    }

    private void aim() { if (free) tap(cx, cy); else tap(COL[col], ROW[row]); }

    /** The sang = san sang; the toi = dang hoi, thieu nang, hoac dang duoc cam tren tay. */
    private boolean card(int i) { return frame != null && frame.dev(SLOT0 + SLOTW * i, SLOTY, 50, 80) > 6; }
    private boolean ready(int i) {
        if (!card(i)) return false;
        frame.avg((int) (SLOT0 - 22 + SLOTW * i), 120, 44, 24); return frame.m[0] + frame.m[1] + frame.m[2] > 330;
    }
    private boolean glove() { return frame != null && frame.is(1725, 20, 8, 120, 148, 71, 30, 30, 26); }

    /** Tra the dang cam ve khay. Bam vao the dang hoi khong co tac dung gi nen lam thua cung vo hai. */
    private void drop() { if (maybeHolding && card(slot) && !ready(slot)) tap(SLOT0 + SLOTW * slot, SLOTY); maybeHolding = false; }

    private void plant() {
        if (ready(slot)) tap(SLOT0 + SLOTW * slot, SLOTY);
        maybeHolding = true; tap(COL[col], ROW[row]);
    }

    private void shoulder(int d) {
        if (scene == BATTLE) {
            drop();
            for (int i = 1; i <= SLOTS; i++) { int s = (slot + d * i % SLOTS + SLOTS) % SLOTS; if (card(s)) { slot = s; break; } }
        } else if (scene == LEVELS) {
            for (T t : list) if (t.y == 991 && (d < 0) == (t.x < 1400)) { tap(t.x, t.y); flipped = SystemClock.uptimeMillis(); break; }
        } else if (scene == CHOOSE || scene == ALMANAC) scroll(d * 4);
    }

    // Keo thanh truot am luong
    private void slide(T t, int d) {
        if (frame == null || SystemClock.uptimeMillis() < busyUntil) return;
        // Trong tam cua cho sang hon nen: tay keo sang hon thanh khoang 20-50 muc.
        float[] l = new float[80]; float low = 0, s = 0, w = 0; int x0 = (int) t.x - 160;
        for (int i = 0; i < 80; i++) { frame.avg(x0 + i * 4, (int) t.y - 14, 4, 20); l[i] = frame.m[0] + frame.m[1] + frame.m[2]; low += l[i] / 80; }
        for (int i = 0; i < 80; i++) if (l[i] > low + 30) { s += (l[i] - low) * i; w += l[i] - low; }
        if (w == 0) return;
        float x = x0 + s / w * 4 + 5.4f;
        drag(x, t.y, Math.max(t.x - 155, Math.min(t.x + 155, x + d * 24 + 3.2f)), t.y);
    }

    // Cuon danh sach the: chi keo duoc thanh cuon, nen tim tay keo tren thanh roi keo.
    private void scroll(int rows) {
        if (frame == null || scene != CHOOSE && scene != ALMANAC || SystemClock.uptimeMillis() < busyUntil) return;
        int x = scene == ALMANAC ? 836 : 816, y0 = scene == ALMANAC ? 276 : 308, y1 = 830, a = -1, b = -1;
        for (int y = y0; y < y1; y += 4) { frame.avg(x, y, 8, 4); boolean lit = frame.m[0] > 120; if (lit && a < 0) a = y; if (lit) b = y; else if (a >= 0) break; }
        if (a < 0) return;
        float y = (a + b) / 2f + 2; drag(x + 3, y, x + 3, Math.max(y0 - 20, Math.min(y1 + 20, y + rows * STEP)));
    }
    static final float STEP = 37.5f;

    private boolean cards(T t) { return (scene == CHOOSE || scene == ALMANAC) && t.w == 92 && t.y > 200; }
    private boolean edge(T t, int dy) {
        if (dy < 0) return t.y < 320 && frame != null && scrolled();
        if (scene == CHOOSE && !below(t)) return false;
        return t.y > 304 + 134 * 4.5f;
    }
    private boolean below(T t) { for (T o : list) if (cards(o) && o.y > 304 + 134 * 4.5f) return true; return false; }
    private boolean scrolled() { int x = scene == ALMANAC ? 836 : 816; frame.avg(x, scene == ALMANAC ? 292 : 324, 8, 8); return frame.m[0] < 120; }

    // ---------------------------------------------------------------- cham gia, lam lan luot

    private final ArrayList<float[]> queue = new ArrayList<float[]>();
    private boolean running;
    private void tap(float x, float y) { step(MotionEvent.ACTION_DOWN, x, y, 80); step(MotionEvent.ACTION_UP, x, y, 60); }
    private void drag(float x, float y, float u, float v) {
        step(MotionEvent.ACTION_DOWN, x, y, 40);
        for (int i = 1; i <= 4; i++) step(MotionEvent.ACTION_MOVE, x + (u - x) * i / 4, y + (v - y) * i / 4, 17);
        step(MotionEvent.ACTION_MOVE, u, v, 25); step(MotionEvent.ACTION_UP, u, v, 50);
        busyUntil = SystemClock.uptimeMillis() + 230; h.postDelayed(new Runnable() { public void run() { grab(); } }, 200);
    }
    private void step(int a, float x, float y, int wait) { queue.add(new float[]{a, x, y, wait}); if (!running) { running = true; next.run(); } }
    private final Runnable next = new Runnable() { public void run() {
        if (queue.isEmpty()) { running = false; return; }
        float[] s = queue.remove(0);
        if (!host.touch((int) s[0], s[1], s[2])) { queue.clear(); running = false; return; }
        h.postDelayed(this, (long) s[3]);
    } };

    // ---------------------------------------------------------------- nhan canh

    private final Runnable poll = new Runnable() { public void run() { h.removeCallbacks(this); if (!on) return; grab(); h.postDelayed(this, 160); } };

    private void grab() {
        SurfaceView v = host.surface();
        if (copying || v == null || !v.getHolder().getSurface().isValid()) return;
        copying = true;
        try {
            PixelCopy.request(v, bmp, new PixelCopy.OnPixelCopyFinishedListener() { public void onPixelCopyFinished(int r) {
                copying = false; if (r != PixelCopy.SUCCESS || !on) return;
                bmp.copyPixelsToBuffer(ByteBuffer.wrap(px)); frame = new Layouts.Probe(px, 480, 270); look();
            } }, h);
        } catch (IllegalArgumentException e) { copying = false; }   // be mat vua bi huy
    }

    private void look() {
        int s = frame.state(state); state = s; int n = NONE;
        switch (s) {
            case Layouts.HOME: n = HOME; break;
            case Layouts.OPTIONS: n = OPTIONS; break;
            case Layouts.SHOP: n = SHOP; break;
            case Layouts.CHOOSE: n = CHOOSE; break;
            case Layouts.BATTLE: n = BATTLE; break;
            case Layouts.DIALOG: n = DIALOG; break;
            case Layouts.ALMANAC: n = ALMANAC; break;
            case Layouts.PILLAR:
                n = frame.is(340, 628, 16, 40, 92, 94, 123, 16, 16) ? LEVELS
                    : frame.is(464, 800, 20, 44, 143, 67, 27, 22, 16) && frame.is(1162, 800, 20, 44, 83, 64, 60, 22, 16) ? INDEX : PAGE; break;
            default: if (frame.is(50, 965, 270, 8, 96, 99, 126, 16, 16)) n = SNOW;
        }
        if (n != cand) { cand = n; seen = 0; }
        if (++seen < 2) { h.postDelayed(new Runnable() { public void run() { grab(); } }, 30); return; }
        boolean enter = n != scene; scene = n;
        List<T> l = targets(); T c = null;
        if (cur != null) for (T t : l) if (Math.hypot(t.x - cur.x, t.y - cur.y) < 30) { c = t; break; }
        list = l;
        if (enter) { free = false; maybeHolding = false; cur = null; if (scene == BATTLE) { if (!card(slot)) for (int i = 0; i < SLOTS; i++) if (card(i)) { slot = i; break; } } else if (!l.isEmpty()) focus(first(l)); }
        else if (scene == LEVELS && SystemClock.uptimeMillis() - flipped < 1200 && !free) focus(first(l));
        else if (c != null) cur = c;
        else if (cur != null && cards(cur) && SystemClock.uptimeMillis() < busyUntil + 400) l.add(cur);   // dang cuon: giu nguyen o
        else if (!free && scene != BATTLE && !l.isEmpty()) snap();
        host.repaint();
    }

    /** O chon san khi vao canh: man choi moi nhat, con lai la nut dau danh sach. */
    private T first(List<T> l) {
        T b = l.get(0);
        if (scene == LEVELS || scene == SNOW) for (T t : l) if (t.h == 196) b = t;
        return b;
    }

    private void add(List<T> l, T... a) { for (T t : a) l.add(t); }
    private void see(List<T> l, float x, float y, float w, float ht, int pw, int ph, float min) { if (frame.dev(x, y, pw, ph) > min) l.add(new T(x, y, w, ht)); }

    private List<T> targets() {
        List<T> l = new ArrayList<T>();
        switch (scene) {
            case HOME: add(l, HOME_T); break;
            case OPTIONS: add(l, OPTIONS_T); break;
            case DIALOG: add(l, DIALOG_T); break;
            case SHOP: add(l, SHOP_T); see(l, 1453, 968, 200, 130, 160, 80, 30); break;
            case INDEX: add(l, new T(623, 828, 337, 91), new T(1322, 828, 337, 91), new T(506, 1016, 319, 54)); break;
            case PAGE: add(l, new T(506, 1016, 319, 54)); break;
            case LEVELS:
                if (frame.dev(413, 392, 120, 100) > 20) for (int r = 0; r < 2; r++) for (int i = 0; i < 5; i++) see(l, 413 + 248 * i, 392 + 400 * r, 192, 196, 120, 100, 20);
                else see(l, 952, 468, 220, 196, 120, 100, 20);
                add(l, new T(508, 649, 355, 60), new T(505, 949, 284, 80), new T(506, 1016, 319, 54));
                see(l, 1325, 991, 150, 110, 100, 60, 16); see(l, 1502, 991, 150, 110, 100, 60, 16); break;
            case SNOW:
                for (int r = 0; r < 2; r++) for (int i = 0; i < 8; i++) see(l, 109 + 232 * i, 333 + 340 * r, 192, 196, 120, 100, 24);
                add(l, new T(185, 945, 284, 80), new T(185, 1016, 319, 54)); break;
            case CHOOSE:
                for (int r = 0; r < 6; r++) for (int i = 0; i < 8; i++) see(l, 71 + 97 * i, 304 + 134 * r, 92, 130, 50, 70, 6);
                if (l.isEmpty()) l.add(new T(1024, 1008, 280, 80));
                else add(l, new T(1024, 1008, 280, 80));
                add(l, new T(1671, 1010, 284, 80));
                for (int i = 0; i < SLOTS; i++) see(l, 213 + 104 * i, 88, 96, 140, 50, 80, 6);
                see(l, 1377, 84, 288, 88, 200, 50, 14); break;
            case ALMANAC:
                for (int r = 0; r < 6; r++) for (int i = 0; i < 8; i++) see(l, 90 + 97 * i, 304 + 134 * r, 92, 130, 50, 70, 6);
                add(l, new T(1729, 1016, 319, 54)); break;
        }
        return l;
    }

    // ---------------------------------------------------------------- ve

    /** Ve len mot man hinh. m doi hinh chu nhat cua game sang man do; tra ve false neu cho do khong hien o man nay. */
    interface Map { boolean map(RectF r); }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    void paint(Canvas c, Map m) {
        if (!on) return;
        float u = c.getHeight() / 1080f;
        if (scene == BATTLE) {
            if (card(slot)) { r.set(SLOT0 + SLOTW * slot - 50, 14, SLOT0 + SLOTW * slot + 50, 164); if (m.map(r)) ring(c, u); }
            if (!free) { r.set(COL[col] - 76, ROW[row] - (row == 0 ? 62 : 88), COL[col] + 76, ROW[row] + 82); if (m.map(r)) ring(c, u); }
        } else if (!free && cur != null && cur.poly != null) outline(c, m, u, cur);
        else if (!free && cur != null) { r.set(cur.x - cur.w / 2 - 6, cur.y - cur.h / 2 - 6, cur.x + cur.w / 2 + 6, cur.y + cur.h / 2 + 6); if (m.map(r)) ring(c, u); }
        if (free) {
            r.set(cx, cy, cx, cy); if (!m.map(r)) return;
            float x = r.left, y = r.top, k = u * 1.5f * (held ? .85f : 1); Path a = new Path();
            a.moveTo(x, y); a.lineTo(x, y + 40 * k); a.lineTo(x + 10 * k, y + 31 * k); a.lineTo(x + 17 * k, y + 46 * k); a.lineTo(x + 24 * k, y + 43 * k); a.lineTo(x + 17 * k, y + 28 * k); a.lineTo(x + 30 * k, y + 28 * k); a.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0xffffee50); c.drawPath(a, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(4 * u); p.setColor(0xff3a2408); c.drawPath(a, p);
        }
    }

    private void outline(Canvas c, Map m, float u, T t) {
        float a = 1e9f, b = 1e9f, x1 = 0, y1 = 0; float[] q = t.poly;
        for (int i = 0; i < q.length; i += 2) { a = Math.min(a, q[i]); x1 = Math.max(x1, q[i]); b = Math.min(b, q[i + 1]); y1 = Math.max(y1, q[i + 1]); }
        r.set(a, b, x1, y1); if (!m.map(r)) return;
        float kx = r.width() / (x1 - a), ky = r.height() / (y1 - b); Path z = new Path();
        for (int i = 0; i < q.length; i += 2) {
            float x = r.left + (q[i] - a) * kx, y = r.top + (q[i + 1] - b) * ky;
            if (i == 0) z.moveTo(x, y); else z.lineTo(x, y);
        }
        z.close(); p.setStyle(Paint.Style.STROKE); p.setPathEffect(new CornerPathEffect(16 * u));
        p.setColor(0xff3a2408); p.setStrokeWidth(12 * u); c.drawPath(z, p);
        p.setColor(0xffffee50); p.setStrokeWidth(6 * u); c.drawPath(z, p); p.setPathEffect(null);
    }

    private void ring(Canvas c, float u) {
        p.setStyle(Paint.Style.STROKE); float q = 16 * u;
        p.setColor(0xff3a2408); p.setStrokeWidth(12 * u); c.drawRoundRect(r, q, q, p);
        p.setColor(0xffffee50); p.setStrokeWidth(6 * u); c.drawRoundRect(r, q, q, p);
    }

    private static int clamp(int v, int n) { return Math.max(0, Math.min(n - 1, v)); }
}
