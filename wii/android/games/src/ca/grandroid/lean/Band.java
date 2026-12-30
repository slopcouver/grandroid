package ca.grandroid.lean;

import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.util.Log;

/** Plays one run of Boots and Feathers, or one go at Follow the Goose's song, and says how far the sound has got. Each run has its own, so nothing is left over from the one before. */
final class Band {
    private final AudioTrack track;
    private final Clock clock = new Clock(System.nanoTime());
    private final AudioTimestamp stamp = new AudioTimestamp();
    private final int bpm;
    private final Thread writer;
    private volatile boolean open = true, heard, written;
    private long asked;
    private String out = "";

    /** Sound, a piece at a time, after half a second of quiet (Mix.LEAD). 0 at the end. */
    interface Source { int fill(short[] s); }
    Band(Dance.Run run, Tune tune) { this(new Mix(run, tune), run.bpm); }
    Band(Source mix, int bpm) {
        this.bpm = bpm;
        AudioTrack t = null;
        try {
            int least = AudioTrack.getMinBufferSize(Tune.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            t = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(Tune.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Math.max(least, Tune.RATE / 4 * 2)).build();
        } catch (RuntimeException e) { Log.w("Games", "no sound: " + e); }      // the dance goes on without it
        track = t;
        writer = track == null ? null : new Thread(() -> play(mix), "band");
        if (writer != null) { writer.setPriority(Thread.MAX_PRIORITY); writer.start(); }
    }
    private void play(Source mix) {
        try {
            short[] s = new short[Tune.RATE / 50];
            boolean started = false;
            int filled = 0;
            for (int n; open && (n = mix.fill(s)) > 0; ) {
                for (int k = 0; open && k < n; ) { int w = track.write(s, k, n - k, started ? AudioTrack.WRITE_BLOCKING : AudioTrack.WRITE_NON_BLOCKING); if (w < 0) { Log.w("Games", "sound stopped: " + w); return; } k += w; filled += w; if (!started && k < n) { track.play(); started = true; } }
                if (!started && filled >= Tune.RATE / 8) { track.play(); started = true; }
            }
            written = true;                                // its reports start from nothing again after stop
            if (open) track.stop();                        // lets what is left ring out
        } catch (IllegalStateException e) { if (open) Log.w("Games", "sound: " + e); }
    }
    /** How many beats have been heard, if the sound comes out this many milliseconds after the projector thinks it does. Before the first beat it is below 0. */
    double beats(int late) {
        long now = System.nanoTime();
        if (track != null && !written && now - asked > (heard ? 400000000L : 50000000L)) {
            asked = now;
            try {
                if (track.getTimestamp(stamp) && stamp.framePosition > 0) { heard = true; clock.hear(stamp.framePosition / (double) Tune.RATE, stamp.nanoTime); }
                else if (!heard && track.getPlaybackHeadPosition() == 0) clock.hold(now);
            } catch (IllegalStateException e) { /* closing */ }
        }
        return (clock.at(now) - Mix.LEAD - late / 1000.0) * bpm / 60;
    }
    /** Where the sound goes now: speaker, bluetooth, wire or other. Each has its own delay. Empty until it is known. */
    String out() {
        if (track == null || !out.isEmpty()) return out;
        AudioDeviceInfo d = track.getRoutedDevice();
        if (d == null) return "";
        switch (d.getType()) {
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER: return out = "speaker";
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: case AudioDeviceInfo.TYPE_BLUETOOTH_SCO: return out = "bluetooth";
            case AudioDeviceInfo.TYPE_HDMI: case AudioDeviceInfo.TYPE_HDMI_ARC: return out = "hdmi";
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: case AudioDeviceInfo.TYPE_WIRED_HEADSET: case AudioDeviceInfo.TYPE_LINE_ANALOG: return out = "wire";
            default: return out = "other";
        }
    }
    /** For the log: does this projector's sound system say when each sound came out? If not, the picture only follows from the start. */
    boolean exact() { return heard; }
    void close() {
        open = false;
        if (track == null) return;
        try { track.pause(); track.flush(); } catch (IllegalStateException e) { /* already stopped */ }
        try { writer.join(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        track.release();
    }
}
