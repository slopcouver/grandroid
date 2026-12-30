package ca.grandroid.hy300.home;

/**
 * When to ask Tailscale to connect again, and AirPlay to keep running. Tailscale is how this
 * projector gets help from outside, and Android does not start it again after a crash. No Android
 * classes, so it is tested on the Mac.
 * All times count from the projector's start, in milliseconds: its own clock can be wrong.
 */
final class Help {
    /** Between two tries, and between two once QUICK tries in a row did not help. */
    static final long WAIT = 60_000, LONG_WAIT = 15 * 60_000;
    static final int QUICK = 5;
    static final long NEVER = -1;

    private Help() { }

    /**
     * installed: Tailscale is there. network: a network that reaches the internet, not counting a VPN.
     * vpn: a VPN is up. last: when it was asked last, or NEVER. tries: how often in a row without a VPN since.
     */
    static boolean ask(boolean installed, boolean network, boolean vpn, long last, int tries, long now) {
        return installed && network && !vpn && left(last, tries, now) == 0;
    }

    /** How long until it may be asked again, 0 if it may be now. */
    static long left(long last, int tries, long now) {
        if (startsOver(last, now)) return 0;
        return Math.max(0, (tries < QUICK ? WAIT : LONG_WAIT) - (now - last));
    }

    /** The number of tries in a row, with the one made now. */
    static int count(long last, int tries, long now) { return startsOver(last, now) ? 1 : tries + 1; }

    /**
     * AirPlay does nothing if it runs already, so it is asked at every look, but not more than once
     * a minute. there: our AirPlay app is installed and lets us ask. wifi: on a Wi-Fi, internet or not.
     */
    static boolean keepAirplay(boolean there, boolean wifi, long last, long now) {
        return there && wifi && (startsOver(last, now) || now - last >= WAIT);
    }

    /** Never asked, or the time went back: the projector was started again since. */
    private static boolean startsOver(long last, long now) { return last < 0 || now < last; }
}
