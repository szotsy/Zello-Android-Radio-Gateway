package hu.videotourzala.grnptttest;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class KeyObserverService extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }

    @Override protected boolean onKeyEvent(KeyEvent event) {
        String action = event.getAction() == KeyEvent.ACTION_DOWN ? "DOWN"
                : event.getAction() == KeyEvent.ACTION_UP ? "UP" : "OTHER";
        String line = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
                .format(new Date()) + "  " + action + "  "
                + KeyEvent.keyCodeToString(event.getKeyCode())
                + "  repeat=" + event.getRepeatCount()
                + "  device=" + event.getDeviceId()
                + "  source=0x" + Integer.toHexString(event.getSource());
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String old = prefs.getString(MainActivity.LOG_KEY, "");
        String updated = (old == null ? "" : old) + line + "\n";
        if (updated.length() > 16000) updated = updated.substring(updated.length() - 16000);
        prefs.edit().putString(MainActivity.LOG_KEY, updated).apply();
        // false: let Android continue dispatching the event to the foreground app.
        return false;
    }
}
