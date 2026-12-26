package com.callmelonk.dual;

import android.graphics.SurfaceTexture;
import android.opengl.*;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Surface;
import java.nio.*;
import java.util.concurrent.CountDownLatch;

/** Nhan khung hinh cua Unity qua SurfaceTexture roi ve len hai man hinh. Moi lenh GL chay tren mot luong rieng. */
final class Mirror {
    static final String TAG = "PVZDual";
    static final int PW = 480;                       // khung thu nho de nhan trang thai
    final int gw, gh, ph;
    Surface input;

    /** Bo cuc dang hien o man duoi; luong giao dien doc de doi toa do cham. */
    volatile Layouts.R[] shown = {};
    volatile int bw = 1, bh = 1;
    volatile boolean flip;                           // che do 2 nguoi: man tren xoay nguoc cho nguoi ngoi doi dien
    volatile int seen = -1;                          // trang thai dang hien, cho luong giao dien doc

    private int views = 1; private long quiet;       // views = 2: Unity ve khung cao gap doi, nua tren cho man tren, nua duoi cho man duoi

    private final HandlerThread thread = new HandlerThread("PVZDual", android.os.Process.THREAD_PRIORITY_DISPLAY);
    private final Handler h;
    private EGLDisplay dpy; private EGLContext ctx; private EGLConfig cfg;
    private EGLSurface pb = EGL14.EGL_NO_SURFACE;
    private final EGLSurface[] win = {EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE};
    private final int[][] size = {{1, 1}, {1, 1}};
    private SurfaceTexture st; private int tex, fbo, prog, uSrc, uDst, uMat, aPos;
    private final float[] mat = new float[16];
    private final ByteBuffer pix; private final byte[] arr;
    private int frame, state = -1, cand = -1, hits, mask = -1, candMask = -1, maskHits;
    private boolean got, dead;

    Mirror(int gw, int gh) {
        this.gw = gw; this.gh = gh; ph = Math.max(1, Math.round(PW * (float) gh / gw));
        pix = ByteBuffer.allocateDirect(PW * ph * 4).order(ByteOrder.nativeOrder()); arr = new byte[PW * ph * 4];
        thread.start(); h = new Handler(thread.getLooper());
        run(new Runnable() { public void run() { init(); } });
    }

    /** Che do 2 nguoi: moi man mot goc nhin. Che den mot luc cho Unity doi kich thuoc xong. */
    void tall(final boolean on) {
        run(new Runnable() { public void run() {
            views = on ? 2 : 1; st.setDefaultBufferSize(gw, gh * views); quiet = android.os.SystemClock.uptimeMillis() + 900; } });
    }

    boolean ok() { return input != null; }

    private void run(final Runnable r) {
        final CountDownLatch l = new CountDownLatch(1);
        h.post(new Runnable() { public void run() {
            try { r.run(); } catch (RuntimeException e) { Log.e(TAG, "gl", e); } finally { l.countDown(); } } });
        try { l.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private void init() {
        dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); int[] v = new int[2];
        if (!EGL14.eglInitialize(dpy, v, 0, v, 1)) throw new RuntimeException("eglInitialize");
        int[] at = {EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT | EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE};
        EGLConfig[] cs = new EGLConfig[1];
        if (!EGL14.eglChooseConfig(dpy, at, 0, cs, 0, 1, v, 0) || v[0] < 1) throw new RuntimeException("eglChooseConfig");
        cfg = cs[0];
        ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        pb = EGL14.eglCreatePbufferSurface(dpy, cfg, new int[]{EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
        if (!EGL14.eglMakeCurrent(dpy, pb, pb, ctx)) throw new RuntimeException("eglMakeCurrent");
        prog = GLES20.glCreateProgram();
        // aPos 0..1, goc tren trai. uSrc/uDst = x,y,w,h chuan hoa 0..1.
        shader(GLES20.GL_VERTEX_SHADER, "attribute vec2 aPos;uniform vec4 uSrc,uDst;uniform mat4 uMat;varying vec2 t;void main(){"
            + "vec2 s=uSrc.xy+aPos*uSrc.zw;t=(uMat*vec4(s.x,1.0-s.y,0.,1.)).xy;vec2 d=uDst.xy+aPos*uDst.zw;gl_Position=vec4(d.x*2.-1.,1.-d.y*2.,0.,1.);}");
        shader(GLES20.GL_FRAGMENT_SHADER, "#extension GL_OES_EGL_image_external:require\nprecision mediump float;varying highp vec2 t;"
            + "uniform samplerExternalOES s;void main(){gl_FragColor=vec4(texture2D(s,t).rgb,1.);}");
        GLES20.glLinkProgram(prog); GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, v, 0);
        if (v[0] == 0) throw new RuntimeException(GLES20.glGetProgramInfoLog(prog));
        uSrc = GLES20.glGetUniformLocation(prog, "uSrc"); uDst = GLES20.glGetUniformLocation(prog, "uDst");
        uMat = GLES20.glGetUniformLocation(prog, "uMat"); aPos = GLES20.glGetAttribLocation(prog, "aPos");
        FloatBuffer q = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
        q.put(new float[]{0, 0, 0, 1, 1, 0, 1, 1}).position(0);
        GLES20.glUseProgram(prog); GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, q); quad = q;
        int[] n = new int[2]; GLES20.glGenTextures(2, n, 0); tex = n[0];
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, n[1]);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, PW, ph, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        int[] f = new int[1]; GLES20.glGenFramebuffers(1, f, 0); fbo = f[0];
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo);
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, n[1], 0);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        int ext = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
        GLES20.glBindTexture(ext, tex);
        GLES20.glTexParameteri(ext, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR); GLES20.glTexParameteri(ext, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(ext, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(ext, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        st = new SurfaceTexture(tex); st.setDefaultBufferSize(gw, gh);
        st.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() {
            public void onFrameAvailable(SurfaceTexture t) { draw(true); } }, h);
        input = new Surface(st);
    }
    private FloatBuffer quad; // giu tham chieu, GL doc truc tiep bo nho nay

    private void shader(int type, String src) {
        int s = GLES20.glCreateShader(type); GLES20.glShaderSource(s, src); GLES20.glCompileShader(s);
        int[] v = new int[1]; GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, v, 0);
        if (v[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(s));
        GLES20.glAttachShader(prog, s);
    }

    /** i: 0 = man tren, 1 = man duoi. s = null khi man bi huy; ham chi tra ve khi GL da nha be mat. */
    void setWindow(final int i, final Surface s, final int w, final int ht) {
        run(new Runnable() { public void run() {
            if (dead || dpy == null) return;
            EGL14.eglMakeCurrent(dpy, pb, pb, ctx);
            if (win[i] != EGL14.EGL_NO_SURFACE) { EGL14.eglDestroySurface(dpy, win[i]); win[i] = EGL14.EGL_NO_SURFACE; }
            if (s == null || !s.isValid()) return;
            EGLSurface e = EGL14.eglCreateWindowSurface(dpy, cfg, s, new int[]{EGL14.EGL_NONE}, 0);
            if (e == null || e == EGL14.EGL_NO_SURFACE) { Log.e(TAG, "window " + i + " loi " + EGL14.eglGetError()); win[i] = EGL14.EGL_NO_SURFACE; return; }
            win[i] = e; size[i][0] = w; size[i][1] = ht;
            if (i == 1) { bw = w; bh = ht; }
            EGL14.eglMakeCurrent(dpy, e, e, ctx); EGL14.eglSwapInterval(dpy, 0);
            draw(false);
        } });
    }

    private void draw(boolean fresh) {
        if (dead) return;
        EGL14.eglMakeCurrent(dpy, pb, pb, ctx);
        if (fresh) { st.updateTexImage(); st.getTransformMatrix(mat); got = true; }
        if (win[1] != EGL14.EGL_NO_SURFACE && got && android.os.SystemClock.uptimeMillis() > quiet && (state < 0 || ++frame % 5 == 0)) classify();
        for (int i = 0; i < 2; i++) {
            if (win[i] == EGL14.EGL_NO_SURFACE) continue;
            if (!EGL14.eglMakeCurrent(dpy, win[i], win[i], ctx)) continue;
            GLES20.glViewport(0, 0, size[i][0], size[i][1]);
            GLES20.glClearColor(0, 0, 0, 1); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            view = i * (views - 1);
            if (got && android.os.SystemClock.uptimeMillis() > quiet) if (i == 0) { if (flip) quad(0, 0, 1, 1, 1, 1, -1, -1); else quad(0, 0, 1, 1, 0, 0, 1, 1); } else bottom();
            EGL14.eglSwapBuffers(dpy, win[i]);
        }
    }

    private void bottom() {
        float w = size[1][0], ht = size[1][1], k = Math.min(w / Layouts.DW, ht / Layouts.DH);
        float ox = (w - Layouts.DW * k) / 2, oy = (ht - Layouts.DH * k) / 2, g = gh / 1080f, go = gw / 2f - 960 * g;
        for (Layouts.R r : shown)
            quad((r.sx * g + go) / gw, r.sy * g / gh, r.sw * g / gw, r.sh * g / gh,
                (r.dx * k + ox) / w, (r.dy * k + oy) / ht, r.dw * k / w, r.dh * k / ht);
    }

    private void quad(float a, float b, float c, float d, float e, float f, float g, float i) {
        GLES20.glUniform4f(uSrc, a, (b + view) / views, c, d / views); GLES20.glUniform4f(uDst, e, f, g, i); GLES20.glUniformMatrix4fv(uMat, 1, false, mat, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private int view;
    private void classify() {
        view = 0;
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo); GLES20.glViewport(0, 0, PW, ph);
        quad(0, 0, 1, 1, 0, 1, 1, -1);   // lat doc de hang 0 doc ra la dinh man hinh
        pix.position(0); GLES20.glReadPixels(0, 0, PW, ph, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pix); pix.position(0); pix.get(arr);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        Layouts.Probe p = new Layouts.Probe(arr, PW, ph);
        int s = p.state(state), m = 0;
        for (Layouts.R r : Layouts.ALL[s]) if (r.probe >= 0 && p.button(r.probe)) m |= 1 << r.probe;
        // Hieu ung kin man (sao, no) che diem nhan dang: con trong tran thi giu khung tran dau.
        if (s == Layouts.FULL && state == Layouts.BATTLE && views == 2 && Duo.state() == 2 && Duo.winner() < 0) s = state;
        if (s != cand) { cand = s; hits = 0; }
        if (m != candMask) { candMask = m; maskHits = 0; }
        hits++; maskHits++;
        boolean ns = s != state && (hits >= (s != Layouts.FULL ? 2 : state == Layouts.BATTLE ? 40 : 8) || state < 0);
        if (!ns && (s != state || m == mask || maskHits < 3)) return;
        if (ns) Log.i(TAG, "state " + state + " -> " + s);
        state = s; seen = s; mask = m;
        Layouts.R[] all = Layouts.ALL[s]; int n = 0;
        for (Layouts.R r : all) if (r.probe < 0 || (m >> r.probe & 1) != 0) n++;
        Layouts.R[] out = new Layouts.R[n]; n = 0;
        for (Layouts.R r : all) if (r.probe < 0 || (m >> r.probe & 1) != 0) out[n++] = r;
        shown = out;
    }

    /** Doi diem cham o man duoi (pixel) sang toa do khung game. false = cham vao cho trong. */
    boolean map(float x, float y, float[] out) {
        float k = Math.min(bw / Layouts.DW, bh / Layouts.DH), g = gh / 1080f, go = gw / 2f - 960 * g;
        x = (x - (bw - Layouts.DW * k) / 2) / k; y = (y - (bh - Layouts.DH * k) / 2) / k;
        Layouts.R[] rs = shown;
        for (int i = rs.length - 1; i >= 0; i--) {   // vung ve sau nam tren
            Layouts.R r = rs[i];
            if (x < r.dx || y < r.dy || x >= r.dx + r.dw || y >= r.dy + r.dh) continue;
            out[0] = (r.sx + (x - r.dx) / r.dw * r.sw) * g + go; out[1] = (r.sy + (y - r.dy) / r.dh * r.sh) * g;
            return true;
        }
        return false;
    }

    /** Nguoc lai voi map: hinh chu nhat tren khung 1920x1080 cua game -> pixel man duoi. false = cho do khong hien o man duoi. */
    boolean unmap(android.graphics.RectF q) {
        float k = Math.min(bw / Layouts.DW, bh / Layouts.DH), ox = (bw - Layouts.DW * k) / 2, oy = (bh - Layouts.DH * k) / 2, x = q.centerX(), y = q.centerY();
        Layouts.R[] rs = shown;
        for (int i = rs.length - 1; i >= 0; i--) {
            Layouts.R r = rs[i];
            if (x < r.sx || y < r.sy || x > r.sx + r.sw || y > r.sy + r.sh) continue;
            float a = r.dw / r.sw * k, b = r.dh / r.sh * k, u = r.dx * k + ox - r.sx * a, v = r.dy * k + oy - r.sy * b;
            q.set(q.left * a + u, q.top * b + v, q.right * a + u, q.bottom * b + v); return true;
        }
        return false;
    }

    void release() {
        run(new Runnable() { public void run() {
            dead = true; if (dpy == null) return;
            EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            for (EGLSurface e : win) if (e != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, e);
            if (input != null) input.release();
            if (st != null) st.release();
            EGL14.eglDestroySurface(dpy, pb); EGL14.eglDestroyContext(dpy, ctx);
        } });
        thread.quitSafely();
    }
}
