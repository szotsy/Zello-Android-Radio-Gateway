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

once('    private LinearLayout rogerCardView;\n',
'''    private LinearLayout rogerCardView;
    private LinearLayout radioToZelloConfirmCardView;
    private TextView radioToZelloConfirmBadge;
    private boolean radioToZelloConfirmEnabled = false;
    private boolean radioCtsReceiveWasActive = false;
    private int radioToZelloConfirmTone = 1;
''', 'UI and preference fields')

once('        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));\n',
'''        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));
        radioToZelloConfirmEnabled = gatewayPrefs.getBoolean("radio_to_zello_confirm_enabled", false);
        radioToZelloConfirmTone = Math.max(0, Math.min(5, gatewayPrefs.getInt("radio_to_zello_confirm_tone", 1)));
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

once('''                } else if (nextReceive) {
                    if (!zelloPttDown) sendZelloPtt(true);
                } else {''',
'''                } else if (nextReceive) {
                    radioCtsReceiveWasActive = true;
                    if (!zelloPttDown) sendZelloPtt(true);
                } else {''', 'remember CTS RX active')

once('''                } else {
                    if (zelloPttDown) sendZelloPtt(false);
                    // Echo announces its incoming message before audio playback starts.
                    if (zelloEchoMessageActive) prepareEchoRadioTransmit("CTS RX vége: Echo visszajátszás előkulcsolása");
                }''',
'''                } else {
                    if (zelloPttDown) sendZelloPtt(false);
                    // The handheld radio finished transmitting into the gateway.
                    // Key the gateway radio and send the selected confirmation trill back over RF.
                    if (radioCtsReceiveWasActive && radioToZelloConfirmEnabled
                            && !papagajModeActive && !papagajDtmfLearning
                            && !isVoxHoldEnabled() && !scheduledStandbyActive) {
                        logDiagnostic("RÁDIÓ→ZELLO", "CTS RX aktív→inaktív él: RTS adás és trilla indul.");
                        playRadioToZelloConfirmation();
                    }
                    radioCtsReceiveWasActive = false;
                    if (zelloEchoMessageActive) prepareEchoRadioTransmit("CTS RX vége: Echo visszajátszás előkulcsolása");
                }''', 'radio RX release confirmation trigger')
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
                // RTS control also updates Android views/log widgets, so it must run on the UI thread.
                // Wait for that transition before starting the RF confirmation audio.
                final java.util.concurrent.CountDownLatch rtsReady = new java.util.concurrent.CountDownLatch(1);
                handler.post(() -> {
                    try {
                        playbackPttActive = true;
                        setRtsFromPlayback(true, "Adásvégi visszajelző trilla adása");
                    } finally {
                        rtsReady.countDown();
                    }
                });
                if (!rtsReady.await(3, java.util.concurrent.TimeUnit.SECONDS)) {
                    throw new IllegalStateException("RTS UI-thread transition timed out");
                }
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


# Add a user-imported Roger WAV stored privately in the app (not as a URI reference).
once('    private int selectedRogerTone;\n',
'''    private int selectedRogerTone;
    private static final int REQUEST_IMPORT_CUSTOM_ROGER = 6107;
    private static final long MAX_CUSTOM_ROGER_BYTES = 1024L * 1024L;
    private static final String CUSTOM_ROGER_FILE = "custom_roger.wav";
''', 'custom Roger fields')

once('''    private static final String[] ROGER_TONE_NAMES = {
            "01 – Emelkedő", "02 – Lépegető", "03 – Felfutó", "04 – Lefutó", "05 – Digitális"
    };''',
'''    private static final String[] ROGER_TONE_NAMES = {
            "01 – Emelkedő", "02 – Lépegető", "03 – Felfutó", "04 – Lefutó", "05 – Digitális", "06 – Saját WAV"
    };''', 'custom Roger label')

once('''        selectedRogerTone = Math.max(0, Math.min(4, gatewayPrefs.getInt("roger_tone", 1)));''',
'''        selectedRogerTone = Math.max(0, Math.min(5, gatewayPrefs.getInt("roger_tone", 1)));''', 'custom Roger preference range')

once('''        RadioButton[] radios = new RadioButton[5];
        for (int i = 0; i < 5; i++) {''',
'''        RadioButton[] radios = new RadioButton[ROGER_TONE_NAMES.length];
        for (int i = 0; i < radios.length; i++) {''', 'normal Roger choices')

once('''        radios[selectedRogerTone].setChecked(true);
        panel.addView(choices);
        AlertDialog dialog = new AlertDialog.Builder(this)''',
'''        radios[Math.min(selectedRogerTone, radios.length - 1)].setChecked(true);
        panel.addView(choices);
        TextView customInfo = new TextView(this);
        customInfo.setText(new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE).exists()
                ? tr("Saját WAV importálva. A telefon eredeti fájlja törölhető.")
                : tr("Saját hanghoz válaszd a Saját WAV lehetőséget, majd importálj egy fájlt."));
        customInfo.setTextColor(Color.LTGRAY);
        customInfo.setTextSize(12);
        panel.addView(customInfo);
        Button importCustom = new Button(this);
        importCustom.setText(tr("WAV importálása (max. 1 MB)"));
        importCustom.setOnClickListener(v -> {
            startCustomRogerImport();
        });
        panel.addView(importCustom);
        Button removeCustom = new Button(this);
        removeCustom.setText(tr("Saját WAV törlése"));
        removeCustom.setOnClickListener(v -> {
            java.io.File custom = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
            if (custom.exists()) custom.delete();
            if (selectedRogerTone == 5) selectedRogerTone = 1;
            gatewayPrefs.edit().putInt("roger_tone", selectedRogerTone).apply();
            Toast.makeText(this, tr("Saját Roger hang törölve."), Toast.LENGTH_SHORT).show();
            Toast.makeText(this, tr("Saját Roger hang törölve."), Toast.LENGTH_SHORT).show();
        });
        panel.addView(removeCustom);
        AlertDialog dialog = new AlertDialog.Builder(this)''', 'Roger import controls')

once('''    private static final int ROGER_SAMPLE_RATE = 44100;''',
'''    private void startCustomRogerImport() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("audio/*");
        pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/wav", "audio/x-wav", "audio/wave"});
        try { startActivityForResult(pick, REQUEST_IMPORT_CUSTOM_ROGER); }
        catch (Exception e) {
            Toast.makeText(this, tr("A fájlválasztó nem indítható: ") + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static final int ROGER_SAMPLE_RATE = 44100;''', 'Roger import launcher')

once('''        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_EXPORT_LOG_ZIP''',
'''        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMPORT_CUSTOM_ROGER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            java.io.File target = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
            java.io.File temp = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE + ".tmp");
            try (java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                 java.io.FileOutputStream out = new java.io.FileOutputStream(temp)) {
                if (in == null) throw new java.io.IOException("A kiválasztott fájl nem olvasható.");
                byte[] buffer = new byte[8192];
                int n;
                long total = 0;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > MAX_CUSTOM_ROGER_BYTES) throw new java.io.IOException("A WAV fájl nagyobb 1 MB-nál.");
                    out.write(buffer, 0, n);
                }
                out.flush();
                if (total < 44) throw new java.io.IOException("A fájl nem érvényes WAV.");
                byte[] header = new byte[44];
                try (java.io.FileInputStream check = new java.io.FileInputStream(temp)) {
                    if (check.read(header) != 44 || header[0] != 'R' || header[1] != 'I' || header[2] != 'F'
                            || header[3] != 'F' || header[8] != 'W' || header[9] != 'A'
                            || header[10] != 'V' || header[11] != 'E') {
                        throw new java.io.IOException("Csak valódi WAV fájl választható.");
                    }
                    byte[] wavBytes = java.nio.file.Files.readAllBytes(temp.toPath());
                    decodeWavToRogerPcm(wavBytes);
                }
                if (!temp.renameTo(target)) {
                    try (java.io.InputStream copy = new java.io.FileInputStream(temp);
                         java.io.OutputStream dest = new java.io.FileOutputStream(target)) {
                        byte[] b = new byte[8192]; int count;
                        while ((count = copy.read(b)) != -1) dest.write(b, 0, count);
                    }
                    temp.delete();
                }
                selectedRogerTone = 5;
                gatewayPrefs.edit().putInt("roger_tone", 5).apply();
                Toast.makeText(this, tr("Saját Roger WAV importálva."), Toast.LENGTH_LONG).show();
                logDiagnostic("ROGER", "Saját WAV importálva, méret: " + total + " bájt.");
            } catch (Exception e) {
                temp.delete();
                Toast.makeText(this, tr("WAV importálási hiba: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                logDiagnostic("ROGER", "Saját WAV importálási hiba: " + e.getMessage());
            }
        }
        if (requestCode == REQUEST_EXPORT_LOG_ZIP''', 'import WAV result handler')

# Make loadRogerPcm read the private imported WAV when the custom option is selected.

# Decode RIFF/WAVE PCM and IEEE float into mono 44.1 kHz PCM16 for AudioTrack.
helper = r"""
    private short[] decodeWavToRogerPcm(byte[] wav) throws java.io.IOException {
        if (wav == null || wav.length < 44 || wav[0]!='R' || wav[1]!='I' || wav[2]!='F' || wav[3]!='F'
                || wav[8]!='W' || wav[9]!='A' || wav[10]!='V' || wav[11]!='E')
            throw new java.io.IOException("A fájl nem érvényes RIFF/WAVE hang.");
        int format=-1, channels=0, rate=0, bits=0, align=0, data=-1, length=0;
        for(int p=12;p+8<=wav.length;) {
            String id=new String(wav,p,4,java.nio.charset.StandardCharsets.US_ASCII);
            long n=((long)wav[p+4]&255)|(((long)wav[p+5]&255)<<8)|(((long)wav[p+6]&255)<<16)|(((long)wav[p+7]&255)<<24);
            if(n>wav.length || p+8L+n>wav.length) throw new java.io.IOException("Sérült WAV chunk.");
            int size=(int)n,q=p+8;
            if("fmt ".equals(id)) {
                if(size<16) throw new java.io.IOException("Hiányos WAV fejléc.");
                format=(wav[q]&255)|((wav[q+1]&255)<<8);
                channels=(wav[q+2]&255)|((wav[q+3]&255)<<8);
                rate=(wav[q+4]&255)|((wav[q+5]&255)<<8)|((wav[q+6]&255)<<16)|(wav[q+7]<<24);
                align=(wav[q+12]&255)|((wav[q+13]&255)<<8);
                bits=(wav[q+14]&255)|((wav[q+15]&255)<<8);
                if(format==0xfffe && size>=40) format=(wav[q+24]&255)|((wav[q+25]&255)<<8);
            } else if("data".equals(id)&&data<0) {data=q;length=size;}
            p=q+size+(size&1);
        }
        if(data<0||length<=0||channels<1||channels>8||rate<1||rate>384000||align<1)
            throw new java.io.IOException("A WAV nem tartalmaz használható hangadatot.");
        if(!((format==1&&(bits==8||bits==16||bits==24||bits==32))||(format==3&&bits==32)))
            throw new java.io.IOException("A WAV tömörített vagy nem támogatott formátumú.");
        int bytes=bits/8;
        if(align<channels*bytes||length%align!=0) throw new java.io.IOException("Sérült WAV hangadat.");
        int frames=length/align;
        if(frames<1) throw new java.io.IOException("Üres WAV fájl.");
        double[] mono=new double[frames];
        for(int i=0;i<frames;i++) {
            double sum=0; int base=data+i*align;
            for(int c=0;c<channels;c++) {
                int x=base+c*bytes; double v;
                if(format==3) {
                    int raw=(wav[x]&255)|((wav[x+1]&255)<<8)|((wav[x+2]&255)<<16)|(wav[x+3]<<24);
                    v=Float.intBitsToFloat(raw); if(Double.isNaN(v)||Double.isInfinite(v)) v=0;
                } else if(bits==8) v=((wav[x]&255)-128)/128.0;
                else if(bits==16) v=(short)((wav[x]&255)|(wav[x+1]<<8))/32768.0;
                else if(bits==24) {int raw=(wav[x]&255)|((wav[x+1]&255)<<8)|(wav[x+2]<<16); if((raw&0x800000)!=0)raw|=0xff000000; v=raw/8388608.0;}
                else {int raw=(wav[x]&255)|((wav[x+1]&255)<<8)|((wav[x+2]&255)<<16)|(wav[x+3]<<24); v=raw/2147483648.0;}
                sum+=Math.max(-1,Math.min(1,v));
            }
            mono[i]=sum/channels;
        }
        long count=Math.max(1,Math.round((double)frames*ROGER_SAMPLE_RATE/rate));
        if(count>Integer.MAX_VALUE/2) throw new java.io.IOException("A WAV túl hosszú.");
        short[] out=new short[(int)count];
        for(int i=0;i<out.length;i++) {
            double pos=(double)i*rate/ROGER_SAMPLE_RATE;
            int a=Math.min(frames-1,(int)pos),b=Math.min(frames-1,a+1);
            double v=mono[a]+(mono[b]-mono[a])*(pos-a);
            out[i]=(short)Math.max(-32768,Math.min(32767,Math.round(v*32767)));
        }
        return out;
    }
"""

anchor = '    private short[] loadRogerPcm(int toneIndex) throws java.io.IOException {'
if s.count(anchor) != 1: raise SystemExit("Roger PCM insertion anchor is not unique")
s = s.replace(anchor, helper + "\n" + anchor, 1)

start = s.find(anchor)
end = s.find('    private void playRogerToneThenRelease() {', start)
if start < 0 or end < 0: raise SystemExit("Roger PCM method anchors not found")
method = s[start:end]
method = method.replace('''        String file = files[Math.max(0, Math.min(files.length - 1, toneIndex))];
        try (java.io.InputStream input = getAssets().open(file);''',
'''        if (toneIndex == 5) {
            java.io.File custom = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
            try (java.io.InputStream in = new java.io.FileInputStream(custom);
                 java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) != -1) out.write(b, 0, n);
                return decodeWavToRogerPcm(out.toByteArray());
            }
        }
        String file = files[Math.max(0, Math.min(files.length - 1, toneIndex))];
        try (java.io.InputStream input = getAssets().open(file);''')
if method == s[start:end]: raise SystemExit("Could not adapt Roger WAV loader")
s = s[:start] + method + s[end:]

# Keep the RTS asserted briefly before and after the RF tone so its beginning/end are not clipped.
# Add a 250 ms RTS settling margin before and after the RF confirmation tone.
confirm_start = s.find('    private void playRadioToZelloConfirmation() {')
confirm_end = s.find('    private void releaseZelloPttIfNeeded() {', confirm_start)
if confirm_start < 0 or confirm_end < 0:
    raise SystemExit("Confirmation playback method anchors not found")
confirm_method = s[confirm_start:confirm_end]
old_audio = "                track.setVolume(1f); track.play();\n                Thread.sleep(pcm.length * 1000L / ROGER_SAMPLE_RATE + 40L);"
if confirm_method.count(old_audio) != 1:
    raise SystemExit("Confirmation playback audio anchor is not unique")
confirm_method = confirm_method.replace(old_audio, "                Thread.sleep(250L);\n" + old_audio + "\n                Thread.sleep(250L);", 1)
s = s[:confirm_start] + confirm_method + s[confirm_end:]

p.write_text(s, encoding="utf-8")
print("Compact side-by-side Roger and independent radio-to-Zello confirmation controls installed.")

# Trigger DEBUG workflow for the confirmation-button visibility fix.


# Use a dedicated monochrome walkie-talkie status-bar icon instead of Android's Bluetooth icon.
res = Path(sys.argv[1]) / "app/src/main/res/drawable/ic_stat_walkie_talkie.xml"
res.parent.mkdir(parents=True, exist_ok=True)
res.write_text("""<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M8,1h2v4h4V3h2v2h1c1.1,0 2,0.9 2,2v13c0,1.1 -0.9,2 -2,2H7c-1.1,0 -2,-0.9 -2,-2V7c0,-1.1 0.9,-2 2,-2h1V1zM7,7v13h10V7H7zM9,9h6v1.5H9zM9,12h6v1.5H9zM9,15h3v1.5H9zM14.5,16.5a1,1 0,1 0,0 -2a1,1 0,0 0,0 2z" />
</vector>
""", encoding="utf-8")

for service_name in ("GatewayKeepAliveService.java", "RemoteAccessService.java"):
    service = Path(sys.argv[1]) / "app/src/main/java/com/videotourzala/zellogateway" / service_name
    source = service.read_text(encoding="utf-8")
    old = "android.R.drawable.stat_sys_data_bluetooth"
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{service_name}: expected exactly one Bluetooth notification icon, found {count}")
    service.write_text(source.replace(old, "R.drawable.ic_stat_walkie_talkie", 1), encoding="utf-8")

print("Walkie-talkie notification icon installed for gateway and remote-service notifications.")


# Expose only safe, non-hardware settings in OG Remote: RF confirmation and scheduled standby.
remote_path = Path(sys.argv[1]) / "app/src/main/java/com/videotourzala/zellogateway/RemoteAccessServer.java"
remote = remote_path.read_text(encoding="utf-8")

def remote_once(old, new, label):
    global remote
    count = remote.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected exactly one anchor, found {count}")
    remote = remote.replace(old, new, 1)

remote_once(
    "<label><input type='checkbox' id='stationEnabled'> Óránkénti állomásazonosító</label>",
    """<label><input type='checkbox' id='stationEnabled'> Óránkénti állomásazonosító</label>
<hr style='border-color:#383838;margin:14px 0'>
<h3>Adásvégi visszacsapás</h3>
<label><input type='checkbox' id='rfConfirmEnabled'> Rádió → Zello adásvégi jelzés</label>
<label style='display:block;margin:10px 0 4px'>Visszacsapás hangja</label>
<select class='field' id='rfConfirmTone' style='letter-spacing:normal'>
<option value='0'>01 – Emelkedő</option><option value='1'>02 – Lépegető</option><option value='2'>03 – Felfutó</option><option value='3'>04 – Lefutó</option><option value='4'>05 – Digitális</option><option value='5'>06 – Saját WAV</option>
</select>
<hr style='border-color:#383838;margin:14px 0'>
<h3>Üzemidőzítő</h3>
<label><input type='checkbox' id='remoteScheduleEnabled'> Ütemezett üzemszünet</label>
<div class='grid' style='grid-template-columns:1fr 1fr;gap:10px;margin-top:8px'>
<div><label for='remoteScheduleStart'>Kezdés</label><input class='field' id='remoteScheduleStart' type='time'></div>
<div><label for='remoteScheduleEnd'>Befejezés</label><input class='field' id='remoteScheduleEnd' type='time'></div>
</div>
<p class='actionhint'>Az ütemezés csak a rádiós átjátszást szünetelteti; az USB-kapcsolat és a Gateway felügyelete aktív marad.</p>""",
    "Remote settings controls"
)

remote_once(
    "if(document.activeElement!==$('stationText'))$('stationText').value=s.stationIdText||'';",
    """if(document.activeElement!==$('stationText'))$('stationText').value=s.stationIdText||'';
if($('rfConfirmEnabled')&&document.activeElement!==$('rfConfirmEnabled'))$('rfConfirmEnabled').checked=!!s.radioToZelloConfirmEnabled;
if($('rfConfirmTone')&&document.activeElement!==$('rfConfirmTone'))$('rfConfirmTone').value=String(s.radioToZelloConfirmTone??1);
if($('remoteScheduleEnabled')&&document.activeElement!==$('remoteScheduleEnabled'))$('remoteScheduleEnabled').checked=!!s.gatewayScheduleEnabled;
if($('remoteScheduleStart')&&document.activeElement!==$('remoteScheduleStart'))$('remoteScheduleStart').value=s.gatewayScheduleStart||'22:00';
if($('remoteScheduleEnd')&&document.activeElement!==$('remoteScheduleEnd'))$('remoteScheduleEnd').value=s.gatewayScheduleEnd||'06:00';""",
    "Remote settings load"
)

remote_once(
    "['stationIdEnabled',$('stationEnabled').checked]];",
    """['stationIdEnabled',$('stationEnabled').checked],
['radioToZelloConfirmEnabled',$('rfConfirmEnabled').checked],
['radioToZelloConfirmTone',$('rfConfirmTone').value],
['gatewayScheduleEnabled',$('remoteScheduleEnabled').checked],
['gatewayScheduleStart',$('remoteScheduleStart').value],
['gatewayScheduleEnd',$('remoteScheduleEnd').value]];""",
    "Remote settings save"
)

remote_once(
    "document.activeElement!==$('voxTimeout'))await loadRemoteSettings();",
    """document.activeElement!==$('voxTimeout')&&document.activeElement!==$('rfConfirmEnabled')&&document.activeElement!==$('rfConfirmTone')&&document.activeElement!==$('remoteScheduleEnabled')&&document.activeElement!==$('remoteScheduleStart')&&document.activeElement!==$('remoteScheduleEnd'))await loadRemoteSettings();""",
    "Remote settings live-refresh focus guard"
)

remote_path.write_text(remote, encoding="utf-8")

main_path = Path(sys.argv[1]) / "app/src/main/java/com/videotourzala/zellogateway/MainActivity.java"
main = main_path.read_text(encoding="utf-8")

def main_once(old, new, label):
    global main
    count = main.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected exactly one anchor, found {count}")
    main = main.replace(old, new, 1)

main_once(
    '+ "\\"rogerTone\\":" + selectedRogerTone + ","',
    '''+ "\\"rogerTone\\":" + selectedRogerTone + ","
                + "\\"radioToZelloConfirmEnabled\\":" + gatewayPrefs.getBoolean("radio_to_zello_confirm_enabled", false) + ","
                + "\\"radioToZelloConfirmTone\\":" + gatewayPrefs.getInt("radio_to_zello_confirm_tone", 1) + ","
                + "\\"gatewayScheduleEnabled\\":" + gatewayPrefs.getBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, false) + ","
                + "\\"gatewayScheduleStart\\":\\"" + remoteJsonEscape(gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_START, "22:00")) + "\\","
                + "\\"gatewayScheduleEnd\\":\\"" + remoteJsonEscape(gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_END, "06:00")) + "\\","''',
    "Remote settings JSON"
)

main_once(
    '        if ("weatherEnabled".equals(key)) {',
    '''        if ("radioToZelloConfirmEnabled".equals(key)) {
            boolean on = "true".equalsIgnoreCase(value) || "1".equals(value);
            radioToZelloConfirmEnabled = on;
            gatewayPrefs.edit().putBoolean("radio_to_zello_confirm_enabled", on).apply();
            logDiagnostic("REMOTE", "Rádió → Zello adásvégi visszacsapás távolról " + (on ? "bekapcsolva." : "kikapcsolva."));
            return "Adásvégi visszacsapás " + (on ? "bekapcsolva." : "kikapcsolva.");
        }
        if ("radioToZelloConfirmTone".equals(key)) {
            int tone;
            try { tone = Integer.parseInt(value); } catch (Exception e) { return "Érvénytelen visszacsapás-hang."; }
            if (tone < 0 || tone > 5) return "A visszacsapás hangja 0–5 között választható.";
            if (tone == 5 && !new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE).isFile())
                return "Előbb importáld a saját WAV hangot a Gateway készüléken.";
            radioToZelloConfirmTone = tone;
            gatewayPrefs.edit().putInt("radio_to_zello_confirm_tone", tone).apply();
            logDiagnostic("REMOTE", "Adásvégi visszacsapás hangja távolról módosítva: " + ROGER_TONE_NAMES[tone]);
            return "Adásvégi visszacsapás hangja mentve.";
        }
        if ("gatewayScheduleEnabled".equals(key)) {
            boolean on = "true".equalsIgnoreCase(value) || "1".equals(value);
            gatewayPrefs.edit().putBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, on).apply();
            logDiagnostic("REMOTE", "Ütemezett üzemszünet távolról " + (on ? "bekapcsolva." : "kikapcsolva."));
            return "Ütemezett üzemszünet " + (on ? "bekapcsolva." : "kikapcsolva.");
        }
        if ("gatewayScheduleStart".equals(key) || "gatewayScheduleEnd".equals(key)) {
            if (value == null || !value.matches("^(?:[01]\\\\d|2[0-3]):[0-5]\\\\d$"))
                return "Az időpont formátuma HH:MM legyen.";
            String pref = "gatewayScheduleStart".equals(key) ? PREF_GATEWAY_SCHEDULE_START : PREF_GATEWAY_SCHEDULE_END;
            gatewayPrefs.edit().putString(pref, value).apply();
            logDiagnostic("REMOTE", "Üzemidőzítő időpontja távolról módosítva: " + value);
            return "Üzemidőzítő időpontja mentve: " + value;
        }
        if ("weatherEnabled".equals(key)) {''',
    "Remote setting handlers"
)

main_path.write_text(main, encoding="utf-8")
print("OG Remote now exposes RF end-of-transmission confirmation and safe scheduled-standby controls.")
