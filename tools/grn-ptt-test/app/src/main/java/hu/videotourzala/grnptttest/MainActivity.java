package hu.videotourzala.grnptttest;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private AudioManager audio;
    private TextView status;
    private TextView log;
    private int heldKey = KeyEvent.KEYCODE_HEADSETHOOK;
    private boolean keyDown;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(20, 20, 20, 20);

        TextView title = new TextView(this);
        title.setText("GRN PTT teszt");
        title.setTextSize(25);
        title.setGravity(Gravity.CENTER);
        page.addView(title);

        TextView info = new TextView(this);
        info.setText("Indítsd el a GRNClientet, csatlakozz egy teszt szobához, majd próbáld ki a gombokat. A gomb nyomva tartása DOWN, felengedése UP médiagomb-eseményt küld.");
        info.setTextSize(15);
        info.setPadding(0, 14, 0, 14);
        page.addView(info);

        status = new TextView(this);
        status.setText("Állapot: készenlét");
        status.setTextSize(17);
        status.setPadding(0, 8, 0, 12);
        page.addView(status);

        addHoldButton(page, "HEADSETHOOK", KeyEvent.KEYCODE_HEADSETHOOK);
        addHoldButton(page, "MEDIA PLAY/PAUSE", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        addHoldButton(page, "MEDIA PLAY", KeyEvent.KEYCODE_MEDIA_PLAY);

        Button stop = new Button(this);
        stop.setText("Biztonsági felengedés");
        stop.setOnClickListener(v -> releaseHeldKey());
        page.addView(stop);

        TextView note = new TextView(this);
        note.setText("Fontos: az eseményt az Android az aktív médiavezérlőnek továbbítja. Nem garantált, hogy a GRNClient kapja meg. A sikeres PTT-t a GRNClient adásjelzésén és egy másik klienssel is ellenőrizd. Ha adásban maradna, használd a GRNClient saját leállító gombját.");
        note.setTextSize(13);
        note.setPadding(0, 12, 0, 10);
        page.addView(note);

        log = new TextView(this);
        log.setTextSize(12);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(log);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
    }

    private void addHoldButton(LinearLayout parent, String label, int keyCode) {
        Button button = new Button(this);
        button.setText(label + "\n(nyomva tartva)");
        button.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                if (keyDown) releaseHeldKey();
                heldKey = keyCode;
                sendKey(KeyEvent.ACTION_DOWN, keyCode);
                keyDown = true;
                status.setText("Állapot: lenyomva – " + KeyEvent.keyCodeToString(keyCode));
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (keyDown && heldKey == keyCode) releaseHeldKey();
                return true;
            }
            return true;
        });
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
    }

    private void sendKey(int action, int code) {
        long now = SystemClock.uptimeMillis();
        KeyEvent event = new KeyEvent(now, now, action, code, 0);
        try {
            audio.dispatchMediaKeyEvent(event);
            addLog((action == KeyEvent.ACTION_DOWN ? "DOWN " : "UP ")
                    + KeyEvent.keyCodeToString(code) + " elküldve");
        } catch (Exception e) {
            addLog("HIBA: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void releaseHeldKey() {
        if (keyDown) {
            sendKey(KeyEvent.ACTION_UP, heldKey);
            keyDown = false;
        }
        if (status != null) status.setText("Állapot: felengedve");
    }

    private void addLog(String line) {
        String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
        log.append(time + "  " + line + "\n");
    }

    @Override protected void onPause() {
        releaseHeldKey();
        super.onPause();
    }
}
