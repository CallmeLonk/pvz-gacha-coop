package com.callmelonk.dual;

/**
 * Bo cuc man duoi. Nguon (s*) tinh theo khung game 1920x1080, dich (d*) theo man duoi 1240x1080 cua AYN Thor.
 * May khac ti le: nguon duoc can theo tam ngang, dich duoc thu cho vua.
 */
final class Layouts {
    static final int FULL = 0, PILLAR = 1, CHOOSE = 2, BATTLE = 3, DIALOG = 4, HOME = 5, SHOP = 6, OPTIONS = 7, ALMANAC = 8;
    static final float DW = 1240, DH = 1080;

    static final class R {
        final float sx, sy, sw, sh, dx, dy, dw, dh;
        final int probe; // chi ve khi nut nay dang hien, -1 = luon ve
        R(float sx, float sy, float sw, float sh, float dx, float dy, float dw, float dh, int probe) {
            this.sx = sx; this.sy = sy; this.sw = sw; this.sh = sh;
            this.dx = dx; this.dy = dy; this.dw = dw; this.dh = dh; this.probe = probe;
        }
    }

    // Vien nut: {x, y, w, h, r, g, b, sai so}. Mau lay tu anh chup that tren Thor.
    static final int BACK = 0, AGAIN = 1;
    static final int[][] PROBE = {
        {1545, 990, 20, 40, 91, 92, 121, 22},
        {1255, 60, 240, 8, 95, 50, 26, 30},
    };

    // Diem nhan dang: {x, y, w, h, r, g, b, sai so mau, do lech toi da trong vung}
    static final int[][] CHOOSE_AT = {
        {1218, 300, 6, 200, 133, 71, 37, 16, 10}, {1218, 540, 6, 200, 133, 71, 37, 16, 10}, {6, 20, 6, 120, 140, 74, 39, 16, 12},
        {6, 300, 6, 240, 130, 70, 36, 16, 14}, {6, 560, 6, 240, 130, 70, 36, 16, 14}, {808, 850, 6, 150, 142, 76, 40, 18, 16},
        {300, 210, 350, 10, 133, 71, 37, 16, 10}, {200, 163, 500, 6, 145, 79, 40, 18, 18}, {700, 163, 500, 6, 145, 79, 40, 18, 18}};
    static final int[][] TRAY_AT = {
        {318, 20, 6, 120, 136, 71, 38, 16, 10}, {500, 163, 400, 6, 145, 79, 40, 18, 18}, {1300, 163, 200, 6, 145, 79, 40, 18, 18},
        {900, 2, 500, 5, 182, 97, 52, 28, 24}, {1566, 20, 8, 120, 140, 74, 38, 20, 12}};
    static final int[][] DIALOG_AT = {{640, 300, 30, 100, 51, 53, 60, 14, 12}, {600, 905, 20, 30, 84, 84, 109, 24, 32}};
    static final int[][] HOME_AT = {
        {1760, 24, 40, 24, 37, 87, 183, 9, 5}, {800, 384, 40, 24, 77, 79, 99, 9, 5}, {1160, 744, 40, 20, 73, 76, 95, 9, 5}, {1320, 672, 40, 24, 51, 54, 63, 9, 5}};
    static final int[][] SHOP_AT = {
        {200, 384, 30, 40, 239, 227, 211, 8, 4}, {200, 720, 30, 80, 239, 227, 211, 8, 4}, {240, 192, 30, 20, 235, 210, 95, 10, 6}, {760, 936, 40, 20, 239, 227, 211, 8, 4}};
    static final int[][] ALMANAC_AT = {
        {1324, 520, 32, 40, 134, 71, 38, 14, 12}, {880, 520, 40, 40, 134, 71, 38, 14, 12}, {1160, 556, 60, 16, 134, 71, 38, 14, 12},
        {400, 84, 60, 30, 152, 155, 168, 14, 16}, {1720, 880, 60, 50, 188, 155, 112, 14, 14}, {1450, 900, 60, 60, 213, 173, 126, 14, 12}};
    static final int[][] OPTIONS_AT = {
        {1040, 490, 80, 70, 70, 34, 17, 9, 5}, {1160, 490, 100, 70, 70, 34, 17, 9, 5}, {1240, 560, 60, 40, 70, 34, 17, 9, 5}, {1400, 240, 200, 100, 70, 34, 17, 12, 8}};

    static final R[][] ALL = {
        // Toan canh 16:9
        {new R(0, 0, 1920, 1080, 0, 191.25f, 1240, 697.5f, -1)},
        // Man chon man choi 4:3, bo vien den hai ben
        {new R(240, 0, 1440, 1080, 0, 0, 1240, 1080, -1)},
        // Chon the: dung 1:1, hai nut ben phai doi vao cho trong
        {new R(0, 0, 1240, 1080, 0, 0, 1240, 1080, -1),
         new R(1232, 42, 288, 84, 828, 886, 200, 58, AGAIN),
         new R(1529, 972, 284, 76, 1034, 888, 200, 54, BACK)},
        // Dang danh: mot manh lien tu khay the (kem xeng, gang) xuong het san, keo doc 1.26 lan.
        // Khong tach khay va san: cay hang tren cao qua mep khay, ghep hai ti le se cat doi cay.
        {new R(312, 0, 1568, 1080, 0, 0, 1240, 1080, -1)},
        // Menu tam dung
        {new R(310, 0, 1240, 1080, 0, 0, 1240, 1080, -1)},
        // Menu chinh: bo phan tranh ben trai, giu du moi nut
        {new R(528, 0, 1392, 1080, 0, 0, 1240, 1080, -1)},
        // Cua hang
        {new R(130, 0, 1660, 1080, 0, 0, 1240, 1080, -1)},
        // Cai dat o menu chinh
        {new R(268, 0, 1496, 1080, 0, 0, 1240, 1080, -1)},
        // So tay: the va thong so o tren, nut quay lai o goc duoi; cau chuyen doc o man tren
        {new R(18, 168, 1382, 912, 0, 0, 1240, 985, -1),
         new R(1420, 880, 120, 80, 0, 985, 860, 95, -1),
         new R(1555, 975, 344, 80, 860, 985, 380, 95, -1)},
    };

    /** a = RGBA, hang 0 la dinh man hinh, w x h la khung thu nho cua khung game. */
    static final class Probe {
        final byte[] a; final int w, h; final float k, off;
        final float[] m = new float[4]; // r,g,b trung binh, do lech
        Probe(byte[] a, int w, int h) {
            this.a = a; this.w = w; this.h = h; k = h / 1080f; off = w / 2f - 960 * k;
        }
        void avg(int x, int y, int bw, int bh) {
            int x0 = clamp(Math.round(x * k + off), w - 1), x1 = Math.max(x0 + 1, clamp(Math.round((x + bw) * k + off), w));
            int y0 = clamp(Math.round(y * k), h - 1), y1 = Math.max(y0 + 1, clamp(Math.round((y + bh) * k), h));
            double[] s = new double[3], q = new double[3]; int n = 0;
            for (int j = y0; j < y1; j++) for (int i = x0; i < x1; i++, n++) for (int c = 0; c < 3; c++) {
                int v = a[(j * w + i) * 4 + c] & 255; s[c] += v; q[c] += v * v;
            }
            double d = 0;
            for (int c = 0; c < 3; c++) { m[c] = (float) (s[c] / n); d += Math.sqrt(Math.max(0, q[c] / n - m[c] * (double) m[c])); }
            m[3] = (float) (d / 3);
        }
        boolean is(int x, int y, int bw, int bh, int r, int g, int b, int tol, int dev) {
            avg(x, y, bw, bh);
            return Math.abs(m[0] - r) <= tol && Math.abs(m[1] - g) <= tol && Math.abs(m[2] - b) <= tol && m[3] <= dev;
        }
        /** Do lech mau trong vung tam (x, y): vung trong thi gan 0, co hinh thi cao. */
        float dev(float x, float y, int bw, int bh) { avg((int) x - bw / 2, (int) y - bh / 2, bw, bh); return m[3]; }
        boolean button(int i) { int[] p = PROBE[i]; return is(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], 24); }
        int count(int[][] t) {
            int n = 0;
            for (int[] p : t) if (is(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8])) n++;
            return n;
        }
        /** prev: trang thai dang hien. Can du bang chung moi vao khung khac, con dang o khung do thi chi can hai diem khop la giu. */
        int state(int prev) {
            int c = count(CHOOSE_AT), t = count(TRAY_AT);
            if (c >= (prev == CHOOSE ? 2 : 5) && c >= t) return CHOOSE;
            if (t >= (prev == BATTLE || prev == DIALOG ? 2 : 3))
                return count(DIALOG_AT) == 2 ? DIALOG : BATTLE;
            if (count(ALMANAC_AT) >= 4) return ALMANAC;
            if (count(OPTIONS_AT) >= 3) return OPTIONS;
            if (count(HOME_AT) >= 2) return HOME;
            if (count(SHOP_AT) >= 3) return SHOP;
            avg(40, 60, 150, 960); boolean l = m[0] + m[1] + m[2] < 9 && m[3] < 2;
            avg(1730, 60, 150, 960); boolean r = m[0] + m[1] + m[2] < 9 && m[3] < 2;
            if (l && r) { avg(260, 60, 1400, 960); if (m[0] + m[1] + m[2] > 30) return PILLAR; }
            return FULL;
        }
        static int clamp(int v, int hi) { return v < 0 ? 0 : Math.min(v, hi); }
    }
}
