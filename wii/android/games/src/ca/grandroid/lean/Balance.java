package ca.grandroid.lean;

import java.util.Locale;

/**
 * Which way someone on the Balance Board leans, measured against their own easy leans. Only left and right count.
 * Weight is only used to tell whether somebody is there. It is never shown, saved, sent or logged, and is forgotten when they step off.
 * What is kept is what the empty board reads. Plain Java, checked in test/RideTest.java.
 */
final class Balance {
    private static final double STAND = 8, SIT = 3;        // kg that count as somebody: standing, or only the feet
    private static final double LEAST = .035, MOST = .40;  // the smallest lean that counts as one, and the largest we ever go by. 1 is all the weight on one side
    private static final double REST = .15, SHAKY = .20;   // the part in the middle that does nothing; the most smoothing there is, for someone who shakes
    Feel feel = Feel.ALL[Feel.USUAL];
    boolean sit, on;                                       // on: somebody is there
    private final double[] zero = new double[4];
    private boolean known;
    private double total, usual, here, away, raw, half, x, slow, shake, front, seen1, seen, ahead1, ahead;
    private double mid, start, left = LEAST * 2, right = LEAST * 2;

    Balance(String saved) {
        try { String[] w = saved.split(" "); double[] a = new double[4]; for (int i = 0; i < 4; i++) { a[i] = Double.parseDouble(w[i]); if (!(Math.abs(a[i]) < 12)) return; } System.arraycopy(a, 0, zero, 0, 4); known = true; } catch (RuntimeException e) { /* not learned yet */ }
    }
    /** What the empty board reads, or null. */
    String save() { return known ? String.format(Locale.ROOT, "%.2f %.2f %.2f %.2f", zero[0], zero[1], zero[2], zero[3]) : null; }

    /** One reading: top right, bottom right, top left, bottom left. null: no board. */
    void read(double[] kg, double dt) {
        if (kg == null) { gone(); span = 0; return; }
        if (!on) empty(kg, dt);
        double[] w = new double[4];
        total = 0;
        for (int i = 0; i < 4; i++) total += w[i] = Math.max(0, kg[i] - zero[i]);
        boolean there = total >= Math.max(sit ? SIT : STAND, usual * (sit ? .25 : .4));
        if (!there) { here = 0; away += dt; if (away > .1) gone(); return; }      // one odd reading is not stepping off
        away = 0;
        here += dt;
        if (total > usual * .6) { raw = (w[0] + w[1] - w[2] - w[3]) / total; front = (w[0] + w[2] - w[1] - w[3]) / total; }       // while someone steps off, the last of their weight says nothing
        if (!on) { if (here < .5) return; on = true; usual = total; half = x = slow = seen1 = seen = raw; ahead1 = ahead = front; }
        usual += (total - usual) * Math.min(1, dt / 3);
        double k = 1 - Math.exp(-dt / smooth());
        half += (raw - half) * k; x += (half - x) * k;
        k = 1 - Math.exp(-dt / .25);                       // for the picture: calm, and the same in every feel
        seen1 += (raw - seen1) * k; seen += (seen1 - seen) * k; ahead1 += (front - ahead1) * k; ahead += (ahead1 - ahead) * k;
        slow += (raw - slow) * (1 - Math.exp(-dt / .2));
    }
    /** As little as the feel asks for, and more for someone whose shaking is large next to their own lean. */
    private double smooth() { return measuring ? SHAKY : Math.max(feel.smooth, Math.min(SHAKY, feel.smooth * (1 + 7 * Math.max(0, shake / Math.min(left, right) - .12)))); }
    private void gone() { on = false; here = total = usual = 0; }

    // ---- the empty board ----
    private final double[] lo = new double[4], hi = new double[4], sum = new double[4];
    private double span;
    private int n;
    /** One steady second with nobody on it. It settles a few kg differently after people have been on it, so this goes on for as long as it is empty. */
    private void empty(double[] kg, double dt) {
        for (int i = 0; i < 4; i++) {
            if (span == 0) { lo[i] = hi[i] = kg[i]; sum[i] = 0; }
            lo[i] = Math.min(lo[i], kg[i]); hi[i] = Math.max(hi[i], kg[i]); sum[i] += kg[i];
        }
        if (span == 0) n = 0;
        n++; span += dt;
        for (int i = 0; i < 4; i++) if (hi[i] - lo[i] > .4) { span = 0; return; }
        if (span < 1) return;
        span = 0;
        double more = 0;
        for (int i = 0; i < 4; i++) { double m = sum[i] / n; if (known ? Math.abs(m - zero[i]) > 10 : m < -8 || m > 2) return; more += Math.max(0, m - zero[i]); }
        if (known && more > (sit ? SIT / 2 : STAND)) return;                    // that may be somebody's feet
        for (int i = 0; i < 4; i++) zero[i] = sum[i] / n;
        known = true;
    }

    // ---- measuring one person: the middle, then one easy lean each way ----
    private double t, mean, square, quick, best, calm;
    private boolean measuring;                             // always smoothed the same, whatever the feel
    void begin() { measuring = true; t = mean = square = quick = best = calm = 0; }
    /** Three seconds of just being there. Swaying is fine: it is averaged. Gives how far along it is, 0 to 1. */
    double middle(double dt, double seconds) {
        t += dt; mean += x * dt; square += x * x * dt; quick += (raw - slow) * (raw - slow) * dt;
        mid = start = mean / t;
        return Math.min(1, t / seconds);
    }
    /** Ready for the next lean(). */
    void again() { measuring = true; t = best = calm = 0; }
    /** After middle(): how much this person moves about while standing still. */
    private double sway;
    void middled() { sway = Math.sqrt(Math.max(0, square / t - mid * mid)); shake = Math.sqrt(quick / t); }
    /** Waits for one easy lean, side -1 or 1. True when it has stopped growing. The first real one is enough; after 20 seconds it goes on with a small usual one. */
    boolean lean(int side, double dt) {
        double d = side * (x - mid), least = Math.max(LEAST, 3 * sway);
        t += dt;
        if (d > best * 1.05 + .001) { best = d; calm = 0; } else calm += dt;
        if (!(best >= least && calm > .5) && t < 20) return false;
        double reach = Math.min(MOST, Math.max(best, least));
        if (side < 0) left = reach; else right = reach;
        return true;
    }
    /** How far along the lean being measured is, for the picture: -1 to 1. */
    double now() { return Math.max(-1, Math.min(1, (x - mid) / Math.max(LEAST * 2, 3 * sway))); }
    void usual(int side) { if (side < 0) left = LEAST * 2; else right = LEAST * 2; }

    // The balance picture, -1 to 1 across the board. It is drawn larger than life, by one amount for the whole ride, so the smallest lean can be seen and nobody's goes off the edge.
    private double larger() { return .85 / Math.max(.05, Math.abs(start) + Math.max(left, right)); }
    double dot() { return seen * larger(); }
    double line() { return mid * larger(); }
    double front() { return ahead * 2; }

    // For the picture and the ride's record: shares of the whole, never weight.
    double share() { return raw; }
    double middle() { return mid; }
    double reach(int side) { return side < 0 ? left : right; }
    double smoothing() { return smooth(); }

    /** Steering, -1 to 1, by their own easy leans. The middle follows them slowly, because nobody stands the same way for two minutes. */
    double steer(double dt) {
        measuring = false;
        double d = x - mid, s = d / (feel.full * (d < 0 ? left : right)), a = Math.abs(s);
        if (a < feel.near) { double far = .4 * Math.min(left, right); mid = Math.max(start - far, Math.min(start + far, mid + d * dt / feel.follow)); }
        return a < REST ? 0 : Math.signum(s) * Math.min(1, (a - REST) / (1 - REST));
    }
}
