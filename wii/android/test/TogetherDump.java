package ca.grandroid.lean;
import java.util.*;
/** The same moment on both projectors of a game between two homes, for kites-check.cjs and FrontTest to draw. */
public class TogetherDump {
    interface See { void at(int moment, int side, Together t); }
    static final int MOMENTS = 7;
    static void play(See see) {
        double[] now = {0}; List<List<Object[]>> to = List.of(new ArrayList<>(), new ArrayList<>()); byte[][] from = {{100, 64, 0, 1}, {100, 64, 0, 2}}; javax.crypto.Mac m = Wire.mac(new byte[32]); boolean[] cut = new boolean[1];
        Together[] t = new Together[2];
        for (int i = 0; i < 2; i++) { int k = i; t[i] = new Together(new Owls(7 + i), new Together.Post() {
            public void send(Wire w) { if (!cut[0]) to.get(1 - k).add(new Object[] {now[0] + .06, w.pack(m, from[k])}); }
            public Wire next() { return to.get(k).isEmpty() || (double) to.get(k).get(0)[0] > now[0] ? null : Wire.read((byte[]) to.get(k).remove(0)[1], Wire.SIZE, m, from[1 - k]); }
            public void close() { } }, i == 0 ? "Projector Birch" : "Projector Maple", s -> { }); t[i].g.people = 2 - i; }
        t[0].seed = 77;                                    // the same game every time, so the pictures and the words match
        for (int w = 0; w < MOMENTS; now[0] += 1 / 60.0) {
            for (int i = 0; i < 2; i++) t[i].step(1 / 60f, t[i].pretend(i + 1));
            Owls a = t[0].g, b = t[1].g;
            boolean it = w == 0 ? t[0].choice() && a.since > 1.5 : w == 1 ? t[1].state == Together.State.ASKED && t[1].g.since > 1 : w == 2 ? a.phase == Owls.Phase.AIM && a.since > 1 && b.phase == Owls.Phase.AIM && !a.theirs() : w == 3 ? a.theirs() && a.phase == Owls.Phase.ROLL && a.last > 2 && b.last > 2
                : w == 4 ? a.at > 9 && b.phase == Owls.Phase.PASS && b.since > 1 : w == 5 ? t[0].waiting() : a.phase == Owls.Phase.END && a.since > 4;
            if (w == 4 && it) cut[0] = false;
            if (!it) continue;
            for (int i = 0; i < 2; i++) see.at(w, i, t[i]);
            w++;
            if (w == 5) cut[0] = true;
            if (w == 6) cut[0] = false;
        }
    }
    public static void main(String[] x) {
        OwlArt[] art = {new OwlArt(), new OwlArt()}; StringBuilder s = new StringBuilder(OwlsDump.start(art[0])); boolean[] first = {true};
        play((w, i, t) -> { for (int k = 0; k < 200; k++) art[i].picture(t.g, 1 / 60f); OwlsDump.frame(s, first[0], t.g, art[i]); first[0] = false; });
        System.out.println(s.append("]}"));
    }
}
