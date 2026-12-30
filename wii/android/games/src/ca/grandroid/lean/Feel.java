package ca.grandroid.lean;

/** How the board answers a lean, and how the course is laid out. Three to compare on the real board; the numbers are all here. No Android in here. */
final class Feel {
    final String name;
    final boolean soft, carve;                             // gentle movement and a gentle course; the board turns and curves
    final double smooth, full;                             // seconds of smoothing, twice; the share of someone's own easy lean that takes them all the way across
    final double across, ease;                             // the fastest it may cross; soft only: how fast that speed may change
    final double reach;                                    // how close is close enough
    final double near, follow;                             // the middle follows someone while they are this near to it, in this many seconds
    private Feel(String name, boolean soft, boolean carve, double smooth, double full, double across, double ease, double reach, double near, double follow) {
        this.name = name; this.soft = soft; this.carve = carve; this.smooth = smooth; this.full = full; this.across = across; this.ease = ease; this.reach = reach; this.near = near; this.follow = follow;
    }
    /**
     * A: as in 4.3, only to compare. Three things on one side, six seconds, three on the other; the wave catches and lets go at once.
     * B, gentle: a full crossing takes about five seconds however hard someone leans, eased at both ends; long curves with an open stretch between; the wave's hold comes and goes slowly.
     * C, glide: as B with a longer ease, and the board and the picture turn a little, slowly.
     */
    static final Feel[] ALL = {
        new Feel("A", false, false, .20, .70, 1.2, 0, 1.00, .6, 45),
        new Feel("B", true, false, .12, .70, 1.10, .80, .85, .25, 25),
        new Feel("C", true, true, .12, .70, 1.00, .55, .85, .25, 25)};
    static final int USUAL = 1;
}
