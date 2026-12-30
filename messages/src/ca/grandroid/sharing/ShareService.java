package ca.grandroid.sharing;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

import java.io.FileDescriptor;
import java.io.PrintWriter;

/** Keeps the server running while the projector is on. Its notification makes no sound and is not shown on a projector. */
public class ShareService extends Service {
    @Override public int onStartCommand(Intent i, int flags, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("on", "Messages", NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "on").setSmallIcon(android.R.drawable.sym_action_email)
                .setContentTitle("Messages can arrive").build());
        Store.daemon(((App) getApplication()).server::start, "messages-start").start();     // not on the screen's thread
        return START_STICKY;
    }

    @Override public void onDestroy() {
        ((App) getApplication()).server.stop();
        super.onDestroy();
    }

    /** adb shell dumpsys activity service ca.grandroid.sharing/.ShareService */
    @Override protected void dump(FileDescriptor f, PrintWriter w, String[] a) { w.println("Messages: " + ((App) getApplication()).server.says()); }

    @Override public IBinder onBind(Intent i) { return null; }
}
