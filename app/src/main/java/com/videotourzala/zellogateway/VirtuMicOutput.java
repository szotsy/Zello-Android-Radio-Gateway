package com.videotourzala.zellogateway;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.indidevs.android.shellom.InstrumentationShellProvider;
import com.indidevs.android.shellom.ShellProvider;
import com.indidevs.android.shellom.integrations.shizuku.ShizukuExecutor;
import com.indidevs.virtumic.core.AudioMission;
import com.indidevs.virtumic.core.VMicEngine;
import com.indidevs.virtumic.core.VMicEngineKt;
import com.indidevs.virtumic.core.VMicHandle;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineScope;
import kotlinx.coroutines.CoroutineScopeKt;
import kotlinx.coroutines.Dispatchers;

/** Runs VirtuMic in the app process after Shellom adopts privileged permissions. */
public final class VirtuMicOutput implements AutoCloseable {
    public interface Callback {
        void onReady();
        void onError(String message);
    }

    public static final int SAMPLE_RATE = 48000;
    private static final String MODIFY_AUDIO_ROUTING = "android.permission.MODIFY_AUDIO_ROUTING";
    private static final String CAPTURE_AUDIO_OUTPUT = "android.permission.CAPTURE_AUDIO_OUTPUT";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean starting = new AtomicBoolean(false);
    private volatile AudioTrack track;
    private volatile VMicHandle handle;
    private volatile boolean running;
    private volatile boolean closed;

    public void start(Context context, Callback callback) {
        if (callback == null) throw new IllegalArgumentException("Callback must not be null.");
        if (closed) {
            postError(callback, "A virtuális mikrofon már le lett állítva.");
            return;
        }
        if (running) {
            mainHandler.post(() -> {
                if (!closed) callback.onReady();
            });
            return;
        }
        if (!starting.compareAndSet(false, true)) return;

        if (Build.VERSION.SDK_INT < 33) {
            starting.set(false);
            postError(callback, "A VirtuMic Android 13 vagy újabb rendszert igényel.");
            return;
        }

        new Thread(() -> {
            VMicHandle pendingHandle = null;
            AudioTrack pendingTrack = null;
            try {
                CoroutineScope scope = CoroutineScopeKt.CoroutineScope(Dispatchers.getIO());
                ShellProvider provider = new InstrumentationShellProvider(
                        context.getApplicationContext(),
                        scope,
                        new ShizukuExecutor(5000L, true, 7441),
                        Arrays.asList(MODIFY_AUDIO_ROUTING, CAPTURE_AUDIO_OUTPUT),
                        "com.indidevs.android.shellom.ShellRunner");

                Context privilegedContext = (Context) BuildersKt.runBlocking(
                        EmptyCoroutineContext.INSTANCE,
                        new Function2<CoroutineScope, Continuation<? super Context>, Object>() {
                            @Override
                            public Object invoke(CoroutineScope coroutineScope,
                                                 Continuation<? super Context> continuation) {
                                return provider.awaitContext(continuation);
                            }
                        });

                AudioFormat format = new AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build();
                AudioMission mission = new AudioMission(
                        format,
                        new int[]{MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.DEFAULT},
                        5000L);

                VMicEngine engine = VMicEngineKt.VMicEngine(privilegedContext);
                pendingHandle = engine.deployMic(mission);
                pendingTrack = pendingHandle.createManualTrack();

                if (pendingTrack == null) {
                    throw new IllegalStateException(
                            "VirtuMic nem tudta létrehozni a befecskendező AudioTrack-et.");
                }
                if (pendingTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                    throw new IllegalStateException(
                            "VirtuMic AudioTrack inicializálási hiba: " + pendingTrack.getState());
                }

                pendingTrack.play();

                synchronized (this) {
                    if (!closed) {
                        handle = pendingHandle;
                        track = pendingTrack;
                        running = true;
                        pendingHandle = null;
                        pendingTrack = null;
                    }
                }

                if (pendingTrack != null || pendingHandle != null) {
                    releaseResources(pendingTrack, pendingHandle);
                    return;
                }

                mainHandler.post(() -> {
                    if (closed) {
                        close();
                    } else {
                        callback.onReady();
                    }
                });
            } catch (Throwable error) {
                releaseResources(pendingTrack, pendingHandle);
                String detail = error.getMessage();
                String message = error.getClass().getSimpleName()
                        + (detail == null || detail.isEmpty() ? "" : ": " + detail);
                postError(callback, message);
            } finally {
                starting.set(false);
            }
        }, "Orfeusz-VirtuMic-Shellom").start();
    }

    private void postError(Callback callback, String message) {
        mainHandler.post(() -> {
            if (!closed) callback.onError(message);
        });
    }

    private static void releaseResources(AudioTrack audioTrack, VMicHandle audioHandle) {
        if (audioTrack != null) {
            try { audioTrack.stop(); } catch (Throwable ignored) { }
            try { audioTrack.release(); } catch (Throwable ignored) { }
        }
        if (audioHandle != null) {
            try { audioHandle.close(); } catch (Throwable ignored) { }
        }
    }

    public synchronized int writePcm(short[] samples, int offset, int length) {
        AudioTrack activeTrack = track;
        if (!running || activeTrack == null) return AudioTrack.ERROR_INVALID_OPERATION;
        if (samples == null || offset < 0 || length < 0
                || offset > samples.length || length > samples.length - offset) {
            throw new IllegalArgumentException("Invalid PCM buffer range.");
        }
        int written = 0;
        while (written < length) {
            int count = activeTrack.write(
                    samples, offset + written, length - written, AudioTrack.WRITE_BLOCKING);
            if (count < 0) return count;
            if (count == 0) {
                throw new IllegalStateException("VirtuMic AudioTrack nem fogadott PCM-adatot.");
            }
            written += count;
        }
        return written;
    }

    public boolean isRunning() {
        return running;
    }

    @Override
    public synchronized void close() {
        closed = true;
        running = false;
        AudioTrack oldTrack = track;
        VMicHandle oldHandle = handle;
        track = null;
        handle = null;
        releaseResources(oldTrack, oldHandle);
    }
}
