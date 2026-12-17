package hu.videotourzala.zellostatusprobe;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.provider.Settings;
import android.content.ComponentName;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private TextView output;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(20,20,20,20);
        TextView title = new TextView(this); title.setText("Zello státuszváltás – diagnosztika"); title.setTextSize(21); root.addView(title);
        TextView info = new TextView(this); info.setText("1. Engedélyezd a „Zello képernyővizsgálót”.\n2. Nyisd meg a Zello-t, majd a hárompontos menüt és a Státusz oldalt.\n3. Válaszd ki a Foglalt / Elérhető állapotot, majd térj vissza ide és másold ki a naplót.\n\nA tesztelő csak olvas, nem kattint és nem módosít státuszt."); root.addView(info);
        Button settings = new Button(this); settings.setText("Hozzáférhetőségi engedélyek"); settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); root.addView(settings);
        Button open = new Button(this); open.setText("Zello megnyitása"); open.setOnClickListener(v -> { Intent i=getPackageManager().getLaunchIntentForPackage("com.loudtalks"); if(i!=null) startActivity(i); else Toast.makeText(this,"A Zello nem található.",Toast.LENGTH_LONG).show(); }); root.addView(open);
        Button refresh = new Button(this); refresh.setText("Napló frissítése"); refresh.setOnClickListener(v -> refresh()); root.addView(refresh);
        Button copy = new Button(this); copy.setText("Napló másolása"); copy.setOnClickListener(v -> { String s=output.getText().toString(); ((ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Zello probe",s)); Toast.makeText(this,"Napló a vágólapra másolva.",Toast.LENGTH_SHORT).show(); }); root.addView(copy);
        ScrollView scroll = new ScrollView(this); output = new TextView(this); output.setTextSize(11); scroll.addView(output); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root); refresh();
    }
    private void refresh() { output.setText(getSharedPreferences("probe",MODE_PRIVATE).getString("log","Még nincs adat. Nyisd meg a Zello-t az engedélyezés után.")); }
    @Override protected void onResume() { super.onResume(); if(output!=null) refresh(); }
}
