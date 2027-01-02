package com.videotourzala.zellogateway;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

/** Keeps the gateway process at foreground-service priority while the UI is backgrounded. */
public class GatewayKeepAliveService extends Service {
    public static volatile boolean isServiceActive = false;
    private static volatile long startedAtElapsed = 0L;
    private static final String CHANNEL_ID = "vtz_gateway_running";
    private static final int NOTIFICATION_ID = 1901;
    private static final long WAKELOCK_RENEW_MS = 60_000L;
    private static final long WAKELOCK_TIMEOUT_MS = 5 * 60_000L;
    private static final long SCHEDULE_CHECK_MS = 30_000L;
    private static final long SCHEDULE_GRACE_MS = 10 * 60_000L;
    private static final long SCHEDULE_RETRY_MS = 5 * 60_000L;
    private static final String ACTION_SCHEDULE_STATE = "com.videotourzala.zellogateway.GATEWAY_SCHEDULE_STATE";
    public static final String ACTION_RADIO_CONTROLLER_INIT =
            "com.videotourzala.zellogateway.RADIO_CONTROLLER_INIT";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final LocalBinder binder = new LocalBinder();
    private GatewayRadioController radioController;
    private DiagnosticLogger radioLogger;
    private boolean foregroundStarted;

    public final class LocalBinder extends Binder {
        public GatewayKeepAliveService getService() { return GatewayKeepAliveService.this; }
    }

    public GatewayRadioController getRadioController() { return radioController; }

    public void setRadioListener(GatewayRadioController.Listener listener) {
        if (radioController != null) radioController.setListener(listener);
    }

    public void refreshUsbRadio() {
        if (radioController != null) radioController.refreshUsb();
    }

    public void ensureRadioForeground() {
        getSharedPreferences("orfeusz_gateway", MODE_PRIVATE).edit()
                .putBoolean("radio_controller_active", true).apply();
        promoteToForeground(microphoneCaptureActive, true);
        ensureWakeLockRenewal();
    }

    public void stopRadioHardware() {
        getSharedPreferences("orfeusz_gateway", MODE_PRIVATE).edit()
                .putBoolean("radio_controller_active", false).apply();
        if (radioController != null) radioController.stop();
    }

    public void logRadioDiagnostic(String category, String message) {
        if (radioLogger != null) radioLogger.log(category, message);
    }

    private void ensureWakeLockRenewal() {
        acquireWakeLock();
        handler.removeCallbacks(renewWakeLock);
        handler.postDelayed(renewWakeLock, WAKELOCK_RENEW_MS);
    }
    private long nextScheduleRecheckAt = 0L;
    private boolean lastScheduleStandby = false;
    private PowerManager.WakeLock wakeLock;
    private volatile boolean microphoneCaptureActive;

    private final Runnable renewWakeLock = new Runnable() {
        @Override public void run() {
            acquireWakeLock();
            handler.postDelayed(this, WAKELOCK_RENEW_MS);
        }
    };

    private final Runnable checkGatewaySchedule = new Runnable() {
        @Override public void run() {
            evaluateGatewaySchedule();
            handler.postDelayed(this, SCHEDULE_CHECK_MS);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        isServiceActive = true;
        startedAtElapsed = android.os.SystemClock.elapsedRealtime();
        createChannel();
        // Do not select a foreground-service type in onCreate(). The start
        // Intent is only available in onStartCommand(); selecting
        // CONNECTED_DEVICE here breaks VOX Papagaj when no USB device is used.
        getSharedPreferences("orfeusz_gateway", MODE_PRIVATE).edit()
                .putBoolean("radio_tx_active", false).apply();
        radioLogger = new DiagnosticLogger(this);
        radioController = new GatewayRadioController(this, this::ensureRadioForeground);
        radioController.start();
        handler.post(checkGatewaySchedule);
    }

    private void evaluateGatewaySchedule() {
        android.content.SharedPreferences prefs = getSharedPreferences("orfeusz_gateway", MODE_PRIVATE);
        boolean enabled = prefs.getBoolean("gateway_schedule_enabled", false);
        String start = prefs.getString("gateway_schedule_start", "22:00");
        String end = prefs.getString("gateway_schedule_end", "06:00");
        long now = System.currentTimeMillis();
        boolean inWindow = enabled && isWithinSchedule(now, start, end);
        if (!inWindow) {
            nextScheduleRecheckAt = 0L;
            setScheduleStandby(prefs, false);
            return;
        }
        if (prefs.getBoolean("gateway_schedule_standby", false)) return;
        if (now < nextScheduleRecheckAt) return;

        long lastTx = prefs.getLong("last_tx_wall_ms", 0L);
        boolean txActive = prefs.getBoolean("radio_tx_active", false);
        if (txActive || (lastTx > 0L && now - lastTx < SCHEDULE_GRACE_MS)) {
            nextScheduleRecheckAt = now + SCHEDULE_RETRY_MS;
            Log.i("OG-Schedule", "Időzített kikapcsolás 5 perccel elhalasztva: adási aktivitás volt az elmúlt 10 percben vagy még aktív.");
            return;
        }
        nextScheduleRecheckAt = 0L;
        setScheduleStandby(prefs, true);
    }

    private boolean isWithinSchedule(long now, String start, String end) {
        try {
            String[] a = start.split(":");
            String[] b = end.split(":");
            if (a.length != 2 || b.length != 2) return false;
            int startMinutes = Integer.parseInt(a[0]) * 60 + Integer.parseInt(a[1]);
            int endMinutes = Integer.parseInt(b[0]) * 60 + Integer.parseInt(b[1]);
            if (startMinutes < 0 || startMinutes >= 1440 || endMinutes < 0 || endMinutes >= 1440
                    || startMinutes == endMinutes) return false;
            java.util.Calendar calendar = java.util.Calendar.getInstance();
            calendar.setTimeInMillis(now);
            int minute = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60
                    + calendar.get(java.util.Calendar.MINUTE);
            return startMinutes < endMinutes
                    ? minute >= startMinutes && minute < endMinutes
                    : minute >= startMinutes || minute < endMinutes;
        } catch (Exception ignored) { return false; }
    }

    private void setScheduleStandby(android.content.SharedPreferences prefs, boolean standby) {
        if (lastScheduleStandby == standby && prefs.getBoolean("gateway_schedule_standby", false) == standby) return;
        lastScheduleStandby = standby;
        prefs.edit().putBoolean("gateway_schedule_standby", standby).apply();
        Intent event = new Intent(ACTION_SCHEDULE_STATE).setPackage(getPackageName());
        event.putExtra("standby", standby);
        sendBroadcast(event);
        Log.i("OG-Schedule", standby ? "Időzített Gateway üzemszünet aktiválva." : "Időzített Gateway üzemszünet feloldva.");
    }

    private void promoteToForeground(boolean microphoneActive, boolean connectedDeviceActive) {
        microphoneCaptureActive = microphoneActive;
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 30) {
            int types = 0;
            if (connectedDeviceActive) types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
            if (microphoneActive) types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            if (hasLocationPermission()) types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
            if (types == 0) {
                // The service is only used for microphone capture or an
                // attached USB gateway; avoid starting an untyped FGS.
                throw new IllegalStateException("Nincs érvényes előtérszolgáltatás-típus");
            }
            startForeground(NOTIFICATION_ID, notification, types);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        foregroundStarted = true;
    }

    private void promoteZelloVoxForeground() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            int types = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
            boolean radioActive = getSharedPreferences("orfeusz_gateway", MODE_PRIVATE)
                    .getBoolean("radio_controller_active", false);
            if (radioActive) types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
            startForeground(NOTIFICATION_ID, notification, types);
        } else if (Build.VERSION.SDK_INT >= 30) {
            startForeground(NOTIFICATION_ID, notification);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        foregroundStarted = true;
        ensureWakeLockRenewal();
    }

    private boolean hasLocationPermission() {
        if (Build.VERSION.SDK_INT < 23) return true;
        return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void acquireWakeLock() {
        try {
            if (wakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null) wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                        "OrfeuszGateway:CpuKeepAlive");
            }
            if (wakeLock != null && !wakeLock.isHeld()) wakeLock.acquire(WAKELOCK_TIMEOUT_MS);
        } catch (Exception ignored) { }
    }

    private String getLanguage() {
        String saved = getSharedPreferences("orfeusz_gateway", MODE_PRIVATE)
                .getString("ui_language", "");
        if (!saved.isEmpty()) return saved;
        String device = java.util.Locale.getDefault().getLanguage();
        return ("hu".equals(device) || "de".equals(device) || "ru".equals(device) || "en".equals(device))
                ? device : "en";
    }

    private String[] notificationTexts() {
        switch (getLanguage()) {
            case "en": return new String[]{"Orfeusz Gateway active",
                    "The radio gateway is running in the background. Stop it in the app.",
                    "Orfeusz Gateway", "Background radio gateway status"};
            case "de": return new String[]{"Orfeusz Gateway aktiv",
                    "Das Funk-Gateway läuft im Hintergrund. Beenden Sie es in der App.",
                    "Orfeusz Gateway", "Status des Funk-Gateways im Hintergrund"};
            case "ru": return new String[]{"Orfeusz Gateway активен",
                    "Радиошлюз работает в фоновом режиме. Остановите его в приложении.",
                    "Orfeusz Gateway", "Состояние фонового радиошлюза"};
            case "hu":
            default: return new String[]{"Orfeusz Gateway aktív",
                    "A rádiókapu működik a háttérben. Leállítás az alkalmazásban.",
                    "Orfeusz Gateway", "Az Orfeusz Gateway háttérben működő rádiókapu állapota"};
        }
    }

    private Notification buildNotification() {
        String[] t = notificationTexts();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        Intent openApp = new Intent(this, MainActivity.class);
        openApp.setAction("com.videotourzala.zellogateway.OPEN_GATEWAY");
        openApp.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent contentIntent = PendingIntent.getActivity(this, 1902,
                openApp, pendingFlags);
        return builder.setSmallIcon(R.drawable.ic_stat_walkie_talkie)
                .setContentTitle(t[0]).setContentText(t[1])
                .setContentIntent(contentIntent)
                .setCategory(Notification.CATEGORY_SERVICE).setOngoing(true)
                .setAutoCancel(false).setOnlyAlertOnce(true).build();
    }

    private void updateNotification() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification());
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            String[] t = notificationTexts();
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    t[2], NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(t[3]);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        createChannel();
        android.content.SharedPreferences prefs = getSharedPreferences("orfeusz_gateway", MODE_PRIVATE);
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_RADIO_CONTROLLER_INIT.equals(action)) {
            // The Activity starts and binds this service while visible. The
            // radio controller promotes it to a connected-device FGS only
            // after the user has selected/authorized a physical adapter.
            if (radioController != null) radioController.refreshUsb();
        } else if ("com.videotourzala.zellogateway.ZELLO_VOX_ON".equals(action)) {
            prefs.edit().putBoolean("zello_vox_fgs_active", true).apply();
            promoteZelloVoxForeground();
        } else if ("com.videotourzala.zellogateway.ZELLO_VOX_OFF".equals(action)) {
            prefs.edit().putBoolean("zello_vox_fgs_active", false).apply();
            boolean connectedDevice = intent.getBooleanExtra("connected_device_active", false);
            if (connectedDevice) {
                promoteToForeground(false, true);
            } else if (prefs.getBoolean("papagaj_microphone_fgs_active", false)) {
                boolean papagajConnected = prefs.getBoolean("papagaj_microphone_fgs_connected", false);
                promoteToForeground(true, papagajConnected);
            } else if (prefs.getBoolean("radio_controller_active", false)) {
                promoteToForeground(false, true);
            } else {
                handler.removeCallbacks(renewWakeLock);
                try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) { }
                wakeLock = null;
                isServiceActive = false;
                startedAtElapsed = 0L;
                if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
                else stopForeground(true);
                foregroundStarted = false;
                stopSelf(startId);
                return START_NOT_STICKY;
            }
        } else if ("com.videotourzala.zellogateway.PAPAGAJ_MICROPHONE_ON".equals(action)) {
            boolean connectedDevice = intent.getBooleanExtra("connected_device_active", false)
                    || prefs.getBoolean("radio_controller_active", false);
            prefs.edit().putBoolean("papagaj_microphone_fgs_active", true)
                    .putBoolean("papagaj_microphone_fgs_connected", connectedDevice).apply();
            promoteToForeground(true, connectedDevice);
        } else if ("com.videotourzala.zellogateway.PAPAGAJ_MICROPHONE_OFF".equals(action)) {
            boolean connectedDevice = intent.getBooleanExtra("connected_device_active", false);
            prefs.edit().putBoolean("papagaj_microphone_fgs_active", false)
                    .putBoolean("papagaj_microphone_fgs_connected", connectedDevice).apply();
            if (connectedDevice) {
                promoteToForeground(false, true);
            } else if (prefs.getBoolean("radio_controller_active", false)) {
                promoteToForeground(false, true);
            } else {
                handler.removeCallbacks(renewWakeLock);
                try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) { }
                wakeLock = null;
                isServiceActive = false;
                startedAtElapsed = 0L;
                if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
                else stopForeground(true);
                foregroundStarted = false;
                stopSelf(startId);
                return START_NOT_STICKY;
            }
        } else if (intent == null && prefs.getBoolean("zello_vox_fgs_active", false)) {
            promoteZelloVoxForeground();
        } else if (intent == null && prefs.getBoolean("papagaj_microphone_fgs_active", false)) {
            // START_STICKY may recreate the service with a null Intent. Restore
            // its original type so VOX Papagaj does not accidentally demand USB.
            boolean connectedDevice = prefs.getBoolean("papagaj_microphone_fgs_connected", false);
            promoteToForeground(true, connectedDevice);
        } else if (intent == null && prefs.getBoolean("radio_controller_active", false)) {
            promoteToForeground(false, true);
        } else if (intent == null) {
            // The service is also started in a lightweight, non-foreground
            // mode while the UI is open. Do not resurrect a phantom
            // connected-device foreground service after that idle instance
            // is reclaimed by Android.
            stopSelf(startId);
            return START_NOT_STICKY;
        } else {
            // Legacy explicit start without an action still means the normal
            // USB gateway and keeps its original connected-device behavior.
            prefs.edit().putBoolean("papagaj_microphone_fgs_active", false).apply();
            promoteToForeground(false, true);
        }
        if (foregroundStarted) ensureWakeLockRenewal();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (radioController != null) {
            radioController.stop();
            radioController = null;
        }
        if (radioLogger != null) {
            radioLogger.flush();
            radioLogger = null;
        }
        foregroundStarted = false;
        isServiceActive = false;
        startedAtElapsed = 0L;
        handler.removeCallbacks(renewWakeLock);
        handler.removeCallbacks(checkGatewaySchedule);
        try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) { }
        wakeLock = null;
        super.onDestroy();
    }

    public static String getUptimeText() {
        long started = startedAtElapsed;
        if (started <= 0L) return "Nem aktív";
        long seconds = Math.max(0L, android.os.SystemClock.elapsedRealtime() - started) / 1000L;
        long days = seconds / 86400L;
        long hours = (seconds % 86400L) / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secs = seconds % 60L;
        return days + " nap " + hours + " óra " + minutes + " perc " + secs + " mp";
    }

    @Override public IBinder onBind(Intent intent) { return binder; }
}
