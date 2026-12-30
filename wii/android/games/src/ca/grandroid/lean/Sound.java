package ca.grandroid.lean;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.util.Log;

/** Twelve soft notes, plucked or hooted, worked out here so there are no sound files. */
final class Sound {
    private static final double[] NOTE = {261.6, 293.7, 329.6, 392, 440, 523.3};
    static final int RATE = 24000;
    private final AudioTrack[] track = new AudioTrack[13];
    Sound(boolean owls) {
        for (int i = 0; i < 13; i++) {
            short[] s = one(owls, i);
            try {
                track[i] = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.length * 2).build();
                track[i].write(s, 0, s.length);
            } catch (RuntimeException e) { Log.w("Games", "no sound: " + e); track[i] = null; }
        }
    }
    /** The samples of one of them; 12 is the knock. No Android in here, so the demo videos use it too. */
    static short[] one(boolean owls, int i) {
        short[] s = new short[RATE * 11 / 10];
        double turn = 0;
        double f = NOTE[i % 6] * (i < 6 ? 1 : 2);
        for (int k = 0; k < s.length; k++) {
            double t = k / (double) RATE, a = Math.min(1, t / .012) * Math.exp(-t * 4.2) * Math.min(1, (1.1 - t) / .05), p = 2 * Math.PI * f * t;
            if (i == 12) { s[k] = (short) (2200 * Math.min(1, t / .004) * Math.exp(-t * 38) * (Math.sin(2 * Math.PI * 330 * t) + .4 * Math.sin(2 * Math.PI * 660 * t))); continue; }
            if (owls) {                                // hoo, hooo: two soft breaths, each sliding down a little
                double u = t < .24 ? t / .2 : (t - .27) / .55, b = u < 0 || u > 1 ? 0 : Math.pow(Math.sin(Math.PI * Math.pow(u, .7)), 1.5) * (t < .24 ? .7 : 1);
                turn += 2 * Math.PI * f * (1.05 - .09 * Math.max(0, Math.min(1, u))) / RATE;
                s[k] = (short) (4500 * b * (Math.sin(turn) + .22 * Math.sin(2 * turn) + .06 * Math.sin(3 * turn)));
                continue;
            }
            s[k] = (short) (6500 * a * (Math.sin(p) + .35 * Math.sin(2 * p) * Math.exp(-t * 6) + .12 * Math.sin(3 * p) * Math.exp(-t * 9)));
        }
        return s;
    }
    /** A quiet wooden knock, for a beat. */
    void tick() { sound(12); }
    void play(int note) { sound(note % 12); }
    private synchronized void sound(int note) {
        AudioTrack t = track[note];
        if (t == null) return;
        try { t.stop(); t.reloadStaticData(); t.play(); } catch (IllegalStateException e) { Log.w("Games", "sound: " + e); }
    }
    synchronized void close() { for (int i = 0; i < 13; i++) if (track[i] != null) { track[i].release(); track[i] = null; } }
}
