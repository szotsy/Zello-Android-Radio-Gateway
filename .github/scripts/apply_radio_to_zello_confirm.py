from pathlib import Path
import sys

root = Path(sys.argv[1])
path = root / "app/src/main/java/com/videotourzala/zellogateway/MainActivity.java"
source = path.read_text(encoding="utf-8")

required = [
    'private void showRogerDialog()',
    'private void sendZelloPtt(boolean down)',
    'private short[] loadRogerPcm(int toneIndex)',
    'if (down && hourlyAnnouncementActive)',
]
missing = [x for x in required if x not in source]
if missing:
    raise SystemExit("Radio-to-Zello confirmation patch stopped; missing anchors: " + repr(missing))
if 'playRadioToZelloConfirmation()' in source:
    raise SystemExit("Radio-to-Zello confirmation patch already applied; refusing duplicate.")

# Add independent preferences. The regular Roger setting remains untouched.
anchor = '    private int selectedRogerTone;\n'
insert = '''    private boolean radioToZelloConfirmEnabled = false;
    private int radioToZelloConfirmTone = 1;
'''
if anchor not in source:
    raise SystemExit("Missing Roger preference field anchor.")
source = source.replace(anchor, anchor + insert, 1)

# Load independent settings beside the existing Roger preference initialization.
anchor = '        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));'
if anchor not in source:
    raise SystemExit("Missing Roger preference initialization.")
source = source.replace(anchor, anchor + '''
        radioToZelloConfirmEnabled = gatewayPrefs.getBoolean("radio_to_zello_confirm_enabled", false);
        radioToZelloConfirmTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("radio_to_zello_confirm_tone", 1)));''', 1)

# Add a dedicated section to the existing Roger dialog, only in normal UART/Zello gateway mode.
anchor = '        panel.addView(choices);\n        AlertDialog dialog = new AlertDialog.Builder(this)'
insert = '''        panel.addView(choices);
        if (isUartModeActive() && !papagajModeActive) {
            View separator = new View(this);
            separator.setBackgroundColor(Color.rgb(75, 75, 75));
            LinearLayout.LayoutParams separatorLp = new LinearLayout.LayoutParams(-1, dp(1));
            separatorLp.topMargin = dp(10);
            separatorLp.bottomMargin = dp(8);
            panel.addView(separator, separatorLp);

            CheckBox confirmEnabled = new CheckBox(this);
            confirmEnabled.setText(tr("Rádió → Zello adásvégi visszajelzés"));
            confirmEnabled.setTextColor(Color.WHITE);
            confirmEnabled.setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{Color.rgb(65, 190, 105), Color.rgb(180, 180, 180)}));
            confirmEnabled.setChecked(radioToZelloConfirmEnabled);
            panel.addView(confirmEnabled);

            TextView confirmHint = new TextView(this);
            confirmHint.setText(tr("A rádiós PTT elengedésekor a kiválasztott hang visszajátszása. Független a normál Roger kapcsolótól."));
            confirmHint.setTextColor(Color.LTGRAY);
            confirmHint.setTextSize(12);
            panel.addView(confirmHint);

            RadioGroup confirmChoices = new RadioGroup(this);
            confirmChoices.setOrientation(RadioGroup.VERTICAL);
            RadioButton[] confirmRadios = new RadioButton[5];
            for (int i = 0; i < 5; i++) {
                confirmRadios[i] = new RadioButton(this);
                confirmRadios[i].setText(tr(ROGER_TONE_NAMES[i]));
                confirmRadios[i].setTextColor(Color.WHITE);
                confirmRadios[i].setId(2000 + i);
                confirmRadios[i].setButtonTintList(ColorStateList.valueOf(Color.rgb(255, 130, 35)));
                confirmChoices.addView(confirmRadios[i]);
            }
            confirmRadios[radioToZelloConfirmTone].setChecked(true);
            panel.addView(confirmChoices);
            panel.setTag(new Object[]{confirmEnabled, confirmRadios});
        }
        AlertDialog dialog = new AlertDialog.Builder(this)'''
if anchor not in source:
    raise SystemExit("Missing Roger dialog UI anchor.")
source = source.replace(anchor, insert, 1)

# Persist the independent confirmation settings without changing normal Roger settings.
anchor = '''                    gatewayPrefs.edit().putBoolean("roger_enabled", rogerEnabled)
                            .putInt("roger_tone", selectedRogerTone).apply();'''
replacement = '''                    android.content.SharedPreferences.Editor editor = gatewayPrefs.edit()
                            .putBoolean("roger_enabled", rogerEnabled)
                            .putInt("roger_tone", selectedRogerTone);
                    if (panel.getTag() instanceof Object[]) {
                        Object[] confirmControls = (Object[]) panel.getTag();
                        CheckBox confirmEnabled = (CheckBox) confirmControls[0];
                        RadioButton[] confirmRadios = (RadioButton[]) confirmControls[1];
                        radioToZelloConfirmEnabled = confirmEnabled.isChecked();
                        for (int i = 0; i < confirmRadios.length; i++) {
                            if (confirmRadios[i].isChecked()) radioToZelloConfirmTone = i;
                        }
                        editor.putBoolean("radio_to_zello_confirm_enabled", radioToZelloConfirmEnabled)
                                .putInt("radio_to_zello_confirm_tone", radioToZelloConfirmTone);
                    }
                    editor.apply();'''
if anchor not in source:
    raise SystemExit("Missing Roger save anchor.")
source = source.replace(anchor, replacement, 1)

# Play only after an actual radio PTT-down cycle is released to Zello.
anchor = '''            zelloPttDown = down;
            markRadioTxActivity(down ? "CTS által indított Zello PTT kezdete" : "CTS által indított Zello PTT vége");'''
replacement = '''            boolean wasDown = zelloPttDown;
            zelloPttDown = down;
            markRadioTxActivity(down ? "CTS által indított Zello PTT kezdete" : "CTS által indított Zello PTT vége");
            if (!down && wasDown && radioToZelloConfirmEnabled && isUartModeActive()
                    && !papagajModeActive && !scheduledStandbyActive) {
                handler.postDelayed(this::playRadioToZelloConfirmation, 120L);
            }'''
if anchor not in source:
    raise SystemExit("Missing Zello PTT state transition anchor.")
source = source.replace(anchor, replacement, 1)

# Dedicated playback reuses the existing five Roger WAVs but never changes RTS/PTT.
anchor = '    private void sendZelloPtt(boolean down) {'
method = '''    private void playRadioToZelloConfirmation() {
        if (!radioToZelloConfirmEnabled || !isUartModeActive() || papagajModeActive
                || scheduledStandbyActive || rogerTonePlaying) return;
        final short[] pcm;
        try {
            pcm = loadRogerPcm(radioToZelloConfirmTone);
        } catch (Exception e) {
            logDiagnostic("RÁDIÓ→ZELLO", "Adásvégi visszajelzés betöltési hiba: " + e.getMessage());
            return;
        }
        rogerTonePlaying = true;
        new Thread(() -> {
            AudioTrack track = null;
            try {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                AudioFormat format = new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                int min = AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(Math.max(min, pcm.length * 2)).build();
                track.write(pcm, 0, pcm.length);
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.setVolume(1.0f);
                track.play();
                Thread.sleep(pcm.length * 1000L / ROGER_SAMPLE_RATE + 40L);
            } catch (Exception e) {
                logDiagnostic("RÁDIÓ→ZELLO", "Adásvégi visszajelzés lejátszási hiba: " + e.getMessage());
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) {}
                    try { track.release(); } catch (Exception ignored) {}
                }
                handler.post(() -> {
                    rogerTonePlaying = false;
                    if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
                });
            }
        }, "OG-Radio-Zello-Confirm").start();
        logDiagnostic("RÁDIÓ→ZELLO", "Rádiós adás lezárult; visszajelző hang: "
                + ROGER_TONE_NAMES[radioToZelloConfirmTone]);
    }

'''
if anchor not in source:
    raise SystemExit("Missing Zello PTT method anchor for confirmation playback.")
source = source.replace(anchor, method + anchor, 1)

path.write_text(source, encoding="utf-8")
print("Independent radio-to-Zello end-of-transmission confirmation installed.")
