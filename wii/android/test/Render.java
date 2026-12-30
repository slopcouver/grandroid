package ca.grandroid.lean;

import com.android.ide.common.rendering.api.*;
import com.android.resources.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.StringReader;
import java.util.*;
import org.kxml2.io.KXmlParser;

/**
 * Starts Android Studio's own copy of the Android screen code (layoutlib) on
 * the Mac, with a 1280x720 screen, and hands it to FrontTest (copied from the projector home screen's checks).
 * There is no Android system image needed.
 */
public class Render {
    static class Xml extends KXmlParser implements ILayoutPullParser {
        public Object getViewCookie() { return null; }
        public ResourceNamespace getLayoutNamespace() { return ResourceNamespace.RES_AUTO; }
    }
    static class Log implements ILayoutLog {
        public void error(String tag, String m, Object o, Object d) { System.err.println("layoutlib: " + tag + " " + m); }
        public void error(String tag, String m, Throwable t, Object o, Object d) {
            System.err.println("layoutlib: " + tag + " " + m);
            if (t != null) t.printStackTrace();
        }
    }
    static class Back extends LayoutlibCallback {
        public Object loadView(String n, Class[] sig, Object[] args) throws Exception {
            return Class.forName(n).getConstructor(sig).newInstance(args);
        }
        final Map<ResourceReference, Integer> ids = new HashMap<>();
        public ResourceReference resolveResourceId(int id) { return null; }
        public int getOrGenerateResourceId(ResourceReference r) { return ids.computeIfAbsent(r, x -> 0x7f000000 + ids.size()); }
        public ILayoutPullParser getParser(ResourceValue v) { return null; }
        public AdapterBinding getAdapterBinding(Object o, Map<String, String> m) { return null; }
        public ActionBarCallback getActionBarCallback() { return new ActionBarCallback(); }
        /** Android's own XML files, read from the SDK. */
        public org.xmlpull.v1.XmlPullParser createXmlParserForFile(String f) {
            try {
                KXmlParser x = new KXmlParser();
                x.setFeature("http://xmlpull.org/v1/doc/features.html#process-namespaces", true);
                String res = f.substring(f.lastIndexOf("res/"));
                x.setInput(new java.io.FileInputStream(new File(System.getProperty("sdk.data"), res)), "UTF-8");
                return x;
            } catch (Exception e) { throw new RuntimeException(f, e); }
        }
        public org.xmlpull.v1.XmlPullParser createXmlParserForPsiFile(String f) { return createXmlParserForFile(f); }
        public org.xmlpull.v1.XmlPullParser createXmlParser() { return new KXmlParser(); }
    }

    /** Android's own styles, with the theme the app names in its manifest. */
    static RenderResources resources(String data, HardwareConfig hw) {
        var repo = com.android.resources.aar.FrameworkResourceRepository.create(
                java.nio.file.Path.of(data, "framework_res.jar"), Set.of("en"), null, false);
        var conf = com.android.ide.common.resources.configuration.FolderConfiguration.getConfigForFolder(
                "values-en-sw480dp-large-land-notnight-hdpi-v30");
        return com.android.ide.common.resources.ResourceResolver.create(
                com.android.ide.common.resources.ResourceRepositoryUtil.getConfiguredResources(repo, conf).rowMap(),
                ResourceReference.style(ResourceNamespace.ANDROID, "Theme.Material.Light.NoActionBar.Fullscreen"));
    }

    static RenderSession open(String data) throws Exception {
        Map<String, String> props = new HashMap<>();
        for (String l : java.nio.file.Files.readAllLines(new File(data, "../build.prop").toPath())) {
            int i = l.indexOf('=');
            if (i > 0 && !l.startsWith("#")) props.put(l.substring(0, i), l.substring(i + 1));
        }
        Map<String, Integer> size = Map.of("match_parent", -1, "wrap_content", -2);
        com.android.layoutlib.bridge.Bridge b = new com.android.layoutlib.bridge.Bridge();
        if (!b.init(props, new File(data, "fonts"), data + "/mac-arm/lib64", data + "/icu/icudt76l.dat",
                data + "/hyphen-data", new String[] {data + "/keyboards/Generic.kcm"}, Map.of("layout_width", size, "layout_height", size), new Log())) {
            throw new IllegalStateException("layoutlib did not start");
        }
        Xml x = new Xml();
        x.setFeature("http://xmlpull.org/v1/doc/features.html#process-namespaces", true);
        x.setInput(new StringReader("<FrameLayout xmlns:android='http://schemas.android.com/apk/res/android' "
                + "android:layout_width='match_parent' android:layout_height='match_parent'/>"));
        HardwareConfig hw = new HardwareConfig(1280, 720, Density.HIGH, 240, 240, ScreenSize.LARGE,
                ScreenOrientation.LANDSCAPE, ScreenRound.NOTROUND, false);
        SessionParams p = new SessionParams(x, SessionParams.RenderingMode.NORMAL, "e", hw, resources(data, hw),
                new Back(), 30, 36, new Log());
        p.setForceNoDecor();
        p.setLocale("en");
        p.setTimeout(60000);
        RenderSession s = b.createSession(p);
        if (!s.getResult().isSuccess()) throw new IllegalStateException(s.getResult().getErrorMessage(), s.getResult().getException());
        return s;
    }

    static void save(RenderSession s, File out) throws Exception {
        Result r = s.render(true);
        if (!r.isSuccess()) throw new IllegalStateException(r.getErrorMessage(), r.getException());
        BufferedImage i = s.getImage(), rgb = new BufferedImage(i.getWidth(), i.getHeight(), BufferedImage.TYPE_INT_RGB);
        rgb.getGraphics().drawImage(i, 0, 0, null);
        javax.imageio.ImageIO.write(rgb, "png", out);
        System.out.println(out.getName() + " " + i.getWidth() + "x" + i.getHeight());
    }
}
