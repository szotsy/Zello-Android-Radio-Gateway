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
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Independent BLE-UART transport for WCH CH9143/CH9140 devices.
 * Deliberately separate from UsbUartEngine and UsbUartAdapterBackend.
 */
public final class Ch9143BleUartEngine {
    public interface Listener {
        void onDeviceFound(BluetoothDevice device, String name, int rssi);
        void onConnected(String name);
        void onDisconnected(String reason);
        void onSerialData(byte[] data);
        void onCtsChanged(boolean asserted);
        void onError(String message);
    }

    private static final UUID SERVICE = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb");
    private static final UUID READ = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb");
    private static final UUID WRITE = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb");
    private static final UUID CONFIG = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb");
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final byte SET_FLOW = 0x07;
    private static final byte UPLOAD_MODEM = (byte) 0x88;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic writeCharacteristic;
    private BluetoothGattCharacteristic configCharacteristic;
    private boolean scanning;
    private boolean connected;
    private boolean ctsAsserted;
    private final List<byte[]> writeQueue = new ArrayList<>();
    private final List<Boolean> configWriteQueue = new ArrayList<>();
    private boolean writeBusy;

    public Ch9143BleUartEngine(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        BluetoothManager manager = (BluetoothManager) this.context.getSystemService(Context.BLUETOOTH_SERVICE);
        this.adapter = manager == null ? null : manager.getAdapter();
    }

    public static boolean isSupportedName(String name) {
        if (name == null) return false;
        String n = name.toUpperCase(java.util.Locale.ROOT);
        return n.contains("CH9143") || n.contains("CH9140") || n.contains("CH9141");
    }

    private boolean hasPermission(String permission) {
        return Build.VERSION.SDK_INT < 31 || context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean canScan() {
        return adapter != null && adapter.isEnabled()
                && hasPermission(Manifest.permission.BLUETOOTH_SCAN)
                && hasPermission(Manifest.permission.BLUETOOTH_CONNECT);
    }

    public boolean isConnected() { return connected && gatt != null; }
    public boolean isCtsAsserted() { return ctsAsserted; }

    public void startScan() {
        if (!canScan()) { error("Bluetooth engedély vagy bekapcsolt Bluetooth szükséges."); return; }
        stopScan();
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { error("A BLE kereső nem érhető el."); return; }
        try {
            scanner.startScan(scanCallback);
            scanning = true;
        } catch (Exception e) { error("BLE keresés nem indítható: " + e.getMessage()); }
    }

    public void stopScan() {
        if (!scanning || scanner == null) return;
        try { if (hasPermission(Manifest.permission.BLUETOOTH_SCAN)) scanner.stopScan(scanCallback); }
        catch (Exception ignored) { }
        scanning = false;
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int callbackType, ScanResult result) {
            BluetoothDevice device = result.getDevice();
            String name = result.getScanRecord() != null ? result.getScanRecord().getDeviceName() : null;
            if (name == null) try { name = device.getName(); } catch (SecurityException ignored) { }
            if (isSupportedName(name)) {
                final String foundName = name;
                main.post(() -> listener.onDeviceFound(device, foundName, result.getRssi()));
            }
        }
        @Override public void onScanFailed(int errorCode) { error("BLE keresési hiba: " + errorCode); }
    };

    public void connect(BluetoothDevice device) {
        if (device == null || !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
            error("Bluetooth csatlakozási engedély szükséges."); return;
        }
        stopScan();
        closeGatt();
        try { gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE); }
        catch (Exception e) { error("BLE csatlakozás sikertelen: " + e.getMessage()); }
    }

    public void disconnect() {
        stopScan();
        if (gatt != null) {
            try { gatt.disconnect(); } catch (Exception ignored) { }
        }
    }

    public void close() {
        stopScan();
        closeGatt();
    }

    private void closeGatt() {
        connected = false;
        writeCharacteristic = null;
        configCharacteristic = null;
        if (gatt != null) {
            try { gatt.close(); } catch (Exception ignored) { }
            gatt = null;
        }
    }

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt source, int status, int newState) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                main.post(() -> listener.onDisconnected("GATT hiba: " + status));
                closeGatt();
                return;
            }
            if (newState == android.bluetooth.BluetoothProfile.STATE_CONNECTED) {
                gatt = source;
                source.discoverServices();
            } else if (newState == android.bluetooth.BluetoothProfile.STATE_DISCONNECTED) {
                closeGatt();
                main.post(() -> listener.onDisconnected("BLE kapcsolat megszakadt."));
            }
        }

        @Override public void onServicesDiscovered(BluetoothGatt source, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) { error("BLE szolgáltatások nem olvashatók."); return; }
            BluetoothGattService service = source.getService(SERVICE);
            if (service == null) { error("Nem található a CH914x FFF0 szolgáltatása."); disconnect(); return; }
            BluetoothGattCharacteristic read = service.getCharacteristic(READ);
            writeCharacteristic = service.getCharacteristic(WRITE);
            configCharacteristic = service.getCharacteristic(CONFIG);
            if (read == null || writeCharacteristic == null || configCharacteristic == null) {
                error("Hiányzó CH914x UART karakterisztika."); disconnect(); return;
            }
            try {
                source.setCharacteristicNotification(read, true);
                BluetoothGattDescriptor descriptor = read.getDescriptor(CCCD);
                if (descriptor == null) { error("A BLE értesítési descriptor hiányzik."); disconnect(); return; }
                descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                if (!source.writeDescriptor(descriptor)) { error("A BLE értesítés nem kapcsolható be."); disconnect(); return; }
            } catch (Exception e) { error("BLE inicializálási hiba: " + e.getMessage()); }
        }

        @Override public void onDescriptorWrite(BluetoothGatt source, BluetoothGattDescriptor descriptor, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) { error("BLE értesítési feliratkozás sikertelen: " + status); return; }
            if (READ.equals(descriptor.getCharacteristic().getUuid())) {
                BluetoothGattDescriptor modemDescriptor = configCharacteristic == null ? null : configCharacteristic.getDescriptor(CCCD);
                if (modemDescriptor != null) {
                    source.setCharacteristicNotification(configCharacteristic, true);
                    modemDescriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                    if (!source.writeDescriptor(modemDescriptor)) error("A CTS/MODEM értesítés nem kapcsolható be.");
                    return;
                }
                finishConnection(source);
            } else if (CONFIG.equals(descriptor.getCharacteristic().getUuid())) finishConnection(source);
        }

        private void finishConnection(BluetoothGatt source) {
            connected = true;
            String name = "CH914x BLE-UART";
            try { if (source.getDevice().getName() != null) name = source.getDevice().getName(); } catch (SecurityException ignored) { }
            final String connectedName = name;
            main.post(() -> listener.onConnected(connectedName));
        }

        @Override public void onCharacteristicChanged(BluetoothGatt source, BluetoothGattCharacteristic characteristic) {
            byte[] data = characteristic.getValue();
            if (data == null) return;
            if (READ.equals(characteristic.getUuid())) {
                if (data.length == 7 && data[0] == UPLOAD_MODEM) parseModem(data);
                else main.post(() -> listener.onSerialData(data.clone()));
            } else if (CONFIG.equals(characteristic.getUuid())) parseModem(data);
        }

        @Override public void onCharacteristicWrite(BluetoothGatt source, BluetoothGattCharacteristic characteristic, int status) {
            synchronized (writeQueue) {
                writeBusy = false;
                if (status != BluetoothGatt.GATT_SUCCESS) error("BLE UART írási hiba: " + status);
                writeNext();
            }
        }
    };

    public void write(byte[] data) {
        if (!isConnected() || data == null || data.length == 0) { error("A BLE-UART adapter nincs csatlakoztatva."); return; }
        synchronized (writeQueue) { writeQueue.add(data.clone()); configWriteQueue.add(false); writeNext(); }
    }

    private void writeNext() {
        if (writeBusy || writeQueue.isEmpty() || gatt == null || writeCharacteristic == null) return;
        byte[] next = writeQueue.remove(0);
        boolean config = configWriteQueue.remove(0);
        BluetoothGattCharacteristic target = config ? configCharacteristic : writeCharacteristic;
        if (target == null) { error("A BLE UART karakterisztika nem érhető el."); return; }
        writeBusy = true;
        target.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        target.setValue(next);
        if (!gatt.writeCharacteristic(target)) {
            writeBusy = false;
            error("A BLE UART adatküldés nem indítható.");
        }
    }

    /** WCH SDK SET_FLOW packet: command, length(5), reserved, flow, DTR, RTS, checksum. */
    public void setRts(boolean transmit, boolean activeLow) {
        int electricalRts = (transmit != activeLow) ? 1 : 0;
        byte[] packet = new byte[] { SET_FLOW, 0x00, 0x05, 0x00, 0x00, 0x00,
                (byte) electricalRts, 0x00 };
        int sum = 0;
        for (int i = 3; i < 7; i++) sum += packet[i] & 0xff;
        packet[7] = (byte) sum;
        writeConfig(packet);
    }

    private void writeConfig(byte[] packet) {
        if (!isConnected() || configCharacteristic == null) { error("A CH914x konfigurációs csatorna nem elérhető."); return; }
        synchronized (writeQueue) {
            // Config writes share the GATT write queue to prevent overlapping ATT operations.
            writeQueue.add(0, packet);
            configWriteQueue.add(0, true);
            writeNext();
        }
    }

    private void parseModem(byte[] data) {
        if (data == null || data.length != 7 || data[0] != UPLOAD_MODEM) return;
        boolean asserted = (data[5] & 0x10) != 0;
        ctsAsserted = asserted;
        main.post(() -> listener.onCtsChanged(asserted));
    }

    private void error(String message) { main.post(() -> listener.onError(message)); }
}
