from pathlib import Path
import sys
p=Path(sys.argv[1])/"app/src/main/java/com/videotourzala/zellogateway/MainActivity.java"
s=p.read_text(encoding="utf-8")
def once(a,b,label):
 global s
 n=s.count(a)
 if n!=1: raise SystemExit(f"{label}: expected 1 anchor, found {n}")
 s=s.replace(a,b,1)
once('    private int selectedRogerTone;\n','    private int selectedRogerTone;\n    private boolean radioToZelloConfirmEnabled = false;\n    private int radioToZelloConfirmTone = 1;\n','fields')
once('        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));\n','        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));\n        radioToZelloConfirmEnabled = gatewayPrefs.getBoolean("radio_to_zello_confirm_enabled", false);\n        radioToZelloConfirmTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("radio_to_zello_confirm_tone", 1)));\n','preference load')
once('''        radios[selectedRogerTone].setChecked(true);
        panel.addView(choices);
        AlertDialog dialog = new AlertDialog.Builder(this)''','''        radios[selectedRogerTone].setChecked(true);
        panel.addView(choices);
        CheckBox confirmEnabled = null;
        RadioButton[] confirmRadios = null;
        if (isUartModeActive() && !papagajModeActive) {
            confirmEnabled = new CheckBox(this);
            confirmEnabled.setText(tr("Rádió → Zello adásvégi visszajelzés"));
            confirmEnabled.setTextColor(Color.WHITE);
            confirmEnabled.setChecked(radioToZelloConfirmEnabled);
            panel.addView(confirmEnabled);
            TextView hint = new TextView(this);
            hint.setText(tr("A rádiós PTT elengedésekor külön hang. Független a normál Roger kapcsolótól."));
            hint.setTextColor(Color.LTGRAY);
            hint.setTextSize(12);
            panel.addView(hint);
            RadioGroup confirmChoices = new RadioGroup(this);
            confirmChoices.setOrientation(RadioGroup.VERTICAL);
            confirmRadios = new RadioButton[ROGER_TONE_NAMES.length];
            for (int i=0;i<confirmRadios.length;i++) {
                confirmRadios[i]=new RadioButton(this);
                confirmRadios[i].setText(tr(ROGER_TONE_NAMES[i]));
                confirmRadios[i].setTextColor(Color.WHITE);
                confirmChoices.addView(confirmRadios[i]);
            }
            confirmRadios[radioToZelloConfirmTone].setChecked(true);
            panel.addView(confirmChoices);
        }
        final CheckBox confirmEnabledFinal=confirmEnabled;
        final RadioButton[] confirmRadiosFinal=confirmRadios;
        AlertDialog dialog = new AlertDialog.Builder(this)''','dialog UI')
once('''                    gatewayPrefs.edit().putBoolean("roger_enabled", rogerEnabled)
                            .putInt("roger_tone", selectedRogerTone).apply();
                    updateRogerBadge();''','''                    android.content.SharedPreferences.Editor editor = gatewayPrefs.edit()
                            .putBoolean("roger_enabled", rogerEnabled).putInt("roger_tone", selectedRogerTone);
                    if (confirmEnabledFinal != null && confirmRadiosFinal != null) {
                        radioToZelloConfirmEnabled=confirmEnabledFinal.isChecked();
                        for(int i=0;i<confirmRadiosFinal.length;i++) if(confirmRadiosFinal[i].isChecked()) radioToZelloConfirmTone=i;
                        editor.putBoolean("radio_to_zello_confirm_enabled",radioToZelloConfirmEnabled)
                                .putInt("radio_to_zello_confirm_tone",radioToZelloConfirmTone);
                    }
                    editor.apply();
                    updateRogerBadge();''','save')
once('''        try {
            sendBroadcast(new Intent(action));
            zelloPttDown = down;
            markRadioTxActivity(down ? "CTS által indított Zello PTT kezdete" : "CTS által indított Zello PTT vége");''','''        try {
            boolean wasDown=zelloPttDown;
            sendBroadcast(new Intent(action));
            zelloPttDown = down;
            markRadioTxActivity(down ? "CTS által indított Zello PTT kezdete" : "CTS által indított Zello PTT vége");
            if (!down && wasDown && radioToZelloConfirmEnabled && isUartModeActive()
                    && !papagajModeActive && !scheduledStandbyActive) {
                handler.postDelayed(this::playRadioToZelloConfirmation,120L);
            }''','PTT release')
once('    private void releaseZelloPttIfNeeded() {','''    private void playRadioToZelloConfirmation() {
        if(!radioToZelloConfirmEnabled || !isUartModeActive() || papagajModeActive
                || scheduledStandbyActive || rogerTonePlaying) return;
        final short[] pcm;
        try { pcm=loadRogerPcm(radioToZelloConfirmTone); }
        catch(Exception e){logDiagnostic("RÁDIÓ→ZELLO","Visszajelző hang betöltési hiba: "+e.getMessage());return;}
        rogerTonePlaying=true;
        new Thread(() -> {
            AudioTrack track=null;
            try {
                AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                AudioFormat format=new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                int min=AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
                track=new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(Math.max(min,pcm.length*2)).build();
                track.write(pcm,0,pcm.length);
                if(playbackMonitor!=null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.setVolume(1.0f); track.play();
                Thread.sleep(pcm.length*1000L/ROGER_SAMPLE_RATE+40L);
            } catch(Exception e){logDiagnostic("RÁDIÓ→ZELLO","Visszajelző hang lejátszási hiba: "+e.getMessage());}
            finally {
                if(track!=null){try{track.stop();}catch(Exception ignored){} try{track.release();}catch(Exception ignored){}}
                handler.post(() -> {rogerTonePlaying=false;if(playbackMonitor!=null)playbackMonitor.setIgnoredAudioSessionId(-1);});
            }
        },"OG-Radio-Zello-Confirm").start();
        logDiagnostic("RÁDIÓ→ZELLO","Rádiós adás vége; hang: "+ROGER_TONE_NAMES[radioToZelloConfirmTone]);
    }

    private void releaseZelloPttIfNeeded() {''','playback')
p.write_text(s,encoding="utf-8")
print("Confirmation patch applied.")
