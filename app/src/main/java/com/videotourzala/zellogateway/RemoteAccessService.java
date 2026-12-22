package com.videotourzala.zellogateway;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/**
 * Owns the OG Remote HTTP server independently from MainActivity.
 *
 * Important lifecycle rule: the HTTP listener is started only after Android
 * has created this foreground service and onStartCommand has been delivered.
 * This avoids opening the socket first and only afterwards requesting an FGS.
 */
public final class RemoteAccessService extends Service {
    private static final String TAG = "OG-Remote";
    private static final String CHANNEL_ID = "og_remote_server";
    private static final int NOTIFICATION_ID = 1902;
    private static final String PREFS = "orfeusz_gateway";
    private static final String PREF_ENABLED = "remote_access_enabled";

    private static volatile RemoteAccessServer server;
    private static volatile RemoteAccessServer.Bridge bridge;
    private static volatile boolean serviceActive = false;
    private DiagnosticLogger serviceLogger;
    private RemoteAccessServer ownedServer;

    public static synchronized void configure(Context context, RemoteAccessServer.Bridge newBridge) {
        bridge = newBridge;
        if (server == null) {
            server = new RemoteAccessServer(context.getApplicationContext(), newBridge);
        } else {
            server.setBridge(newBridge);
        }
    }

    /**
     * Requests the foreground service. Does not bind the HTTP port here:
     * that is done from onStartCommand after startForeground().
     */
    public static synchronized boolean start(Context context) {
        Context app = context.getApplicationContext();
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(PREF_ENABLED, true).commit();
        try {
            Intent intent = new Intent(app, RemoteAccessService.class)
                    .setAction("com.videotourzala.zellogateway.action.START_REMOTE");
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(intent);
            else app.startService(intent);
            return true;
        } catch (Exception e) {
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putBoolean(PREF_ENABLED, false).apply();
            Log.e(TAG, "Remote foreground service start failed", e);
            return false;
        }
    }

    public static synchronized void stop(Context context) {
        Context app = context.getApplicationContext();
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(PREF_ENABLED, false).commit();
        try {
            if (server != null) server.stop();
        } catch (Exception e) {
            Log.w(TAG, "Remote server stop failed", e);
        }
        try {
            app.stopService(new Intent(app, RemoteAccessService.class));
        } catch (Exception e) {
            Log.e(TAG, "Remote service stop failed", e);
        }
    }

    public static RemoteAccessServer getServer() { return server; }
    public static boolean isServiceActive() { return serviceActive; }

    @Override public void onCreate() {
        super.onCreate();
        serviceActive = true;
        serviceLogger = new DiagnosticLogger(getApplicationContext());
        createChannel();
        // Must happen before any longer work and before opening the HTTP socket.
        startForeground(NOTIFICATION_ID, notification());
        log("A Remote előtérszolgáltatás elindult; HTTP listener indításra vár.");
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(PREF_ENABLED, false)) {
            log("A Remote hozzáférés nincs engedélyezve; szolgáltatás leáll.");
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        synchronized (RemoteAccessService.class) {
            if (server == null) {
                server = new RemoteAccessServer(getApplicationContext(), bridge);
            } else if (bridge != null) {
                server.setBridge(bridge);
            }

            ownedServer = server;

            // A sticky restart can recreate the service after process death.
            // In that case the Activity bridge is reattached when MainActivity
            // is next created; the listener itself can still be restored now.
            if (!server.isRunning()) {
                boolean started = server.start();
                log(started ? "A Remote HTTP szerver elindult a háttérszolgáltatásból."
                        : "HIBA: a Remote HTTP szerver nem tudott elindulni.");
                if (!started) {
                    // Keep the service alive so a later start/configure attempt
                    // can recover, but record the failed bind explicitly.
                    Log.e(TAG, "Remote HTTP server failed to bind");
                }
            } else {
                log("A Remote HTTP szerver már fut; dupla indítás kihagyva.");
            }
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        serviceActive = false;
        synchronized (RemoteAccessService.class) {
            try {
                if (ownedServer != null) ownedServer.stop();
            } catch (Exception e) {
                Log.w(TAG, "Error stopping Remote server during service destroy", e);
            }
            if (server == ownedServer) server = null;
            ownedServer = null;
        }
        log("A Remote előtérszolgáltatás leállt.");
        if (serviceLogger != null) {
            serviceLogger.flush();
            serviceLogger = null;
        }
        super.onDestroy();
    }

    private void log(String message) {
        Log.i(TAG, message);
        if (serviceLogger != null) serviceLogger.log("REMOTE-SERVICE", message);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "OG Remote szerver", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("A helyi hálózati távoli elérés működése");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification notification() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 1903, open, flags);
        return b.setSmallIcon(R.drawable.ic_stat_walkie_talkie)
                .setContentTitle("Orfeusz OG Remote aktív")
                .setContentText("A távoli kezelőfelület a helyi hálózaton fut.")
                .setContentIntent(pi).setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE).build();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
