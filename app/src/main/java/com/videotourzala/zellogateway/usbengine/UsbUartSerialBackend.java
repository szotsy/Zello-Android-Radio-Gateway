package com.videotourzala.zellogateway.usbengine;

import com.hoho.android.usbserial.driver.UsbSerialPort;

/** Generic USB-serial backend. The usb-serial-for-android driver performs chip-specific I/O. */
public final class UsbUartSerialBackend implements UsbUartAdapterBackend {
    private final UsbUartAdapterProfile profile;

    public UsbUartSerialBackend(UsbUartAdapterProfile profile) {
        if (profile == null) throw new IllegalArgumentException("profile is required");
        this.profile = profile;
    }

    @Override public UsbUartAdapterProfile getProfile() { return profile; }

    @Override public void setPtt(UsbSerialPort port, boolean transmit, boolean activeLow) throws Exception {
        if (port == null) throw new IllegalStateException("USB-UART port is not open");
        if (!profile.hasRtsOutput()) throw new UnsupportedOperationException(profile.getDisplayName() + " does not declare RTS output");
        boolean electricalHigh = transmit ? !activeLow : activeLow;
        port.setRTS(electricalHigh);
    }

    @Override public boolean readCts(UsbSerialPort port) throws Exception {
        if (port == null) throw new IllegalStateException("USB-UART port is not open");
        if (!profile.hasCtsInput()) throw new UnsupportedOperationException(profile.getDisplayName() + " does not declare CTS input");
        return port.getCTS();
    }
}
