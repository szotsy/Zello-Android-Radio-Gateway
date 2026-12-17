package hu.videotourzala.zellostatusprobe;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ProbeAccessibilityService extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null || !"com.loudtalks".contentEquals(event.getPackageName())) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        StringBuilder out = new StringBuilder();
        out.append(new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date()))
           .append(" | ").append(event.getEventType()).append("\n");
        walk(root, out, 0);
        SharedPreferences p = getSharedPreferences("probe", MODE_PRIVATE);
        String old = p.getString("log", "");
        String entry = out.toString();
        if (!entry.equals(p.getString("last", ""))) {
            String combined = old + entry + "\n";
            if (combined.length() > 24000) combined = combined.substring(combined.length() - 24000);
            p.edit().putString("log", combined).putString("last", entry).apply();
        }
        root.recycle();
    }
    private void walk(AccessibilityNodeInfo node, StringBuilder out, int depth) {
        if (node == null || depth > 18 || out.length() > 12000) return;
        CharSequence text = node.getText();
        CharSequence desc = node.getContentDescription();
        String id = node.getViewIdResourceName();
        if ((text != null && text.length() > 0) || (desc != null && desc.length() > 0) || id != null) {
            for (int i=0;i<depth;i++) out.append("  ");
            out.append("text=").append(text == null ? "" : text)
               .append(" | desc=").append(desc == null ? "" : desc)
               .append(" | id=").append(id == null ? "" : id)
               .append(" | clickable=").append(node.isClickable()).append("\n");
        }
        for (int i=0;i<node.getChildCount();i++) walk(node.getChild(i), out, depth+1);
    }
    @Override public void onInterrupt() {}
}
