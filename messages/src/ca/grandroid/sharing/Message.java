package ca.grandroid.sharing;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** One message, as it is now. It never changes: a seen one is another object. */
final class Message {
    static final String VIDEO = "video", SONG = "song", YOUTUBE = "youtube";

    static final class Play {
        String kind, name = "", video;      // video: the letters of a YouTube video
        File file, still;                   // still: the picture the phone made of a video, or null
        long seconds;
    }

    String id, from, note;
    long seq, sentAt;
    List<File> photos = Collections.emptyList();
    Play play;                              // or null
    boolean seen, thumb;
    boolean played;                         // a song or video was begun once; only for this screen, no phone is told
    long seenAt, thumbAt;                   // 0: not known, because the clock was wrong

    /** What can be shown large: the photos, or a video's still. */
    List<File> pictures() {
        if (!photos.isEmpty()) return photos;
        return play != null && play.still != null ? Collections.singletonList(play.still) : Collections.emptyList();
    }

    Message copy() {
        Message m = new Message();
        m.id = id; m.from = from; m.note = note; m.seq = seq; m.sentAt = sentAt; m.photos = photos; m.play = play;
        m.seen = seen; m.thumb = thumb; m.played = played; m.seenAt = seenAt; m.thumbAt = thumbAt;
        return m;
    }

    /** For the phone. */
    Map<String, Object> json() {
        return Json.map("id", id, "seq", seq, "from", from, "sentAt", sentAt, "note", note, "photos", photos.size(),
                "play", play == null ? null : Json.map("kind", play.kind, "name", play.name, "seconds", play.seconds, "still", play.still != null),
                "seen", seen, "seenAt", seenAt == 0 ? null : seenAt, "thumb", thumb, "thumbAt", thumbAt == 0 ? null : thumbAt);
    }

    /** For our own file. */
    Map<String, Object> kept() {
        List<Object> p = new ArrayList<>();
        for (File f : photos) p.add(f.getPath());
        return Json.map("id", id, "seq", seq, "from", from, "sentAt", sentAt, "note", note, "photos", p,
                "play", play == null ? null : Json.map("kind", play.kind, "name", play.name, "video", play.video, "seconds", play.seconds,
                        "file", play.file == null ? null : play.file.getPath(), "still", play.still == null ? null : play.still.getPath()),
                "seen", seen, "seenAt", seenAt, "thumb", thumb, "thumbAt", thumbAt, "played", played);
    }

    static Message of(Map<String, Object> j) {
        Message m = new Message();
        m.id = (String) j.get("id");
        m.from = (String) j.get("from");
        m.note = (String) j.get("note");
        m.seq = (Long) j.get("seq");
        m.sentAt = (Long) j.get("sentAt");
        m.photos = new ArrayList<>();
        for (Object f : (List<?>) j.get("photos")) m.photos.add(new File((String) f));
        Map<?, ?> p = (Map<?, ?>) j.get("play");
        if (p != null) {
            m.play = new Play();
            m.play.kind = (String) p.get("kind");
            m.play.name = (String) p.get("name");
            m.play.video = (String) p.get("video");
            m.play.seconds = (Long) p.get("seconds");
            m.play.file = p.get("file") == null ? null : new File((String) p.get("file"));
            m.play.still = p.get("still") == null ? null : new File((String) p.get("still"));
        }
        m.seen = (Boolean) j.get("seen");
        m.thumb = (Boolean) j.get("thumb");
        m.played = Boolean.TRUE.equals(j.get("played"));        // not in files of 1.0
        m.seenAt = (Long) j.get("seenAt");
        m.thumbAt = (Long) j.get("thumbAt");
        return m;
    }
}
