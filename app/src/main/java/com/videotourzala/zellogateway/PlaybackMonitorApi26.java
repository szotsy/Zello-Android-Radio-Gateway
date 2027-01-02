package com.videotourzala.zellogateway;

import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;

import java.util.List;

/** API-26-only audio playback observer, isolated so Android 6/7 never resolve API-26 types. */
@android.annotation.TargetApi(26)
final class PlaybackMonitorApi26 {
    interface Listener {
        void onRelevantPlaybackCountChanged(int count);
    }

    private AudioManager audioManager;
    private int ignoredUid = -1;
    private volatile int ignoredSessionId = -1;
    private AudioManager.AudioPlaybackCallback callback;

    void start(AudioManager manager, Handler handler, Listener listener, int ignoredUid) {
        if (manager == null || handler == null || listener == null) {
            throw new IllegalArgumentException("AudioManager, Handler and listener are required");
        }
        stop();
        audioManager = manager;
        this.ignoredUid = ignoredUid;
        callback = new AudioManager.AudioPlaybackCallback() {
            @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
                listener.onRelevantPlaybackCountChanged(countRelevant(
                        configs,
                        PlaybackMonitorApi26.this.ignoredUid,
                        PlaybackMonitorApi26.this.ignoredSessionId));
            }
        };
        audioManager.registerAudioPlaybackCallback(callback, handler);
        listener.onRelevantPlaybackCountChanged(getCurrentRelevantCount());
    }

    void setIgnoredAudioSessionId(int sessionId) { ignoredSessionId = sessionId; }

    int getCurrentRelevantCount() {
        if (audioManager == null) return 0;
        return countRelevant(audioManager.getActivePlaybackConfigurations(), ignoredUid, ignoredSessionId);
    }

    void stop() {
        if (audioManager != null && callback != null) {
            try { audioManager.unregisterAudioPlaybackCallback(callback); }
            catch (Exception ignored) { }
        }
        callback = null;
        audioManager = null;
        ignoredUid = -1;
        ignoredSessionId = -1;
    }


    /**
     * AudioPlaybackConfiguration does not expose getAudioSessionId() in the
     * public Android 26 compile-time API. Resolve it reflectively so this
     * class remains buildable against the public SDK. If the platform does
     * not expose the accessor, return -1 and let the UID filter below apply.
     */
    private static int getAudioSessionIdCompat(AudioPlaybackConfiguration config) {
        try {
            java.lang.reflect.Method sessionMethod =
                    config.getClass().getMethod("getAudioSessionId");
            Object value = sessionMethod.invoke(config);
            return value instanceof Integer ? (Integer) value : -1;
        } catch (Exception ignored) {
            return -1;
        }
    }

    private static int countRelevant(List<AudioPlaybackConfiguration> configs, int ignoredUid, int ignoredSessionId) {
        if (configs == null) return 0;
        int relevant = 0;
        for (AudioPlaybackConfiguration config : configs) {
            if (config == null) continue;
            // Ignore Orfeusz Gateway's own generated Roger tone by audio session.
            if (ignoredSessionId >= 0 && getAudioSessionIdCompat(config) == ignoredSessionId) continue;
            // Ignore Orfeusz Gateway's own generated Roger tone. The UID accessor
            // is hidden on some Android releases, so use reflection and fail open.
            if (ignoredUid >= 0) {
                try {
                    java.lang.reflect.Method uidMethod = config.getClass().getMethod("getClientUid");
                    Object uidValue = uidMethod.invoke(config);
                    if (uidValue instanceof Integer && ((Integer) uidValue) == ignoredUid) continue;
                } catch (Exception ignored) { }
            }
            AudioAttributes attributes = config.getAudioAttributes();
            if (attributes == null) continue;
            int usage = attributes.getUsage();
            // The Roger AudioTrack deliberately uses MEDIA for the existing radio audio route,
            // but marks its content as SONIFICATION. Exclude it regardless of UID/session
            // reflection availability so its own callback cannot retrigger the Roger tone.
            if (attributes.getContentType() == AudioAttributes.CONTENT_TYPE_SONIFICATION) continue;
            // Preserve the existing policy: media/voice playback may key RTS;
            // notifications, alarms, ringtones and sonification must not.
            if (usage == AudioAttributes.USAGE_MEDIA
                    || usage == AudioAttributes.USAGE_GAME
                    || usage == AudioAttributes.USAGE_UNKNOWN
                    || usage == AudioAttributes.USAGE_VOICE_COMMUNICATION
                    || usage == AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING) {
                relevant++;
            }
        }
        return relevant;
    }
}
