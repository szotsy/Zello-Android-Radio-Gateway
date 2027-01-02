package com.videotourzala.zellogateway;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Low-latency VOX hold pilot. The static track can be prepared before a Zello message arrives. */
public final class VoxHoldToneEngine {
    private static final int SAMPLE_RATE = 48000;
    /** The continuous tone used to keep the radio VOX open during Gateway playback. */
    public static final int PILOT_FREQUENCY_HZ = 5000;
    private AudioTrack track;
    private volatile int volumePercent = 5;

    public synchronized void setVolumePercent(int value) {
        volumePercent = Math.max(0, Math.min(100, value));
        if (track != null) track.setVolume(volumePercent / 100f);
    }

    public synchronized int getVolumePercent() { return volumePercent; }

    public synchronized boolean isPlaying() {
        return track != null && track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING;
    }

    /** Allocate and fill the AudioTrack while idle, so the first pilot edge has minimal latency. */
    public synchronized void prepare() {
        if (track != null && track.getState() == AudioTrack.STATE_INITIALIZED) return;
        releaseTrack();
        final int samples = SAMPLE_RATE / 10; // 100 ms loop
        short[] pcm = new short[samples];
        for (int i = 0; i < samples; i++) {
            pcm[i] = (short) Math.round(Math.sin(2.0 * Math.PI * PILOT_FREQUENCY_HZ * i / SAMPLE_RATE) * 32767.0);
        }
        AudioTrack created = null;
        try {
            created = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .build();
            int written = created.write(pcm, 0, pcm.length);
            if (written != pcm.length) throw new IllegalStateException("VOX pilot AudioTrack write=" + written);
            created.setLoopPoints(0, pcm.length, -1);
            created.setVolume(volumePercent / 100f);
            track = created;
        } catch (Exception e) {
            if (created != null) try { created.release(); } catch (Exception ignored) { }
            track = null;
            throw e;
        }
    }

    public synchronized void start() {
        if (volumePercent <= 0 || isPlaying()) return;
        prepare();
        try {
            track.setPlaybackHeadPosition(0);
            track.play();
        } catch (Exception e) {
            releaseTrack();
            throw e;
        }
    }

    public synchronized void stop() {
        if (track == null) return;
        try { track.pause(); } catch (Exception ignored) { }
        try { track.setPlaybackHeadPosition(0); } catch (Exception ignored) { }
    }

    public synchronized void release() {
        releaseTrack();
    }

    private void releaseTrack() {
        AudioTrack old = track;
        track = null;
        if (old != null) {
            try { old.pause(); } catch (Exception ignored) { }
            try { old.flush(); } catch (Exception ignored) { }
            try { old.stop(); } catch (Exception ignored) { }
            try { old.release(); } catch (Exception ignored) { }
        }
    }
}
