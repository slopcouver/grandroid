package ca.grandroid.sharing;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The projector was switched on, or a new version was installed. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { App.serve(c.getApplicationContext()); }
}
