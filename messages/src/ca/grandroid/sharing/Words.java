package ca.grandroid.sharing;

import java.net.URI;
import java.net.URISyntaxException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Everything about words: days, first words, names, YouTube links. No Android classes. */
final class Words {
    /** Two clocks may differ by this much before one of them is wrong. */
    static final long CLOCKS = 5 * 60_000;

    private Words() { }

    /** "Today", "Yesterday", "Tuesday", then "23 December". Empty if this projector's clock is behind. */
    static String day(long t, long now) {
        if (t <= 0 || now < t - CLOCKS) return "";
        int days = days(t, now);
        if (days <= 0) return "Today";
        if (days == 1) return "Yesterday";
        return as(days < 7 ? "EEEE" : days < 300 ? "d MMMM" : "d MMMM yyyy", t);
    }

    /** The day, and the time if it is today or yesterday. */
    static String when(long t, long now) {
        String d = day(t, now);
        return d.equals("Today") || d.equals("Yesterday") ? d + ", " + as("h:mm a", t) : d;
    }

    private static String as(String how, long t) { return new SimpleDateFormat(how, Locale.ENGLISH).format(new Date(t)); }

    /** Midnights between the two. */
    private static int days(long t, long now) { return (int) Math.round((midnight(now) - midnight(t)) / 86_400_000.0); }

    private static long midnight(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** The first words of the note, or what is in the message. most: letters. */
    static String first(Message m, int most) {
        String s = m.note.replaceAll("\\s+", " ").trim();
        if (!s.isEmpty()) return letters(s) <= most ? s : s.substring(0, s.offsetByCodePoints(0, most - 1)).trim() + "\u2026";
        if (m.play != null && m.play.kind.equals(Message.SONG)) return "A song";
        if (m.play != null) return "A video";
        return m.photos.size() == 1 ? "A photo" : m.photos.size() + " photos";
    }

    static int letters(String s) { return s.codePointCount(0, s.length()); }

    /** Without signs that cannot be seen; at most so many letters. lines: line breaks may stay. */
    static String clean(String s, int most, boolean lines) {
        StringBuilder b = new StringBuilder();
        s.replace("\r\n", "\n").codePoints().forEach(c -> {
            if (c == '\n' && lines) b.append('\n');
            else if (Character.isISOControl(c) || c == 0x2028 || c == 0x2029) b.append(' ');
            else if (c >= 0x202A && c <= 0x202E || c >= 0x2066 && c <= 0x2069 || c >= 0xD800 && c <= 0xDFFF) { }   // turns the text round; half a letter
            else b.appendCodePoint(c);
        });
        String t = b.toString().trim().replaceAll("\n\\s*\n\\s*", "\n\n");
        return letters(t) <= most ? t : t.substring(0, t.offsetByCodePoints(0, most)).trim();
    }

    /** The 11 letters of the video in a link to YouTube, or null for anything else. */
    static String youtube(String link) {
        if (link == null) return null;
        URI u;
        try { u = new URI(link.trim()); } catch (URISyntaxException e) { return null; }
        String scheme = u.getScheme(), host = u.getHost(), path = u.getRawPath(), id = null;
        if (scheme == null || host == null || path == null || u.getRawUserInfo() != null || u.getPort() != -1) return null;
        if (!scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http")) return null;
        host = host.toLowerCase(Locale.ROOT);
        if (host.equals("youtu.be")) {
            id = path.substring(Math.min(1, path.length()));
        } else if (host.matches("((www|m|music)\\.)?youtube\\.com")) {
            if (path.matches("/(shorts|live|embed)/[^/]+/?")) id = path.split("/")[2];
            else if (path.equals("/watch") && u.getRawQuery() != null)
                for (String q : u.getRawQuery().split("&")) if (q.startsWith("v=")) { id = q.substring(2); break; }
        }
        return id != null && id.matches("[A-Za-z0-9_-]{11}") ? id : null;
    }

    /** "Maple" for projector-maple.example.ts.net. */
    static String name(String host) {
        if (host == null || host.isEmpty()) return "Projector";
        String s = host.split("\\.")[0];
        s = s.substring(s.lastIndexOf('-') + 1);
        return s.isEmpty() ? "Projector" : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
