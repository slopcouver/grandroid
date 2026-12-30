package ca.grandroid.lean;

import ca.grandroid.wii.Zero;

/**
 * From the hand to the kite. The way the remote is held just before the start is "level"; turning it away from there moves the kite.
 * PLACE: the hand says where the kite is, so level always brings it back to the middle. WIDE: the same with bigger, gentler movements.
 * SPEED: the hand says how fast it goes. x and y run from -1 to 1, right and up positive. Plain Java, checked on the tester's own recordings.
 */
final class Steer {
    enum How { PLACE, WIDE, SPEED }
    double x, y;                                           // where the kite should be, or how fast it should go
    double roll, pitch;                                    // degrees away from level, smoothed
    private Zero zero;
    private Steady steady = new Steady();
    private double[] hold;                                 // the raw reading that is "level"
    private double calm = 999, age, shift, still, up;

    Steer(Zero z) { zero = z; }
    boolean ready() { return hold != null; }
    void clear() { hold = null; calm = 999; age = 0; shift = still = up = roll = pitch = x = y = 0; }

    /** While waiting to start: remember the calmest moment so far, and let an old one fade so the last good hold wins. */
    void settle(int[] t, double dt) {
        steady.step(t, dt);
        zero.look(t, dt);
        double r = zero.restless();
        age += dt;
        calm += dt * 4;
        if (r < calm && (r < 8 || age > 1.5)) { calm = r; hold = zero.mean(); }
    }

    private static double clamp(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }
    private static double wrap(double d) { return d - 360 * Math.round(d / 360); }
    /** Tipped up is positive, and it goes all the way round, so any hold leaves room both ways. Real remotes read negative y when tipped up. */
    private static double tip(double[] u) { return Math.toDegrees(Math.atan2(-u[1], u[2])); }
    private static double side(double[] u) { return Math.toDegrees(Math.asin(clamp(u[0], -1, 1))); }
    /** The direction of a reading, and its length in g last. */
    private double[] real(double[] t) {
        double a = t[0] - zero.z[0], b = t[1] - zero.z[1], c = t[2] - zero.z[2], d = Math.max(1, Math.sqrt(a * a + b * b + c * c));
        return new double[] {a / d, b / d, c / d, d / zero.g};
    }

    void step(int[] t, How how, double dt) {
        zero.look(t, dt);
        if (hold == null) { settle(t, dt); return; }
        double[] u = real(steady.step(t, dt)), h = real(hold);
        double trust = clamp(1 - (Math.abs(u[3] - 1) - .25) / .6, .2, 1);       // a fast swing adds its own push, so follow it less, but never let go
        double r = side(u) - clamp(side(h), -30, 30), p = wrap(tip(u) - tip(h) - shift);
        // Rolled right onto its side, up and down can't be felt, so keep the last.
        double sure = clamp((Math.hypot(u[1], u[2]) - .25) / .3, 0, 1);
        up += wrap(p - up) * sure;
        if (Math.abs(up) > 180) up = wrap(up);
        // A small wobble is smoothed a lot and a real movement hardly at all.
        roll = follow(roll, r, trust, dt);
        pitch = follow(pitch, up, trust, dt);
        double side = how == How.PLACE ? 40 : 52, tall = how == How.PLACE ? 32 : 44;
        // Held still well past the end means the hand has settled somewhere new: bring level along slowly.
        still = zero.restless() < 5 && Math.abs(pitch) > tall * 1.3 ? still + dt : 0;
        if (still > 1.2) shift = wrap(shift + Math.signum(pitch) * 40 * dt);
        x = shape(roll, side, how);
        y = shape(pitch, tall, how);
    }
    private static double follow(double was, double now, double trust, double dt) {
        double far = now - was, slow = .13 - .11 * clamp(Math.abs(far) / 10, 0, 1);
        return was + far * (1 - Math.exp(-dt * trust / slow));
    }
    private static double shape(double d, double full, How how) {
        if (how != How.SPEED) return clamp(d / full, -1, 1);
        double a = clamp((Math.abs(d) - 5) / (full - 5), 0, 1);
        return Math.signum(d) * Math.pow(a, 1.4);
    }
}
