package hu.videotourzala.grnptttest;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    static final String PREFS = "grn_key_observer";
    static final String LOG_KEY = "events";
    private SharedPreferences prefs;
    private TextView status;
    private TextView log;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(20, 20, 20, 20);

        TextView title = new TextView(this);
        title.setText("GRN fizikai PTT-gomb teszt");
        title.setTextSize(23);
        title.setGravity(Gravity.CENTER);
        page.addView(title);

        TextView info = new TextView(this);
        info.setText("Ez a verzió a valódi telefonos és Bluetooth-gombnyomásokat figyeli. Nem generál műgomb-eseményt, és a naplózás után továbbengedi a gombnyomást az aktív alkalmazásnak.");
        info.setTextSize(15);
        info.setPadding(0, 14, 0, 14);
        page.addView(info);

        Button settings = new Button(this);
        settings.setText("1. Kisegítő lehetőség engedélyezése");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        page.addView(settings);

        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(0, 8, 0, 8);
        page.addView(status);

        TextView steps = new TextView(this);
        steps.setText("2. Kapcsold be a „GRN fizikai gombfigyelő” szolgáltatást.\n3. Lépj vissza, majd indítsd el a GRNClientet és csatlakozz.\n4. A GRNClient legyen az előtérben, és nyomd meg a vizsgálni kívánt PTT-/hangerő-/Bluetooth-gombot.\n5. Gyere vissza ide, és frissítsd a naplót.\n\nA naplóban a DOWN a lenyomás, az UP a felengedés. A szolgáltatás nem fogyasztja el az eseményt.");
        steps.setTextSize(14);
        steps.setPadding(0, 8, 0, 12);
        page.addView(steps);

        Button refresh = new Button(this);
        refresh.setText("Napló frissítése");
        refresh.setOnClickListener(v -> refreshLog());
        page.addView(refresh);

        Button clear = new Button(this);
        clear.setText("Napló törlése");
        clear.setOnClickListener(v -> {
            prefs.edit().remove(LOG_KEY).apply();
            refreshLog();
        });
        page.addView(clear);

        log = new TextView(this);
        log.setTextSize(12);
        log.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(log);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
        refreshLog();
    }

    @Override protected void onResume() {
        super.onResume();
        if (status != null) {
            status.setText("Szolgáltatás állapota: " +
                    (isObserverEnabled() ? "engedélyezve" : "NINCS engedélyezve"));
        }
        refreshLog();
    }

    private boolean isObserverEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        String component = new ComponentName(this, KeyObserverService.class).flattenToString();
        return enabled != null && enabled.toLowerCase().contains(component.toLowerCase());
    }

    private void refreshLog() {
        if (log == null) return;
        String value = prefs.getString(LOG_KEY, "");
        log.setText(value == null || value.isEmpty()
                ? "Még nincs rögzített gombesemény." : value);
    }
}
