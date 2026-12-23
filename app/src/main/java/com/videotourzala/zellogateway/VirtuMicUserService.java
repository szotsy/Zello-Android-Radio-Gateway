package com.videotourzala.zellogateway;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.RemoteException;

import androidx.annotation.Keep;

import com.indidevs.virtumic.core.AudioMission;
import com.indidevs.virtumic.core.VMicEngine;
import com.indidevs.virtumic.core.VMicEngineKt;
import com.indidevs.virtumic.core.VMicHandle;

/** Runs the privileged VirtuMic policy and injection track in Shizuku's shell/root process. */
public final class VirtuMicUserService extends IVirtuMicService.Stub {
    private static final int RATE = 48000;
    private final Context context;
    private VMicHandle handle;
    private AudioTrack track;
    private String status = "Not started";

    @Keep
    public VirtuMicUserService(Context context) {
        this.context = context;
    }

    @Override public synchronized boolean start() throws RemoteException {
        if (track != null && track.getState() == AudioTrack.STATE_INITIALIZED) return true;
        if (android.os.Build.VERSION.SDK_INT < 33) throw new RemoteException("VirtuMic requires Android 13+.");
        AudioFormat format = new AudioFormat.Builder()
                .setSampleRate(RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build();
        AudioMission mission = new AudioMission(format,
                new int[]{MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.DEFAULT},
                5000L);
        VMicHandle newHandle = null;
        AudioTrack newTrack = null;
        try {
            VMicEngine engine = VMicEngineKt.VMicEngine(context);
            newHandle = engine.deployMic(mission);
            int modifyRouting = context.checkPermission(
                    "android.permission.MODIFY_AUDIO_ROUTING",
                    android.os.Process.myPid(), android.os.Process.myUid());
            int captureOutput = context.checkPermission(
                    "android.permission.CAPTURE_AUDIO_OUTPUT",
                    android.os.Process.myPid(), android.os.Process.myUid());
            status = "AudioPolicy deployed; uid=" + android.os.Process.myUid()
                    + "; MODIFY_AUDIO_ROUTING=" + (modifyRouting == android.content.pm.PackageManager.PERMISSION_GRANTED)
                    + "; CAPTURE_AUDIO_OUTPUT=" + (captureOutput == android.content.pm.PackageManager.PERMISSION_GRANTED);
            newTrack = newHandle.createManualTrack();
            if (newTrack == null) {
                throw new IllegalStateException("VirtuMic createManualTrack() returned null; "
                        + status);
            }
            if (newTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                throw new IllegalStateException("VirtuMic AudioTrack state=" + newTrack.getState()
                        + " (expected " + AudioTrack.STATE_INITIALIZED + "); sampleRate="
                        + newTrack.getSampleRate() + "; channelConfig=" + newTrack.getChannelConfiguration()
                        + "; audioFormat=" + newTrack.getAudioFormat() + "; " + status);
            }
            newTrack.play();
            handle = newHandle;
            track = newTrack;
            status = "Running (uid=" + android.os.Process.myUid() + ")";
            return true;
        } catch (Throwable error) {
            if (newTrack != null) try { newTrack.release(); } catch (Throwable ignored) { }
            if (newHandle != null) try { newHandle.close(); } catch (Throwable ignored) { }
            status = "Start failed: " + error.getClass().getSimpleName() + ": " + error.getMessage();
            throw new RemoteException(status);
        }
    }

    @Override public synchronized int writePcm(byte[] pcmData) throws RemoteException {
        if (track == null) return AudioTrack.ERROR_INVALID_OPERATION;
        if (pcmData == null || (pcmData.length & 1) != 0) {
            status = "Invalid PCM16 byte buffer";
            return AudioTrack.ERROR_BAD_VALUE;
        }
        short[] samples = new short[pcmData.length / 2];
        for (int i = 0, j = 0; i < samples.length; i++, j += 2) {
            samples[i] = (short) ((pcmData[j] & 0xff) | (pcmData[j + 1] << 8));
        }
        int offset = 0;
        while (offset < samples.length) {
            int written = track.write(samples, offset, samples.length - offset, AudioTrack.WRITE_BLOCKING);
            if (written <= 0) {
                status = "PCM write failed: " + written;
                return written;
            }
            offset += written;
        }
        return pcmData.length;
    }

    @Override public synchronized void stop() {
        releaseAudio();
        status = "Stopped";
    }

    @Override public synchronized String getStatus() { return status; }

    private void releaseAudio() {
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

    @Override public synchronized void destroy() {
        releaseAudio();
        status = "Destroyed";
        System.exit(0);
    }
}
