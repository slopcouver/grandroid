package ca.grandroid.lean;

import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.view.Choreographer;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Mac;
import ca.grandroid.wii.Pads;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * For testing only, not on the front page: am start -n ca.grandroid.lean/.PageActivity
 * Shows a game that is a page inside the app (Lean), and hands it what the controllers are doing.
 * The board counts if it is connected to this projector; otherwise the Mac's readings are used if a Mac is sending them.
 * Pairing is done once in the Wii test app.
 */
public class PageActivity extends Screen implements Choreographer.FrameCallback {
    private static final String HOME = "http://lean.local/";
    private WebView web;
    private WifiManager.WifiLock lock;
    private Mac mac;
    private String sent = "";
    private long when;
    private boolean on;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.setBackgroundColor(0xfff6f4ee);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String h = mac == null ? null : mac.host();
                return !("lean.local".equals(u.getHost()) || (h != null && h.equals(u.getHost())));    // our pages and the Mac's, nothing else
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!"lean.local".equals(u.getHost())) return null;
                String f = String.valueOf(u.getLastPathSegment());
                try { return new WebResourceResponse(f.endsWith(".mjs") ? "text/javascript" : "text/html", "utf-8", getAssets().open(f)); }
                catch (Exception e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null, new ByteArrayInputStream(new byte[0])); }
            }
        });
        setContentView(web);
        lock = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "lean");
        String p = getIntent().getStringExtra("page");
        web.loadUrl(HOME + (p != null && p.matches("[a-z]+\\.html") ? p : "lean.html"));
    }

    @Override protected void onResume() {
        super.onResume();
        web.onResume();
        web.requestFocus();
        lock.acquire();
        mac = new Mac(getPreferences(MODE_PRIVATE).getString("host", null), getIntent().getIntExtra("port", 8791), () -> board() != null);
        on = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override protected void onPause() {
        on = false;
        if (mac.host() != null) getPreferences(MODE_PRIVATE).edit().putString("host", mac.host()).apply();
        mac.stop();
        web.onPause();
        lock.release();
        super.onPause();
    }

    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }

    /** Someone on a board that is connected to the Mac counts as somebody too. */
    @Override protected void look(List<Pads.Pad> all, Idle idle, long now) {
        super.look(all, idle, now);
        Matcher m = KG.matcher(String.valueOf(mac.live()));
        if (!m.find()) return;
        double[] kg = new double[4];
        for (int i = 0; i < 4; i++) kg[i] = Double.parseDouble(m.group(i + 1));
        idle.corners(kg, now);
    }
    private static final Pattern KG = Pattern.compile("\"kg\":\\[(-?[\\d.]+),(-?[\\d.]+),(-?[\\d.]+),(-?[\\d.]+)\\]");

    private Pads.Pad board() { for (Pads.Pad p : wii.pads().all()) if (p.board) return p; return null; }

    /** Once per picture: tell the page if anything changed, and at least twice a second so it knows we are here. */
    @Override public void doFrame(long now) {
        if (!on) return;
        Choreographer.getInstance().postFrameCallback(this);
        boolean direct = board() != null;
        String live = direct ? null : mac.live(), pads = wii.pads().json(), h = mac.host();
        String m = "{\"src\":\"" + (direct ? "board" : live != null ? "mac" : "none") + "\",\"mac\":" + live
            + ",\"steady\":" + (h == null ? "null" : "\"http://" + h + ":8791/steady\"") + "," + pads.substring(1);
        if (m.equals(sent) && now - when < 500000000L) return;
        sent = m;
        when = now;
        web.evaluateJavascript("window.feed&&feed(" + m + ")", null);
    }
}
