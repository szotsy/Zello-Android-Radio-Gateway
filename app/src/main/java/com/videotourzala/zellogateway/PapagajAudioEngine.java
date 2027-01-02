package com.videotourzala.zellogateway;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Process;

import java.util.Arrays;

/** Offline RAM-only simplex store-and-forward audio engine. */
public final class PapagajAudioEngine {
    public static final int SAMPLE_RATE = 16000;
    public static final int MAX_TALK_MS = 75000;
    private static final int FRAME_SAMPLES = 320; // 20 ms
    private static final int TAIL_MS = 250;
    // The VOX hold pilot is a pure 5 kHz tone. Ignore its narrow band and allow
    // the radio's VOX/audio path to close before listening for the next message.
    private static final int VOX_PILOT_SCAN_MIN_HZ = VoxHoldToneEngine.PILOT_FREQUENCY_HZ - 200;
    private static final int VOX_PILOT_SCAN_MAX_HZ = VoxHoldToneEngine.PILOT_FREQUENCY_HZ + 200;
    private static final int VOX_PILOT_SCAN_STEP_HZ = 50;
    private static final double VOX_PILOT_MIN_POWER_FRACTION = 0.62;
    private static final long VOX_REARM_GUARD_MS = 500L;

    public interface Listener {
        void onPttRequest(boolean transmit);
        void onRogerRequested();
        void onDtmf(String digits);
        void onState(String state);
        void onError(String error);
        /** Called after the next forwarded message, while PTT is still asserted. */
        default void onForwardedMessageComplete() { }
    }

    private final Context appContext;
    private final Listener listener;
    private volatile boolean running;
    private volatile boolean receiving;
    private volatile boolean transmitting;
    private volatile boolean closed;
    private volatile boolean learningOnly;
    /** VOX Papagaj mode: microphone stays open and speech edges are detected in software, independent of CTS. */
    private volatile boolean voxMonitoring;
    private volatile int voxThreshold = 500;
    private volatile int voxReleaseMs = 600;
    private long voxSilenceSinceMs;
    private volatile long voxRearmUntilMs;
    /** Papagaj mode can stay active while store-and-forward is temporarily disabled. */
    private volatile boolean repeaterEnabled = true;
    private volatile boolean speechOptimizationEnabled = true;
    private volatile boolean noiseSuppressionEnabled = false;
    private volatile int audioBufferMultiplier = 2;
    private volatile float playbackGain = 1.0f;
    private volatile boolean playbackSpeedEnabled = false;
    private volatile float playbackSpeedFactor = 1.5f;
    private Thread captureThread;
    private AudioRecord recorder;
    private final Object bufferLock = new Object();
    /** Serializes CTS-driven microphone start/stop with capture-thread teardown. */
    private final Object captureLock = new Object();
    private short[] speech = new short[SAMPLE_RATE * MAX_TALK_MS / 1000];
    private int speechLength;
    private long rxStartedAt;
    private long rxEndedAt;
    private volatile long tailCaptureUntilMs;
    private final DtmfDecoder dtmf = new DtmfDecoder();
    private StringBuilder dtmfSequence = new StringBuilder();
    private long lastDtmfAt;
    private long firstDtmfAt;
    private boolean dtmfToneActive;
    private final java.util.concurrent.atomic.AtomicBoolean forwarding = new java.util.concurrent.atomic.AtomicBoolean(false);

    public PapagajAudioEngine(Context context, Listener listener) {
        if (context == null) throw new IllegalArgumentException("Context required");
        if (listener == null) throw new IllegalArgumentException("Listener required");
        this.appContext = context.getApplicationContext();
        this.listener = listener;
    }

    public synchronized void start() throws Exception { startInternal(false); }

    /** Starts a temporary DTMF-only listener. It never records or forwards voice. */
    public synchronized void startDtmfLearning() throws Exception { startInternal(true); }

    private synchronized void startInternal(boolean dtmfOnly) throws Exception {
        if (running) return;
        learningOnly = dtmfOnly;
        closed = false;
        running = true;
        // In the legacy USB mode CTS controls microphone capture. VOX monitoring
        // is started separately after the microphone foreground service is ready.
        listener.onState("PAPAGÁJ FIGYEL – " + (voxMonitoring ? "VOX MIKROFONFIGYELÉS INDÍTÁSRA VÁR" : "CTS VÉTELRE VÁR"));
    }

    /** Starts continuous microphone monitoring for VOX-only Papagaj mode. */
    public void startVoxMonitoring() throws Exception {
        if (!running || learningOnly || voxMonitoring) return;
        voxMonitoring = true;
        receiving = false;
        synchronized (captureLock) { startCaptureLocked(); }
        listener.onState("PAPAGÁJ VOX – FOLYAMATOS MIKROFONFIGYELÉS");
    }

    public void setVoxThreshold(int value) { voxThreshold = Math.max(100, Math.min(3000, value)); }
    public void setVoxReleaseMs(int value) { voxReleaseMs = Math.max(200, Math.min(2000, value)); }

    /** Release the radio pilot and suppress its acoustic/RF tail before VOX can re-arm. */
    private void requestPttRelease() {
        if (voxMonitoring) {
            voxRearmUntilMs = android.os.SystemClock.elapsedRealtime() + VOX_REARM_GUARD_MS;
            receiving = false;
            voxSilenceSinceMs = 0L;
            synchronized (bufferLock) {
                Arrays.fill(speech, (short) 0);
                speechLength = 0;
            }
        }
        listener.onPttRequest(false);
    }

    private void startCaptureLocked() throws Exception {
        if (!running || (captureThread != null && captureThread.isAlive())) return;
        if (appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            throw new SecurityException("A mikrofonengedély nincs megadva.");
        }
        int min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) throw new IllegalStateException("AudioRecord buffer size unavailable: " + min);
        int bufferBytes = Math.max(min * audioBufferMultiplier, FRAME_SAMPLES * 2 * 8);
        AudioRecord next = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferBytes);
        if (next.getState() != AudioRecord.STATE_INITIALIZED) {
            next.release();
            throw new IllegalStateException("AudioRecord initialization failed");
        }
        next.startRecording();
        if (next.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
            try { next.stop(); } catch (Exception ignored) {}
            next.release();
            throw new IllegalStateException("Microphone did not enter recording state");
        }
        recorder = next;
        captureThread = new Thread(() -> captureLoop(next), "OG-Papagaj-AudioRecord");
        captureThread.start();
        listener.onState(voxMonitoring ? "PAPAGÁJ VOX – MIKROFON AKTÍV" : "CTS VÉTEL – MIKROFON AKTÍV");
    }

    /** Called only from the debounced CTS state transition. */
    public void setReceive(boolean active) {
        if (!running || transmitting || voxMonitoring) return;
        if (active && !receiving) {
            synchronized (bufferLock) {
                Arrays.fill(speech, (short) 0);
                speechLength = 0;
                forwarding.set(false);
                dtmfSequence.setLength(0);
                firstDtmfAt = 0L;
                dtmfToneActive = false;
                tailCaptureUntilMs = 0L;
                dtmf.reset();
                rxStartedAt = android.os.SystemClock.elapsedRealtime();
                receiving = true;
            }
            try {
                synchronized (captureLock) { startCaptureLocked(); }
            } catch (Exception e) {
                receiving = false;
                listener.onError("Mikrofon indítási hiba CTS-vételnél: " + e.getMessage());
                return;
            }
            listener.onState("VÉTEL / FELVÉTEL");
        } else if (!active && receiving) {
            receiving = false;
            rxEndedAt = android.os.SystemClock.elapsedRealtime();
            tailCaptureUntilMs = rxEndedAt + TAIL_MS;
            if (!learningOnly && repeaterEnabled && forwarding.compareAndSet(false, true)) {
                Thread t = new Thread(() -> finishAndForward(false), "OG-Papagaj-Forward");
                t.start();
            }
        }
    }

    private void captureLoop(AudioRecord activeRecorder) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        short[] frame = new short[FRAME_SAMPLES];
        Dsp dsp = new Dsp();
        // Hold at most two undecided 20 ms frames. If the detector confirms a
        // real DTMF tone on the third consecutive window, discard the held
        // frames and the tone instead of retransmitting the control code.
        java.util.ArrayDeque<short[]> pendingDtmfFrames = new java.util.ArrayDeque<>();
        try {
            while (running) {
                synchronized (captureLock) {
                    if (!voxMonitoring && !receiving && android.os.SystemClock.elapsedRealtime() > tailCaptureUntilMs) break;
                }
                int n = activeRecorder.read(frame, 0, frame.length, AudioRecord.READ_BLOCKING);
                if (n < 0) {
                    if (!running || (!voxMonitoring && !receiving
                            && android.os.SystemClock.elapsedRealtime() > tailCaptureUntilMs)) break;
                    throw new IllegalStateException("AudioRecord.read: " + n);
                }
                if (n == 0) continue;
                long now = android.os.SystemClock.elapsedRealtime();
                if (transmitting) continue;
                if (voxMonitoring && !learningOnly) {
                    processVoxFrame(dsp, frame, n, now);
                    continue;
                }
                if ((!receiving && now > tailCaptureUntilMs) || transmitting) continue;
                if (learningOnly) {
                    detectDtmf(frame, n, now);
                    continue;
                }
                // DTMF remains active whenever Papagaj mode is active, even if
                // store-and-forward is paused. This allows a radio command to resume it.
                boolean dtmfFrame = detectDtmf(frame, n, now);
                if (!repeaterEnabled) {
                    pendingDtmfFrames.clear();
                    continue;
                }
                if (now - rxStartedAt >= MAX_TALK_MS) {
                    // Preserve undecided frames before enforcing the 75 s TOT.
                    while (!pendingDtmfFrames.isEmpty()) {
                        short[] pending = pendingDtmfFrames.removeFirst();
                        appendSpeechFrame(dsp, pending, pending.length);
                    }
                    receiving = false;
                    tailCaptureUntilMs = now + TAIL_MS;
                    if (forwarding.compareAndSet(false, true))
                        new Thread(() -> finishAndForward(true), "OG-Papagaj-TOT").start();
                    continue;
                }
                if (dtmfFrame) {
                    // Confirmed DTMF control tones and their short release are
                    // intentionally not included in the repeated speech.
                    pendingDtmfFrames.clear();
                    continue;
                }
                if (dtmf.hasCandidate()) {
                    // Delay only the undecided detector window(s), not the
                    // live radio path. A non-DTMF result flushes them unchanged.
                    pendingDtmfFrames.addLast(Arrays.copyOf(frame, n));
                    continue;
                }
                while (!pendingDtmfFrames.isEmpty()) {
                    short[] pending = pendingDtmfFrames.removeFirst();
                    appendSpeechFrame(dsp, pending, pending.length);
                }
                appendSpeechFrame(dsp, frame, n);
            }
            // If reception ends while a possible tone never reaches the
            // confirmation threshold, preserve those samples as ordinary speech.
            while (!pendingDtmfFrames.isEmpty()) {
                short[] pending = pendingDtmfFrames.removeFirst();
                appendSpeechFrame(dsp, pending, pending.length);
            }
        } catch (Exception e) {
            if (running && (voxMonitoring || receiving || android.os.SystemClock.elapsedRealtime() <= tailCaptureUntilMs))
                listener.onError("Hangrögzítési hiba: " + e.getMessage());
        } finally {
            synchronized (captureLock) {
                if (recorder == activeRecorder) recorder = null;
                try { if (activeRecorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) activeRecorder.stop(); } catch (Exception ignored) {}
                try { activeRecorder.release(); } catch (Exception ignored) {}
                if (captureThread == Thread.currentThread()) captureThread = null;
                if (running && receiving) {
                    // CTS may have returned to RX during the old recorder's final
                    // read. Re-open capture rather than leaving RX without a reader.
                    try { startCaptureLocked(); }
                    catch (Exception restartError) {
                        receiving = false;
                        listener.onError("Mikrofon újraindítási hiba CTS-vételnél: " + restartError.getMessage());
                    }
                } else if (running && !voxMonitoring) {
                    listener.onState("PAPAGÁJ FIGYEL – CTS VÉTELRE VÁR (MIKROFON LEZÁRVA)");
                }
            }
        }
    }

    private void processVoxFrame(Dsp dsp, short[] frame, int count, long now) {
        if (!running || transmitting || forwarding.get()) return;
        // Do not let the 5 kHz VOX hold tone (or its immediate tail) trigger itself.
        if (now < voxRearmUntilMs) return;
        if (isVoxHoldPilotFrame(frame, count)) {
            processVoxSilenceFrame(now);
            return;
        }
        boolean dtmfFrame = detectDtmf(frame, count, now);
        if (!repeaterEnabled) return; // Keep DTMF command reception alive while forwarding is paused.
        if (dtmfFrame) {
            // Do not let a DTMF command trigger or contaminate a VOX recording.
            if (receiving) voxSilenceSinceMs = now;
            return;
        }
        double rms = calculateRms(frame, count);
        boolean voice = rms >= voxThreshold;
        if (!receiving && voice) {
            synchronized (bufferLock) {
                Arrays.fill(speech, (short) 0);
                speechLength = 0;
                rxStartedAt = now;
                voxSilenceSinceMs = 0L;
                receiving = true;
            }
            listener.onState("PAPAGÁJ VOX – BESZÉD ÉRZÉKELVE");
        }
        if (!receiving) return;
        if (now - rxStartedAt >= MAX_TALK_MS) {
            receiving = false;
            if (forwarding.compareAndSet(false, true))
                new Thread(() -> finishAndForward(true), "OG-Papagaj-VOX-TOT").start();
            return;
        }
        if (voice) {
            voxSilenceSinceMs = 0L;
            appendSpeechFrame(dsp, frame, count);
        } else {
            if (voxSilenceSinceMs == 0L) voxSilenceSinceMs = now;
            // Keep short pauses in the message, but stop appending once the
            // configured silence interval expires.
            if (now - voxSilenceSinceMs >= voxReleaseMs) {
                receiving = false;
                voxSilenceSinceMs = 0L;
                if (forwarding.compareAndSet(false, true))
                    new Thread(() -> finishAndForward(false), "OG-Papagaj-VOX-Forward").start();
            } else {
                appendSpeechFrame(dsp, frame, count);
            }
        }
    }

    /**
     * Detects the narrow-band pilot generated by VoxHoldToneEngine.
     * A 20 ms frame contains 100 cycles at 5 kHz when sampled at 16 kHz.
     * A small frequency scan tolerates codec/radio-path drift without rejecting
     * ordinary speech, whose energy is not concentrated in a single 5 kHz bin.
     */
    private boolean isVoxHoldPilotFrame(short[] samples, int count) {
        if (samples == null || count < FRAME_SAMPLES) return false;
        double totalEnergy = 0.0;
        for (int i = 0; i < count; i++) {
            double sample = samples[i];
            totalEnergy += sample * sample;
        }
        if (totalEnergy < count * 64.0 * 64.0) return false;

        for (int frequency = VOX_PILOT_SCAN_MIN_HZ;
             frequency <= VOX_PILOT_SCAN_MAX_HZ;
             frequency += VOX_PILOT_SCAN_STEP_HZ) {
            double angle = 2.0 * Math.PI * frequency / SAMPLE_RATE;
            double cosStep = Math.cos(angle);
            double sinStep = Math.sin(angle);
            double phaseCos = 1.0;
            double phaseSin = 0.0;
            double real = 0.0;
            double imaginary = 0.0;
            for (int i = 0; i < count; i++) {
                double sample = samples[i];
                real += sample * phaseCos;
                imaginary += sample * phaseSin;
                double nextCos = phaseCos * cosStep - phaseSin * sinStep;
                phaseSin = phaseSin * cosStep + phaseCos * sinStep;
                phaseCos = nextCos;
            }
            // Projection energy of a sinusoid divided by total frame energy.
            double pilotFraction = 2.0 * (real * real + imaginary * imaginary) / (count * totalEnergy);
            if (pilotFraction >= VOX_PILOT_MIN_POWER_FRACTION) return true;
        }
        return false;
    }

    /** Treat the pilot as silence, never as voice or captured repeater audio. */
    private void processVoxSilenceFrame(long now) {
        if (!receiving) return;
        if (voxSilenceSinceMs == 0L) voxSilenceSinceMs = now;
        if (now - voxSilenceSinceMs >= voxReleaseMs) {
            receiving = false;
            voxSilenceSinceMs = 0L;
            if (forwarding.compareAndSet(false, true)) {
                Thread t = new Thread(() -> finishAndForward(false), "OG-Papagaj-VOX-Silence");
                t.start();
            }
        }
    }

    private static double calculateRms(short[] samples, int count) {
        if (samples == null || count <= 0) return 0.0;
        double sum = 0.0;
        for (int i = 0; i < count; i++) { double v = samples[i]; sum += v * v; }
        return Math.sqrt(sum / count);
    }

    private void appendSpeechFrame(Dsp dsp, short[] samples, int count) {
        short[] processed = speechOptimizationEnabled
                ? dsp.process(samples, count, noiseSuppressionEnabled)
                : Arrays.copyOf(samples, count);
        synchronized (bufferLock) {
            int copy = Math.min(count, speech.length - speechLength);
            if (copy > 0) {
                System.arraycopy(processed, 0, speech, speechLength, copy);
                speechLength += copy;
            }
        }
    }

    private boolean detectDtmf(short[] samples, int count, long now) {
        char digit = dtmf.detect(samples, count);
        if (digit != 0) {
            if (!dtmfToneActive && dtmfSequence.length() < 2) {
                if (dtmfSequence.length() == 0) firstDtmfAt = now;
                dtmfSequence.append(digit);
            }
            dtmfToneActive = true;
            lastDtmfAt = now;
        } else if (dtmfToneActive && now - lastDtmfAt > 50) {
            dtmfToneActive = false;
        }

        // A command is ALWAYS exactly two DTMF symbols. A single symbol must
        // never be dispatched as a command or complete radio-code learning.
        // Keep listening for the second symbol, but discard an incomplete pair
        // after a bounded inter-digit wait so unrelated later tones cannot join it.
        if (dtmfSequence.length() == 1 && !dtmfToneActive && now - firstDtmfAt > 3000) {
            dtmfSequence.setLength(0);
            firstDtmfAt = 0L;
        }
        if (dtmfSequence.length() == 2 && !dtmfToneActive && now - lastDtmfAt > 220) {
            String digits = dtmfSequence.toString();
            dtmfSequence.setLength(0);
            firstDtmfAt = 0;
            listener.onDtmf(digits);
        }
        return digit != 0 || dtmfToneActive;
    }

    private void finishAndForward(boolean totReached) {
        try {
            // VOX mode has already applied its user-selected silence tail; do not
            // add a second fixed delay. Keep the legacy CTS tail unchanged.
            if (!voxMonitoring) Thread.sleep(TAIL_MS);
            final short[] copy;
            synchronized (bufferLock) {
                copy = Arrays.copyOf(speech, speechLength);
            }
            if (copy.length == 0 || isEffectivelySilent(copy) || !repeaterEnabled) {
                listener.onState(repeaterEnabled ? "ÜRES / NÉMA VÉTEL KISZŰRVE – KÉSZENLÉT" : "ÁTJÁTSZÁS SZÜNETELTETVE – DTMF FIGYELÉS AKTÍV");
                return;
            }
            transmitting = true;
            listener.onState(totReached ? "75 S VÉGE – CSONKA ÜZENET TOVÁBBÍTÁSA" : "VISSZAJÁTSZÁS");
            if (!voxMonitoring) Thread.sleep(250L); // Preserve existing USB/CTS timing.
            if (!repeaterEnabled) return;
            // Keep the radio keyed for the complete sequence: opening Roger,
            // stored audio, queued TTS acknowledgement, closing Roger.
            listener.onPttRequest(true);
            // In VOX mode this callback starts the 5 kHz pilot. Give the radio
            // 50 ms to open its VOX before any Roger tone or stored speech.
            if (voxMonitoring) Thread.sleep(50L);
            if (repeaterEnabled) listener.onRogerRequested();
            Thread.sleep(100L);
            short[] playback = playbackSpeedEnabled ? timeStretchWsola(copy, playbackSpeedFactor) : copy;
            play(playback);
            if (playback != copy) Arrays.fill(playback, (short) 0);
            listener.onForwardedMessageComplete();
            Thread.sleep(100L);
            if (repeaterEnabled) listener.onRogerRequested();
            Thread.sleep(100L);
            requestPttRelease();
            Arrays.fill(copy, (short) 0);
            synchronized (bufferLock) {
                Arrays.fill(speech, (short) 0);
                speechLength = 0;
            }
            transmitting = false;
            forwarding.set(false);
            listener.onState("PAPAGÁJ FIGYEL – CTS VÉTELRE VÁR");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            requestPttRelease();
            listener.onError("Papagáj visszajátszás megszakítva");
        } catch (Exception e) {
            requestPttRelease();
            listener.onError("Papagáj visszajátszási hiba: " + e.getMessage());
        } finally {
            transmitting = false;
            synchronized (bufferLock) {
                Arrays.fill(speech, (short) 0);
                speechLength = 0;
            }
            forwarding.set(false);
        }
    }

    /** Reject near-silent captures so screen-off microphone/USB glitches cannot key an empty transmission. */
    private boolean isEffectivelySilent(short[] pcm) {
        if (pcm == null || pcm.length == 0) return true;
        long energy = 0L;
        int peak = 0;
        int stride = Math.max(1, pcm.length / 4000);
        int samples = 0;
        for (int i = 0; i < pcm.length; i += stride) {
            int value = pcm[i];
            int abs = Math.abs(value);
            peak = Math.max(peak, abs);
            energy += (long) value * value;
            samples++;
        }
        double rms = samples == 0 ? 0.0 : Math.sqrt((double) energy / samples);
        return peak < 180 || rms < 75.0;
    }

    /** WSOLA time stretching: changes duration while preserving the original speech pitch. */
    private short[] timeStretchWsola(short[] input, float factor) {
        if (input == null || input.length < 640 || factor <= 1.01f) return input;
        final int window = 640;       // 40 ms
        final int overlap = 320;      // 20 ms
        final int synthesisHop = window - overlap;
        final int search = 120;       // +/- 7.5 ms correlation search
        final int analysisHop = Math.max(1, Math.round(synthesisHop * factor));
        final int estimated = Math.max(window, (int) (input.length / factor) + window);
        short[] output = new short[estimated];
        System.arraycopy(input, 0, output, 0, Math.min(window, input.length));
        int outPos = synthesisHop;
        int predicted = analysisHop;
        while (outPos + window <= estimated && predicted < input.length - overlap) {
            int best = Math.max(0, Math.min(input.length - window, predicted));
            double bestScore = -Double.MAX_VALUE;
            int from = Math.max(0, best - search);
            int to = Math.min(input.length - window, best + search);
            for (int candidate = from; candidate <= to; candidate += 4) {
                double cross = 0.0, a2 = 1.0, b2 = 1.0;
                for (int j = 0; j < overlap; j += 4) {
                    double a = output[outPos + j];
                    double b = input[candidate + j];
                    cross += a * b; a2 += a * a; b2 += b * b;
                }
                double score = cross / Math.sqrt(a2 * b2);
                if (score > bestScore) { bestScore = score; best = candidate; }
            }
            for (int j = 0; j < overlap; j++) {
                float mix = j / (float) overlap;
                int value = Math.round(output[outPos + j] * (1f - mix) + input[best + j] * mix);
                output[outPos + j] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value));
            }
            System.arraycopy(input, best + overlap, output, outPos + overlap, synthesisHop);
            outPos += synthesisHop;
            predicted = best + analysisHop;
        }
        int finalLength = Math.min(outPos + overlap, estimated);
        if (finalLength <= 0) return input;
        return Arrays.copyOf(output, finalLength);
    }

    private void play(short[] pcm) throws Exception {
        int min = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(Math.max(min * audioBufferMultiplier, 8192)).build();
        try {
            track.play();
            int offset = 0;
            while (offset < pcm.length && repeaterEnabled) {
                int count = Math.min(FRAME_SAMPLES, pcm.length - offset);
                short[] chunk = new short[count];
                float gain = playbackGain;
                for (int i = 0; i < count; i++) {
                    int sample = Math.round(pcm[offset + i] * gain);
                    chunk[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sample));
                }
                int wrote = track.write(chunk, 0, count, AudioTrack.WRITE_BLOCKING);
                if (wrote < 0) throw new IllegalStateException("AudioTrack.write: " + wrote);
                offset += wrote;
            }
            long waitUntil = android.os.SystemClock.elapsedRealtime() + 80L;
            while (track.getPlaybackHeadPosition() < pcm.length && android.os.SystemClock.elapsedRealtime() < waitUntil + pcm.length * 1000L / SAMPLE_RATE) Thread.sleep(10L);
        } finally {
            try { track.stop(); } catch (Exception ignored) {}
            track.release();
        }
    }

    /** Sends a short TTS acknowledgement while the store-and-forward function is paused. */
    public void transmitStandaloneFeedback(Runnable feedback) {
        if (feedback == null || !running || repeaterEnabled || transmitting) return;
        Thread tx = new Thread(() -> {
            if (!running || repeaterEnabled || transmitting) return;
            transmitting = true;
            try {
                listener.onPttRequest(true);
                listener.onRogerRequested();
                Thread.sleep(100L);
                feedback.run();
                Thread.sleep(100L);
                listener.onRogerRequested();
                Thread.sleep(100L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                listener.onError("Papagáj TTS-visszajelzés hiba: " + ex.getMessage());
            } finally {
                requestPttRelease();
                transmitting = false;
                if (running) listener.onState("ÁTJÁTSZÁS SZÜNETELTETVE – DTMF FIGYELÉS AKTÍV");
            }
        }, "OG-Papagaj-Standalone-TTS");
        tx.start();
    }


    public boolean isTransmitting() { return transmitting; }
    public void setSpeechOptimizationEnabled(boolean enabled) { speechOptimizationEnabled = enabled; }
    public void setNoiseSuppressionEnabled(boolean enabled) { noiseSuppressionEnabled = enabled; }
    public void setAudioBufferMultiplier(int multiplier) { audioBufferMultiplier = Math.max(1, Math.min(4, multiplier)); }
    public void setPlaybackGain(float gain) { playbackGain = Math.max(0.5f, Math.min(1.5f, gain)); }
    public void setPlaybackSpeed(boolean enabled, float factor) {
        playbackSpeedFactor = factor >= 1.65f ? 1.8f : 1.5f;
        playbackSpeedEnabled = enabled;
    }

    /** Pause/resume only the repeater. AudioRecord and DTMF decoding remain active. */
    public void setRepeaterEnabled(boolean enabled) {
        repeaterEnabled = enabled;
        if (!enabled) {
            synchronized (bufferLock) {
                Arrays.fill(speech, (short) 0);
                speechLength = 0;
            }
            if (transmitting) requestPttRelease();
            forwarding.set(false);
            transmitting = false;
            listener.onState("ÁTJÁTSZÁS SZÜNETELTETVE – DTMF FIGYELÉS AKTÍV");
        } else if (running) {
            synchronized (bufferLock) {
                Arrays.fill(speech, (short) 0);
                speechLength = 0;
                if (receiving) rxStartedAt = android.os.SystemClock.elapsedRealtime();
            }
            listener.onState("PAPAGÁJ FIGYEL – CTS VÉTELRE VÁR");
        }
    }

    public boolean isRepeaterEnabled() { return repeaterEnabled; }
    public boolean isRunning() { return running; }

    public synchronized void stop() {
        running = false; receiving = false; voxMonitoring = false;
        Thread thread;
        synchronized (captureLock) {
            thread = captureThread;
            if (recorder != null) {
                try { recorder.stop(); } catch (Exception ignored) {}
                try { recorder.release(); } catch (Exception ignored) {}
                recorder = null;
            }
        }
        if (thread != null && thread != Thread.currentThread()) {
            try { thread.join(500L); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        captureThread = null;
        synchronized (bufferLock) { Arrays.fill(speech, (short) 0); speechLength = 0; }
        requestPttRelease();
        listener.onState("PAPAGÁJ KIKAPCSOLVA");
    }

    private static final class Dsp {
        private static final double HP_ALPHA = 0.906; // 250 Hz at 16 kHz
        private static final double LP_ALPHA = 0.263; // 3.4 kHz at 16 kHz
        private static final double TARGET_RMS = 8500.0;
        private static final double MAX_AGC_GAIN = 6.0;
        private static final double LIMITER_CEILING = 28500.0;
        private static final int LOOKAHEAD_SAMPLES = 80; // 5 ms

        private double hpX, hpY, lpY;
        private double envelope = 700.0;
        private double gain = 1.0;
        private double noiseFloor = 90.0;
        private final double[] limiterDelay = new double[LOOKAHEAD_SAMPLES];
        private int limiterPosition;
        private double limiterGain = 1.0;

        short[] process(short[] input, int count, boolean noiseSuppressionEnabled) {
            short[] out = new short[count];
            if (count <= 0) return out;

            double[] filtered = new double[count];
            double sumSquares = 0.0;
            for (int i = 0; i < count; i++) {
                double x = input[i];
                double hp = HP_ALPHA * (hpY + x - hpX);
                hpX = x;
                hpY = hp;
                lpY += (1.0 - LP_ALPHA) * (hp - lpY);
                filtered[i] = lpY;
                sumSquares += lpY * lpY;
            }

            // Smooth RMS envelope, then move the gain in dB-like multiplicative
            // steps. Fast enough for quiet syllables, slow enough to avoid pumping.
            double rms = Math.sqrt(sumSquares / count);
            double envCoeff = rms > envelope ? 0.32 : 0.055;
            envelope += envCoeff * (rms - envelope);
            if (rms < noiseFloor * 1.8) noiseFloor = noiseFloor * 0.995 + rms * 0.005;
            else noiseFloor = noiseFloor * 0.999 + rms * 0.001;

            double wantedGain = TARGET_RMS / Math.max(180.0, envelope);
            wantedGain = Math.max(0.65, Math.min(MAX_AGC_GAIN, wantedGain));
            double gainCoeff = wantedGain > gain ? 0.22 : 0.045;
            gain += gainCoeff * (wantedGain - gain);

            // Optional soft expander only well below the learned noise floor;
            // it never participates in VOX detection (which uses raw PCM).
            double gate = 1.0;
            if (noiseSuppressionEnabled) {
                double threshold = Math.max(70.0, noiseFloor * 1.35);
                if (envelope < threshold) {
                    double ratio = Math.max(0.28, envelope / threshold);
                    gate = 0.28 + 0.72 * ratio * ratio;
                }
            }

            for (int i = 0; i < count; i++) filtered[i] *= gain * gate;

            // 5 ms look-ahead peak limiter. The short delay lets it reduce gain
            // before a transient reaches the output instead of hard-clipping it.
            for (int i = 0; i < count; i++) {
                // The ring contains the delayed sample and the following samples;
                // include the incoming sample to anticipate the next peak.
                double futurePeak = Math.max(1.0, Math.abs(filtered[i]));
                for (int j = 0; j < LOOKAHEAD_SAMPLES; j++)
                    futurePeak = Math.max(futurePeak, Math.abs(limiterDelay[j]));
                double wantedLimiterGain = Math.min(1.0, LIMITER_CEILING / futurePeak);
                if (wantedLimiterGain < limiterGain) limiterGain = wantedLimiterGain;
                else limiterGain += 0.08 * (wantedLimiterGain - limiterGain);

                double delayed = limiterDelay[limiterPosition];
                limiterDelay[limiterPosition] = filtered[i];
                limiterPosition = (limiterPosition + 1) % LOOKAHEAD_SAMPLES;
                double value = delayed * limiterGain;
                out[i] = (short) Math.max(-32768.0, Math.min(32767.0, Math.round(value)));
            }
            return out;
        }
    }

    /** Goertzel detector for all 16 standard DTMF symbols. */
    private static final class DtmfDecoder {
        private static final int[] ROW = {697, 770, 852, 941};
        private static final int[] COL = {1209, 1336, 1477, 1633};
        private static final char[][] KEYS = {{'1','2','3','A'},{'4','5','6','B'},{'7','8','9','C'},{'*','0','#','D'}};
        private final short[] window = new short[320];
        private int used;
        private char candidate;
        private int candidateWindows;

        char detect(short[] in, int n) {
            int offset = 0;
            while (offset < n) {
                int take = Math.min(n - offset, window.length - used);
                System.arraycopy(in, offset, window, used, take);
                used += take;
                offset += take;
                if (used < window.length) continue;
                used = 0;
                char found = classify(window);
                if (found == 0) {
                    candidate = 0;
                    candidateWindows = 0;
                    continue;
                }
                if (found == candidate) candidateWindows++;
                else { candidate = found; candidateWindows = 1; }
                // Confirm only after three consecutive matching 20 ms windows.
                // Keep reporting the tone while it remains present so the capture
                // path can exclude the complete DTMF burst, not just its onset.
                if (candidateWindows >= 3) return found;
            }
            return 0;
        }

        boolean hasCandidate() { return candidate != 0 && candidateWindows > 0 && candidateWindows < 3; }

        private static char classify(short[] x) {
            double[] rowPower = powers(x, ROW);
            double[] colPower = powers(x, COL);
            int r = maxIndex(rowPower), c = maxIndex(colPower);
            double rp = rowPower[r], cp = colPower[c];
            double r2 = second(rowPower, r), c2 = second(colPower, c);
            double total = 0.0;
            for (short sample : x) total += (double) sample * sample;
            if (rp < 1.0e8 || cp < 1.0e8) return 0;
            if (rp < r2 * 6.3 || cp < c2 * 6.3) return 0;
            if (rp + cp < total * 0.20) return 0;
            double twist = rp / Math.max(1.0, cp);
            if (twist < 0.16 || twist > 6.3) return 0;
            return KEYS[r][c];
        }

        private static double[] powers(short[] x, int[] frequencies) {
            double[] p = new double[frequencies.length];
            for (int j = 0; j < frequencies.length; j++) {
                double coeff = 2.0 * Math.cos(2.0 * Math.PI * frequencies[j] / SAMPLE_RATE);
                double s0, s1 = 0.0, s2 = 0.0;
                for (int i = 0; i < x.length; i++) {
                    double hann = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / (x.length - 1));
                    double sample = x[i] * hann;
                    s0 = sample + coeff * s1 - s2;
                    s2 = s1; s1 = s0;
                }
                p[j] = s1 * s1 + s2 * s2 - coeff * s1 * s2;
            }
            return p;
        }

        private static int maxIndex(double[] a) {
            int m = 0;
            for (int i = 1; i < a.length; i++) if (a[i] > a[m]) m = i;
            return m;
        }
        private static double second(double[] a, int max) {
            double v = 0.0;
            for (int i = 0; i < a.length; i++) if (i != max && a[i] > v) v = a[i];
            return v;
        }
        void reset() {
            used = 0; candidate = 0; candidateWindows = 0;
            Arrays.fill(window, (short) 0);
        }
    }
}
