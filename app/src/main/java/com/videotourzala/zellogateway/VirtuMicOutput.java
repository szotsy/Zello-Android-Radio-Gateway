package com.videotourzala.zellogateway;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Build;

import com.indidevs.virtumic.core.AudioMission;
import com.indidevs.virtumic.core.VMicEngine;
import com.indidevs.virtumic.core.VMicEngineKt;
import com.indidevs.virtumic.core.VMicHandle;

import java.util.Collections;

/**
 * Owns the VirtuMic virtual microphone used only by the Zello VOX path.
 * PCM is supplied by the gateway through writePcm(); this class does not
 * open a physical microphone and does not affect PapagajAudioEngine.
 */
public final class VirtuMicOutput implements AutoCloseable {
    public static final int SAMPLE_RATE = 48000;

    private VMicHandle handle;
    private AudioTrack injectionTrack;
    private volatile boolean running;

    public synchronized void start(Context context) {
        if (running) return;
        if (Build.VERSION.SDK_INT < 33) {
            throw new UnsupportedOperationException("VirtuMic requires Android 13 or newer.");
        }

        AudioFormat format = new AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build();

        AudioMission mission = new AudioMission(
                format,
                new int[] { MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.DEFAULT },
                Collections.emptySet(),
                Collections.emptySet(),
                5000L
        );

        VMicEngine engine = VMicEngineKt.VMicEngine(context.getApplicationContext());
        VMicHandle newHandle = engine.deployMic(mission);
        AudioTrack newTrack = null;
        try {
            newTrack = newHandle.createManualTrack();
            if (newTrack == null) {
                throw new IllegalStateException("VirtuMic did not create an injection AudioTrack.");
            }
            newTrack.play();
            handle = newHandle;
            injectionTrack = newTrack;
            running = true;
        } catch (RuntimeException e) {
            if (newTrack != null) {
                try { newTrack.release(); } catch (Exception ignored) { }
            }
            try { newHandle.close(); } catch (Exception ignored) { }
            throw e;
        }
    }

    /** Writes mono PCM16 samples at 48 kHz into the virtual microphone. */
    public synchronized int writePcm(short[] samples, int offset, int length) {
        if (!running || injectionTrack == null) return AudioTrack.ERROR_INVALID_OPERATION;
        if (samples == null || offset < 0 || length < 0 || offset + length > samples.length) {
            throw new IllegalArgumentException("Invalid PCM buffer range.");
        }
        return injectionTrack.write(samples, offset, length, AudioTrack.WRITE_BLOCKING);
    }

    public boolean isRunning() {
        return running;
    }

    @Override
    public synchronized void close() {
        running = false;
        AudioTrack track = injectionTrack;
        VMicHandle mic = handle;
        injectionTrack = null;
        handle = null;
        if (track != null) {
            try { track.stop(); } catch (Exception ignored) { }
            try { track.release(); } catch (Exception ignored) { }
        }
        if (mic != null) {
            try { mic.close(); } catch (Exception ignored) { }
        }
    }
}
