package ca.grandroid.hy300.home;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentProviderClient;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.os.StrictMode;
import android.os.SystemClock;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.KeyEvent;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.IntPredicate;
import java.util.Random;

/**
 * Home screen of projector E, for someone who is not technical.
 * Arrows move, OK opens, Back does nothing here, Home always comes back here.
 * While another app is in front only one thing runs, for a moment every 15
 * minutes: HelpJob. Android itself checks the Wi-Fi; this app only reads the answer.
 */
public class HomeActivity extends Activity {
    static final String YOUTUBE = "app.smarttube.fdroid";
    static final String PARTY = "ca.grandroid.party.tv";
    static final String GAMES = "ca.grandroid.lean";
    /** Our app behind "Messages". */
    static final String SHARING = "ca.grandroid.sharing";
    static final String LAST_FIRE = "fire", SEEN = "seen", PLAYLIST = "home_playlist", TOWN = "home_weather";
    /** Our copy of the AirPlay app, and the original. */
    static final String AIRPLAY = HelpJob.AIRPLAY, AIRPLAY_FIRST = "io.github.jqssun.airplay";
    static final int HOME = 0, VIDEOS = 1, MESSAGE = 2, SHOW = 3, STEPS = 4, FRAME = 5, FIRE = 6, FAMILY = 7, WEEK = 8, DEVICES = 9;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<Network, NetworkCapabilities> wifiNets = new HashMap<>();
    private final Set<Network> vpnNets = new HashSet<>();
    private final Runnable lookAgain = this::lookAgain;
    private final Runnable waited = this::wifiChanged;
    private final Runnable rest = this::rest;
    private final Runnable fireEnd = this::fireEnd, nextScene = this::nextScene;
    private final Runnable lookFamily = this::lookFamily;
    private final Runnable familySeen = this::familySeen;
    private final Runnable askUnread = this::askUnread, noAnswer = () -> showUnread(0);
    private final Frame keys = new Frame();
    private final Runnable sleepAgain = () -> stayAwake(false);
    private final Runnable nextWall = () -> mount(false);
    private final Runnable nextPhoto = () -> stepPhoto(1);
    private Screens ui;
    private int screen = HOME;
    private boolean onWifi, wifiWorks;       // wifiWorks: it reaches the internet, as Android checked
    private long joinedAt;                   // when it came on this Wi-Fi
    private boolean bluetoothOn;
    private boolean started, blocked;  // blocked: the message about the videos permission is up
    private int wifiIs;                      // Logic.OFFLINE and so on
    private long waitUntil;                  // just started: say "Connecting" until then
    private boolean more, built;             // more: the More page is up, not the home screen itself. built: its buttons are there
    private String homeId = Board.YOUTUBE;   // the chosen button on it
    private String below = Board.YOUTUBE;    // where Down leads from the photos
    private boolean four;                    // the row at the bottom has a fourth button: Messages or Videos for you
    private List<Devices.One> devices = Collections.emptyList();   // what is paired, as last looked at
    private int wantDevices;                 // goes up with each look; older answers are dropped
    private boolean outlook;                 // there is a weather button
    private boolean sharing;                 // it is Messages, our own app
    private int unread;                      // messages not opened yet, as that app said last
    private boolean counting, countAgain;    // counting: it is being asked. countAgain: ask once more after that
    private boolean told;                    // it said that something changed, and will be asked in a moment
    private long countNext;                  // not before this: it failed
    private boolean relax;                   // there are scenes besides the fires
    private boolean kin;                     // the frame shows the family's photos, not My photos
    private int okDown;                      // OK key that went down here, so its release counts
    private int padDown;                     // the same for B and Home on a game controller
    private List<Videos.Video> videos = Collections.emptyList();
    private List<Videos.Video> photos = Collections.emptyList();
    private int rowAt, firstRow, scan;       // rows of the list: "Play photos" if there are any, then the videos
    private int photoAt, photoWay;           // the photo on screen or being opened, and which way to look if it fails
    private volatile int wantPhoto;          // goes up with each photo asked for; older answers are dropped
    private boolean front, dark;             // front: nothing is over this app. dark: the photo frame has gone black
    private long quietSince, frameSince;     // last key press, and start of the photo frame
    private FireView fire;                   // while the fireplace burns
    private Fires fires;                     // the ones there are, and the scenes after them
    private boolean named;                   // there are scenes, so the names are shown
    private final Family folder = new Family();
    private Family.Found family = new Family.Found();   // what was in it when it was last looked at
    private final Set<File> bad = new HashSet<>();      // family files that did not open: not announced
    private final Set<File> skip = new HashSet<>();     // those since Family photos was last opened
    private Look look;                       // the look into the folder that is under way, or null
    private boolean trying;                  // those that did not open are being tried again
    private boolean used, stay;              // used: a key was pressed. stay: the frame is for the same photos as before
    private List<Videos.Video> wall = Collections.emptyList();   // the photos that hang in the frame one after the other
    private int wallAt;                      // the one that hangs there, or the second of two
    private File hangs, beside;              // the one or two that hang there now, or null
    private boolean mounting, lookWall;      // mounting: the next one is being opened. lookWall: look for photos first
    private int wantWall;
    private Weather sky;                     // the last good answer, or null
    private String town;
    private long skyAt, skyNext;             // when it was true, and when to ask again
    private boolean asking;
    private int shownAt;                     // the family photo or video on the screen, or -1
    private FireView film;                   // while a family video is on the screen
    private String forYou;                   // the link behind "Videos for you", or null
    private final Steady okRest = new Steady(), backRest = new Steady();
    private int fading;                      // 0, or how far it has gone out
    private boolean awake;                   // the AirPlay page keeps the projector awake
    private boolean opening, paused;         // opening: a photo is being opened, one at a time

    // ------------------------------------------------------------ life

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // The built-in player is opened with a file address, as asked for. Android
        // stops apps that do that unless they switch this check off.
        StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().build());
        ui = new Screens(this, getResources().getDisplayMetrics().widthPixels);
        ui.onPress(this::press);
        ui.onPiece(this::pressed, this::drawn);
        waitUntil = Logic.waitUntil(sinceStart(), wifiSwitchedOn());
        setContentView(ui);
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        IntentFilter time = new IntentFilter(Intent.ACTION_TIME_TICK);
        time.addAction(Intent.ACTION_TIME_CHANGED);
        time.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clock, time);
        IntentFilter usb = new IntentFilter(Intent.ACTION_MEDIA_MOUNTED);
        usb.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        usb.addAction(Intent.ACTION_MEDIA_EJECT);
        usb.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
        usb.addAction(Intent.ACTION_MEDIA_REMOVED);
        usb.addDataScheme("file");
        registerReceiver(stick, usb);
        IntentFilter blue = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        blue.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        blue.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        blue.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        registerReceiver(bluetooth, blue);
        bluetoothOn = Boolean.TRUE.equals(bluetooth());
        wifiNets.clear();
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        List<NetworkCapabilities> now = new ArrayList<>();
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities c = cm.getNetworkCapabilities(n);
            if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) now.add(c);
        }
        joined(!now.isEmpty());
        wifiIs = wifiOf(now);
        wifiWorks = works(now);
        HelpJob.start(this);
        waitSoon();
        cm.registerNetworkCallback(new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wifi, main);
        // First listen, then look: nothing that happens in between is missed.
        cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), vpn, main);
        vpnNets.clear();
        for (Network n : cm.getAllNetworks()) if (HelpJob.isVpn(cm.getNetworkCapabilities(n))) vpnNets.add(n);
        lookSoon();
        listen(true);
        if (screen == VIDEOS || blocked && mayRead()) findVideos();
        else if (screen == SHOW) openPhoto(photoAt, 1);
        else if (screen == FAMILY) { shownAt = -1; openPhoto(photoAt, 1); }
        else if (screen == STEPS) openAirplay();
        else if (screen == FIRE) openFire();
        else if (screen == WEEK) showWeek();
        else if (screen == DEVICES) showDevices(ui.selected());
        else if (screen == HOME) showHome(AGAIN);
        if (screen != HOME) lookFamily();
        lookDevices();
    }

    @Override protected void onResume() {
        super.onResume();
        front = true;
        if (screen != FIRE) quiet();           // the fireplace ends four hours after a key, not after this
    }

    /** Something came to the front, perhaps only a small window, or the projector goes to sleep. */
    @Override protected void onPause() {
        front = false;
        main.removeCallbacks(rest);
        if (screen == FRAME) showHome(AGAIN);
        super.onPause();
    }

    @Override protected void onStop() {
        started = false;
        scan++;                                // a search still running is ignored
        okDown = padDown = 0;
        main.removeCallbacks(waited);
        listen(false);
        main.removeCallbacks(askUnread);
        told = false;
        lookIn(-1);
        stayAwake(false);
        if (screen == FIRE) { stopFire(); ui.photo(null, null, false); }
        main.removeCallbacks(lookFamily);
        main.removeCallbacks(nextWall);
        wantWall++;
        ui.forget();
        if (screen == SHOW || screen == FAMILY) { stopPhotos(); ui.photo(null, null, false); }   // free the memory for the app in front
        unregisterReceiver(clock);
        unregisterReceiver(stick);
        unregisterReceiver(bluetooth);
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        cm.unregisterNetworkCallback(wifi);
        cm.unregisterNetworkCallback(vpn);
        super.onStop();
    }

    /** The Home key. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        goHome();
    }

    private void goHome() {
        used = true;
        showHome(AFRESH);
        quiet();
    }

    /** Back never leaves this app. On the home screen itself it does nothing. */
    @Override public void onBackPressed() {
        if (screen == SHOW) {
            stopPhotos();
            screen = VIDEOS;
            showList();                        // at once, and look again: a drive may have come or gone
            findVideos();
        } else if (screen != HOME) {
            showHome();
        } else if (more) {
            more = false;
            homeId = Board.MORE;
            showHome();
        }
    }

    private final BroadcastReceiver clock = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            status();
            if (started) { lookFamily(); askWeather(); askUnread(); lookDevices(); }   // every minute
        }
    };

    private final BroadcastReceiver stick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (screen == VIDEOS) findVideos(); }
    };

    private final BroadcastReceiver bluetooth = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!BluetoothAdapter.ACTION_STATE_CHANGED.equals(i.getAction())) { lookDevices(); return; }
            boolean on = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0) == BluetoothAdapter.STATE_ON;
            if (on == bluetoothOn) return;
            bluetoothOn = on;
            refresh();
            lookDevices();
        }
    };

    private final ConnectivityManager.NetworkCallback wifi = new ConnectivityManager.NetworkCallback() {
        // Android calls this at once for a Wi-Fi it is on, and again when its check has an answer.
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) { wifiNets.put(n, c); wifiChanged(); }
        @Override public void onLost(Network n) { wifiNets.remove(n); wifiChanged(); }
    };

    /** For the Tailscale button: it changes while it is on the screen. */
    private final ConnectivityManager.NetworkCallback vpn = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) { vpnChanged(n, HelpJob.isVpn(c)); }
        @Override public void onLost(Network n) { vpnChanged(n, false); }
    };

    private void vpnChanged(Network n, boolean up) {
        boolean had = !vpnNets.isEmpty();
        if (up) vpnNets.add(n); else vpnNets.remove(n);
        if (had != vpnNets.isEmpty() || !started) return;
        if (up) HelpJob.connected(this);
        lookSoon();
        refresh();
    }

    /** While Tailscale is off, whatever page is up: looks again as soon as it may be asked, see Help. */
    private void lookSoon() { lookIn(started && vpnNets.isEmpty() ? HelpJob.left(this) : -1); }

    private void lookAgain() {
        if (!started || !vpnNets.isEmpty()) return;
        HelpJob.tailscale(this, true);
        long left = HelpJob.left(this);
        lookIn(left == 0 ? Help.WAIT : left);   // 0: it was not asked, there is no internet
    }

    /** At most one look is waiting. Less than 0: none. */
    void lookIn(long ms) {
        main.removeCallbacks(lookAgain);
        if (ms >= 0) main.postDelayed(lookAgain, ms);
    }

    private void wifiChanged() {
        boolean had = onWifi, before = wifiWorks;
        joined(!wifiNets.isEmpty());
        wifiWorks = works(wifiNets.values());
        int was = wifiIs;
        wifiIs = wifiOf(wifiNets.values());
        if (onWifi != had) waitSoon();
        if (wifiIs != was) refresh();
        if (screen == STEPS && started && onWifi != had) showAirplay();
        // AirPlay is looked after when a Wi-Fi comes, and Tailscale too when it begins to work.
        // Android calls often, also when only the signal changes.
        if (wifiWorks && !before) { HelpJob.look(this); lookSoon(); askWeather(); }
        else if (onWifi && !had) HelpJob.airplay(this);
    }

    private void joined(boolean now) {
        if (now && !onWifi) joinedAt = sinceStart();
        onWifi = now;
    }

    /** Until when to say "Connecting": the projector has just started, or Android is still checking the Wi-Fi it has just joined. */
    private long connectingUntil() { return onWifi ? Math.max(waitUntil, joinedAt + Logic.CHECK) : waitUntil; }

    /** Looks at the Wi-Fi again when that time is over. */
    private void waitSoon() {
        main.removeCallbacks(waited);
        long left = connectingUntil() - sinceStart();
        if (left > 0) main.postDelayed(waited, left + 50);
    }

    private static boolean works(Collection<NetworkCapabilities> nets) {
        for (NetworkCapabilities c : nets) if (c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return true;
        return false;
    }

    private int wifiOf(Collection<NetworkCapabilities> nets) {
        boolean checked = false, login = false;
        for (NetworkCapabilities c : nets) {
            checked |= c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            login |= c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        }
        return Logic.wifi(!nets.isEmpty(), checked, login, sinceStart() < connectingUntil());
    }

    /** Milliseconds since the projector was started. */
    long sinceStart() { return SystemClock.elapsedRealtime(); }

    /**
     * The time Android got from the internet since the start, or 0. Unplugged, the projector
     * forgets the time, and until it has internet its own clock only holds the last time it
     * wrote down. That is good enough for secure websites, but wrong on a wall: show nothing.
     * Android 11 has this call but does not offer it to every app; the build allows it for
     * this one (hidden_api_apps in profile.json). Without that no time is shown.
     */
    long timeFromInternet() {
        try { return SystemClock.currentNetworkTimeClock().millis(); } catch (RuntimeException | LinkageError e) { return 0; }
    }

    /** If Bluetooth is switched on, or null if this projector has none. */
    Boolean bluetooth() {
        BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter();
        return b == null ? null : (Boolean) b.isEnabled();
    }

    boolean wifiSwitchedOn() { return Settings.Global.getInt(getContentResolver(), Settings.Global.WIFI_ON, 1) != 0; }

    // ------------------------------------------------------------ keys

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode(), way = -1;
        boolean frame = screen == FRAME, down = e.getAction() == KeyEvent.ACTION_DOWN;
        used = true;
        if (keys.eat(frame, k, down, e.getRepeatCount())) {
            if (frame && down) showHome(AGAIN);
            // It has done something, so a second one right after it is ignored like any other.
            if (isOk(k)) okRest.counted(e.getEventTime());
            if (isBack(k)) backRest.counted(e.getEventTime());
            return true;
        }
        quiet();
        if ((screen == FIRE || film != null) && fireVolume(k, down)) return true;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: way = Logic.LEFT; break;
            case KeyEvent.KEYCODE_DPAD_UP: way = Logic.UP; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: way = Logic.RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: way = Logic.DOWN; break;
            // A game controller: its arrows and A are like the remote's, B is Back. Its Home key comes
            // here only while this app is in front; otherwise the app in front gets it.
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BUTTON_MODE:
                if (down) {
                    if (e.getRepeatCount() == 0) padDown = isBack(k) && !backRest.may(e.getEventTime()) ? 0 : k;
                } else if (padDown == k) {
                    padDown = 0;
                    if (!e.isCanceled()) {
                        if (isBack(k)) { backRest.counted(e.getEventTime()); onBackPressed(); } else goHome();
                    }
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:   // these four are isOk()
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (e.getAction() == KeyEvent.ACTION_DOWN) {
                    if (e.getRepeatCount() == 0) okDown = okRest.may(e.getEventTime()) ? k : 0;
                } else if (okDown == k) {
                    okDown = 0;
                    if (!e.isCanceled()) {
                        okRest.counted(e.getEventTime());
                        if (screen == SHOW) pausePhotos();
                        else if (screen == FAMILY) pauseFilm();
                        else if (screen == FIRE) showHome();
                        else ui.press();
                    }
                }
                return true;
            default:
                return super.dispatchKeyEvent(e);
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (screen == FIRE) { if (e.getRepeatCount() == 0) stepFire(way == Logic.LEFT ? -1 : 1); }   // Up and Down do not come here
            else if (screen == FAMILY) { if (e.getRepeatCount() == 0) stepFamily(way == Logic.LEFT ? 1 : way == Logic.RIGHT ? -1 : 0); }
            else if (screen != SHOW) move(way);
            else if (e.getRepeatCount() == 0 && way == Logic.LEFT) stepPhoto(-1);
            else if (e.getRepeatCount() == 0 && way == Logic.RIGHT) stepPhoto(1);
        }
        return true;
    }

    private static boolean isOk(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
    }

    private static boolean isBack(int k) { return k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_BUTTON_B; }

    private void move(int way) {
        if (screen == HOME) {
            homeId = Board.next(homeId, way, below, four, outlook);
            below = Board.below(homeId, below);
            ui.choose(homeId);
        } else if (screen == DEVICES) {
            if (way == Logic.LEFT || way == Logic.RIGHT) ui.select(way == Logic.LEFT ? 0 : 1);
        } else if (screen == VIDEOS && rows() > 0 && (way == Logic.UP || way == Logic.DOWN)) {
            rowAt = Logic.clamp(rowAt + (way == Logic.DOWN ? 1 : -1), rows());
            showList();
        }
    }

    private void press(int what) {
        if (screen == VIDEOS && rows() > 0) {
            rowAt = Logic.clamp(what, rows());
            if (rowAt < lead()) playPhotos(); else play(videos.get(rowAt - lead()));
        } else if (blocked) {
            start(appPage());
        } else if (screen == DEVICES && what == 1) {
            open(PAIR);
        } else if (screen == STEPS) {
            open(Logic.CONNECT);
        } else {
            showHome();
        }
    }

    // ------------------------------------------------------------ home

    /** How the home screen opens: with the Home key or a start; after another app or the photo frame; from a page of its own. */
    private static final int AFRESH = 0, AGAIN = 1, BACK = 2;

    /** A button of the home screen or of More. */
    private void pressed(String id) {
        homeId = id;
        below = Board.below(id, below);
        if (id.equals(Board.MORE)) {
            more = true;
            homeId = Board.MINE;
            showHome();
        } else if (id.equals(Board.HOME)) {
            showHome(AFRESH);
        } else {
            open(id);
        }
    }

    private void showHome() { showHome(BACK); }

    /** Only now the frame may change from My photos to the family's, and a fourth button may come or go below it. */
    private void showHome(int how) {
        boolean arrived = screen != HOME;
        stayAwake(false);
        stopPhotos();
        stopFire();
        screen = HOME;
        blocked = built = false;
        scan++;
        boolean as = stay;
        stay = false;
        if (started) lookNow();
        if (!as) decide();
        if (how == AFRESH) { more = false; below = Board.YOUTUBE; }
        if (how == AFRESH || how == AGAIN && !more) homeId = Board.first(wifiIs, news(), how == AFRESH ? null : homeId);
        ui.home(more, four, outlook, more && town() != null ? "Weather: Environment and Climate Change Canada" : null);
        built = true;
        draw();
        mount(true);
        askWeather();
        askUnread();
        if (arrived) quiet();
    }

    private void decide() {
        kin = mayRead() && !family.all.isEmpty();
        relax = !Scenes.all(movies()).isEmpty();
        forYou = forYou();
        if (forYou != null && getPackageManager().resolveActivity(intentFor(Logic.FORYOU), 0) == null) forYou = null;
        sharing = launch(SHARING) != null;       // null too if it is switched off
        four = sharing || forYou != null;
        outlook = town() != null;
        if (!outlook && homeId.equals(Board.WEATHER)) homeId = Board.YOUTUBE;
        if (!four) {
            if (homeId.equals(Board.SECOND)) homeId = Board.YOUTUBE;
            if (below.equals(Board.SECOND)) below = Board.YOUTUBE;
        }
    }

    /** How many of the photos in the frame are new. */
    private int news() { return kin ? fresh().size() : 0; }

    /** Something changed while the home screen may be up: other words, but every button does what it did. */
    private void refresh() {
        if (screen != HOME || !built || !started) return;
        if (!more && Logic.starting(sinceStart(), used)) {
            boolean was = kin, had = four, sky = outlook;
            decide();
            if (four != had || outlook != sky) { showHome(AFRESH); return; }
            homeId = Board.first(wifiIs, news(), null);
            if (kin != was) mount(true);
        }
        draw();
    }

    private void draw() {
        if (more) {
            for (String id : Board.MORE_PAGE) {
                ui.piece(id).say(label(id), "", false, false, 0);
                if (!id.equals(Board.HOME) && !id.equals(Board.AIRPLAY)) ui.picture(id, id);
            }
        } else {
            boolean off = wifiIs != Logic.ONLINE && wifiIs != Logic.CONNECTING;
            int linked = Devices.connected(devices);
            row(Board.WIFI, Logic.status(wifiIs), wifiIs == Logic.ONLINE, off);
            row(Board.BLUETOOTH, !bluetoothOn ? "Off" : linked == 0 ? "On" : linked + " connected", bluetoothOn, false);
            row(Board.TAILSCALE, vpnNets.isEmpty() ? "Off" : "On", !vpnNets.isEmpty(), false);
            for (String id : Board.page(four, false).subList(4, Board.page(four, false).size()))   // after the frame and the rows
                ui.piece(id).say(label(id), "", false, false, 0);
            int many = sharing ? Math.min(99, unread) : 0;
            if (many > 0) ui.piece(Board.SECOND).say(label(Board.SECOND), many + " new", false, false, many);
            if (four) ui.picture(Board.SECOND, sharing ? "messages" : "foryou");
            ui.picture(Board.GAMES, four ? "games" : "games-wide");
            ui.piece(Board.PHOTO).say(Board.frame(wifiIs, kin, news()), "", false, false, Board.needsWifi(wifiIs) ? 0 : news());
        }
        ui.choose(homeId);
        status();
    }

    private void row(String id, String says, boolean good, boolean red) { ui.piece(id).say(label(id), says, good, red, 0); }

    private String label(String id) {
        switch (id) {
            case Board.WIFI: return "Wi-Fi";
            case Board.BLUETOOTH: return "Bluetooth";
            case Board.TAILSCALE: return "Tailscale";
            case Board.MORE: return "More";
            case Board.YOUTUBE: return "YouTube";
            case Board.SECOND: return sharing ? "Messages" : "Videos for you";
            case Board.AIR: return "AirPlay";
            case Board.GAMES: return "Games";
            case Board.FIREPLACE: return relax ? "Relax" : "Fireplace";
            case Board.HOME: return "Home";
            case Board.MINE: return "My photos\nand videos";
            case Board.AIRPLAY: return "AirPlay";
            case Board.HDMI: return "HDMI";
            case Board.PICTURE: return "Picture";
            case Board.SETTINGS: return "Settings";
            case Board.PARTY: return "Party";
            default: return "";
        }
    }

    /** One of the pictures in assets/, or null. */
    private Bitmap drawn(String name) {
        try (InputStream in = asset(name + ".webp")) { return BitmapFactory.decodeStream(in); } catch (IOException e) { return null; }
    }

    InputStream asset(String name) throws IOException { return getAssets().open(name); }

    private void status() {
        long now = timeFromInternet();
        String time = now > 0 ? clockFormat().format(new Date(now)) : "";
        if (screen == HOME) {
            boolean set = Frame.clockIsSet(now);
            ui.time(time, set ? date("EEEE", now) : "", set ? date("d MMMM", now) : "", set ? date("d MMM", now) : "");
            ui.sky(weather());
            String name = deviceName();
            ui.name(name == null ? "" : name.trim());
        } else if (screen == WEEK || screen == DEVICES) {
            ui.time(time, "", "", "");
        } else if (screen == FRAME && !dark) {
            int[] at = Frame.spot(frameSince, sinceStart());
            ui.corner(Frame.clockIsSet(now) ? time : "", widest(), at[0], at[1]);
        }
    }

    private String date(String how, long at) {
        return new SimpleDateFormat(how, getResources().getConfiguration().getLocales().get(0)).format(new Date(at));
    }

    // ------------------------------------------------------------ the picture frame on the home screen

    /** The next photo in the frame, away from the screen's own thread. look: look first which photos there are. */
    private void mount(boolean look) {
        main.removeCallbacks(nextWall);
        wantWall++;
        lookWall |= look;
        if (mounting || more || screen != HOME || !started) return;
        final int mine = wantWall;
        final boolean looks = lookWall, ours = kin;
        lookWall = false;
        mounting = true;
        final boolean may = mayRead();
        final List<File> usb = may && looks && !ours ? drives() : null, fresh = fresh();
        final List<Videos.Video> before = wall, album = family.all;
        final File hung = ui.hanging() == null ? null : hangs, second = beside;
        final int at = wallAt;
        mounts(() -> {
            List<Videos.Video> all = !looks ? before : !may ? Collections.<Videos.Video>emptyList()
                    : ours ? Family.first(fresh, Videos.only(album, Photos::isPhoto)) : pictures(lookEverywhere(usb));
            int stays = -1;                    // the one that hangs there may stay, unless there is a new one
            if (looks && hung != null && (fresh.isEmpty() || fresh.contains(hung)))
                for (int i = 0; i < all.size(); i++)
                    if (all.get(i).file.equals(hung) && (second == null || all.get((i + 1) % all.size()).file.equals(second))) stays = i;
            final Bitmap[] got = new Bitmap[2];
            int found = stays, last = stays < 0 || second == null ? stays : (stays + 1) % all.size(), from = looks ? 0 : at + 1;
            // Not all of a thousand broken ones in one go.
            for (int i = 0; stays < 0 && got[0] == null && i < Math.min(all.size(), 20) && mine == wantWall; i++) {
                found = last = (from + i) % all.size();
                got[0] = small(all.get(found).file);
            }
            if (got[0] != null && all.size() > 1 && Mount.upright(got[0].getWidth(), got[0].getHeight()) && mine == wantWall) {
                got[1] = small(all.get((found + 1) % all.size()).file);
                if (got[1] != null && Mount.upright(got[1].getWidth(), got[1].getHeight())) last = (found + 1) % all.size();
                else if (got[1] != null) { got[1].recycle(); got[1] = null; }
            }
            final int first = found, end = last;
            final boolean same = stays >= 0;
            main.post(() -> {
                mounting = false;
                boolean show = screen == HOME && !more && started;
                if (mine != wantWall || !show) {
                    for (Bitmap b : got) if (b != null) b.recycle();
                    if (show) mount(looks);
                    else lookWall |= looks;
                    return;
                }
                wall = all;
                wallAt = Math.max(0, end);
                if (!same) {
                    hangs = got[0] == null ? null : all.get(first).file;
                    beside = got[1] == null ? null : all.get(end).file;
                    ui.picture(Board.PHOTO, got[0] == null ? "lake" : null);
                    ui.hang(got[0] == null ? null : got[1] == null ? new Piece.Slide(got[0]) : new Piece.Slide(got), true);
                }
                int up = ui.hanging() == null ? 1 : ui.hanging().photos.length;
                if (all.size() > up) main.postDelayed(nextWall, Mount.TIME);
            });
        });
    }

    void mounts(Runnable r) { new Thread(r, "picture-frame").start(); }

    /** A photo no larger than the frame, or null. */
    private Bitmap small(File f) {
        Bitmap b = readPhoto(f);
        if (b == null) return null;
        int[] to = Mount.keep(b.getWidth(), b.getHeight());
        if (to[0] >= b.getWidth()) return b;
        Bitmap s = Bitmap.createScaledBitmap(b, to[0], to[1], true);
        b.recycle();
        return s;
    }

    // ------------------------------------------------------------ the weather

    /** What the owner has set, or null. */
    String setTown() { return Settings.Global.getString(getContentResolver(), TOWN); }

    private String town() { return Weather.town(setTown()); }

    /** What to show now, or null. */
    private Weather weather() { return sky != null && Objects.equals(town, town()) && sinceStart() - skyAt <= Weather.OLD ? sky : null; }

    /** Asks if it is time to, while the home screen is up and there is internet. */
    private void askWeather() {
        String now = town();
        if (!Objects.equals(now, town)) { sky = null; skyNext = 0; town = now; }
        if (now == null || asking || screen != HOME && screen != WEEK || !started || !wifiWorks || sinceStart() < skyNext) return;
        asking = true;
        long time = timeFromInternet();
        final long clock = time > 0 ? time : System.currentTimeMillis();
        away(() -> {
            final Weather w = Weather.read(answer(now), clock);
            main.post(() -> {
                asking = false;
                if (!now.equals(town)) { askWeather(); return; }
                skyNext = sinceStart() + (w == null ? Weather.AGAIN : Weather.EVERY);
                if (w == null) return;
                sky = w;
                skyAt = sinceStart() - w.age;
                if (screen == WEEK && started) showWeek(); else status();
            });
        });
    }

    // ------------------------------------------------------------ what is connected

    /** Android's own Bluetooth page. */
    private static final String PAIR = "pair";

    private void showDevices(int sel) {
        ui.devices(bluetoothOn, bluetoothOn ? devices : Collections.emptyList(), sel);
        status();
    }

    /** Looks what is paired, away from the screen's own thread. A battery is only asked for its page: a remote has to answer for that. */
    private void lookDevices() {
        if (!started) return;
        final int mine = ++wantDevices;
        final boolean page = screen == DEVICES;
        final List<Devices.One> before = devices;
        away(() -> {
            final List<Devices.One> now = Devices.sorted(paired(page));
            main.post(() -> {
                if (mine != wantDevices || !started) return;
                boolean same = says(before).equals(says(now));
                devices = now;
                if (screen == DEVICES) { if (!same || !page) showDevices(ui.selected()); if (!page) lookDevices(); }
                else if (!same) refresh();
            });
        });
    }

    private static String says(List<Devices.One> l) {
        StringBuilder b = new StringBuilder();
        for (Devices.One o : l) b.append(o.name).append('|').append(o.says()).append('\n');
        return b.toString();
    }

    /** What Android has paired, in any order. */
    List<Devices.One> paired(boolean batteries) {
        List<Devices.One> l = new ArrayList<>();
        BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter();
        Set<BluetoothDevice> all = b == null ? null : b.getBondedDevices();
        if (all != null) for (BluetoothDevice d : all) {
            boolean on = connected(d);
            String alias = d.getAlias();
            l.add(new Devices.One(Devices.name(alias == null ? d.getName() : alias, d.getAddress()), d.getAddress(), on,
                    on && batteries ? Devices.battery(new File("/sys/bus/hid/devices"), d.getAddress()) : -1));
        }
        return l;
    }

    /** Android 11 has this call for every app, but does not list it. */
    private static boolean connected(BluetoothDevice d) {
        try { return (boolean) BluetoothDevice.class.getMethod("isConnected").invoke(d); } catch (ReflectiveOperationException | RuntimeException e) { return false; }
    }

    // ------------------------------------------------------------ the week

    private void openWeek() {
        screen = WEEK;
        showWeek();
        askWeather();
    }

    /** Again when a new answer comes. */
    private void showWeek() {
        ui.week(weather());
        status();
    }

    String answer(String town) {
        try { return Weather.ask(Weather.connect(town), Weather.PATIENCE); } catch (IOException e) { return null; }
    }

    /** As the projector's own setting says. If that was never set, as after a factory reset: 12 hours. */
    private SimpleDateFormat clockFormat() {
        String hours = "24".equals(clockSetting()) ? "Hm" : "hm";
        Locale here = getResources().getConfiguration().getLocales().get(0);   // as Android's own clock does
        return new SimpleDateFormat(DateFormat.getBestDateTimePattern(here, hours), here);
    }

    /** What the owner calls this projector, in Android's own settings, or null. */
    String deviceName() { return Settings.Global.getString(getContentResolver(), Settings.Global.DEVICE_NAME); }

    String clockSetting() { return Settings.System.getString(getContentResolver(), Settings.System.TIME_12_24); }

    /** The longest times there are, so that the clock keeps its size all day: all digits are equally wide. */
    private String[] widest() {
        SimpleDateFormat f = clockFormat();
        Calendar c = Calendar.getInstance();
        c.set(Calendar.MINUTE, 59);
        String[] w = new String[2];
        for (int i = 0; i < 2; i++) { c.set(Calendar.HOUR_OF_DAY, 12 * i); w[i] = f.format(c.getTime()); }
        return w;
    }

    /** How each button opens, or null if its app is not there. */
    private Intent intentFor(String id) {
        switch (id) {
            case Board.YOUTUBE: return launch(YOUTUBE);
            case Board.PARTY: return launch(PARTY);
            case Board.TAILSCALE: return launch(HelpJob.TAILSCALE);
            case Board.SECOND: return launch(SHARING);
            case Board.GAMES: return launch(GAMES);
            case Logic.FORYOU: return forYou == null ? null
                    : new Intent(Intent.ACTION_VIEW, Uri.parse(forYou)).setPackage(YOUTUBE);
            case Board.HDMI: {
                // Same extra and flag the maker's settings app and launcher use on E.
                Intent i = screenOf("com.softwinner.awlivetv", "com.softwinner.awlivetv.MainActivity");
                return i == null ? null
                        : i.putExtra("input_source", "HDMI1").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
            }
            case Board.PICTURE: return page("com.android.tv.settings",
                    "com.android.tv.settings.device.displaysound.aw_displaysound.PictureSettingsActivity");
            case Logic.LOGIN: {
                // Only the system may open Android's login page. The maker's Wi-Fi page does it by
                // itself as soon as it shows a Wi-Fi that needs one. A fresh page that is not kept,
                // so that Back from the login page comes here and not to a page that opens it again.
                Intent i = wifiPage();
                return i == null ? null
                        : i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_HISTORY);
            }
            case Logic.CONNECT: return wifiPage();
            case Board.WIFI: {
                // The maker's page jumps to the login page by itself, so with one of these Android's own
                // page: from there a different Wi-Fi can be picked.
                Intent i = wifiIs == Logic.NEEDS_LOGIN ? androidsWifiPage() : null;
                return i != null ? i : wifiPage();
            }
            case PAIR: {
                Intent i = page("com.htc.htcsettings", "com.htc.activity.BluetoothSettingActivity");
                return i != null ? i : answers(Settings.ACTION_BLUETOOTH_SETTINGS);
            }
            case Board.SETTINGS: {
                Intent i = page("com.htc.htcsettings", "com.htc.activity.HomeActivity");
                return i != null ? i : page("com.android.tv.settings", "com.android.tv.settings.MainSettings");
            }
            default: return null;
        }
    }

    /** The page that answers android.settings.WIFI_SETTINGS on E, then Android's own. */
    private Intent wifiPage() {
        Intent i = page("com.htc.htcsettings", "com.htc.activity.WIFIActivity");
        return i != null ? i : androidsWifiPage();
    }

    private Intent androidsWifiPage() {
        return page("com.android.tv.settings", "com.android.tv.settings.connectivity.NetworkActivity");
    }

    private Intent player() {
        return screenOf("com.softwinner.TvdVideo", "com.softwinner.TvdVideo.TvdVideoActivity");
    }

    private Intent launch(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        return i;
    }

    private Intent screenOf(String pkg, String cls) {
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(pkg, cls));
        ResolveInfo r = getPackageManager().resolveActivity(i, 0);
        return r != null && r.activityInfo != null && r.activityInfo.exported ? i : null;
    }

    /** The page of whichever app answers this, or null. */
    private Intent answers(String action) {
        ResolveInfo r = getPackageManager().resolveActivity(new Intent(action), PackageManager.MATCH_DEFAULT_ONLY);
        return r == null || r.activityInfo == null ? null : page(r.activityInfo.packageName, r.activityInfo.name);
    }

    /**
     * A settings page, always started afresh. Several buttons open pages of the same app, and
     * Android would otherwise bring back the page that was open last: after Wi-Fi, Settings
     * showed Wi-Fi again (seen on E, 27 Dec).
     */
    private Intent page(String pkg, String cls) {
        Intent i = screenOf(pkg, cls);
        return i == null ? null : i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    private void open(String id) {
        if (id.equals(Board.SECOND) && !sharing) id = Logic.FORYOU;
        if (id.equals(Board.PHOTO)) {
            // It does what it says.
            if (Board.needsWifi(wifiIs)) id = wifiIs == Logic.OFFLINE ? Logic.CONNECT : Logic.LOGIN;
            else if (kin) { openFamily(); return; }
            else id = Board.MINE;
        }
        switch (id) {
            case Board.MINE: openVideos(); return;
            // The AirPlay app runs by itself and comes to the front when a phone connects.
            case Board.AIR:
            case Board.AIRPLAY: openAirplay(); return;
            case Board.WEATHER: openWeek(); return;
            case Board.BLUETOOTH: screen = DEVICES; showDevices(0); lookDevices(); return;
            case Board.FIREPLACE: quietSince = sinceStart(); openFire(); return;
            default:
        }
        Intent i = intentFor(id);
        if (i != null) start(i);
        else if (id.equals(Board.YOUTUBE) || id.equals(Board.GAMES) || id.equals(Board.PARTY) || id.equals(Board.TAILSCALE)) {
            say(label(id) + " is not installed", "It has to be put on this projector again.");
            if (id.equals(Board.YOUTUBE)) ui.youtube();
        } else say("That did not open", "Its app is missing.");
    }

    private void start(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            say("That did not open", "Please try again.");
        }
    }

    private void say(String head, String more) {
        stayAwake(false);
        stopPhotos();
        stopFire();
        screen = MESSAGE;
        blocked = false;
        scan++;
        ui.message(head, more, "OK");
    }

    // ------------------------------------------------------------ airplay

    private void openAirplay() {
        screen = STEPS;
        stayAwake(true);
        HelpJob.airplay(this);
        showAirplay();
    }

    /** AirPlay needs a Wi-Fi; one without internet will do. Again when the Wi-Fi comes or goes; that does not make the five minutes longer. */
    private void showAirplay() {
        if (onWifi) ui.steps("AirPlay", Logic.AIRPLAY_STEPS, Logic.AIRPLAY_STOP);
        else ui.message("Connect to Wi-Fi first", "", "Open Wi-Fi");
        ui.setKeepScreenOn(awake);
    }

    /** For the AirPlay page: awake while someone reads it, but not for ever. */
    private void stayAwake(boolean on) {
        main.removeCallbacks(sleepAgain);
        awake = on;
        if (screen == STEPS) ui.setKeepScreenOn(on);
        if (on) main.postDelayed(sleepAgain, Logic.AIRPLAY_AWAKE);
    }

    // ------------------------------------------------------------ my photos and videos

    private void openVideos() {
        rowAt = firstRow = 0;
        videos = photos = Collections.emptyList();
        if (mayRead()) {
            findVideos();
        } else {
            // The build grants this. If someone took it away, Android asks here.
            requestPermissions(new String[] {Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) findVideos();
        else if (results.length > 0) {
            boolean asksAgain = shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE);
            if (asksAgain || appPage() == null) {
                say("Photos and videos are blocked", "Open " + Logic.MINE + " again and choose Allow.");
            } else {
                screen = MESSAGE;
                scan++;
                ui.message("Photos and videos are blocked", "Press OK. Then choose:\nPermissions, Files and media, Allow.", "Open settings");
                blocked = true;
            }
        }
    }

    private boolean mayRead() {
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    /** This app's own page in Android's settings. It has no Disable button for a home screen. */
    private Intent appPage() {
        Intent i = screenOf("com.android.tv.settings", "com.android.tv.settings.device.apps.AppManagementActivity");
        return i == null ? null : i.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", getPackageName(), null));
    }

    /** 1 if the list begins with "Play photos". */
    private int lead() { return photos.isEmpty() ? 0 : 1; }
    private int rows() { return lead() + videos.size(); }

    /** Looks for photos and videos away from the screen's own thread. The latest search wins. */
    private void findVideos() {
        screen = VIDEOS;
        blocked = false;
        final int mine = ++scan;
        if (rows() == 0) ui.message("Looking for photos and videos", "", "Back");
        final List<File> usb = drives();
        new Thread(() -> {
            List<Videos.Video> all = lookEverywhere(usb);
            final List<Videos.Video> found = Videos.newest(Videos.only(all, Videos::isVideo)), pictures = pictures(all);
            main.post(() -> {
                if (mine != scan || screen != VIDEOS) return;
                // The video that is highlighted now stays highlighted.
                File keep = rowAt < lead() || videos.isEmpty() ? null
                        : videos.get(Logic.clamp(rowAt - lead(), videos.size())).file;
                videos = found;
                photos = pictures;
                rowAt = 0;
                for (int i = 0; keep != null && i < found.size(); i++) {
                    if (found.get(i).file.equals(keep)) rowAt = lead() + i;
                }
                showList();
            });
        }, "find-videos").start();
    }

    /** The USB drives that are plugged in. */
    private List<File> drives() {
        List<File> usb = new ArrayList<>();
        for (StorageVolume v : getSystemService(StorageManager.class).getStorageVolumes()) {
            File d = v.getDirectory();
            String is = v.getState();
            if (v.isRemovable() && d != null
                    && (Environment.MEDIA_MOUNTED.equals(is) || Environment.MEDIA_MOUNTED_READ_ONLY.equals(is))) {
                usb.add(d);
            }
        }
        return usb;
    }

    /** All videos and photos, in any order. Takes a while. */
    private List<Videos.Video> lookEverywhere(List<File> usb) {
        List<Videos.Video> all = Videos.find(Collections.singletonList(movies()), false);
        all.addAll(Videos.find(photoPlaces(), false, Photos::isPhoto));
        File movies = movies();
        all.removeIf(v -> Fire.is(v.file, movies) || Scenes.inside(v.file, movies));
        File family = family();
        all.removeIf(v -> Family.inside(v.file, family) && !folder.whole(v.file, System.currentTimeMillis(), sinceStart()));
        if (!usb.isEmpty()) all.addAll(onDrives(usb));
        return all;
    }

    private static List<Videos.Video> pictures(List<Videos.Video> all) {
        return Videos.newest(Videos.only(all, Photos::isPhoto), Photos.MAX_LETTERS);
    }

    /** Videos and photos on USB drives. If the drive is pulled out and the search is closed with it, look once more. */
    private List<Videos.Video> onDrives(List<File> drives) {
        String[] d = new String[drives.size()];
        for (int i = 0; i < d.length; i++) d[i] = drives.get(i).getPath();
        Bundle in = new Bundle();
        in.putStringArray("drives", d);
        List<Videos.Video> v = new ArrayList<>();
        for (int turn = 0; turn < 2; turn++) {
            try {
                Bundle out = askFinder(Finder.FIND, null, in);
                add(v, out.getStringArray("paths"), out.getLongArray("times"));
                add(v, out.getStringArray("photos"), out.getLongArray("photoTimes"));
                break;
            } catch (RemoteException | RuntimeException e) {
                v.clear();
            }
        }
        return v;
    }

    private static void add(List<Videos.Video> to, String[] paths, long[] times) {
        for (int i = 0; i < paths.length; i++) to.add(new Videos.Video(new File(paths[i]), times[i], true));
    }

    /** "Unstable" is Android's word for: if that process is closed, do not close this one with it. */
    Bundle askFinder(String what, String path, Bundle in) throws RemoteException {
        try (ContentProviderClient c = getContentResolver().acquireUnstableContentProviderClient(Finder.NAME)) {
            return c.call(what, path, in);
        }
    }

    /** /sdcard/Movies */
    File movies() { return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES); }

    /** Where photos on the projector itself are. */
    List<File> photoPlaces() {
        return Arrays.asList(movies(), Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES));
    }

    private void showList() {
        if (rows() == 0) {
            ui.message("No photos or videos yet", "Plug in a USB drive with photos or videos on it.", "Back");
            return;
        }
        int lead = lead();
        firstRow = Logic.firstRow(firstRow, rowAt, Screens.ROWS, rows());
        String[] names = new String[rows()], notes = new String[names.length];
        SimpleDateFormat day = new SimpleDateFormat("d MMM", Locale.getDefault());
        for (int i = firstRow; i < Math.min(names.length, firstRow + Screens.ROWS); i++) {
            if (i < lead) { names[i] = "Play photos"; notes[i] = ""; continue; }
            Videos.Video v = videos.get(i - lead);
            names[i] = Videos.title(v.file.getName());
            notes[i] = (v.usb ? "USB   " : "") + day.format(new Date(v.time));
        }
        // "1 of 7" is the first video. Photos are not counted: only opening them all tells how many can be shown.
        ui.list(Logic.MINE, rowAt < lead ? "" : (rowAt - lead + 1) + " of " + videos.size(), names, notes, firstRow, rowAt);
    }

    private void play(Videos.Video v) {
        Intent i = player();
        if (i == null || !v.file.exists()) {
            say("That video did not open", i == null ? "The player is missing." : "Is the USB drive still plugged in?");
            return;
        }
        start(i.setAction(Intent.ACTION_VIEW)
                .setDataAndType(Uri.fromFile(v.file), Videos.mime(v.file.getName())));
    }

    // ------------------------------------------------------------ photos, one after the other

    private void playPhotos() {
        screen = SHOW;
        scan++;                                // a search still running is ignored
        paused = false;
        ui.photo(null, "Opening photos", true);
        openPhoto(0, 1);
    }

    private void stepPhoto(int way) {
        if (screen == FRAME && Frame.black(frameSince, sinceStart())) {
            stopPhotos();
            dark = true;
            ui.photo(null, null, false);       // plain black, and the projector may go to sleep
            return;
        }
        if (showing() && started) openPhoto(Photos.step(photoAt, way, photos.size()), way);
    }

    /** Photos are on the screen: the slideshow or the photo frame. */
    private boolean showing() { return screen == SHOW || screen == FRAME || screen == FAMILY; }

    private void pausePhotos() {
        paused = !paused;
        if (ui.photo() == null) return;        // the first one is still opening
        drawPhoto(ui.photo());
    }

    private void drawPhoto(Bitmap b) {
        main.removeCallbacks(nextPhoto);
        ui.photo(b, paused ? "Paused. Press OK to play." : null, !paused);
        status();
        if (!paused && !opening) main.postDelayed(nextPhoto, screen == FRAME ? Frame.TIME : Photos.TIME);
    }

    /** No more photos, and any still being opened is thrown away. Whatever is drawn next gives back the one on screen. */
    private void stopPhotos() {
        wantPhoto++;
        main.removeCallbacks(nextPhoto);
        stopFilm();
    }

    /**
     * Opens one photo away from the screen's own thread, or the next one that way if it is broken,
     * tiny or gone with its drive. The one on screen stays until then. Never two at a time: if
     * another is asked for meanwhile, that one is opened when this one is done.
     */
    private void openPhoto(int at, int way) {
        main.removeCallbacks(nextPhoto);
        photoAt = at;
        photoWay = way;
        final int mine = ++wantPhoto;
        if (opening) return;
        opening = true;
        final List<Videos.Video> all = photos;
        final boolean kin = screen == FAMILY;
        final Set<File> broken = new HashSet<>(skip);
        new Thread(() -> {
            final Bitmap[] got = new Bitmap[1];
            final List<File> not = new ArrayList<>();
            IntPredicate opens = i -> {
                File f = all.get(i).file;
                if (mine != wantPhoto) return true;
                if (kin && Videos.isVideo(f.getName())) return !broken.contains(f);
                if ((got[0] = readPhoto(f)) == null) not.add(f);
                return got[0] != null;
            };
            final int found = kin ? Family.firstThatOpens(at, way, all.size(), opens) : Photos.firstThatOpens(at, way, all.size(), opens);
            main.post(() -> {
                opening = false;
                if (kin) { bad.addAll(not); skip.addAll(not); }
                if (mine == wantPhoto && found >= 0) {
                    photoAt = found;
                    if (kin) drawFamily(got[0]); else drawPhoto(got[0]);
                    return;
                }
                if (got[0] != null) got[0].recycle();
                if (!showing() || !started) return;
                if (mine != wantPhoto) openPhoto(photoAt, photoWay);
                else if (screen == FRAME) showHome(AGAIN);
                else if (screen == FAMILY && shownAt >= 0) photoAt = shownAt;   // nothing further on: this one stays
                else if (screen == FAMILY) turnRound(way);
                else say("The photos did not open", "Is the USB drive still plugged in?");
            });
        }, "open-photo").start();
    }

    /** The photo, or null. Read in the other process, which Android may close when a drive is pulled out. */
    private Bitmap readPhoto(File f) {
        if (!f.exists()) return null;
        // One at a time: the other process gives back the one before when the next is asked for.
        synchronized (reading) { try {
            return askFinder(Finder.PHOTO, f.getPath(), null).getParcelable("photo");
        } catch (RemoteException | RuntimeException e) {
            return null;
        } }
    }

    private final Object reading = new Object();

    // ------------------------------------------------------------ family photos

    /** /sdcard/Pictures/Family. Another app fills it. */
    File family() { return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Family"); }

    /** One look into the folder, away from the screen's own thread. */
    private static final class Look {
        final CountDownLatch done = new CountDownLatch(1);
        volatile Family.Found found;
    }

    /** When this app comes up, every minute, and soon again while a file is still being copied. If a look is under way, that one. */
    private Look lookFamily() {
        main.removeCallbacks(lookFamily);
        if (look != null) return look;
        final Look l = look = new Look();
        final boolean may = mayRead();
        final File dir = family();
        final List<File> again = trying ? Collections.emptyList() : new ArrayList<>(bad);
        trying |= !again.isEmpty();
        away(() -> {
            l.found = may ? folder.find(dir, System.currentTimeMillis(), sinceStart()) : new Family.Found();
            l.done.countDown();
            main.post(() -> take(l));
            if (again.isEmpty()) return;
            // Those that did not open: perhaps they do now. A video is tried when someone comes to it.
            for (File f : again) {
                Bitmap b = Photos.isPhoto(f.getName()) ? readPhoto(f) : null;
                if (b == null) continue;
                b.recycle();
                main.post(() -> { if (bad.remove(f)) refresh(); });
            }
            main.post(() -> trying = false);
        });
        return l;
    }

    private void take(Look l) {
        if (look != l) return;                 // it was taken already
        look = null;
        bad.removeIf(f -> !Objects.equals(l.found.names.get(f), family.names.get(f)));   // gone, or copied once more
        family = l.found;
        if (!started) return;
        refresh();
        if (family.waiting) main.postDelayed(lookFamily, Family.STILL + 500);
    }

    /** What is in the folder at this moment. It takes a few milliseconds; if the disk is slow, what was there before. */
    private void lookNow() {
        Look l = lookFamily();
        try { if (l.done.await(400, TimeUnit.MILLISECONDS)) take(l); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    void away(Runnable r) { new Thread(r, "family").start(); }

    private Set<String> seen() { return kept().getStringSet(SEEN, Collections.emptySet()); }

    private List<File> fresh() { return Family.fresh(family, seen(), bad); }

    /** The newest of what is there now. The list stays as it is while someone looks; new files are in it the next time. */
    private void openFamily() {
        screen = FAMILY;
        scan++;                                // a search still running is ignored
        shownAt = -1;
        skip.clear();                          // each one gets another chance
        ui.photo(null, null, false);
        lookNow();
        photos = new ArrayList<>(family.all);
        if (photos.isEmpty()) noFamily(); else openPhoto(0, 1);
    }

    /** The button stays where it is, so that it can be pressed again. */
    private void noFamily() {
        say("The photos did not open", "Please try again.");
        stay = true;
    }

    /** 1 is older, -1 is newer. It ends at both ends. */
    private void stepFamily(int way) {
        int to = photoAt + way;
        if (way != 0 && to >= 0 && to < photos.size()) openPhoto(to, way);
    }

    /** The photo, or the video at photoAt if there is none. What was on the screen stayed until now. */
    private void drawFamily(Bitmap b) {
        seenIn(-1);
        shownAt = photoAt;
        if (b != null) {
            stopFilm();
            bad.remove(photos.get(photoAt).file);   // it did not open before
            ui.photo(b, null, false);
            seenIn(Family.SEEN);
            return;
        }
        if (film == null) {
            film = fireView(true, new FireView.Watcher() {
                @Override public void failed(File f) { filmFailed(f); }
                @Override public void shown(File f) { bad.remove(f); if (isShown(f)) seenIn(Family.SEEN); }
                @Override public void ended(File f) { if (isShown(f)) filmRests("Press OK to play again."); }
            });
            ui.fire(film);
        }
        filmRests(null);
        film.play(photos.get(photoAt).file);
    }

    private boolean isShown(File f) { return screen == FAMILY && shownAt >= 0 && photos.get(shownAt).file.equals(f); }

    /** When this one counts as seen; -1 is never. */
    void seenIn(long ms) {
        main.removeCallbacks(familySeen);
        if (ms >= 0) main.postDelayed(familySeen, ms);
    }

    /** It has been on the screen for a second. */
    private void familySeen() {
        if (screen != FAMILY || shownAt < 0) return;
        String name = family.names.get(photos.get(shownAt).file);
        if (name == null || seen().contains(name)) return;
        kept().edit().putStringSet(SEEN, Family.seen(family, seen(), name)).apply();
    }

    private void pauseFilm() {
        if (film != null) filmRests(film.toggle() ? null : "Paused. Press OK to play.");
    }

    /** Words while the video stands still, or null while it plays. Only then the projector must not go to sleep. */
    private void filmRests(String words) {
        ui.words(words);
        ui.setKeepScreenOn(words == null);
    }

    /** A video that does not play is left out: on to the next one that way, else back the other way. */
    private void filmFailed(File f) {
        if (!isShown(f)) return;
        bad.add(f);
        skip.add(f);
        int at = shownAt, way = photoWay;
        shownAt = -1;
        openPhoto(at, way);
    }

    /** Nothing opens from here on that way, and nothing is on the screen: the other way, without those that did not open. */
    private void turnRound(int way) {
        photos = new ArrayList<>(photos);
        photos.removeIf(v -> skip.contains(v.file));
        if (photos.isEmpty()) noFamily();
        else openPhoto(way > 0 ? photos.size() - 1 : 0, -way);
    }

    private void stopFilm() {
        seenIn(-1);
        if (film != null) film.stop();
        film = null;
    }

    // ------------------------------------------------------------ videos for you

    /** What the owner has set, or null. */
    String playlist() { return Settings.Global.getString(getContentResolver(), PLAYLIST); }

    private String forYou() { return ForYou.link(playlist()); }

    // ------------------------------------------------------------ messages

    /**
     * How many are new: when the home screen comes up, every minute, and when that app says something
     * changed. Never two at a time, so if it hangs, one thread waits and nothing else does.
     */
    private void askUnread() {
        main.removeCallbacks(askUnread);
        told = false;
        if (!sharing) unread = 0;
        if (!sharing || screen != HOME || !started) return;
        if (counting) { countAgain = true; return; }
        if (sinceStart() < countNext) return;
        counting = true;
        countAgain = false;
        main.postDelayed(noAnswer, Unread.PATIENCE);
        counts(() -> {
            final int n = unread();
            main.post(() -> {
                main.removeCallbacks(noAnswer);
                counting = false;
                countNext = n == Unread.FAILED ? sinceStart() + Unread.AGAIN : 0;
                showUnread(Math.max(0, n));
                if (countAgain) askUnread();
            });
        });
    }

    /** Only the yellow label changes; no button moves. */
    private void showUnread(int n) {
        if (n == unread) return;
        unread = n;
        refresh();
    }

    int unread() { return Unread.ask(getPackageManager(), getContentResolver(), getPackageName()); }

    void counts(Runnable r) { new Thread(r, "messages").start(); }

    /** That app says when its number changes. However often it does, it is asked once a second at most. */
    private final ContentObserver changed = new ContentObserver(main) {
        @Override public void onChange(boolean self) {
            if (!started || told) return;
            told = true;
            main.postDelayed(askUnread, 1000);
        }
    };

    /** Only Android itself is asked, not that app. If it is not there Android refuses, and the look every minute is enough. */
    void listen(boolean on) {
        try {
            if (on) getContentResolver().registerContentObserver(Unread.NEW, false, changed);
            else getContentResolver().unregisterContentObserver(changed);
        } catch (RuntimeException e) { }
    }

    // ------------------------------------------------------------ photo frame

    /** A key, or the home screen has just come up: the ten minutes begin again. */
    private void quiet() {
        quietSince = sinceStart();
        restIn(Frame.IDLE);
        if (screen == FIRE) burnOn();
    }

    private void restIn(long ms) {
        main.removeCallbacks(rest);
        if (screen == HOME && front) main.postDelayed(rest, ms);
    }

    private boolean restful() { return Frame.due(screen == HOME, front, quietSince, sinceStart()); }

    /**
     * Ten quiet minutes on the home screen: photos, in any order. The home screen stays until the
     * first one is open. Without photos nothing happens, and it looks again ten minutes later.
     */
    private void rest() {
        if (!restful()) { restIn(Math.max(1000, Frame.IDLE - (sinceStart() - quietSince))); return; }
        if (!mayRead()) return;
        final List<File> usb = drives(), fresh = fresh();
        new Thread(() -> {
            final List<Videos.Video> all = Family.first(fresh, Frame.shuffled(pictures(lookEverywhere(usb)), new Random()));
            final Bitmap[] got = new Bitmap[1];
            final int first = Photos.firstThatOpens(0, 1, all.size(), i -> (got[0] = readPhoto(all.get(i).file)) != null);
            main.post(() -> {
                if (!restful()) {              // a key meanwhile, or another page or app
                    if (got[0] != null) got[0].recycle();
                } else if (first < 0) {
                    restIn(Frame.IDLE);
                } else {
                    screen = FRAME;
                    scan++;
                    photos = all;
                    photoAt = first;
                    paused = dark = false;
                    frameSince = sinceStart();
                    drawPhoto(got[0]);
                }
            });
        }, "photo-frame").start();
    }

    // ------------------------------------------------------------ fireplace

    /** From its button, or again after another app was in front. */
    private void openFire() {
        stopFire();
        if (Fire.left(quietSince, sinceStart()) == 0) { showHome(); return; }
        List<File> all = Fire.all(movies()), scenes = Scenes.all(movies());
        all.addAll(scenes);
        named = !scenes.isEmpty();
        fires = new Fires(all, kept().getString(LAST_FIRE, ""));
        if (fires.size() == 0) { noFire(); return; }
        screen = FIRE;
        scan++;                                // a search still running is ignored
        fire = fireView(false, new FireView.Watcher() {
            @Override public void failed(File f) { fireFailed(f); }
            @Override public void shown(File f) { fireShown(f); }
            @Override public Bitmap read(File f) { return readPhoto(f); }
        });
        ui.fire(fire);
        playFire(false);
        burnOn();
    }

    FireView fireView(boolean once, FireView.Watcher watcher) { return new FireView(this, once, watcher); }

    /** The one whose turn it is. It is remembered, also over a restart. */
    private void playFire(boolean slowly) {
        sceneIn(-1);
        String name = Scenes.key(fires.now());
        if (!name.equals(kept().getString(LAST_FIRE, ""))) kept().edit().putString(LAST_FIRE, name).apply();
        fire.play(fires.now(), Scenes.is(fires.now()), slowly);
        fire.hint(fires.at(), fires.size(), named ? Scenes.name(fires.now()) : null);
        if (fire.shows(fires.now())) fireShown(fires.now());   // there and back again before it was closed
    }

    private void stepFire(int way) {
        if (fire != null && fires.step(way)) playFire(false);
    }

    /** It is on the screen now. A picture goes on to the next picture by itself; a video stays until someone presses a key. */
    private void fireShown(File f) {
        if (fire == null || !f.equals(fires.now()) || !Photos.isPhoto(f.getName())) return;
        sceneIn(Scenes.TIME);
    }

    /** When the next picture comes by itself; -1 is never. */
    void sceneIn(long ms) {
        main.removeCallbacks(nextScene);
        if (ms >= 0) main.postDelayed(nextScene, ms);
    }

    private void nextScene() {
        if (screen == FIRE && fire != null && fires.nextPicture()) playFire(true);
    }

    /** One that does not play is passed over. */
    private void fireFailed(File f) {
        if (fire == null) return;
        if (fires.failed(f)) playFire(false); else noFire();
    }

    private void noFire() { say(named ? "That did not open" : "The fireplace did not open", "Please try again."); }

    private SharedPreferences kept() { return getSharedPreferences("home", MODE_PRIVATE); }

    private void stopFire() {
        main.removeCallbacks(fireEnd);
        sceneIn(-1);
        fading = 0;
        if (fire != null) fire.stop();
        fire = null;
    }

    /** Four hours from the last key. A key while it is going out lights it again. */
    private void burnOn() {
        main.removeCallbacks(fireEnd);
        if (fire == null) return;
        if (fading > 0) fire.level(1);
        fading = 0;
        main.postDelayed(fireEnd, Fire.left(quietSince, sinceStart()));
    }

    private void fireEnd() {
        if (screen != FIRE || fire == null) return;
        if (fading == 0 && Fire.left(quietSince, sinceStart()) > 0) { burnOn(); return; }
        if (++fading > Fire.STEPS) { showHome(); return; }
        fire.level(Fire.level(fading));
        main.postDelayed(fireEnd, Fire.STEP);
    }

    /** Up, Down and the volume keys. Android's own volume bar would be over the picture, so none is shown. */
    private boolean fireVolume(int key, boolean down) {
        int to;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_VOLUME_UP: to = Fire.LOUDER; break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_VOLUME_DOWN: to = Fire.QUIETER; break;
            case KeyEvent.KEYCODE_VOLUME_MUTE: to = Fire.MUTE; break;
            default: return false;
        }
        if (down) volume(to);
        return true;
    }

    void volume(int to) { getSystemService(AudioManager.class).adjustStreamVolume(Fire.MUSIC, to, 0); }
}
