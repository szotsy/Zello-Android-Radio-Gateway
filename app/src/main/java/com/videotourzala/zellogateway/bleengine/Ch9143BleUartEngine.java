package com.videotourzala.zellogateway.bleengine;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayDeque;
import java.util.UUID;

/**
 * Independent BLE-UART transport for WCH CH9143/CH9140/CH9141 devices.
 * This engine never opens, resets or modifies the USB-UART transport.
 */
public final class Ch9143BleUartEngine {
    public interface Listener {
        void onDeviceFound(BluetoothDevice device, String name, int rssi);
        default void onRtsWriteFailed(boolean transmit) { }
        void onConnected(String name);
        void onDisconnected(String reason);
        void onSerialData(byte[] data);
        void onCtsChanged(boolean asserted);
        void onError(String message);
        default void onRtsChanged(boolean transmit) { }
    }

    private static final UUID SERVICE = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb");
    private static final UUID READ = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb");
    private static final UUID WRITE = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb");
    private static final UUID CONFIG = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb");
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final byte SET_FLOW = 0x07;
    private static final byte UPLOAD_MODEM = (byte) 0x88;
    private static final long CONNECTION_TIMEOUT_MS = 18000L;
    private static final long DISCONNECT_TIMEOUT_MS = 4000L;
    private static final long WRITE_TIMEOUT_MS = 12000L;

    private static final class WriteOperation {
        final byte[] data;
        final boolean config;
        final Boolean rtsTransmit;

        WriteOperation(byte[] data, boolean config, Boolean rtsTransmit) {
            this.data = data.clone();
            this.config = config;
            this.rtsTransmit = rtsTransmit;
        }
    }

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile Listener listener;
    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private volatile BluetoothGatt gatt;
    private volatile BluetoothDevice lastConnectedDevice;
    private volatile int latestRssi = -127;
    private BluetoothGattCharacteristic writeCharacteristic;
    private BluetoothGattCharacteristic configCharacteristic;
    private volatile boolean scanning;
    private volatile boolean connected;
    private volatile boolean ctsAsserted;
    private volatile Boolean confirmedRtsTransmit;
    private volatile Boolean pendingRtsTransmit;
    private volatile boolean disconnectPending;
    private final ArrayDeque<WriteOperation> writeQueue = new ArrayDeque<>();
    private WriteOperation inFlight;
    private boolean writeBusy;

    private final Runnable connectionTimeout = () -> {
        BluetoothGatt current = gatt;
        if (current != null && !connected) {
            closeGatt();
            notifyDisconnected("A CH914x BLE-kapcsolat időtúllépés miatt megszakadt.");
        }
    };
    private final Runnable writeTimeout = () -> {
        WriteOperation failed;
        synchronized (writeQueue) {
            if (!writeBusy || inFlight == null || gatt == null) return;
            failed = inFlight;
            error("A BLE GATT-írás 12 másodperc alatt nem kapott visszaigazolást; a kapcsolat biztonsági okból lezárult.");
            if (failed.rtsTransmit != null) clearPendingRtsIfMatches(failed.rtsTransmit);
            closeGatt();
        }
        if (failed.rtsTransmit != null) notifyRtsWriteFailed(failed.rtsTransmit);
        notifyDisconnected("BLE GATT-írási időtúllépés; újracsatlakozás szükséges.");
    };
    private final Runnable disconnectTimeout = () -> {
        BluetoothGatt current = gatt;
        if (current != null && disconnectPending) {
            closeGatt();
            notifyDisconnected("A CH914x BLE-leválasztás nem kapott visszaigazolást; a kapcsolat lezárva.");
        }
    };

    public Ch9143BleUartEngine(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        BluetoothManager manager = (BluetoothManager) this.context.getSystemService(Context.BLUETOOTH_SERVICE);
        this.adapter = manager == null ? null : manager.getAdapter();
    }

    /** Allows a recreated Activity to receive events without replacing a live GATT session. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public static boolean isSupportedName(String name) {
        if (name == null) return false;
        String n = name.toUpperCase(java.util.Locale.ROOT);
        return n.contains("CH9143") || n.contains("CH9140") || n.contains("CH9141");
    }

    private boolean hasPermission(String permission) {
        if (Build.VERSION.SDK_INT >= 31) {
            if (Manifest.permission.BLUETOOTH_SCAN.equals(permission)
                    || Manifest.permission.BLUETOOTH_CONNECT.equals(permission)) {
                return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
            }
        }
        if (Manifest.permission.BLUETOOTH_SCAN.equals(permission)) {
            return Build.VERSION.SDK_INT < 23
                    || context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public boolean hasScanPermission() {
        return hasPermission(Manifest.permission.BLUETOOTH_SCAN)
                && hasPermission(Manifest.permission.BLUETOOTH_CONNECT);
    }

    public boolean isBluetoothEnabled() {
        try {
            return adapter != null && adapter.isEnabled()
                    && (Build.VERSION.SDK_INT < 31 || hasPermission(Manifest.permission.BLUETOOTH_CONNECT));
        } catch (SecurityException ignored) {
            return false;
        }
    }

    public boolean isConnected() { return connected && gatt != null; }
    public int getLatestRssi() { return latestRssi; }
    public boolean isScanning() { return scanning; }
    public boolean isCtsAsserted() { return ctsAsserted; }

    /** Latest requested RTS state, falling back to the last GATT-confirmed state. */
    public Boolean getEffectiveRtsTransmit() {
        Boolean pending = pendingRtsTransmit;
        return pending != null ? pending : confirmedRtsTransmit;
    }

    /** Last RTS state explicitly acknowledged by the BLE adapter. */
    public Boolean getConfirmedRtsTransmit() {
        return confirmedRtsTransmit;
    }

    public void startScan() {
        if (!hasScanPermission()) {
            error("A BLE-kereséshez Bluetooth- vagy helymeghatározási engedély szükséges.");
            return;
        }
        if (!isBluetoothEnabled()) {
            error("A BLE-kereséshez kapcsold be a Bluetooth-t.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 30
                && !isLocationEnabled()) {
            error("Android 6–11 alatt a BLE-kereséshez a helymeghatározást is be kell kapcsolni.");
            return;
        }

        stopScan();
        try {
            scanner = adapter.getBluetoothLeScanner();
            if (scanner == null) {
                error("A BLE-kereső nem érhető el.");
                return;
            }
            scanner.startScan(scanCallback);
            scanning = true;
        } catch (SecurityException e) {
            error("A Bluetooth-kereséshez nincs meg a szükséges engedély: " + e.getMessage());
        } catch (Exception e) {
            error("BLE keresés nem indítható: " + e.getMessage());
        }
    }

    private boolean isLocationEnabled() {
        try {
            LocationManager locationManager =
                    (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            if (locationManager == null) return false;
            if (Build.VERSION.SDK_INT >= 28) return locationManager.isLocationEnabled();
            return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                    || locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Exception ignored) {
            return false;
        }
    }

    public void stopScan() {
        if (!scanning) return;
        try {
            if (scanner != null && hasPermission(Manifest.permission.BLUETOOTH_SCAN)) {
                scanner.stopScan(scanCallback);
            }
        } catch (SecurityException ignored) {
            // Permission may be revoked after the explicit check.
        } catch (Exception ignored) { }
        scanning = false;
        scanner = null;
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int callbackType, ScanResult result) {
            if (result == null || result.getDevice() == null) return;
            BluetoothDevice device = result.getDevice();
            android.bluetooth.le.ScanRecord record = result.getScanRecord();
            String name = record != null ? record.getDeviceName() : null;
            if (name == null) {
                try { name = device.getName(); } catch (SecurityException ignored) { }
            }
            boolean serviceAdvertised = false;
            if (record != null && record.getServiceUuids() != null) {
                android.os.ParcelUuid targetService = new android.os.ParcelUuid(SERVICE);
                serviceAdvertised = record.getServiceUuids().contains(targetService);
            }
            if (isSupportedName(name) || serviceAdvertised) {
                if (name == null || name.trim().isEmpty()) name = "WCH CH914x BLE-UART";
                final String foundName = name;
                final int rssi = result.getRssi();
                main.post(() -> {
                    Listener current = listener;
                    if (current != null) current.onDeviceFound(device, foundName, rssi);
                });
            }
        }

        @Override public void onScanFailed(int errorCode) {
            scanning = false;
            scanner = null;
            error("BLE keresési hiba: " + errorCode);
        }
    };

    public void connect(BluetoothDevice device) {
        if (device == null) {
            error("Nincs kiválasztott BLE-eszköz.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 31 && !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
            error("Bluetooth csatlakozási engedély szükséges.");
            return;
        }
        stopScan();
        closeGatt();
        lastConnectedDevice = device;
        latestRssi = -127;
        try {
            gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE);
            if (gatt == null) {
                error("A BLE-csatlakozás nem indult el.");
                return;
            }
            main.removeCallbacks(connectionTimeout);
            main.postDelayed(connectionTimeout, CONNECTION_TIMEOUT_MS);
        } catch (SecurityException e) {
            closeGatt();
            error("Nincs Bluetooth-csatlakozási engedély: " + e.getMessage());
        } catch (Exception e) {
            closeGatt();
            error("BLE csatlakozás sikertelen: " + e.getMessage());
        }
    }

    public void restartConnection() {
        BluetoothDevice target = lastConnectedDevice;
        if (target == null) { error("Nincs korábban kiválasztott BLE-UART adapter."); return; }
        connect(target);
    }

    public void disconnect() {
        stopScan();
        BluetoothGatt current = gatt;
        if (current == null) return;
        try {
            disconnectPending = true;
            main.removeCallbacks(disconnectTimeout);
            main.postDelayed(disconnectTimeout, DISCONNECT_TIMEOUT_MS);
            current.disconnect();
        } catch (SecurityException e) {
            closeGatt();
            notifyDisconnected("Bluetooth-leválasztási engedély hiányzik: " + e.getMessage());
        } catch (Exception e) {
            closeGatt();
            notifyDisconnected("BLE leválasztási hiba: " + e.getMessage());
        }
    }

    public void close() {
        stopScan();
        closeGatt();
    }

    private void closeGatt() {
        main.removeCallbacks(connectionTimeout);
        main.removeCallbacks(disconnectTimeout);
        main.removeCallbacks(writeTimeout);
        disconnectPending = false;
        BluetoothGatt previous = gatt;
        gatt = null;
        connected = false;
        ctsAsserted = false;
        confirmedRtsTransmit = null;
        pendingRtsTransmit = null;
        writeCharacteristic = null;
        configCharacteristic = null;
        synchronized (writeQueue) {
            writeQueue.clear();
            inFlight = null;
            writeBusy = false;
        }
        if (previous != null) {
            try {
                previous.close();
            } catch (SecurityException ignored) {
                // GATT is already detached locally; the platform may have revoked permission.
            } catch (Exception ignored) { }
        }
    }

    private void notifyDisconnected(String reason) {
        main.post(() -> {
            Listener current = listener;
            if (current != null) current.onDisconnected(reason);
        });
    }

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt source, int status, int newState) {
            if (source != gatt) return;
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeGatt();
                notifyDisconnected("GATT kapcsolat hiba: " + status);
                return;
            }
            if (newState == android.bluetooth.BluetoothProfile.STATE_CONNECTED) {
                try { source.readRemoteRssi(); } catch (SecurityException ignored) { } catch (Exception ignored) { }
                try {
                    if (!source.discoverServices()) failConnection(source, "A BLE szolgáltatások keresése nem indítható.");
                } catch (SecurityException e) {
                    failConnection(source, "Bluetooth engedély hiányzik a BLE szolgáltatások kereséséhez: " + e.getMessage());
                } catch (Exception e) {
                    failConnection(source, "BLE szolgáltatásfelderítési hiba: " + e.getMessage());
                }
            } else if (newState == android.bluetooth.BluetoothProfile.STATE_DISCONNECTED) {
                closeGatt();
                notifyDisconnected("BLE kapcsolat megszakadt.");
            }
        }

        @Override public void onReadRemoteRssi(BluetoothGatt source, int rssi, int status) {
            if (source == gatt && status == BluetoothGatt.GATT_SUCCESS) {
                latestRssi = rssi;
                main.postDelayed(() -> {
                    if (connected && gatt == source) {
                        try { source.readRemoteRssi(); } catch (SecurityException ignored) { } catch (Exception ignored) { }
                    }
                }, 5000L);
            }
        }

        @Override public void onServicesDiscovered(BluetoothGatt source, int status) {
            if (source != gatt) return;
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failConnection(source, "BLE szolgáltatások nem olvashatók: " + status);
                return;
            }
            BluetoothGattService service = source.getService(SERVICE);
            if (service == null) {
                failConnection(source, "Nem található a CH914x FFF0 szolgáltatása.");
                return;
            }
            BluetoothGattCharacteristic read = service.getCharacteristic(READ);
            writeCharacteristic = service.getCharacteristic(WRITE);
            configCharacteristic = service.getCharacteristic(CONFIG);
            if (read == null || writeCharacteristic == null || configCharacteristic == null) {
                failConnection(source, "Hiányzó CH914x UART karakterisztika.");
                return;
            }
            try {
                if (!source.setCharacteristicNotification(read, true)) {
                    failConnection(source, "A BLE UART értesítések nem engedélyezhetők.");
                    return;
                }
                BluetoothGattDescriptor descriptor = read.getDescriptor(CCCD);
                if (descriptor == null) {
                    failConnection(source, "A BLE UART értesítési descriptor hiányzik.");
                    return;
                }
                descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                if (!source.writeDescriptor(descriptor)) {
                    failConnection(source, "A BLE UART értesítésre feliratkozás nem indítható.");
                }
            } catch (SecurityException e) {
                failConnection(source, "Bluetooth engedély hiányzik a BLE értesítések beállításához: " + e.getMessage());
            } catch (Exception e) {
                failConnection(source, "BLE inicializálási hiba: " + e.getMessage());
            }
        }

        @Override public void onDescriptorWrite(BluetoothGatt source,
                                                 BluetoothGattDescriptor descriptor, int status) {
            if (source != gatt || descriptor == null) return;
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failConnection(source, "BLE értesítési feliratkozás sikertelen: " + status);
                return;
            }
            BluetoothGattCharacteristic characteristic = descriptor.getCharacteristic();
            if (characteristic == null) return;
            if (READ.equals(characteristic.getUuid())) {
                BluetoothGattDescriptor modemDescriptor = configCharacteristic == null
                        ? null : configCharacteristic.getDescriptor(CCCD);
                if (modemDescriptor != null) {
                    try {
                        if (!source.setCharacteristicNotification(configCharacteristic, true)) {
                            failConnection(source, "A CTS/MODEM értesítés nem engedélyezhető.");
                            return;
                        }
                        modemDescriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                        if (!source.writeDescriptor(modemDescriptor)) {
                            failConnection(source, "A CTS/MODEM értesítésre feliratkozás nem indítható.");
                        }
                    } catch (SecurityException e) {
                        failConnection(source, "Bluetooth engedély hiányzik a CTS/MODEM értesítéshez: " + e.getMessage());
                    } catch (Exception e) {
                        failConnection(source, "CTS/MODEM értesítés inicializálási hiba: " + e.getMessage());
                    }
                } else {
                    finishConnection(source);
                }
            } else if (CONFIG.equals(characteristic.getUuid())) {
                finishConnection(source);
            }
        }

        private void finishConnection(BluetoothGatt source) {
            if (source != gatt) return;
            connected = true;
            ctsAsserted = false;
            main.removeCallbacks(connectionTimeout);
            try { source.readRemoteRssi(); } catch (SecurityException ignored) { } catch (Exception ignored) { }
            String name = "CH914x BLE-UART";
            try {
                if (source.getDevice().getName() != null) name = source.getDevice().getName();
            } catch (SecurityException ignored) { }
            final String connectedName = name;
            main.post(() -> {
                Listener current = listener;
                if (current != null && source == gatt) current.onConnected(connectedName);
            });
        }

        @Override public void onCharacteristicChanged(BluetoothGatt source,
                                                       BluetoothGattCharacteristic characteristic) {
            if (characteristic != null) handleCharacteristicData(source, characteristic, characteristic.getValue());
        }

        @Override public void onCharacteristicChanged(BluetoothGatt source,
                                                       BluetoothGattCharacteristic characteristic,
                                                       byte[] value) {
            handleCharacteristicData(source, characteristic, value);
        }

        @Override public void onCharacteristicWrite(BluetoothGatt source,
                                                    BluetoothGattCharacteristic characteristic, int status) {
            if (source != gatt || characteristic == null) return;
            synchronized (writeQueue) {
                WriteOperation completed = inFlight;
                if (!writeBusy || completed == null) return;
                UUID expected = completed.config ? CONFIG : WRITE;
                if (!expected.equals(characteristic.getUuid())) return;
                inFlight = null;
                writeBusy = false;
                main.removeCallbacks(writeTimeout);
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    if (completed.rtsTransmit != null) {
                        confirmedRtsTransmit = completed.rtsTransmit;
                        clearPendingRtsIfMatches(completed.rtsTransmit);
                        final boolean applied = completed.rtsTransmit;
                        main.post(() -> {
                            Listener current = listener;
                            if (current != null && source == gatt) current.onRtsChanged(applied);
                        });
                    }
                } else {
                    error("BLE UART írási hiba: " + status);
                    if (completed.rtsTransmit != null) {
                        clearPendingRtsIfMatches(completed.rtsTransmit);
                        notifyRtsWriteFailed(completed.rtsTransmit);
                    }
                }
                writeNext();
            }
        }
    };

    private void handleCharacteristicData(BluetoothGatt source,
                                          BluetoothGattCharacteristic characteristic, byte[] value) {
        if (source != gatt || characteristic == null || value == null) return;
        final byte[] data = value.clone();
        if (READ.equals(characteristic.getUuid())) {
            if (data.length == 7 && data[0] == UPLOAD_MODEM) {
                parseModem(source, data);
            } else {
                main.post(() -> {
                    Listener current = listener;
                    if (current != null && source == gatt) current.onSerialData(data);
                });
            }
        } else if (CONFIG.equals(characteristic.getUuid())) {
            parseModem(source, data);
        }
    }

    public void write(byte[] data) {
        if (!isConnected() || data == null || data.length == 0) {
            error("A BLE-UART adapter nincs csatlakoztatva.");
            return;
        }
        synchronized (writeQueue) {
            writeQueue.addLast(new WriteOperation(data, false, null));
            writeNext();
        }
    }

    private void writeNext() {
        if (writeBusy || !connected || gatt == null) return;
        while (!writeQueue.isEmpty()) {
            WriteOperation next = writeQueue.removeFirst();
            BluetoothGattCharacteristic target = next.config
                    ? configCharacteristic : writeCharacteristic;
            if (target == null) {
                error("A BLE UART karakterisztika nem érhető el.");
                if (next.rtsTransmit != null) {
                clearPendingRtsIfMatches(next.rtsTransmit);
                notifyRtsWriteFailed(next.rtsTransmit);
            }
                continue;
            }
            target.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            target.setValue(next.data);
            writeBusy = true;
            inFlight = next;
            boolean started;
            try {
                started = gatt.writeCharacteristic(target);
            } catch (SecurityException e) {
                started = false;
                error("Bluetooth engedély hiányzik a BLE UART íráshoz: " + e.getMessage());
            } catch (Exception e) {
                started = false;
                error("A BLE UART írás nem indítható: " + e.getMessage());
            }
            if (started) {
                main.removeCallbacks(writeTimeout);
                main.postDelayed(writeTimeout, WRITE_TIMEOUT_MS);
                return;
            }
            writeBusy = false;
            inFlight = null;
            error("A BLE UART adatküldés nem indítható; a küldési sor folytatódik.");
            if (next.rtsTransmit != null) {
                clearPendingRtsIfMatches(next.rtsTransmit);
                notifyRtsWriteFailed(next.rtsTransmit);
            }
        }
    }

    /** WCH SDK SET_FLOW packet: command, length(5), reserved, flow, DTR, RTS, checksum. */
    public boolean setRts(boolean transmit, boolean activeLow) {
        int electricalRts = (transmit != activeLow) ? 1 : 0;
        byte[] packet = new byte[] { SET_FLOW, 0x00, 0x05, 0x00, 0x00, 0x00,
                (byte) electricalRts, 0x00 };
        int sum = 0;
        for (int i = 3; i < 7; i++) sum += packet[i] & 0xff;
        packet[7] = (byte) sum;
        return writeConfig(packet, transmit);
    }

    private boolean writeConfig(byte[] packet, boolean rtsTransmit) {
        if (!isConnected() || configCharacteristic == null) {
            error("A CH914x konfigurációs csatorna nem elérhető.");
            return false;
        }
        synchronized (writeQueue) {
            pendingRtsTransmit = rtsTransmit;
            writeQueue.addLast(new WriteOperation(packet, true, rtsTransmit));
            writeNext();
            return connected;
        }
    }

    private void clearPendingRtsIfMatches(boolean transmit) {
        Boolean pending = pendingRtsTransmit;
        if (pending != null && pending.booleanValue() == transmit) {
            pendingRtsTransmit = null;
        }
    }

    private void notifyRtsWriteFailed(boolean transmit) {
        main.post(() -> {
            Listener current = listener;
            if (current != null) current.onRtsWriteFailed(transmit);
        });
    }

    private void parseModem(BluetoothGatt source, byte[] data) {
        if (source != gatt || data == null || data.length != 7 || data[0] != UPLOAD_MODEM) return;
        boolean asserted = (data[5] & 0x10) != 0;
        ctsAsserted = asserted;
        main.post(() -> {
            Listener current = listener;
            if (current != null && source == gatt) current.onCtsChanged(asserted);
        });
    }

    private void failConnection(BluetoothGatt source, String message) {
        if (source != gatt) return;
        error(message);
        closeGatt();
        notifyDisconnected(message);
    }

    private void error(String message) {
        main.post(() -> {
            Listener current = listener;
            if (current != null) current.onError(message);
        });
    }
}
