package ca.grandroid.wiipair;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A Wii controller has just come on: start counting. */
public class Woken extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction()) && d != null && d.getName() != null && d.getName().startsWith("Nintendo")) RestService.start(c);
    }
}
