package ca.grandroid.lean;

/** Where the sound has got to, in seconds, smooth between the sound system's own reports. No Android in here. */
final class Clock {
    private double offset, last = -1e9;
    private int heard;
    Clock(long nano) { offset = -nano / 1e9; }
    /** Nothing has come out yet at this moment. */
    synchronized void hold(long nano) { if (heard == 0) { offset = -nano / 1e9; last = -1e9; } }
    /** The sound system says it had played this much at this moment. The first few count for most; later ones only nudge, because each is a little off. */
    synchronized void hear(double played, long nano) {
        double o = played - nano / 1e9, by = o - offset;
        if (heard == 0 || Math.abs(by) > .08) { offset = o; last = -1e9; heard = 1; } else offset += by * Math.max(.1, 1.0 / ++heard);
    }
    /** Never goes back, unless the sound itself did. */
    synchronized double at(long nano) { return last = Math.max(last, nano / 1e9 + offset); }
}
