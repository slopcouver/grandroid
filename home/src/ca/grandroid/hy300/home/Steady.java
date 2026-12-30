package ca.grandroid.hy300.home;

/**
 * For hands that shake: once a key has counted, the same key pressed again within half a second is
 * ignored. One for OK and one for Back. Times are those Android gives to the keys, in milliseconds.
 */
final class Steady {
    static final long REST = 500;
    private long counted = -REST;

    /** May this press count? */
    boolean may(long pressed) { return pressed < counted || pressed - counted >= REST; }

    /** It has counted: from now on the half second runs. */
    void counted(long at) { counted = at; }
}
