package com.videotourzala.zellogateway;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.bluetooth.BluetoothDevice;

import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;
import com.videotourzala.zellogateway.bleengine.Ch9143BleUartEngine;
import com.videotourzala.zellogateway.usbengine.UsbUartAdapterBackend;
import com.videotourzala.zellogateway.usbengine.UsbUartEngine;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Owns every physical USB-UART and BLE-UART resource for the lifetime of
 * GatewayKeepAliveService. MainActivity is a client/listener only.
 */
public final class GatewayRadioController {
    public interface Host {
        void ensureRadioForeground();
    }

    public interface Listener {
        void onLog(String category, String message);
        void onAdapterChanged();
        void onUsbConnected(String name, UsbDevice device);
        void onUsbDisconnected(String name, boolean bleStillConnected);
        void onCtsSample(boolean asserted, boolean fromBle);
        void onCtsError(String error, int consecutiveErrors);
        void onBleDeviceFound(BluetoothDevice device, String name, int rssi);
        void onBleConnected(String name);
        void onBleDisconnected(String reason, boolean usbAvailable);
        void onBleRtsChanged(boolean transmit);
        void onBleRtsWriteFailed(boolean transmit, Boolean confirmedTransmit);
    }

    private static final String ACTION_USB_PERMISSION =
            "com.videotourzala.zellogateway.SERVICE_USB_PERMISSION";
    private static final long USB_RECONNECT_INTERVAL_MS = 2000L;
    private static final long USB_HEALTH_INTERVAL_MS = 10000L;
    private static final long USB_SETTLE_INTERVAL_MS = 1000L;
    private static final long CTS_POLL_INTERVAL_MS = 10L;
    private static final int USB_RECOVERY_ERROR_THRESHOLD = 3;
    private static final long USB_RECOVERY_COOLDOWN_MS = 10000L;
    private static final long USB_OWNER_CONFLICT_LOG_INTERVAL_MS = 30000L;
    private static final Object PROCESS_USB_OWNER_LOCK = new Object();
    private static GatewayRadioController processUsbOwner;

    private final GatewayKeepAliveService service;
    private final String controllerInstanceId = UUID.randomUUID().toString();
    private final Context context;
    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Object portLock = new Object();
    private final UsbManager usbManager;
    private final UsbUartEngine usbEngine;
    private final Ch9143BleUartEngine bleEngine;
    private final LinkedHashMap<String, BluetoothDevice> foundBleDevices = new LinkedHashMap<>();

    private volatile Listener listener;
    private volatile UsbSerialPort port;
    private volatile UsbDeviceConnection usbConnection;
    private volatile UsbDevice activeUsbDevice;
    private volatile UsbUartAdapterBackend activeBackend;
    private volatile String activeAdapterName = "NINCS ADAPTER";
    private volatile String lastUsbEvent = "Még nem történt USB-esemény";
    private volatile boolean usbPermissionPending;
    private volatile UsbDevice pendingPermissionDevice;
    private volatile int deniedPermissionDeviceId = -1;
    private volatile boolean stopping;
    private volatile boolean radioTransmitting;
    private volatile boolean ctsPollingEnabled = true;
    private volatile int consecutiveCtsErrors;
    private volatile int usbConnectCount;
    private volatile int usbDisconnectCount;
    private volatile int usbErrorCount;
    private volatile long lastRecoveryElapsed;
    private volatile boolean recoveryRunning;
    private volatile String lastCtsError = "";

    private ScheduledExecutorService ctsExecutor;
    private ScheduledFuture<?> ctsFuture;
    private RandomAccessFile usbOwnershipFile;
    private FileLock usbOwnershipLock;
    private volatile long lastUsbOwnerConflictLogElapsed;
    private boolean started;
    private boolean receiversRegistered;

    private final Runnable reconnectWatchdog = new Runnable() {
        @Override public void run() {
            if (stopping) return;
            if (port == null && !usbPermissionPending && !bleEngine.isConnected()) refreshUsb();
            handler.postDelayed(this, USB_RECONNECT_INTERVAL_MS);
        }
    };

    private final Runnable hostHealthWatchdog = new Runnable() {
        @Override public void run() {
            if (stopping) return;
            UsbDevice current = activeUsbDevice;
            if (current != null && port != null && !bleEngine.isConnected()
                    && !isDeviceStillPresent(current)) {
                log("USB-HOST", "Az Android USB-eszközlistájából eltűnt az aktív adapter.");
                requestUsbRecovery("Az Android USB-eszközlistája már nem tartalmazza az aktív adaptert");
            }
            handler.postDelayed(this, USB_HEALTH_INTERVAL_MS);
        }
    };

    private final BroadcastReceiver usbPermissionReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context receiverContext, Intent intent) {
            if (intent == null || !ACTION_USB_PERMISSION.equals(intent.getAction())) return;
            usbPermissionPending = false;
            UsbDevice grantedDevice = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
            pendingPermissionDevice = null;
            usbPermissionPending = false;
            boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
            if (granted && grantedDevice != null && usbManager.hasPermission(grantedDevice)) {
                deniedPermissionDeviceId = -1;
                log("USB", "USB-engedély megadva: " + grantedDevice.getDeviceName());
                refreshUsb();
            } else {
                // Do not reopen the system permission dialog every two seconds
                // after the user denies it. A physical detach/reattach clears this.
                deniedPermissionDeviceId = grantedDevice == null ? -1 : grantedDevice.getDeviceId();
                log("USB-HIBA", "USB-engedély megtagadva.");
                notifyAdapterChanged();
            }
        }
    };

    private final BroadcastReceiver usbConnectionReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context receiverContext, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            UsbDevice device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
            if (UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(action)) {
                usbPermissionPending = false;
                if (device != null && deniedPermissionDeviceId == device.getDeviceId())
                    deniedPermissionDeviceId = -1;
                log("USB", "USB-eszköz csatlakoztatva: "
                        + (device == null ? "ismeretlen" : device.getDeviceName()));
                notifyAdapterChanged();
                handler.postDelayed(() -> refreshUsb(), 350L);
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                if (device == null || isActiveDevice(device) || isPendingPermissionDevice(device)
                        || isDeniedPermissionDevice(device))
                    handleUsbDetached(device);
                else notifyAdapterChanged();
                handler.postDelayed(() -> refreshUsb(), 350L);
            }
        }
    };

    public GatewayRadioController(GatewayKeepAliveService service, Host host) {
        if (service == null || host == null) throw new IllegalArgumentException("Service and host are required");
        this.service = service;
        this.context = service.getApplicationContext();
        this.host = host;
        this.usbManager = (UsbManager) service.getSystemService(Context.USB_SERVICE);
        this.usbEngine = new UsbUartEngine(context);
        this.bleEngine = new Ch9143BleUartEngine(context, createBleListener());
    }

    public synchronized void start() {
        if (started) return;
        started = true;
        stopping = false;
        registerReceivers();
        log("RADIO-CONTROLLER", "Rádióvezérlő elindult; controller=" + controllerInstanceId);
        handler.post(reconnectWatchdog);
        handler.postDelayed(hostHealthWatchdog, USB_HEALTH_INTERVAL_MS);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
        notifyAdapterChanged();
    }

    public void setCtsPollingEnabled(boolean enabled) {
        ctsPollingEnabled = enabled;
        if (!enabled || bleEngine.isConnected()) stopCtsPolling();
        else startCtsPolling();
    }

    public boolean isUsbConnected() {
        return port != null && usbConnection != null && activeBackend != null;
    }

    public boolean isRadioTransmitting() { return radioTransmitting; }

    public boolean isBleConnected() { return bleEngine.isConnected(); }

    public boolean hasConnectedAdapter() { return isBleConnected() || isUsbConnected(); }

    public boolean hasUsbBackend() { return activeBackend != null; }

    public boolean hasUsbPermission() {
        UsbDevice device = activeUsbDevice;
        return device != null && usbManager != null && usbManager.hasPermission(device);
    }

    public UsbDevice getActiveUsbDevice() { return activeUsbDevice; }

    public String getActiveAdapterName() {
        if (bleEngine.isConnected()) return activeAdapterName;
        if (activeBackend != null) return activeBackend.getProfile().getDisplayName();
        return activeAdapterName;
    }

    public String getLastUsbEvent() { return lastUsbEvent; }
    public int getUsbConnectCount() { return usbConnectCount; }
    public int getUsbDisconnectCount() { return usbDisconnectCount; }
    public int getUsbErrorCount() { return usbErrorCount; }
    public int getBleRssi() { return bleEngine.isConnected() ? bleEngine.getLatestRssi() : -127; }
    public boolean isBleCtsAsserted() { return bleEngine.isConnected() && bleEngine.isCtsAsserted(); }
    public Boolean getEffectiveBleTransmit() { return bleEngine.getEffectiveRtsTransmit(); }
    public Boolean getConfirmedBleTransmit() { return bleEngine.getConfirmedRtsTransmit(); }
    public boolean isBleScanning() { return bleEngine.isScanning(); }

    public boolean isSupportedUsbAdapter(UsbDevice device) {
        return device != null && usbEngine.findBackend(device.getVendorId(), device.getProductId()) != null;
    }

    public String adapterNameFor(UsbDevice device) {
        if (device == null) return "ISMERETLEN";
        UsbUartAdapterBackend backend = usbEngine.findBackend(device.getVendorId(), device.getProductId());
        return backend == null ? "ISMERETLEN" : backend.getProfile().getDisplayName();
    }

    public String getDetectedUsbAdapterName() {
        if (isUsbConnected() && activeBackend != null) return activeBackend.getProfile().getDisplayName();
        if (usbManager == null) return "NINCS ADAPTER";
        try {
            List<UsbSerialDriver> drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager);
            UsbSerialDriver driver = usbEngine.findSupportedDriver(drivers);
            if (driver != null) return adapterNameFor(driver.getDevice());
            return usbManager.getDeviceList().isEmpty() ? "NINCS ADAPTER" : "NEM TÁMOGATOTT";
        } catch (Exception e) {
            return "NINCS ADAPTER";
        }
    }

    public ArrayList<BluetoothDevice> getFoundBleDevices() {
        synchronized (foundBleDevices) {
            return new ArrayList<>(foundBleDevices.values());
        }
    }

    public void refreshUsb() {
        if (stopping || usbManager == null) return;
        handler.post(this::refreshUsbOnMain);
    }

    private void refreshUsbOnMain() {
        if (stopping || usbManager == null || usbPermissionPending || isUsbConnected()) return;
        try {
            List<UsbSerialDriver> drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager);
            UsbSerialDriver driver = usbEngine.findSupportedDriver(drivers);
            if (bleEngine.isConnected()) {
                if (driver != null) {
                    String detected = adapterNameFor(driver.getDevice())
                            + " USB-adapter felismerve; megnyitása a BLE-kapcsolat aktív idejére elhalasztva.";
                    if (!detected.equals(lastUsbEvent)) {
                        lastUsbEvent = detected;
                        log("USB-FELISMERÉS", detected);
                    }
                }
                notifyAdapterChanged();
                return;
            }
            if (driver == null) {
                notifyAdapterChanged();
                return;
            }
            UsbDevice device = driver.getDevice();
            if (deniedPermissionDeviceId == device.getDeviceId()) {
                notifyAdapterChanged();
                return;
            }
            if (!usbManager.hasPermission(device)) {
                requestUsbPermission(device);
                return;
            }
            openDriver(driver);
        } catch (SecurityException e) {
            log("USB-HIBA", "USB-eszközlista vagy engedély lekérdezése sikertelen: " + e.getMessage());
            notifyAdapterChanged();
        } catch (Exception e) {
            log("USB-HIBA", "USB-felismerési hiba: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            notifyAdapterChanged();
        }
    }

    private void requestUsbPermission(UsbDevice device) {
        if (usbPermissionPending || device == null) return;
        try {
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_MUTABLE;
            Intent permissionIntent = new Intent(ACTION_USB_PERMISSION).setPackage(context.getPackageName());
            PendingIntent pending = PendingIntent.getBroadcast(context, 1910, permissionIntent, flags);
            usbPermissionPending = true;
            pendingPermissionDevice = device;
            usbManager.requestPermission(device, pending);
            log("USB", "USB-engedélykérés: " + device.getDeviceName());
            notifyAdapterChanged();
        } catch (Exception e) {
            usbPermissionPending = false;
            pendingPermissionDevice = null;
            log("USB-HIBA", "USB-engedélykérés sikertelen: " + e.getMessage());
        }
    }

    private void openDriver(UsbSerialDriver driver) {
        if (stopping || bleEngine.isConnected() || isUsbConnected()) return;
        UsbDevice device = driver.getDevice();
        UsbDeviceConnection connection = null;
        UsbSerialPort openedPort = null;
        boolean ownerUnavailable = false;
        try {
            synchronized (portLock) {
                if (stopping || bleEngine.isConnected() || isUsbConnected()) return;
                closeUsbLocked();
                if (!acquireUsbOwnershipLocked()) {
                    ownerUnavailable = true;
                } else {
                    host.ensureRadioForeground();
                    connection = usbManager.openDevice(device);
                    if (connection == null) throw new IllegalStateException("Nem sikerült megnyitni az USB-eszközt.");
                    UsbUartAdapterBackend backend = usbEngine.findBackend(device.getVendorId(), device.getProductId());
                    if (backend == null) throw new IllegalStateException("Nincs regisztrált USB-UART backend ehhez az adapterhez");
                    openedPort = usbEngine.openPort(backend, driver, connection, 19200);
                    usbConnection = connection;
                    port = openedPort;
                    activeUsbDevice = device;
                    activeBackend = backend;
                    activeAdapterName = backend.getProfile().getDisplayName();
                    radioTransmitting = false;
                    consecutiveCtsErrors = 0;
                    lastCtsError = "";
                    usbConnectCount++;
                    lastUsbEvent = activeAdapterName + " csatlakoztatva: " + device.getDeviceName();
                }
            }
            if (ownerUnavailable) {
                long now = android.os.SystemClock.elapsedRealtime();
                if (lastUsbOwnerConflictLogElapsed == 0L
                        || now - lastUsbOwnerConflictLogElapsed >= USB_OWNER_CONFLICT_LOG_INTERVAL_MS) {
                    lastUsbOwnerConflictLogElapsed = now;
                    lastUsbEvent = "USB-adaptert egy másik Orfeusz vezérlő használja";
                    log("USB-FOGLALTSÁG", "A(z) " + device.getDeviceName()
                            + " adaptert egy másik folyamat vagy vezérlő már birtokolja; második megnyitás tiltva.");
                }
                notifyAdapterChanged();
                return;
            }
            service.onRadioTransportConnected("USB UART csatlakozott");
            log("USB", lastUsbEvent + " VID:PID="
                    + String.format(java.util.Locale.US, "%04X:%04X", device.getVendorId(), device.getProductId())
                    + "; controller=" + controllerInstanceId);
            log("USB", "Az UART megnyitása és az RTS vételi készenléti állapotának beállítása sikeres.");
            notifyAdapterChanged();
            Listener current = listener;
            if (current != null) handler.post(() -> {
                Listener latest = listener;
                if (latest != null) latest.onUsbConnected(activeAdapterName, device);
            });
            handler.postDelayed(() -> {
                if (!stopping && isUsbConnected() && activeUsbDevice != null
                        && activeUsbDevice.getDeviceId() == device.getDeviceId()) {
                    if (context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                            .getBoolean("vox_hold_enabled", false)) {
                        log("ENGINE", "USB stabilizáció befejeződött; VOX módban a CTS-figyelés nem indul.");
                    } else {
                        log("ENGINE", "USB stabilizáció befejeződött; CTS-figyelés indul.");
                        startCtsPolling();
                    }
                }
            }, USB_SETTLE_INTERVAL_MS);
        } catch (Exception e) {
            synchronized (portLock) {
                if (openedPort != null) try { openedPort.close(); } catch (Exception ignored) { }
                if (connection != null) try { connection.close(); } catch (Exception ignored) { }
                port = null;
                usbConnection = null;
                activeUsbDevice = null;
                activeBackend = null;
                releaseUsbOwnershipLocked();
            }
            log("USB-HIBA", e.getClass().getSimpleName() + ": " + e.getMessage());
            notifyAdapterChanged();
        }
    }

    private void handleUsbDetached(UsbDevice detached) {
        UsbDevice active = activeUsbDevice;
        if (active != null && detached != null && active.getDeviceId() != detached.getDeviceId()) {
            notifyAdapterChanged();
            return;
        }
        String detachedName = activeBackend == null ? "USB-UART" : activeBackend.getProfile().getDisplayName();
        stopCtsPolling();
        synchronized (portLock) { closeUsbLocked(); }
        usbPermissionPending = false;
        pendingPermissionDevice = null;
        deniedPermissionDeviceId = -1;
        usbDisconnectCount++;
        lastUsbEvent = detachedName + " leválasztva";
        boolean bleRemains = bleEngine.isConnected();
        if (!bleRemains) {
            activeAdapterName = "NINCS ADAPTER";
            service.onRadioTransportDisconnected("USB adapter lecsatlakozott");
        }
        log("USB", lastUsbEvent);
        notifyAdapterChanged();
        Listener current = listener;
        if (current != null) handler.post(() -> {
            Listener latest = listener;
            if (latest != null) latest.onUsbDisconnected(detachedName, bleRemains);
        });
    }

    private void requestUsbRecovery(String reason) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (stopping || recoveryRunning || now - lastRecoveryElapsed < USB_RECOVERY_COOLDOWN_MS) return;
        recoveryRunning = true;
        lastRecoveryElapsed = now;
        handler.post(() -> {
            log("USB-RECOVERY", "Automatikus USB Engine-helyreállítás indul: " + reason);
            service.onRadioTransportDisconnected("USB helyreállítás indul");
            stopCtsPolling();
            synchronized (portLock) {
                try {
                    if (port != null && activeBackend != null)
                        usbEngine.setPtt(activeBackend, port, false,
                                context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                                        .getBoolean("rts_active_low", true));
                } catch (Exception ignored) { }
                closeUsbLocked();
                if (!bleEngine.isConnected()) activeAdapterName = "NINCS ADAPTER";
            }
            notifyAdapterChanged();
            handler.postDelayed(() -> {
                try {
                    if (!stopping && usbManager != null && !usbManager.getDeviceList().isEmpty()) refreshUsbOnMain();
                    else log("USB-RECOVERY", "Az Android USB Host nem lát csatlakoztatott eszközt; újraenumerálásra várakozás.");
                } finally {
                    recoveryRunning = false;
                }
            }, 700L);
        });
    }

    /**
     * Acquires exclusive ownership for this application's USB-UART adapter.
     * The in-process guard prevents overlapping Java FileLocks; the OS file
     * lock also protects against a second Android process of the same app.
     * Must be called while holding portLock.
     */
    private boolean acquireUsbOwnershipLocked() throws IOException {
        synchronized (PROCESS_USB_OWNER_LOCK) {
            if (processUsbOwner != null && processUsbOwner != this) return false;
            if (usbOwnershipLock != null && usbOwnershipLock.isValid()) {
                processUsbOwner = this;
                return true;
            }
            releaseUsbOwnershipLocked();
            File lockPath = new File(context.getFilesDir(), "orfeusz-radio-usb-owner.lock");
            RandomAccessFile lockFile = new RandomAccessFile(lockPath, "rw");
            try {
                FileLock lock;
                try {
                    lock = lockFile.getChannel().tryLock();
                } catch (OverlappingFileLockException alreadyLockedInThisProcess) {
                    lockFile.close();
                    return false;
                }
                if (lock == null) {
                    lockFile.close();
                    return false;
                }
                usbOwnershipFile = lockFile;
                usbOwnershipLock = lock;
                processUsbOwner = this;
                return true;
            } catch (IOException e) {
                try { lockFile.close(); } catch (IOException ignored) { }
                throw e;
            }
        }
    }

    /** Must be called while holding portLock. */
    private void releaseUsbOwnershipLocked() {
        synchronized (PROCESS_USB_OWNER_LOCK) {
            FileLock lock = usbOwnershipLock;
            RandomAccessFile lockFile = usbOwnershipFile;
            usbOwnershipLock = null;
            usbOwnershipFile = null;
            if (processUsbOwner == this) processUsbOwner = null;
            try { if (lock != null && lock.isValid()) lock.release(); } catch (IOException ignored) { }
            try { if (lockFile != null) lockFile.close(); } catch (IOException ignored) { }
        }
    }

    private void closeUsbLocked() {
        try { if (port != null) port.close(); } catch (Exception ignored) { }
        port = null;
        activeBackend = null;
        activeUsbDevice = null;
        try { if (usbConnection != null) usbConnection.close(); } catch (Exception ignored) { }
        usbConnection = null;
        if (bleEngine.isConnected()) {
            Boolean bleTransmit = bleEngine.getEffectiveRtsTransmit();
            if (bleTransmit != null) radioTransmitting = bleTransmit;
        } else {
            radioTransmitting = false;
        }
        releaseUsbOwnershipLocked();
    }

    public void restartUsb() {
        handler.post(() -> {
            if (stopping) return;
            stopCtsPolling();
            synchronized (portLock) {
                try {
                    if (port != null && activeBackend != null)
                        usbEngine.setPtt(activeBackend, port, false,
                                context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                                        .getBoolean("rts_active_low", true));
                } catch (Exception ignored) { }
                closeUsbLocked();
            }
            log("REMOTE", "USB-UART kapcsolat újraindítása elindítva.");
            handler.postDelayed(this::refreshUsbOnMain, 500L);
        });
    }

    public boolean setPtt(boolean transmit, boolean activeLow) throws Exception {
        if (bleEngine.isConnected()) {
            if (!bleEngine.setRts(transmit, activeLow))
                throw new IllegalStateException("A BLE RTS-parancs nem került a GATT-küldési sorba");
            radioTransmitting = transmit;
            service.onRadioPttStateChanged(transmit);
            return false;
        }
        synchronized (portLock) {
            if (bleEngine.isConnected()) {
                if (!bleEngine.setRts(transmit, activeLow))
                    throw new IllegalStateException("A BLE RTS-parancs nem került a GATT-küldési sorba");
                radioTransmitting = transmit;
                service.onRadioPttStateChanged(transmit);
                return false;
            }
            if (port == null || usbConnection == null || activeBackend == null)
                throw new IllegalStateException("Nincs csatlakoztatott USB- vagy BLE-UART adapter");
            usbEngine.setPtt(activeBackend, port, transmit, activeLow);
            radioTransmitting = transmit;
            service.onRadioPttStateChanged(transmit);
            return true;
        }
    }

    public void startCtsPolling() {
        stopCtsPolling();
        if (!ctsPollingEnabled || bleEngine.isConnected() || !isUsbConnected()
                || context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                        .getBoolean("vox_hold_enabled", false)) return;
        ctsExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "OG-USB-CTS");
            t.setDaemon(true);
            return t;
        });
        ctsFuture = ctsExecutor.scheduleAtFixedRate(() -> {
            try {
                final boolean sample;
                synchronized (portLock) {
                    if (stopping || bleEngine.isConnected() || port == null
                            || usbConnection == null || activeBackend == null || radioTransmitting) return;
                    sample = usbEngine.readCts(activeBackend, port);
                }
                consecutiveCtsErrors = 0;
                lastCtsError = "";
                handler.post(() -> dispatchCtsSample(sample, false));
            } catch (Exception e) {
                final String error = e.getClass().getSimpleName() + ": " + e.getMessage();
                consecutiveCtsErrors++;
                if (!error.equals(lastCtsError)) {
                    lastCtsError = error;
                    usbErrorCount++;
                    log("USB-HIBA", error);
                }
                int count = consecutiveCtsErrors;
                if (count == 1 || count >= USB_RECOVERY_ERROR_THRESHOLD) {
                    Listener current = listener;
                    if (current != null) handler.post(() -> {
                        Listener latest = listener;
                        if (latest != null) latest.onCtsError(error, count);
                    });
                }
                service.onRadioCtsError(error, count);
                if (count >= USB_RECOVERY_ERROR_THRESHOLD)
                    requestUsbRecovery("Egymás utáni CTS-olvasási hibák: " + count);
            }
        }, 0L, CTS_POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    public void stopCtsPolling() {
        if (ctsFuture != null) {
            ctsFuture.cancel(true);
            ctsFuture = null;
        }
        if (ctsExecutor != null) {
            ctsExecutor.shutdownNow();
            ctsExecutor = null;
        }
    }

    public void startBleScan() {
        if (stopping) return;
        synchronized (foundBleDevices) { foundBleDevices.clear(); }
        host.ensureRadioForeground();
        try { bleEngine.startScan(); }
        catch (Exception e) { log("BLE-UART-HIBA", "BLE keresés nem indítható: " + e.getMessage()); }
    }

    public void stopBleScan() {
        try { bleEngine.stopScan(); } catch (Exception ignored) { }
    }

    public void connectBle(BluetoothDevice device) {
        if (device == null || stopping) return;
        try { bleEngine.connect(device); }
        catch (Exception e) { log("BLE-UART-HIBA", "BLE csatlakozás nem indítható: " + e.getMessage()); }
    }

    public void disconnectBle() {
        try { bleEngine.disconnect(); }
        catch (Exception e) { log("BLE-UART-HIBA", "BLE leválasztás sikertelen: " + e.getMessage()); }
    }

    public void restartBleConnection() {
        if (bleEngine.isConnected()) {
            log("REMOTE", "Távoli BLE-UART újracsatlakozás indul.");
            bleEngine.restartConnection();
        }
    }

    public void requestRecovery(String reason) { requestUsbRecovery(reason); }

    private Ch9143BleUartEngine.Listener createBleListener() {
        return new Ch9143BleUartEngine.Listener() {
            @Override public void onDeviceFound(BluetoothDevice device, String name, int rssi) {
                String address;
                try { address = device.getAddress(); } catch (SecurityException e) { return; }
                synchronized (foundBleDevices) {
                    if (!foundBleDevices.containsKey(address)) {
                        foundBleDevices.put(address, device);
                        log("BLE-UART", "CH914x adapter megtalálva: " + name + " (" + rssi + " dBm)");
                        Listener current = listener;
                        if (current != null) handler.post(() -> {
                            Listener latest = listener;
                            if (latest != null) latest.onBleDeviceFound(device, name, rssi);
                        });
                    }
                }
            }

            @Override public void onConnected(String name) {
                handler.post(() -> {
                    stopCtsPolling();
                    synchronized (portLock) {
                        try {
                            if (port != null && activeBackend != null)
                                usbEngine.setPtt(activeBackend, port, false,
                                        context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                                                .getBoolean("rts_active_low", true));
                        } catch (Exception e) {
                            log("USB-PTT-HIBA", "BLE-re váltáskor az USB RTS felengedése sikertelen: " + e.getMessage());
                        }
                    }
                    activeAdapterName = name + " BLE";
                    radioTransmitting = false;
                    service.onRadioTransportConnected("BLE UART csatlakozott");
                    host.ensureRadioForeground();
                    boolean activeLow = context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                            .getBoolean("rts_active_low", true);
                    try {
                        if (!bleEngine.setRts(false, activeLow))
                            log("BLE-RTS-HIBA", "A CH914x induló vételi RTS-parancsa nem került a GATT-küldési sorba.");
                    } catch (Exception e) {
                        log("BLE-RTS-HIBA", "A CH914x induló vételi RTS-állapota nem állítható be: " + e.getMessage());
                    }
                    log("BLE-UART", "BLE UART kapcsolat létrejött; a PTT-vezérlés a szolgáltatásban marad.");
                    notifyAdapterChanged();
                    Listener current = listener;
                    if (current != null) current.onBleConnected(name);
                });
            }

            @Override public void onDisconnected(String reason) {
                handler.post(() -> {
                    radioTransmitting = false;
                    log("BLE-UART", reason);
                    boolean usbAvailable = isUsbConnected();
                    if (usbAvailable) {
                        activeAdapterName = activeBackend.getProfile().getDisplayName();
                        try { setPtt(false, context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                                .getBoolean("rts_active_low", true)); }
                        catch (Exception e) { log("USB-PTT-HIBA", "BLE leválás utáni USB-visszaállás sikertelen: " + e.getMessage()); }
                        startCtsPolling();
                    } else {
                        activeAdapterName = "NINCS ADAPTER";
                        service.onRadioTransportDisconnected("BLE adapter lecsatlakozott");
                    }
                    notifyAdapterChanged();
                    Listener current = listener;
                    if (current != null) current.onBleDisconnected(reason, usbAvailable);
                    if (!usbAvailable)
                        handler.postDelayed(GatewayRadioController.this::refreshUsb, 300L);
                });
            }

            @Override public void onSerialData(byte[] data) {
                log("BLE-UART-RX", "BLE soros adat érkezett: " + data.length + " byte.");
            }

            @Override public void onCtsChanged(boolean asserted) {
                handler.post(() -> dispatchCtsSample(asserted, true));
            }

            @Override public void onRtsChanged(boolean transmit) {
                radioTransmitting = transmit;
                service.onRadioPttStateChanged(transmit);
                Listener current = listener;
                if (current != null) handler.post(() -> {
                    Listener latest = listener;
                    if (latest != null) latest.onBleRtsChanged(transmit);
                });
            }

            @Override public void onRtsWriteFailed(boolean transmit) {
                Boolean confirmed = bleEngine.getConfirmedRtsTransmit();
                if (confirmed == null) confirmed = bleEngine.getEffectiveRtsTransmit();
                final Boolean confirmedState = confirmed;
                radioTransmitting = confirmedState != null && confirmedState;
                service.onRadioPttStateChanged(radioTransmitting);
                Listener current = listener;
                if (current != null) handler.post(() -> {
                    Listener latest = listener;
                    if (latest != null) latest.onBleRtsWriteFailed(transmit, confirmedState);
                });
            }

            @Override public void onError(String message) {
                log("BLE-UART-HIBA", message);
            }
        };
    }

    private boolean isActiveDevice(UsbDevice device) {
        UsbDevice active = activeUsbDevice;
        return active != null && device != null && active.getDeviceId() == device.getDeviceId();
    }

    private boolean isPendingPermissionDevice(UsbDevice device) {
        UsbDevice pending = pendingPermissionDevice;
        return pending != null && device != null && pending.getDeviceId() == device.getDeviceId();
    }

    private boolean isDeniedPermissionDevice(UsbDevice device) {
        return device != null && deniedPermissionDeviceId == device.getDeviceId();
    }

    private boolean isDeviceStillPresent(UsbDevice target) {
        try {
            for (UsbDevice device : usbManager.getDeviceList().values()) {
                if (device.getDeviceId() == target.getDeviceId()) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private void registerReceivers() {
        if (receiversRegistered) return;
        IntentFilter permissionFilter = new IntentFilter(ACTION_USB_PERMISSION);
        IntentFilter usbFilter = new IntentFilter();
        usbFilter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
        usbFilter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) {
            service.registerReceiver(usbPermissionReceiver, permissionFilter, Context.RECEIVER_NOT_EXPORTED);
            service.registerReceiver(usbConnectionReceiver, usbFilter, Context.RECEIVER_EXPORTED);
        } else {
            service.registerReceiver(usbPermissionReceiver, permissionFilter);
            service.registerReceiver(usbConnectionReceiver, usbFilter);
        }
        receiversRegistered = true;
    }

    private void dispatchCtsSample(boolean asserted, boolean fromBle) {
        if (stopping) return;
        service.onRadioCtsSample(asserted, fromBle);
        Listener current = listener;
        if (current != null) current.onCtsSample(asserted, fromBle);
    }

    private void notifyAdapterChanged() {
        Listener current = listener;
        if (current != null) handler.post(() -> {
            Listener latest = listener;
            if (latest != null) latest.onAdapterChanged();
        });
    }

    private void log(String category, String message) {
        service.logRadioDiagnostic(category, message);
        Listener current = listener;
        if (current != null) handler.post(() -> {
            Listener latest = listener;
            if (latest != null) latest.onLog(category, message);
        });
    }

    public void stop() {
        if (stopping) return;
        stopping = true;
        log("RADIO-CONTROLLER", "Rádióvezérlő leállítása; controller=" + controllerInstanceId);
        service.onRadioTransportDisconnected("Rádiószolgáltatás hardverleállítása");
        listener = null;
        handler.removeCallbacks(reconnectWatchdog);
        handler.removeCallbacks(hostHealthWatchdog);
        stopCtsPolling();
        stopBleScan();
        boolean activeLow = context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE)
                .getBoolean("rts_active_low", true);
        try {
            if (bleEngine.isConnected()) bleEngine.setRts(false, activeLow);
        } catch (Exception ignored) { }
        synchronized (portLock) {
            try {
                if (port != null && activeBackend != null) usbEngine.setPtt(activeBackend, port, false, activeLow);
            } catch (Exception ignored) { }
            closeUsbLocked();
        }
        try { bleEngine.close(); } catch (Exception ignored) { }
        radioTransmitting = false;
        if (receiversRegistered) {
            try { service.unregisterReceiver(usbPermissionReceiver); } catch (Exception ignored) { }
            try { service.unregisterReceiver(usbConnectionReceiver); } catch (Exception ignored) { }
            receiversRegistered = false;
        }
    }
}