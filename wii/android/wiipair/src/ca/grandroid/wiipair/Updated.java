package ca.grandroid.wiipair;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** This app was just updated, perhaps while a controller was on. */
public class Updated extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) RestService.start(c); }
}
