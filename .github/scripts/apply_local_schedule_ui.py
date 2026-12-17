from pathlib import Path
import sys

root = Path(sys.argv[1])
path = root / "app/src/main/java/com/videotourzala/zellogateway/MainActivity.java"
source = path.read_text(encoding="utf-8")

required = [
    'private static final String PREF_GATEWAY_SCHEDULE_ENABLED',
    'private static final String PREF_GATEWAY_SCHEDULE_START',
    'private static final String PREF_GATEWAY_SCHEDULE_END',
    'private void showSettingsDialog()',
    'panel.addView(weatherButton, weatherButtonLp);',
    'private GradientDrawable roundedPanel(',
]
missing = [item for item in required if item not in source]
if missing:
    raise SystemExit("Local schedule UI patch stopped; missing source anchors: " + repr(missing))

button_anchor = '        panel.addView(weatherButton, weatherButtonLp);\n'
button_code = '''        Button gatewayScheduleButton = new Button(this);
        boolean gatewayScheduleEnabled = gatewayPrefs.getBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, false);
        gatewayScheduleButton.setText("◷  " + tr("Üzemidőzítő") + (gatewayScheduleEnabled ? "  •  " + tr("BE") : "  •  " + tr("KI")));
        gatewayScheduleButton.setTextColor(Color.WHITE);
        gatewayScheduleButton.setTextSize(13);
        gatewayScheduleButton.setMinHeight(dp(42));
        gatewayScheduleButton.setPadding(dp(8), 0, dp(8), 0);
        gatewayScheduleButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(28, 35, 42)));
        gatewayScheduleButton.setOnClickListener(v -> showGatewayScheduleDialog());
        LinearLayout.LayoutParams gatewayScheduleButtonLp = new LinearLayout.LayoutParams(-1, -2);
        gatewayScheduleButtonLp.topMargin = dp(3);
        panel.addView(gatewayScheduleButton, gatewayScheduleButtonLp);
'''
if 'showGatewayScheduleDialog()' in source:
    raise SystemExit("Local schedule UI already appears to be installed; refusing duplicate patch.")
source = source.replace(button_anchor, button_anchor + button_code, 1)

method_anchor = '    private void showSettingsDialog() {'
method_code = r'''    private void showGatewayScheduleDialog() {
        final String[] startTime = {gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_START, "22:00")};
        final String[] endTime = {gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_END, "06:00")};

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(14));
        content.setBackground(roundedPanel(Color.rgb(8, 12, 18), Color.rgb(255, 112, 0), 18));

        TextView heading = new TextView(this);
        heading.setText(tr("Üzemidőzítő"));
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(19);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(heading);

        TextView explanation = new TextView(this);
        explanation.setText(tr("A megadott időszakban a rádiós átjátszás szünetel. A Gateway háttérszolgáltatása és az USB kapcsolat életjele aktív marad."));
        explanation.setTextColor(Color.LTGRAY);
        explanation.setTextSize(13);
        LinearLayout.LayoutParams explanationLp = new LinearLayout.LayoutParams(-1, -2);
        explanationLp.topMargin = dp(8);
        content.addView(explanation, explanationLp);

        android.widget.Switch enabledSwitch = new android.widget.Switch(this);
        enabledSwitch.setText(tr("Üzemidőzítő bekapcsolása"));
        enabledSwitch.setTextColor(Color.WHITE);
        enabledSwitch.setTextSize(15);
        enabledSwitch.setChecked(gatewayPrefs.getBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, false));
        LinearLayout.LayoutParams switchLp = new LinearLayout.LayoutParams(-1, -2);
        switchLp.topMargin = dp(14);
        content.addView(enabledSwitch, switchLp);

        Button startButton = new Button(this);
        Button endButton = new Button(this);
        Runnable updateTimeButtons = () -> {
            startButton.setText(tr("Kezdés") + ":  " + startTime[0]);
            endButton.setText(tr("Befejezés") + ":  " + endTime[0]);
        };
        for (Button timeButton : new Button[]{startButton, endButton}) {
            timeButton.setAllCaps(false);
            timeButton.setTextColor(Color.WHITE);
            timeButton.setTextSize(14);
            timeButton.setBackground(roundedPanel(Color.rgb(24, 28, 32), Color.rgb(255, 112, 0), 12));
            timeButton.setMinHeight(dp(48));
        }
        updateTimeButtons.run();
        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(-1, -2);
        timeLp.topMargin = dp(9);
        content.addView(startButton, timeLp);
        LinearLayout.LayoutParams endLp = new LinearLayout.LayoutParams(-1, -2);
        endLp.topMargin = dp(6);
        content.addView(endButton, endLp);

        startButton.setOnClickListener(v -> {
            String[] parts = startTime[0].split(":");
            int hour = parts.length == 2 ? Integer.parseInt(parts[0]) : 22;
            int minute = parts.length == 2 ? Integer.parseInt(parts[1]) : 0;
            new android.app.TimePickerDialog(this, (picker, h, m) -> {
                startTime[0] = String.format(java.util.Locale.ROOT, "%02d:%02d", h, m);
                updateTimeButtons.run();
            }, hour, minute, true).show();
        });
        endButton.setOnClickListener(v -> {
            String[] parts = endTime[0].split(":");
            int hour = parts.length == 2 ? Integer.parseInt(parts[0]) : 6;
            int minute = parts.length == 2 ? Integer.parseInt(parts[1]) : 0;
            new android.app.TimePickerDialog(this, (picker, h, m) -> {
                endTime[0] = String.format(java.util.Locale.ROOT, "%02d:%02d", h, m);
                updateTimeButtons.run();
            }, hour, minute, true).show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this).setView(content)
                .setNegativeButton(tr("Mégse"), (d, w) -> d.dismiss())
                .setPositiveButton(tr("Mentés"), null).create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.rgb(255, 145, 45));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.LTGRAY);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                gatewayPrefs.edit()
                        .putBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, enabledSwitch.isChecked())
                        .putString(PREF_GATEWAY_SCHEDULE_START, startTime[0])
                        .putString(PREF_GATEWAY_SCHEDULE_END, endTime[0])
                        .apply();
                Toast.makeText(this, tr("Üzemidőzítő beállításai mentve."), Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

'''
source = source.replace(method_anchor, method_code + method_anchor, 1)
path.write_text(source, encoding="utf-8")
print("Local black/orange scheduled-standby settings menu installed.")

# UI patch wired into the DEBUG build workflow.
