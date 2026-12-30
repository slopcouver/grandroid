package ca.grandroid.sharing;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Which addresses are ours to answer on. No Android classes. */
final class Net {
    private Net() { }

    /** 100.64.0.0/10, which Tailscale uses. */
    static boolean tailscale(InetAddress a) {
        byte[] b = a.getAddress();
        return b.length == 4 && b[0] == 100 && (b[1] & 0xC0) == 64;
    }

    /** 127.0.0.1. Android's own getLoopbackAddress() would be ::1. */
    static InetAddress itself() {
        try { return InetAddress.getByAddress(new byte[] {127, 0, 0, 1}); } catch (UnknownHostException e) { throw new IllegalStateException(e); }
    }

    private static boolean itself(InetAddress a) { return a instanceof Inet4Address && a.isLoopbackAddress(); }

    /** Both ends of a connection must be on Tailscale, or both on this device. Wi-Fi never. */
    static boolean allowed(InetAddress local, InetAddress remote) {
        return itself(local) ? itself(remote) : tailscale(local) && tailscale(remote);
    }

    /** Tailscale's address on this projector now: on its tunnel, not on a Wi-Fi that uses the same numbers. */
    static List<InetAddress> tunnel() {
        List<InetAddress> l = new ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.getName().startsWith("tun")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) if (tailscale(a)) l.add(a);
            }
        } catch (SocketException | NullPointerException e) { }   // no networks at all
        return l;
    }
}
