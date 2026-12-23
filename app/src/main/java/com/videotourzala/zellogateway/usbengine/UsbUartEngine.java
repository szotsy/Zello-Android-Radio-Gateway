package com.videotourzala.zellogateway.usbengine;

import android.content.Context;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialDriver;
import android.hardware.usb.UsbDeviceConnection;
import java.util.Collection;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Central registry and common RTS/CTS I/O path for supported USB-UART adapters. */
public final class UsbUartEngine {
    private final List<UsbUartAdapterBackend> backends = new ArrayList<>();

    public UsbUartEngine(Context context) {
        boolean loaded = false;
        if (context != null) {
            try (InputStream in = context.getAssets().open("usb-uart-adapters.json");
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[2048];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                JSONObject root = new JSONObject(out.toString("UTF-8"));
                JSONArray adapters = root.getJSONArray("adapters");
                for (int i = 0; i < adapters.length(); i++) {
                    JSONObject item = adapters.getJSONObject(i);
                    if (!item.optBoolean("engine_supported", false)) continue;
                    String vid = item.getString("vid").replace("0x", "").replace("0X", "");
                    String pid = item.getString("pid").replace("0x", "").replace("0X", "");
                    UsbUartAdapterProfile profile = new UsbUartAdapterProfile(
                            item.getString("id"), item.getString("display_name"),
                            Integer.parseInt(vid, 16), Integer.parseInt(pid, 16),
                            item.optBoolean("rts_output", false), item.optBoolean("cts_input", false));
                    registerBackend(new UsbUartSerialBackend(profile));
                }
                loaded = !backends.isEmpty();
            } catch (Exception ignored) {
                backends.clear();
            }
        }
        // Safe built-in fallback keeps USB access available if the manifest is missing or malformed.
        if (!loaded) {
            registerBackend(new UsbUartSerialBackend(new UsbUartAdapterProfile(
                    "ftdi-ft232r", "FTDI FT232R", 0x0403, 0x6001, true, true)));
            registerBackend(new UsbUartSerialBackend(new UsbUartAdapterProfile(
                    "wch-ch340g", "WCH CH340G", 0x1A86, 0x7523, true, true)));
            registerBackend(new UsbUartSerialBackend(new UsbUartAdapterProfile(
                    "silabs-cp2102", "Silicon Labs CP2102/CP2102N", 0x10C4, 0xEA60, true, true)));
        }
    }

    public synchronized void registerBackend(UsbUartAdapterBackend backend) {
        if (backend == null || backend.getProfile() == null) throw new IllegalArgumentException("backend/profile is required");
        UsbUartAdapterProfile profile = backend.getProfile();
        for (UsbUartAdapterBackend existing : backends) {
            UsbUartAdapterProfile p = existing.getProfile();
            if (p.matches(profile.getVendorId(), profile.getProductId()))
                throw new IllegalArgumentException("Duplicate USB VID/PID profile: " + profile.getId());
        }
        backends.add(backend);
    }

    public synchronized UsbUartAdapterBackend findBackend(int vendorId, int productId) {
        for (UsbUartAdapterBackend backend : backends)
            if (backend.getProfile().matches(vendorId, productId)) return backend;
        return null;
    }

    public UsbSerialDriver findSupportedDriver(Collection<UsbSerialDriver> drivers) {
        if (drivers == null) return null;
        for (UsbSerialDriver driver : drivers) {
            if (driver != null && findBackend(driver.getDevice().getVendorId(), driver.getDevice().getProductId()) != null)
                return driver;
        }
        return null;
    }

    public UsbSerialPort openPort(UsbUartAdapterBackend backend, UsbSerialDriver driver,
                                  UsbDeviceConnection connection, int baudRate) throws Exception {
        if (backend == null || driver == null || connection == null)
            throw new IllegalArgumentException("Backend, driver and USB connection are required");
        UsbUartAdapterProfile profile = backend.getProfile();
        if (!profile.matches(driver.getDevice().getVendorId(), driver.getDevice().getProductId()))
            throw new IllegalArgumentException("Selected backend does not match USB device");
        if (driver.getPorts() == null || driver.getPorts().isEmpty())
            throw new IllegalStateException("USB-UART driver exposes no serial ports");
        UsbSerialPort serialPort = driver.getPorts().get(0);
        serialPort.open(connection);
        // Drive the radio to receive/standby immediately after opening the control interface.
        // Do this before UART parameter setup to minimize the uncontrolled RTS window.
        setPtt(backend, serialPort, false, true);
        serialPort.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
        // Reassert standby after driver configuration in case the chipset reset modem outputs.
        setPtt(backend, serialPort, false, true);
        return serialPort;
    }

    public void setPtt(UsbUartAdapterBackend backend, UsbSerialPort port, boolean transmit, boolean activeLow) throws Exception {
        if (backend == null) throw new IllegalStateException("No USB-UART backend selected");
        backend.setPtt(port, transmit, activeLow);
    }

    public boolean readCts(UsbUartAdapterBackend backend, UsbSerialPort port) throws Exception {
        if (backend == null) throw new IllegalStateException("No USB-UART backend selected");
        return backend.readCts(port);
    }

    public synchronized List<UsbUartAdapterProfile> getRegisteredProfiles() {
        List<UsbUartAdapterProfile> profiles = new ArrayList<>();
        for (UsbUartAdapterBackend backend : backends) profiles.add(backend.getProfile());
        return Collections.unmodifiableList(profiles);
    }
}
