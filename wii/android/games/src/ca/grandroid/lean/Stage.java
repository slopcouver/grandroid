package ca.grandroid.lean;

import static android.opengl.GLES30.*;

import android.graphics.Typeface;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.PowerManager;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.Locale;
import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.opengles.GL10;

/**
 * The screen of a 3D game: drawn at 854x480 and stretched by the display, with words on top at the screen's own size.
 * Test run by itself:  --ei pretend 4 --ei minutes 10   (logcat tag Games, and files/<name>.txt)
 * Look:                --es look crisp   smooths every edge (4 samples) and leaves out the full-screen glow and the colour curve. Default is the glow.
 */
abstract class Stage extends Screen implements GLSurfaceView.Renderer {
    private GLSurfaceView view;
    protected Shapes art;
    private boolean crisp;
    protected int pretend;
    private int w = Shapes.W, h = Shapes.H, samples;
    private long last;
    protected float time;                                  // for swaying and ripples

    /** A short name for the test's file. */
    protected abstract String name();
    protected abstract Shapes shapes();
    /** Move the game on and fill art. Called from the drawing thread, as are shapes() and words. */
    protected abstract void frame(float dt);
    /** Put words and pictures over the scene. */
    protected abstract void over(FrameLayout f, int sw, int sh);
    /** Say something plainly, instead of the game's own words. */
    protected abstract void tell(String big, String small);

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pretend = Math.max(0, Math.min(6, getIntent().getIntExtra("pretend", 0)));
        crisp = "crisp".equals(getIntent().getStringExtra("look"));
        minutes = Math.max(0, Math.min(60, getIntent().getIntExtra("minutes", 0)));
        period = 1000f / getWindowManager().getDefaultDisplay().getRefreshRate();
        view = new GLSurfaceView(this);
        view.setEGLContextClientVersion(3);
        if (crisp) view.setEGLConfigChooser(this::smoothEdges); else view.setEGLConfigChooser(8, 8, 8, 0, 16, 0);
        view.getHolder().setFixedSize(Shapes.W, Shapes.H);
        FrameLayout f = new FrameLayout(this);
        f.addView(view);
        over(f, getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
        view.setRenderer(this);
        setContentView(f);
    }
    @Override protected void onResume() { super.onResume(); last = 0; view.onResume(); }
    @Override protected void onPause() {
        super.onPause();
        view.onPause();                                    // the drawing thread has stopped after this
        if (minutes > 0 && !tested) { say("STOPPED EARLY: something covered the game"); finishTest(); }
    }
    @Override protected boolean testing() { return pretend > 0 || minutes > 0; }

    protected TextView words(FrameLayout f, float size, int colour, int x, int y, int width) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(colour);
        t.setShadowLayer(size * .16f, 0, 0, 0xff0a1826);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setIncludeFontPadding(false);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(width, -2);
        p.leftMargin = x; p.topMargin = y;
        f.addView(t, p);
        return t;
    }
    /** Four samples for each dot if the display offers it, otherwise the ordinary kind. */
    private EGLConfig smoothEdges(EGL10 e, EGLDisplay d) {
        EGLConfig[] c = new EGLConfig[1];
        int[] n = new int[1];
        for (int s : new int[] {4, 0}) {
            int[] want = {EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 0x40, EGL10.EGL_SAMPLE_BUFFERS, s > 0 ? 1 : 0, EGL10.EGL_SAMPLES, s, EGL10.EGL_NONE};
            if (e.eglChooseConfig(d, want, c, 1, n) && n[0] > 0) return c[0];
        }
        throw new RuntimeException("no display configuration");
    }

    // ---- drawing ----
    private static final class Program {
        final int id; final int[] at = new int[Shapes.LIGHT.length]; final int view, model, tint, time;
        Program(String v, String f) {
            id = glCreateProgram();
            for (int i = 0; i < 2; i++) {
                int s = glCreateShader(i == 0 ? GL_VERTEX_SHADER : GL_FRAGMENT_SHADER);
                glShaderSource(s, i == 0 ? v : f);
                glCompileShader(s);
                int[] ok = new int[1];
                glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0);
                if (ok[0] == 0) throw new RuntimeException("shader: " + glGetShaderInfoLog(s));
                glAttachShader(id, s);
            }
            glLinkProgram(id);
            int[] ok = new int[1];
            glGetProgramiv(id, GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) throw new RuntimeException("link: " + glGetProgramInfoLog(id));
            for (int i = 0; i < at.length; i++) at[i] = glGetUniformLocation(id, Shapes.LIGHT[i]);
            view = glGetUniformLocation(id, "view"); model = glGetUniformLocation(id, "model"); tint = glGetUniformLocation(id, "tint"); time = glGetUniformLocation(id, "time");
        }
    }
    private static final float[] SAME = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1}, WHITE = {1, 1, 1};
    private static final int[] NO_DEPTH = {GL_DEPTH_ATTACHMENT}, NO_WINDOW_DEPTH = {GL_DEPTH};
    private float[] camera;
    private Program object, water, sky, glow, effect;
    private int points, moving, frame, picture, depth, px, grade;
    private FloatBuffer move;
    private volatile String broken;

    private static ByteBuffer direct(int bytes) { return ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()); }

    @Override public void onSurfaceCreated(GL10 x, EGLConfig c) {
        int[] b = new int[3];
        if (art == null) art = shapes();
        camera = art.view();
        String[] s = art.shaders();
        broken = null;
        try {
            object = new Program(s[0], s[1]); water = art.water < 0 ? null : new Program(s[0], s[2]); sky = new Program(s[3], s[4]);
            glow = new Program(s[0], s[5]); effect = new Program(s[3], s[6]);
        } catch (RuntimeException e) { broken = e.getMessage(); say("FAILED " + broken); runOnUiThread(() -> tell("Could not start", broken)); return; }
        px = glGetUniformLocation(effect.id, "px");
        grade = glGetUniformLocation(effect.id, "grade");
        glGetIntegerv(GL_SAMPLES, b, 0);
        samples = b[0];
        glGenBuffers(3, b, 0);
        points = b[0]; moving = b[2];
        float[] p = art.points();
        ByteBuffer d = direct(p.length * 4);
        d.asFloatBuffer().put(p);
        glBindBuffer(GL_ARRAY_BUFFER, points);
        glBufferData(GL_ARRAY_BUFFER, p.length * 4, d, GL_STATIC_DRAW);
        int[] q = art.corners();
        d = direct(q.length * 4);
        d.asIntBuffer().put(q);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, b[1]);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, q.length * 4, d, GL_STATIC_DRAW);
        move = direct(art.moving.length * 4).asFloatBuffer();
        for (int i = 0; i < 3; i++) glEnableVertexAttribArray(i);
        glDepthFunc(GL_LEQUAL);
        glBlendFunc(GL_ONE, GL_ONE);
        frame = 0;
    }

    @Override public void onSurfaceChanged(GL10 x, int nw, int nh) {
        w = nw; h = nh;
        if (minutes > 0 && tested0 == 0) say(name() + " " + w + "x" + h + ", look " + (crisp ? "crisp, " + samples + " samples" : "glow") + ", " + pretend + " pretend players, " + minutes + " minutes, " + glGetString(GL_RENDERER));
        if (crisp) return;
        int[] b = new int[1];
        if (frame == 0) { glGenFramebuffers(1, b, 0); frame = b[0]; glGenTextures(1, b, 0); picture = b[0]; glGenRenderbuffers(1, b, 0); depth = b[0]; }
        glBindTexture(GL_TEXTURE_2D, picture);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
        for (int p : new int[] {GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER}) glTexParameteri(GL_TEXTURE_2D, p, GL_LINEAR);
        for (int p : new int[] {GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T}) glTexParameteri(GL_TEXTURE_2D, p, GL_CLAMP_TO_EDGE);
        glBindRenderbuffer(GL_RENDERBUFFER, depth);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT16, w, h);
        glBindFramebuffer(GL_FRAMEBUFFER, frame);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, picture, 0);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depth);
        if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) say("WARNING: the glow's picture is not complete");
    }

    private static void shape(int buffer) {
        glBindBuffer(GL_ARRAY_BUFFER, buffer);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 40, 0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 40, 12);
        glVertexAttribPointer(2, 4, GL_FLOAT, false, 40, 24);
    }
    private void use(Program p) {
        glUseProgram(p.id);
        if (p.view >= 0) glUniformMatrix4fv(p.view, 1, false, camera, 0);
        if (p.time >= 0) glUniform1f(p.time, time % 1000);
        for (int i = 0; i < p.at.length; i++) if (p.at[i] >= 0) glUniform3fv(p.at[i], 1, art.light[i], 0);
        place(p, SAME, WHITE);
    }
    private static void place(Program p, float[] model, float[] tint) {
        if (p.model >= 0) glUniformMatrix4fv(p.model, 1, false, model, 0);
        if (p.tint >= 0) glUniform3fv(p.tint, 1, tint, 0);
    }
    private void mesh(int m) { glDrawElements(GL_TRIANGLES, art.count[m], GL_UNSIGNED_INT, art.first[m] * 4); triangles += art.count[m] / 3; }

    @Override public void onDrawFrame(GL10 x) {
        long now = System.nanoTime();
        if (broken != null) return;
        float dt = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        frame(dt);
        camera = art.view();                               // it may have moved
        triangles = art.movingPoints / 3;
        glBindFramebuffer(GL_FRAMEBUFFER, crisp ? 0 : frame);
        glViewport(0, 0, w, h);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        // Nearest things first and the sky last, so hidden dots are not worked out twice.
        shape(points);
        use(object);
        for (int i = 0; i < art.solid; i++) { place(object, art.model[i], art.tint[i]); mesh(art.mesh[i]); }
        place(object, SAME, WHITE);
        mesh(0);
        move.clear();
        move.put(art.moving, 0, art.movingPoints * Shapes.SIZE).flip();
        glBindBuffer(GL_ARRAY_BUFFER, moving);
        glBufferData(GL_ARRAY_BUFFER, art.movingPoints * Shapes.SIZE * 4, move, GL_STREAM_DRAW);
        shape(moving);
        glDrawArrays(GL_TRIANGLES, 0, art.movingPoints);
        shape(points);
        if (water != null) { use(water); mesh(art.water); }
        use(sky);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glEnable(GL_BLEND);
        glDepthMask(false);
        use(glow);
        for (int i = art.solid; i < art.all; i++) { place(glow, art.model[i], art.tint[i]); mesh(art.mesh[i]); }
        glDisable(GL_BLEND);
        glInvalidateFramebuffer(GL_FRAMEBUFFER, 1, crisp ? NO_WINDOW_DEPTH : NO_DEPTH, 0);
        if (!crisp) {
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
            glDisable(GL_DEPTH_TEST);
            glUseProgram(effect.id);
            glBindTexture(GL_TEXTURE_2D, picture);
            glUniform2f(px, 1f / w, 1f / h);
            glUniform3fv(grade, 1, Grade.of(Grade.number), 0);
            glDrawArrays(GL_TRIANGLES, 0, 3);
        }
        if (minutes > 0 && !tested) measure(now, dt);
    }

    // ---- the long test ----
    protected int minutes;
    private int triangles, frames, late, windows, slow;
    private float period = 16.67f, worst = 1e9f, first;
    private long tested0, window;
    protected volatile boolean tested;
    private final float[] gaps = new float[6000], work = new float[6000];
    private final StringBuilder log = new StringBuilder();

    protected synchronized void say(String s) { Log.i("Games", s); log.append(s).append('\n'); }
    private static float at(float[] a, int n, float share) { float[] s = Arrays.copyOf(a, n); Arrays.sort(s); return s[Math.min(n - 1, (int) (n * share))]; }

    /** Writes a line every 30 seconds. The average is what counts; "work" is this thread's time for one picture. */
    private void measure(long now, float dt) {
        if (tested0 == 0) tested0 = now;
        if (now - tested0 < 3000000000L) return;           // the first seconds are loading
        if (window == 0) { window = now; return; }
        if (frames < gaps.length) { gaps[frames] = dt * 1000; work[frames++] = (System.nanoTime() - now) / 1e6f; if (dt * 1000 > period * 1.5f) late++; }
        if (now - window < 30000000000L || frames == 0) return;
        float rate = frames / ((now - window) / 1e9f);
        int warm = ((PowerManager) getSystemService(POWER_SERVICE)).getCurrentThermalStatus();
        Runtime r = Runtime.getRuntime();
        say(String.format(Locale.ROOT, "minute=%.1f fps=%.1f gap50=%.1f gap95=%.1f gap99=%.1f late=%.1f%% work50=%.1f work95=%.1f triangles=%d heat=%d memory=%dMB gl=%d", (now - tested0) / 6e10, rate, at(gaps, frames, .5f), at(gaps, frames, .95f), at(gaps, frames, .99f),
            100f * late / frames, at(work, frames, .5f), at(work, frames, .95f), triangles, warm, (r.totalMemory() - r.freeMemory()) >> 20, glGetError()));
        if (windows++ == 0) first = rate;
        worst = Math.min(worst, rate);
        if (rate < .96f * 1000 / period) slow++;
        lastRate = rate;
        window = now;
        frames = late = 0;
        if (now - tested0 >= minutes * 60000000000L) finishTest();
    }
    private float lastRate;
    private void finishTest() {
        if (tested) return;
        tested = true;
        String s = windows == 0 ? "No full half-minute was measured" : String.format(Locale.ROOT, "First %.1f, last %.1f, worst %.1f pictures a second\n%d of %d half-minutes below full speed", first, lastRate, worst, slow, windows);
        say("DONE " + s.replace('\n', ' '));
        try (FileWriter f = new FileWriter(new File(getExternalFilesDir(null), name() + (crisp ? "-crisp.txt" : ".txt")))) { f.write(log.toString()); } catch (Exception e) { Log.w("Games", "could not save: " + e); }
        runOnUiThread(() -> { tell("Test finished", s); });
    }
}
