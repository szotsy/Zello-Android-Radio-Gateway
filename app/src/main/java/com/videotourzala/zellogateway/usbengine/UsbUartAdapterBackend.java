package com.videotourzala.zellogateway.usbengine;

import com.hoho.android.usbserial.driver.UsbSerialPort;

/** Common serial-port operations implemented by every engine-managed adapter. */
public interface UsbUartAdapterBackend {
    UsbUartAdapterProfile getProfile();
    void setPtt(UsbSerialPort port, boolean transmit, boolean activeLow) throws Exception;
    boolean readCts(UsbSerialPort port) throws Exception;
}
