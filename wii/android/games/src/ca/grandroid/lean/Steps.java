package ca.grandroid.lean;

/**
 * THE DANCE, in one place. To correct a step, change its line: the owls, the words and the claps all follow. test/DanceTest.java says if it can't be danced.
 *   say    the word on the screen; - for none
 *   foot   which foot moves (or takes the weight)
 *   goes   right, left, forward, back: one small step that way. in: beside the other foot. heel: tapped in front. toe: tapped out to the side. stay: where it is
 *   weight on: step on it. off: only touch
 *   hands  clap, or - (sitting down it is a pat on the knees)
 */
final class Steps {
    private static final String[] DANCE = {
        // count say      foot  goes    weight hands
        " 1 side     right right   on  -",
        " 2 together left  in      on  -",
        " 3 side     right right   on  -",
        " 4 touch    left  in      off -",

        " 5 side     left  left    on  -",
        " 6 together right in      on  -",
        " 7 side     left  left    on  -",
        " 8 touch    right in      off -",

        " 9 heel     right heel    off -",
        "10 together right in      on  -",
        "11 heel     left  heel    off -",
        "12 together left  in      on  -",

        "13 toe      right toe     off -",
        "14 together right in      on  -",
        "15 toe      left  toe     off -",
        "16 together left  in      on  -",

        "17 forward  right forward on  -",
        "18 touch    left  in      off clap",
        "19 back     left  back    on  -",
        "20 touch    right in      off clap",

        "21 forward  right forward on  -",
        "22 touch    left  in      off clap",
        "23 back     left  back    on  -",
        "24 touch    right in      off clap",

        "25 sway     right right   on  -",
        "26 -        -     -       -   -",
        "27 sway     left  stay    on  -",
        "28 -        -     -       -   -",

        "29 sway     right stay    on  -",
        "30 sway     left  stay    on  -",
        "31 together right in      off -",
        "32 clap     -     -       -   clap",
    };
    /** What each four counts are called, shown while the four before are danced. */
    static final String[] LINE = {"to the right", "to the left", "heels", "toes", "forward and back", "forward and back again", "slow sways", "sway, together, clap"};

    static final int COUNTS = DANCE.length, FLAT = 0, HEEL = 1, TOE = 2, TOUCH = 3;
    static final String[] SAY = new String[COUNTS];
    /** Which foot moves: 0 left, 1 right, -1 neither. */
    static final int[] FOOT = new int[COUNTS];
    static final boolean[] CLAP = new boolean[COUNTS];
    /** Which way each four counts travel: -1 left, 1 right, 0 neither. */
    static final int[] WAY = new int[COUNTS / 4];
    /** How everyone stands after each count. */
    static final Pose[] AFTER = new Pose[COUNTS];
    static final Pose START = new Pose();
    static final class Pose {
        final float[] x = new float[2], z = new float[2];  // in small steps from the start; right and forward are more
        final int[] how = new int[2];
        int on;                                            // which foot has the weight
        Pose copy() { Pose p = new Pose(); for (int f = 0; f < 2; f++) { p.x[f] = x[f]; p.z[f] = z[f]; p.how[f] = how[f]; } p.on = on; return p; }
    }
    static {
        Pose p = START;
        for (int i = 0; i < COUNTS; i++) {
            String[] w = DANCE[i].trim().split(" +");
            if (w.length != 6 || Integer.parseInt(w[0]) != i + 1) throw new IllegalStateException("count " + (i + 1) + " is not right: " + DANCE[i]);
            SAY[i] = w[1].equals("-") ? "" : w[1];
            int f = FOOT[i] = w[2].equals("right") ? 1 : w[2].equals("left") ? 0 : -1;
            CLAP[i] = w[5].equals("clap");
            p = p.copy();
            if (f >= 0) {
                boolean on = w[4].equals("on");
                int o = 1 - f;
                p.how[f] = on ? FLAT : TOUCH;
                switch (w[3]) {
                    case "right": p.x[f]++; break;
                    case "left": p.x[f]--; break;
                    case "forward": p.z[f]++; break;
                    case "back": p.z[f]--; break;
                    case "in": p.x[f] = p.x[o]; p.z[f] = p.z[o]; break;
                    case "heel": p.x[f] = p.x[o]; p.z[f] = p.z[o] + 1; p.how[f] = HEEL; break;
                    case "toe": p.x[f] = p.x[o] + (f == 1 ? 1 : -1); p.z[f] = p.z[o]; p.how[f] = TOE; break;
                    case "stay": break;
                    default: throw new IllegalStateException("count " + (i + 1) + ": goes " + w[3] + "?");
                }
                if (on) p.on = f;
            }
            AFTER[i] = p;
            if (i % 4 == 3) { float by = p.x[p.on] - before(i - 3).x[before(i - 3).on]; WAY[i / 4] = by > 1 ? 1 : by < -1 ? -1 : 0; }
        }
    }
    static Pose before(int count) { return count % COUNTS == 0 ? START : AFTER[count % COUNTS - 1]; }
    private Steps() { }
}
