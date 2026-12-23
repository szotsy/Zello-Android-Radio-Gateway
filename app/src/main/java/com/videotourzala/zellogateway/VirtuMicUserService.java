package com.videotourzala.zellogateway;

import android.content.Context;
import android.content.ContextWrapper;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.AttributionSource;
import android.os.Binder;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.Keep;

import com.indidevs.virtumic.core.AudioMission;
import com.indidevs.virtumic.core.VMicEngine;
import com.indidevs.virtumic.core.VMicEngineKt;
import com.indidevs.virtumic.core.VMicHandle;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Runs the privileged VirtuMic policy and injection track in Shizuku's shell/root process. */
public final class VirtuMicUserService extends IVirtuMicService.Stub {
    private static final String TAG = "OrfeuszVirtuMic";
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
        if (android.os.Build.VERSION.SDK_INT < 33) {
            throw new RemoteException("VirtuMic requires Android 13+.");
        }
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
        long callingIdentity = Binder.clearCallingIdentity();
        try {
            // Shizuku invokes this method through Binder from the normal app process.
            // AudioPolicy internally uses checkCallingOrSelfPermission(), so without
            // clearing the incoming app identity it sees the unprivileged app UID
            // instead of this UserService's shell UID and rejects the injection track.
            int uid = android.os.Process.myUid();
            int modifyRouting = context.checkPermission(
                    "android.permission.MODIFY_AUDIO_ROUTING",
                    android.os.Process.myPid(), uid);
            int captureOutput = context.checkPermission(
                    "android.permission.CAPTURE_AUDIO_OUTPUT",
                    android.os.Process.myPid(), uid);
            if (modifyRouting != android.content.pm.PackageManager.PERMISSION_GRANTED
                    || captureOutput != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                throw new SecurityException("Required shell privileges missing: "
                        + "MODIFY_AUDIO_ROUTING="
                        + (modifyRouting == android.content.pm.PackageManager.PERMISSION_GRANTED)
                        + ", CAPTURE_AUDIO_OUTPUT="
                        + (captureOutput == android.content.pm.PackageManager.PERMISSION_GRANTED));
            }

            // Shizuku's process runs as UID 2000, but its service Context can still
            // carry the gateway application's package attribution. AudioFlinger
            // rejects that impossible UID/package pair (EX_SECURITY). Build a
            // shell-owned attribution source and make AudioPolicy use that context.
            String shellPackage = null;
            String[] shellPackages = context.getPackageManager().getPackagesForUid(uid);
            if (shellPackages != null) {
                for (String candidate : shellPackages) {
                    if ("com.android.shell".equals(candidate)) {
                        shellPackage = candidate;
                        break;
                    }
                }
            }
            if (shellPackage == null) {
                throw new SecurityException("No package is registered for Shizuku shell UID "
                        + uid + "; cannot create a valid AudioPolicy attribution.");
            }
            final AttributionSource shellAttribution = new AttributionSource.Builder(uid)
                    .setPackageName(shellPackage)
                    .build();
            Context audioContext = new ContextWrapper(context) {
                @Override public AttributionSource getAttributionSource() {
                    return shellAttribution;
                }
            };
            VMicEngine engine = VMicEngineKt.VMicEngine(audioContext);
            newHandle = engine.deployMic(mission);
            newTrack = newHandle.createManualTrack();
            if (newTrack == null) {
                String policyDiagnostics = readVirtuMicLogcat();
                throw new IllegalStateException("VirtuMic createManualTrack() returned null; "
                        + "uid=" + uid
                        + "; MODIFY_AUDIO_ROUTING=true; CAPTURE_AUDIO_OUTPUT=true"
                        + "; policyLogs=" + policyDiagnostics);
            }
            if (newTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                throw new IllegalStateException("VirtuMic AudioTrack state=" + newTrack.getState()
                        + " (expected " + AudioTrack.STATE_INITIALIZED + "); sampleRate="
                        + newTrack.getSampleRate() + "; channelConfig="
                        + newTrack.getChannelConfiguration() + "; audioFormat="
                        + newTrack.getAudioFormat() + "; uid=" + uid
                        + "; policyLogs=" + readVirtuMicLogcat());
            }
            newTrack.play();
            handle = newHandle;
            track = newTrack;
            status = "Running (uid=" + uid + ")";
            Log.i(TAG, status);
            return true;
        } catch (Throwable error) {
            if (newTrack != null) try { newTrack.release(); } catch (Throwable ignored) { }
            if (newHandle != null) try { newHandle.close(); } catch (Throwable ignored) { }
            status = "Start failed: " + error.getClass().getSimpleName() + ": " + error.getMessage();
            Log.e(TAG, status, error);
            throw new RemoteException(status);
        } finally {
            Binder.restoreCallingIdentity(callingIdentity);
        }
    }

    /**
     * VirtuMic's alpha library catches the original AudioPolicy/AudioTrack exception and
     * returns null. Shizuku runs as shell, so collect the relevant system log entries here
     * to preserve the actual Android rejection reason for the next diagnostic report.
     */
    private String readVirtuMicLogcat() {
        Process process = null;
        try {
            process = new ProcessBuilder("logcat", "-d", "-t", "160", "-s",
                    "StandardLoopbackPolicy:E", "AudioPolicy:E", "AudioTrack:E",
                    "AudioFlinger:E", "AudioSystem:E")
                    .redirectErrorStream(true).start();
            StringBuilder result = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (result.length() > 7000) break;
                    result.append(line).append(" | ");
                }
            }
            process.waitFor();
            return result.length() == 0 ? "no matching system log entries" : result.toString();
        } catch (Throwable error) {
            return "logcat unavailable: " + error.getClass().getSimpleName()
                    + ": " + error.getMessage();
        } finally {
            if (process != null) try { process.destroy(); } catch (Throwable ignored) { }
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
            int written = track.write(samples, offset, samples.length - offset,
                    AudioTrack.WRITE_BLOCKING);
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
