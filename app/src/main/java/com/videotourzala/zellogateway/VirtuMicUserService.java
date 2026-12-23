package com.videotourzala.zellogateway;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.audiopolicy.AudioMix;
import android.media.audiopolicy.AudioMixingRule;
import android.media.audiopolicy.AudioPolicy;
import android.os.Build;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.Keep;

/**
 * Creates the VirtuMic injection route directly through Android AudioPolicy
 * inside the Shizuku shell process. This avoids hiding AudioTrack creation
 * failures inside the upstream alpha library.
 */
public final class VirtuMicUserService extends IVirtuMicService.Stub {
    private static final String TAG = "OrfeuszVirtuMic";
    private static final int RATE = 48000;

    private final Context context;
    private AudioManager audioManager;
    private AudioPolicy audioPolicy;
    private AudioMix injectionMix;
    private AudioTrack track;
    private String status = "Not started";

    @Keep
    public VirtuMicUserService(Context context) {
        this.context = context;
    }

    @Override public synchronized boolean start() throws RemoteException {
        if (track != null && track.getState() == AudioTrack.STATE_INITIALIZED) return true;
        if (Build.VERSION.SDK_INT < 33) {
            throw new RemoteException("VirtuMic requires Android 13+.");
        }
        if (Looper.myLooper() == null) {
            throw new RemoteException("Shizuku service has no Android Looper.");
        }

        releaseAudio();
        try {
            int uid = android.os.Process.myUid();
            int modifyRouting = context.checkPermission(
                    "android.permission.MODIFY_AUDIO_ROUTING",
                    android.os.Process.myPid(), uid);
            int captureOutput = context.checkPermission(
                    "android.permission.CAPTURE_AUDIO_OUTPUT",
                    android.os.Process.myPid(), uid);
            if (modifyRouting != PackageManager.PERMISSION_GRANTED
                    || captureOutput != PackageManager.PERMISSION_GRANTED) {
                throw new SecurityException("Required shell privileges missing: "
                        + "MODIFY_AUDIO_ROUTING="
                        + (modifyRouting == PackageManager.PERMISSION_GRANTED)
                        + ", CAPTURE_AUDIO_OUTPUT="
                        + (captureOutput == PackageManager.PERMISSION_GRANTED));
            }

            AudioFormat format = new AudioFormat.Builder()
                    .setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();

            AudioMixingRule.Builder ruleBuilder = new AudioMixingRule.Builder()
                    .setTargetMixRole(AudioMixingRule.MIX_ROLE_INJECTOR);
            ruleBuilder.addMixRule(
                    AudioMixingRule.RULE_MATCH_ATTRIBUTE_CAPTURE_PRESET,
                    new AudioAttributes.Builder()
                            .setCapturePreset(MediaRecorder.AudioSource.MIC)
                            .build());
            ruleBuilder.addMixRule(
                    AudioMixingRule.RULE_MATCH_ATTRIBUTE_CAPTURE_PRESET,
                    new AudioAttributes.Builder()
                            .setCapturePreset(MediaRecorder.AudioSource.DEFAULT)
                            .build());

            injectionMix = new AudioMix.Builder(ruleBuilder.build())
                    .setFormat(format)
                    .setRouteFlags(AudioMix.ROUTE_FLAG_LOOP_BACK)
                    .build();

            audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) {
                throw new IllegalStateException("AudioManager is unavailable in Shizuku service.");
            }

            AudioPolicy.Builder policyBuilder = new AudioPolicy.Builder(context)
                    .setLooper(Looper.getMainLooper())
                    .addMix(injectionMix);
            audioPolicy = policyBuilder.build();

            int registration = audioManager.registerAudioPolicy(audioPolicy);
            if (registration != AudioManager.SUCCESS) {
                throw new IllegalStateException("registerAudioPolicy failed: " + registration
                        + "; policyStatus=" + audioPolicy.getStatus());
            }
            Log.i(TAG, "AudioPolicy registered; uid=" + uid
                    + "; status=" + audioPolicy.getStatus());

            track = audioPolicy.createAudioTrackSource(injectionMix);
            if (track == null) {
                throw new IllegalStateException("AudioPolicy.createAudioTrackSource returned null"
                        + "; policyStatus=" + audioPolicy.getStatus()
                        + "; mixRouteFlags=" + injectionMix.getRouteFlags()
                        + "; sampleRate=" + format.getSampleRate()
                        + "; channelMask=" + format.getChannelMask()
                        + "; encoding=" + format.getEncoding());
            }
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                throw new IllegalStateException("Injected AudioTrack state=" + track.getState()
                        + "; policyStatus=" + audioPolicy.getStatus()
                        + "; sampleRate=" + track.getSampleRate()
                        + "; channelConfig=" + track.getChannelConfiguration()
                        + "; encoding=" + track.getAudioFormat());
            }

            track.play();
            status = "Running; uid=" + uid + "; policyStatus=" + audioPolicy.getStatus()
                    + "; sessionId=" + track.getAudioSessionId();
            Log.i(TAG, status);
            return true;
        } catch (Throwable error) {
            String detail = error.getClass().getSimpleName() + ": " + error.getMessage();
            Log.e(TAG, "VirtuMic AudioPolicy/AudioTrack startup failed: " + detail, error);
            releaseAudio();
            status = "Start failed: " + detail;
            throw new RemoteException(status);
        }
    }

    @Override public synchronized int writePcm(byte[] pcmData) throws RemoteException {
        if (track == null || track.getState() != AudioTrack.STATE_INITIALIZED) {
            status = "PCM write rejected: injection AudioTrack is not initialized";
            return AudioTrack.ERROR_INVALID_OPERATION;
        }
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
        track = null;
        if (oldTrack != null) {
            try { oldTrack.stop(); } catch (Throwable ignored) { }
            try { oldTrack.release(); } catch (Throwable ignored) { }
        }
        AudioPolicy oldPolicy = audioPolicy;
        audioPolicy = null;
        injectionMix = null;
        if (oldPolicy != null && audioManager != null) {
            try { audioManager.unregisterAudioPolicy(oldPolicy); }
            catch (Throwable error) { Log.w(TAG, "AudioPolicy unregister failed", error); }
        }
    }

    @Override public synchronized void destroy() {
        releaseAudio();
        status = "Destroyed";
        System.exit(0);
    }
}
