package ca.grandroid.wii;

/**
 * When to ask Android for the controller link. A Wii device hangs up about 0.8 s after pairing if nobody has opened its
 * controller channels, and Android itself asks too late (first-pairing-2026-12-27.log). So: ask the moment it is paired.
 * Only then, though. A device that was already paired calls us when one of its buttons is pressed, and if we are calling it
 * at that moment Android turns it away (seen on 27 Dec: "wrong state: 1", then status=6). So it must see the pairing happen,
 * it asks only during the first second, and it stops waiting after three. Plain Java, so it is checked on the Mac.
 */
public final class Link {
    // What the games and the pairing service say to each other.
    public static final String PACKAGE = "ca.grandroid.wiipair", SERVICE = PACKAGE + ".PairService";
    public static final int HELLO = 1, WATCH = 2, HOST = 3, SAID = 4, FORGET = 5, STATE = 6, BYE = 7, REST = 8;

    public static final int EVERY = 40, AGAIN = 300, LIMIT = 12000, ASKING = 1000, AFTER = 3000;         // milliseconds
    public enum Step { WAIT, ASKED, ON, KNOWN, LOST, GAVE_UP }
    public interface Radio {
        boolean paired();
        /** 0 off, 1 connecting, 2 on, 3 closing. */
        int state();
        void ask();
    }

    private final Radio radio;
    private final long start;
    private long asked = Long.MIN_VALUE / 2;
    private long paired = -1;
    private boolean looked;
    public Link(Radio r, long now) { radio = r; start = now; }

    public Step step(long now) {
        boolean first = !looked;
        looked = true;
        if (!radio.paired()) return paired >= 0 ? Step.LOST : now - start > LIMIT ? Step.GAVE_UP : Step.WAIT;
        int s = radio.state();
        if (s == 2) return Step.ON;
        if (first) return Step.KNOWN;                      // paired before we looked: it does the calling
        if (paired < 0) paired = now;
        if (now - paired > AFTER) return Step.GAVE_UP;
        if (s != 0 || now - paired > ASKING || now - asked < AGAIN) return Step.WAIT;
        asked = now;
        radio.ask();
        return Step.ASKED;
    }
}
