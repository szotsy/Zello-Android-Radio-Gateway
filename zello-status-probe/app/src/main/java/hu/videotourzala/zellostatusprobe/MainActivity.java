package hu.videotourzala.zellostatusprobe;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView output;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(20,20,20,20);
        TextView title = new TextView(this); title.setText("Zello státuszváltás – teszt"); title.setTextSize(22); root.addView(title);
        TextView info = new TextView(this); info.setText("Ez a változat nem kér különleges engedélyt, nem olvassa más alkalmazások képernyőjét és nem módosítja automatikusan a Zello állapotát.\n\nNyisd meg a Zello-t, állítsd át kézzel a státuszt, majd itt rögzítsd, mit állítottál be."); root.addView(info);
        Button open = new Button(this); open.setText("Zello megnyitása"); open.setOnClickListener(v -> { Intent i=getPackageManager().getLaunchIntentForPackage("com.loudtalks"); if(i!=null) startActivity(i); else Toast.makeText(this,"A Zello nem található.",Toast.LENGTH_LONG).show(); }); root.addView(open);
        Button busy = new Button(this); busy.setText("Most Foglalt (Busy)"); busy.setOnClickListener(v -> add("Kézzel beállítva: FOGLALT (Busy)")); root.addView(busy);
        Button available = new Button(this); available.setText("Most Elérhető (Available)"); available.setOnClickListener(v -> add("Kézzel beállítva: ELÉRHETŐ (Available)")); root.addView(available);
        Button copy = new Button(this); copy.setText("Napló másolása"); copy.setOnClickListener(v -> { ((ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Zello status test",output.getText())); Toast.makeText(this,"Napló másolva.",Toast.LENGTH_SHORT).show(); }); root.addView(copy);
        Button clear = new Button(this); clear.setText("Napló törlése"); clear.setOnClickListener(v -> { getPreferences(0).edit().remove("log").apply(); refresh(); }); root.addView(clear);
        ScrollView scroll = new ScrollView(this); output = new TextView(this); output.setTextSize(13); scroll.addView(output); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root); refresh();
    }
    private void add(String event) { String stamp=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()); String log=getPreferences(0).getString("log",""); log += stamp+" | "+event+"\n"; getPreferences(0).edit().putString("log",log).apply(); refresh(); }
    private void refresh() { output.setText(getPreferences(0).getString("log","Még nincs rögzített esemény.")); }
}
