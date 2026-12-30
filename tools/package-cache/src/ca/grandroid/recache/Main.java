package ca.grandroid.recache;
import java.io.File;
/** Sets Android's saved app list aside once, so the next start reads every app afresh. Deletes nothing. */
public class Main extends android.app.Activity {
  @Override protected void onCreate(android.os.Bundle b) {
    super.onCreate(b);
    File a = new File("/data/system/package_cache"), o = new File("/data/system/package_cache.before-clean");
    String[] d = a.list(); StringBuilder s = new StringBuilder("uid " + android.os.Process.myUid() + " list " + java.util.Arrays.toString(d));
    if (d != null) for (String x : d) { String[] f = new File(a, x).list(); s.append(" ").append(x).append("=").append(f == null ? -1 : f.length); }
    s.append(" aside exists ").append(o.exists());
    if (a.exists() && !o.exists()) s.append(" renamed ").append(a.renameTo(o));
    android.util.Log.i("Recache", s.toString()); finish();
  }
}
