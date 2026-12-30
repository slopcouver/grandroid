package ca.grandroid.hy300.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The home screen and its More page: where each button is and where the arrows go. The row at the
 * bottom has three buttons, or four, and the weather is there or not; that is only looked at when the home screen opens. Otherwise
 * no button ever moves. No Android classes, so it is tested on the Mac.
 */
final class Board {
    /** SECOND is the place beside YouTube for what is meant for this owner. AIR is the small AirPlay button, AIRPLAY the one on More. */
    static final String PHOTO = "photo", WIFI = "wifi", BLUETOOTH = "bluetooth", TAILSCALE = "tailscale", AIR = "air", MORE = "more",
            WEATHER = "weather", YOUTUBE = "youtube", SECOND = "second", GAMES = "games", FIREPLACE = "fireplace",
            HOME = "home", MINE = "mine", AIRPLAY = "airplay", HDMI = "hdmi", PICTURE = "picture", SETTINGS = "settings", PARTY = "party";
    static final List<String> FIRST_PAGE = Arrays.asList(PHOTO, WIFI, BLUETOOTH, TAILSCALE, AIR, MORE, YOUTUBE, SECOND, GAMES, FIREPLACE),
            THREE = Arrays.asList(PHOTO, WIFI, BLUETOOTH, TAILSCALE, AIR, MORE, YOUTUBE, GAMES, FIREPLACE),
            MORE_PAGE = Arrays.asList(HOME, MINE, AIRPLAY, HDMI, PICTURE, SETTINGS, PARTY);
    private static final List<String> BELOW = Arrays.asList(YOUTUBE, SECOND, GAMES);

    private static final Map<String, int[]> AT = new HashMap<>(), GROWS = new HashMap<>();
    private static final Map<String, String[]> WAYS = new HashMap<>();
    /** Down from the photos: back to the button below that was left last. */
    private static final String LAST = "<";

    private static void put(String id, int x, int y, int w, int h, int l, int t, int r, int b, String left, String up, String right, String down) {
        AT.put(id, new int[] {x, y, w, h});
        GROWS.put(id, new int[] {l, t, r, b});
        WAYS.put(id, new String[] {left, up, right, down});
    }

    static {
        put(PHOTO, 32, 28, 876, 464, 12, 12, 8, 12, null, null, TAILSCALE, LAST);
        put(WIFI, 928, 46, 320, 38, 8, 4, 8, 4, PHOTO, null, null, BLUETOOTH);
        put(BLUETOOTH, 928, 88, 320, 38, 8, 4, 8, 4, PHOTO, WIFI, null, TAILSCALE);
        put(TAILSCALE, 928, 130, 320, 38, 8, 4, 8, 4, PHOTO, BLUETOOTH, null, WEATHER);
        put(WEATHER, 928, 336, 320, 70, 8, 8, 8, 6, PHOTO, TAILSCALE, null, AIR);
        put(AIR, 928, 414, 154, 82, 8, 6, 8, 8, PHOTO, WEATHER, MORE, FIREPLACE);
        put(MORE, 1094, 414, 154, 82, 8, 6, 8, 8, AIR, WEATHER, null, FIREPLACE);
        put(YOUTUBE, 32, 524, 278, 168, 10, 18, 10, 12, null, PHOTO, SECOND, null);
        put(SECOND, 331, 524, 278, 168, 10, 18, 10, 12, YOUTUBE, PHOTO, GAMES, null);
        put(GAMES, 630, 524, 278, 168, 10, 18, 10, 12, SECOND, PHOTO, FIREPLACE, null);
        put(FIREPLACE, 928, 524, 320, 168, 10, 18, 10, 12, GAMES, MORE, null, null);
        put(HOME, 32, 28, 232, 74, 8, 8, 50, 6, null, null, null, MINE);
        String[] big = {MINE, AIRPLAY, HDMI, PICTURE, SETTINGS, PARTY};
        for (int i = 0; i < 6; i++) {
            int c = i % 3, r = i / 3;
            put(big[i], 32 + c * 412, r == 0 ? 128 : 462, 392, r == 0 ? 306 : 230, 10, 12, 10, 12,
                    c == 0 ? null : big[i - 1], r == 0 ? HOME : big[i - 3], c == 2 ? null : big[i + 1], r == 0 ? big[i + 3] : null);
        }
    }

    private Board() { }

    /** The buttons of the home screen. The weather, if it is there, is the last of them. */
    static List<String> page(boolean four, boolean weather) {
        List<String> l = new ArrayList<>(four ? FIRST_PAGE : THREE);
        if (weather) l.add(WEATHER);
        return l;
    }

    static boolean more(String id) { return MORE_PAGE.contains(id); }

    /** {left, top, width, height} on a 1280 wide screen. on: it is chosen, and a little larger. */
    static int[] place(String id, boolean on, boolean four) {
        int[] a = AT.get(id), g = GROWS.get(id);
        int wide = Arrays.asList(YOUTUBE, GAMES, FIREPLACE).indexOf(id);
        if (!four && wide >= 0) a = new int[] {32 + wide * 412, a[1], 392, a[3]};
        return on ? new int[] {a[0] - g[0], a[1] - g[1], a[2] + g[0] + g[2], a[3] + g[1] + g[3]} : a.clone();
    }

    /** Where this arrow leads; the same button if it leads nowhere. below: see below(). */
    static String next(String id, int key, String below, boolean four, boolean weather) {
        String to = WAYS.get(id)[key];
        if (!four && SECOND.equals(to)) to = WAYS.get(SECOND)[key];   // straight over the one that is not there
        if (!weather && WEATHER.equals(to)) to = WAYS.get(WEATHER)[key];
        return to == null ? id : to.equals(LAST) ? below : to;
    }

    /** The button to come back to from the photos, after this one was chosen. */
    static String below(String id, String before) { return BELOW.contains(id) ? id : before; }

    /** Which button is chosen when the home screen opens. was: the one to keep otherwise, null for YouTube. */
    static String first(int wifi, int fresh, String was) {
        return needsWifi(wifi) ? WIFI : fresh > 0 ? PHOTO : was == null ? YOUTUBE : was;
    }

    static boolean needsWifi(int wifi) { return wifi == Logic.OFFLINE || wifi == Logic.NEEDS_LOGIN; }

    /** What the picture frame says. kin: it shows the family's photos. */
    static String frame(int wifi, boolean kin, int fresh) {
        return wifi == Logic.OFFLINE ? "Connect to Wi-Fi" : wifi == Logic.NEEDS_LOGIN ? "Log in to Wi-Fi"
                : !kin ? "My photos" : fresh == 0 ? "Photos" : fresh == 1 ? "1 new photo" : fresh + " new photos";
    }
}
