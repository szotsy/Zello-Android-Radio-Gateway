package com.videotourzala.zellogateway;

import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.videotourzala.zellogateway.bleengine.Ch9143BleUartEngine;
import com.videotourzala.zellogateway.usbengine.UsbUartAdapterBackend;
import com.videotourzala.zellogateway.usbengine.UsbUartEngine;

/**
 * Selects one logical radio transport while keeping the USB engine untouched.
 * A connected CH914x BLE adapter has priority; otherwise the original USB
 * engine/backend pair is used exactly as before.
 */
public final class RadioAdapterController {
    public interface UsbAccess {
        UsbUartEngine getEngine();
        UsbSerialPort getPort();
        UsbUartAdapterBackend getBackend();
        boolean isReady();
    }

    private final Object usbLock;
    private final UsbAccess usb;
    private volatile Ch9143BleUartEngine ble;

    public RadioAdapterController(Object usbLock, UsbAccess usb,
                                  Ch9143BleUartEngine ble) {
        if (usbLock == null || usb == null) {
            throw new IllegalArgumentException("USB lock and adapter access are required");
        }
        this.usbLock = usbLock;
        this.usb = usb;
        this.ble = ble;
    }

    public void setBleEngine(Ch9143BleUartEngine engine) {
        this.ble = engine;
    }

    public boolean isBleActive() {
        Ch9143BleUartEngine current = ble;
        return current != null && current.isConnected();
    }

    public boolean isUsbConnected() {
        return usb.isReady();
    }

    public boolean hasConnectedAdapter() {
        return isBleActive() || isUsbConnected();
    }

    /**
     * @return true when the USB command completed synchronously; false when
     * the command was queued for asynchronous BLE/GATT delivery.
     */
    public boolean setPtt(boolean transmit, boolean activeLow) throws Exception {
        Ch9143BleUartEngine currentBle = ble;
        if (currentBle != null && currentBle.isConnected()) {
            if (!currentBle.setRts(transmit, activeLow)) {
                throw new IllegalStateException("A BLE RTS-parancs nem került a GATT-küldési sorba");
            }
            return false;
        }

        synchronized (usbLock) {
            // Recheck after taking the USB lock: BLE may have connected while
            // this call was waiting. Never send a new PTT command to both buses.
            currentBle = ble;
            if (currentBle != null && currentBle.isConnected()) {
                if (!currentBle.setRts(transmit, activeLow)) {
                    throw new IllegalStateException("A BLE RTS-parancs nem került a GATT-küldési sorba");
                }
                return false;
            }
            UsbUartEngine engine = usb.getEngine();
            UsbSerialPort port = usb.getPort();
            UsbUartAdapterBackend backend = usb.getBackend();
            if (!usb.isReady() || engine == null || port == null || backend == null) {
                throw new IllegalStateException("Nincs csatlakoztatott USB- vagy BLE-UART adapter");
            }
            engine.setPtt(backend, port, transmit, activeLow);
            return true;
        }
    }
}
