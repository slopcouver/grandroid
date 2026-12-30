package ca.grandroid.lean;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * One message between two homes playing Woolly Owls: always 160 bytes, always the whole story, so a lost one doesn't matter.
 * The last 32 bytes prove it came from the other projector, which has the same secret. Anything odd is dropped without an answer.
 */
final class Wire {
    static final int SIZE = 160, SIGNED = SIZE - 32, MAGIC = 0x4f574c31, HERE = 0, BUSY = 1, ASK = 2, PLAY = 3, NO = 4, BYE = 5;

    /** A ball already rolled. mask and score are what it woke, once it has stopped; until then mask is -1. */
    static final class Ball {
        int n = -1, mask = -1; float aim, speed; final int[] score = new int[Owls.MOST];
        Ball copy() { Ball b = new Ball(); b.n = n; b.mask = mask; b.aim = aim; b.speed = speed; System.arraycopy(score, 0, b.score, 0, score.length); return b; }
    }
    long me, you;                                          // a number each side makes up when its page opens, and the one it last heard
    int count, what, people, aiming = -1;                  // aiming: the number of the ball now being aimed here
    long game;                                             // the game's seed, made up by the home that asks
    float aim;
    final Ball[] ball = {new Ball(), new Ball()};          // this home's last two, which is one whole turn

    byte[] pack(Mac mac, byte[] from) {
        ByteBuffer b = ByteBuffer.allocate(SIZE);
        b.putInt(MAGIC).putLong(me).putLong(you).putInt(count).put((byte) what).put((byte) people).putLong(game).putInt(aiming).putFloat(aim);
        for (Ball x : ball) { b.putInt(x.n).putInt(x.mask).putFloat(x.aim).putFloat(x.speed); for (int s : x.score) b.putShort((short) s); }
        sign(mac, from, b.array(), b.array(), SIGNED);
        return b.array();
    }
    /** Null unless every part of it is right. */
    static Wire read(byte[] d, int size, Mac mac, byte[] from) {
        if (size != SIZE) return null;
        byte[] want = new byte[32];
        sign(mac, from, d, want, 0);
        if (!MessageDigest.isEqual(want, Arrays.copyOfRange(d, SIGNED, SIZE))) return null;
        ByteBuffer b = ByteBuffer.wrap(d);
        Wire w = new Wire();
        if (b.getInt() != MAGIC) return null;
        w.me = b.getLong(); w.you = b.getLong(); w.count = b.getInt(); w.what = b.get(); w.people = b.get(); w.game = b.getLong(); w.aiming = b.getInt(); w.aim = b.getFloat();
        if (w.me == 0 || w.count < 1 || w.what < 0 || w.what > BYE || w.people < 1 || w.people > 3 || w.aiming < -1 || w.aiming > 60 || !(Math.abs(w.aim) <= 1.9f)) return null;
        for (Ball x : w.ball) {
            x.n = b.getInt(); x.mask = b.getInt(); x.aim = b.getFloat(); x.speed = b.getFloat();
            for (int i = 0; i < x.score.length; i++) { x.score[i] = b.getShort(); if (x.score[i] < 0 || x.score[i] > 300) return null; }
            if (x.n < -1 || x.n > 60 || x.mask < -1 || x.mask > 1023 || !(Math.abs(x.aim) <= 1.9f) || !(x.speed >= 0 && x.speed <= 1.1f)) return null;
        }
        return w;
    }
    /** The sender's own address is part of what is signed, so a message can't be sent back to the one who wrote it. */
    private static void sign(Mac mac, byte[] from, byte[] d, byte[] out, int at) {
        try { mac.reset(); mac.update(from); mac.update(d, 0, SIGNED); mac.doFinal(out, at); } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    static Mac mac(byte[] secret) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] key = m.doFinal("Woolly Owls, two homes, 1".getBytes());
            m.init(new SecretKeySpec(key, "HmacSHA256"));
            return m;
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
}
