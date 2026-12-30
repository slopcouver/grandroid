package ca.grandroid.hy300.home;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The weather, from Environment and Climate Change Canada. The request holds nothing but the number
 * of the town. Whatever is wrong with the answer: null, and nothing is shown.
 */
final class Weather {
    /** Asked this often; after a failure; and not shown any more when older than this. Milliseconds. */
    static final long EVERY = 30 * 60_000, AGAIN = 5 * 60_000, OLD = 3 * 60 * 60_000;
    static final int PATIENCE = 10_000, LIMIT = 200 * 1024;

    /** "7°", and "Rain" with the name of its drawing or null for both. Warnings are left out: the owner does not want them here. */
    final String degrees, words, icon;
    /** How old the answer was when it came. */
    final long age;
    /** The name of the town, or null. */
    final String place;
    /** Today, or tonight if the day is over, and the days after it. Perhaps none. */
    final List<Day> days;

    private Weather(String degrees, String words, String icon, long age, String place, List<Day> days) {
        this.degrees = degrees; this.words = words; this.icon = icon; this.age = age; this.place = place; this.days = days;
    }

    /** One day of the forecast. name: "Today", "Tonight" or "Tue". night: how cold it gets in the night after it. All but the name may be null. */
    static final class Day {
        final String name, degrees, words, icon, night;
        Day(String name, String degrees, String words, String icon, String night) {
            this.name = name; this.degrees = degrees; this.words = words; this.icon = icon; this.night = night;
        }
        private Day with(String night) { return new Day(name, degrees, words, icon, night); }
    }

    /** At most this many days: as many as fit beside each other. */
    static final int DAYS = 7;

    /** The town the owner has set, such as "on-99", or null. */
    static String town(String set) { return set != null && set.matches("[a-z]{2}-[0-9]{1,4}") ? set : null; }

    static String address(String town) {
        return "https://api.weather.gc.ca/collections/citypageweather-realtime/items/" + town + "?f=json&lang=en";
    }

    // ------------------------------------------------------------ asking

    /** Takes a while. Null for anything but a whole answer of a usual size from that address itself, in time. */
    static String ask(HttpURLConnection c, int patience) {
        long end = System.nanoTime() + patience * 1_000_000L;
        // The two limits below are for each step; this one is for all of them.
        Thread watch = new Thread(() -> {
            try { Thread.sleep(patience); c.disconnect(); } catch (InterruptedException e) { /* it was in time */ }
        }, "weather-watch");
        watch.setDaemon(true);
        watch.start();
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(patience);
            c.setReadTimeout(patience);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "home-screen");   // Android's own names the projector
            c.setRequestProperty("Accept", "application/json");
            if (c.getResponseCode() != 200 || c.getContentLengthLong() > LIMIT) return null;
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) >= 0; ) {
                    all.write(b, 0, n);
                    if (all.size() > LIMIT || System.nanoTime() > end) return null;
                }
            }
            return all.toString("UTF-8");
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            watch.interrupt();
            c.disconnect();
        }
    }

    static HttpURLConnection connect(String town) throws IOException { return (HttpURLConnection) new URL(address(town)).openConnection(); }

    // ------------------------------------------------------------ reading

    /** now: the time of day. */
    static Weather read(String answer, long now) {
        if (answer == null) return null;
        try {
            JSONObject p = new JSONObject(answer).optJSONObject("properties");
            if (p == null) return null;
            long age = age(p, now);
            if (age > OLD) return null;
            JSONObject is = p.optJSONObject("currentConditions");
            String degrees = is == null ? null : degrees(is.optJSONObject("temperature"));
            List<Day> days = days(p.optJSONObject("forecastGroup"));
            if (degrees == null && days.isEmpty()) return null;
            String words = is == null ? null : text(is, "condition");
            JSONObject drawn = is == null ? null : is.optJSONObject("iconCode");
            if (words == null) {
                JSONObject g = p.optJSONObject("forecastGroup");
                JSONArray l = g == null ? null : g.optJSONArray("forecasts");
                JSONObject f = l == null ? null : l.optJSONObject(0), s = f == null ? null : f.optJSONObject("abbreviatedForecast");
                words = s == null ? null : text(s, "textSummary");
                drawn = s == null ? null : s.optJSONObject("icon");
            }
            String[] as = shorten(words, night(drawn));
            return new Weather(degrees, as == null ? null : as[0], as == null ? null : as[1], age, text(p, "name"), days);
        } catch (JSONException | RuntimeException | StackOverflowError e) {
            return null;
        }
    }

    /** Their list goes day, night, day, night; it starts with a night if today is over. A night belongs to the day before it. */
    private static List<Day> days(JSONObject group) {
        JSONArray l = group == null ? null : group.optJSONArray("forecasts");
        List<Day> all = new ArrayList<>();
        for (int i = 0; l != null && i < l.length(); i++) {
            JSONObject f = l.optJSONObject(i), when = f == null ? null : f.optJSONObject("period");
            String name = when == null ? null : text(when, "value"), first = when == null ? null : text(when, "textForecastName");
            if (name == null) continue;
            String degrees = temperature(f.optJSONObject("temperatures"));
            boolean night = name.toLowerCase(Locale.ROOT).endsWith("night");
            if (night && !all.isEmpty()) {
                Day d = all.get(all.size() - 1);
                if (d.night == null) all.set(all.size() - 1, d.with(degrees));
                continue;
            }
            if (all.size() == DAYS) break;
            JSONObject s = f.optJSONObject("abbreviatedForecast");
            String[] as = shorten(s == null ? null : text(s, "textSummary"), night);
            all.add(new Day(night ? "Tonight" : all.isEmpty() && "Today".equals(first) ? first : name.substring(0, Math.min(3, name.length())),
                    degrees, as == null ? null : as[0], as == null ? null : as[1], null));
        }
        return Collections.unmodifiableList(all);
    }

    private static String temperature(JSONObject all) {
        JSONArray l = all == null ? null : all.optJSONArray("temperature");
        return l == null ? null : degrees(l.optJSONObject(0));
    }

    /** From when the answer says it is. An answer without that is taken as new. */
    private static long age(JSONObject p, long now) {
        long at = time(text(p, "lastUpdated"));
        return at == 0 ? 0 : Math.max(0, now - at);
    }

    private static long time(String s) {
        if (s == null) return 0;
        try { return OffsetDateTime.parse(s).toInstant().toEpochMilli(); } catch (DateTimeException e) { return 0; }
    }

    /** The English one, or the value itself. */
    private static String text(JSONObject o, String key) {
        Object v = o.opt(key);
        if (v instanceof JSONObject) v = ((JSONObject) v).opt("en");
        return v == null || v == JSONObject.NULL || v.toString().trim().isEmpty() ? null : v.toString().trim();
    }

    private static String degrees(JSONObject t) {
        String s = t == null ? null : text(t, "value");
        if (s == null) return null;
        double d;
        try { d = Double.parseDouble(s); } catch (NumberFormatException e) { return null; }
        if (!(d > -90 && d < 70)) return null;
        long r = Math.round(d);
        return (r < 0 ? "\u2212" + -r : "" + r) + "\u00b0";
    }

    /** Their drawings from 30 to 39 are for the night. */
    private static boolean night(JSONObject icon) {
        int n = icon == null ? -1 : icon.optInt("value", -1);
        return n >= 30 && n <= 39;
    }

    /** What is in their words, what it is called here, and its drawing. The first that fits. */
    private static final String[][] SHORT = {
            {"tornado|funnel", "Tornado", "storm"}, {"thunder", "Thunder", "storm"}, {"hail", "Hail", "rain"},
            {"freezing (rain|drizzle)", "Icy rain", "rain"}, {"ice pellets", "Ice pellets", "snow"},
            {"(rain|showers?|drizzle).*(snow|flurries)|(snow|flurries).*(rain|showers?|drizzle)", "Sleet", "snow"},
            {"snow|flurries|flurry|blizzard|ice crystals", "Snow", "snow"}, {"showers?", "Showers", "rain"}, {"drizzle", "Drizzle", "rain"},
            {"rain", "Rain", "rain"}, {"fog|mist", "Fog", "fog"}, {"smoke", "Smoke", "fog"}, {"haze", "Haze", "fog"},
            {"partly cloudy|sun and cloud|cloudy periods|increasing cloud(iness)?|decreasing cloud(iness)?|a few clouds", "Some cloud", "part"},
            {"cloudy|overcast", "Cloudy", "cloud"}, {"sunny|sun", "Sunny", "sun"}, {"clear|clearing", "Clear", "sun"}, {"windy|wind", "Windy", "cloud"}};

    /** {words, drawing}, or null if there is no short word for it. */
    static String[] shorten(String words, boolean night) {
        if (words == null) return null;
        String w = words.toLowerCase(Locale.ROOT);
        for (String[] s : SHORT) if (Pattern.compile("\\b(" + s[0] + ")\\b").matcher(w).find()
                || s[0].equals("thunder") && w.contains("thunder"))
            return new String[] {s[1], night && s[2].equals("sun") ? "moon" : night && s[2].equals("part") ? "cloud" : s[2]};
        return null;
    }
}
