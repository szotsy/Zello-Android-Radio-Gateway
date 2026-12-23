package com.videotourzala.zellogateway;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.media.AudioTrack;
import android.os.Build;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.content.pm.PackageManager;

import rikka.shizuku.Shizuku;

/** Client-side Binder bridge to the privileged Shizuku VirtuMic UserService. */
public final class VirtuMicOutput implements AutoCloseable {
    public interface Callback { void onReady(); void onError(String message); }
    public static final int SAMPLE_RATE = 48000;
    private static final int REQUEST_SHIZUKU = 7441;
    private Context appContext;
    private volatile IVirtuMicService service;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Callback pendingCallback;
    private boolean bound;
    private volatile boolean running;

    private final Shizuku.OnRequestPermissionResultListener permissionListener = (requestCode, grantResult) -> {
        if (requestCode != REQUEST_SHIZUKU) return;
        if (grantResult == PackageManager.PERMISSION_GRANTED) bindService();
        else fail("A Shizuku-hozzáférést megtagadtad.");
    };
    private final Shizuku.OnBinderDeadListener binderDeadListener = () -> fail("A Shizuku kapcsolat megszakadt.");
    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            // Starting VirtuMic may perform privileged audio-policy work. Never
            // run this synchronous Binder call on Android's main/UI thread.
            new Thread(() -> {
                try {
                    if (binder == null) throw new IllegalStateException("Shizuku returned an empty service Binder.");
                    IVirtuMicService connected = IVirtuMicService.Stub.asInterface(binder);
                    if (connected == null) throw new IllegalStateException("Shizuku Binder does not match the Orfeusz VirtuMic interface. Restart Shizuku and retry.");
                    if (!connected.start()) {
                        String serviceStatus;
                        try { serviceStatus = connected.getStatus(); }
                        catch (Throwable statusError) { serviceStatus = "status unavailable: " + statusError.getMessage(); }
                        throw new IllegalStateException("VirtuMic service returned start=false; service status: " + serviceStatus);
                    }
                    service = connected;
                    running = true;
                    Callback callback = pendingCallback;
                    pendingCallback = null;
                    if (callback != null) mainHandler.post(callback::onReady);
                } catch (Throwable error) {
                    fail(error.getClass().getSimpleName() + ": " + error.getMessage());
                }
            }, "Orfeusz-VirtuMic-Start").start();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            service = null;
            running = false;
            fail("A Shizuku VirtuMic szolgáltatás levált.");
        }
    };

    public void start(Context context, Callback callback) {
        if (running) { callback.onReady(); return; }
        if (Build.VERSION.SDK_INT < 33) { callback.onError("A VirtuMic Android 13 vagy újabb rendszert igényel."); return; }
        appContext = context.getApplicationContext();
        pendingCallback = callback;
        try {
            Shizuku.addRequestPermissionResultListener(permissionListener);
            Shizuku.addBinderDeadListener(binderDeadListener);
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
                fail("A Shizuku nem fut. Indítsd el a Shizuku alkalmazásban, majd próbáld újra.");
                return;
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) bindService();
            else Shizuku.requestPermission(REQUEST_SHIZUKU);
        } catch (Throwable error) { fail("Shizuku hiba: " + error.getMessage()); }
    }

    private void bindService() {
        try {
            Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                    new ComponentName(appContext, VirtuMicUserService.class))
                    .tag("orfeusz-virtumic-v4")
                    .daemon(false)
                    .processNameSuffix("virtumic_v4")
                    .debuggable(false)
                    .version(4);
            Shizuku.bindUserService(args, connection);
            bound = true;
        } catch (Throwable error) { fail("VirtuMic UserService indítása sikertelen: " + error.getMessage()); }
    }

    public synchronized int writePcm(short[] samples, int offset, int length) {
        if (!running || service == null) return AudioTrack.ERROR_INVALID_OPERATION;
        if (samples == null || offset < 0 || length < 0 || offset + length > samples.length)
            throw new IllegalArgumentException("Invalid PCM buffer range.");
        byte[] block = new byte[length * 2];
        for (int i = 0; i < length; i++) {
            short sample = samples[offset + i];
            block[i * 2] = (byte) (sample & 0xff);
            block[i * 2 + 1] = (byte) ((sample >>> 8) & 0xff);
        }
        try {
            int written = service.writePcm(block);
            return written == block.length ? length : AudioTrack.ERROR;
        } catch (RemoteException error) {
            running = false;
            throw new IllegalStateException("Shizuku PCM transfer failed.", error);
        }
    }

    public boolean isRunning() { return running; }

    private void fail(String message) {
        running = false;
        Callback callback = pendingCallback;
        pendingCallback = null;
        if (callback != null) mainHandler.post(() -> callback.onError(message));
    }

    @Override public synchronized void close() {
        running = false;
        try { if (service != null) service.stop(); } catch (Throwable ignored) { }
        service = null;
        if (bound && appContext != null) {
            try {
                Shizuku.unbindUserService(new Shizuku.UserServiceArgs(
                        new ComponentName(appContext, VirtuMicUserService.class))
                        .tag("orfeusz-virtumic-v4").daemon(false).processNameSuffix("virtumic_v4")
                        .debuggable(false).version(4), connection, true);
            } catch (Throwable ignored) { }
        }
        bound = false;
        try { Shizuku.removeRequestPermissionResultListener(permissionListener); } catch (Throwable ignored) { }
        try { Shizuku.removeBinderDeadListener(binderDeadListener); } catch (Throwable ignored) { }
    }
}
