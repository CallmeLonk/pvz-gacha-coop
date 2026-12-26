package com.callmelonk.dual;

import android.graphics.*;
import android.util.Log;

/** Che do 2 nguoi: cau noi toi libduo.so. Toa do theo khung 1920x1080 cua game. Nguoi 0 = man tren, nguoi 1 = man duoi. */
final class Duo {
    static final int SHOVEL = -2;
    private static boolean loaded, ready;

    static native boolean install(String dir, String wait);
    static native void enable(boolean on);
    static native int state();
    static native int winner();
    static native void open(int p);
    static native int opened();
    static native boolean twin();
    static native boolean active();
    static native int selected(int p);
    static native void pick(int p, int slot);
    static native void plant(int p, int x, int y);

    static boolean load() {
        if (!loaded) try { System.loadLibrary("duo"); loaded = true; } catch (UnsatisfiedLinkError e) { Log.w(Mirror.TAG, "khong co libduo", e); }
        return loaded;
    }
    /** Goi sau khi Unity da ve khung dau tien. */
    static boolean start(String dir) { if (!ready && load()) ready = install(dir, Txt.READY); if (ready) enable(true); return ready; }
    static void stop() { if (ready) enable(false); }

    /** true = da nhan cham nay; false = de game tu xu ly (menu, tang toc...). */
    static boolean tap(int p, float x, float y) {
        if (state() != 2) return false;
        if (y < 165 && x >= 470 && x < 1560) { pick(p, Math.max(0, Math.min(9, Math.round((x - Pad.SLOT0) / Pad.SLOTW)))); return true; }
        if (y < 165 && x >= 1560 && x < 1730) { pick(p, SHOVEL); return true; }
        if (y < 165 || x < 440 || x > 1866) return false;
        if (selected(p) == -1) return false;      // khong cam gi: de game nhan (cham nang dang roi)
        plant(p, near(Pad.COL, x), near(Pad.ROW, y)); return true;
    }
    private static int near(float[] a, float v) { int b = 0; for (int i = 1; i < a.length; i++) if (Math.abs(a[i] - v) < Math.abs(a[b] - v)) b = i; return b; }

    /** Nut bat, tat che do o menu chinh, toa do khung game. */
    static final RectF BUTTON = new RectF(1475, 930, 1875, 1030);
    /** Minigame, sinh ton chua choi duoc hai nguoi. */
    static final RectF CLOSED = new RectF(1525, 262, 1915, 515);
    static void button(Canvas c, Pad.Map m, boolean on) {
        if (on) closed(c, m);
        R.set(BUTTON); if (!m.map(R)) return;
        float r = R.height() * .25f;
        P.setStyle(Paint.Style.FILL); P.setColor(on ? 0xff2f7d32 : 0xff6b4a24); c.drawRoundRect(R, r, r, P);
        P.setStyle(Paint.Style.STROKE); P.setColor(0xffffe08a); P.setStrokeWidth(R.height() * .05f); c.drawRoundRect(R, r, r, P);
        text(c, on ? Txt.ON : Txt.OFF, 0xffffffff);
    }
    /** Phan tranh ve tren hai to giay (chua ten tro choi va dinh ghim lai), toa do khung game. */
    private static final float[][] PAPER = {
        {1551, 284, 1640, 285, 1705, 301, 1699, 412, 1552, 402, 1543, 380},
        {1750, 312, 1836, 313, 1902, 328, 1897, 446, 1753, 434, 1742, 410}};
    private static final float[][] PIN = {{1608, 281, 1636, 308}, {1805, 309, 1834, 336}};
    /** To giay bac mau va dong dau "chi 1 nguoi", nghieng theo tam bang. */
    private static void closed(Canvas c, Pad.Map m) {
        R.set(CLOSED); if (!m.map(R)) return;
        c.save(); c.translate(R.left, R.top); c.scale(R.width() / CLOSED.width(), R.height() / CLOSED.height()); c.translate(-CLOSED.left, -CLOSED.top);
        for (int k = 0; k < 2; k++) {
            float[] q = PAPER[k]; Path z = new Path(), g = new Path();
            z.moveTo(q[0], q[1]); for (int i = 2; i < q.length; i += 2) z.lineTo(q[i], q[i + 1]); z.close();
            g.addOval(new RectF(PIN[k][0], PIN[k][1], PIN[k][2], PIN[k][3]), Path.Direction.CW); z.op(g, Path.Op.DIFFERENCE);
            P.setStyle(Paint.Style.FILL); P.setColor(0xb8f6eab4); P.setMaskFilter(new BlurMaskFilter(5, BlurMaskFilter.Blur.NORMAL)); c.drawPath(z, P); P.setMaskFilter(null);
            c.save(); c.translate(k == 0 ? 1624 : 1823, k == 0 ? 358 : 388); c.rotate(-12);
            P.setStyle(Paint.Style.STROKE); P.setStrokeWidth(4); P.setColor(0xd8b3261e); c.drawRoundRect(new RectF(-66, -24, 66, 24), 8, 8, P);
            R.set(-62, -24, 62, 24); text(c, Txt.SOLO, 0xd8b3261e); c.restore();
        }
        c.restore();
    }
    private static void banner(Canvas c, Pad.Map m, String s, float y) {
        if (y < 50) R.set(700, y, 1200, y + 46); else R.set(620, y, 1300, y + 80); if (!m.map(R)) return;
        P.setStyle(Paint.Style.FILL); P.setColor(0xc0201008); c.drawRoundRect(R, 20, 20, P); text(c, s, 0xffffee80);
    }
    /** Chu nam giua R, thu nho cho vua. */
    private static void text(Canvas c, String s, int color) {
        P.setStyle(Paint.Style.FILL); P.setColor(color); P.setTextAlign(Paint.Align.CENTER); P.setTypeface(Typeface.DEFAULT_BOLD);
        P.setTextSize(R.height() * .5f); float w = P.measureText(s); if (w > R.width() * .92f) P.setTextSize(P.getTextSize() * R.width() * .92f / w);
        c.drawText(s, R.centerX(), R.centerY() - (P.ascent() + P.descent()) / 2, P);
    }

    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF R = new RectF();

    /** Loi nhac luc rut the, khoe the, vao cua hang. Khay, nang, the dang chon do chinh game ve (duo.c). */
    static void paint(Canvas c, Pad.Map m, int p, int scene) {
        int w = winner();
        if (w >= 2) {                              // che han dong tieu de cua game
            R.set(330, 28, 1590, 152); if (!m.map(R)) return;
            P.setStyle(Paint.Style.FILL); P.setColor(0xff4a2410); c.drawRoundRect(R, 20, 20, P); text(c, w - 2 == p ? Txt.YOURS : Txt.THEIRS, 0xffffee80); return;
        }
        if (w >= 0) { banner(c, m, w == p ? Txt.DRAW : Txt.WAIT_DRAW, 470); return; }
        if (scene == Layouts.SHOP) { banner(c, m, opened() == p ? Txt.SHOP : Txt.THEIR_SHOP, 4); return; }
    }
}
