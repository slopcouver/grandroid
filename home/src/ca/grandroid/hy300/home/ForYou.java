package ca.grandroid.hy300.home;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** The YouTube link behind "Videos for you". No Android classes, so it is tested on the Mac. */
final class ForYou {
    private static final String ID = "[A-Za-z0-9_-]{1,64}";

    private ForYou() { }

    /**
     * A link made afresh from the playlist in this one, or from its video if it has no playlist.
     * Null for anything that is not a plain https link to a playlist or video on YouTube.
     */
    static String link(String from) {
        if (from == null) return null;
        URI u;
        try { u = new URI(from.trim()); } catch (URISyntaxException e) { return null; }
        if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getRawUserInfo() != null || u.getPort() != -1) return null;
        String host = u.getHost().toLowerCase(Locale.ROOT), path = u.getRawPath(), list = null, video = null;
        String query = u.getRawQuery();
        if (query != null) for (String part : query.split("&")) {
            if (part.startsWith("list=")) { if (list != null) return null; list = part.substring(5); }
            if (part.startsWith("v=")) { if (video != null) return null; video = part.substring(2); }
        }
        if (host.equals("youtu.be")) {
            if (video != null || !path.startsWith("/")) return null;
            video = path.substring(1);
        } else if (host.equals("youtube.com") || host.equals("www.youtube.com")) {
            boolean playlist = path.equals("/playlist") && list != null && video == null;
            if (!playlist && !(path.equals("/watch") && (list != null || video != null))) return null;
        } else {
            return null;
        }
        if (list != null && !list.matches(ID) || video != null && !video.matches(ID)) return null;
        return list != null ? "https://www.youtube.com/playlist?list=" + list : "https://www.youtube.com/watch?v=" + video;
    }
}
