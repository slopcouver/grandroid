package ca.grandroid.hy300.home;


/** The Wi-Fi, the clock and the list. The home screen's buttons are in Board. No Android classes, so it is tested on the Mac. */
final class Logic {
    /** Besides the buttons, see Board: what else can be opened. */
    static final String CONNECT = "connect", LOGIN = "login", FORYOU = "foryou";
    /** The AirPlay page. The AirPlay app's own page has a Stop button first, so it is never opened. */
    static final String[] AIRPLAY_STEPS = {
            "Use the same Wi-Fi as the projector",
            "On the iPhone or iPad,\nswipe down from the top right corner",
            "Tap Screen Mirroring, then Projector"};
    static final String AIRPLAY_STOP = "To stop, tap Screen Mirroring again.";
    /** How long the AirPlay page keeps the projector awake, in milliseconds. */
    static final long AIRPLAY_AWAKE = 5 * 60_000;

    /** What the Wi-Fi is doing. */
    static final int OFFLINE = 0, CONNECTING = 1, NEEDS_LOGIN = 2, ONLINE = 3, NO_INTERNET = 4;
    static final int LEFT = 0, UP = 1, RIGHT = 2, DOWN = 3;
    /** The screen, for a 1280 wide picture, and its edge. */
    static final int W = 1280, H = 720, EDGE = 48;
    static final String MINE = "My photos and videos";

    private Logic() { }

    /**
     * What to say about the Wi-Fi, from what Android itself found out.
     * joined: on a Wi-Fi. checked: Android reached the internet through it.
     * login: Android was sent to a login page. waiting: the projector has just started, or it has just
     * joined and Android is still checking.
     */
    static int wifi(boolean joined, boolean checked, boolean login, boolean waiting) {
        if (joined && checked) return ONLINE;
        if (joined && login) return NEEDS_LOGIN;
        if (waiting) return CONNECTING;
        return joined ? NO_INTERNET : OFFLINE;
    }

    /** How long "Connecting" may show after the projector starts, and after it joins a Wi-Fi, in milliseconds. */
    static final long WAIT = 30_000, CHECK = 15_000, JUST_STARTED = 10 * 60_000;

    /**
     * Until when to say "Connecting". Both times count from the projector's start.
     * Android does not tell this app if a Wi-Fi is saved, so it always waits once,
     * unless Wi-Fi is switched off.
     */
    static long waitUntil(long now, boolean wifiSwitchedOn) {
        return wifiSwitchedOn && now < JUST_STARTED ? now + WAIT : 0;
    }

    /** What the Wi-Fi button says. Off: not connected. A Wi-Fi with a login page has no internet yet. */
    static String status(int wifi) {
        switch (wifi) {
            case ONLINE: return "On";
            case NEEDS_LOGIN:
            case NO_INTERNET: return "No internet";
            case CONNECTING: return "Connecting";
            default: return "Off";
        }
    }

    /**
     * May what is shown and chosen still change by itself? Only while the projector is starting and nobody
     * has pressed a key: its disk and its Wi-Fi come a little later than the home screen.
     */
    static boolean starting(long sinceStart, boolean used) { return !used && sinceStart < 180_000; }

    /** Where the "PM" of a time is, with the space at it, as {from, to}. It is written smaller. Nothing in "19:51". */
    static int[] pm(String time) {
        int from = 0;
        while (from < time.length() && !Character.isLetter(time.charAt(from))) from++;
        int to = from;
        while (to < time.length() && !Character.isDigit(time.charAt(to))) to++;
        while (from > 0 && from < to && Character.isSpaceChar(time.charAt(from - 1))) from--;
        return new int[] {from, to};
    }

    static int clamp(int i, int n) { return n == 0 ? 0 : Math.max(0, Math.min(i, n - 1)); }

    /** First row to show so that row "at" is on screen. */
    static int firstRow(int first, int at, int rows, int total) {
        if (at < first) first = at;
        if (at >= first + rows) first = at - rows + 1;
        return Math.max(0, Math.min(first, Math.max(0, total - rows)));
    }
}
