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
    public interface Callback { void onReady(); void onError(String message); }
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
        if (running) { callback.onReady(); return; }
        if (!starting.compareAndSet(false, true)) return;
        if (Build.VERSION.SDK_INT < 33) {
            starting.set(false);
            callback.onError("A VirtuMic Android 13 vagy újabb rendszert igényel.");
            return;
        }
        new Thread(() -> {
            try {
                CoroutineScope scope = CoroutineScopeKt.CoroutineScope(Dispatchers.getIO());
                ShellProvider provider = new InstrumentationShellProvider(
                        context.getApplicationContext(), scope,
                        new ShizukuExecutor(5000L, true, 7441),
                        Arrays.asList(MODIFY_AUDIO_ROUTING, CAPTURE_AUDIO_OUTPUT),
                        "com.indidevs.android.shellom.ShellRunner");
                Context privilegedContext = (Context) BuildersKt.runBlocking(
                        EmptyCoroutineContext.INSTANCE,
                        new Function2<CoroutineScope, Continuation<? super Context>, Object>() {
                            @Override public Object invoke(CoroutineScope coroutineScope,
                                                           Continuation<? super Context> continuation) {
                                return provider.awaitContext(continuation);
                            }
                        });
                AudioFormat format = new AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                AudioMission mission = new AudioMission(format,
                        new int[]{MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.DEFAULT},
                        5000L);
                VMicEngine engine = VMicEngineKt.VMicEngine(privilegedContext);
                VMicHandle newHandle = engine.deployMic(mission);
                AudioTrack newTrack = newHandle.createManualTrack();
                if (newTrack == null) {
                    newHandle.close();
                    throw new IllegalStateException("VirtuMic nem tudta létrehozni a befecskendező AudioTrack-et.");
                }
                if (newTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                    int state = newTrack.getState();
                    newTrack.release();
                    newHandle.close();
                    throw new IllegalStateException("VirtuMic AudioTrack inicializálási hiba: " + state);
                }
                newTrack.play();
                if (closed) {
                    try { newTrack.stop(); } catch (Throwable ignored) { }
                    newTrack.release();
                    newHandle.close();
                    return;
                }
                handle = newHandle;
                track = newTrack;
                running = true;
                mainHandler.post(() -> {
                    starting.set(false);
                    if (closed) close(); else callback.onReady();
                });
            } catch (Throwable error) {
                starting.set(false);
                String message = error.getClass().getSimpleName() + ": " + error.getMessage();
                mainHandler.post(() -> callback.onError(message));
            }
        }, "Orfeusz-VirtuMic-Shellom").start();
    }
    public synchronized int writePcm(short[] samples, int offset, int length) {
        AudioTrack activeTrack = track;
        if (!running || activeTrack == null) return AudioTrack.ERROR_INVALID_OPERATION;
        if (samples == null || offset < 0 || length < 0 || offset + length > samples.length)
            throw new IllegalArgumentException("Invalid PCM buffer range.");
        return activeTrack.write(samples, offset, length, AudioTrack.WRITE_BLOCKING);
    }
    public boolean isRunning() { return running; }
    @Override public synchronized void close() {
        closed = true;
        running = false;
        AudioTrack oldTrack = track;
        VMicHandle oldHandle = handle;
        track = null;
        handle = null;
        if (oldTrack != null) {
            try { oldTrack.stop(); } catch (Throwable ignored) { }
            try { oldTrack.release(); } catch (Throwable ignored) { }
        }
        if (oldHandle != null) try { oldHandle.close(); } catch (Throwable ignored) { }
    }
}
