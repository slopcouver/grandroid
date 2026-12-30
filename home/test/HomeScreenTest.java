package ca.grandroid.hy300.home;

import android.app.Activity;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.UserHandle;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.android.ide.common.rendering.api.RenderSession;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.*;

/**
 * Runs the real HomeActivity with remote-control key presses and takes pictures.
 * Real: the app's code, Android's views, text and drawing. Pretended: which apps
 * are installed, Wi-Fi, the USB drive, the clock, and the apps that would open.
 */
public class HomeScreenTest {
    static final Set<String> missing = new HashSet<>(Set.of(HelpJob.TAILSCALE, HomeActivity.GAMES, HomeActivity.SHARING));
    static final List<Intent> opened = new ArrayList<>();
    static final Queue<Runnable> posted = new java.util.concurrent.ConcurrentLinkedQueue<>();
    static final List<Runnable> later = new ArrayList<>();   // what a timer would run
    static File stick, own, camera;    // null: no drive; own is /sdcard/Movies, camera is /sdcard/DCIM
    static final List<android.graphics.Bitmap> handed = Collections.synchronizedList(new ArrayList<>());   // photos given to the home screen
    static boolean refuse, wifiSwitch = true, mayRead = true, asksAgain;
    static NetworkCapabilities wifi;   // null: not on a Wi-Fi
    static long since = 3_600_000;     // the projector was started an hour ago
    // The time from the internet, or 0 when there was no internet since the start.
    static final long EVENING = new GregorianCalendar(2026, Calendar.DECEMBER, 24, 19, 30).getTimeInMillis();
    static long internetTime = EVENING;
    /**
     * Holds the thread that opens photos, so that a key can come exactly while one is being opened.
     * Without it, it is chance if the photo is still opened after the key.
     */
    static class Door {
        private boolean shut, waiting;
        synchronized void shut() { shut = true; waiting = false; }
        synchronized void pass() {
            waiting = true;
            notifyAll();
            try { while (shut) wait(); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        }
        synchronized void someoneWaits() throws Exception {
            for (long end = System.currentTimeMillis() + 10_000; !waiting; wait(100)) {
                if (System.currentTimeMillis() > end) throw new AssertionError("no photo is being opened");
            }
        }
        synchronized void open() { shut = false; notifyAll(); }
    }
    static final Door door = new Door();
    static volatile int tooLarge;      // photos handed over that are larger than the screen
    static String hours = "12";        // the projector's own clock setting, null: never set
    static Runnable burnt;             // the timer for the end of the fireplace, and for each step of its fading
    static long burntIn;
    static long lookAt = -1;           // when the home screen will look after Tailscale again, by "now", or -1
    static Runnable rest;              // the timer for the photo frame
    static int pulled, asked;    // pulled: searches that end with the drive pulled out
    static ConnectivityManager.NetworkCallback cb, vpnCb;
    static int n;

    static class Apps extends com.android.layoutlib.bridge.android.BridgePackageManager {
        Apps(Context c) { super(c); }
        @Override public Intent getLeanbackLaunchIntentForPackage(String p) {
            return missing.contains(p) ? null : new Intent(Intent.ACTION_MAIN).setClassName(p, p + ".Main");
        }
        @Override public android.content.pm.ProviderInfo resolveContentProvider(String name, int f) {
            if (messages == null || messages.owner == null || !name.equals("ca.grandroid.sharing")) return null;
            var p = new android.content.pm.ProviderInfo();
            p.packageName = messages.owner;
            return p;
        }
        @Override public int checkSignatures(String a, String b) {
            eq("ca.grandroid.hy300.home", a); eq("ca.grandroid.sharing", b);
            return messages.ours ? PackageManager.SIGNATURE_MATCH : PackageManager.SIGNATURE_NO_MATCH;
        }
        @Override public Intent getLaunchIntentForPackage(String p) { return getLeanbackLaunchIntentForPackage(p); }
        @Override public ActivityInfo getReceiverInfo(android.content.ComponentName c, int f) throws NameNotFoundException {
            if (missing.contains(c.getPackageName())) throw new NameNotFoundException();
            return new ActivityInfo();
        }
        @Override public android.content.pm.ApplicationInfo getApplicationInfo(String p, int f) throws NameNotFoundException {
            if (missing.contains(p)) throw new NameNotFoundException();
            return new android.content.pm.ApplicationInfo();
        }
        @Override public List<ResolveInfo> queryBroadcastReceivers(Intent i, int f) {
            if (!HelpJob.KEEP.equals(i.getAction()) || missing.contains(i.getPackage())) return List.of();
            ResolveInfo r = new ResolveInfo();
            r.activityInfo = new ActivityInfo();
            r.activityInfo.packageName = i.getPackage();
            r.activityInfo.name = "io.github.jqssun.airplay.KeepReceiver";
            return List.of(r);
        }
        @Override public ResolveInfo resolveActivity(Intent i, int f) {
            if (i.getComponent() == null) {                   // who answers this action?
                if (Intent.ACTION_VIEW.equals(i.getAction()) && i.getPackage() != null) return missing.contains(i.getPackage()) ? null : new ResolveInfo();
                if (!android.provider.Settings.ACTION_BLUETOOTH_SETTINGS.equals(i.getAction()) || missing.contains("com.android.tv.settings")) return null;
                ResolveInfo a = new ResolveInfo();
                a.activityInfo = new ActivityInfo();
                a.activityInfo.packageName = "com.android.tv.settings";
                a.activityInfo.name = "com.android.tv.settings.Bluetooth";
                return a;
            }
            if (missing.contains(i.getComponent().getPackageName())) return null;
            ResolveInfo r = new ResolveInfo();
            r.activityInfo = new ActivityInfo();
            r.activityInfo.exported = true;
            return r;
        }
    }
    static class Net extends ConnectivityManager {
        Net() { super(null, null); }
        @Override public Network[] getAllNetworks() {
            List<Network> l = new ArrayList<>();
            if (wifi != null) l.add(new Network(1));
            if (vpn) l.add(new Network(9));
            return l.toArray(new Network[0]);
        }
        @Override public NetworkCapabilities getNetworkCapabilities(Network x) {
            // As Android describes a VPN over a Wi-Fi: both, and checked.
            return x.equals(new Network(9)) ? net(GOOD).addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) : wifi;
        }
        @Override public void registerNetworkCallback(NetworkRequest r, NetworkCallback c, Handler h) {
            if (r.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                eq(false, r.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN));   // else no VPN is ever reported
                vpnCb = c;
            } else cb = c;
        }
        @Override public void unregisterNetworkCallback(NetworkCallback c) { if (c == vpnCb) vpnCb = null; else cb = null; }
    }
    /** A Wi-Fi as Android describes it. what: its capability number, or -1 for "not checked yet". */
    static NetworkCapabilities net(int what) {
        NetworkCapabilities c = new NetworkCapabilities().addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
        return what < 0 ? c : c.addCapability(what);
    }
    static final int GOOD = NetworkCapabilities.NET_CAPABILITY_VALIDATED,
            LOGIN = NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL, NEW = -1;

    static boolean vpn, mayKeep;
    static Boolean bt = false;         // Bluetooth is on; null: this projector has none
    static Runnable waited;            // the timer that ends "Connecting"
    static final List<Intent> sent = new ArrayList<>();
    static int scheduled;
    static final List<android.app.job.JobInfo> jobs = new ArrayList<>();
    static final Map<String, Object> kept = new HashMap<>();   // the app's small settings file

    static class Jobs extends android.app.job.JobScheduler {
        @Override public int schedule(android.app.job.JobInfo j) { jobs.removeIf(x -> x.getId() == j.getId()); jobs.add(j); scheduled++; return RESULT_SUCCESS; }
        @Override public int enqueue(android.app.job.JobInfo j, android.app.job.JobWorkItem w) { return RESULT_FAILURE; }
        @Override public int scheduleAsPackage(android.app.job.JobInfo j, String p, int u, String t) { return RESULT_FAILURE; }
        @Override public void cancel(int id) { }
        @Override public void cancelAll() { }
        @Override public List<android.app.job.JobInfo> getAllPendingJobs() { return jobs; }
        @Override public android.app.job.JobInfo getPendingJob(int id) {
            for (var j : jobs) if (j.getId() == id) return j;
            return null;
        }
    }
    static android.content.SharedPreferences settings() {
        ClassLoader l = HomeScreenTest.class.getClassLoader();
        Object editor = java.lang.reflect.Proxy.newProxyInstance(l,
                new Class<?>[] {android.content.SharedPreferences.Editor.class}, (p, m, v) -> {
                    if (m.getName().startsWith("put")) { kept.put((String) v[0], v[1]); return p; }
                    if (m.getName().equals("apply")) return null;
                    throw new UnsupportedOperationException(m.getName());
                });
        return (android.content.SharedPreferences) java.lang.reflect.Proxy.newProxyInstance(l,
                new Class<?>[] {android.content.SharedPreferences.class}, (p, m, v) ->
                        m.getName().equals("edit") ? editor : kept.getOrDefault((String) v[0], v[1]));
    }

    static class Disks extends StorageManager {
        Disks(Context c) throws Exception { super(c, null); }
        @Override public List<StorageVolume> getStorageVolumes() {
            return stick == null ? List.of() : List.of(new StorageVolume("usb", stick, stick, "USB", false, true,
                    false, false, false, 0, UserHandle.OWNER, null, "1234-ABCD", "mounted"));
        }
    }

    static String playlist, town, answer;   // what the owner has set; and what the weather service says, or null
    static List<Devices.One> linked = List.of();   // what is paired
    static int askedBattery;
    static int askedWeather;
    static String called;                   // the name of the projector
    static boolean walls;              // photos are hung in the frame of the home screen
    static int unread, askedUnread;
    static boolean ownThread, listens;
    static Runnable noAnswer;          // the timer that gives up on the number of messages
    static Messages messages;          // null: "unread" is the answer
    interface Answer { Object get() throws Exception; }
    /** The Messages app as Android hands it over. Only what is asked for is there; everything else fails the test. */
    static class Messages extends android.content.ContentResolver {
        boolean ours = true, starts = true;
        String owner = HomeActivity.SHARING;                  // whose provider it is, or null: that app is too old to have one
        Answer answer;
        int held, got;
        final android.content.IContentProvider there = (android.content.IContentProvider) java.lang.reflect.Proxy.newProxyInstance(
                HomeScreenTest.class.getClassLoader(), new Class<?>[] {android.content.IContentProvider.class}, (p, m, v) -> {
                    if (m.getName().equals("hashCode")) return 1;
                    if (m.getName().equals("equals")) return p == v[0];
                    if (m.getName().equals("asBinder")) return new android.os.Binder();
                    if (!m.getName().equals("query")) throw new AssertionError(m.getName());
                    eq(true, Arrays.asList(v).contains(android.net.Uri.parse("content://ca.grandroid.sharing/new")));
                    return answer.get();
                });
        Messages(Context c) { super(c); }
        @Override protected android.content.IContentProvider acquireUnstableProvider(Context c, String name) {
            eq("ca.grandroid.sharing", name); got++;
            if (!starts) return null;
            held++;
            return there;
        }
        @Override public boolean releaseUnstableProvider(android.content.IContentProvider p) { held--; return true; }
        // With a "stable" one Android closes this app too when the other one crashes
        @Override protected android.content.IContentProvider acquireProvider(Context c, String name) { throw new AssertionError("stable"); }
        @Override public boolean releaseProvider(android.content.IContentProvider p) { throw new AssertionError("stable"); }
        @Override public void unstableProviderDied(android.content.IContentProvider p) { }
    }
    static android.database.MatrixCursor rows(String column, Object... values) {
        var c = new android.database.MatrixCursor(new String[] {"sender", column});
        for (Object v : values) c.addRow(new Object[] {"x", v});
        return c;
    }
    static long sceneIn = -1;          // when the next picture comes by itself
    static long seenIn = -1;           // when what is on the screen will count as seen
    static Runnable folder;            // the timer that looks into the family folder again
    static final List<Integer> volumes = new ArrayList<>();
    static final List<Flames> flames = new ArrayList<>();
    static final Set<String> broken = new HashSet<>(), silent = new HashSet<>();   // videos that report an error, or never play
    static boolean slowRead;           // pictures are read when the check says so
    static final List<Runnable> reads = new ArrayList<>();
    static boolean tells = true;                                                // the player says when its first picture is there
    static final List<Video> played = new ArrayList<>();
    static int open, mostOpen;
    /** A player as the fireplace sees it; there is no real one on the Mac. */
    static class Video implements FireView.Player {
        final File file;
        final Flames on;
        final long from;
        float volume;
        boolean closed, goes = true;
        FireView.News news;
        Video(Flames on, File f) { this.on = on; file = f; from = on.time + 80; played.add(this); mostOpen = Math.max(mostOpen, ++open); }
        @Override public void volume(float to) { eq(false, closed); volume = to; }
        @Override public long position() { eq(false, closed); return silent.contains(file.getName()) ? 0 : Math.max(0, on.time - from); }
        @Override public void go(boolean on) { eq(false, closed); goes = on; }
        @Override public void release() { eq(false, closed); closed = true; open--; }
    }
    /** The real fireplace with such players and with its own time. */
    static class Flames extends FireView {
        final Map<Runnable, Long> timers = new LinkedHashMap<>();
        final android.view.SurfaceHolder surface = (android.view.SurfaceHolder) java.lang.reflect.Proxy.newProxyInstance(
                HomeScreenTest.class.getClassLoader(), new Class<?>[] {android.view.SurfaceHolder.class}, (p, m, v) -> null);
        float level = 1;
        int stopped;
        long time;
        Flames(Context c, boolean once, Watcher w) { super(((Home) c).root.getContext(), once, w); flames.add(this); }
        @Override void level(float to) { level = to; super.level(to); }
        @Override void stop() { stopped++; super.stop(); eq(0, open); eq(0, timers.size()); }
        @Override void after(Runnable r, long ms) { eq(0, stopped); timers.remove(r); timers.put(r, time + ms); }
        @Override void cancel(Runnable r) { timers.remove(r); }
        @Override void away(Runnable r) { if (slowRead) reads.add(r); else r.run(); }
        @Override void back(Runnable r) { posted.add(r); }
        String name() { return hint() ? (String) getChildAt(3).getContentDescription() : null; }
        @Override Player player(File f, android.view.SurfaceHolder on, News news) throws java.io.IOException {
            eq(surface, on); eq(0, open);                     // the old one is closed first
            if (broken.contains(f.getName())) {
                if (f.getName().contains("2")) throw new java.io.IOException();   // some fail at once, others tell later
                after(news::failed, 50);
            } else if (tells && !silent.contains(f.getName())) after(news::shown, 100);
            Video v = new Video(this, f);
            v.news = news;
            return v;
        }
        /** Time goes on in steps, and what is due happens. */
        void pass(long ms) {
            for (long end = time + ms; ; ) {
                Runnable next = null;
                for (var t : timers.entrySet()) if (t.getValue() <= end && (next == null || t.getValue() < timers.get(next))) next = t.getKey();
                if (next == null) { time = end; return; }
                time = Math.max(time, timers.remove(next));
                next.run();
            }
        }
        float black() { View v = getChildAt(2); return v.getVisibility() == VISIBLE ? v.getAlpha() : 0; }
        boolean hint() { return getChildAt(3).getVisibility() == VISIBLE; }
    }

    /** The real activity; only its links to the rest of the system are replaced. */
    static class Home extends HomeActivity {
        FrameLayout root;
        Net net;
        Disks disks;
        PackageManager apps;
        @Override public void setContentView(View v) { root.removeAllViews(); root.addView(v); }
        @Override public android.content.res.Resources.Theme getTheme() { return root.getContext().getTheme(); }
        @Override public PackageManager getPackageManager() { return apps; }
        @Override public Object getSystemService(String s) {
            return s.equals(CONNECTIVITY_SERVICE) ? net : s.equals(STORAGE_SERVICE) ? disks
                    : s.equals(JOB_SCHEDULER_SERVICE) ? new Jobs() : super.getSystemService(s);
        }
        @Override public String getSystemServiceName(Class<?> c) {
            return c == ConnectivityManager.class ? CONNECTIVITY_SERVICE
                    : c == StorageManager.class ? STORAGE_SERVICE
                    : c == android.app.job.JobScheduler.class ? JOB_SCHEDULER_SERVICE : super.getSystemServiceName(c);
        }
        @Override public Intent registerReceiver(BroadcastReceiver r, IntentFilter f) { return null; }
        @Override public void unregisterReceiver(BroadcastReceiver r) { }
        @Override public android.content.SharedPreferences getSharedPreferences(String f, int m) { return settings(); }
        @Override public void sendBroadcast(Intent i) { sent.add(i); }
        @Override File movies() { return own; }
        @Override FireView fireView(boolean once, FireView.Watcher w) { return new Flames(this, once, w); }
        @Override File family() { return new File(own, "Family"); }
        @Override void away(Runnable r) { r.run(); }          // its result still comes later
        @Override String playlist() { return playlist; }
        @Override String setTown() { return town; }
        @Override String deviceName() { return called; }
        @Override String answer(String t) { eq(Weather.town(town), t); askedWeather++; return answer; }
        @Override void mounts(Runnable r) { if (walls) r.run(); }
        @Override java.io.InputStream asset(String name) throws java.io.IOException { 
            return new java.io.FileInputStream(new File(out, "../assets/" + name)); }
        @Override int unread() { askedUnread++; return messages == null ? unread : super.unread(); }
        @Override void counts(Runnable r) { if (ownThread) super.counts(r); else r.run(); }   // its result still comes later
        @Override void listen(boolean on) { listens = on; super.listen(on); }                // there is no Android here, so it is refused
        @Override public android.content.ContentResolver getContentResolver() { return messages == null ? super.getContentResolver() : messages; }
        @Override void seenIn(long ms) { seenIn = ms; }
        @Override void sceneIn(long ms) { sceneIn = ms; }
        @Override Boolean bluetooth() { return bt; }
        @Override List<Devices.One> paired(boolean b) { askedBattery += b ? 1 : 0; List<Devices.One> l = new ArrayList<>(); for (Devices.One o : linked) l.add(b ? o : new Devices.One(o.name, o.address, o.on, -1)); return l; }
        @Override void lookIn(long ms) { lookAt = ms < 0 ? -1 : now + ms; }
        @Override String clockSetting() { return hours; }
        @Override void volume(int to) { volumes.add(to); }
        @Override List<File> photoPlaces() { return List.of(own, camera); }
        @Override public int checkSelfPermission(String p) {
            if (p.equals(HelpJob.MAY_KEEP)) return mayKeep ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED;
            return mayRead ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED;
        }
        @Override public boolean shouldShowRequestPermissionRationale(String p) { return asksAgain; }
        @Override public String getPackageName() { return "ca.grandroid.hy300.home"; }
        @Override long sinceStart() { return since; }
        @Override long timeFromInternet() { return internetTime; }
        @Override boolean wifiSwitchedOn() { return wifiSwitch; }
        /** The real search. A pulled drive looks like this to the home screen: the other process is dead. */
        @Override android.os.Bundle askFinder(String what, String path, android.os.Bundle in) throws android.os.RemoteException {
            asked++;
            if (what.equals(Finder.PHOTO)) door.pass();
            if (pulled > 0) { pulled--; throw new android.os.DeadObjectException(); }
            android.os.Bundle b = new Finder().call(what, path, in);
            android.graphics.Bitmap p = b.getParcelable("photo");
            if (p != null) {   // on the projector this crosses to another process: a copy
                b.putParcelable("photo", p = p.copy(p.getConfig(), false));
                handed.add(p);
                if (p.getWidth() > 1280 || p.getHeight() > 720) tooLarge++;
            }
            return b;
        }
        @Override public void startActivity(Intent i) {
            if (refuse) throw new SecurityException("refused");
            opened.add(i);
        }
        void go(boolean start) throws Exception {
            if (start) { onStart(); onResume(); } else { onPause(); onStop(); }
        }
    }

    static void set(Class<?> c, Object o, String f, Object v) throws Exception {
        Field x = c.getDeclaredField(f);
        x.setAccessible(true);
        x.set(o, v);
    }

    static Object get(String f) throws Exception {
        Field x = HomeActivity.class.getDeclaredField(f);
        x.setAccessible(true);
        return x.get(home);
    }

    static Home home;
    static RenderSession s;
    static File out;

    interface Step { void run() throws Exception; }
    static void ui(Step r) throws Exception {
        Throwable[] bad = new Throwable[1];
        s.execute(() -> { try { r.run(); } catch (Throwable t) { bad[0] = t; } });
        if (bad[0] != null) throw new Exception(bad[0]);
        drain();
    }
    static void drain() { for (Runnable r; (r = posted.poll()) != null; ) { Runnable q = r; s.execute(q); } }

    static long keyAt = 1_000_000, between = 600;   // the time on the keys, and between two presses of key()
    static KeyEvent at(int action, int k) { return new KeyEvent(keyAt, keyAt, action, k, 0); }
    /** People press more slowly than twice in half a second, unless a check says otherwise. */
    static void key(int... codes) throws Exception {
        for (int c : codes) ui(() -> {
            keyAt += between;
            if (c == KeyEvent.KEYCODE_HOME) { home.onNewIntent(new Intent(Intent.ACTION_MAIN)); return; }
            home.dispatchKeyEvent(at(KeyEvent.ACTION_DOWN, c));
            home.dispatchKeyEvent(at(KeyEvent.ACTION_UP, c));
        });
    }

    /** Text of the highlighted button. Fails unless exactly one is highlighted. */
    static String lit() {
        List<String> on = new ArrayList<>();
        ViewGroup g = (ViewGroup) home.root.getChildAt(0);
        for (int i = 0; i < g.getChildCount(); i++) {
            if (g.getChildAt(i) instanceof Piece && g.getChildAt(i).isSelected()) {
                Piece p = (Piece) g.getChildAt(i);
                boolean row = List.of(Board.WIFI, Board.BLUETOOTH, Board.TAILSCALE).contains(p.id);
                on.add(row ? p.getContentDescription().toString() : p.getContentDescription().toString().replace('\n', ' '));
            }
            if (!(g.getChildAt(i) instanceof TextView)) continue;
            TextView t = (TextView) g.getChildAt(i);
            if (t.isFocusable() && t.getCurrentTextColor() == android.graphics.Color.WHITE) on.add(t.getText().toString());
        }
        if (on.size() != 1) throw new AssertionError("highlighted: " + on);
        return on.get(0).replaceAll("\uFFFC\\s+", "").split("\n")[0];
    }
    static String all() {
        StringBuilder b = new StringBuilder();
        ViewGroup g = (ViewGroup) home.root.getChildAt(0);
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v.getVisibility() != View.VISIBLE) continue;
            if (v instanceof TextView) b.append(((TextView) v).getText()).append('|');
            if (v instanceof Piece) b.append(v.getContentDescription()).append('|');
        }
        return b.toString();
    }
    static void eq(Object want, Object got) {
        n++;
        if (!Objects.equals(want, got)) throw new AssertionError("want " + want + ", got " + got);
    }
    static void has(String part) { n++; if (!all().contains(part)) throw new AssertionError("no \"" + part + "\" in " + all()); }
    static void shot(String name) throws Exception {
        n++;
        // Every text must fit in its box.
        ViewGroup g = (ViewGroup) home.root.getChildAt(0);
        // On a device the next frame does this; layoutlib has no frames between our key presses.
        s.execute(() -> {
            View top = g;
            for (; top.getParent() instanceof View; top = (View) top.getParent()) top.forceLayout();
            top.forceLayout();
            top.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
            top.layout(0, 0, 1280, 720);
        });
        Render.save(s, new File(out, name + ".png"));
        for (int i = 0; i < g.getChildCount(); i++) {
            if (!(g.getChildAt(i) instanceof TextView)) continue;
            TextView t = (TextView) g.getChildAt(i);
            if (g.getWidth() != 1280 || t.getWidth() == 0) throw new AssertionError("not laid out");
            if (t.getLayout() != null && t.getLayout().getHeight() > t.getHeight())
                throw new AssertionError("text does not fit: " + t.getText());
        }
    }
    static void search() throws Exception {
        long end = System.currentTimeMillis() + 5000;
        while (posted.isEmpty() && System.currentTimeMillis() < end) Thread.sleep(10);
        drain();
    }
    static Intent last() { return opened.isEmpty() ? null : opened.get(opened.size() - 1); }
    static void restart(int what) throws Exception { restart(net(what)); }
    static void restart(NetworkCapabilities on) throws Exception {
        wifi = on;
        ui(() -> home.go(false));
        ui(() -> home.go(true));
    }
    static void file(File dir, String path, int day) throws Exception {
        File f = new File(dir, path);
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), new byte[] {1});
        f.setLastModified(new GregorianCalendar(2026, Calendar.DECEMBER, day, 12, 0).getTimeInMillis());
    }

    public static void main(String[] a) {
        try { run(a); } catch (Throwable t) { t.printStackTrace(); System.exit(1); }
        System.exit(0);
    }

    static final int L = KeyEvent.KEYCODE_DPAD_LEFT, U = KeyEvent.KEYCODE_DPAD_UP, R = KeyEvent.KEYCODE_DPAD_RIGHT,
            D = KeyEvent.KEYCODE_DPAD_DOWN, OK = KeyEvent.KEYCODE_DPAD_CENTER, BACK = KeyEvent.KEYCODE_BACK,
            HOME = KeyEvent.KEYCODE_HOME;
    static final String MINE = Logic.MINE;

    static long now = 3_600_000;       // since the projector was started, for HelpJob

    /** Tailscale stopped: the home screen and its job ask it to connect, and nothing is seen of it. */
    static void help() throws Exception {
        eq(1, scheduled); eq(1, jobs.size());                                   // set once, though the home screen came back many times
        eq(900_000L, jobs.get(0).getIntervalMillis());
        android.net.NetworkRequest net = jobs.get(0).getRequiredNetwork();
        eq(false, net.hasCapability(GOOD));                   // a Wi-Fi without internet will do, for AirPlay
        eq(false, net.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN));
        jobs.set(0, new android.app.job.JobInfo.Builder(1, jobs.get(0).getService()).setPeriodic(900_000)
                .setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY).build());   // from 2.7
        restart(GOOD); eq(2, scheduled); eq(1, jobs.size()); eq(net, jobs.get(0).getRequiredNetwork());
        restart(GOOD); eq(2, scheduled);
        eq(false, jobs.get(0).isPersisted());
        eq("ca.grandroid.hy300.home/.HelpJob", jobs.get(0).getService().flattenToShortString());
        HelpJob.clock = () -> now;
        kept.clear(); sent.clear();
        missing.add(HelpJob.TAILSCALE);
        restart(GOOD); eq(0, sent.size()); eq(0, kept.size());   // not installed: nothing at all
        missing.remove(HelpJob.TAILSCALE);
        vpn = true; restart(GOOD); eq(0, sent.size());        // connected
        vpn = false; restart(null); eq(0, sent.size());       // no Wi-Fi
        restart(LOGIN); eq(0, sent.size());                   // a Wi-Fi that does not reach the internet
        key(HOME);
        int opens = opened.size();
        wifi = net(GOOD);
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(NEW)));
        eq(0, sent.size());                                   // joined, not checked yet
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD)));
        eq(1, sent.size());                                   // it works now
        eq("com.tailscale.ipn.CONNECT_VPN", sent.get(0).getAction());
        eq("com.tailscale.ipn/.IPNReceiver", sent.get(0).getComponent().flattenToShortString());
        eq(Intent.FLAG_INCLUDE_STOPPED_PACKAGES, sent.get(0).getFlags());
        eq(null, sent.get(0).getExtras());
        eq(1, kept.get("tries"));
        restart(GOOD); eq(1, sent.size());                    // back at once: too soon
        now += 60_000;
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD)));
        eq(1, sent.size());                                   // only the signal changed
        restart(GOOD); eq(2, sent.size());                    // came to the front

        // The job, with another app in front
        ui(() -> home.go(false));
        HelpJob job = new HelpJob();
        var attach = android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
        attach.setAccessible(true);
        attach.invoke(job, home);
        Step run = () -> eq(false, job.onStartJob(null));     // finished at once: nothing is kept awake
        for (int i = 3; i <= 5; i++) { now += 60_000; ui(run); eq(i, sent.size()); }
        eq(5, kept.get("tries"));
        now += 60_000; ui(run); eq(5, sent.size());             // five in a row did not help
        now += 14 * 60_000; ui(run); eq(6, sent.size());
        vpn = true; ui(run); eq(6, sent.size()); eq(0, kept.get("tries"));   // it is back
        vpn = false; now += 60_000; ui(run); eq(7, sent.size()); eq(1, kept.get("tries"));
        kept.put("tries", 5); now -= 5_000; ui(run);        // the time went back
        eq(8, sent.size()); eq(1, kept.get("tries"));
        kept.put("tries", 5); kept.put("start", 77); ui(run); // the projector was started again since
        eq(9, sent.size()); eq(1, kept.get("tries"));
        ui(() -> home.go(true)); key(HOME);
        eq(opens, opened.size());                             // no screen was opened
        has("YouTube"); has("Tailscale\nOff");                // asked, but not connected yet: no third word
    }

    /** Is this row red? */
    static boolean warns(String name) {
        for (String id : List.of(Board.WIFI, Board.BLUETOOTH, Board.TAILSCALE)) {
            Piece p = ui().piece(id);
            if (p.getContentDescription().toString().startsWith(name + "\n")) return p.red();
        }
        throw new AssertionError("no button " + name);
    }

    /** Its button: On or Off as Android says, also when that changes while the home screen is up. */
    static void tailscale() throws Exception {
        Network net = new Network(9);
        for (File d : new File[] {own, camera}) for (File f : d.listFiles()) f.delete();
        file(own, "Fireplace.mp4", 27);
        missing.add(HelpJob.TAILSCALE);
        vpn = false; restart(GOOD); to(Board.TAILSCALE); key(OK); has("Tailscale is not installed"); key(OK); eq("Tailscale", lit());
        missing.remove(HelpJob.TAILSCALE);
        vpn = true; restart(GOOD); has("Tailscale\nOn|"); eq(false, warns("Tailscale"));

        // It goes off and on by itself, without a key, and the highlight stays. Off is not an alarm
        to(Board.GAMES);
        ui(() -> { vpn = false; vpnCb.onLost(net); });
        has("Tailscale\nOff|"); eq(false, warns("Tailscale")); eq("Games", lit());
        ui(() -> vpnCb.onLost(net)); has("Tailscale\nOff|");
        NetworkCapabilities up = home.net.getNetworkCapabilities(net);
        ui(() -> { vpn = true; vpnCb.onAvailable(net); vpnCb.onCapabilitiesChanged(net, up); });
        has("Tailscale\nOn|"); eq("Games", lit());
        // A new one comes before the old one goes: still on
        ui(() -> { vpnCb.onCapabilitiesChanged(new Network(10), up); vpnCb.onLost(net); });
        has("Tailscale\nOn|");
        ui(() -> vpnCb.onLost(new Network(10))); has("Tailscale\nOff|");
        // The Wi-Fi goes and Tailscale with it, while another page is up
        restart(GOOD); has("Tailscale\nOn|");
        to(Board.AIR); key(OK); has("Use the same Wi-Fi");
        ui(() -> { vpn = false; vpnCb.onLost(net); }); has("Use the same Wi-Fi");
        key(BACK); has("Tailscale\nOff|"); eq("AirPlay", lit());

        // The arrows, with the remote: the whole of both pages
        key(HOME); eq("YouTube", lit());
        key(L, D); eq("YouTube", lit()); key(R); eq("Games", lit()); key(R); eq("Fireplace", lit());
        key(R, D); eq("Fireplace", lit()); key(L); eq("Games", lit());
        key(U); eq("My photos", lit()); key(U, L); eq("My photos", lit()); key(D); eq("Games", lit());   // back to where it was
        key(L, U, D); eq("YouTube", lit());
        key(U, R); eq("Tailscale", lit()); key(R); eq("Tailscale", lit()); key(U); eq("Bluetooth", lit()); key(U); eq("Wi-Fi", lit());
        key(U, R); eq("Wi-Fi", lit()); key(D, D, D); eq("AirPlay", lit()); key(D); eq("Fireplace", lit());
        key(U); eq("More", lit()); key(R); eq("More", lit()); key(L); eq("AirPlay", lit()); key(R, U); eq("Tailscale", lit()); key(D, R, D); eq("Fireplace", lit());
        key(U, L, L); eq("My photos", lit()); key(D); eq("YouTube", lit());
        for (int i = 0; i < 3; i++) { key(U, R); eq("Tailscale", lit()); for (int k = 0; k < i; k++) key(U); key(L); eq("My photos", lit()); key(D); eq("YouTube", lit()); }
        to(Board.MINE); eq(MINE, lit()); key(R); eq("AirPlay", lit()); key(R); eq("HDMI", lit()); key(R); eq("HDMI", lit());
        key(D); eq("Party", lit()); key(D, R); eq("Party", lit()); key(L); eq("Settings", lit()); key(L); eq("Picture", lit());
        key(L, D); eq("Picture", lit()); key(U); eq(MINE, lit()); key(U); eq("Home", lit()); key(L, U, R); eq("Home", lit());
        key(D); eq(MINE, lit()); key(R, R, U); eq("Home", lit());
        key(OK); eq("YouTube", lit()); eq(false, get("more"));
        to(Board.PICTURE); key(BACK); eq("More", lit()); eq(false, get("more")); key(BACK); eq("More", lit());   // Back from More, and then nothing
        key(OK, D, HOME); eq("YouTube", lit());
        to(Board.TAILSCALE);

        // OK opens the app. Turned off there: back here it says so and is asked to connect again
        now += 3_600_000; HelpJob.clock = () -> now; kept.clear(); sent.clear();
        vpn = true; restart(GOOD); eq(0, sent.size()); eq("Tailscale", lit());
        int opens = opened.size();
        key(OK); eq(opens + 1, opened.size());
        eq("com.tailscale.ipn/.Main", last().getComponent().flattenToShortString());
        vpn = false; restart(GOOD);
        has("Tailscale\nOff|"); eq("Tailscale", lit());
        eq(1, sent.size()); eq("com.tailscale.ipn.CONNECT_VPN", sent.get(0).getAction());
        ui(() -> { vpn = true; vpnCb.onCapabilitiesChanged(net, up); });
        has("Tailscale\nOn|"); eq(1, sent.size());
        vpn = true; restart(GOOD); key(HOME);
        bluetooth();
        wifiButton();
        games();
        new File(own, "Fireplace.mp4").delete();
        vpn = false; restart(GOOD); key(HOME);
    }

    /** The games app, and a game controller such as a Wii Remote. */
    static void games() throws Exception {
        final int A = KeyEvent.KEYCODE_BUTTON_A, B = KeyEvent.KEYCODE_BUTTON_B, MODE = KeyEvent.KEYCODE_BUTTON_MODE;
        missing.add(HomeActivity.GAMES); to(Board.GAMES); key(OK); has("Games is not installed"); key(OK); eq("Games", lit());
        missing.remove(HomeActivity.GAMES);
        int opens = opened.size();
        key(OK); eq(opens + 1, opened.size());
        eq("ca.grandroid.lean/.Main", last().getComponent().flattenToShortString());
        restart(GOOD); eq("Games", lit());
        to(Board.AIR); eq("AirPlay", lit());

        // A is OK, B is Back, Home is Home
        key(A); has("Use the same Wi-Fi"); key(B); eq("AirPlay", lit());
        key(A); has("Use the same Wi-Fi"); key(MODE); eq("YouTube", lit());
        key(R); eq("Games", lit()); key(B); eq("Games", lit());  // Back does nothing on the home screen
        key(MODE); eq("YouTube", lit());
        key(R, A); eq(opens + 2, opened.size()); eq("ca.grandroid.lean", last().getComponent().getPackageName());
        key(R, A); eq(true, burning()); key(B); eq(false, burning()); eq("Fireplace", lit());
        key(A); eq(true, burning()); key(A); eq(false, burning());
        key(A); eq(true, burning()); key(MODE); eq(false, burning()); eq("YouTube", lit());
        // Back in the photos goes to the list, and from there home
        Pictures.jpeg(new File(own, "Photo.jpg"), Pictures.scene(800, 600), 1);
        to(Board.MINE); key(A); search(); has("Play photos"); key(A); opened(); eq(HomeActivity.SHOW, get("screen"));
        key(B); eq(HomeActivity.VIDEOS, get("screen")); search(); key(B); eq(MINE, lit());
        // Let go here but pressed in another app, or taken away by Android: nothing
        key(OK); search(); has("Play photos");
        for (int k : new int[] {B, MODE}) {
            ui(() -> home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, k))); has("Play photos");
            ui(() -> { home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, k));
                       home.dispatchKeyEvent(KeyEvent.changeFlags(new KeyEvent(KeyEvent.ACTION_UP, k), KeyEvent.FLAG_CANCELED)); });
            has("Play photos");
        }
        key(MODE);

        // Every key of it counts as someone there, and the first one only ends the photo frame
        final long m = 60_000;
        for (int k : new int[] {A, B, MODE, L, U}) {
            key(HOME); since += 9 * m;
            key(R, B); eq("Games", lit()); since += 9 * m; restNow(); eq(false, frame());
            since += m; restNow(); eq(true, frame());
            opens = opened.size();
            key(k); eq(false, frame()); eq("Games", lit()); eq(opens, opened.size());
            since += 10 * m - 1; restNow(); eq(false, frame());
        }
        new File(own, "Photo.jpg").delete();
    }

    static void bluetooth() throws Exception {
        java.util.function.IntConsumer says = state -> {
            try {
                ui(() -> ((BroadcastReceiver) get("bluetooth")).onReceive(home, new Intent(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
                        .putExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, state)));
            } catch (Exception e) { throw new IllegalStateException(e); }
        };
        has("Bluetooth\nOff|"); eq(false, warns("Bluetooth"));   // off is normal
        key(R);
        says.accept(11); has("Bluetooth\nOff|");              // being switched on
        says.accept(12); has("Bluetooth\nOn|"); eq("Games", lit());
        says.accept(13); has("Bluetooth\nOff|");
        bt = true; restart(GOOD); has("Bluetooth\nOn|"); eq("Games", lit());
        to(Board.BLUETOOTH);
        key(OK); eq("Home", lit()); key(R, OK); eq("com.htc.htcsettings/com.htc.activity.BluetoothSettingActivity", last().getComponent().flattenToShortString());
        eq(true, (last().getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0);
        bt = false; restart(GOOD); has("Bluetooth is off."); eq("Turn it on", lit()); key(L, OK); has("Bluetooth\nOff|");   // switched off there
        // Behind another page it only remembers
        to(Board.AIR); key(OK); says.accept(12); has("Use the same Wi-Fi"); key(BACK); has("Bluetooth\nOn|");
        says.accept(10);
        missing.add("com.htc.htcsettings"); restart(GOOD); to(Board.BLUETOOTH); key(OK, R, OK);
        eq("com.android.tv.settings/.Bluetooth", last().getComponent().flattenToShortString());   // Android's own page
        missing.add("com.android.tv.settings"); restart(GOOD); key(OK); has("That did not open"); key(OK); eq("Bluetooth", lit().split(" ")[0]);   // no page
        missing.remove("com.htc.htcsettings"); missing.remove("com.android.tv.settings");
        bt = null; restart(GOOD); has("Bluetooth\nOff|");     // no Bluetooth at all
        bt = true; restart(GOOD); key(HOME); devices();
        bt = false; restart(GOOD); key(HOME);
    }

    static void changed() throws Exception { ui(() -> ((BroadcastReceiver) get("bluetooth")).onReceive(home, new Intent(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED))); }

    /** How many are connected, and the page that says which. */
    static void devices() throws Exception {
        Devices.One white = new Devices.One("Wii Remote White 1", "a", true, 78), off = new Devices.One("Wii Remote White 1", "a", false, -1),
                board = new Devices.One("Balance board", "b", false, -1), pedal = new Devices.One("PageFlip Firefly", "c", true, 9), speaker = new Devices.One("A speaker with a very long name for the kitchen table", "d", true, -1);
        askedBattery = 0; linked = List.of(off, board); changed(); has("Bluetooth\nOn|"); eq(0, askedBattery);
        to(Board.BLUETOOTH); key(OK); eq(HomeActivity.DEVICES, get("screen")); has("Balance board|Off. Press its front button|"); has("Wii Remote White 1|Off. Press A on it|"); eq("Home", lit()); shot("devices-1-off");
        // It comes while the page is up, and the chosen button stays; only the page asks for the battery
        key(R); eq("Add a device", lit()); key(U, D, R); eq("Add a device", lit());
        linked = List.of(board, white); changed(); has("Wii Remote White 1|Battery 78%|"); eq("Add a device", lit()); eq(true, askedBattery > 0); shot("devices-2-on");
        key(BACK); eq(HomeActivity.HOME, get("screen")); eq(Board.BLUETOOTH, get("homeId")); has("Bluetooth\n1 connected|"); shot("devices-3-home-chosen");
        int asked = askedBattery; minute(); changed(); eq(asked, askedBattery);
        linked = List.of(board, white, pedal, speaker, new Devices.One("Keyboard", "e", false, -1), new Devices.One("Phone", "f", false, -1)); changed(); has("Bluetooth\n3 connected|"); key(HOME); shot("devices-4-home");
        walk(Board.BLUETOOTH); key(OK); has("Low battery, 9%"); has("|and 1 more|"); has("|Connected|"); shot("devices-5-many");
        ui(() -> home.go(false)); ui(() -> home.go(true)); eq(HomeActivity.DEVICES, get("screen")); has("Low battery, 9%");
        key(OK); eq(HomeActivity.HOME, get("screen"));
        linked = List.of(); changed(); has("Bluetooth\nOn|"); walk(Board.BLUETOOTH); key(OK); has("Nothing is paired yet."); shot("devices-6-none"); key(BACK);
    }

    static void wifiButton() throws Exception {
        String wifiPage = "com.htc.htcsettings/com.htc.activity.WIFIActivity";
        has("Wi-Fi\nOn|"); eq(false, warns("Wi-Fi"));
        to(Board.WIFI); key(OK); eq(wifiPage, last().getComponent().flattenToShortString());
        key(HOME, R);
        // The internet goes away, the Wi-Fi stays: said at once
        since += 60_000;
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD)));
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(NEW)));
        has("Wi-Fi\nNo internet|"); eq(true, warns("Wi-Fi")); eq("Games", lit());
        has("My photos|"); key(HOME); eq("YouTube", lit());   // red, but not in the way: another Wi-Fi may not be better
        restart(NEW); has("Wi-Fi\nNo internet|");             // the same after another app
        to(Board.AIR); key(OK); has("Use the same Wi-Fi"); key(BACK, HOME);   // AirPlay does not need it
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD))); has("Wi-Fi\nOn|");
        // It has just joined: Android gets 15 seconds to check before anything is said
        ui(() -> cb.onLost(new Network(1))); has("Wi-Fi\nOff|"); eq(true, warns("Wi-Fi")); eq("YouTube", lit());
        key(HOME); eq("Wi-Fi", lit()); has("Connect to Wi-Fi|");
        ui(() -> cb.onCapabilitiesChanged(new Network(2), net(NEW))); key(HOME);
        has("Wi-Fi\nConnecting|"); eq(false, warns("Wi-Fi")); eq("YouTube", lit());
        to(Board.AIR); key(OK); has("Use the same Wi-Fi"); key(BACK, HOME);
        since += 14_999; ui(waited::run); has("Wi-Fi\nConnecting|");
        since += 1; ui(waited::run); has("Wi-Fi\nNo internet|");
        ui(() -> cb.onCapabilitiesChanged(new Network(2), net(GOOD))); has("Wi-Fi\nOn|");
        // With a login page this button leads to Android's own list, from where another Wi-Fi can be picked
        restart(LOGIN); key(HOME); has("Wi-Fi\nNo internet|"); eq(true, warns("Wi-Fi")); eq("Wi-Fi", lit()); has("Log in to Wi-Fi|"); key(OK);
        eq("com.android.tv.settings/.connectivity.NetworkActivity", last().getComponent().flattenToShortString());
        missing.add("com.android.tv.settings"); restart(LOGIN); key(OK); eq(wifiPage, last().getComponent().flattenToShortString());
        missing.remove("com.android.tv.settings");
        restart(GOOD); key(HOME);
    }

    /** Time passes with no key pressed: every waiting look comes when it is due. */
    static void pass(long ms) throws Exception {
        for (long end = now + ms; ; ) {
            if (lookAt < 0 || lookAt > end) { now = end; return; }
            now = Math.max(now, lookAt); lookAt = -1;
            ui(((Runnable) get("lookAgain"))::run);
        }
    }

    /** Tailscale goes down while this app is up: it is asked as soon as Help allows, without a key. */
    static void lookAgain() throws Exception {
        final long m = 60_000;
        Network net = new Network(9);
        HelpJob.clock = () -> now;
        now += 100 * m; kept.clear(); sent.clear();
        file(own, "Fireplace.mp4", 27);
        vpn = false; restart(GOOD); key(HOME); eq(1, sent.size()); eq(now + m, lookAt);
        vpn = true; NetworkCapabilities up = home.net.getNetworkCapabilities(net);
        Step on = () -> { vpn = true; vpnCb.onCapabilitiesChanged(net, up); }, off = () -> { vpn = false; vpnCb.onLost(net); };
        ui(on); eq(-1L, lookAt); eq(0, kept.get("tries"));    // connected: nothing waits

        // Off within the minute: asked when the minute is over
        pass(20_000); ui(off); has("Tailscale\nOff|"); eq(1, sent.size()); eq(now + 40_000, lookAt);
        pass(39_999); eq(1, sent.size());
        pass(1); eq(2, sent.size()); eq("com.tailscale.ipn.CONNECT_VPN", sent.get(1).getAction());
        ui(on); eq(-1L, lookAt); has("Tailscale\nOn|");
        // The same in the Tailscale app: turned off there, and back here at once
        ui(() -> home.go(false)); vpn = false; ui(() -> home.go(true));
        eq(2, sent.size()); eq(now + m, lookAt); pass(m); eq(3, sent.size());
        ui(on);

        // Off when it may be asked already: at once, also when Android still lists the old VPN
        pass(5 * m); eq(3, sent.size());
        ui(() -> vpnCb.onLost(net)); eq(now, lookAt); pass(0); eq(4, sent.size());
        ui(on);

        // It never connects: five a minute apart, then every 15 minutes
        pass(5 * m); sent.clear(); ui(off);
        pass(0); eq(1, sent.size());
        pass(4 * m); eq(5, sent.size()); eq(now + 15 * m, lookAt);
        pass(15 * m - 1); eq(5, sent.size()); pass(1); eq(6, sent.size());
        pass(120 * m); eq(14, sent.size());

        // Over the photo frame and the fireplace, which stay up
        ui(on); pass(20 * m); sent.clear();
        Pictures.jpeg(new File(own, "Photo.jpg"), Pictures.scene(800, 600), 1);
        key(HOME); since += 10 * m; restNow(); eq(true, frame());
        ui(off); pass(0); eq(1, sent.size()); pass(m); eq(2, sent.size()); eq(true, frame());
        ui(on); eq(true, frame());
        to(Board.FIREPLACE); key(OK); eq(true, burning());
        ui(off); pass(m); eq(3, sent.size()); eq(true, burning());
        ui(on); eq(true, burning()); key(BACK);
        new File(own, "Photo.jpg").delete();

        // Without internet it only looks once a minute, and asks when there is one
        ui(off); wifi = null;
        ui(() -> { cb.onCapabilitiesChanged(new Network(1), net(GOOD)); cb.onLost(new Network(1)); });
        pass(20 * m); eq(3, sent.size()); eq(true, lookAt > now && lookAt <= now + m);
        wifi = net(GOOD); ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD)));
        eq(4, sent.size()); eq(now + m, lookAt);

        // Another app is in front: nothing waits, and a late one does nothing
        ui(() -> home.go(false)); eq(-1L, lookAt);
        now += 10 * m; ui(((Runnable) get("lookAgain"))::run); eq(4, sent.size()); eq(-1L, lookAt);
        // Not installed
        missing.add(HelpJob.TAILSCALE); ui(() -> home.go(true)); eq(-1L, lookAt);
        ui(on); ui(off); eq(-1L, lookAt); eq(4, sent.size());
        missing.remove(HelpJob.TAILSCALE);
        new File(own, "Fireplace.mp4").delete();
        restart(GOOD); key(HOME);
    }

    /** How to use AirPlay. The AirPlay app itself is never opened: OK there would press its Stop button. */
    static void airplayPage() throws Exception {
        int opens = opened.size();
        String steps = "AirPlay|1|Use the same Wi-Fi as the projector|2|On the iPhone or iPad,\nswipe down from the top right corner"
                + "|3|Tap Screen Mirroring, then Projector|To stop, tap Screen Mirroring again.|";
        later.clear();
        key(OK); eq(steps, all()); eq(true, awake()); eq(1, later.size());
        shot("21-airplay");
        key(OK, OK, U, D, L, R); eq(steps, all());            // nothing to press
        eq(opens, opened.size());
        key(BACK); eq("AirPlay", lit()); eq(false, awake());
        // The Wi-Fi goes and comes while the page is up
        later.clear();
        key(OK);
        ui(() -> { cb.onCapabilitiesChanged(new Network(1), net(GOOD)); cb.onLost(new Network(1)); });
        has("Connect to Wi-Fi first"); eq("Open Wi-Fi", lit()); eq(true, awake());
        shot("22-airplay-no-wifi");
        key(U, D, L, R); eq("Open Wi-Fi", lit());
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD)));
        eq(steps, all()); eq(true, awake());
        eq(1, later.size());                                  // still the same five minutes
        ui(later.remove(0)::run); eq(false, awake()); eq(steps, all());
        ui(() -> { cb.onLost(new Network(1)); cb.onCapabilitiesChanged(new Network(1), net(GOOD)); });
        eq(steps, all()); eq(false, awake());                 // and they stay over
        // Without Wi-Fi: its button opens the Wi-Fi page, and coming back connected shows the steps
        restart(null); has("Connect to Wi-Fi first");
        key(OK); eq(opens + 1, opened.size());
        eq("com.htc.htcsettings/com.htc.activity.WIFIActivity", last().getComponent().flattenToShortString());
        ui(() -> home.go(false)); eq(false, awake());         // another app is in front
        restart(GOOD); eq(steps, all()); eq(true, awake());
        key(BACK); eq("AirPlay", lit());
        key(OK, HOME); eq("YouTube", lit()); eq(false, awake());
        to(Board.AIRPLAY); key(OK); eq(steps, all()); key(BACK); eq("AirPlay", lit()); eq(true, get("more"));   // and from More
        for (Intent i : opened) eq(false, i.getComponent().getPackageName().contains("airplay"));
    }

    static boolean burning() throws Exception {
        boolean b = (int) get("screen") == HomeActivity.FIRE;
        Flames f = flames.get(flames.size() - 1);
        eq(b, f.stopped == 0);                                // never playing on behind another page
        eq(b, f.getParent() != null);
        eq(b, awake());
        return b;
    }
    /** The timer for its end fires once. */
    static void burnt() throws Exception { Runnable r = burnt; burnt = null; ui(r::run); }

    static Flames flames() { return flames.get(flames.size() - 1); }
    static void later(long ms) throws Exception { ui(() -> flames().pass(ms)); }
    /** Android has made the surface; a second later the fire burns. */
    static void lights() throws Exception { ui(() -> { flames().surfaceCreated(flames().surface); flames().pass(1000); }); }
    /** The one that is seen and heard in full. */
    static String burns() {
        Video v = played.get(played.size() - 1);
        eq(1, open); eq(false, v.closed); eq(1f, v.volume); eq(0f, flames().black());
        return v.file.getName();
    }

    /** Several fires. */
    static void fires() throws Exception {
        for (int i : new int[] {3, 1, 4, 2}) file(own, "Fireplace " + i + ".mp4", 20 + i);
        file(own, "Garden.mp4", 9);
        kept.remove("fire"); played.clear(); mostOpen = 0;
        restart(GOOD); to(Board.MINE); key(OK); search(); eq("Garden", lit()); has("1 of 1");   // none is in the list
        new File(own, "Garden.mp4").delete();
        to(Board.FIREPLACE);
        key(OK); eq(true, flames().hint()); eq(1f, flames().black());   // black, not white, until there is a picture
        lights(); eq("Fireplace 1.mp4", burns()); eq("Fireplace 1.mp4", kept.get("fire"));
        later(2_999); eq(true, flames().hint()); later(2); eq(false, flames().hint());   // four seconds in all

        // Right, and round in a circle; left. Calm: down, black, up
        key(R); eq(true, flames().hint());
        float before = 0;
        for (int i = 0; i < 9; i++) { later(i == 0 ? 0 : 30); eq(true, flames().black() > before); before = flames().black(); eq(1, played.size()); }
        eq(true, Math.abs(played.get(0).volume - (1 - before)) < 0.001);   // the sound goes with the picture
        later(30); eq(1f, flames().black()); eq(2, played.size()); eq(true, played.get(0).closed);
        later(90); eq(1f, flames().black());                  // no picture yet
        later(100); eq(true, flames().black() < 1 && flames().black() > 0);
        later(600); eq("Fireplace 2.mp4", burns());
        later(3_100); eq(false, flames().hint());
        key(R); later(1000); eq("Fireplace 3.mp4", burns());
        key(R); later(1000); eq("Fireplace 4.mp4", burns());
        key(R); later(1000); eq("Fireplace 1.mp4", burns());
        key(L); later(1000); eq("Fireplace 4.mp4", burns()); eq("Fireplace 4.mp4", kept.get("fire"));
        eq("", all()); eq(true, burning());

        // Held down it goes one step
        ui(() -> { for (int i = 0; i < 20; i++) home.dispatchKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, L, i));
                   home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, L)); });
        later(1000); eq("Fireplace 3.mp4", burns());

        // Quick presses: the last one counts, and only it is opened
        int n = played.size();
        key(R, R, R); later(1000); eq("Fireplace 2.mp4", burns()); eq(n + 1, played.size());
        key(R, L); later(1000); eq("Fireplace 2.mp4", burns()); eq(n + 1, played.size());   // there and back: it was not even closed
        key(R); later(150); key(R); later(1000); eq("Fireplace 4.mp4", burns()); eq(n + 2, played.size());
        key(R); later(150); key(L); later(1000); eq("Fireplace 4.mp4", burns()); eq(n + 2, played.size());
        key(R); later(330); key(R); later(1000); eq("Fireplace 2.mp4", burns()); eq(n + 4, played.size());   // while the next one is opening
        Random rnd = new Random(5);
        for (int i = 0, at = 1; i < 300; i++) {
            boolean right = rnd.nextInt(3) > 0;
            key(right ? R : L); at = Math.floorMod(at + (right ? 1 : -1), 4);
            later(rnd.nextInt(400));
            if (i % 10 == 9) { later(1200); eq("Fireplace " + (at + 1) + ".mp4", burns()); }
        }
        eq(1, mostOpen);                                      // never two
        // A player that never tells about its first picture
        tells = false; key(R); later(2000); burns(); tells = true;

        // A change is a key for the four hours, also while it is going out
        final long h = 3_600_000;
        since += 4 * h - 1; key(R); later(1000); eq(true, Math.abs(burntIn - 4 * h) < 1000);
        since += 4 * h; for (int i = 0; i < 30; i++) burnt();
        eq(0.5f, played.get(played.size() - 1).volume);
        key(L); eq(1f, flames().level); later(1000); burns();

        // Remembered: closed and opened, another app in front, the projector started again
        while (!kept.get("fire").equals("Fireplace 3.mp4")) key(R);
        later(1000); key(OK); eq(false, burning()); eq(0, open);
        key(OK); lights(); eq("Fireplace 3.mp4", burns());
        ui(() -> home.go(false)); eq(0, open); ui(() -> home.go(true)); eq(true, burning()); lights(); eq("Fireplace 3.mp4", burns());
        key(HOME); ui(() -> home.onCreate(null)); restart(GOOD); to(Board.FIREPLACE); key(OK); lights(); eq("Fireplace 3.mp4", burns());
        // Android takes the surface away and gives it back
        ui(() -> flames().surfaceDestroyed(flames().surface)); eq(0, open); lights(); eq("Fireplace 3.mp4", burns());
        // The file is gone: the first one
        key(OK); new File(own, "Fireplace 3.mp4").delete(); key(OK); lights(); eq("Fireplace 1.mp4", burns());

        // One that does not play is passed over, in the direction one goes
        broken.add("Fireplace 2.mp4");
        key(R); later(1000); eq("Fireplace 4.mp4", burns()); eq(true, burning()); eq("Fireplace 4.mp4", kept.get("fire"));
        key(L); later(1000); eq("Fireplace 1.mp4", burns());   // it is not tried again
        key(OK, OK); lights(); key(L); later(1000); eq("Fireplace 4.mp4", burns());
        key(L); later(1000); eq("Fireplace 1.mp4", burns());
        silent.add("Fireplace 4.mp4");
        key(L); later(5000); eq(true, burning()); eq(1f, flames().black()); later(7000);
        eq("Fireplace 1.mp4", burns()); eq(false, flames().hint());   // only one is left
        key(OK);
        broken.add("Fireplace 1.mp4");
        key(OK); lights(); later(12_000); eq(false, burning()); has("The fireplace did not open"); eq(0, open);   // none plays
        key(OK); broken.clear(); silent.clear();

        // With a game controller, and all other keys as before
        file(own, "Fireplace 3.mp4", 23); kept.put("fire", "Fireplace 2.mp4");
        to(Board.FIREPLACE); key(KeyEvent.KEYCODE_BUTTON_A); lights(); eq("Fireplace 2.mp4", burns());
        volumes.clear(); key(U, D); eq(List.of(1, -1), volumes); eq("Fireplace 2.mp4", burns());
        // The hint, over a made-up fire
        ui(() -> {
            View still = new View(flames().getContext()) {
                @Override protected void onDraw(android.graphics.Canvas c) {
                    android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                    c.drawColor(0xFF1A0A05);
                    Random x = new Random(3);
                    for (int k = 0; k < 500; k++) {
                        float up = x.nextFloat(), size = 60 * (1 - up) + 8;
                        p.setColor(0x50FF0000 | (int) (200 * (1 - up)) << 8 | (int) (60 * (1 - up)));
                        c.drawCircle(640 + (x.nextFloat() - 0.5f) * 1000 * (1 - up * 0.7f), 720 - up * 600, size, p);
                    }
                }
            };
            flames().addView(still, 1, new FrameLayout.LayoutParams(-1, -1));
        });
        key(R); later(0); flames().getChildAt(3).setVisibility(View.INVISIBLE);
        shot("45-fire-hint");
        key(KeyEvent.KEYCODE_BUTTON_B); eq(false, burning()); eq("Fireplace", lit());
        for (File f : own.listFiles()) f.delete();
        restart(GOOD); key(HOME);
        eq(1, mostOpen); eq(0, open);
    }

    static void fireplace() throws Exception {
        final long h = 3_600_000;
        stick = null;
        for (File d : new File[] {own, camera}) for (File f : d.listFiles()) f.delete();
        restart(GOOD); key(HOME);
        to(Board.FIREPLACE); key(OK); eq(0, flames.size()); has("The fireplace did not open"); key(OK); eq("Fireplace", lit());   // no video for it
        file(own, "Fireplace.mp4", 27);

        // Not in the list of videos; one on a USB drive is a video like any other
        restart(GOOD); to(Board.MINE); key(OK); search(); has("No photos or videos yet");
        file(own, "Garden.mp4", 9);
        stick = Files.createTempDirectory("stick").toFile();
        file(stick, "Fireplace.mp4", 8);
        to(Board.MINE); key(OK); search(); eq("Garden", lit()); has("1 of 2");
        stick = null; new File(own, "Garden.mp4").delete();

        // It burns. Each key
        to(Board.FIREPLACE); int opens = opened.size();
        key(OK); eq(true, burning()); eq("", all()); eq(opens, opened.size());
        lights(); eq("Fireplace.mp4", burns()); eq(false, flames.get(0).hint());   // only one: no hint
        eq(true, Math.abs(burntIn - 4 * h) < 1000);
        volumes.clear();
        key(U, D, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE);
        eq(List.of(1, -1, 1, -1, 101), volumes);
        key(L, R); later(1000); eq(1, played.size()); eq("Fireplace.mp4", burns());   // and nothing to change to
        eq(true, burning()); eq(5, volumes.size()); eq("", all());
        key(OK); eq(false, burning()); eq("Fireplace", lit()); eq(opens, opened.size());
        key(OK); eq(true, burning()); key(BACK); eq(false, burning()); eq("Fireplace", lit());
        key(OK); eq(true, burning()); key(HOME); eq(false, burning()); eq("YouTube", lit());
        eq(3, flames.size());

        // The photo frame stays away, though there are photos
        Pictures.jpeg(new File(own, "Photo.jpg"), Pictures.scene(800, 600), 1);
        to(Board.FIREPLACE); Runnable r = rest;
        key(OK); since += h; rest = r; restNow(); eq(true, burning()); eq(false, frame()); eq(0, alive());
        new File(own, "Photo.jpg").delete();
        ui(() -> { cb.onLost(new Network(1)); cb.onCapabilitiesChanged(new Network(1), net(GOOD)); });
        eq(true, burning());                                  // Wi-Fi comes and goes behind it

        // Four hours without a key: it fades and goes home. A key begins them again
        since += 3 * h - 1; burnt(); eq(true, burning()); eq(1f, flames.get(3).level);
        key(L); since += 4 * h - 1; burnt(); eq(true, burning()); eq(1f, flames.get(3).level);
        since += 1;
        for (int i = 0; i < Fire.STEPS / 2; i++) burnt();
        eq(true, burning()); eq(0.5f, flames.get(3).level);
        key(U); eq(1f, flames.get(3).level); eq(true, Math.abs(burntIn - 4 * h) < 1000);   // a key while it goes out
        burnt(); eq(1f, flames.get(3).level);
        since += 4 * h;
        float before = 1;
        for (int i = 0; i < Fire.STEPS; i++) { burnt(); eq(true, flames.get(3).level < before); before = flames.get(3).level; }
        eq(0f, before); eq(true, burning());
        burnt(); eq(false, burning()); eq("Fireplace", lit()); eq(null, burnt);

        // Another app comes to the front and goes again
        key(OK); since += h;
        ui(() -> home.go(false)); eq(1, flames.get(4).stopped); eq(false, awake());
        ui(() -> home.go(true)); eq(true, burning()); eq(6, flames.size());
        eq(true, Math.abs(burntIn - 3 * h) < 1000);           // coming back is not a key
        ui(() -> home.go(false)); since += 3 * h;
        ui(() -> home.go(true)); eq(false, burning()); eq("Fireplace", lit());   // four hours are over meanwhile

        // It does not play: at once, a little later, or it never says anything
        for (String how : List.of("broken", "silent")) {
            (how.equals("broken") ? broken : silent).add("Fireplace.mp4");
            key(OK); lights(); later(8_900); eq(how.equals("silent"), burning()); later(2_000);
            eq(false, burning()); has("The fireplace did not open"); eq("OK", lit()); eq(0, open);
            key(OK); eq("Fireplace", lit());
            broken.clear(); silent.clear();
        }
        key(OK); eq(true, burning()); later(10_001);          // no surface to play on
        has("The fireplace did not open"); key(OK);
        key(OK); lights(); eq("Fireplace.mp4", burns());
        ui(() -> home.go(false)); new File(own, "Fireplace.mp4").delete(); ui(() -> home.go(true));
        has("The fireplace did not open");
        key(OK); eq("Fireplace", lit());
        fires();
        eq(0, tooLarge);
    }

    /** Our AirPlay app is asked to keep running. */
    static void keepAirplay() throws Exception {
        kept.clear(); sent.clear(); vpn = true;               // Tailscale is connected: only AirPlay here
        mayKeep = false; restart(GOOD); eq(0, sent.size()); eq(0, kept.size());   // not allowed: nothing
        mayKeep = true;
        missing.add(HomeActivity.AIRPLAY); restart(GOOD); eq(0, sent.size()); eq(0, kept.size());   // only the original
        missing.remove(HomeActivity.AIRPLAY);
        vpn = false; missing.add(HelpJob.TAILSCALE);
        restart(null); eq(0, sent.size());                    // no Wi-Fi
        wifi = net(NEW);
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(NEW)));
        eq(1, sent.size());                                   // a Wi-Fi came, internet or not
        eq("ca.grandroid.hy300.airplay.KEEP", sent.get(0).getAction());
        eq("ca.grandroid.hy300.airplay/io.github.jqssun.airplay.KeepReceiver", sent.get(0).getComponent().flattenToShortString());
        eq(Intent.FLAG_INCLUDE_STOPPED_PACKAGES, sent.get(0).getFlags());
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD))); eq(1, sent.size());   // it works: within the minute
        now += 59_999; restart(LOGIN); eq(1, sent.size());
        now += 1; restart(LOGIN); eq(2, sent.size());         // came to the front, a Wi-Fi with a login page
        to(Board.AIR); eq("AirPlay", lit());
        now += 60_000; key(OK); eq(3, sent.size());           // the AirPlay page
        key(BACK, OK); eq(3, sent.size());
        key(HOME);
        now += 60_000;
        HelpJob job = new HelpJob();
        var attach = android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
        attach.setAccessible(true);
        attach.invoke(job, home);
        ui(() -> eq(false, job.onStartJob(null))); eq(4, sent.size());   // the job
        now -= 5_000; ui(() -> job.onStartJob(null)); eq(5, sent.size());   // the time went back
        kept.put("airplayStart", 77); ui(() -> job.onStartJob(null)); eq(6, sent.size());   // started again since
        missing.remove(HelpJob.TAILSCALE); kept.clear(); restart(GOOD);
        eq(8, sent.size());                                   // both, each to its own app
        eq("com.tailscale.ipn.CONNECT_VPN", sent.get(6).getAction()); eq(HelpJob.KEEP, sent.get(7).getAction());
        mayKeep = false; restart(GOOD);
    }

    static void airplay() throws Exception {
        missing.clear(); missing.addAll(Set.of(HelpJob.TAILSCALE, HomeActivity.GAMES, HomeActivity.SHARING));     // they have tests of their own
        restart(GOOD); to(Board.AIR); eq("AirPlay", lit());
        airplayPage();
        restart(GOOD); key(HOME);
    }

    /** Until no photo is being opened any more. */
    static void opened() throws Exception {
        for (int i = 0; i < 1000 && (boolean) get("opening"); i++) { Thread.sleep(10); drain(); }
        eq(false, get("opening"));
    }
    static String photo() throws Exception {
        return ((List<Videos.Video>) get("photos")).get((int) get("photoAt")).file.getName();
    }
    /** Runs the last timer that was set, as after eight seconds. */
    static void eightSeconds() throws Exception {
        Runnable r = later.get(later.size() - 1);
        later.clear();
        ui(r::run);
        opened();
    }
    static void step(int k) throws Exception { key(k); opened(); }
    static boolean awake() { return home.root.getChildAt(0).getKeepScreenOn(); }
    /** Photos in the home screen's memory now. */
    static int alive() { int k = 0; for (var b : handed) if (!b.isRecycled()) k++; return k; }

    static void photos() throws Exception {
        for (File f : own.listFiles()) f.delete();
        stick = null;
        // Rotation: the same picture stored in each of the eight ways a camera can (EXIF 1 to 8)
        for (int turn = 1; turn <= 8; turn++) {
            File f = new File(camera, "turn.jpg");
            Pictures.jpeg(f, Pictures.stored(Pictures.corners(1500, 1000), turn), turn);
            int[] p = new int[6];
            s.execute(() -> {
                android.graphics.Bitmap b = new Finder().call("photo", f.getPath(), null).getParcelable("photo");
                int w = b.getWidth(), h = b.getHeight();
                p[0] = w; p[1] = h;
                p[2] = b.getPixel(w / 4, h / 4); p[3] = b.getPixel(w * 3 / 4, h / 4);
                p[4] = b.getPixel(w / 4, h * 3 / 4); p[5] = b.getPixel(w * 3 / 4, h * 3 / 4);
            });
            eq("1080x720 red green blue white", p[0] + "x" + p[1] + " " + Pictures.name(p[2]) + " " + Pictures.name(p[3])
                    + " " + Pictures.name(p[4]) + " " + Pictures.name(p[5]));
            f.delete();
        }

        // Only photos, no videos: hidden, broken, unfinished and tiny ones among them
        stick = Files.createTempDirectory("stick").toFile();
        Pictures.jpeg(new File(camera, "Hills.jpg"), Pictures.scene(4000, 3000), 1);
        Pictures.png(new File(camera, ".thumbnails/Hidden.png"), Pictures.scene(400, 300));
        Pictures.png(new File(camera, "Icon.png"), Pictures.scene(199, 199));
        Pictures.png(new File(own, "Small.png"), Pictures.scene(300, 200));
        Pictures.jpeg(new File(stick, "DCIM/Upright.jpg"), Pictures.stored(Pictures.scene(1500, 2000), 6), 6);
        Files.write(new File(stick, "Broken.jpg").toPath(), "not a picture".getBytes());
        Pictures.jpeg(new File(stick, "Half.jpg"), Pictures.scene(2000, 1500), 1);
        byte[] whole = Files.readAllBytes(new File(stick, "Half.jpg").toPath());
        Files.write(new File(stick, "Half.jpg").toPath(), Arrays.copyOf(whole, whole.length / 2));
        s.execute(() -> {
            try (var o = new java.io.FileOutputStream(new File(stick, "Web.webp"))) {
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(800, 600, android.graphics.Bitmap.Config.ARGB_8888);
                b.eraseColor(0xFF336699);
                b.compress(android.graphics.Bitmap.CompressFormat.WEBP_LOSSY, 90, o);
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        String[] order = {"Hills.jpg", "Broken.jpg", "Upright.jpg", "Icon.png", "Half.jpg", "Web.webp", "Small.png"};
        for (int i = 0; i < order.length; i++) {
            for (File d : new File[] {camera, own, stick, new File(stick, "DCIM")}) {
                File f = new File(d, order[i]);
                if (f.exists()) f.setLastModified(EVENING - i * 86_400_000L);
            }
        }
        to(Board.MINE); key(OK); search();
        eq("Play photos", lit());
        eq("My photos and videos||Play photos||", all());         // no number: some of them do not open
        key(D); eq("Play photos", lit());                     // no videos below it

        // The same with videos below: they are listed and counted as before
        file(stick, "Films/Beach day.mp4", 23);
        file(own, "Garden.mp4", 9);
        for (int i = 1; i <= 4; i++) file(stick, "Clip " + i + ".mp4", 8 - i);
        to(Board.MINE); key(OK); search();
        eq("Play photos", lit());
        shot("17-list-with-photos");
        key(D); eq("Beach day", lit()); has("1 of 6");
        key(OK); eq("video/mp4", last().getType());
        key(D, D, D, D, D, D); eq("Clip 4", lit()); has("6 of 6"); eq(false, all().contains("Play photos"));
        restart(GOOD); search(); eq("Clip 4", lit());
        key(U, U, U, U, U, U, U); eq("Play photos", lit());

        // The slideshow
        later.clear();
        door.shut();
        key(OK); has("Opening photos"); door.someoneWaits(); door.open(); opened();
        eq("Hills.jpg", photo()); eq("", all()); eq(true, awake()); eq(1, later.size());
        shot("18-slideshow");
        eq("black", Pictures.at(new File(out, "18-slideshow.png"), 80, 360));    // bars at the sides, nothing cut off
        eightSeconds(); eq("Upright.jpg", photo());           // past the broken one
        eq(1, alive());
        shot("19-slideshow-upright");
        eightSeconds(); eq("Web.webp", photo());              // past the tiny and the half one
        step(R); eq("Small.png", photo());
        step(R); eq("Hills.jpg", photo());                    // and round again
        step(L); eq("Small.png", photo());
        step(L); step(L); eq("Upright.jpg", photo());
        step(U); step(D); eq("Upright.jpg", photo());
        step(R); eq("Web.webp", photo());
        door.shut();
        key(R); door.someoneWaits(); key(R); door.open();     // two quick presses: two photos on
        opened(); eq("Hills.jpg", photo());
        step(L); eq("Small.png", photo());
        eq(1, alive());
        ui(() -> home.dispatchKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, R, 3)));   // held down: only once
        opened(); eq("Small.png", photo());

        // OK pauses
        Runnable old = later.get(later.size() - 1);
        later.clear();
        key(OK); has("Paused. Press OK to play."); eq(false, awake()); eq(0, later.size());
        step(R); eq("Hills.jpg", photo()); has("Paused"); eq(0, later.size());
        shot("20-slideshow-paused");
        key(OK); eq("", all()); eq(true, awake()); eq(1, later.size());

        // Another app comes to the front: no timer, no memory used, then on with the same photo
        ui(() -> home.go(false));
        eq(0, alive()); eq(false, awake());
        ui(old::run); eq(false, get("opening"));              // a late timer does nothing
        ui(() -> home.go(true)); opened();
        eq("Hills.jpg", photo()); eq(1, alive());

        // Back goes to the list, Home goes home, also while a photo is being opened
        key(BACK); eq("Play photos", lit()); eq(0, alive()); eq(false, awake());
        key(D); search(); eq("Beach day", lit());             // the search behind it leaves the highlight alone
        door.shut();
        key(U, OK); door.someoneWaits(); key(HOME); door.open(); opened();
        eq("YouTube", lit()); eq(0, alive());

        // The drive is pulled out in the middle: Android closes the process that reads, then the files are gone
        to(Board.MINE); key(OK); search();
        key(OK); opened(); eq("Hills.jpg", photo());
        pulled = 1; step(R);
        eq("Upright.jpg", photo());                           // closed at the broken one; the next one opens
        File away = new File(stick.getPath() + "-out");
        eq(true, stick.renameTo(away));
        eq(1, alive());                                       // the one on screen stays
        eightSeconds(); eq("Small.png", photo());             // on with the projector's own photos
        eightSeconds(); eq("Hills.jpg", photo());
        eq(true, away.renameTo(stick));
        step(R); eq("Upright.jpg", photo());                  // plugged in again
        stick.renameTo(away);
        new File(camera, "Hills.jpg").delete();
        new File(own, "Small.png").delete();
        eightSeconds(); has("The photos did not open"); eq("OK", lit()); eq(0, alive()); eq(false, awake());
        key(OK); eq(MINE, lit());
        eq(0, tooLarge);
    }

    /** The photo frame's timer fires. Waits until the photos were looked for, and the first one opened or not. */
    static void restNow() throws Exception {
        Runnable r = rest;
        rest = null;
        ui(r::run);
        for (Thread t : Thread.getAllStackTraces().keySet()) if (t.getName().equals("photo-frame")) t.join();
        drain();
    }
    static boolean frame() throws Exception { return (int) get("screen") == HomeActivity.FRAME; }
    static void press(int k, int action) throws Exception { ui(() -> home.dispatchKeyEvent(at(action, k))); }

    /** The clock beside an upright photo and on a wide one, at the widest time. The photo frame is up. */
    static void frameClock() throws Exception {
        long was = internetTime;
        List<Videos.Video> photos = (List<Videos.Video>) get("photos");
        File tall = new File(own, "tall.jpg"), wide = new File(own, "wide.jpg"), thin = new File(own, "thin.jpg");
        Pictures.jpeg(tall, Pictures.scene(1500, 2000), 1);
        Pictures.jpeg(wide, Pictures.scene(1920, 1080), 1);
        Pictures.jpeg(thin, Pictures.scene(1080, 1920), 1);
        internetTime = new GregorianCalendar(2026, Calendar.DECEMBER, 27, 12, 59).getTimeInMillis();
        File[] all = {tall, wide, thin};
        for (int i = 0; i < 3; i++) {
            File f = all[i];
            ui(() -> { set(HomeActivity.class, home, "photos", List.of(new Videos.Video(f, 1, false))); set(HomeActivity.class, home, "photoAt", 0); });
            for (int spot = 0; spot < 7; spot++) {
                eightSeconds();
                eq("12:59 PM|", all());
                TextView t = (TextView) ((ViewGroup) home.root.getChildAt(0)).getChildAt(0);
                String name = new String[] {"23-photo-frame", "28-photo-frame-wide", "29-photo-frame-tall"}[i];
                shot(name);
                eq(null, t.getBackground());                  // no box
                eq(1, t.getLineCount());
                float left = t.getLeft() + t.getTotalPaddingLeft(), right = left + t.getLayout().getLineWidth(0);
                float bottom = t.getTop() + t.getTotalPaddingTop() + t.getLayout().getLineBaseline(0);
                float photo = Photos.place(ui().photo().getWidth(), ui().photo().getHeight(), 1280, 720)[0];
                eq(true, left >= 40 && bottom <= 680 && t.getTop() >= 0);
                eq(true, right <= t.getRight() - 16);         // room for the shadow
                eq(i == 1, t.getShadowRadius() > 0);
                if (i != 1) eq(true, right <= photo - 40); else eq(64f, t.getTextSize());
                if (i == 2) eq(96f, t.getTextSize());
                since += 3 * 60_000;
            }
            // For the picture: the spot nearest its corner again
            ui(() -> set(HomeActivity.class, home, "frameSince", since));
            eightSeconds();
            shot(new String[] {"23-photo-frame", "28-photo-frame-wide", "29-photo-frame-tall"}[i]);
        }
        for (File f : all) f.delete();
        ui(() -> set(HomeActivity.class, home, "photos", photos));

        // 24 hours if the projector is set to it; 12 if it was never set
        hours = "24"; internetTime = EVENING; eightSeconds(); eq("19:30|", all());
        hours = null; eightSeconds(); eq("7:30 PM|", all());
        hours = "12"; internetTime = was;
    }
    static Screens ui() { return (Screens) home.root.getChildAt(0); }

    /** The home screen's own clock. */
    static void homeClock() throws Exception {
        internetTime = new GregorianCalendar(2026, Calendar.DECEMBER, 27, 12, 59).getTimeInMillis();
        restart(GOOD); key(HOME); has("12:59 PM|");
        hours = "24"; restart(GOOD); has("12:59|");
        hours = null; restart(GOOD); has("12:59 PM|");
        hours = "12"; internetTime = EVENING; restart(GOOD);
    }

    static void photoFrame() throws Exception {
        final long m = 60_000;
        for (File f : own.listFiles()) f.delete();
        stick = null;
        restart(GOOD); key(HOME, R);
        since += 10 * m; restNow();
        eq(false, frame()); eq("Games", lit());                // no photos: nothing happens
        eq(true, rest != null);                               // it looks again later
        Files.write(new File(own, "Broken.jpg").toPath(), "not a picture".getBytes());
        since += 10 * m; restNow(); eq(false, frame());       // none that opens
        for (int i = 0; i < 5; i++) Pictures.jpeg(new File(own, "Photo " + i + ".jpg"), Pictures.scene(800 + 40 * i, 600), 1);
        mayRead = false; since += 10 * m; restNow(); eq(false, frame()); eq("Games", lit());   // and it never asks
        mayRead = true;

        // Any key begins the ten minutes again
        key(HOME, R); since += 9 * m; key(L, R); since += 9 * m; restNow();
        eq(false, frame()); eq(true, rest != null);
        since += m - 1; restNow(); eq(false, frame());
        // A key while the first photo is being opened
        since += 1; door.shut();
        Runnable r = rest;
        ui(r::run); door.someoneWaits(); key(L); door.open(); rest = r;
        for (Thread t : Thread.getAllStackTraces().keySet()) if (t.getName().equals("photo-frame")) t.join();
        drain();
        eq(false, frame()); eq("YouTube", lit()); eq(0, alive());

        // Not over another app, a small window, or another page of ours
        for (int how = 0; how < 3; how++) {
            int h = how;
            key(HOME); r = rest;
            if (how == 0) ui(() -> home.go(false));
            if (how == 1) ui(() -> home.onPause());
            if (how == 2) { to(Board.MINE); key(OK); search(); }
            since += 60 * m; rest = r; restNow();
            eq(false, frame()); eq(0, alive());
            if (h == 0) ui(() -> home.go(true));
            if (h == 1) ui(() -> home.onResume());
            if (h == 2) key(BACK);
        }

        // It starts, with a clock, and the screen stays on
        to(Board.PICTURE);                                    // also from More, and back to it
        since += 10 * m; later.clear(); restNow();
        eq(true, frame()); eq("7:30 PM|", all()); eq(true, awake()); eq(1, alive()); eq(1, later.size());
        Set<String> shown = new HashSet<>();
        for (int i = 0; i < 6; i++) { shown.add(photo()); eightSeconds(); }
        eq(5, shown.size());                                  // each one, and not the broken one
        View clock = ((ViewGroup) home.root.getChildAt(0)).getChildAt(0);
        int left = ((FrameLayout.LayoutParams) clock.getLayoutParams()).leftMargin;
        since += 3 * m;
        BroadcastReceiver tick = (BroadcastReceiver) get("clock");
        ui(() -> tick.onReceive(home, new Intent(Intent.ACTION_TIME_TICK)));
        clock = ((ViewGroup) home.root.getChildAt(0)).getChildAt(0);
        eq(false, left == ((FrameLayout.LayoutParams) clock.getLayoutParams()).leftMargin);   // it moved
        internetTime = 0; ui(() -> tick.onReceive(home, new Intent(Intent.ACTION_TIME_TICK))); eq("", all());
        internetTime = new GregorianCalendar(2025, Calendar.JUNE, 1).getTimeInMillis();
        eightSeconds(); eq("", all());                        // an old time is no time
        internetTime = EVENING; eightSeconds(); eq("7:30 PM|", all());
        ui(() -> { cb.onLost(new Network(1)); cb.onCapabilitiesChanged(new Network(1), net(GOOD)); });
        eq(true, frame());                                    // Wi-Fi comes and goes behind it

        frameClock();

        // The first key does nothing but end it, whichever it is
        int opens = opened.size();
        for (int k : new int[] {OK, D, BACK, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_VOLUME_UP}) {
            press(k, KeyEvent.ACTION_DOWN);
            eq(false, frame()); eq("Picture", lit()); eq(0, alive()); eq(false, awake());
            press(k, KeyEvent.ACTION_UP);
            eq("Picture", lit()); eq(opens, opened.size());
            since += 10 * m; restNow(); eq(true, frame());
        }
        key(OK); eq(opens, opened.size()); key(OK); eq(opens + 1, opened.size());   // the second press opens the tile
        since += 10 * m; restNow(); eq(true, frame());
        key(HOME); eq("YouTube", lit()); eq(0, alive());
        since += 10 * m; restNow(); eq(true, frame());
        ui(() -> home.go(false)); eq(0, alive()); eq(false, awake());   // AirPlay comes to the front
        ui(() -> home.go(true)); eq(false, frame()); eq("YouTube", lit());

        // Two hours: one photo in memory all the time, one timer, one thing on the screen; then black
        since += 10 * m; restNow(); eq(true, frame());
        int before = handed.size(), most = 0, parts = 0, timers = 0;
        for (int i = 1; i < 360; i++) {
            since += 20_000;
            eightSeconds();
            most = Math.max(most, alive());
            parts = Math.max(parts, ((ViewGroup) home.root.getChildAt(0)).getChildCount());
            timers = Math.max(timers, later.size());
        }
        eq("359 photos, 1 in memory, 1 part, 1 timer", handed.size() - before + " photos, " + most + " in memory, "
                + parts + " part, " + timers + " timer");
        eq(true, frame());
        since += 20_000; eightSeconds();
        eq("", all()); eq(0, alive()); eq(false, awake()); eq(0, later.size());   // black, nothing moves
        ui(() -> tick.onReceive(home, new Intent(Intent.ACTION_TIME_TICK))); eq("", all());
        shot("24-photo-frame-black");
        for (int[] p : new int[][] {{0, 0}, {640, 360}, {100, 620}, {1279, 719}})
            eq("black", Pictures.at(new File(out, "24-photo-frame-black.png"), p[0], p[1]));
        opens = opened.size();
        key(OK); eq("YouTube", lit()); eq(opens, opened.size());

        // All photos go away in the middle: back to the home screen, without a message
        since += 10 * m; restNow(); eq(true, frame());
        for (File f : own.listFiles()) f.delete();
        eightSeconds(); eq(false, frame()); eq("YouTube", lit()); eq(0, alive());
        eq(0, tooLarge);
    }

    static File kin(String name, int size, int day) throws Exception {
        File f = new File(own, "Family/" + name);
        f.getParentFile().mkdirs();
        if (size > 0) Pictures.jpeg(f, Pictures.scene(size, size * 3 / 4), 1); else Files.write(f.toPath(), new byte[] {1});
        f.setLastModified(new GregorianCalendar(2026, Calendar.DECEMBER, day, 12, 0).getTimeInMillis());
        return f;
    }
    static void minute() throws Exception { ui(() -> ((BroadcastReceiver) get("clock")).onReceive(home, new Intent(Intent.ACTION_TIME_TICK))); }
    /** It has been on the screen for a second. */
    static void second() throws Exception { eq(1_000L, seenIn); seenIn = -1; ui(((Runnable) get("familySeen"))::run); }
    static boolean kinOpen() throws Exception { return (int) get("screen") == HomeActivity.FAMILY; }

    /** What happened on projector B on 27 Dec: the only photo was open, was deleted, and three others came. */
    static void familyChanges() throws Exception {
        for (File f : own.listFiles()) f.delete();
        missing.remove(HomeActivity.GAMES); kept.remove("seen"); later.clear();
        File old = kin("Old.jpg", 800, 10);
        restart(GOOD); key(HOME); eq("1 new photo", lit());
        key(OK); opened(); eq("Old.jpg", photo());
        for (int i = 1; i < 4; i++) {
            File f = new File(own, "Family/New " + i + ".png");
            Pictures.png(f, Pictures.scene(1280, 720));
            f.setLastModified(new GregorianCalendar(2026, Calendar.DECEMBER, 20 + i, 12, 0).getTimeInMillis());
        }
        old.delete();
        key(BACK, HOME); since += 11_000;                      // no whole minute in between
        eq("3 new photos", lit());
        key(OK); opened(); eq(HomeActivity.FAMILY, get("screen")); eq("New 3.png", photo());
        key(HOME);

        // Nothing opens: it says so, the button stays and works as soon as a file does
        for (File f : new File(own, "Family").listFiles()) f.delete();
        for (int i = 0; i < 3; i++) {
            key(OK); opened(); has("The photos did not open"); key(OK);
            eq("Photos", lit());                       // the button is still there
            minute();
        }
        File late = kin("Late.jpg", 800, 26); late.setReadable(false);   // as if Android did not let the app read it yet
        minute(); eq("1 new photo", lit());
        key(OK); opened(); has("The photos did not open"); key(OK);
        eq("Photos", lit());                           // it is not announced as long as it does not open
        minute(); eq("Photos", lit());
        late.setReadable(true);
        minute(); eq("1 new photo", lit());                   // it was tried again
        key(OK); opened(); eq("Late.jpg", photo()); key(BACK);

        // Whatever comes or goes, no button does something else while the home screen is up
        playlist = "https://youtu.be/abc"; late.delete();
        minute(); has("|YouTube|Games|"); eq("Photos", lit());
        key(HOME); has("|Videos for you|"); has("|My photos|"); eq("YouTube", lit());
        kin("Again.jpg", 800, 27); playlist = null; minute(); has("|Videos for you|"); has("|My photos|");
        key(HOME); has("|YouTube|Games|"); eq("1 new photo", lit());
        // No Wi-Fi is more urgent; coming back from another app is an opening too
        key(R); restart(null); eq("Wi-Fi", lit()); has("|Connect to Wi-Fi|"); restart(GOOD); eq("1 new photo", lit());
        key(D); eq("YouTube", lit()); walk(Board.AIR); key(OK, BACK); eq("AirPlay", lit());   // our own pages come back to their button
        for (File f : new File(own, "Family").listFiles()) f.delete();
        key(HOME);
        missing.add(HomeActivity.GAMES);
    }

    static void family() throws Exception {
        for (File f : own.listFiles()) f.delete();
        missing.remove(HomeActivity.GAMES); missing.remove(HelpJob.TAILSCALE); missing.remove(HomeActivity.AIRPLAY);
        vpn = true; stick = null; kept.remove("seen"); later.clear();
        file(own, "Fireplace.mp4", 3);
        restart(GOOD); key(HOME); has("|My photos|");

        // They come while the home screen is up. A half-copied one does not count
        kin("One.jpg", 800, 10); kin("Two.jpg", 840, 12); kin("Three.mp4", 0, 14); kin("Four.jpg", 880, 16);
        kin("Five.jpg.part", 900, 20);
        File six = kin("Six.jpg", 920, 1); six.setLastModified(System.currentTimeMillis());
        folder = null; minute(); has("|My photos|");           // not while someone looks
        key(HOME); eq("4 new photos", lit());
        eq(true, folder != null);                             // one is being copied: it looks again
        int opens = opened.size();
        key(OK); opened(); eq(true, kinOpen()); eq("Four.jpg", photo()); eq("", all()); eq(1, alive());
        shot("51-family-photo");
        key(R); opened(); eq("Four.jpg", photo());            // nothing newer
        key(BACK); eq("4 new photos", lit()); eq(-1L, seenIn);   // less than a second
        key(OK); opened(); second(); key(BACK); has("3 new"); eq(0, alive());

        // Left is older: the video plays by itself, with sound, once
        played.clear();
        key(OK); opened(); key(L); opened(); eq("Three.mp4", photo()); eq(true, awake()); eq(0, alive());
        eq(-1L, seenIn);                                      // black so far
        lights(); eq("Three.mp4", burns()); eq("", all()); second();
        key(U); key(D); eq("Three.mp4", photo()); eq(true, kinOpen());   // the volume
        key(OK); has("Paused. Press OK to play."); eq(false, played.get(0).goes); eq(false, awake());
        key(OK); eq("", all()); eq(true, played.get(0).goes); eq(true, awake());
        ui(() -> played.get(0).news.ended()); has("Press OK to play again."); eq(false, awake());
        key(OK); eq("", all()); eq(true, played.get(0).goes); eq(1, played.size());
        key(L); opened(); eq("Two.jpg", photo()); eq(0, open); eq(1, alive()); eq(true, flames().stopped > 0); second();
        key(L); opened(); eq("One.jpg", photo());
        key(L); opened(); eq("One.jpg", photo()); eq(1, alive());   // nothing older
        key(R); opened(); eq("Two.jpg", photo()); key(R); opened(); lights(); eq("Three.mp4", burns());
        key(BACK); has("1 new"); eq(0, open); eq(opens, opened.size());

        // Remembered over a restart; the one that is whole now is new
        since += 11_000; ui(folder::run); has("2 new");
        ui(() -> home.onCreate(null)); restart(GOOD); has("2 new");
        // New ones first in the photo frame, the newest at the beginning. A copied one is not in it
        Pictures.jpeg(new File(own, "Other.jpg"), Pictures.scene(700, 500), 1);
        for (int i = 0; i < 4; i++) {
            key(HOME); since += 10 * 60_000; restNow(); eq(true, frame());
            eq("Six.jpg", photo()); eightSeconds(); eq("One.jpg", photo());
            Set<String> rest = new HashSet<>();
            for (int k = 0; k < 3; k++) { eightSeconds(); rest.add(photo()); }
            eq(Set.of("Other.jpg", "Two.jpg", "Four.jpg"), rest);
            key(HOME);
        }
        has("2 new");
        File half = kin("Seven.jpg", 700, 1); half.setLastModified(System.currentTimeMillis());
        to(Board.MINE);
        key(OK); search(); key(OK); opened();                  // nor in the other list
        eq(5, ((List<?>) get("photos")).size()); key(BACK); search(); key(BACK);
        half.delete(); key(HOME);

        // Broken ones are passed over, not announced
        Files.write(kin("Bad.jpg", 0, 26).toPath(), "no picture".getBytes());
        new File(own, "Family/Bad.jpg").setLastModified(six.lastModified() + 1000);
        since += 11_000; minute(); since += 11_000; minute(); has("3 new");
        key(HOME, OK); opened(); eq("Six.jpg", photo()); second(); key(BACK); has("1 new");
        File film = kin("Three2.mp4", 0, 15); broken.add("Three2.mp4");
        minute(); has("2 new");
        key(OK); opened(); key(L); opened(); eq("Four.jpg", photo()); key(L); opened(); eq("Three2.mp4", photo());
        lights(); opened(); eq("Three.mp4", photo()); lights(); eq("Three.mp4", burns());   // on to the next one that way
        key(HOME); has("1 new"); eq(0, open); broken.clear();
        // Only broken ones that way, and nothing on the screen: the other way
        broken.addAll(List.of("Three.mp4", "Three2.mp4"));
        File[] older = {new File(own, "Family/One.jpg"), new File(own, "Family/Two.jpg")};
        for (File f : older) f.renameTo(new File(f.getPath() + ".part"));
        walk(Board.PHOTO); key(OK); opened(); key(L); opened(); key(L); opened(); eq("Three2.mp4", photo());   // tried once more
        lights(); opened(); eq("Three.mp4", photo()); lights(); opened(); eq("Four.jpg", photo()); eq(0, open); key(BACK);
        for (File f : older) new File(f.getPath() + ".part").renameTo(f);
        broken.clear(); ui(() -> { ((Set<File>) get("bad")).remove(new File(own, "Family/Three.mp4")); });
        minute(); ui(() -> home.go(false)); ui(() -> home.go(true));

        // Another app comes in front, and back
        walk(Board.PHOTO); key(OK); opened(); key(L); opened(); eq("Four.jpg", photo());
        ui(() -> home.go(false)); eq(0, alive()); eq(-1L, seenIn);
        ui(() -> home.go(true)); opened(); eq("Four.jpg", photo()); eq(true, kinOpen()); eq(1, alive());
        key(L, L); opened(); lights();
        ui(() -> home.go(false)); eq(0, open); ui(() -> home.go(true)); opened(); lights(); eq(1, open);
        key(BACK);

        // Gone while the home screen is up; no permission: no button
        mayRead = false; minute(); has("Photos|"); key(HOME); has("|My photos|");
        mayRead = true; key(HOME); has("|3 new photos|");   // the two that did not open get another chance
        for (File f : new File(own, "Family").listFiles()) if (Photos.isPhoto(f.getName())) f.delete();
        key(HOME); walk(Board.PHOTO); broken.addAll(List.of("Three.mp4", "Three2.mp4"));
        key(OK); opened(); for (int i = 0; i < 2; i++) { lights(); opened(); }   // two videos that do not play
        has("The photos did not open"); key(OK); broken.clear(); eq("Photos", lit());
        for (File f : new File(own, "Family").listFiles()) f.delete();
        key(HOME); has("|My photos|");
        new File(own, "Other.jpg").delete();
        eq(0, tooLarge);
    }

    static void forYou() throws Exception {
        String link = "https://www.youtube.com/playlist?list=PLmadeup_-1";
        for (String no : new String[] {null, "", "http://www.youtube.com/playlist?list=PLx", "https://example.com/playlist?list=PLx"}) {
            playlist = no; restart(GOOD); key(HOME, R); eq("Games", lit());
        }
        playlist = link + "&si=junk"; minute(); eq("Games", lit()); key(HOME, R); eq("Videos for you", lit());
        int opens = opened.size();
        key(OK); eq(opens + 1, opened.size());
        eq(Intent.ACTION_VIEW, last().getAction()); eq("app.smarttube.fdroid", last().getPackage()); eq(link, last().getDataString());
        restart(GOOD); eq("Videos for you", lit());
        to(Board.AIRPLAY); key(OK); has("Use the same Wi-Fi"); key(BACK);
        // SmartTube goes while the highlight is on it: YouTube is chosen, and Down from the photos works
        key(HOME, R); missing.add("app.smarttube.fdroid"); key(U); restart(GOOD); eq(false, all().contains("Videos for")); eq("My photos", lit()); key(D); eq("YouTube", lit());
        missing.remove("app.smarttube.fdroid"); restart(GOOD); has("Videos for you"); key(HOME, R); missing.add("app.smarttube.fdroid"); restart(GOOD); eq("YouTube", lit());
        missing.remove("app.smarttube.fdroid");
        // Our own app has the place before it, with a playlist or without; not while it is switched off or away
        missing.remove(HomeActivity.SHARING); has("|YouTube|Games|"); restart(GOOD); has("|YouTube|Messages|Games|Fireplace|"); eq(false, all().contains("Videos for"));
        key(HOME, R); eq("Messages", lit()); shot("home-25-messages-chosen"); key(L); shot("home-29-messages");
        for (int n : new int[] {1, 2, 12, 99, 250}) { unread = n; minute(); has("|Messages\n" + Math.min(n, 99) + " new|"); if (n == 2) shot("home-30-messages-new"); if (n == 250) { key(R); shot("home-31-messages-many"); key(L); } }
        for (int n : new int[] {0, -1}) { unread = n; minute(); has("|Messages|"); }
        unread = 2; missing.add(HomeActivity.SHARING); restart(GOOD); has("|Videos for you|"); missing.remove(HomeActivity.SHARING); restart(GOOD); unread = 0; key(HOME, R);
        key(OK); eq("ca.grandroid.sharing/.Main", last().getComponent().flattenToShortString());
        playlist = null; restart(GOOD); eq("Messages", lit()); missing.add(HomeActivity.SHARING); key(OK); has("That did not open"); key(OK); has("|YouTube|Games|"); eq("YouTube", lit());
        playlist = link; restart(GOOD); has("|YouTube|Videos for you|Games|");
        playlist = null; restart(GOOD); key(HOME); eq(false, all().contains("Videos for"));
    }

    /** Where every button of the home screen is. */
    static String places() {
        StringBuilder b = new StringBuilder();
        for (String id : Board.page(true, false)) {
            var p = (FrameLayout.LayoutParams) ui().piece(id).getLayoutParams();
            b.append(id).append(' ').append(p.leftMargin).append(' ').append(p.topMargin).append(' ').append(p.width).append(' ').append(p.height).append('|');
        }
        return b.toString();
    }

    /** The number on Messages, with the real question to the other app and every way it can go wrong. */
    static void messages() throws Exception {
        String manifest = Files.readString(new File(out, "../AndroidManifest.xml").toPath());
        String queries = manifest.substring(manifest.indexOf("<queries>"), manifest.indexOf("</queries>"));
        eq(true, queries.contains("<package android:name=\"ca.grandroid.sharing\" />"));   // else Android 11 may hide it from us

        final String none = "|YouTube|Messages|Games|", two = "|YouTube|Messages\n2 new|Games|";
        since += 120_000;                                     // forYou() ended with one that failed
        // Not installed: never asked
        askedUnread = 0; unread = 2; missing.add(HomeActivity.SHARING); restart(GOOD); minute(); key(HOME); eq(0, askedUnread);
        // Asked when the home screen comes up and every minute, and not while something else is up
        missing.remove(HomeActivity.SHARING); restart(GOOD); eq(1, askedUnread); has(two); minute(); eq(2, askedUnread); key(HOME); eq(3, askedUnread);
        eq(true, listens); ui(() -> home.go(false)); eq(false, listens); minute(); eq(3, askedUnread); ui(() -> home.go(true)); eq(4, askedUnread);
        to(Board.AIRPLAY); key(OK); askedUnread = 0; minute(); eq(0, askedUnread); key(BACK); eq(1, askedUnread); key(HOME);

        // The number comes and goes while the screen is in use: no button moves, the same one stays chosen
        unread = 0; minute(); has(none); key(R, R); eq("Games", lit()); String places = places();
        unread = 2; minute(); has(two); eq("Games", lit()); eq(places, places());
        unread = 0; minute(); has(none); eq("Games", lit()); eq(places, places());
        key(L); unread = 1; minute(); eq("Messages 1 new", ui().piece(Board.SECOND).getContentDescription().toString().replace('\n', ' ')); eq("Messages 1 new", lit());

        // That app says that something changed, many times: asked once, a second later
        saysSo(3); unread = 2;
        askedUnread = 0; saysSo(50); eq(1, askedUnread); has(two); saysSo(1); eq(2, askedUnread);
        ui(() -> home.go(false)); saysSo(1); eq(2, askedUnread); ui(() -> home.go(true)); key(HOME);

        // The real question
        messages = new Messages(home.root.getContext());
        Object[][] good = {{0, none}, {2, two}, {1L, "|Messages\n1 new|"}, {120, "|Messages\n99 new|"}, {5_000_000_000L, "|Messages\n99 new|"}, {-3, none}};
        for (Object[] g : good) { messages.answer = () -> rows("count", g[0]); minute(); has((String) g[1]); eq(0, messages.held); }
        Answer yes = () -> rows("count", 2), nonsense[] = {() -> null, () -> rows("count"), () -> rows("number", 2), () -> rows("count", "2"), () -> rows("count", "many"),
                () -> rows("count", (Object) null), () -> rows("count", new byte[] {2}), () -> rows("count", 2.5)};
        for (Answer a : nonsense) {
            messages.answer = yes; minute(); has(two);
            messages.answer = a; minute(); has(none); eq(0, messages.held);
        }
        // Not signed with our key, too old to know, or another app under that name: it is not even started
        messages.answer = yes; minute(); has(two); int got = messages.got;
        messages.ours = false; minute(); has(none); messages.ours = true;
        messages.owner = null; minute(); has(none);
        messages.owner = "com.example"; minute(); has(none); messages.owner = HomeActivity.SHARING;
        eq(got, messages.got); minute(); has(two);

        // It crashes, refuses us or does not start: no number, and it is left alone for two minutes
        Answer[] bad = {() -> { throw new android.os.DeadObjectException(); }, () -> { throw new SecurityException(); }, () -> { throw new IllegalStateException(); }, null};
        for (Answer a : bad) {
            messages.answer = a; messages.starts = a != null; minute(); has(none); eq(0, messages.held); got = messages.got;
            messages.answer = yes; messages.starts = true;
            since += 119_000; minute(); key(HOME); restart(GOOD); eq(got, messages.got); has(none);
            since += 1_000; minute(); eq(got + 1, messages.got); has(two);
        }

        // It hangs: on a thread of its own, the home screen goes on, and nobody else is sent after it
        var let = new java.util.concurrent.CountDownLatch(1);
        var asks = new java.util.concurrent.LinkedBlockingQueue<Thread>();
        messages.answer = () -> { asks.add(Thread.currentThread()); let.await(); return rows("count", 7); };
        ownThread = true; got = messages.got; noAnswer = null;
        long from = System.nanoTime(); minute();
        Thread on = asks.poll(10, java.util.concurrent.TimeUnit.SECONDS);
        eq(true, on != null && on != Thread.currentThread()); eq(true, System.nanoTime() - from < 5_000_000_000L);
        has(two);                                             // what it said before, for ten seconds at most
        key(HOME, R, R); eq("Games", lit()); minute(); minute(); restart(GOOD); eq(got + 1, messages.got); eq(null, asks.peek());
        ui(noAnswer::run); has(none);
        messages.answer = yes;
        let.countDown(); on.join(10_000); search(); has("|Messages\n7 new|");   // late, but it is what is true now
        search(); has(two); eq(got + 2, messages.got); eq(0, messages.held);    // once more, for the times it was not asked
        ownThread = false; messages = null; unread = 0; minute(); has(none);
        missing.add(HomeActivity.SHARING); restart(GOOD); key(HOME); has("|YouTube|Games|");
    }
    /** That app tells Android so many times that its number changed. */
    static void saysSo(int times) throws Exception {
        ui(() -> { for (int i = 0; i < times; i++) ((android.database.ContentObserver) get("changed")).onChange(false); });
    }

    /** From the Home key to this button, with the fewest arrows. */
    static void to(String id) throws Exception {
        key(HOME);
        if (Board.more(id)) { walk(Board.MORE); key(OK); eq(MINE, lit()); }
        walk(id);
    }
    static void walk(String id) throws Exception {
        Map<String, String> before = new HashMap<>();
        Map<String, Integer> how = new HashMap<>();
        String start = get("homeId") + " " + get("below"), end = null;
        Deque<String> todo = new ArrayDeque<>(List.of(start));
        while (end == null && !todo.isEmpty()) {
            String at = todo.poll();
            String[] a = at.split(" ");
            if (a[0].equals(id)) { end = at; break; }
            for (int k = 0; k < 4; k++) {
                String n = Board.next(a[0], k, a[1], (boolean) get("four"), (boolean) get("outlook")), next = n + " " + Board.below(n, a[1]);
                if (!next.equals(start) && !before.containsKey(next)) { before.put(next, at); how.put(next, k); todo.add(next); }
            }
        }
        if (end == null) throw new AssertionError("no way to " + id);
        List<Integer> keys = new ArrayList<>();
        for (String at = end; !at.equals(start); at = before.get(at)) keys.add(0, new int[] {L, U, R, D}[how.get(at)]);
        for (int k : keys) key(k);
        eq(id, get("homeId")); eq(true, ui().piece(id).isSelected());
    }

    /** Shaking hands: a second OK or Back within half a second, on each screen. */
    static void steady() throws Exception {
        final int A = KeyEvent.KEYCODE_BUTTON_A, B = KeyEvent.KEYCODE_BUTTON_B;
        for (int i = 0; i < 3; i++) Pictures.jpeg(new File(own, "Photo " + i + ".jpg"), Pictures.scene(800, 600), 1);
        kin("One.mp4", 0, 10); kin("Two.jpg", 800, 12);
        restart(GOOD); key(HOME);
        for (int second : new int[] {OK, A}) {
            int opens = opened.size();
            between = 600; key(HOME); walk(Board.YOUTUBE); key(OK); between = 100; key(second, second, second); eq(opens + 1, opened.size());   // home
            between = 200; key(second); eq(opens + 2, opened.size());   // half a second after the one that counted
            between = 600; to(Board.FIREPLACE);
            key(OK); eq(true, burning()); between = 499; key(second); eq(true, burning());
            between = 1; key(second); eq(false, burning());   // and now it counts
            between = 600; to(Board.MINE);
            key(OK); between = 100; key(second); search(); has("Play photos");   // the list
            between = 600; key(OK); opened(); eq(HomeActivity.SHOW, get("screen")); eq("", all());
            key(OK); has("Paused"); between = 100; key(second); has("Paused");   // the slideshow
            between = 600; key(second); eq("", all());
            key(HOME); walk(Board.PHOTO); key(OK); opened(); key(L); opened(); lights();
            key(OK); has("Paused"); between = 100; key(second); has("Paused");   // a family video
            // Arrows are as quick as ever
            between = 10; key(R); opened(); eq("Two.jpg", photo()); key(L); opened(); eq("One.mp4", photo());
            between = 600; key(HOME); walk(Board.YOUTUBE); between = 10; key(R, R); eq("Fireplace", lit()); key(L, L); eq("YouTube", lit());
            between = 600;
        }
        for (int second : new int[] {BACK, B}) {
            to(Board.MINE);
            key(OK); search(); key(OK); opened(); eq(HomeActivity.SHOW, get("screen"));
            key(BACK); search(); between = 100; key(second, second); eq(HomeActivity.VIDEOS, get("screen"));
            between = 600; key(second); eq(HomeActivity.HOME, get("screen")); eq(MINE, lit());
            key(second); eq("More", lit());                   // two pages back
            key(HOME); walk(Board.PHOTO);
            // Back and OK do not hold each other up
            between = 10; key(OK); opened(); key(second); eq(HomeActivity.HOME, get("screen")); between = 600; key(HOME);
        }
        for (File f : new File(own, "Family").listFiles()) f.delete();
        new File(own, "Family").delete();
        for (int i = 0; i < 3; i++) new File(own, "Photo " + i + ".jpg").delete();
        missing.addAll(List.of(HelpJob.TAILSCALE, HomeActivity.GAMES));
        restart(GOOD); key(HOME);
    }

    /** From now on the frame gets its photos; until now nobody answered. */
    static void hang() throws Exception { walls = true; ui(() -> set(HomeActivity.class, home, "mounting", false)); }
    /** The next photo in the frame: its timer fires. */
    static void turn() throws Exception { eq(true, later.remove(get("nextWall"))); ui(((Runnable) get("nextWall"))::run); }
    static Piece wall() { return ui().piece(Board.PHOTO); }
    static String hangs() throws Exception {
        if (wall().hanging() == null) return "lake";
        for (var b : wall().hanging().photos) eq(false, b.isRecycled());
        return ((File) get("hangs")).getName() + (wall().hanging().photos.length == 2 ? " and " + ((List<Videos.Video>) get("wall")).get((int) get("wallAt")).file.getName() : "");
    }
    static File own(String name, int w, int h, int day) throws Exception {
        File f = new File(own, name);
        Pictures.jpeg(f, Pictures.scene(w, h), 1);
        f.setLastModified(new GregorianCalendar(2026, Calendar.DECEMBER, day, 12, 0).getTimeInMillis());
        return f;
    }

    /** The photos in the frame on the home screen, and pictures of the home screen in each state. */
    static void frameOnTheWall() throws Exception {
        missing.clear(); missing.add(HomeActivity.SHARING); vpn = true; bt = true; hang(); later.clear();
        internetTime = new GregorianCalendar(2026, Calendar.DECEMBER, 27, 19, 51).getTimeInMillis();
        for (File f : own.listFiles()) f.delete();
        restart(GOOD); key(HOME); eq("lake", hangs()); eq(0, wall().slides()); has("|My photos|"); eq(false, later.contains(get("nextWall")));
        shot("home-1-no-photos");
        key(U); shot("home-2-no-photos-chosen");
        restart(null); key(HOME); shot("home-3-no-wifi"); key(L); shot("home-4-no-wifi-frame");
        restart(LOGIN); key(HOME); shot("home-5-login-page");
        restart(NEW); since += 60_000; ui(() -> cb.onCapabilitiesChanged(new Network(1), net(NEW))); key(HOME); has("Wi-Fi\nNo internet|"); shot("home-6-no-internet");

        // My own, the newest first, round and round
        restart(GOOD);
        own("Wide.jpg", 1920, 1080, 20); own("Four to three.jpg", 1600, 1200, 19); own("Up 1.jpg", 900, 1200, 18); own("Up 2.jpg", 900, 1200, 17);
        own("Up 3.jpg", 600, 1200, 16); own("Long.jpg", 2400, 600, 15);
        Files.write(new File(own, "Broken.jpg").toPath(), "no".getBytes()); new File(own, "Broken.jpg").setLastModified(1_700_000_000_000L);
        key(HOME); eq("Wide.jpg", hangs()); shot("home-7-photo-fills");
        String[] round = {"Four to three.jpg", "Up 1.jpg and Up 2.jpg", "Up 3.jpg", "Long.jpg", "Wide.jpg"};
        for (int i = 0; i < 12; i++) {
            Piece.Slide old = wall().hanging();
            turn(); eq(round[i % 5], hangs());
            eq(true, wall().slides() <= 2);                   // at most the one that goes and the one that comes
            for (var b : wall().hanging().photos) eq(true, b.getWidth() <= Mount.WIDE && b.getHeight() <= Mount.HIGH);
            turnedOver(); eq(1, wall().slides());
            if (i == 0) shot("home-8-photo-whole");
            if (i == 1) shot("home-9-two-upright");
            if (i == 2) shot("home-10-one-upright");
            for (var b : old.photos) eq(true, b.isRecycled());
        }
        eq(0, alive());                                       // the large ones are given back at once
        key(U); shot("home-11-upright-chosen"); key(D);

        // On More and on a page of words it stays; the timer does nothing there
        Piece.Slide there = wall().hanging(); String name = hangs();
        to(Board.MORE); key(OK); turn(); key(BACK); eq(true, there == wall().hanging()); eq(name, hangs());
        to(Board.AIR); key(OK); has("Use the same Wi-Fi"); key(BACK); eq(true, there == wall().hanging());
        // Photos over the whole screen, and other apps: it is given back first
        to(Board.MINE); key(OK); search(); key(OK); opened(); for (var b : there.photos) eq(true, b.isRecycled());
        key(HOME); eq("Wide.jpg", hangs()); there = wall().hanging();
        ui(() -> home.go(false)); for (var b : there.photos) eq(true, b.isRecycled()); eq(0, wall().slides());
        ui(((Runnable) get("nextWall"))::run); eq(0, wall().slides());   // a late timer
        ui(() -> home.go(true)); eq("Wide.jpg", hangs());
        since += 10 * 60_000; restNow(); eq(true, frame()); key(L); eq(false, frame()); eq("Wide.jpg", hangs()); eq(0, alive());
        // Deleted while it hangs: gone when the home screen is opened again
        new File(own, "Wide.jpg").delete(); eq("Wide.jpg", hangs()); key(HOME); eq("Four to three.jpg", hangs());
        // No permission: the drawing
        mayRead = false; key(HOME); eq("lake", hangs()); mayRead = true;

        // The family's: the new ones first, and only theirs
        kept.remove("seen");
        kin("Garden.jpg", 1600, 22); kin("Snow.jpg", 1600, 23); kin("Cat.jpg", 1600, 24); kin("Film.mp4", 0, 21);
        key(HOME); eq("Cat.jpg", hangs()); eq("4 new photos", lit()); shot("home-12-new-photos");
        key(D); eq("YouTube", lit()); shot("home-13-new-photos-youtube");
        turn(); eq("Snow.jpg", hangs()); turn(); eq("Garden.jpg", hangs()); turn(); eq("Cat.jpg", hangs());
        key(HOME); key(OK); opened(); second(); key(L); opened(); second(); key(BACK); has("|2 new photos|");   // hanging there is not seeing
        for (File f : new File(own, "Family").listFiles()) f.delete();
        key(HOME); has("|My photos|"); eq("Four to three.jpg", hangs());

        // The other choices, one picture each
        for (File f : own.listFiles()) if (f.isFile()) f.delete();
        key(HOME); playlist = "https://www.youtube.com/playlist?list=PLmadeup"; key(HOME); shot("home-14-videos-for-you");
        key(R); shot("home-15-videos-for-you-chosen"); key(R); shot("home-16-games-chosen"); key(R); shot("home-17-fireplace-chosen");
        key(U); shot("home-18-more-chosen"); key(L); shot("home-26-airplay-chosen"); key(U); shot("home-19-tailscale-chosen"); key(U); shot("home-20-bluetooth-chosen");
        vpn = false; bt = false; restart(GOOD); to(Board.WIFI); shot("home-21-wifi-chosen"); vpn = true; bt = true; restart(GOOD);
        to(Board.MINE); shot("more-1"); key(U); shot("more-2-home-chosen"); key(D, R); shot("more-3-airplay-chosen"); key(D, R); shot("more-4-party-chosen");
        hours = "24"; key(HOME); has("19:51|"); shot("home-22-24-hours"); hours = "12";
        internetTime = new GregorianCalendar(2026, Calendar.SEPTEMBER, 30, 12, 59).getTimeInMillis(); key(HOME); has("12:59 PM|Wednesday|30 September|"); shot("home-23-widest-date");
        internetTime = 0; key(HOME); has("|||"); shot("home-24-no-time");
        internetTime = new GregorianCalendar(2026, Calendar.DECEMBER, 27, 19, 51).getTimeInMillis();
        key(HOME); playlist = null; key(HOME, R); shot("home-27-three-games-chosen"); key(R); shot("home-28-three-fireplace-chosen"); walls = false; key(HOME);
    }
    /** The change to the next photo is over and has been drawn. */
    static void turnedOver() throws Exception {
        if (wall().slides() == 2) { ui(() -> { set(Piece.class, wall(), "since", android.os.SystemClock.uptimeMillis() - Mount.FADE - 1); wall().invalidate(); }); shot("fade"); new File(out, "fade.png").delete(); }
    }

    /** What the weather service says, made up. */
    static String says(String now, String warnings, String more) {
        return "{\"type\":\"Feature\",\"id\":\"on-99\",\"properties\":{" + more + "\"warnings\":[" + warnings + "],\"currentConditions\":{" + now + "},"
                + "\"forecastGroup\":{\"forecasts\":[{\"abbreviatedForecast\":{\"icon\":{\"value\":12},\"textSummary\":{\"en\":\"Chance of showers\",\"fr\":\"x\"}}},"
                + "{\"abbreviatedForecast\":{\"icon\":{\"value\":0},\"textSummary\":{\"en\":\"Sunny\"}}}]}}}";
    }
    static String is(String degrees, String condition) {
        return "\"temperature\":{\"units\":{\"en\":\"C\"},\"value\":{\"en\":" + degrees + ",\"fr\":" + degrees + "}},\"condition\":" + (condition == null ? "null" : "{\"en\":\"" + condition + "\"}");
    }
    static final long NOON = java.time.Instant.parse("2026-12-27T20:00:00Z").toEpochMilli();
    static String reads(String answer) {
        Weather w = Weather.read(answer, NOON);
        return w == null ? null : w.degrees + "|" + w.words + "|" + w.icon;
    }

    static void weather() throws Exception {
        for (String ok : List.of("on-99", "on-1", "qc-1234")) eq(ok, Weather.town(ok));
        for (String no : new String[] {null, "", "bc-", "ON-99", "bc-12345", "on99", "on-99 ", " on-99", "on-99\n", "b-1", "bcd-1", "bc-1a", "on-99?x=1", "../on-99", "bc-\u0661"}) eq(null, Weather.town(no));
        eq("https://api.weather.gc.ca/collections/citypageweather-realtime/items/on-99?f=json&lang=en", Weather.address("on-99"));

        // Reading it
        eq("7\u00b0|Rain|rain", reads(says(is("7.4", "Light Rain"), "", "")));
        eq("7\u00b0|Showers|rain", reads(says(is("7.4", null), "", "")));         // no word for now: the first forecast
        eq("8\u00b0|Showers|rain", reads(says(is("7.5", ""), "", "")));
        eq("7\u00b0|null|null", reads(says(is("7", "Something odd"), "", "")));   // an unknown word: only the temperature
        eq("\u22123\u00b0|Snow|snow", reads(says(is("-2.6", "Light Snow"), "", "")));
        eq("0\u00b0|Cloudy|cloud", reads(says(is("-0.4", "Mostly Cloudy"), "", "")));
        eq("12\u00b0|Clear|sun", reads(says(is("\"12\"", "Clear"), "", "")));
        eq("12\u00b0|Clear|moon", reads(says(is("12", "Clear") + ",\"iconCode\":{\"value\":30}", "", "")));
        for (String[] x : new String[][] {{"Partly Cloudy", "Some cloud"}, {"Mainly Sunny", "Sunny"}, {"Rain or snow", "Sleet"}, {"Freezing Drizzle", "Icy rain"}, {"Thunderstorm with light rain", "Thunder"},
                {"Fog", "Fog"}, {"Drizzle", "Drizzle"}, {"Light Rainshower", null}, {"Chance of flurries", "Snow"}, {"A mix of sun and cloud", "Some cloud"}, {"Overcast", "Cloudy"}, {"Smoke", "Smoke"}, {"Mist", "Fog"}})
            eq(x[1], Weather.shorten(x[0], false) == null ? null : Weather.shorten(x[0], false)[0]);
        for (String no : new String[] {null, "", "{}", "[]", "no json", "{\"properties\":null}", "{\"properties\":{}}", says("", "", ""), says(is("null", "Rain"), "", ""), says(is("\"M\"", "Rain"), "", ""),
                says(is("999", "Rain"), "", ""), says(is("7", "Rain"), "", "").substring(0, 150), "[".repeat(150_000)}) eq(null, reads(no));
        // Old
        eq("7\u00b0|Rain|rain", reads(says(is("7", "Rain"), "", "\"lastUpdated\":\"2026-12-27T17:00:01Z\",")));
        eq(null, reads(says(is("7", "Rain"), "", "\"lastUpdated\":\"2026-12-27T16:59:59Z\",")));
        eq(3_600_000L, Weather.read(says(is("7", "Rain"), "", "\"lastUpdated\":\"2026-12-27T19:00:00Z\","), NOON).age);

        // Warnings are left out, and without a temperature there is nothing to show
        String wind = "{\"description\":{\"en\":\"YELLOW WARNING - WIND\"},\"alertColourLevel\":{\"en\":\"yellow\"},\"expiryTime\":{\"en\":\"2026-12-28T09:00:00Z\"}}";
        eq("7\u00b0|Rain|rain", reads(says(is("7", "Rain"), wind, "")));
        eq(null, reads(says("", wind, "")));

        // On the home screen. Not set, or set wrongly: nothing is asked and nothing is said
        askedWeather = 0; hang();
        for (String no : new String[] {null, "Toronto"}) { town = no; restart(GOOD); key(HOME); eq(0, askedWeather); has("|Sunday|27 December|"); }
        to(Board.MINE); eq(false, all().contains("Weather"));
        answer = says(is("7.4", "Light Rain"), "", ""); town = "on-99";
        key(HOME); eq(1, askedWeather); has("|Sunday 27 Dec||"); has("|7\u00b0\nRain|"); shot("weather-1");
        minute(); key(HOME); to(Board.MINE); eq(1, askedWeather); has("|Weather: Environment and Climate Change Canada|"); shot("more-5-with-weather");
        key(HOME); since += Weather.EVERY - 1; minute(); eq(1, askedWeather); since += 1;
        // Only while the home screen shows, and with internet
        walk(Board.AIR); key(OK); has("Use the same Wi-Fi"); minute(); eq(1, askedWeather);
        ui(() -> home.go(false)); eq(1, askedWeather); ui(() -> home.go(true)); eq(1, askedWeather);
        ui(() -> cb.onLost(new Network(1))); key(HOME); minute(); eq(1, askedWeather); has("7\u00b0\nRain|");
        answer = says(is("-12", null), wind, "");
        ui(() -> cb.onCapabilitiesChanged(new Network(1), net(GOOD))); eq(2, askedWeather); has("\u221212\u00b0\nShowers|"); eq(false, all().contains("arning")); shot("weather-2");
        // It fails: the last one stays for three hours, asked again every five minutes, and nothing is said
        long told = since; answer = null;
        since += Weather.EVERY; minute(); eq(3, askedWeather); since += Weather.AGAIN - 1; minute(); eq(3, askedWeather); since += 1; minute(); eq(4, askedWeather);
        since = told + Weather.OLD; minute(); has("Showers"); since += 1; minute(); eq(false, all().contains("Showers")); has("|Sunday 27 Dec||"); has("|Weather|"); shot("weather-0-not-known");
        // An answer that is two hours old already is shown for one more
        since += Weather.AGAIN; answer = says(is("5", "Sunny"), "", "\"lastUpdated\":\"" + java.time.Instant.ofEpochMilli(internetTime - 7_200_000) + "\",");
        minute(); has("5\u00b0\nSunny|"); answer = null; since += 3_600_000; minute(); has("5\u00b0"); since += 1; minute(); eq(false, all().contains("5\u00b0"));
        // Another town: the old weather goes at once
        answer = says(is("1", "Fog"), "", ""); since += Weather.AGAIN; minute(); has("1\u00b0\nFog|"); answer = null; town = "bc-20"; int asks = askedWeather;
        minute(); eq(asks + 1, askedWeather); eq(false, all().contains("Fog"));
        int i = 3;
        for (String[] x : new String[][] {{"-21", "Partly Cloudy"}, {"0", "Sunny"}, {"3", "Snow"}, {"18", "Odd"}, {"4", "Freezing rain"}, {"9", "Fog"}, {"11", "Thunderstorm"}, {"-8", "Clear\"},\"iconCode\":{\"value\":30},\"x\":{\"y\":\""}}) {
            answer = says(is(x[0], x[1]), "", ""); since += Weather.EVERY; minute(); shot("weather-" + i++);
        }
        week();
        town = answer = null; walls = false; restart(GOOD); key(HOME);
    }

    /** One line of the forecast: "Monday", "Monday night". words or degrees may be null. */
    static String part(String name, String first, String words, String degrees) {
        return "{\"period\":{\"textForecastName\":{\"en\":\"" + first + "\"},\"value\":{\"en\":\"" + name + "\",\"fr\":\"x\"}},"
                + "\"abbreviatedForecast\":{\"icon\":{\"value\":12},\"textSummary\":{\"en\":" + (words == null ? "null" : "\"" + words + "\"") + "}},"
                + "\"temperatures\":{\"temperature\":[" + (degrees == null ? "" : "{\"class\":{\"en\":\"high\"},\"value\":{\"en\":" + degrees + "}}") + "]}}";
    }
    static String forecast(String now, String... parts) {
        return "{\"properties\":{\"name\":{\"en\":\"Maple Harbour\",\"fr\":\"x\"},\"currentConditions\":{" + now + "},\"warnings\":[{\"description\":{\"en\":\"YELLOW WARNING - WIND\"}}],"
                + "\"forecastGroup\":{\"forecasts\":[" + String.join(",", parts) + "]}}}";
    }
    static String[] from(int first, boolean evening, String[] words, int[] high, int[] low) {
        String[] week = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        List<String> l = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            String d = week[(first + i) % 7];
            if (i > 0 || !evening) l.add(part(d, i == 0 ? "Today" : d, words[i], "" + high[i]));
            if (i < 6) l.add(part(d + " night", i == 0 ? "Tonight" : d + " night", "Clear", "" + low[i]));
        }
        return l.toArray(new String[0]);
    }
    static String days(String answer) {
        Weather w = Weather.read(answer, NOON);
        StringBuilder b = new StringBuilder(w.place + ":");
        for (Weather.Day d : w.days) b.append(' ').append(d.name).append(',').append(d.degrees).append(',').append(d.words).append(',').append(d.icon).append(',').append(d.night);
        return b.toString();
    }

    /** The button for the week's weather, and its page. */
    static void week() throws Exception {
        String[] rain = {"Rain", "A few showers", "Periods of rain", "A mix of sun and cloud", "Sunny", "Cloudy", "Periods of snow"};
        int[] high = {8, 8, 7, 7, 6, 5, 1}, low = {6, 2, 6, 4, 2, -3, 0};
        String day = forecast(is("8.1", "Light Rain"), from(0, false, rain, high, low)), evening = forecast(is("6", "Cloudy"), from(0, true, rain, high, low));
        eq("Maple Harbour: Today,8\u00b0,Rain,rain,6\u00b0 Tue,8\u00b0,Showers,rain,2\u00b0 Wed,7\u00b0,Rain,rain,6\u00b0 Thu,7\u00b0,Some cloud,part,4\u00b0"
                + " Fri,6\u00b0,Sunny,sun,2\u00b0 Sat,5\u00b0,Cloudy,cloud,\u22123\u00b0 Sun,1\u00b0,Snow,snow,null", days(day));
        // The day is over: tonight, then six days. A night never goes to the wrong day
        eq(true, days(evening).startsWith("Maple Harbour: Tonight,6\u00b0,Clear,moon,null Tue,8\u00b0,Showers,rain,2\u00b0 "));
        eq(7, Weather.read(evening, NOON).days.size());
        // Things that are missing leave only themselves out, and never more than seven days
        eq("Maple Harbour: Mon,null,null,null,null Tue,3\u00b0,null,null,null", days(forecast(is("8", "Rain"), part("Monday", "Monday", null, null), "{}", "null", "7", part("Tuesday", "Tuesday", "Odd", "3"))));
        String[] many = new String[12]; Arrays.fill(many, part("Friday", "Friday", "Rain", "3")); eq(7, Weather.read(forecast(is("8", "Rain"), many), NOON).days.size());
        // The town does not say how warm it is now: the week is there all the same
        eq(null, Weather.read(forecast("", from(0, false, rain, high, low)), NOON).degrees);
        eq(true, days(forecast("", from(0, false, rain, high, low))).contains("Tue,8"));

        long was = internetTime;
        internetTime = java.time.Instant.parse("2026-12-28T20:00:00Z").toEpochMilli();
        // Its name: above the rows, a new one within a minute, and not on other pages
        for (String none : new String[] {null, "", "  "}) { called = none; key(HOME); eq(false, all().contains("Projector")); }
        called = "Projector Maple"; key(HOME); has("Projector Maple|"); shot("name-1"); walk(Board.WIFI); shot("name-2-wifi-chosen"); walk(Board.TAILSCALE); shot("name-3-tailscale-chosen");
        to(Board.MINE); eq(false, all().contains("Projector")); key(HOME);
        called = "The big projector in the living room"; minute(); has("living room|"); shot("name-4-long");
        called = "Projector Birch"; minute(); has("Projector Birch|");
        answer = day; since += Weather.EVERY; key(HOME); minute(); has("|8\u00b0\nRain|"); shot("week-0-button");
        walk(Board.WEATHER); eq("8\u00b0 Rain", lit()); shot("week-1-button-chosen");
        int asks = askedWeather;
        key(OK); eq(HomeActivity.WEEK, get("screen")); eq("Home", lit()); shot("week-2");
        has("Maple Harbour|"); has("|Today|"); has("|Sun|"); has("|Some cloud|"); has("|\u22123\u00b0|"); eq(false, all().contains("ARNING")); eq(asks, askedWeather);
        // The arrows do nothing, Back goes back to the button, OK and Home go home
        key(L, U, R, D); eq(HomeActivity.WEEK, get("screen")); eq("Home", lit());
        key(KeyEvent.KEYCODE_BACK); eq(HomeActivity.HOME, get("screen")); eq(Board.WEATHER, get("homeId"));
        key(OK); eq(HomeActivity.WEEK, get("screen")); key(OK); eq(HomeActivity.HOME, get("screen")); eq(Board.YOUTUBE, get("homeId"));
        walk(Board.WEATHER); key(OK); key(HOME); eq(HomeActivity.HOME, get("screen"));
        // A new forecast comes while it is read; another app and back
        walk(Board.WEATHER); key(OK); answer = evening; since += Weather.EVERY; minute(); eq(asks + 1, askedWeather); has("|Tonight|"); eq("Home", lit()); shot("week-3-evening");
        ui(() -> home.go(false)); ui(() -> home.go(true)); eq(HomeActivity.WEEK, get("screen")); has("|Tonight|");
        // The widest there is
        String[] wide = {"Ice pellets", "Freezing rain", "Thunderstorm", "A mix of sun and cloud", "Fog", "Tornado", "Drizzle"};
        answer = forecast(is("-38", "Thunderstorm"), from(1, false, wide, new int[] {-28, -28, -28, -28, -28, -28, -28}, new int[] {-38, -38, -38, -38, -38, -38, -38}));
        since += Weather.EVERY; minute(); has("|\u221228\u00b0|"); shot("week-4-widest"); key(KeyEvent.KEYCODE_BACK); shot("week-5-widest-button");
        // It is not known: the button stays where it is and its page says so
        answer = null; since += Weather.OLD + 1; minute(); has("|Weather|"); shot("week-6-button-not-known");
        key(OK); has("The forecast is not here yet."); eq("Home", lit()); shot("week-7-not-known");
        answer = day; since += Weather.AGAIN; minute(); has("|Today|"); key(KeyEvent.KEYCODE_BACK);
        // The owner takes the town away while its button is chosen
        eq(Board.WEATHER, get("homeId")); town = null; walk(Board.MORE); key(OK, KeyEvent.KEYCODE_BACK); has("|Monday|28 December|"); eq(false, all().contains("8\u00b0"));
        internetTime = was; called = null;
    }

    /** The question itself, to a server on this Mac. */
    static void asks() throws Exception {
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; }));
        List<String> asked = Collections.synchronizedList(new ArrayList<>());
        server.createContext("/", x -> {
            String p = x.getRequestURI().getPath();
            asked.add(p + " " + new TreeMap<>(x.getRequestHeaders()));
            byte[] b = "{\"a\":\"\u00b0\"}".getBytes("UTF-8");
            try {
                if (p.equals("/moved")) { x.getResponseHeaders().set("Location", "/good"); x.sendResponseHeaders(302, -1); }
                else if (p.equals("/none")) { x.sendResponseHeaders(404, b.length); x.getResponseBody().write(b); }
                else if (p.equals("/large")) { x.sendResponseHeaders(200, Weather.LIMIT + 1); x.getResponseBody().write(new byte[Weather.LIMIT + 1]); }
                else if (p.equals("/endless")) { x.sendResponseHeaders(200, 0); while (true) x.getResponseBody().write(new byte[50_000]); }
                else if (p.equals("/slow")) { x.sendResponseHeaders(200, 0); while (true) { x.getResponseBody().write(' '); x.getResponseBody().flush(); Thread.sleep(50); } }
                else if (p.equals("/silent")) Thread.sleep(60_000);
                else { x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); }
            } catch (Exception e) { /* it hung up */ }
            x.close();
        });
        server.start();
        java.util.function.Function<String, String> ask = p -> {
            try { return Weather.ask((java.net.HttpURLConnection) new java.net.URL("http://127.0.0.1:" + server.getAddress().getPort() + p).openConnection(java.net.Proxy.NO_PROXY), 1000); }
            catch (java.io.IOException e) { throw new IllegalStateException(e); }
        };
        eq("{\"a\":\"\u00b0\"}", ask.apply("/good"));
        String sent = asked.get(0).toLowerCase(Locale.ROOT);
        eq(true, sent.contains("user-agent=[home-screen]")); eq(false, sent.contains("java") || sent.contains("cookie") || sent.contains("referer"));
        eq(null, ask.apply("/moved")); eq(2, asked.size());   // it did not go there
        eq(null, ask.apply("/none")); eq(null, ask.apply("/large")); eq(null, ask.apply("/endless"));
        for (String p : List.of("/slow", "/silent")) {
            long t = System.nanoTime(); eq(null, ask.apply(p)); eq(true, System.nanoTime() - t < 3_000_000_000L);
        }
        server.stop(0);
        eq(null, ask.apply("/good"));                         // nobody there
    }

    static File scene(String name, int w, int h) throws Exception {
        File f = new File(own, "Scenes/" + name);
        f.getParentFile().mkdirs();
        if (w == 0) Files.write(f.toPath(), new byte[] {1}); else Pictures.jpeg(f, Pictures.scene(w, h), 1);
        return f;
    }
    /** The scene that is on, in full, and nothing else in memory. */
    static String scene() throws Exception {
        String key = (String) kept.get("fire");
        eq(true, burning()); eq(0f, flames().black());
        boolean picture = Photos.isPhoto(key);
        eq(picture ? 0 : 1, open); eq(picture ? 1 : 0, alive());
        eq(picture ? View.VISIBLE : View.GONE, flames().getChildAt(1).getVisibility());
        eq(true, key.endsWith(picture ? ((Fires) get("fires")).now().getName() : burns()));
        return key;
    }
    /** Three seconds: any change is over. */
    static void settle() throws Exception { for (int i = 0; i < 30; i++) later(100); }
    /** 45 seconds are over, if a picture is waiting for them. */
    static boolean waits() throws Exception { return sceneIn == 45_000; }
    static void time45() throws Exception { eq(45_000L, sceneIn); sceneIn = -1; ui(((Runnable) get("nextScene"))::run); }

    /** Relax: the fires, then the scenes. */
    static void relax() throws Exception {
        for (File f : own.listFiles()) f.delete();
        kept.remove("fire"); played.clear(); mostOpen = 0; later.clear();
        file(own, "Fireplace 1.mp4", 21); file(own, "Fireplace 2.mp4", 22);
        // Nothing that can be read: as before
        new File(own, "Scenes").mkdirs(); Files.write(new File(own, "Scenes/readme.txt").toPath(), new byte[] {1});
        restart(GOOD); to(Board.FIREPLACE); eq("Fireplace", lit()); key(OK); lights(); eq("Fireplace 1.mp4", burns()); eq(true, flames().hint()); eq(null, flames().name()); eq(false, waits());
        key(BACK); eq("Fireplace", lit());

        scene("2 Pier.mp4", 0, 0); scene("10 Moonlight.jpg", 1600, 900);
        eq("Fireplace", lit()); minute(); eq("Fireplace", lit());   // not under someone's hand
        scene("11 Sixteen to ten.jpg", 1600, 1000); scene("12 Sunflowers.jpg", 1500, 2000); scene("13 A very long name of a painting that goes on and on for ever and does not end.jpg", 3000, 800);
        to(Board.FIREPLACE); eq("Relax", lit()); shot("relax-1-button");

        // The fires first, then the scenes, in one circle
        key(OK); lights(); eq("Fireplace 1", flames().name()); settle(); eq("Fireplace 1.mp4", scene()); eq(false, waits());
        String[] circle = {"Fireplace 1.mp4", "Fireplace 2.mp4", "Scenes/2 Pier.mp4", "Scenes/10 Moonlight.jpg", "Scenes/11 Sixteen to ten.jpg", "Scenes/12 Sunflowers.jpg", null};
        String[] names = {"Fireplace 1", "Fireplace 2", "Pier", "Moonlight", "Sixteen to ten", "Sunflowers", null};
        for (int i = 1; i < 16; i++) {
            key(R); eq(names[i % 7] == null ? "A very" : names[i % 7], names[i % 7] == null ? flames().name().substring(0, 6) : flames().name());
            settle(); if (circle[i % 7] != null) eq(circle[i % 7], scene()); else scene();
            eq(i % 7 > 2, waits());
            if (i < 7 && i > 2) shot("relax-" + (i - 1)); 
            later(1_100); eq(null, flames().name());          // four seconds
        }
        for (int i = 14; i > 6; i--) { key(L); settle(); if (circle[i % 7] != null) eq(circle[i % 7], scene()); }
        eq("Fireplace 1.mp4", scene());

        // Shapes: nearly 16:9 fills the screen, others are whole on black
        for (String[] x : new String[][] {{"relax-2", "f"}, {"relax-3", "f"}, {"relax-4", "w"}, {"relax-5", "w"}}) {
            boolean black = Pictures.at(new File(out, x[0] + ".png"), 30, 20).equals("black");
            eq(x[1].equals("w"), black);
        }

        // By itself from picture to picture, slowly; never to a video
        key(L, L, L, L); settle(); eq("Scenes/10 Moonlight.jpg", scene());
        for (String want : new String[] {"11 Sixteen to ten.jpg", "12 Sunflowers.jpg", null, "10 Moonlight.jpg", "11 Sixteen to ten.jpg"}) {
            time45(); eq(true, flames().hint());
            later(600); float b = flames().black(); eq(true, b > 0.4 && b < 0.6);   // half way down after 0.6 seconds
            settle(); if (want != null) eq("Scenes/" + want, scene()); else scene();
        }
        // There and back at once: it is not read again, and its 45 seconds begin again
        int read = handed.size(); key(R, L); eq(true, waits()); settle(); eq("Scenes/11 Sixteen to ten.jpg", scene()); eq(read, handed.size());
        // Quick presses: only the last one is read
        key(L, R, R); settle(); eq("Scenes/12 Sunflowers.jpg", scene()); eq(read + 1, handed.size());
        // Away while a picture is being read: it is given back when it comes
        slowRead = true;
        key(L); settle(); eq(1f, flames().black()); eq(0, alive()); key(L); settle(); eq(2, reads.size());
        for (Runnable r : reads) ui(r::run); reads.clear(); eq(1, alive()); settle(); slowRead = false; eq("Scenes/10 Moonlight.jpg", scene());
        slowRead = true; key(R); settle(); Runnable late = reads.remove(0); key(BACK); ui(late::run); eq(0, alive()); slowRead = false;
        eq("Relax", lit()); eq(false, waits());

        // Remembered, over another app and a restart of the projector; gone: the first fire
        key(OK); lights(); settle(); eq("Scenes/11 Sixteen to ten.jpg", scene());
        ui(() -> home.go(false)); eq(0, alive()); eq(0, open); eq(false, waits());
        ui(((Runnable) get("nextScene"))::run);               // a late timer
        ui(() -> home.go(true)); lights(); settle(); eq("Scenes/11 Sixteen to ten.jpg", scene());
        key(HOME); eq(0, alive()); ui(() -> home.onCreate(null)); restart(GOOD); to(Board.FIREPLACE); key(OK); lights(); settle(); eq("Scenes/11 Sixteen to ten.jpg", scene());
        // The picture has a bad surface behind it, or none yet
        ui(() -> flames().surfaceDestroyed(flames().surface)); lights(); settle(); eq("Scenes/11 Sixteen to ten.jpg", scene());
        key(BACK); new File(own, "Scenes/11 Sixteen to ten.jpg").delete(); key(OK); lights(); settle(); eq("Fireplace 1.mp4", scene());

        // Broken ones are passed over without a word, and tried again next time
        File bad = scene("11 Bad.jpg", 0, 0);
        key(BACK, OK); lights(); key(L, L, L); settle(); eq("Scenes/10 Moonlight.jpg", scene());   // over the bad one, the same way
        key(R); settle(); eq("Scenes/12 Sunflowers.jpg", scene());
        Pictures.jpeg(bad, Pictures.scene(1600, 900), 1); key(BACK, OK); lights(); settle(); key(L); settle(); eq("Scenes/11 Bad.jpg", scene());
        Files.write(bad.toPath(), new byte[] {1}); key(L); settle(); time45(); settle(); eq("Scenes/12 Sunflowers.jpg", scene());   // also by itself
        broken.add("2 Pier.mp4"); key(L, L, L); settle(); settle(); eq(true, scene().startsWith("Fireplace") || scene().contains("Moonlight")); broken.clear();

        // The volume, the four hours and Back are as with the fires; the scenes are not among one's own videos and photos
        volumes.clear(); key(U, D); eq(List.of(1, -1), volumes); eq(true, awake());
        key(BACK); eq("Relax", lit()); eq(false, awake());
        file(own, "Garden.mp4", 9); to(Board.MINE); key(OK); search(); eq("Garden", lit()); has("1 of 1"); eq(false, all().contains("Play photos"));

        // Only scenes, and none that opens
        for (File f : own.listFiles()) if (f.isFile()) f.delete();
        kept.remove("fire"); to(Board.FIREPLACE); eq("Relax", lit()); key(OK); lights(); settle(); eq("Scenes/2 Pier.mp4", scene());
        key(BACK); for (File f : new File(own, "Scenes").listFiles()) if (Photos.isPhoto(f.getName())) Files.write(f.toPath(), new byte[] {1});
        broken.add("2 Pier.mp4"); key(OK); lights(); for (int i = 0; i < 9; i++) if (flames().stopped == 0) settle(); has("That did not open"); key(OK); eq("Relax", lit()); broken.clear();
        for (File f : new File(own, "Scenes").listFiles()) f.delete(); new File(own, "Scenes").delete();
        key(HOME); has("|Fireplace|"); eq(1, mostOpen); eq(0, tooLarge);
        bt = false; vpn = false; missing.addAll(List.of(HelpJob.TAILSCALE, HomeActivity.GAMES)); internetTime = EVENING; restart(GOOD); key(HOME);
    }
    static Object field(Object o, String f) throws Exception { Field x = o.getClass().getDeclaredField(f); x.setAccessible(true); return x.get(o); }

    static void run(String[] a) throws Exception {
        out = new File(a[1]);
        own = Files.createTempDirectory("movies").toFile();
        camera = Files.createTempDirectory("camera").toFile();
        s = Render.open(a[0]);
        FrameLayout root = (FrameLayout) s.getRootViews().get(0).getViewObject();
        wifi = net(GOOD);
        ui(() -> {
            home = new Home();
            home.root = root;
            var attach = android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
            attach.setAccessible(true);
            attach.invoke(home, root.getContext());
            home.net = new Net();
            home.disks = new Disks(root.getContext());
            home.apps = new Apps(root.getContext());
            set(Activity.class, home, "mApplication", new Application());
            set(Activity.class, home, "mActivityInfo", new ActivityInfo());
            set(Activity.class, home, "mComponent", new android.content.ComponentName("ca.grandroid.hy300.home", "ca.grandroid.hy300.home.HomeActivity"));
            Field f = Activity.class.getDeclaredField("mFragments");
            f.setAccessible(true);
            ((android.app.FragmentController) f.get(home)).attachHost(null);
            set(HomeActivity.class, home, "main", new Handler(Looper.getMainLooper()) {
                @Override public boolean sendMessageAtTime(Message m, long t) {
                    // The photo frame's timer runs whenever the home screen is up: kept apart.
                    try { if (m.getCallback() == get("rest")) { rest = m.getCallback(); return true; }
                          if (m.getCallback() == get("lookFamily")) { folder = m.getCallback(); return true; }
                          if (m.getCallback() == get("noAnswer")) { eq(10_000L, Math.round((t - android.os.SystemClock.uptimeMillis()) / 100.0) * 100); noAnswer = m.getCallback(); return true; }
                          if (m.getCallback() == get("waited")) { waited = m.getCallback(); return true; }
                          if (m.getCallback() == get("fireEnd")) { burnt = m.getCallback(); burntIn = t - android.os.SystemClock.uptimeMillis(); return true; } }
                    catch (Exception e) { throw new IllegalStateException(e); }
                    if (t > android.os.SystemClock.uptimeMillis() + 5000) later.add(m.getCallback());
                    else posted.add(m.getCallback());
                    return true;
                }
            });
            home.onCreate(null);
            home.go(true);
        });

        // Home, with Wi-Fi
        eq("YouTube", lit());
        has("Wi-Fi\nOn|"); has("7:30");
        key(OK);
        eq("app.smarttube.fdroid", last().getComponent().getPackageName());
        key(BACK, BACK);
        eq("YouTube", lit());
        to(Board.HDMI); eq("HDMI", lit());
        key(OK);
        eq("com.softwinner.awlivetv/.MainActivity", last().getComponent().flattenToShortString());
        eq("HDMI1", last().getStringExtra("input_source"));
        eq(true, (last().getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0);
        restart(GOOD); eq("HDMI", lit());                     // back from there: still on More
        to(Board.PICTURE); eq("Picture", lit());
        key(OK);
        eq("com.android.tv.settings/.device.displaysound.aw_displaysound.PictureSettingsActivity",
                last().getComponent().flattenToShortString());
        key(R); eq("Settings", lit());
        key(OK);
        eq("com.htc.htcsettings/com.htc.activity.HomeActivity", last().getComponent().flattenToShortString());
        key(R); eq("Party", lit());
        key(OK);
        eq("ca.grandroid.party.tv", last().getComponent().getPackageName());
        key(HOME); eq("YouTube", lit());

        // An OK press that began in another app does nothing here
        int before = opened.size();
        ui(() -> home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, OK)));
        eq(before, opened.size());

        // Wi-Fi goes and comes while the screen is up
        key(R); eq("Games", lit());
        ui(() -> { cb.onCapabilitiesChanged(new Network(1), net(GOOD)); cb.onLost(new Network(1)); });
        eq("Games", lit());
        has("Wi-Fi\nOff|");
        key(HOME); eq("Wi-Fi", lit()); has("Connect to Wi-Fi|");
        key(OK);
        eq("com.htc.htcsettings/com.htc.activity.WIFIActivity", last().getComponent().flattenToShortString());
        ui(() -> cb.onCapabilitiesChanged(new Network(2), net(GOOD)));
        has("Wi-Fi\nOn|"); eq("Wi-Fi", lit());                // the highlight does not move under someone's hand
        key(HOME); eq("YouTube", lit());
        key(U); eq("My photos", lit());
        restart(null); eq("Wi-Fi", lit()); key(L); eq("Connect to Wi-Fi", lit());   // the frame does what it says
        int pages = opened.size(); key(OK); eq(pages + 1, opened.size());
        eq("com.htc.htcsettings/com.htc.activity.WIFIActivity", last().getComponent().flattenToShortString());

        // A Wi-Fi with a login page, as in a hotel
        // Unplugged on the way there: no time is shown, because the projector's own clock is behind.
        internetTime = 0;
        key(HOME); eq("Wi-Fi", lit());
        eq(false, all().contains(":"));
        ui(() -> cb.onCapabilitiesChanged(new Network(3), net(NEW)));
        has("Wi-Fi\nConnecting|");
        ui(() -> cb.onCapabilitiesChanged(new Network(3), net(LOGIN)));
        has("Wi-Fi\nNo internet|");
        key(HOME); eq("Wi-Fi", lit()); key(L); eq("Log in to Wi-Fi", lit());
        key(OK);
        eq("com.htc.htcsettings/com.htc.activity.WIFIActivity", last().getComponent().flattenToShortString());
        int fresh = Intent.FLAG_ACTIVITY_NO_HISTORY | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK;
        eq(fresh, last().getFlags() & fresh);
        restart(LOGIN); has("Wi-Fi\nNo internet|");      // back without logging in
        key(HOME); has("Log in to Wi-Fi|");
        ui(() -> cb.onCapabilitiesChanged(new Network(3), net(GOOD)));
        has("Wi-Fi\nOn|"); key(HOME); eq("YouTube", lit());   // logged in
        eq(false, all().contains(":"));
        internetTime = EVENING;
        ui(() -> ((BroadcastReceiver) get("clock")).onReceive(home, new Intent(Intent.ACTION_TIME_CHANGED)));
        has("7:30");                                           // the internet has set the clock
        eq(false, all().contains("Log in"));
        restart(GOOD); has("Wi-Fi\nOn|");

        // Just started: wait a little before offering to connect
        eq(0, later.size());
        internetTime = 0;
        ui(() -> { since = 60_000; home.onCreate(null); });
        restart(null);
        key(HOME);
        has("Wi-Fi\nConnecting|"); eq(false, all().contains("Connect to Wi-Fi"));
        eq("YouTube", lit());
        ui(() -> { since = 91_000; waited.run(); });  // 30 seconds later, still nothing
        has("Wi-Fi\nOff|"); eq("YouTube", lit());         // someone has pressed a key: nothing moves
        ui(() -> { since = 60_000; home.onCreate(null); });
        restart(null);
        ui(() -> { set(HomeActivity.class, home, "used", false); since = 91_000; waited.run(); });   // nobody has
        has("Wi-Fi\nOff|"); eq("Wi-Fi", lit());
        ui(() -> { since = 60_000; home.onCreate(null); });
        restart(null);
        ui(() -> cb.onCapabilitiesChanged(new Network(4), net(GOOD)));
        has("Wi-Fi\nOn|"); eq("YouTube", lit());          // the usual start
        ui(() -> { wifiSwitch = false; home.onCreate(null); });
        restart(null); key(HOME);
        eq("Wi-Fi", lit());                                    // Wi-Fi is switched off: offer it at once
        wifiSwitch = true;
        internetTime = EVENING;
        ui(() -> { since = 3_600_000; home.onCreate(null); });
        restart(GOOD);

        // My videos
        to(Board.MINE); key(OK); search();
        has("No photos or videos yet");
        shot("4-my-videos-empty");
        eq("Back", lit());
        key(OK); eq(MINE, lit());
        stick = Files.createTempDirectory("stick").toFile();
        file(stick, "DCIM/Beach day.mp4", 24);
        file(stick, "DCIM/Birthday cake.mp4", 21);
        file(own, "First_snow.mov", 18);
        file(stick, "Films/A film with a very long name that goes on and on and on for ever.mkv", 12);
        file(own, "Garden.mp4", 9);
        file(stick, "The dog.mp4", 4);
        file(stick, "Lake.mp4", 2);
        key(OK); search();
        eq("Beach day", lit());
        has("1 of 7");
        shot("5-my-videos");
        key(U); eq("Beach day", lit());
        key(OK);
        eq("com.softwinner.TvdVideo/.TvdVideoActivity", last().getComponent().flattenToShortString());
        eq(Intent.ACTION_VIEW, last().getAction());
        eq("video/mp4", last().getType());
        eq("file://" + stick + "/DCIM/Beach%20day.mp4", last().getDataString());
        key(D, D, D, D, D); eq("The dog", lit());
        restart(GOOD); search(); eq("The dog", lit());     // back from the player
        key(D, D); eq("Lake", lit());
        has("7 of 7");
        shot("6-my-videos-last");
        new File(stick, "Lake.mp4").delete();
        key(OK); has("That video did not open");
        eq("OK", lit());
        shot("7-message");
        key(OK, OK); search();
        eq("Beach day", lit());
        key(BACK); eq(MINE, lit());
        key(OK, HOME); search(); eq("YouTube", lit());      // Home during a search wins

        // The drive is pulled out during a search: Android closes the search, not the home screen
        to(Board.MINE); asked = 0; pulled = 1;
        key(OK); search();
        eq(2, asked); eq("Beach day", lit());                // it looked again
        key(BACK); pulled = 2;
        key(OK); search();
        eq("First snow", lit()); has("1 of 2");              // the projector's own videos are still there
        shot("12-my-videos-drive-pulled-out");
        key(HOME);

        // Someone took the videos permission away
        mayRead = false; asksAgain = true;
        ui(() -> home.onRequestPermissionsResult(1, new String[] {"x"}, new int[] {PackageManager.PERMISSION_DENIED}));
        has("Open My photos and videos again and choose Allow.");
        key(OK); eq("YouTube", lit());
        asksAgain = false;                                    // Android will not ask any more
        ui(() -> home.onRequestPermissionsResult(1, new String[] {"x"}, new int[] {PackageManager.PERMISSION_DENIED}));
        eq("Open settings", lit());
        shot("13-videos-blocked");
        key(OK);
        eq("android.settings.APPLICATION_DETAILS_SETTINGS", last().getAction());
        eq("package:ca.grandroid.hy300.home", last().getDataString());
        eq("com.android.tv.settings/.device.apps.AppManagementActivity", last().getComponent().flattenToShortString());
        restart(GOOD); eq("Open settings", lit());            // came back without changing it
        mayRead = true;
        restart(GOOD); search(); has(" of 6");                // allowed: straight to the videos
        key(BACK, HOME); eq("YouTube", lit());

        // Missing apps: every button stays, and says it
        String before8 = all();
        missing.addAll(List.of("com.softwinner.awlivetv", "app.smarttube.fdroid", "com.softwinner.TvdVideo",
                "ca.grandroid.party.tv"));
        restart(GOOD); eq(before8, all());
        key(OK); has("YouTube is not installed");
        shot("9-youtube-missing");
        key(BACK); eq("YouTube", lit());
        to(Board.PARTY); key(OK); has("Party is not installed"); key(OK); eq("Party", lit());
        to(Board.HDMI); key(OK); has("That did not open"); key(OK);
        missing.clear(); missing.addAll(Set.of(HelpJob.TAILSCALE, HomeActivity.GAMES, HomeActivity.SHARING));     // they have tests of their own
        restart(GOOD); key(HOME);
        refuse = true;
        key(OK); has("That did not open");
        refuse = false;
        key(OK, HOME);
        airplay();
        photos();
        photoFrame();
        homeClock();
        fireplace();
        familyChanges();
        family();
        forYou();
        messages();
        steady();
        frameOnTheWall();
        weather();
        asks();
        relax();
        missing.remove(HelpJob.TAILSCALE);
        tailscale();
        lookAgain();
        help();
        keepAirplay();
        System.out.println("HomeScreenTest: " + n + " checks passed");
    }
}
