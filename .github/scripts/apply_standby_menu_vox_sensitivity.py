from pathlib import Path
import sys

root = Path(sys.argv[1])
main_path = root / "app/src/main/java/com/videotourzala/zellogateway/MainActivity.java"
engine_path = root / "app/src/main/java/com/videotourzala/zellogateway/PapagajAudioEngine.java"
main = main_path.read_text(encoding="utf-8")
engine = engine_path.read_text(encoding="utf-8")

# The schedule dialog is installed by apply_local_schedule_ui.py earlier in this workflow.
if "private void showGatewayScheduleDialog()" not in main:
    raise SystemExit("Scheduled standby dialog is missing; refusing to add a dead menu item.")

menu_marker = '        addMoreFunctionButton(panel, "▤  " + tr("DIAGNOSZTIKA / NAPLÓ"),'
menu_item = '''        addMoreFunctionButton(panel, "◷  " + tr("IDŐZÍTETT ÜZEMSZÜNET"),
                Color.rgb(24, 28, 32), Color.rgb(255, 145, 55),
                () -> { dialog.dismiss(); showGatewayScheduleDialog(); });
'''
if "showGatewayScheduleDialog(); });" not in main:
    if main.count(menu_marker) != 1:
        raise SystemExit("Could not uniquely locate the More Functions menu insertion point.")
    main = main.replace(menu_marker, menu_item + menu_marker, 1)

# Migrate existing user thresholds once, preserving their relative sensitivity
# while halving the amplitude threshold (approximately 2x sensitivity).
prefs_marker = '        gatewayPrefs = getSharedPreferences("orfeusz_gateway", MODE_PRIVATE);'
migration = '''        gatewayPrefs = getSharedPreferences("orfeusz_gateway", MODE_PRIVATE);
        if (!gatewayPrefs.getBoolean("papagaj_vox_sensitivity_v2_migrated", false)) {
            int previousThreshold = gatewayPrefs.getInt("papagaj_vox_threshold", 500);
            gatewayPrefs.edit()
                    .putInt("papagaj_vox_threshold", Math.max(50, previousThreshold / 2))
                    .putBoolean("papagaj_vox_sensitivity_v2_migrated", true)
                    .apply();
        }'''
if "papagaj_vox_sensitivity_v2_migrated" not in main:
    if main.count(prefs_marker) != 1:
        raise SystemExit("Could not uniquely locate gateway preferences initialization.")
    main = main.replace(prefs_marker, migration, 1)

main = main.replace(
    'int savedThreshold = gatewayPrefs.getInt("papagaj_vox_threshold", 500);',
    'int savedThreshold = gatewayPrefs.getInt("papagaj_vox_threshold", 250);',
    1
)
main = main.replace(
    'int sensitivity = Math.max(1, Math.min(10, Math.round((3000 - savedThreshold) / 322f) + 1));',
    'int sensitivity = Math.max(1, Math.min(10, Math.round((1500 - savedThreshold) / 161f) + 1));',
    1
)
main = main.replace(
    'int threshold = 3000 - (level - 1) * 322;',
    'int threshold = 1500 - (level - 1) * 161;',
    1
)
if 'Math.round((1500 - savedThreshold) / 161f)' not in main or 'int threshold = 1500 - (level - 1) * 161;' not in main:
    raise SystemExit("VOX sensitivity scale replacement failed.")

engine = engine.replace(
    'public void setVoxThreshold(int value) { voxThreshold = Math.max(100, Math.min(3000, value)); }',
    'public void setVoxThreshold(int value) { voxThreshold = Math.max(50, Math.min(1500, value)); }',
    1
)
if 'Math.max(50, Math.min(1500, value))' not in engine:
    raise SystemExit("VOX engine threshold range replacement failed.")

main_path.write_text(main, encoding="utf-8")
engine_path.write_text(engine, encoding="utf-8")
print("Applied scheduled standby menu entry and 2x VOX sensitivity update.")
