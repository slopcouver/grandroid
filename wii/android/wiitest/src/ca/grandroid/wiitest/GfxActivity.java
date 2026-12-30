package ca.grandroid.wiitest;

import static android.opengl.GLES30.*;

import android.app.Activity;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.util.Log;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Locale;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * How much 3D can this projector draw? Runs by itself in about 45 seconds, then shows the answer.
 * Two sizes (1280x720, and 854x480 stretched by the display hardware), full-screen effect off and on, five amounts of triangles.
 * Each step: 0.3 s to settle, 1.2 s free running (what a game would get), 0.5 s where every frame is waited for (how hard it worked).
 * Log: logcat tag GfxTest, and files/gfx.txt in the app's own external folder.
 */
public class GfxActivity extends Activity implements GLSurfaceView.Renderer {
    static final int[] OBJECTS = {10, 30, 75, 150, 300};
    static final int[][] SIZES = {{1280, 720}, {854, 480}};
    private static final double SETTLE = .3, FREE = 1.2, WAITED = .5;

    private GLSurfaceView view;
    private TextView text;
    private final StringBuilder all = new StringBuilder(), table = new StringBuilder();
    private int object, full, points, corners, ground, tex, frame, frameTex, frameDepth;
    private int uView, uModel, uEye, uColour, uPx;
    private int w, h, size, step = -1;               // step counts within a size: effect * 5 + amount
    private long began, asked, last, started;
    private float period = 16.67f;
    private final float[] gaps = new float[4000], cpu = new float[4000], waited = new float[4000], m = new float[16], colour = new float[3];
    private int free, busy;
    private final int[] best = new int[4];
    private final ByteBuffer pixel = ByteBuffer.allocateDirect(4);
    private boolean done;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        period = 1000f / getWindowManager().getDefaultDisplay().getRefreshRate();
        view = new GLSurfaceView(this);
        view.setEGLContextClientVersion(3);
        view.setEGLConfigChooser(8, 8, 8, 0, 16, 0);
        view.getHolder().setFixedSize(SIZES[0][0], SIZES[0][1]);
        view.setRenderer(this);
        text = new TextView(this);
        text.setTextSize(15);
        text.setTextColor(0xffffffff);
        text.setBackgroundColor(0xcc1b2a38);
        text.setPadding(20, 12, 20, 12);
        text.setText("Graphics test");
        text.setTypeface(android.graphics.Typeface.MONOSPACE);
        FrameLayout f = new FrameLayout(this);
        f.addView(view);
        f.addView(text, new FrameLayout.LayoutParams(-2, -2));
        setContentView(f);
    }
    @Override protected void onResume() { super.onResume(); view.onResume(); }
    @Override protected void onPause() { super.onPause(); view.onPause(); if (!done) { say("STOPPED EARLY: something covered the test"); done = true; save(); } finish(); }

    private void say(String s) { Log.i("GfxTest", s); all.append(s).append('\n'); }
    private void show(String s) { runOnUiThread(() -> text.setText(s)); }

    private static int program(String v, String f) {
        int p = glCreateProgram();
        for (int i = 0; i < 2; i++) {
            int s = glCreateShader(i == 0 ? GL_VERTEX_SHADER : GL_FRAGMENT_SHADER);
            glShaderSource(s, i == 0 ? v : f);
            glCompileShader(s);
            int[] ok = new int[1];
            glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) throw new RuntimeException("shader: " + glGetShaderInfoLog(s));
            glAttachShader(p, s);
        }
        glLinkProgram(p);
        int[] ok = new int[1];
        glGetProgramiv(p, GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("link: " + glGetProgramInfoLog(p));
        return p;
    }
    private static ByteBuffer direct(int bytes) { return ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()); }
    private static int floats(float[] f) {
        int[] b = new int[1];
        ByteBuffer d = direct(f.length * 4);
        d.asFloatBuffer().put(f);
        glGenBuffers(1, b, 0);
        glBindBuffer(GL_ARRAY_BUFFER, b[0]);
        glBufferData(GL_ARRAY_BUFFER, f.length * 4, d, GL_STATIC_DRAW);
        return b[0];
    }
    private static void shape(int buffer) {
        glBindBuffer(GL_ARRAY_BUFFER, buffer);
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 32, 0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 32, 12);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 32, 24);
    }

    @Override public void onSurfaceCreated(GL10 x, EGLConfig c) {
        started = System.nanoTime();
        say("GPU " + glGetString(GL_RENDERER) + ", " + glGetString(GL_VERSION) + String.format(Locale.ROOT, ", display %.1f a second", 1000 / period));
        try {
            object = program(Scene.OBJECT_V, Scene.OBJECT_F);
            full = program(Scene.FULL_V, Scene.FULL_F);
        } catch (RuntimeException e) { say("FAILED " + e.getMessage()); show("Failed: " + e.getMessage()); done = true; save(); return; }
        uView = glGetUniformLocation(object, "view"); uModel = glGetUniformLocation(object, "model");
        uEye = glGetUniformLocation(object, "eye"); uColour = glGetUniformLocation(object, "colour"); uPx = glGetUniformLocation(full, "px");
        points = floats(Scene.points());
        ground = floats(Scene.GROUND);
        short[] s = Scene.corners();
        ByteBuffer d = direct(s.length * 2);
        d.asShortBuffer().put(s);
        int[] b = new int[2];
        glGenBuffers(1, b, 0);
        corners = b[0];
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, corners);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, s.length * 2, d, GL_STATIC_DRAW);
        for (int i = 0; i < 3; i++) glEnableVertexAttribArray(i);
        glGenTextures(1, b, 0);
        tex = b[0];
        glBindTexture(GL_TEXTURE_2D, tex);
        byte[] t = Scene.texture();
        ByteBuffer td = direct(t.length);
        td.put(t).position(0);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGB8, 128, 128, 0, GL_RGB, GL_UNSIGNED_BYTE, td);
        glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glEnable(GL_CULL_FACE);
    }

    @Override public void onSurfaceChanged(GL10 x, int nw, int nh) {
        w = nw; h = nh;
        int[] b = new int[1];
        if (frame == 0) {
            glGenFramebuffers(1, b, 0); frame = b[0];
            glGenTextures(1, b, 0); frameTex = b[0];
            glGenRenderbuffers(1, b, 0); frameDepth = b[0];
        }
        glBindTexture(GL_TEXTURE_2D, frameTex);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
        for (int p : new int[] {GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER}) glTexParameteri(GL_TEXTURE_2D, p, GL_LINEAR);
        for (int p : new int[] {GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T}) glTexParameteri(GL_TEXTURE_2D, p, GL_CLAMP_TO_EDGE);
        glBindRenderbuffer(GL_RENDERBUFFER, frameDepth);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT16, w, h);
        glBindFramebuffer(GL_FRAMEBUFFER, frame);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, frameTex, 0);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, frameDepth);
        if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) say("WARNING: effect picture not complete at " + w + "x" + h);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
    }

    private static final int[] DEPTH = {GL_DEPTH_ATTACHMENT}, WINDOW_DEPTH = {GL_DEPTH};

    private void draw(int objects, boolean effect, double time) {
        glBindFramebuffer(GL_FRAMEBUFFER, effect ? frame : 0);
        glViewport(0, 0, w, h);
        glEnable(GL_DEPTH_TEST);
        glClearColor(.75f, .8f, .84f, 1);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glUseProgram(object);
        glBindTexture(GL_TEXTURE_2D, tex);
        glUniformMatrix4fv(uView, 1, false, Scene.camera(w / (float) h), 0);
        glUniform3fv(uEye, 1, Scene.EYE, 0);
        shape(points);
        for (int i = 0; i < objects; i++) {                      // one call per object, as a real game would
            Scene.place(i, objects, time, m, colour);
            glUniformMatrix4fv(uModel, 1, false, m, 0);
            glUniform3fv(uColour, 1, colour, 0);
            glDrawElements(GL_TRIANGLES, Scene.PER_OBJECT * 3, GL_UNSIGNED_SHORT, 0);
        }
        shape(ground);
        Arrays.fill(m, 0);
        m[0] = m[5] = m[10] = m[15] = 1;
        glUniformMatrix4fv(uModel, 1, false, m, 0);
        glUniform3f(uColour, .45f, .62f, .42f);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        glInvalidateFramebuffer(GL_FRAMEBUFFER, 1, effect ? DEPTH : WINDOW_DEPTH, 0);      // the depth is not needed again
        if (!effect) return;
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDisable(GL_DEPTH_TEST);
        glUseProgram(full);
        glBindTexture(GL_TEXTURE_2D, frameTex);
        glUniform2f(uPx, 1f / w, 1f / h);
        glDrawArrays(GL_TRIANGLES, 0, 3);
    }

    @Override public void onDrawFrame(GL10 x) {
        long now = System.nanoTime();
        if (done) { if (object != 0 && full != 0) draw(OBJECTS[0], true, now / 1e9); return; }
        if (h != SIZES[size][1]) {                               // waiting for the display to change size
            if (asked == 0) asked = now;
            if (now - asked > 4000000000L) { say("The display would not change to " + SIZES[size][0] + "x" + SIZES[size][1] + ", got " + w + "x" + h); end(); return; }
            draw(OBJECTS[0], false, now / 1e9);
            return;
        }
        if (step < 0) next(now);
        double t = (now - began) / 1e9;
        if (t > SETTLE && t < SETTLE + FREE && last != 0 && free < gaps.length) gaps[free] = (now - last) / 1e6f;
        draw(OBJECTS[step % 5], step >= 5, now / 1e9);
        if (t > SETTLE && t < SETTLE + FREE && last != 0 && free < gaps.length) cpu[free++] = (System.nanoTime() - now) / 1e6f;
        else if (t >= SETTLE + FREE) {
            pixel.position(0);
            glReadPixels(0, 0, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, pixel);       // forces the GPU to finish
            if (t >= SETTLE + FREE + .1 && busy < waited.length) waited[busy++] = (System.nanoTime() - now) / 1e6f;   // the first few still include older frames
        }
        last = now;
        if (t > SETTLE + FREE + WAITED && busy > 0 && free > 0) { report(); next(System.nanoTime()); }
    }

    private void next(long now) {
        step++;
        free = busy = 0;
        last = 0;
        began = now;
        if (step < 10) return;
        step = -1;
        if (++size == SIZES.length) { end(); return; }
        asked = 0;
        runOnUiThread(() -> view.getHolder().setFixedSize(SIZES[1][0], SIZES[1][1]));
    }

    private static float at(float[] a, int n, double share) { float[] s = Arrays.copyOf(a, n); Arrays.sort(s); return s[Math.min(n - 1, (int) (n * share))]; }

    private void report() {
        int late = 0, tris = OBJECTS[step % 5] * Scene.PER_OBJECT;
        float sum = 0;
        for (int i = 0; i < free; i++) { sum += gaps[i]; if (gaps[i] > period * 1.5f) late++; }
        float share = 100f * late / free;
        String s = String.format(Locale.ROOT, "%dx%d effect=%s triangles=%d fps=%.1f gap50=%.1f gap95=%.1f late=%.0f%% cpu50=%.1f waited50=%.1f waited95=%.1f gl=%d", w, h, step >= 5 ? "on" : "off", tris,
            1000 * free / sum, at(gaps, free, .5), at(gaps, free, .95), share, at(cpu, free, .5), at(waited, busy, .5), at(waited, busy, .95), glGetError());
        say(s);
        // The average decides. Frames that start evenly but slowly are never 'late', yet the picture still stutters.
        if (share <= 5 && 1000 * free / sum >= .96f * 1000 / period) best[size * 2 + step / 5] = Math.max(best[size * 2 + step / 5], tris);
        table.append(String.format(Locale.ROOT, "%-4d %-3s %7d %6.1f fps %6.1f ms\n", h, step >= 5 ? "fx" : "", tris, 1000 * free / sum, at(waited, busy, .5)));
        show(table.toString());
    }

    private void end() {
        if (done) return;
        done = true;
        String s = "";
        for (int i = 0; i < 4; i++) s += SIZES[i / 2][1] + (i % 2 == 1 ? " with effect: " : ": ") + (best[i] == 0 ? "never smooth" : best[i] + " triangles") + "\n";
        say("SMOOTH UP TO (average within 4% of the display's rate, 5% or fewer late)\n" + s.trim());
        say(String.format(Locale.ROOT, "DONE in %.0f s", (System.nanoTime() - started) / 1e9));
        save();
        show("Smooth up to\n" + s + "\n" + table);
    }

    private void save() { try (FileWriter f = new FileWriter(new File(getExternalFilesDir(null), "gfx.txt"))) { f.write(all.toString()); } catch (Exception e) { Log.w("GfxTest", "could not save: " + e); } }
}
