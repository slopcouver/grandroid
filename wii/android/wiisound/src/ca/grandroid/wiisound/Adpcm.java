package ca.grandroid.wiisound;

/** The Wii Remote speaker's sound format: Yamaha 4-bit ADPCM, first sample in the high half of each byte. Also makes the trial sounds. */
final class Adpcm {
        private static final int[] SCALE = {230, 230, 230, 230, 307, 409, 512, 614};

    static byte[] pack(short[] s) {
        byte[] out = new byte[(s.length + 1) / 2];
        int guess = 0, step = 127;
        for (int i = 0; i < s.length; i++) {
            int d = s[i] - guess, m = Math.min(7, Math.abs(d) * 4 / step);
            int move = step * (2 * m + 1) / 8;
            guess = Math.max(-32768, Math.min(32767, guess + (d < 0 ? -move : move)));
            step = Math.max(127, Math.min(24576, step * SCALE[m] >> 8));
            out[i / 2] |= (byte) ((m | (d < 0 ? 8 : 0)) << (i % 2 == 0 ? 4 : 0));
        }
        return out;
    }
    /** Plain 8-bit samples, the speaker's other format. */
    static byte[] plain(short[] s) { byte[] o = new byte[s.length]; for (int i = 0; i < o.length; i++) o[i] = (byte) (s[i] >> 8); return o; }
    static short[] make(String what, int RATE, double size) {
        double[] x;
        if (what.equals("honk")) {
            x = new double[(int) (RATE * 0.75)];
            double ph = 0;
            for (int i = 0; i < x.length; i++) {
                double t = (double) i / RATE;
                boolean second = t > 0.27;                                   // "ha-ronk": a short low note, then a higher one that sags
                double u = second ? t - 0.27 : t, len = second ? 0.45 : 0.22;
                ph += (second ? 430 - 110 * u : 300 + 120 * u) / RATE;
                double v = 0;
                for (int h = 1; h <= 3; h++) v += Math.sin(2 * Math.PI * h * ph) * (h == 2 ? 1 : 0.7);
                double env = u > len ? 0 : Math.min(1, u / 0.02) * Math.min(1, (len - u) / 0.06);
                x[i] = Math.tanh(1.6 * v) * env;
            }
        } else {                                                             // ding: two clear notes
            x = new double[(int) (RATE * 0.7)];
            for (int i = 0; i < x.length; i++) {
                double t = (double) i / RATE, u = t < 0.2 ? t : t - 0.2;
                x[i] = Math.sin(2 * Math.PI * (t < 0.2 ? 440 : 660) * t) * Math.min(1, u / 0.01) * Math.exp(-u * (t < 0.2 ? 4 : 5));
            }
        }
        short[] s = new short[x.length / 40 * 40 + 40];                       // whole reports, ending in quiet
        for (int i = 0; i < x.length && i < s.length; i++) s[i] = (short) (x[i] * size);
        return s;
    }
}
