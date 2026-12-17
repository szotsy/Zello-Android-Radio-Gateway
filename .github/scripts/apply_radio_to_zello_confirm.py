from pathlib import Path
import sys

p = Path(sys.argv[1]) / "app/src/main/java/com/videotourzala/zellogateway/MainActivity.java"
s = p.read_text(encoding="utf-8")

def once(old, new, label):
    global s
    n = s.count(old)
    if n != 1:
        raise SystemExit(f"{label}: expected exactly one anchor, found {n}")
    s = s.replace(old, new, 1)

once('''                receiveDetected = nextReceive;''',
'''                boolean wasReceiving = receiveDetected;
                receiveDetected = nextReceive;''', 'capture previous CTS RX state')

once('''                    if (zelloEchoMessageActive) prepareEchoRadioTransmit("CTS RX vége: Echo visszajátszás előkulcsolása");''',
'''                    // Only a real radio RX active-to-idle edge triggers the RF confirmation.
                    if (wasReceiving && !nextReceive && radioToZelloConfirmEnabled && isUartModeActive()
                            && !papagajModeActive && !papagajDtmfLearning
                            && !isVoxHoldEnabled() && !scheduledStandbyActive) {
                        handler.postDelayed(this::playRadioToZelloConfirmation, 180L);
                    }
                    if (zelloEchoMessageActive) prepareEchoRadioTransmit("CTS RX vége: Echo visszajátszás előkulcsolása");''',
'radio RX release confirmation trigger')

once('    private LinearLayout rogerCardView;\n',
'''    private LinearLayout rogerCardView;
    private LinearLayout radioToZelloConfirmCardView;
    private TextView radioToZelloConfirmBadge;
    private boolean radioToZelloConfirmEnabled = false;
    private int radioToZelloConfirmTone = 1;
''', 'UI and preference fields')

once('        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));\n',
'''        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));
        radioToZelloConfirmEnabled = gatewayPrefs.getBoolean("radio_to_zello_confirm_enabled", false);
        radioToZelloConfirmTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("radio_to_zello_confirm_tone", 1)));
''', 'preference loading')

once('''        // Adapter identity and Roger control are aligned to the same full-width centerline.
        rogerCardView = uiCompactCard(panel, orange, tr("ROGER HANG"));
        // Adapter chipset identity remains available in diagnostics, not on the user-facing home screen.
        adapterBadge.setContentDescription(tr("USB-adapter állapota"));
        rogerBadge.setTextSize(13);
        rogerBadge.setTextColor(Color.WHITE);
        // Re-apply the real ON/OFF state after generic card styling. The generic
        // orange badge style must never override the Roger green/red state.
        updateRogerBadge();
        rogerCardView.addView(rogerBadge, new LinearLayout.LayoutParams(-1, dp(44)));
        secondaryColumn.addView(rogerCardView, uiCardLp(0));
        refreshModeDependentUi();''',
'''        // Roger and radio-to-Zello confirmation share one compact two-button row.
        LinearLayout feedbackRow = new LinearLayout(this);
        feedbackRow.setOrientation(LinearLayout.HORIZONTAL);
        feedbackRow.setGravity(Gravity.CENTER_VERTICAL);
        feedbackRow.setClipChildren(false);
        feedbackRow.setClipToPadding(false);

        rogerCardView = uiCompactCard(panel, orange, tr("ROGER HANG"));
        adapterBadge.setContentDescription(tr("USB-adapter állapota"));
        rogerBadge.setTextSize(13);
        rogerBadge.setTextColor(Color.WHITE);
        updateRogerBadge();
        rogerBadge.setOnClickListener(v -> showRogerDialog());
        rogerCardView.addView(rogerBadge, new LinearLayout.LayoutParams(-1, dp(44)));
        LinearLayout.LayoutParams rogerHalfLp = new LinearLayout.LayoutParams(0, -2, 1f);
        rogerHalfLp.rightMargin = dp(4);
        feedbackRow.addView(rogerCardView, rogerHalfLp);

        radioToZelloConfirmCardView = uiCompactCard(panel, orange, tr("ADÁSVÉGI VISSZAJELZÉS"));
        radioToZelloConfirmBadge = new TextView(this);
        radioToZelloConfirmBadge.setGravity(Gravity.CENTER);
        radioToZelloConfirmBadge.setTextSize(12);
        radioToZelloConfirmBadge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        radioToZelloConfirmBadge.setPadding(dp(5), dp(6), dp(5), dp(6));
        radioToZelloConfirmBadge.setOnClickListener(v -> showRadioToZelloConfirmDialog());
        radioToZelloConfirmCardView.addView(radioToZelloConfirmBadge, new LinearLayout.LayoutParams(-1, dp(44)));
        LinearLayout.LayoutParams confirmHalfLp = new LinearLayout.LayoutParams(0, -2, 1f);
        confirmHalfLp.leftMargin = dp(4);
        feedbackRow.addView(radioToZelloConfirmCardView, confirmHalfLp);
        secondaryColumn.addView(feedbackRow, uiCardLp(0));
        updateRadioToZelloConfirmBadge();
        refreshModeDependentUi();''', 'home two-button row')

once('''        if (rogerBadge != null) {
            rogerBadge.setEnabled(allowRoger);
            updateRogerBadge();
        }

    }''',
'''        if (rogerBadge != null) {
            rogerBadge.setEnabled(allowRoger);
            updateRogerBadge();
        }
        if (radioToZelloConfirmCardView != null) {
            boolean showConfirm = !papagajModeActive && !isVoxHoldEnabled();
            radioToZelloConfirmCardView.setVisibility(showConfirm ? View.VISIBLE : View.GONE);
            updateRadioToZelloConfirmBadge();
        }

    }''', 'mode visibility')

once('''    private void showRogerDialog() {''',
'''    private void updateRadioToZelloConfirmBadge() {
        if (radioToZelloConfirmBadge == null) return;
        radioToZelloConfirmBadge.setText(radioToZelloConfirmEnabled
                ? tr("VISSZAJELZÉS BE") : tr("VISSZAJELZÉS KI"));
        radioToZelloConfirmBadge.setTextColor(radioToZelloConfirmEnabled
                ? Color.rgb(150, 255, 170) : Color.rgb(255, 145, 145));
        radioToZelloConfirmBadge.setBackground(adapterBadgeBackground(
                radioToZelloConfirmEnabled ? Color.rgb(24, 66, 40) : Color.rgb(67, 25, 28),
                radioToZelloConfirmEnabled ? Color.rgb(55, 165, 95) : Color.rgb(190, 65, 65), dp(10), dp(1)));
    }

    private void showRadioToZelloConfirmDialog() {
        if (!isUartModeActive() || papagajModeActive) return;
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(12), dp(18), dp(8));
        CheckBox enabled = new CheckBox(this);
        enabled.setText(tr("Adásvégi visszajelzés BE"));
        enabled.setTextColor(Color.WHITE);
        enabled.setButtonTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{Color.rgb(65, 190, 105), Color.rgb(180, 180, 180)}));
        enabled.setChecked(radioToZelloConfirmEnabled);
        panel.addView(enabled);
        TextView hint = new TextView(this);
        hint.setText(tr("A rádiós PTT elengedése után a kapu lejátszik egy hangot. Ez a beállítás független a normál Roger hangtól."));
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(12);
        panel.addView(hint);
        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(RadioGroup.VERTICAL);
        RadioButton[] radios = new RadioButton[ROGER_TONE_NAMES.length];
        for (int i = 0; i < radios.length; i++) {
            radios[i] = new RadioButton(this);
            radios[i].setText(tr(ROGER_TONE_NAMES[i]));
            radios[i].setTextColor(Color.WHITE);
            radios[i].setId(2000 + i);
            radios[i].setButtonTintList(ColorStateList.valueOf(Color.rgb(255, 130, 35)));
            radios[i].setOnClickListener(v -> playRadioToZelloConfirmPreview(
                    choices.indexOfChild((View) v)));
            choices.addView(radios[i]);
        }
        radios[radioToZelloConfirmTone].setChecked(true);
        panel.addView(choices);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Adásvégi visszajelzés"))
                .setView(panel)
                .setPositiveButton(tr("Mentés"), (d, w) -> {
                    radioToZelloConfirmEnabled = enabled.isChecked();
                    for (int i = 0; i < radios.length; i++) if (radios[i].isChecked()) radioToZelloConfirmTone = i;
                    gatewayPrefs.edit()
                            .putBoolean("radio_to_zello_confirm_enabled", radioToZelloConfirmEnabled)
                            .putInt("radio_to_zello_confirm_tone", radioToZelloConfirmTone).apply();
                    updateRadioToZelloConfirmBadge();
                    logDiagnostic("RÁDIÓ→ZELLO", "Adásvégi visszajelzés "
                            + (radioToZelloConfirmEnabled ? "BE" : "KI") + "; hang: "
                            + ROGER_TONE_NAMES[radioToZelloConfirmTone]);
                })
                .setNegativeButton(tr("Mégse"), null).create();
        dialog.setOnShowListener(d -> styleDialogButtons(dialog));
        dialog.show();
    }

    private void playRadioToZelloConfirmPreview(int toneIndex) {
        final short[] pcm;
        try { pcm = loadRogerPcm(toneIndex); }
        catch (Exception e) { logDiagnostic("RÁDIÓ→ZELLO", "Előhallgatás betöltési hiba: " + e.getMessage()); return; }
        new Thread(() -> {
            AudioTrack track = null;
            try {
                AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                AudioFormat format = new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                int min = AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(Math.max(min, pcm.length * 2)).build();
                track.write(pcm, 0, pcm.length);
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                playbackPttActive = true;
                setRtsFromPlayback(true, "Rádiós vétel vége – visszajelző trilla adása");
                track.setVolume(1f); track.play();
                Thread.sleep(pcm.length * 1000L / ROGER_SAMPLE_RATE + 40L);
            } catch (Exception e) { logDiagnostic("RÁDIÓ→ZELLO", "Előhallgatási hiba: " + e.getMessage()); }
            finally {
                if (track != null) { try { track.stop(); } catch (Exception ignored) {} try { track.release(); } catch (Exception ignored) {} }
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
            }
        }, "OG-Radio-Zello-Confirm-Preview").start();
    }

    private void showRogerDialog() {''', 'confirmation button dialog and tone preview')

once('''                } else {
                    if (zelloPttDown) sendZelloPtt(false);
                    // Echo announces its incoming message before audio playback starts.
                    if (zelloEchoMessageActive) prepareEchoRadioTransmit("CTS RX vége: Echo visszajátszás előkulcsolása");
                }''',
'''                } else {
                    if (zelloPttDown) sendZelloPtt(false);
                    // The handheld radio finished transmitting into the gateway.
                    // Key the gateway radio and send the selected confirmation trill back over RF.
                    if (radioToZelloConfirmEnabled && !papagajModeActive && !papagajDtmfLearning
                            && !isVoxHoldEnabled() && !scheduledStandbyActive) {
                        handler.postDelayed(this::playRadioToZelloConfirmation, 180L);
                    }
                    if (zelloEchoMessageActive) prepareEchoRadioTransmit("CTS RX vége: Echo visszajátszás előkulcsolása");
                }''', 'radio RX release confirmation trigger')
once('''                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.setVolume(1f); track.play();''',
'''                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                playbackPttActive = true;
                setRtsFromPlayback(true, "Adásvégi visszajelző trilla adása");
                track.setVolume(1f); track.play();''', 'assert PTT for actual confirmation')

once('''                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                playbackPttActive = true;
                setRtsFromPlayback(true, "Rádiós vétel vége – visszajelző trilla adása");
                track.setVolume(1f); track.play();''',
'''                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.setVolume(1f); track.play();''', 'keep preview from keying radio')

once('    private void releaseZelloPttIfNeeded() {',
'''    private void playRadioToZelloConfirmation() {
        if (!radioToZelloConfirmEnabled || !isUartModeActive() || papagajModeActive
                || scheduledStandbyActive || rogerTonePlaying) return;
        final short[] pcm;
        try { pcm = loadRogerPcm(radioToZelloConfirmTone); }
        catch (Exception e) { logDiagnostic("RÁDIÓ→ZELLO", "Visszajelző hang betöltési hiba: " + e.getMessage()); return; }
        rogerTonePlaying = true;
        new Thread(() -> {
            AudioTrack track = null;
            try {
                AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                AudioFormat format = new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                int min = AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(Math.max(min, pcm.length * 2)).build();
                track.write(pcm, 0, pcm.length);
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.setVolume(1f); track.play();
                Thread.sleep(pcm.length * 1000L / ROGER_SAMPLE_RATE + 40L);
            } catch (Exception e) { logDiagnostic("RÁDIÓ→ZELLO", "Visszajelző hang lejátszási hiba: " + e.getMessage()); }
            finally {
                if (track != null) { try { track.stop(); } catch (Exception ignored) {} try { track.release(); } catch (Exception ignored) {} }
                handler.post(() -> {
                    rogerTonePlaying = false;
                    playbackPttActive = false;
                    setRtsFromPlayback(false, "Adásvégi visszajelző trilla befejeződött");
                    if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
                });
            }
        }, "OG-Radio-Zello-Confirm").start();
        logDiagnostic("RÁDIÓ→ZELLO", "Rádiós adás vége; visszajelző hang: " + ROGER_TONE_NAMES[radioToZelloConfirmTone]);
    }

    private void releaseZelloPttIfNeeded() {''', 'confirmation playback')

p.write_text(s, encoding="utf-8")
print("Compact side-by-side Roger and independent radio-to-Zello confirmation controls installed.")

# Trigger DEBUG workflow for the confirmation-button visibility fix.
