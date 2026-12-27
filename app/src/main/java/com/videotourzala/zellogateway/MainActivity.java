package com.videotourzala.zellogateway;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.media.AudioManager;
import android.media.AudioDeviceInfo;
import android.media.AudioDeviceCallback;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioFocusRequest;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.media.AudioPlaybackCaptureConfiguration;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Process;
import android.os.SystemClock;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.text.InputFilter;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.widget.Toast;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationListener;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.File;
import org.json.JSONArray;
import org.json.JSONObject;
import android.app.DownloadManager;
import android.database.Cursor;
import android.net.Uri;
import android.content.ContentValues;
import android.provider.MediaStore;
import android.provider.Settings;
import android.os.Environment;

import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;
import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.videotourzala.zellogateway.usbengine.UsbUartEngine;
import com.videotourzala.zellogateway.usbengine.UsbUartAdapterBackend;
import com.videotourzala.zellogateway.bleengine.Ch9143BleUartEngine;
import android.bluetooth.BluetoothDevice;

public class MainActivity extends Activity {
    private static final String ACTION_USB_PERMISSION =
            "com.videotourzala.zellogateway.USB_PERMISSION";
    private UsbManager usbManager;
    private VoxHoldToneEngine voxHoldToneEngine;
    private CheckBox voxHoldEnabledCheck;
    private SeekBar voxHoldVolumeSeek;
    private TextView voxVolumeLabelView;
    private TextView voxVolumeValueView;
    private Button voxStarterDownloadButtonView;
    private Button voxHoldTestButton;
    private boolean voxHoldTestPlaying = false;
    private TextView voxStarterHintView;
    private LinearLayout rogerCardView;
    private LinearLayout radioToZelloConfirmCardView;
    private TextView radioToZelloConfirmBadge;
    private boolean radioToZelloConfirmEnabled = false;
    private boolean radioCtsReceiveWasActive = false;
    private int radioToZelloConfirmTone = 1;
    private boolean voxToggleDialogInProgress = false;
    private UsbSerialPort port;
    private UsbUartEngine usbUartEngine;
    private static volatile Ch9143BleUartEngine bleUartEngine;
    private RadioAdapterController radioAdapterController;
    private final java.util.LinkedHashMap<String, BluetoothDevice> bleFoundDevices = new java.util.LinkedHashMap<>();
    private static final int REQUEST_BLE_PERMISSIONS = 7301;
    private boolean bleScanPendingAfterPermission = false;
    private boolean bootBleReconnectPendingAfterPermission = false;
    private String pendingBootBleAddress = "";
    private boolean bootRecoveryPending = false;
    private long usbPermissionRetryAfterElapsed = 0L;
    private boolean blePermissionRequestedFromGuide = false;
    private boolean bleScanPendingAfterSettings = false;
    private long bleScanGeneration = 0L;
    private volatile UsbUartAdapterBackend activeUartBackend;
    private volatile android.hardware.usb.UsbDevice activeUsbDevice;
    private android.hardware.usb.UsbDeviceConnection usbConnection;
    private int selectedPortNumber = 0;
    private static final int VID_WCH = 0x1A86;
    private static final int PID_CH340G = 0x7523;
    private static final int VID_SILABS = 0x10C4;
    private static final int PID_CP2102 = 0xEA60;
    private volatile String activeAdapterName = "FTDI FT232R";
    private volatile String lastRemoteNetworkSignalLog = "";
    private boolean settingsDialogRebuildPending = false;
    private TextView radioAudioDisplay;
    private TextView adapterBadge;
    private TextView adapterNameView;
    private TextView rogerBadge;
    private boolean rogerEnabled;
    private int selectedRogerTone;
    private static final int REQUEST_IMPORT_CUSTOM_ROGER = 6107;
    private static final long MAX_CUSTOM_ROGER_BYTES = 1024L * 1024L;
    private static final String CUSTOM_ROGER_FILE = "custom_roger.wav";
    private volatile boolean rogerTonePlaying = false;
    private volatile boolean papagajRogerPlaybackActive = false;
    private AudioTrack rogerAudioTrack;
    private static final String[] ROGER_TONE_NAMES = {
            "01 – Emelkedő", "02 – Lépegető", "03 – Felfutó", "04 – Lefutó", "05 – Digitális", "06 – Saját WAV"
    };
    private static final String GITHUB_LATEST_RELEASE_URL = "https://api.github.com/repos/szotsy/Zello-Android-Radio-Gateway/releases/latest";
    private static final String CURRENT_VERSION = AppVersion.VERSION_NAME;
    private static final String GITHUB_RELEASES_URL = "https://api.github.com/repos/szotsy/Zello-Android-Radio-Gateway/releases?per_page=100";
    private long pendingApkDownloadId = -1L;
    private String pendingApkVersion = "";
    private boolean pendingRollbackDownload = false;
    private String pendingRollbackVersion = "";
    private String pendingRollbackApkUrlAfterPermission = null;
    private static final int REQUEST_ROLLBACK_STORAGE_PERMISSION = 4102;
    private String pendingApkUrlAfterPermission = null;
    private final BroadcastReceiver updateDownloadReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
            if (id != pendingApkDownloadId) return;
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) {
                pendingApkDownloadId = -1L;
                pendingApkVersion = "";
                showDownloadError("A Letöltéskezelő nem érhető el.");
                return;
            }
            DownloadManager.Query query = new DownloadManager.Query().setFilterById(id);
            Cursor cursor = manager.query(query);
            if (cursor == null) {
                pendingApkDownloadId = -1L;
                pendingApkVersion = "";
                showDownloadError("A letöltés állapota nem kérdezhető le.");
                return;
            }
            try {
                if (cursor.moveToFirst()) {
                    int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                    int downloadStatus = statusIndex >= 0 ? cursor.getInt(statusIndex) : -1;
                    if (downloadStatus == DownloadManager.STATUS_SUCCESSFUL) {
                        Uri apkUri = manager.getUriForDownloadedFile(id);
                        pendingApkDownloadId = -1L;
                        if (apkUri != null && pendingRollbackDownload) {
                            pendingRollbackDownload = false;
                            showRollbackDownloadedDialog(pendingRollbackVersion);
                            pendingRollbackVersion = "";
                        } else if (apkUri != null) {
                            String downloadedVersion = pendingApkVersion;
                            pendingApkVersion = "";
                            showUpdateReadyDialog(apkUri, downloadedVersion);
                        } else {
                            pendingRollbackDownload = false;
                            pendingRollbackVersion = "";
                            showDownloadError("A letöltött APK nem található.");
                        }
                    } else if (downloadStatus == DownloadManager.STATUS_FAILED) {
                        int reason = reasonIndex >= 0 ? cursor.getInt(reasonIndex) : -1;
                        pendingApkDownloadId = -1L;
                        pendingRollbackDownload = false;
                        pendingRollbackVersion = "";
                        pendingApkVersion = "";
                        showDownloadError("A letöltés sikertelen. Letöltéskezelő hibakód: " + reason);
                    }
                }
            } finally { cursor.close(); }
        }
    };

    // Latest TTS-related event exposed to OG Remote monitoring.
    private volatile String lastRemoteTtsEvent = "No TTS event yet";
    private volatile long lastRemoteTtsEventWallMs = 0L;

    private TextView status;
    private AudioDeviceCallback voxHeadsetDeviceCallback;
    private TextView uptimeView;
    private Button zelloConnectionStatusView;
    private Button papagajModeButton;
    private TextView papagajStateView;
    private volatile boolean papagajModeActive = false;
    private boolean papagajSavedStationIdEnabled;
    private boolean papagajSavedWeatherEnabled;
    private PapagajAudioEngine papagajAudioEngine;
    private android.os.PowerManager.WakeLock papagajAudioWakeLock;
    private volatile boolean papagajDtmfLearning = false;
    private String pendingPapagajCodeKey = null;
    private final Runnable papagajDtmfLearningTimeout = () -> {
        if (papagajDtmfLearning) {
            stopPapagajDtmfLearning();
            Toast.makeText(this, tr("A DTMF-kódtanítás 30 másodperc után lejárt."), Toast.LENGTH_LONG).show();
        }
    };
    private Button papagajSettingsButton;
    private AlertDialog papagajSettingsDialog;
    // Three toggle commands plus one status query. Each toggle uses one code
    // and always flips the current state; no separate ON/OFF codes exist.
    private static final String[] PAPAGAJ_COMMAND_KEYS = {
            "papagaj_toggle", "dsp_toggle", "roger_toggle", "speed_toggle", "status"
    };
    private static final String[] PAPAGAJ_COMMAND_LABELS = {
            "Átjátszás váltása (BE / KI)",
            "Beszédoptimalizálás váltása (BE / KI)",
            "Roger hang váltása (BE / KI)",
            "Beszédgyorsítás váltása (BE / KI)",
            "Állapot lekérdezése"
    };
    private static final String PREF_PAPAGAJ_DSP = "papagaj_speech_optimization";
    private static final String PREF_PAPAGAJ_AUDIO_MODE = "papagaj_audio_mode"; // 0=speech, 1=digital
    private static final int REQUEST_PAPAGAJ_AUDIO_PERMISSION = 8291;
    private ScrollView mainPageScroll;
    private TextView scrollDownHint;
    private boolean zelloPackageReceiverRegistered = false;
    private final BroadcastReceiver zelloPackageReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            // Event-driven refresh; no polling or periodic background work.
            updateZelloConnectionStatus(zelloConnectionStatusView);
        }
    };
    private LinearLayout systemStatusCard;
    private TextView ctsStatus;
    private TextView rtsStatus;
    private TextView modemStatus;
    private TextView eventLog;
    private String lastInputSnapshot = null;
    private String lastCtsSnapshot = null;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable uptimeTicker = new Runnable() {
        @Override public void run() {
            if (uptimeView != null) {
                updateUptimeDisplay();
                handler.postDelayed(this, 1000L);
            }
        }
    };
    private final Object portLock = new Object();
    private ScheduledExecutorService pollExecutor;
    private ScheduledFuture<?> pollFuture;
    private volatile boolean receiveOnHigh = true;
    private volatile boolean rtsActiveLow = true;
    private android.content.SharedPreferences gatewayPrefs;
    private TextView settingsSummary;
    private volatile boolean receiveDetected = false;
    private boolean ctsBaselineSet = false;
    private boolean ctsEdgeSeen = false;
    private Boolean previousCts = null;
    private Boolean pendingCts = null;
    private long pendingCtsSinceMs = 0L;
    private static final long CTS_SETTLING_MS = 10L;
    private static final long CTS_POLL_INTERVAL_MS = 10L;
    private int changeCount = 0;
    private int deltaCtsSamples = 0;
    private int deltaDsrSamples = 0;
    private int deltaRiSamples = 0;
    private int deltaDcdSamples = 0;
    private int lastDeltaMask = -1;
    private int previousDeltaMask = 0;
    private Button rtsButton;
    private TextView zelloStatus;
    private boolean zelloPttDown = false;
    // Monotonic timing probes for the four gateway control paths.
    private long zelloMessageInStartedElapsed = 0L;
    private long ctsAcceptedEdgeElapsed = 0L;
    // Zello MESSAGE_STATE is the authoritative message-direction/contact hint.
    // Echo is intentionally NOT filtered: its playback must still key radio RTS.
    private static final String ACTION_ZELLO_MESSAGE_STATE = "com.loudtalks.MESSAGE_STATE";
    private boolean zelloMessageStateSeen = false;
    private boolean zelloMessageInActive = false;
    private boolean zelloMessageOutActive = false;
    private boolean zelloEchoMessageActive = false;
    private boolean zelloPlaybackSuppressedByMessageOut = false;
    private String zelloContactName = "";
    private final BroadcastReceiver zelloMessageStateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null || !ACTION_ZELLO_MESSAGE_STATE.equals(intent.getAction())) return;
            boolean previousMessageInActive = zelloMessageInActive;
            boolean previousMessageOutActive = zelloMessageOutActive;
            zelloMessageStateSeen = true;
            zelloMessageInActive = intent.getBooleanExtra("MESSAGE_IN", false);
            if (!previousMessageInActive && zelloMessageInActive) {
                zelloMessageInStartedElapsed = SystemClock.elapsedRealtime();
            } else if (previousMessageInActive && !zelloMessageInActive) {
                zelloMessageInStartedElapsed = 0L;
            }
            zelloMessageOutActive = intent.getBooleanExtra("MESSAGE_OUT", false);
            if (zelloMessageInActive || zelloMessageOutActive) {
                stopWeatherTtsForExternalActivity("Zello MESSAGE_STATE " + (zelloMessageOutActive ? "OUT" : "IN"));
            }
            String contact = intent.getStringExtra("CONTACT_NAME");
            if (contact == null || contact.trim().isEmpty()) {
                contact = intent.getStringExtra("CONTACT_DISPLAY_NAME");
            }
            zelloContactName = contact == null ? "" : contact.trim();
            zelloEchoMessageActive = zelloMessageInActive
                    && "echo".equalsIgnoreCase(zelloContactName);
            if (isVoxHoldEnabled() && !papagajModeActive) {
                if (zelloMessageInActive && !zelloMessageOutActive) {
                    handler.removeCallbacks(releaseVoxHoldTone);
                    startVoxHoldTone("Zello MESSAGE_IN – előkulcsolás");
                } else if (!zelloMessageInActive) {
                    handler.removeCallbacks(releaseVoxHoldTone);
                    handler.post(releaseVoxHoldTone);
                }
            }
            if (zelloMessageOutActive != previousMessageOutActive) {
                markRadioTxActivity(zelloMessageOutActive ? "Zello MESSAGE_OUT adás kezdete" : "Zello MESSAGE_OUT adás vége", zelloMessageOutActive);
            }
            String direction = zelloMessageOutActive ? "OUT" : (zelloMessageInActive ? "IN" : "IDLE");
            if (scheduledStandbyActive) {
                if (zelloPttDown) sendZelloPtt(false);
                forceRadioReceiveForScheduledStandby();
                logDiagnostic("IDŐZÍTŐ", "Zello üzenet figyelmen kívül hagyva: időzített üzemszünet aktív.");
                return;
            }
            logDiagnostic("ZELLO-STATE", "MESSAGE_STATE: " + direction
                    + "; partner=" + (zelloContactName.isEmpty() ? "(nincs)" : zelloContactName)
                    + "; Echo=" + (zelloEchoMessageActive ? "AKTÍV" : "nem aktív"));
            if ((zelloMessageInActive || zelloMessageOutActive) && hourlyAnnouncementActive) {
                abortHourlyAnnouncementForExternalActivity("Zello " + direction);
            }
            if (zelloMessageOutActive && playbackPttActive) {
                handler.removeCallbacks(releasePlaybackRts);
                playbackGeneration++;
                scheduledReleaseGeneration = -1L;
                playbackPttActive = false;
                setRtsFromPlayback(false, "Zello OUT állapot: helyi rádiós RTS tiltása");
            }
            if (!zelloMessageOutActive) zelloPlaybackSuppressedByMessageOut = false;

            // MESSAGE_STATE is the cross-version source of truth for incoming Zello
            // messages. On Android < 8 there is no AudioPlaybackCallback, so normal
            // MESSAGE_IN must key the local radio by itself (not only Echo).
            if (!previousMessageInActive && zelloMessageInActive) {
                rogerTriggeredForPlayback = false;
            }
            if (zelloMessageOutActive) {
                handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
            } else if (zelloMessageInActive) {
                handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
                if (isVoxHoldEnabled() && !papagajModeActive) {
                    playbackPttActive = true;
                    handler.removeCallbacks(releaseVoxHoldTone);
                    startVoxHoldTone("Zello MESSAGE_STATE IN – előkulcsolás");
                } else if (!isVoxHoldEnabled() && !zelloPttDown && hasRadioAdapter() && playbackMonitoringEnabled && !playbackPttActive) {
                    handler.removeCallbacks(releasePlaybackRts);
                    playbackGeneration++;
                    scheduledReleaseGeneration = -1L;
                    playbackPttActive = true;
                    setRtsFromPlayback(true, zelloEchoMessageActive
                            ? "Zello MESSAGE_STATE Echo IN; rádió adás előkulcsolva"
                            : "Zello MESSAGE_STATE normál IN; rádió adás");
                    logDiagnostic("RTS-MESSAGE-STATE", "Bejövő Zello-üzenet alapján RTS aktiválva; Android-verziófüggetlen vezérlés.");
                } else if (zelloPttDown) {
                    logDiagnostic("RTS-RETESZ", "MESSAGE_IN nem kulcsolta a rádiót: CTS által indított Zello PTT aktív.");
                }
            } else if (previousMessageInActive && playbackPttActive) {
                if (isVoxHoldEnabled()) {
                    if (!papagajModeActive) {
                        handler.removeCallbacks(releaseVoxHoldTone);
                        handler.post(releaseVoxHoldTone);
                    }
                } else if (rogerEnabled && hasRadioAdapter() && !rogerTriggeredForPlayback) {
                    // Zello MESSAGE_IN end is authoritative: notification sounds and
                    // other Android playback callbacks must never trigger the Roger beep.
                    rogerTriggeredForPlayback = true;
                    handler.removeCallbacks(releasePlaybackRts);
                    handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
                    logDiagnostic("ROGER", "Zello MESSAGE_IN vége; adásvégi Roger indítása.");
                    playRogerToneThenRelease();
                } else {
                    handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
                    handler.postDelayed(releasePlaybackRtsOnMessageIdle, rtsReleaseDelayMs);
                }
                logDiagnostic("RTS-BIZTONSÁG", "Zello MESSAGE_STATE IN véget ért; PTT-elengedési folyamat elindítva.");
            }
            if (zelloEchoMessageActive && !playbackPttActive) {
                prepareEchoRadioTransmit("Zello MESSAGE_STATE: Echo IN előjelzés");
            }
            updateAudioDiag("Zello állapot: " + direction
                    + "\nPartner: " + (zelloContactName.isEmpty() ? "nincs adat" : zelloContactName)
                    + "\nEcho visszajátszás: " + (zelloEchoMessageActive ? "AKTÍV – továbbengedve" : "nem aktív"));
        }
    };
    private volatile boolean rts = true;
    private TextView audioDiagStatus;
    private AudioManager audioManager;
    private AudioManager.OnAudioFocusChangeListener focusListener;
    private PlaybackMonitorApi26 playbackMonitor;
    private static final long DEFAULT_RTS_RELEASE_DELAY_MS = 300L;
    private static final int MIN_RTS_RELEASE_DELAY_MS = 100;
    private static final int MAX_RTS_RELEASE_DELAY_MS = 1500;
    private volatile long rtsReleaseDelayMs = DEFAULT_RTS_RELEASE_DELAY_MS;
    private int activePlaybackConfigurations = 0;
    private volatile boolean playbackPttActive = false;
    private boolean playbackMonitoringEnabled = false;
    // Generation token prevents an already-queued release task from ending a newer TX cycle.
    private long playbackGeneration = 0L;
    private long scheduledReleaseGeneration = -1L;
    // One Roger tone is allowed for each complete playback (PTT) cycle.
    private boolean rogerTriggeredForPlayback = false;
    private boolean gatewayShuttingDown = false;
    // A rövid csatlakoztatáskori modemvonal-átmenet elfogadott; nem indít USB-helyreállítást.
    private static final long USB_POST_CONNECT_SETTLE_MS = 1000L;
    private boolean usbPermissionPending = false;
    private boolean usbReceiverRegistered = false;
    private static final int REQUEST_GATEWAY_NOTIFICATION_PERMISSION = 8202;
    private boolean permissionGuideActive = false;
    private int permissionGuideResumeStep = -1;
    private static final int REQUEST_EXPORT_LOG = 7101;
    private static final int REQUEST_EXPORT_LOG_ZIP = 7102;
    private long ftdiConnectedSinceElapsed = 0L;
    private long ftdiAccumulatedUptimeMs = 0L;
    private DiagnosticLogger persistentLogger;
    private static RemoteAccessServer remoteAccessServer;
    private AlertDialog remoteAccessDialog;
    private AlertDialog mainSettingsDialog;
    private final java.util.ArrayList<String> diagnosticLog = new java.util.ArrayList<>();
    private final java.util.ArrayList<Long> diagnosticLogEpochs = new java.util.ArrayList<>();
    private static final long LOG_RETENTION_MS = 14L * 24L * 60L * 60L * 1000L;
    private int usbConnectCount = 0;
    private int usbDisconnectCount = 0;
    private int playbackStartCount = 0;
    private int playbackEndCount = 0;
    private int rtsTxCount = 0;
    private int rtsStandbyCount = 0;
    private int usbErrorCount = 0;
    private String lastUsbEvent = "Még nem történt USB-esemény";
    private String lastRtsEvent = "Még nem történt RTS-esemény";
    private String lastPlaybackEvent = "Még nem történt hangesemény";
    private final Runnable usbReconnectWatchdog = new Runnable() {
        @Override public void run() {
            if (port == null && !usbPermissionPending) refreshUsb();
            handler.postDelayed(this, 2000L);
        }
    };
    private final Runnable bleReconnectWatchdog = new Runnable() {
        @Override public void run() {
            if (gatewayShuttingDown || gatewayPrefs == null
                    || !gatewayPrefs.getBoolean("auto_start_on_boot", true)
                    || !gatewayPrefs.getBoolean("ble_auto_reconnect_enabled", false)
                    || bleUartEngine == null || bleUartEngine.isConnected()) return;
            String address = gatewayPrefs.getString("ble_last_device_address", "");
            if (address == null || address.trim().isEmpty() || !hasBleRuntimePermissions()) return;
            pendingBootBleAddress = address.trim();
            bleFoundDevices.clear();
            bleUartEngine.startScan();
            if (!bleUartEngine.isScanning()) {
                pendingBootBleAddress = "";
                handler.postDelayed(this, 30000L);
                return;
            }
            handler.postDelayed(() -> {
                if (address.equalsIgnoreCase(pendingBootBleAddress)) {
                    pendingBootBleAddress = "";
                    if (bleUartEngine != null) bleUartEngine.stopScan();
                    logDiagnostic("BLE-AUTO", "A mentett BLE-adapter nem található; 30 másodperc múlva újrapróbálkozás.");
                    handler.postDelayed(bleReconnectWatchdog, 30000L);
                }
            }, 15000L);
        }
    };
    private final BroadcastReceiver usbConnectionReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                android.hardware.usb.UsbDevice detached = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                if (isSupportedRadioAdapter(detached)) {
                    handleFtdiDetached();
                } else {
                    updateAdapterBadgeFromUsbList();
                }
                handler.postDelayed(() -> refreshUsb(), 300L);
            } else if (UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(action)) {
                usbPermissionPending = false;
                updateAdapterBadgeFromUsbList();
                handler.postDelayed(() -> refreshUsb(), 400L);
            }
        }
    };
    // Independent fallback: Zello MESSAGE_STATE is authoritative when the
    // platform AudioPlaybackCallback fails to report the end of playback.
    private final Runnable releasePlaybackRts = () -> {
        // A Handler callback may already be dequeued when removeCallbacks() is called.
        // Validate the generation and all current interlocks before touching physical RTS.
        if (scheduledReleaseGeneration != playbackGeneration) {
            logDiagnostic("RTS-RETESZ", "Elavult PTT-elengedési feladat figyelmen kívül hagyva.");
            return;
        }
        scheduledReleaseGeneration = -1L;
        if (playbackMonitoringEnabled && activePlaybackConfigurations == 0
                && playbackPttActive && !zelloPttDown) {
            playbackPttActive = false;
            setRtsFromPlayback(false, "Zello-lejátszás vége; rádió vételi készenlét");
        } else {
            logDiagnostic("RTS-RETESZ", "PTT-elengedés kihagyva: az aktuális állapot már nem engedi.");
        }
    };

    // VOX pilot release follows Zello MESSAGE_STATE IDLE. Android's global
    // playback count is deliberately not a release interlock: unrelated or
    // stale system playback configurations must not hold the radio keyed.
    // Release immediately on the authoritative Zello MESSAGE_STATE IDLE edge.
    private final Runnable releaseVoxHoldTone = () -> {
        if (isVoxHoldEnabled() && !papagajModeActive
                && !zelloMessageInActive && !zelloMessageOutActive && !zelloPttDown) {
            playbackPttActive = false;
            stopVoxHoldTone("Zello MESSAGE_STATE IDLE – VOX pilot leállítva");
        }
    };

    private final Runnable releasePlaybackRtsOnMessageIdle = () -> {
        // On API 26+ keep RTS keyed while Android still reports active playback.
        // On older Android versions activePlaybackConfigurations remains zero and
        // MESSAGE_STATE alone provides both the start and end edges.
        if (!zelloMessageInActive && !zelloMessageOutActive
                && activePlaybackConfigurations == 0 && playbackPttActive) {
            handler.removeCallbacks(releasePlaybackRts);
            playbackGeneration++;
            scheduledReleaseGeneration = -1L;
            playbackPttActive = false;
            setRtsFromPlayback(false, "Biztonsági PTT-elengedés: Zello MESSAGE_STATE visszaállt IDLE állapotba");
            logDiagnostic("RTS-BIZTONSÁG", "A rádió vételi készenlétbe állítva a Zello üzenet végén.");
        } else if (activePlaybackConfigurations > 0) {
            logDiagnostic("RTS-BIZTONSÁG", "MESSAGE_STATE IDLE, de Android még aktív lejátszást jelez; RTS felengedés AudioManager eseményre vár.");
        }
    };


    private void schedulePlaybackRtsRelease(long delayMs, String reason) {
        handler.removeCallbacks(releasePlaybackRts);
        playbackGeneration++;
        scheduledReleaseGeneration = playbackGeneration;
        logDiagnostic("RTS-IDŐZÍTŐ", "PTT-elengedés ütemezve " + delayMs + " ms múlva; " + reason
                + "; ciklus=" + playbackGeneration);
        handler.postDelayed(releasePlaybackRts, delayMs);
    }

    private void startCtsPolling() {
        stopCtsPolling();
        if (isVoxHoldEnabled()) {
            logDiagnostic("VOX-HOLD", "CTS-figyelés kihagyva: VOX módban a Zello saját VOX-a kezeli a rádió → Zello irányt.");
            return;
        }
        if (isBleRadioActive()) {
            logDiagnostic("CTS", "USB CTS-polling szünetel: a csatlakoztatott BLE-UART saját CTS-értesítése az aktív.");
            return;
        }
        pollExecutor = Executors.newSingleThreadScheduledExecutor();
        pollFuture = pollExecutor.scheduleAtFixedRate(() -> {
            try {
                final boolean ctsLevel;
                synchronized (portLock) {
                    if (isBleRadioActive() || port == null || usbConnection == null || activeUartBackend == null) return;
                    // CTS is an RX input. Do not poll the modem-status line while
                    // the radio is keyed by RTS; some USB-UART bridges report
                    // transient modem-status failures during TX, which must not
                    // trigger USB recovery or interfere with PTT release.
                    if ((rts != rtsActiveLow) || playbackPttActive) return;
                    ctsLevel = usbUartEngine.readCts(activeUartBackend, port);
                }
                handler.post(() -> handleCtsSample(ctsLevel, false));
            } catch (Exception e) {
                final String error = e.getClass().getSimpleName() + ": " + e.getMessage();
                handler.post(() -> {
                    if (isBleRadioActive()) return;
                    if (!error.equals(lastCtsError)) {
                        usbErrorCount++;
                        logDiagnostic("USB-HIBA", error);
                    }
                    lastCtsError = error;
                    consecutiveCtsErrors++;
                    if (consecutiveCtsErrors >= USB_RECOVERY_ERROR_THRESHOLD) {
                        requestUsbRecovery("Egymás utáni CTS-olvasási hibák: " + consecutiveCtsErrors);
                    }
                    receiveDetected = false;
                    releaseZelloPttIfNeeded();
                    ctsStatus.setText(tr("● CTS OLVASÁSI HIBA – VÁRAKOZÁS"));
                    ctsStatus.setTextColor(Color.rgb(255, 190, 95));
                    setStatusPanelBackground(ctsStatus, Color.rgb(67, 48, 25), Color.rgb(190, 125, 45));
                    modemStatus.setText("CTS olvasási hiba; nincs automatikus USB Engine-helyreállítás.\\n" + error);
                    logDiagnostic("CTS", "CTS-olvasási hiba naplózva; automatikus USB-helyreállítás nincs engedélyezve.");
                });
            }
        }, 0, CTS_POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private String lastCtsError = "";
    private int consecutiveCtsErrors = 0;
    private boolean usbRecoveryRunning = false;
    private long lastUsbRecoveryElapsed = 0L;
    private static final int USB_RECOVERY_ERROR_THRESHOLD = 3;
    private static final long USB_RECOVERY_COOLDOWN_MS = 10000L;
    private static final long HOST_HEALTH_INTERVAL_MS = 10000L;
    private static final long HOST_PING_INTERVAL_MS = 60L * 60L * 1000L;
    private static final long ANNOUNCEMENT_RETRY_INTERVAL_MS = 60L * 1000L;
    private static final long WEATHER_LOCATION_TIMEOUT_MS = 30L * 1000L;
    private static final long WEATHER_LOCATION_MAX_CACHE_AGE_MS = 15L * 60L * 1000L;
    private static final String PREF_WEATHER_LAST_LATITUDE = "weather_last_latitude";
    private static final String PREF_WEATHER_LAST_LONGITUDE = "weather_last_longitude";
    private static final String PREF_WEATHER_LAST_LOCATION_TIME = "weather_last_location_time";
    private static final String PREF_WEATHER_LAST_LOCATION_PROVIDER = "weather_last_location_provider";
    private static final long HOST_PING_PULSE_MS = 500L;
    private static final int STATION_ID_MAX_CHARS = 160;
    private static final String PREF_STATION_ID_ENABLED = "station_id_enabled";
    private static final String PREF_STATION_ID_TEXT = "station_id_text";
    private static final String PREF_LAST_TX_WALL_MS = "last_tx_wall_ms";
    private static final String PREF_RADIO_TX_ACTIVE = "radio_tx_active";
    private static final String PREF_LAST_HOST_PING_WALL_MS = "last_host_ping_wall_ms";
    private static final String PREF_GATEWAY_SCHEDULE_ENABLED = "gateway_schedule_enabled";
    private static final String PREF_GATEWAY_SCHEDULE_START = "gateway_schedule_start";
    private static final String PREF_GATEWAY_SCHEDULE_END = "gateway_schedule_end";
    private static final String PREF_GATEWAY_SCHEDULE_STANDBY = "gateway_schedule_standby";
    private static final String ACTION_GATEWAY_SCHEDULE_STATE = "com.videotourzala.zellogateway.GATEWAY_SCHEDULE_STATE";
    private volatile boolean scheduledStandbyActive = false;
    private final BroadcastReceiver gatewayScheduleReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent != null) applyScheduledStandbyState(intent.getBooleanExtra("standby", false));
        }
    };
    private static final String PREF_WEATHER_LOCATION_PERMISSION_REQUESTED = "weather_location_permission_requested";
    private long lastRadioTxActivityElapsed = 0L;
    private boolean hostPingActive = false;
    private boolean hourlyAnnouncementEnabled = false;
    private boolean weatherAnnouncementEnabled = false;
    private boolean hourlyWeatherCycle = false;
    private boolean announcementWaitingForRoger = false;
    private Button stationIdSettingsStatusButton;
    private Button weatherSettingsStatusButton;
    private volatile boolean hourlyAnnouncementActive = false;
    private TextToSpeech hourlyTts;
    private TextToSpeech weatherTts;
    private String hourlyTtsEnginePackage = null;
    private String weatherTtsEnginePackage = null;
    private int hourlyTtsGeneration = 0;
    private int weatherTtsGeneration = 0;
    private final java.util.Set<String> triedHourlyTtsEngines = new java.util.HashSet<>();
    private final java.util.Set<String> triedWeatherTtsEngines = new java.util.HashSet<>();
    private volatile boolean weatherTtsSpeaking = false;
    private volatile String pendingPapagajVoiceFeedback;
    private volatile java.util.concurrent.CountDownLatch papagajFeedbackLatch;
    private static final String PAPAGAJ_FEEDBACK_UTTERANCE_PREFIX = "papagaj_dtmf_feedback_";
    private WeatherEngine weatherEngine;
    private LocationManager weatherLocationManager;
    private LocationListener weatherLocationListener;
    private Runnable weatherLocationTimeout;
    private boolean weatherLocationRequestActive = false;
    private boolean weatherLocationPermissionDialogShowing = false;
    private boolean weatherLocationSettingsPending = false;
    private boolean weatherFetchAfterPermission = false;
    private boolean weatherFetchAfterLocationSettings = false;
    private static final int REQUEST_WEATHER_LOCATION = 5217;
    private static final String WEATHER_TTS_UTTERANCE = "orfeusz_weather_tts";
    private static final int GLOBAL_TTS_DELAY_MS = 500;
    private boolean hourlyTtsReady = false;
    private boolean hourlyTtsInitializing = false;
    private boolean hourlyTtsRetryPending = false;
    private final Runnable hourlyTtsSynthesisTimeout = () -> recoverHourlyTts("A TTS hangfájl-előállítás 30 másodpercen belül nem fejeződött be");
    private static final String HOURLY_SYNTH_UTTERANCE_PREFIX = "orfeusz-hourly-synth-";
    private File pendingHourlySpeechFile;
    private MediaPlayer hourlySpeechPlayer;
    private android.os.PowerManager.WakeLock hourlyTtsWakeLock;
    private boolean hourlyManualTestPending = false;
    private static final String HOURLY_ANNOUNCEMENT_UTTERANCE = "orfeusz-hourly-station-id";
    private static final String STATION_ID_LOCAL_TEST_UTTERANCE = "orfeusz-station-id-local-test";
    private final Runnable hourlyAnnouncementDue = new Runnable() {
        @Override public void run() {
            if ((!hourlyAnnouncementEnabled && !weatherAnnouncementEnabled) || gatewayShuttingDown
                    || scheduledStandbyActive) return;
            if (!hasRadioAdapter()) {
                logDiagnostic("TTS", "Az óránkénti bemondás esedékes, de nincs aktív UART-kapcsolat; újrapróbálkozás ütemezve.");
                sendHostPingForTtsFailure("Nincs UART-kapcsolat");
                scheduleHourlyAnnouncementRetry("UART-kapcsolat hiánya utáni újrapróbálás");
                return;
            }
            if (isRadioOrZelloBusyForAnnouncement()) {
                logDiagnostic("TTS", "A csatorna foglalt; a bemondás elhalasztva.");
                scheduleHourlyAnnouncementRetry("foglalt csatorna");
                return;
            }
            startHourlyAnnouncement(false);
        }
    };
    private final Runnable hostPingRelease = new Runnable() {
        @Override public void run() {
            if (!hostPingActive) return;
            hostPingActive = false;
            try {
                if (hasRadioAdapter()) {
                    sendRadioPtt(false, "Host Ping vége");
                    logDiagnostic("HOST-PING", "500 ms-os életjel lezárva; RTS visszaállítva vételi készenlétbe.");
                }
            } catch (Exception e) {
                logDiagnostic("HOST-PING-HIBA", "Az életjel utáni RTS-visszaállítás hibás: " + e.getMessage());
                if (!isBleRadioActive()) requestUsbRecovery("Életjel utáni RTS-visszaállítási hiba");
            }
            lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
            updateButtons();
        }
    };
    private final Runnable hostHealthWatchdog = new Runnable() {
        @Override public void run() {
            if (gatewayShuttingDown) return;
            if (!isBleRadioActive() && port != null && activeUsbDevice != null && usbManager != null) {
                boolean androidStillSeesDevice = false;
                for (android.hardware.usb.UsbDevice device : usbManager.getDeviceList().values()) {
                    if (device.getDeviceId() == activeUsbDevice.getDeviceId()) {
                        androidStillSeesDevice = true;
                        break;
                    }
                }
                if (!androidStillSeesDevice) {
                    logDiagnostic("USB-HOST", "Az Android USB-eszközlistájából eltűnt az aktív adapter.");
                    requestUsbRecovery("Az Android USB-eszközlistája már nem tartalmazza az aktív adaptert");
                }
            }
            maybeRunHostPing();
            handler.postDelayed(this, HOST_HEALTH_INTERVAL_MS);
        }
    };

    private void handleCtsSample(boolean ctsLevel, boolean fromBle) {
        if (isVoxHoldEnabled()) return;
        // Ignore delayed samples from a transport that is no longer selected.
        if (fromBle != isBleRadioActive()) return;
        if ((!fromBle && !hasUsbRadioConnection()) || (fromBle && !isBleRadioActive()) || ctsStatus == null) return;

        boolean changed = false;
        lastCtsError = "";
        consecutiveCtsErrors = 0;

        // PTT interlock: while the radio is being keyed by Zello (RTS LOW),
        // ignore CTS transitions. Track the live level as a fresh baseline so
        // releasing RTS cannot replay stale CTS edges into Zello.
        if ((rts != rtsActiveLow) || playbackPttActive) {
            ctsBaselineSet = true;
            previousCts = ctsLevel;
            pendingCts = null;
            receiveDetected = false;
            releaseZelloPttIfNeeded();
            updateCtsDisplay(true, "PTT-reteszelés: RTS aktív szint / rádió adás alatt a CTS nem vezérelheti a Zello PTT-t.");
            return;
        }

        if (!ctsBaselineSet) {
            // Startup sample is a baseline only; it must not create false RX.
            ctsBaselineSet = true;
            previousCts = ctsLevel;
            pendingCts = null;
            ctsEdgeSeen = false;
            receiveDetected = false;
            releaseZelloPttIfNeeded();
        } else {
            long now = android.os.SystemClock.elapsedRealtime();
            if (previousCts != null && previousCts.booleanValue() == ctsLevel) {
                pendingCts = null;
            } else if (pendingCts == null || pendingCts.booleanValue() != ctsLevel) {
                pendingCts = ctsLevel;
                pendingCtsSinceMs = now;
            } else if (now - pendingCtsSinceMs >= CTS_SETTLING_MS) {
                // Accept only after the new CTS level remained stable for 10 ms.
                previousCts = ctsLevel;
                pendingCts = null;
                changed = true;
                changeCount++;
                ctsAcceptedEdgeElapsed = SystemClock.elapsedRealtime();
                boolean nextReceive = receiveOnHigh ? ctsLevel : !ctsLevel;
                logDiagnostic("CTS", "CTS-szintváltás: " + bit(ctsLevel)
                        + " | rádióvétel=" + (nextReceive ? "AKTÍV" : "KÉSZENLÉT"));
                ctsEdgeSeen = true;
                receiveDetected = nextReceive;

                if (papagajModeActive || papagajDtmfLearning) {
                    if (papagajAudioEngine != null) papagajAudioEngine.setReceive(nextReceive);
                    if (zelloPttDown) sendZelloPtt(false);
                } else if (nextReceive) {
                    radioCtsReceiveWasActive = true;
                    if (!zelloPttDown) sendZelloPtt(true);
                } else {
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
                }

                String stamp = new java.text.SimpleDateFormat("HH:mm:ss.SSS",
                        java.util.Locale.getDefault()).format(new java.util.Date());
                String oldText = eventLog.getText().toString();
                eventLog.setText(stamp + "  #" + changeCount + "  CTS="
                        + bit(ctsLevel) + " | RX=" + (receiveDetected ? "AKTÍV" : "INAKTÍV")
                        + "\n" + oldText);
            }
        }

        updateCtsDisplay(true, changed
                ? "CTS-szintváltás észlelve; Zello PTT frissítve."
                : (ctsEdgeSeen
                    ? "CTS figyelés aktív; nincs új szintváltás."
                    : "Alapállapot rögzítve; valódi CTS-szintváltásra vár."));
    }

    private void stopCtsPolling() {
        if (pollFuture != null) {
            pollFuture.cancel(true);
            pollFuture = null;
        }
        if (pollExecutor != null) {
            pollExecutor.shutdownNow();
            pollExecutor = null;
        }
    }

    private final BroadcastReceiver permissionReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (ACTION_USB_PERMISSION.equals(intent.getAction())) {
                if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                    usbPermissionPending = false;
                    usbPermissionRetryAfterElapsed = 0L;
                    refreshUsb();
                } else {
                    usbPermissionPending = false;
                    usbPermissionRetryAfterElapsed = SystemClock.elapsedRealtime() + 60000L;
                    setStatus(tr("USB-engedély megtagadva"));
                    updateButtons();
                }
            }
        }
    };

    private Ch9143BleUartEngine.Listener createBleUartListener() {
        return new Ch9143BleUartEngine.Listener() {
            @Override public void onDeviceFound(BluetoothDevice device, String name, int rssi) {
                String key;
                try { key = device.getAddress(); } catch (SecurityException e) { return; }
                if (!bleFoundDevices.containsKey(key)) {
                    bleFoundDevices.put(key, device);
                    logDiagnostic("BLE-UART", "CH914x adapter megtalálva: " + name + " (" + rssi + " dBm)");
                }
                if (!pendingBootBleAddress.isEmpty()
                        && pendingBootBleAddress.equalsIgnoreCase(key)) {
                    pendingBootBleAddress = "";
                    handler.removeCallbacks(bleReconnectWatchdog);
                    bleUartEngine.stopScan();
                    logDiagnostic("BLE-AUTO", "A korábban kiválasztott BLE-UART adapter megtalálva; automatikus csatlakozás indul.");
                    bleUartEngine.connect(device);
                }
            }
            @Override public void onConnected(String name) {
                handler.removeCallbacks(bleReconnectWatchdog);
                stopCtsPolling();
                // If USB was already selected, release its RTS before transferring
                // PTT ownership to the newly connected BLE adapter.
                if (hasUsbRadioConnection()) {
                    try {
                        synchronized (portLock) {
                            if (port != null && activeUartBackend != null)
                                usbUartEngine.setPtt(activeUartBackend, port, false, rtsActiveLow);
                        }
                    } catch (Exception e) {
                        logDiagnostic("USB-PTT-HIBA", "BLE-re váltáskor az USB RTS felengedése sikertelen: " + e.getMessage());
                    }
                }
                try { sendRadioPtt(false, "BLE csatlakozás – induló vételi készenlét"); }
                catch (Exception e) { logDiagnostic("BLE-RTS-HIBA", "A BLE adapter induló vételi állapota nem állítható be: " + e.getMessage()); }
                ctsBaselineSet = false;
                previousCts = null;
                pendingCts = null;
                receiveDetected = false;
                activeAdapterName = name + " BLE";
                updateAdapterBadge(activeAdapterName, true);
                setStatus("BLE-UART csatlakoztatva: " + name);
                logDiagnostic("BLE-UART", "BLE UART kapcsolat létrejött; minden rádiós PTT-funkció a BLE-adaptert használja. A USB-eszközfelismerés továbbra is aktív.");
                ensureGatewayServiceForBle();
                updateButtons();
            }
            @Override public void onDisconnected(String reason) {
                if (bleUartEngine == null || bleUartEngine.isConnected()) return;
                ctsBaselineSet = false;
                previousCts = null;
                pendingCts = null;
                receiveDetected = false;
                logDiagnostic("BLE-UART", reason);
                if (hasUsbRadioConnection()) {
                    activeAdapterName = activeUartBackend.getProfile().getDisplayName();
                    updateAdapterBadge(activeAdapterName, true);
                    try { sendRadioPtt(false, "BLE leválás utáni USB-visszaállás"); }
                    catch (Exception e) { logDiagnostic("USB-PTT-HIBA", "USB-visszaálláskor az RTS felengedése sikertelen: " + e.getMessage()); }
                    if (!isVoxHoldEnabled() && !gatewayShuttingDown) startCtsPolling();
                } else {
                    // There is no fallback transport. Release the Zello side and
                    // clear radio-TX timers so a lost BLE link cannot leave a
                    // logical PTT session latched.
                    receiveDetected = false;
                    releaseZelloPttIfNeeded();
                    handler.removeCallbacks(releasePlaybackRts);
                    handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
                    playbackGeneration++;
                    scheduledReleaseGeneration = -1L;
                    playbackPttActive = false;
                    activePlaybackConfigurations = 0;
                    hostPingActive = false;
                    handler.removeCallbacks(hostPingRelease);
                    rts = rtsActiveLow;
                    updateAdapterBadgeFromUsbList();
                    if (usbManager != null && !usbManager.getDeviceList().isEmpty()) {
                        handler.postDelayed(() -> {
                            if (!isBleRadioActive()) refreshUsb();
                        }, 300L);
                    }
                }
                if (gatewayPrefs != null
                        && gatewayPrefs.getBoolean("auto_start_on_boot", true)
                        && gatewayPrefs.getBoolean("ble_auto_reconnect_enabled", false)
                        && !gatewayShuttingDown) {
                    handler.removeCallbacks(bleReconnectWatchdog);
                    handler.postDelayed(bleReconnectWatchdog, 5000L);
                }
                updateButtons();
            }
            @Override public void onSerialData(byte[] data) {
                logDiagnostic("BLE-UART-RX", "BLE soros adat érkezett: " + data.length + " byte.");
            }
            @Override public void onCtsChanged(boolean asserted) {
                handler.post(() -> handleCtsSample(asserted, true));
            }
            @Override public void onRtsChanged(boolean transmit) {
                handler.post(() -> {
                    if (!isBleRadioActive()) return;
                    boolean changed = rts != (transmit ? !rtsActiveLow : rtsActiveLow);
                    rts = transmit ? !rtsActiveLow : rtsActiveLow;
                    updateButtons();
                    if (changed) appendRtsEvent();
                });
            }
            @Override public void onRtsWriteFailed(boolean transmit) {
                handler.post(() -> {
                    Boolean confirmed = bleUartEngine == null ? null : bleUartEngine.getConfirmedRtsTransmit();
                    if (confirmed != null) {
                        rts = confirmed ? !rtsActiveLow : rtsActiveLow;
                    }
                    logDiagnostic("BLE-RTS-HIBA", "A CH914x nem igazolta vissza a "
                            + (transmit ? "TX" : "RX") + " RTS-állapotot; a kijelzett állapot az utolsó sikeres visszaigazolás marad.");
                    updateButtons();
                });
            }
            @Override public void onError(String message) {
                logDiagnostic("BLE-UART-HIBA", message);
                setStatus(message);
            }
        };
    }

    private void ensureGatewayServiceForBle() {
        if (GatewayKeepAliveService.isServiceActive) return;
        try {
            Intent service = new Intent(this, GatewayKeepAliveService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
        } catch (Exception e) {
            logDiagnostic("BLE-UART-SZOLGÁLTATÁS", "A BLE háttérszolgáltatás nem indítható: " + e.getMessage());
        }
    }

    @Override public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra("boot_recovery", false)) {
            bootRecoveryPending = true;
            if (gatewayPrefs != null) gatewayPrefs.edit().putBoolean("boot_recovery_pending", false).apply();
        }
        if (UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(intent.getAction())) {
            handler.postDelayed(() -> refreshUsb(), 400L);
        }
        runBootRecoveryIfRequested();
    }

    private void runBootRecoveryIfRequested() {
        if (!bootRecoveryPending) return;
        bootRecoveryPending = false;
        handler.postDelayed(() -> {
            if (gatewayShuttingDown || isFinishing() || isDestroyed()) return;
            logDiagnostic("BOOT-HELYREÁLLÍTÁS", "Rendszerindítás utáni helyreállítás: USB-felismerés és mentett BLE-adapter keresése.");
            refreshUsb();
            startBootBleReconnect();
        }, 1200L);
    }

    private void startBootBleReconnect() {
        if (gatewayPrefs == null || !gatewayPrefs.getBoolean("auto_start_on_boot", true)
                || !gatewayPrefs.getBoolean("ble_auto_reconnect_enabled", false)
                || bleUartEngine == null || bleUartEngine.isConnected()) return;
        String address = gatewayPrefs.getString("ble_last_device_address", "");
        if (address == null || address.trim().isEmpty()) return;
        if (!hasBleRuntimePermissions()) {
            bootBleReconnectPendingAfterPermission = true;
            requestBlePermissions(false, false);
            return;
        }
        pendingBootBleAddress = address.trim();
        bleFoundDevices.clear();
        bleUartEngine.startScan();
        if (!bleUartEngine.isScanning()) {
            pendingBootBleAddress = "";
            logDiagnostic("BLE-AUTO", "Az automatikus BLE-keresés nem indult el; ellenőrizd a Bluetooth- és helymeghatározási beállításokat.");
            handler.postDelayed(bleReconnectWatchdog, 30000L);
            return;
        }
        handler.postDelayed(() -> {
            if (address.equalsIgnoreCase(pendingBootBleAddress)) {
                pendingBootBleAddress = "";
                if (bleUartEngine != null) bleUartEngine.stopScan();
                logDiagnostic("BLE-AUTO", "A korábban használt BLE-UART adapter 20 másodpercen belül nem található; újrapróbálkozás 30 másodperc múlva.");
                handler.postDelayed(bleReconnectWatchdog, 30000L);
            }
        }, 20000L);
    }

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        persistentLogger = new DiagnosticLogger(this);
        usbUartEngine = new UsbUartEngine(this);
        synchronized (MainActivity.class) {
            if (bleUartEngine == null) {
                // Defer listener registration until the shared controller exists.
                bleUartEngine = new Ch9143BleUartEngine(this, null);
            }
        }
        radioAdapterController = new RadioAdapterController(portLock,
                new RadioAdapterController.UsbAccess() {
                    @Override public UsbUartEngine getEngine() { return usbUartEngine; }
                    @Override public UsbSerialPort getPort() { return port; }
                    @Override public UsbUartAdapterBackend getBackend() { return activeUartBackend; }
                    @Override public boolean isReady() {
                        return port != null && usbConnection != null && activeUartBackend != null;
                    }
                }, bleUartEngine);
        bleUartEngine.setListener(createBleUartListener());
        voxHoldToneEngine = new VoxHoldToneEngine();
        gatewayPrefs = getSharedPreferences("orfeusz_gateway", MODE_PRIVATE);
        bootRecoveryPending = gatewayPrefs.getBoolean("boot_recovery_pending", false)
                || (getIntent() != null && getIntent().getBooleanExtra("boot_recovery", false));
        if (bootRecoveryPending) gatewayPrefs.edit().putBoolean("boot_recovery_pending", false).apply();
        if (gatewayPrefs.getBoolean("remote_access_enabled", false)) ensureRemoteAccessServer();
        boolean radioAppearance = gatewayPrefs.getBoolean("radio_appearance", false);
        setRequestedOrientation(radioAppearance
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR);
        receiveOnHigh = gatewayPrefs.getBoolean("cts_active_high", true);
        voxHoldToneEngine.setVolumePercent(gatewayPrefs.getInt("vox_hold_volume_percent", 5));
        rtsActiveLow = gatewayPrefs.getBoolean("rts_active_low", true);
        if (bleUartEngine != null && bleUartEngine.isConnected()) {
            Boolean restoredBleRts = bleUartEngine.getEffectiveRtsTransmit();
            if (restoredBleRts != null) rts = restoredBleRts ? !rtsActiveLow : rtsActiveLow;
        }
        rogerEnabled = gatewayPrefs.getBoolean("roger_enabled", true);
        selectedRogerTone = Math.max(0, Math.min(5, gatewayPrefs.getInt("roger_tone", 1)));
        radioToZelloConfirmEnabled = gatewayPrefs.getBoolean("radio_to_zello_confirm_enabled", false);
        radioToZelloConfirmTone = Math.max(0, Math.min(5, gatewayPrefs.getInt("radio_to_zello_confirm_tone", 1)));
        rtsReleaseDelayMs = gatewayPrefs.getInt("rts_release_delay_ms", (int) DEFAULT_RTS_RELEASE_DELAY_MS);
        rtsReleaseDelayMs = Math.max(MIN_RTS_RELEASE_DELAY_MS, Math.min(MAX_RTS_RELEASE_DELAY_MS, rtsReleaseDelayMs));
        weatherEngine = new WeatherEngine();
        hourlyAnnouncementEnabled = gatewayPrefs.getBoolean(PREF_STATION_ID_ENABLED, false);
        weatherAnnouncementEnabled = gatewayPrefs.getBoolean("weather_enabled", false);
        usbManager = (UsbManager) getSystemService(Context.USB_SERVICE);
        // App-defined USB permission broadcasts must stay private. System-originated
        // USB and DownloadManager broadcasts use exported receivers so OEM system
        // components can deliver them consistently on Android 13+.
        registerReceiverCompat(permissionReceiver, new IntentFilter(ACTION_USB_PERMISSION), false);
        IntentFilter usbFilter = new IntentFilter();
        usbFilter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
        usbFilter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        registerReceiverCompat(usbConnectionReceiver, usbFilter, true);
        registerReceiverCompat(updateDownloadReceiver,
                new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), true);
        // Zello broadcasts MESSAGE_STATE from its legacy-compatible package action.
        // Exported is required because the sender is the separate Zello application.
        registerReceiverCompat(zelloMessageStateReceiver,
                new IntentFilter(ACTION_ZELLO_MESSAGE_STATE), true);
        registerReceiverCompat(gatewayScheduleReceiver,
                new IntentFilter(ACTION_GATEWAY_SCHEDULE_STATE), false);
        usbReceiverRegistered = true;
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        registerVoxHeadsetDeviceCallback();
        buildUi();
        if (isBleRadioActive()) {
            activeAdapterName = "CH914x BLE";
            updateAdapterBadge(activeAdapterName, true);
            ensureGatewayServiceForBle();
            updateButtons();
        }
        // Always start the first-run permission flow after the UI is ready.
        // Do not depend on the optional DND reminder or another dialog.
        handler.postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) showPermissionGuideIfNeeded();
        }, 800L);
        if (gatewayPrefs.getBoolean("vox_hold_enabled", false)) {
            setZelloVoxForegroundService(true);
        }
        logDiagnostic("INFO", "Orfeusz Gateway " + AppVersion.VERSION_NAME + " elindult.");
        installAudioDiagnostics();
        startPlaybackMonitoring();
        refreshUsb();
        handler.postDelayed(usbReconnectWatchdog, 2000L);
        if (!isBleRadioActive() && !bootRecoveryPending)
            handler.postDelayed(this::startBootBleReconnect, 1200L);
        runBootRecoveryIfRequested();
        lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
        handler.postDelayed(hostHealthWatchdog, HOST_HEALTH_INTERVAL_MS);
        if (gatewayPrefs.getBoolean(PREF_GATEWAY_SCHEDULE_STANDBY, false)) applyScheduledStandbyState(true);
        if (hourlyAnnouncementEnabled || weatherAnnouncementEnabled) {
            logDiagnostic("TTS", "Óránkénti TTS aktív; az utolsó adás óta eltelt idő visszaállítása.");
            initializeHourlyTts();
            scheduleHourlyAnnouncementRemaining("alkalmazásindítás");
        }
    }



    /** Registers dynamic receivers with explicit export state on Android 13+. */
    private void registerReceiverCompat(BroadcastReceiver receiver, IntentFilter filter,
                                        boolean exported) {
        if (Build.VERSION.SDK_INT >= 33) {
            int flags = exported ? Context.RECEIVER_EXPORTED : Context.RECEIVER_NOT_EXPORTED;
            registerReceiver(receiver, filter, flags);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    private boolean isBatteryOptimizationIgnored() {
        if (Build.VERSION.SDK_INT < 23) return true;
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private boolean notificationsEnabled() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        return nm == null || nm.areNotificationsEnabled();
    }

    private boolean hasNotificationPermission() {
        return Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void showPermissionGuideIfNeeded() {
        if (isFinishing() || permissionGuideActive) return;
        boolean missing = checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                || !isBatteryOptimizationIgnored() || !notificationsEnabled() || !hasNotificationPermission()
                || !hasBleRuntimePermissions();
        if (!missing) {
            handler.postDelayed(this::showWeatherLocationPermissionOnStartup, 350L);
            return;
        }

        permissionGuideActive = true;
        showPermissionGuideStep(0);
    }

    private void showPermissionGuideStep(final int step) {
        if (isFinishing()) { permissionGuideActive = false; return; }
        final String title = tr("Az Orfeusz Gateway engedélyei");
        if (step == 0) {
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(tr("Az Orfeusz Gateway zavartalan működéséhez ellenőrizzük az Android engedélyeit."))
                    .setPositiveButton(tr("KÖVETKEZŐ"), (d, w) -> showPermissionGuideStep(1))
                    .setNegativeButton(tr("KÉSŐBB"), (d, w) -> {
                        permissionGuideActive = false;
                        handler.postDelayed(this::showWeatherLocationPermissionOnStartup, 350L);
                    })
                    .setCancelable(false).show();
            return;
        }
        if (step == 1) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                showPermissionGuideStep(2);
                return;
            }
            boolean canAskSystem = !gatewayPrefs.getBoolean("microphone_permission_requested", false)
                    || shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO);
            new AlertDialog.Builder(this).setTitle(title)
                    .setMessage(tr("Mikrofonengedély") + "\n\n" +
                            tr("A mikrofonengedély a Papagáj mód rádióhang-rögzítéséhez szükséges."))
                    .setPositiveButton(canAskSystem ? tr("ENGEDÉLYEZÉS") : tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> {
                        if (canAskSystem) {
                            gatewayPrefs.edit().putBoolean("microphone_permission_requested", true).apply();
                            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_PAPAGAJ_AUDIO_PERMISSION);
                        } else {
                            permissionGuideResumeStep = 2;
                            openAppDetailsSettings();
                        }
                    })
                    .setNegativeButton(tr("KÉSŐBB"), (d, w) -> showPermissionGuideStep(2))
                    .setCancelable(false).show();
            return;
        }
        if (step == 2) {
            if (notificationsEnabled() && hasNotificationPermission()) { showPermissionGuideStep(3); return; }
            String explanation = tr("Az állandó előtérszolgáltatás-értesítés jelzi, hogy a Gateway fut a háttérben. Android 13 és újabb rendszereken ehhez külön értesítési engedély szükséges.");
            if (Build.VERSION.SDK_INT >= 33 && !hasNotificationPermission()) {
                new AlertDialog.Builder(this).setTitle(title)
                        .setMessage(tr("Értesítések") + "\n\n" + explanation)
                        .setPositiveButton(tr("ENGEDÉLYEZÉS"), (d, w) ->
                                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                                        REQUEST_GATEWAY_NOTIFICATION_PERMISSION))
                        .setNegativeButton(tr("KÉSŐBB"), (d, w) -> showPermissionGuideStep(3))
                        .setCancelable(false).show();
            } else {
                new AlertDialog.Builder(this).setTitle(title)
                        .setMessage(tr("Értesítések") + "\n\n" + explanation)
                        .setPositiveButton(tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> {
                            try {
                                Intent i = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                                i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
                                startActivity(i);
                            } catch (Exception ignored) { openAppDetailsSettings(); }
                            permissionGuideResumeStep = 3;
                        })
                        .setNegativeButton(tr("KÉSŐBB"), (d, w) -> showPermissionGuideStep(3))
                        .setCancelable(false).show();
            }
            return;
        }
        if (step == 3) {
            if (hasBleRuntimePermissions()) { showPermissionGuideStep(4); return; }
            String[] missingBle = getMissingBlePermissions();
            boolean canAskBle = canRequestBlePermissions(missingBle);
            String bluetoothExplanation = Build.VERSION.SDK_INT >= 31
                    ? "Android 12 és újabb rendszereken a BLE-UART eszközök kereséséhez Bluetooth-keresési és csatlakozási engedély szükséges."
                    : "Android 6–11 rendszereken a BLE-UART kereséséhez helymeghatározási engedély szükséges; az alkalmazás ezt kizárólag a közeli BLE-adapterek felismeréséhez használja.";
            new AlertDialog.Builder(this).setTitle(title)
                    .setMessage(tr("Bluetooth / BLE-UART engedély") + "\n\n" + tr(bluetoothExplanation))
                    .setPositiveButton(canAskBle ? tr("ENGEDÉLYEZÉS") : tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> {
                        if (canAskBle) requestBlePermissions(false, true);
                        else {
                            permissionGuideResumeStep = 4;
                            openAppDetailsSettings();
                        }
                    })
                    .setNegativeButton(tr("KÉSŐBB"), (d, w) -> showPermissionGuideStep(4))
                    .setCancelable(false).show();
            return;
        }
        if (step == 4) {
            if (isBatteryOptimizationIgnored()) { showPermissionGuideStep(5); return; }
            new AlertDialog.Builder(this).setTitle(title)
                    .setMessage(tr("MIÉRT SZÜKSÉGES?") + "\n\n" + tr("Akkumulátorhasználat") + "\n" +
                            tr("Az akkumulátor-optimalizálás korlátozhatja vagy leállíthatja a háttérműködést. Engedélyezd, hogy az Android ne optimalizálja az Orfeusz Gateway akkumulátorhasználatát."))
                    .setPositiveButton(tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> {
                        try {
                            if (Build.VERSION.SDK_INT >= 23) {
                                Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                                i.setData(Uri.parse("package:" + getPackageName()));
                                startActivity(i);
                            }
                        } catch (Exception e) { openAppDetailsSettings(); }
                        permissionGuideResumeStep = 5;
                    })
                    .setNegativeButton(tr("KÉSŐBB"), (d, w) -> showPermissionGuideStep(5))
                    .setCancelable(false).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle(title)
                .setMessage(tr("USB-INTERFÉSZ") + "\n\n" +
                        tr("Az USB-interfész engedélyét az Android minden új eszköz csatlakoztatásakor külön kéri. Ezt itt nem lehet előre megadni; csatlakoztatáskor fogadd el a rendszerablakot.") +
                        (isBatteryOptimizationIgnored() ? "" : "\n\n" + tr("Az akkumulátor-optimalizálás mellőzése nincs engedélyezve. A háttérműködés korlátozott lehet.")) +
                        (notificationsEnabled() ? "" : "\n\n" + tr("Az értesítések le vannak tiltva. Engedélyezd őket az alkalmazás beállításaiban.")))
                .setPositiveButton(tr("KÉSZ"), (d, w) -> {
                    permissionGuideActive = false;
                    handler.postDelayed(this::showWeatherLocationPermissionOnStartup, 350L);
                })
                .setCancelable(false).show();
    }

    private void showPermissionReminder() {
        // The guide is offered again on the next app start while a required permission is missing.
    }

    private void openAppDetailsSettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception ignored) { }
    }

    private String getLanguage() {
        String saved = gatewayPrefs.getString("ui_language", "");
        if (!saved.isEmpty()) return saved;
        String device = java.util.Locale.getDefault().getLanguage();
        if ("hu".equals(device) || "de".equals(device) || "ru".equals(device) || "en".equals(device)) return device;
        return "en";
    }

    private String tr(String hu) {
        String lang = getLanguage();
        if ("hu".equals(lang)) return hu;
        java.util.Map<String, String[]> dict = new java.util.HashMap<>();
        dict.put("6. A teljes beállítási útmutató a távoli felügyeleti felületen is bármikor elérhető: Beállítások → VOX → Zello VOX – beállítási segédlet.", new String[]{"6. The complete setup guide is also available anytime in the remote management interface: Settings → VOX → Zello VOX – setup guide.", "6. Die vollständige Einrichtungsanleitung ist jederzeit auch in der Remote-Verwaltungsoberfläche verfügbar: Einstellungen → VOX → Zello-VOX – Einrichtungsanleitung.", "6. Полная инструкция по настройке также доступна в любое время в интерфейсе удалённого управления: Настройки → VOX → Руководство по настройке Zello VOX."});
        dict.put("⚠ FIGYELEM! – ZELLO VOX BEÁLLÍTÁS", new String[]{"⚠ WARNING! – ZELLO VOX SETUP", "⚠ ACHTUNG! – ZELLO-VOX-EINRICHTUNG", "⚠ ВНИМАНИЕ! – НАСТРОЙКА ZELLO VOX"});
        dict.put("1. A telefon Ne zavarjanak (DND) módját KAPCSOLD KI.", new String[]{"1. TURN OFF the phone’s Do Not Disturb (DND) mode.", "1. Schalte den Nicht-stören-Modus (DND) des Telefons AUS.", "1. ВЫКЛЮЧИТЕ режим «Не беспокоить» (DND) на телефоне."});
        dict.put("A Zello DND módban nem játssza le a jelzőhangokat, csak a szöveges értesítést. A VOX Starter hangnak hallhatóan le kell játszódnia.", new String[]{"In DND mode, Zello does not play alert sounds; it only shows text notifications. The VOX Starter sound must be audible.", "Im DND-Modus spielt Zello keine Hinweistöne ab, sondern zeigt nur Textbenachrichtigungen. Der VOX-Starter-Ton muss hörbar sein.", "В режиме DND Zello не воспроизводит сигналы, а показывает только текстовые уведомления. Звук VOX Starter должен быть слышен."});
        dict.put("2. A Zello alkalmazásban állítsd be a VOX Starter hangot: Beállítások → Értesítések → Bejövő üzenet. A hangfájlt előtte töltsd le az Orfeusz Gateway VOX beállításainál.", new String[]{"2. In Zello, set the VOX Starter sound under Settings → Notifications → Incoming message. First download the sound file in Orfeusz Gateway VOX settings.", "2. Stelle in Zello den VOX-Starter-Ton unter Einstellungen → Benachrichtigungen → Eingehende Nachricht ein. Lade die Audiodatei zuvor in den VOX-Einstellungen von Orfeusz Gateway herunter.", "2. В Zello выберите звук VOX Starter: Настройки → Уведомления → Входящее сообщение. Сначала скачайте аудиофайл в настройках VOX Orfeusz Gateway."});
        dict.put("3. A csengőhang hangerejét állítsd maximumra. A megerősítés után megnyitom a telefon csengőhang-hangerő paneljét. A VOX Starter ezen a hangcsatornán szólal meg.", new String[]{"3. Set ringtone volume to maximum. After confirmation, the phone’s ringtone-volume panel will open. VOX Starter uses this audio stream.", "3. Stelle die Klingeltonlautstärke auf Maximum. Nach der Bestätigung wird der Lautstärkeregler für Klingeltöne geöffnet. VOX Starter verwendet diesen Audiokanal.", "3. Установите максимальную громкость звонка. После подтверждения откроется панель громкости звонка. VOX Starter воспроизводится через этот аудиоканал."});
        dict.put("4. Az értesítések hangját NÉMÍTSD EL, hogy más alkalmazások értesítései ne indítsanak véletlenül rádióadást. A Zello bejövő üzenethez kiválasztott VOX Starter hang maradjon beállítva.", new String[]{"4. MUTE notification sounds so notifications from other apps cannot accidentally trigger radio transmission. Keep the selected VOX Starter sound enabled for incoming Zello messages.", "4. SCHALTE Benachrichtigungstöne STUMM, damit Meldungen anderer Apps nicht versehentlich eine Funkübertragung auslösen. Der für eingehende Zello-Nachrichten ausgewählte VOX-Starter-Ton muss aktiviert bleiben.", "4. ОТКЛЮЧИТЕ звуки уведомлений, чтобы уведомления других приложений случайно не запускали передачу по радио. Для входящих сообщений Zello звук VOX Starter должен остаться включённым."});
        dict.put("5. Ellenőrizd a Zello VOX érzékenységét, aktiválási idejét és elengedési idejét. A rádió saját VOX funkcióját is kapcsold be. A Zello VOX bekapcsolása előtt az Orfeusz Gateway felületén indítsd el az adásfenntartó jel tesztjét. Állítsd be a hangerőt úgy, hogy a rádió saját VOX-a stabilan nyitva maradjon. Csak a sikeres teszt után kapcsold be a Zello VOX-ot. A rádió → Zello irány indítását a Zello saját VOX-a végzi.", new String[]{"5. Before enabling Zello VOX, start the hold-tone test in Orfeusz Gateway. Adjust the volume until the radio’s VOX stays reliably active. Enable Zello VOX only after the test succeeds. Then check Zello VOX sensitivity, activation and release times. The radio’s own VOX must also be enabled.", "5. Starte vor dem Aktivieren der Zello-VOX den Test des Haltesignals in Orfeusz Gateway. Stelle die Lautstärke so ein, dass die VOX des Funkgeräts zuverlässig geöffnet bleibt. Aktiviere Zello VOX erst nach erfolgreichem Test. Prüfe anschließend Empfindlichkeit, Aktivierungs- und Haltezeit. Die VOX des Funkgeräts muss ebenfalls aktiviert sein.", "5. Перед включением Zello VOX запустите проверку сигнала удержания передачи в Orfeusz Gateway. Настройте громкость так, чтобы VOX радиостанции оставалась стабильно активной. Включайте Zello VOX только после успешной проверки. Затем настройте чувствительность, время срабатывания и отпускания. Собственная VOX радиостанции также должна быть включена."});
        dict.put("Mégse", new String[]{"Cancel", "Abbrechen", "Отмена"});
        dict.put("Bluetooth / BLE-UART engedély", new String[]{"Bluetooth / BLE-UART permission", "Bluetooth-/BLE-UART-Berechtigung", "Разрешение Bluetooth / BLE-UART"});
        dict.put("Bluetooth engedély", new String[]{"Bluetooth permission", "Bluetooth-Berechtigung", "Разрешение Bluetooth"});
        dict.put("Android 12 és újabb rendszereken a BLE-UART eszközök kereséséhez Bluetooth-keresési és csatlakozási engedély szükséges.", new String[]{"On Android 12 and newer, Bluetooth scan and connect permissions are required to discover BLE-UART devices.", "Unter Android 12 und neuer sind Bluetooth-Such- und Verbindungsberechtigungen erforderlich, um BLE-UART-Geräte zu finden.", "В Android 12 и новее для поиска BLE-UART-устройств требуются разрешения на поиск и подключение Bluetooth."});
        dict.put("Android 6–11 rendszereken a BLE-UART kereséséhez helymeghatározási engedély szükséges; az alkalmazás ezt kizárólag a közeli BLE-adapterek felismeréséhez használja.", new String[]{"On Android 6–11, location permission is required for BLE-UART scanning; the app uses it only to discover nearby BLE adapters.", "Unter Android 6–11 ist für die BLE-UART-Suche eine Standortberechtigung erforderlich; die App verwendet sie ausschließlich zum Erkennen nahegelegener BLE-Adapter.", "В Android 6–11 для поиска BLE-UART требуется разрешение на местоположение; приложение использует его только для обнаружения BLE-адаптеров поблизости."});
        dict.put("A Bluetooth-engedély korábban elutasításra került. Az Orfeusz Gateway alkalmazásbeállításaiban engedélyezd a Bluetooth-hozzáférést.", new String[]{"Bluetooth permission was previously denied. Enable Bluetooth access in Orfeusz Gateway app settings.", "Die Bluetooth-Berechtigung wurde zuvor abgelehnt. Aktiviere den Bluetooth-Zugriff in den App-Einstellungen von Orfeusz Gateway.", "Ранее в разрешении Bluetooth было отказано. Разрешите доступ Bluetooth в настройках приложения Orfeusz Gateway."});
        dict.put("A BLE-UART használatához Bluetooth-engedély szükséges.", new String[]{"Bluetooth permission is required to use BLE-UART.", "Für die Nutzung von BLE-UART ist eine Bluetooth-Berechtigung erforderlich.", "Для использования BLE-UART требуется разрешение Bluetooth."});
        dict.put("A Bluetooth-engedély továbbra sincs megadva.", new String[]{"Bluetooth permission is still not granted.", "Die Bluetooth-Berechtigung wurde weiterhin nicht erteilt.", "Разрешение Bluetooth по-прежнему не предоставлено."});
        dict.put("Értettem, bekapcsolás", new String[]{"Understood, enable", "Verstanden, aktivieren", "Понятно, включить"});
        dict.put("Időjárás-bemondás", new String[]{"Weather announcement", "Wetteransage", "Объявление погоды"});
        dict.put("Időjárás-bemondás engedélyezése", new String[]{"Enable weather announcement", "Wetteransage aktivieren", "Включить объявление погоды"});
        dict.put("Az időjárás lekérése friss GPS/hálózati helyadatot kér (legfeljebb 30 másodpercig), majd az Open-Meteo adatait olvassa fel.", new String[]{"Weather requests a fresh GPS/network location (up to 30 seconds), then reads Open-Meteo data aloud.", "Das Wetter fordert einen aktuellen GPS-/Netzwerkstandort an (bis zu 30 Sekunden) und liest anschließend die Open-Meteo-Daten vor.", "Погода запрашивает актуальное местоположение GPS/сети (до 30 секунд), а затем озвучивает данные Open-Meteo."});
        dict.put("Az időjárás-bemondás be van kapcsolva, de az Orfeusz Gateway nem kapott helymeghatározási engedélyt. A helyadat szükséges az aktuális időjárás lekéréséhez. Engedélyezed a hozzáférést?", new String[]{"Weather announcements are enabled, but Orfeusz Gateway does not have location permission. Location access is required to fetch current weather. Allow access?", "Die Wetteransage ist aktiviert, aber Orfeusz Gateway hat keine Standortberechtigung. Der Standort wird benötigt, um das aktuelle Wetter abzurufen. Zugriff erlauben?", "Объявление погоды включено, но у Orfeusz Gateway нет разрешения на геолокацию. Доступ к местоположению необходим для получения текущей погоды. Разрешить доступ?"});
        dict.put("Az időjárás-bemondás be van kapcsolva, de a készülék helymeghatározása ki van kapcsolva. Kapcsold be a GPS vagy hálózati helymeghatározást az aktuális időjárás lekéréséhez.", new String[]{"Weather announcements are enabled, but device location services are turned off. Enable GPS or network location to fetch current weather.", "Die Wetteransage ist aktiviert, aber die Standortdienste des Geräts sind ausgeschaltet. Aktiviere GPS oder Netzwerkstandort, um das aktuelle Wetter abzurufen.", "Объявление погоды включено, но службы геолокации устройства отключены. Включите GPS или сетевое местоположение, чтобы получить текущую погоду."});
        dict.put("HELYADAT-ENGEDÉLY", new String[]{"LOCATION PERMISSION", "STANDORTBERECHTIGUNG", "РАЗРЕШЕНИЕ НА МЕСТОПОЛОЖЕНИЕ"});
        dict.put("A helymeghatározási engedély hiányzik. Az időjárás-bemondás addig nem működik, amíg az engedélyt meg nem adod.", new String[]{"Location permission is missing. Weather announcements cannot work until permission is granted.", "Die Standortberechtigung fehlt. Die Wetteransage funktioniert erst, wenn die Berechtigung erteilt wurde.", "Отсутствует разрешение на местоположение. Объявление погоды не будет работать, пока разрешение не будет предоставлено."});
        dict.put("Időjárás lekérése és felolvasása", new String[]{"Fetch and read weather", "Wetter abrufen und vorlesen", "Получить и озвучить погоду"});
        dict.put("Közös TTS felolvasási késleltetés", new String[]{"Global TTS announcement delay", "Gemeinsame TTS-Verzögerung", "Общая задержка озвучивания TTS"});
        dict.put("Előbb engedélyezd az időjárás-bemondást.", new String[]{"Enable weather announcements first.", "Aktiviere zuerst die Wetteransage.", "Сначала включите объявление погоды."});
        dict.put("Nincs elérhető helyadat. Kapcsold be a helymeghatározást, majd próbáld újra.", new String[]{"No location is available. Enable location services and try again.", "Kein Standort verfügbar. Aktiviere die Standortdienste und versuche es erneut.", "Местоположение недоступно. Включите геолокацию и повторите попытку."});
        dict.put("Nincs elérhető helyadat. Kapcsold be a helymeghatározást, majd próbáld újra.", new String[]{"No recent location is available. Enable location services and try again.", "Kein letzter Standort verfügbar. Aktiviere die Standortdienste und versuche es erneut.", "Нет последнего местоположения. Включите геолокацию и повторите попытку."});
        dict.put("Időjárási adatok lekérése…", new String[]{"Fetching weather data…", "Wetterdaten werden abgerufen…", "Получение данных о погоде…"});
        dict.put("Az időjárás lekérése nem sikerült: ", new String[]{"Weather request failed: ", "Wetterabfrage fehlgeschlagen: ", "Не удалось получить погоду: "});
        dict.put("A helyadat nem érhető el.", new String[]{"Location is unavailable.", "Standort nicht verfügbar.", "Местоположение недоступно."});
        dict.put("A TTS-motor nem indult el.", new String[]{"The TTS engine failed to start.", "Die TTS-Engine konnte nicht gestartet werden.", "Не удалось запустить движок TTS."});
        dict.put("A helymeghatározási engedély nélkül az időjárás nem kérhető le.", new String[]{"Weather cannot be fetched without location permission.", "Ohne Standortberechtigung kann das Wetter nicht abgerufen werden.", "Без разрешения на геолокацию нельзя получить погоду."});
        dict.put("Óránkénti állomásazonosító", new String[]{"Hourly station announcement", "Stündliche Stationsansage", "Ежечасное объявление станции"});
        dict.put("BE", new String[]{"ON", "EIN", "ВКЛ"});
        dict.put("KI", new String[]{"OFF", "AUS", "ВЫКЛ"});
        dict.put("Óránkénti automatikus bemondás", new String[]{"Automatic hourly announcement", "Automatische stündliche Ansage", "Автоматическое ежечасное объявление"});
        dict.put("A bemondás nyelve", new String[]{"Announcement language", "Sprache der Ansage", "Язык объявления"});
        dict.put("A bemondás szövege nem lehet üres.", new String[]{"The announcement text cannot be empty.", "Der Ansagetext darf nicht leer sein.", "Текст объявления не может быть пустым."});
        dict.put("Bemondandó szöveg", new String[]{"Announcement text", "Ansagetext", "Текст объявления"});
        dict.put("Magyar szöveg", new String[]{"Hungarian text", "Ungarischer Text", "Текст на венгерском"});
        dict.put("Angol szöveg", new String[]{"English text", "Englischer Text", "Текст на английском"});
        dict.put("Német szöveg", new String[]{"German text", "Deutscher Text", "Текст на немецком"});
        dict.put("Orosz szöveg", new String[]{"Russian text", "Russischer Text", "Текст на русском"});
        dict.put("Legfeljebb 160 karakter. A bemondás az utolsó adás befejezésétől számított 60 perc után indul.", new String[]{"Maximum 160 characters. The announcement starts 60 minutes after the last transmission ends.", "Maximal 160 Zeichen. Die Ansage startet 60 Minuten nach Ende der letzten Sendung.", "Не более 160 символов. Объявление запускается через 60 минут после окончания последней передачи."});
        dict.put("Próba bemondás", new String[]{"Test announcement", "Ansage testen", "Проверить объявление"});
        dict.put("A kiválasztott nyelvhez nincs telepített TTS-hang. Telepítsd a nyelvi hangadatokat az Android szövegfelolvasási beállításaiban.", new String[]{"No TTS voice is installed for the selected language. Install its voice data in Android Text-to-Speech settings.", "Für die ausgewählte Sprache ist keine TTS-Stimme installiert. Installiere die Sprachdaten in den Android-TTS-Einstellungen.", "Для выбранного языка не установлен голос TTS. Установите голосовые данные в настройках синтеза речи Android."});
        dict.put("Az óránkénti bemondás csak csatlakoztatott USB-interfésszel és elérhető TTS-hanggal használható.", new String[]{"Hourly announcements require a connected USB interface and an available TTS voice.", "Stündliche Ansagen benötigen eine angeschlossene USB-Schnittstelle und eine verfügbare TTS-Stimme.", "Для ежечасных объявлений требуется подключённый USB-интерфейс и доступный голос TTS."});
        dict.put("A bemondás idejére az életjel-ping kikapcsol. Kikapcsolt bemondásnál a korábbi életjel-ping működik.", new String[]{"The keep-alive ping is disabled while this feature is enabled. When announcements are off, the existing keep-alive ping remains active.", "Bei aktivierter Ansage wird der Keep-Alive-Ping deaktiviert. Bei ausgeschalteter Ansage bleibt der bisherige Ping aktiv.", "При включённом объявлении контрольный ping отключается. При выключенном объявлении прежний ping продолжает работать."});
        dict.put("Az Orfeusz Gateway zavartalan működéséhez ellenőrizzük az Android engedélyeit.", new String[]{"We will check the Android permissions required for Orfeusz Gateway to run reliably.", "Wir prüfen die Android-Berechtigungen, die für einen zuverlässigen Betrieb von Orfeusz Gateway erforderlich sind.", "Проверим разрешения Android, необходимые для стабильной работы Orfeusz Gateway."});
        dict.put("Az Orfeusz Gateway engedélyei", new String[]{"Orfeusz Gateway permissions", "Berechtigungen für Orfeusz Gateway", "Разрешения Orfeusz Gateway"});
        dict.put("MIÉRT SZÜKSÉGES?", new String[]{"WHY IS THIS NEEDED?", "WARUM IST DAS ERFORDERLICH?", "ЗАЧЕМ ЭТО НУЖНО?"});
        dict.put("Mikrofon", new String[]{"Microphone", "Mikrofon", "Микрофон"});
        dict.put("A mikrofonengedély szükséges az Android hangkezelési hozzáféréséhez, amelyet a Gateway a rádiós hangfolyamat működtetéséhez használ. A rendszer csak jóváhagyás után engedi ezt a hozzáférést.", new String[]{"The microphone permission is required for Android audio access used by the Gateway's radio audio workflow. Android allows this access only after your approval.", "Die Mikrofonberechtigung ermöglicht den Android-Audiozugriff, den das Gateway für die Funk-Audioverarbeitung benötigt. Android erlaubt diesen Zugriff erst nach deiner Zustimmung.", "Разрешение на микрофон необходимо для доступа к аудиосистеме Android, который шлюз использует для обработки радиозвука. Android разрешает доступ только после вашего подтверждения."});
        dict.put("Értesítések", new String[]{"Notifications", "Benachrichtigungen", "Уведомления"});
        dict.put("Az állandó előtérszolgáltatás-értesítés jelzi, hogy a Gateway fut a háttérben. Ha az értesítések tiltva vannak, a működés állapotát nem látod megfelelően.", new String[]{"The ongoing foreground-service notification shows that the Gateway is running in the background. If notifications are disabled, you may not see its operating status.", "Die permanente Benachrichtigung des Vordergrunddienstes zeigt an, dass das Gateway im Hintergrund läuft. Sind Benachrichtigungen deaktiviert, ist der Betriebsstatus nicht sichtbar.", "Постоянное уведомление службы переднего плана показывает, что шлюз работает в фоновом режиме. Если уведомления отключены, состояние работы не будет отображаться."});
        dict.put("Akkumulátorhasználat", new String[]{"Battery usage", "Akkuverbrauch", "Использование батареи"});
        dict.put("Az akkumulátor-optimalizálás korlátozhatja vagy leállíthatja a háttérműködést. Engedélyezd, hogy az Android ne optimalizálja az Orfeusz Gateway akkumulátorhasználatát.", new String[]{"Battery optimization may restrict or stop background operation. Allow Android to exclude Orfeusz Gateway from battery optimization.", "Die Akkuoptimierung kann den Hintergrundbetrieb einschränken oder beenden. Erlaube Android, Orfeusz Gateway von der Akkuoptimierung auszunehmen.", "Оптимизация батареи может ограничить или остановить работу в фоновом режиме. Разрешите Android не применять оптимизацию батареи к Orfeusz Gateway."});
        dict.put("USB-INTERFÉSZ", new String[]{"USB INTERFACE", "USB-SCHNITTSTELLE", "USB-ИНТЕРФЕЙС"});
        dict.put("Az USB-interfész engedélyét az Android minden új eszköz csatlakoztatásakor külön kéri. Ezt itt nem lehet előre megadni; csatlakoztatáskor fogadd el a rendszerablakot.", new String[]{"Android requests USB access separately whenever a new interface is connected. It cannot be granted in advance here; approve the Android dialog when the interface is connected.", "Android fragt beim Anschließen einer neuen Schnittstelle separat nach dem USB-Zugriff. Diese Berechtigung kann hier nicht vorab erteilt werden; bestätige den Systemdialog beim Anschließen.", "При подключении нового интерфейса Android отдельно запрашивает доступ к USB. Выдать это разрешение заранее нельзя — подтвердите системный запрос при подключении."});
        dict.put("BEÁLLÍTÁSOK MEGNYITÁSA", new String[]{"OPEN SETTINGS", "EINSTELLUNGEN ÖFFNEN", "ОТКРЫТЬ НАСТРОЙКИ"});
        dict.put("ENGEDÉLYEZÉS", new String[]{"ALLOW", "ZULASSEN", "РАЗРЕШИТЬ"});
        dict.put("KÖVETKEZŐ", new String[]{"NEXT", "WEITER", "ДАЛЕЕ"});
        dict.put("KÉSZ", new String[]{"DONE", "FERTIG", "ГОТОВО"});
        dict.put("KÉSŐBB", new String[]{"LATER", "SPÄTER", "ПОЗЖЕ"});
        dict.put("Az értesítések le vannak tiltva. Engedélyezd őket az alkalmazás beállításaiban.", new String[]{"Notifications are disabled. Enable them in the app settings.", "Benachrichtigungen sind deaktiviert. Aktiviere sie in den App-Einstellungen.", "Уведомления отключены. Включите их в настройках приложения."});
        dict.put("Az akkumulátor-optimalizálás mellőzése nincs engedélyezve. A háttérműködés korlátozott lehet.", new String[]{"Battery optimization exemption is not enabled. Background operation may be restricted.", "Die Ausnahme von der Akkuoptimierung ist nicht aktiviert. Der Hintergrundbetrieb kann eingeschränkt sein.", "Исключение из оптимизации батареи не включено. Работа в фоновом режиме может быть ограничена."});
        dict.put("A mikrofonengedély hiányzik. A hangkezelés nem működhet megfelelően.", new String[]{"Microphone permission is missing. Audio handling may not work correctly.", "Die Mikrofonberechtigung fehlt. Die Audioverarbeitung funktioniert möglicherweise nicht richtig.", "Отсутствует разрешение на микрофон. Обработка звука может работать неправильно."});

        dict.put("Beépített frissítéskereső", new String[]{"Built-in update checker", "Integrierte Update-Suche", "Встроенная проверка обновлений"});
        dict.put("Elérhető verzió és változáslista megjelenítése", new String[]{"Display available version and release notes", "Anzeige der verfügbaren Version und Versionshinweise", "Отображение доступной версии и списка изменений"});
        dict.put("Magyar, angol, német és orosz felület", new String[]{"Hungarian, English, German and Russian interface", "Ungarische, englische, deutsche und russische Oberfläche", "Интерфейс на венгерском, английском, немецком и русском языках"});
        dict.put("FRISSÍTÉS KERESÉSE", new String[]{"CHECK FOR UPDATES", "NACH UPDATES SUCHEN", "ПРОВЕРИТЬ ОБНОВЛЕНИЯ"});
        dict.put("Frissítések keresése…", new String[]{"Checking for updates…", "Suche nach Updates…", "Проверка обновлений…"});
        dict.put("Nincs új verzió. Az alkalmazás naprakész.", new String[]{"No new version. The app is up to date.", "Keine neue Version. Die App ist aktuell.", "Новой версии нет. Приложение обновлено."});
        dict.put("KORÁBBI VERZIÓK", new String[]{"PREVIOUS VERSIONS", "ÄLTERE VERSIONEN", "ПРЕДЫДУЩИЕ ВЕРСИИ"});
        dict.put("Korábbi kiadások betöltése…", new String[]{"Loading previous releases…", "Frühere Versionen werden geladen…", "Загрузка предыдущих выпусков…"});
        dict.put("Nincs elérhető korábbi APK-kiadás.", new String[]{"No previous APK releases are available.", "Keine früheren APK-Versionen verfügbar.", "Предыдущие версии APK недоступны."});
        dict.put("Korábbi verzió letöltése", new String[]{"Download previous version", "Frühere Version herunterladen", "Скачать предыдущую версию"});
        dict.put("FIGYELEM – VISSZAÁLLÍTÁS", new String[]{"WARNING – ROLLBACK", "ACHTUNG – ROLLBACK", "ВНИМАНИЕ – ОТКАТ"});
        dict.put("A kiválasztott verzió régebbi a jelenleginél. A letöltés után el kell távolítanod a jelenlegi Orfeusz Gateway alkalmazást, majd a Letöltések mappából telepítheted a korábbi APK-t. Az eltávolítás törölheti az alkalmazás helyi adatait és beállításait. A visszaállítás csak azonos aláírású APK-val lehetséges.", new String[]{"The selected version is older than the installed one. After downloading, uninstall the current Orfeusz Gateway app, then install the older APK from Downloads. Uninstalling may erase local app data and settings. Rollback requires an APK signed with the same certificate.", "Die ausgewählte Version ist älter als die installierte. Deinstalliere nach dem Download die aktuelle Orfeusz-Gateway-App und installiere anschließend die ältere APK aus dem Download-Ordner. Dabei können lokale Daten und Einstellungen gelöscht werden. Der Rollback erfordert dieselbe Signatur.", "Выбранная версия старее установленной. После загрузки удалите текущую версию Orfeusz Gateway, затем установите старый APK из папки «Загрузки». При удалении могут быть потеряны локальные данные и настройки. Для отката требуется APK с той же подписью."});
        dict.put("LETÖLTÉS ÉS VISSZAÁLLÍTÁS", new String[]{"DOWNLOAD AND ROLLBACK", "HERUNTERLADEN UND ZURÜCKSETZEN", "СКАЧАТЬ И ВЕРНУТЬСЯ"});
        dict.put("A korábbi APK letöltése befejeződött. Most távolítsd el a jelenlegi alkalmazást, majd nyisd meg a Letöltések mappában a letöltött APK-t a telepítéshez.", new String[]{"The previous APK has finished downloading. Uninstall the current app, then open the downloaded APK in Downloads to install it.", "Der Download der älteren APK ist abgeschlossen. Deinstalliere jetzt die aktuelle App und öffne anschließend die heruntergeladene APK im Download-Ordner.", "Загрузка старого APK завершена. Удалите текущее приложение, затем откройте загруженный APK в папке «Загрузки» для установки."});
        dict.put("Visszaállítás", new String[]{"Rollback", "Zurücksetzen", "Откат"});
        dict.put("Új verzió érhető el", new String[]{"New version available", "Neue Version verfügbar", "Доступна новая версия"});
        dict.put("Frissítés letöltve", new String[]{"Update downloaded", "Update heruntergeladen", "Обновление загружено"});
        dict.put("TELEPÍTÉS MOST", new String[]{"INSTALL NOW", "JETZT INSTALLIEREN", "УСТАНОВИТЬ СЕЙЧАС"});
        dict.put("A frissítés letöltése elkészült. A Gateway tovább működik; a telepítés csak a Telepítés most gombbal indul.", new String[]{"The update has downloaded. The Gateway keeps running; installation starts only when you tap Install Now.", "Das Update wurde heruntergeladen. Das Gateway läuft weiter; die Installation beginnt erst nach Tippen auf Jetzt installieren.", "Обновление загружено. Шлюз продолжает работать; установка начнётся только после нажатия «Установить сейчас»."});
        dict.put("Az Android az APK telepítésekor újraindítja az alkalmazást. Ezt a rendszer kezeli.", new String[]{"Android restarts the app during APK installation. This is controlled by the system.", "Android startet die App während der APK-Installation neu. Dies wird vom System gesteuert.", "Android перезапускает приложение при установке APK. Это контролируется системой."});
        dict.put("Telepített verzió: ", new String[]{"Installed version: ", "Installierte Version: ", "Установленная версия: "});
        dict.put("Elérhető verzió: ", new String[]{"Available version: ", "Verfügbare Version: ", "Доступная версия: "});
        dict.put("Változások:", new String[]{"What's new:", "Änderungen:", "Изменения:"});
        dict.put("FRISSÍTÉS LETÖLTÉSE", new String[]{"DOWNLOAD UPDATE", "UPDATE HERUNTERLADEN", "СКАЧАТЬ ОБНОВЛЕНИЕ"});
        dict.put("Később", new String[]{"Later", "Später", "Позже"});
        dict.put("A frissítési adatok nem olvashatók.", new String[]{"Update information could not be read.", "Update-Informationen konnten nicht gelesen werden.", "Не удалось прочитать данные обновления."});
        dict.put("A frissítés ellenőrzése sikertelen: ", new String[]{"Update check failed: ", "Update-Prüfung fehlgeschlagen: ", "Не удалось проверить обновления: "});
        dict.put("Ehhez a kiadáshoz még nincs APK-letöltési hivatkozás beállítva.", new String[]{"No APK download link is configured for this release yet.", "Für diese Version ist noch kein APK-Downloadlink eingerichtet.", "Для этой версии ещё не настроена ссылка для скачивания APK."});
        dict.put("A letöltés nem indítható el.", new String[]{"Could not start the download.", "Der Download konnte nicht gestartet werden.", "Не удалось начать загрузку."});
        dict.put("Engedélyezd az alkalmazás számára az ismeretlen alkalmazások telepítését, majd térj vissza ide.", new String[]{"Allow this app to install unknown apps, then return here.", "Erlaube dieser App die Installation unbekannter Apps und kehre zurück.", "Разрешите установку неизвестных приложений и вернитесь сюда."});
        dict.put("Az APK letöltése elindult. A folyamatot az értesítési sávban követheted.", new String[]{"APK download started. Follow its progress in notifications.", "APK-Download gestartet. Den Fortschritt findest du in den Benachrichtigungen.", "Загрузка APK началась. Следите за ходом в уведомлениях."});
        dict.put("A letöltés nem sikerült: ", new String[]{"Download failed: ", "Download fehlgeschlagen: ", "Ошибка загрузки: "});
        dict.put("Az APK letöltése folyamatban…", new String[]{"Downloading APK…", "APK wird heruntergeladen…", "Загрузка APK…"});
        dict.put("A telepítés engedélyezése szükséges ehhez az alkalmazáshoz.", new String[]{"Allow this app to install unknown apps to continue.", "Erlaube dieser App die Installation unbekannter Apps.", "Разрешите этому приложению устанавливать неизвестные приложения."});
        dict.put("A letöltött APK nem található.", new String[]{"Downloaded APK not found.", "Heruntergeladene APK nicht gefunden.", "Загруженный APK не найден."});
        dict.put("FEJLESZTÉS TÁMOGATÁSA", new String[]{"SUPPORT DEVELOPMENT", "ENTWICKLUNG UNTERSTÜTZEN", "ПОДДЕРЖАТЬ РАЗРАБОТКУ"});
        dict.put("A támogatás teljesen önkéntes.", new String[]{"Support is entirely voluntary.", "Die Unterstützung ist völlig freiwillig.", "Поддержка полностью добровольная."});
        dict.put("Bezárás", new String[]{"Close", "Schließen", "Закрыть"});
        dict.put("☕ 2 € – Egy kávé", new String[]{"☕ €2 – Buy me a coffee", "☕ 2 € – Ein Kaffee", "☕ 2 € – На кофе"});
        dict.put("❤️ 5 € – Fejlesztés támogatása", new String[]{"❤️ €5 – Support development", "❤️ 5 € – Entwicklung unterstützen", "❤️ 5 € – Поддержать разработку"});
        dict.put("🙏 10 € – Nagylelkű támogatás", new String[]{"🙏 €10 – Generous support", "🙏 10 € – Großzügige Unterstützung", "🙏 10 € – Щедрая поддержка"});
        dict.put("A Revolut támogatási oldal nem nyitható meg.", new String[]{"The Revolut support page could not be opened.", "Die Revolut-Supportseite konnte nicht geöffnet werden.", "Не удалось открыть страницу поддержки Revolut."});
        dict.put("Üzemidő: ", new String[]{"Uptime: ", "Betriebszeit: ", "Время работы: "});
        dict.put("Interfész csatlakoztatva.", new String[]{"Interface connected.", "Schnittstelle verbunden.", "Интерфейс подключён."});
        dict.put("● INTERFÉSZ KERESÉSE...", new String[]{"● SEARCHING FOR INTERFACE...", "● SUCHE NACH SCHNITTSTELLE...", "● ПОИСК ИНТЕРФЕЙСА..."});
        dict.put("● KÉSZENLÉT", new String[]{"● STANDBY", "● EMPFANGSBEREIT", "● ОЖИДАНИЕ"});
        dict.put("● ADÁSRA KÉSZ – VÉTELI KÉSZENLÉT", new String[]{"● READY TO TRANSMIT – STANDBY", "● SENDEBEREIT – EMPFANGSBEREIT", "● ГОТОВ К ПЕРЕДАЧЕ – ОЖИДАНИЕ"});
        dict.put("RÁDIÓ VÉTELI ÁLLAPOT", new String[]{"RADIO RECEIVE STATUS", "FUNKEMPFANGSSTATUS", "СОСТОЯНИЕ ПРИЁМА РАДИО"});
        dict.put("RÁDIÓ ADÁSI ÁLLAPOT", new String[]{"RADIO TRANSMIT STATUS", "FUNKSENDESTATUS", "СОСТОЯНИЕ ПЕРЕДАЧИ РАДИО"});
        dict.put("ZELLO KAPCSOLAT", new String[]{"ZELLO CONNECTION", "ZELLO-VERBINDUNG", "СОЕДИНЕНИЕ ZELLO"});
        dict.put("Zello telepítve – gondoskodj a futásáról", new String[]{"Zello installed – make sure it is running", "Zello installiert – bitte den Start sicherstellen", "Zello установлено — убедитесь, что оно запущено"});
        dict.put("ROGER BE", new String[]{"ROGER ON", "ROGER EIN", "РОГЕР ВКЛ"});
        dict.put("ROGER KI", new String[]{"ROGER OFF", "ROGER AUS", "РОГЕР ВЫКЛ"});
        dict.put("Roger hangjelzés", new String[]{"Roger tone", "Roger-Ton", "Сигнал Roger"});
        dict.put("Mentés", new String[]{"Save", "Speichern", "Сохранить"});
        dict.put("01 – Emelkedő", new String[]{"01 – Rising", "01 – Aufsteigend", "01 – Восходящий"});
        dict.put("02 – Lépegető", new String[]{"02 – Stepping", "02 – Stufenweise", "02 – Ступенчатый"});
        dict.put("03 – Felfutó", new String[]{"03 – Ascending", "03 – Ansteigend", "03 – Нарастающий"});
        dict.put("04 – Lefutó", new String[]{"04 – Descending", "04 – Absteigend", "04 – Спадающий"});
        dict.put("05 – Digitális", new String[]{"05 – Digital", "05 – Digital", "05 – Цифровой"});
        dict.put("06 – Saját WAV", new String[]{"06 – Custom WAV", "06 – Eigene WAV", "06 – Собственный WAV"});
        dict.put("Zello indítása", new String[]{"Launch Zello", "Zello starten", "Запустить Zello"});
        dict.put("További tartalom lefelé", new String[]{"More content below", "Weitere Inhalte unten", "Ниже есть дополнительное содержимое"});
        dict.put("Zello nincs telepítve", new String[]{"Zello is not installed", "Zello ist nicht installiert", "Zello не установлено"});
        dict.put("A Zello nem indítható el.", new String[]{"Zello could not be opened.", "Zello konnte nicht geöffnet werden.", "Не удалось открыть Zello."});
        dict.put("A Zello nincs telepítve vagy nem található indítható alkalmazás.", new String[]{"Zello is not installed or no launchable app was found.", "Zello ist nicht installiert oder keine startbare App wurde gefunden.", "Zello не установлено или не найдено запускаемое приложение."});
        dict.put("A Zello Play Áruház-oldala nem nyitható meg.", new String[]{"The Zello Google Play page could not be opened.", "Die Google-Play-Seite von Zello konnte nicht geöffnet werden.", "Не удалось открыть страницу Zello в Google Play."});
        dict.put("BEÁLLÍTÁSOK", new String[]{"SETTINGS", "EINSTELLUNGEN", "НАСТРОЙКИ"});
        dict.put("DIAGNOSZTIKA / NAPLÓ", new String[]{"DIAGNOSTICS / EVENT LOG", "DIAGNOSE / EREIGNISPROTOKOLL", "ДИАГНОСТИКА / ЖУРНАЛ"});
        dict.put("EGYÉB FUNKCIÓK", new String[]{"MORE FUNCTIONS", "WEITERE FUNKTIONEN", "ДРУГИЕ ФУНКЦИИ"});
        dict.put("INTERFÉSZ KAPCSOLAT", new String[]{"INTERFACE CONNECTION", "SCHNITTSTELLENVERBINDUNG", "СОЕДИНЕНИЕ ИНТЕРФЕЙСА"});
        dict.put("FRISSÍTÉS KERESÉSE", new String[]{"CHECK FOR UPDATES", "NACH UPDATES SUCHEN", "ПРОВЕРИТЬ ОБНОВЛЕНИЯ"});
        dict.put("KORÁBBI VERZIÓK", new String[]{"PREVIOUS VERSIONS", "VORHERIGE VERSIONEN", "ПРЕДЫДУЩИЕ ВЕРСИИ"});
        dict.put("KAPU LEÁLLÍTÁSA", new String[]{"STOP GATEWAY", "GATEWAY STOPPEN", "ОСТАНОВИТЬ ШЛЮЗ"});
        dict.put("RTS – rádió adásvezérlés", new String[]{"RTS – radio transmit control", "RTS – Funk-Sendesteuerung", "RTS – управление передачей радио"});
        dict.put("CTS – rádió vételérzékelés", new String[]{"CTS – radio receive detection", "CTS – Funkempfangserkennung", "CTS – обнаружение радиоприёма"});
        dict.put("Rádió PTT elengedési késleltetés", new String[]{"Radio PTT release delay", "Freigabeverzögerung des Funk-PTT", "Задержка отпускания PTT радиостанции"});
        dict.put("PTT elengedési késleltetés: ", new String[]{"PTT release delay: ", "PTT-Freigabeverzögerung: ", "Задержка отпускания PTT: "});
        dict.put("Média hangerő – kimeneti szint", new String[]{"Media volume – output level", "Medienlautstärke – Ausgangspegel", "Громкость мультимедиа – уровень выхода"});
        dict.put("Kimeneti hangerő: ", new String[]{"Output volume: ", "Ausgangslautstärke: ", "Громкость выхода: "});
                dict.put("Megjelenés", new String[]{"Appearance", "Darstellung", "Внешний вид"});
        dict.put("Modern nézet", new String[]{"Modern view", "Moderne Ansicht", "Современный вид"});
        dict.put("Egyszerű nézet", new String[]{"Simple view", "Einfache Ansicht", "Простой вид"});
dict.put("Beállítások", new String[]{"Settings", "Einstellungen", "Настройки"});
        dict.put("Automatikus indulás rendszerindításkor", new String[]{"Start automatically when the device boots", "Automatischer Start beim Hochfahren", "Автозапуск при включении устройства"});
        dict.put("Távoli hozzáférés", new String[]{"Remote access", "Fernzugriff", "Удалённый доступ"});
        dict.put("Bezárás", new String[]{"Close", "Schließen", "Закрыть"});
        dict.put("Nyelv", new String[]{"Language", "Sprache", "Язык"});
        dict.put("Diagnosztika és eseménynapló", new String[]{"Diagnostics and event log", "Diagnose und Ereignisprotokoll", "Диагностика и журнал событий"});
        dict.put("ESEMÉNYNAPLÓ", new String[]{"EVENT LOG", "EREIGNISPROTOKOLL", "ЖУРНАЛ СОБЫТИЙ"});
        dict.put("UTOLSÓ 24 ÓRA (TXT)", new String[]{"LAST 24 HOURS (TXT)", "LETZTE 24 STUNDEN (TXT)", "ПОСЛЕДНИЕ 24 ЧАСА (TXT)"});
        dict.put("Gördülő 24 óra eseményei", new String[]{"Events from the rolling last 24 hours", "Ereignisse der letzten rollierenden 24 Stunden", "События за последние скользящие 24 часа"});
        dict.put("14 NAPOS NAPLÓ (ZIP)", new String[]{"14-DAY LOG (ZIP)", "14-TAGE-PROTOKOLL (ZIP)", "ЖУРНАЛ ЗА 14 ДНЕЙ (ZIP)"});
        dict.put("Az elmúlt 14 nap naplói egy csomagban", new String[]{"Logs from the last 14 days in one archive", "Protokolle der letzten 14 Tage in einem Archiv", "Журналы за последние 14 дней в одном архиве"});
        dict.put("Még nincs naplózott esemény.", new String[]{"No events logged yet.", "Noch keine Ereignisse protokolliert.", "Событий пока нет."});
        dict.put("Válaszd ki, milyen időszak naplóját szeretnéd elmenteni.", new String[]{"Choose which log period you want to save.", "Wähle aus, welchen Protokollzeitraum du speichern möchtest.", "Выберите период журнала для сохранения."});
        dict.put("NAPLÓ EXPORTÁLÁSA", new String[]{"EXPORT EVENT LOG", "PROTOKOLL EXPORTIEREN", "ЭКСПОРТ ЖУРНАЛА"});
        dict.put("Diagnosztikai TXT sikeresen mentve.", new String[]{"Diagnostic TXT saved successfully.", "Diagnose-TXT erfolgreich gespeichert.", "Диагностический TXT успешно сохранён."});
        dict.put("Naplómentési hiba: ", new String[]{"Log save error: ", "Fehler beim Speichern des Protokolls: ", "Ошибка сохранения журнала: "});
        dict.put("A napló exportálása nem indítható: ", new String[]{"Could not start log export: ", "Protokollexport konnte nicht gestartet werden: ", "Не удалось начать экспорт журнала: "});
        dict.put("RTS: LOW = ADÁS", new String[]{"RTS: LOW = TRANSMIT", "RTS: LOW = SENDEN", "RTS: LOW = ПЕРЕДАЧА"});
        dict.put("HIGH = ADÁS", new String[]{"HIGH = TRANSMIT", "HIGH = SENDEN", "HIGH = ПЕРЕДАЧА"});
        dict.put("CTS: HIGH = VÉTEL", new String[]{"CTS: HIGH = RECEIVE", "CTS: HIGH = EMPFANG", "CTS: HIGH = ПРИЁМ"});
        dict.put("LOW = VÉTEL", new String[]{"LOW = RECEIVE", "LOW = EMPFANG", "LOW = ПРИЁМ"});
        dict.put("● VÉTELEZ", new String[]{"● RECEIVING", "● EMPFANG", "● ПРИЁМ"});
        dict.put("● NINCS ÉRVÉNYES CTS-ADAT", new String[]{"● NO VALID CTS DATA", "● KEINE GÜLTIGEN CTS-DATEN", "● НЕТ ДОПУСТИМЫХ ДАННЫХ CTS"});
        dict.put("● ADÁSRA KÉSZ – VÉTELI KÉSZENLÉT", new String[]{"● READY TO TRANSMIT – STANDBY", "● SENDEBEREIT – EMPFANGSBEREIT", "● ГОТОВ К ПЕРЕДАЧЕ – ОЖИДАНИЕ"});
        dict.put("● RÁDIÓ ADÁSBAN – PTT AKTÍV", new String[]{"● RADIO TRANSMITTING – PTT ACTIVE", "● FUNK SENDEN – PTT AKTIV", "● РАДИО ПЕРЕДАЁТ – PTT АКТИВЕН"});

        dict.put("USB-adapter üzemidő: ", new String[]{"USB adapter uptime: ", "USB-Adapter-Betriebszeit: ", "Время работы USB-адаптера: "});
        dict.put("● NINCS USB-SOROS KAPCSOLAT – VÉTELI ÁLLAPOT NEM ELÉRHETŐ", new String[]{"● NO CONNECTION", "● KEINE VERBINDUNG", "● НЕТ СОЕДИНЕНИЯ"});
        dict.put("● NINCS USB-SOROS KAPCSOLAT – ADÁSI ÁLLAPOT NEM ELÉRHETŐ", new String[]{"● NO CONNECTION", "● KEINE VERBINDUNG", "● НЕТ СОЕДИНЕНИЯ"});
        dict.put("Nincs USB-soros adapter; a CTS vételi állapot nem olvasható.", new String[]{"No USB serial adapter; CTS receive status cannot be read.", "Kein USB-Serienadapter; CTS-Empfangsstatus kann nicht gelesen werden.", "Нет USB-подключения; состояние приёма CTS невозможно прочитать."});
        dict.put("RTS: LOW = ADÁS", new String[]{"RTS: LOW = TRANSMIT", "RTS: LOW = SENDEN", "RTS: LOW = ПЕРЕДАЧА"});
        dict.put("CTS: HIGH = VÉTEL", new String[]{"CTS: HIGH = RECEIVE", "CTS: HIGH = EMPFANG", "CTS: HIGH = ПРИЁМ"});
        dict.put("H – HIGH", new String[]{"H – HIGH", "H – HIGH", "H – HIGH"});
        dict.put("L – LOW", new String[]{"L – LOW", "L – LOW", "L – LOW"});
        dict.put("RTS: HIGH = ADÁS", new String[]{"RTS: HIGH = TRANSMIT", "RTS: HIGH = SENDEN", "RTS: HIGH = ПЕРЕДАЧА"});
        dict.put("LOW = VÉTEL", new String[]{"LOW = RECEIVE", "LOW = EMPFANG", "LOW = ПРИЁМ"});
        dict.put("RTS: ", new String[]{"RTS: ", "RTS: ", "RTS: "});
        dict.put("CTS: ", new String[]{"CTS: ", "CTS: ", "CTS: "});
        dict.put("Kimeneti hangerő: ", new String[]{"Output volume: ", "Ausgangslautstärke: ", "Громкость выхода: "});
        dict.put("Válaszd ki a kívánt nyelvet.", new String[]{"Select your preferred language.", "Wähle deine bevorzugte Sprache.", "Выберите язык интерфейса."});
        dict.put("USB NINCS CSATLAKOZVA", new String[]{"USB DISCONNECTED", "USB NICHT VERBUNDEN", "USB НЕ ПОДКЛЮЧЕН"});
        dict.put("Orfeusz Gateway weboldal megnyitása", new String[]{"Open Orfeusz Gateway website", "Orfeusz-Gateway-Website öffnen", "Открыть сайт Orfeusz Gateway"});
        dict.put("A weboldal nem nyitható meg.", new String[]{"The website could not be opened.", "Die Website konnte nicht geöffnet werden.", "Не удалось открыть сайт."});
        dict.put("USB-adapter állapota", new String[]{"USB adapter status", "USB-Adapterstatus", "Состояние USB-адаптера"});
        dict.put("RENDSZERÁLLAPOT", new String[]{"SYSTEM STATUS", "SYSTEMSTATUS", "СОСТОЯНИЕ СИСТЕМЫ"});
        dict.put("HANGKAPCSOLAT", new String[]{"AUDIO LINK", "AUDIOVERBINDUNG", "АУДИОСВЯЗЬ"});
        dict.put("Rádió vétel (CTS)", new String[]{"Radio receive (CTS)", "Funkempfang (CTS)", "Приём радио (CTS)"});
        dict.put("Rádió adás (RTS)", new String[]{"Radio transmit (RTS)", "Funksenden (RTS)", "Передача радио (RTS)"});
        dict.put("USB-interfész", new String[]{"USB interface", "USB-Schnittstelle", "USB-интерфейс"});
        dict.put("USB-ADAPTER", new String[]{"USB ADAPTER", "USB-ADAPTER", "USB-АДАПТЕР"});
        dict.put("ROGER HANG", new String[]{"ROGER TONE", "ROGER-TON", "СИГНАЛ ROGER"});
        dict.put("ORFEUSZ – INDÍTÁSI EMLÉKEZTETŐ", new String[]{"ORPHEUS – STARTUP REMINDER", "ORPHEUS – STARTERINNERUNG", "ОРФЕЙ – НАПОМИНАНИЕ ПРИ ЗАПУСКЕ"});
        dict.put("A készüléken már aktív a Ne zavarjanak üzemmód.", new String[]{"Do Not Disturb is already active on this device.", "Bitte nicht stören ist auf diesem Gerät bereits aktiv.", "На устройстве уже включён режим «Не беспокоить»."});
        dict.put("Váltsd át az eszközt Ne zavarjanak üzemmódra a gyorsbeállításokban.", new String[]{"Enable Do Not Disturb from Quick Settings.", "Aktiviere „Bitte nicht stören“ in den Schnelleinstellungen.", "Включите режим «Не беспокоить» в быстрых настройках."});
        dict.put("A Zello beállításait is ellenőrizd:", new String[]{"Also check the Zello settings:", "Prüfe auch die Zello-Einstellungen:", "Также проверьте настройки Zello:"});
        dict.put("Ez az opció legyen KIKAPCSOLVA, hogy a Zello Ne zavarjanak módban is elérhető maradjon.", new String[]{"This option must be OFF so Zello remains available while Do Not Disturb is enabled.", "Diese Option muss AUS sein, damit Zello bei aktiviertem „Bitte nicht stören“ verfügbar bleibt.", "Эта опция должна быть ВЫКЛЮЧЕНА, чтобы Zello оставался доступен в режиме «Не беспокоить»."});
        dict.put("ÉRTETTEM", new String[]{"GOT IT", "VERSTANDEN", "ПОНЯТНО"});
        dict.put("ORFEUSZ GATEWAY – DIAGNOSZTIKAI ESEMÉNYNAPLÓ", new String[]{"ORPHEUS GATEWAY – DIAGNOSTIC EVENT LOG", "ORPHEUS GATEWAY – DIAGNOSE-EREIGNISPROTOKOLL", "ORFEUSZ GATEWAY – ДИАГНОСТИЧЕСКИЙ ЖУРНАЛ СОБЫТИЙ"});
        dict.put("Export időpontja: ", new String[]{"Export time: ", "Exportzeit: ", "Время экспорта: "});
        dict.put("USB-soros kapcsolat: ", new String[]{"USB serial connection: ", "USB-Serienverbindung: ", "USB-подключение: "});
        dict.put("CSATLAKOZTATVA", new String[]{"CONNECTED", "VERBUNDEN", "ПОДКЛЮЧЕНО"});
        dict.put("NINCS KAPCSOLAT", new String[]{"NOT CONNECTED", "NICHT VERBUNDEN", "НЕТ СОЕДИНЕНИЯ"});
        dict.put("USB csatlakozások: ", new String[]{"USB connections: ", "USB-Verbindungen: ", "Подключения USB: "});
        dict.put("leválasztások: ", new String[]{" | disconnections: ", " | Trennungen: ", " | отключения: "});
        dict.put("kommunikációs hibák: ", new String[]{" | communication errors: ", " | Kommunikationsfehler: ", " | ошибки связи: "});
        dict.put("CTS-szintváltások: ", new String[]{"CTS level changes: ", "CTS-Pegelwechsel: ", "Изменения уровня CTS: "});
        dict.put("CTS aktív szint: ", new String[]{"CTS active level: ", "CTS-Aktivpegel: ", "Активный уровень CTS: "});
        dict.put("RTS aktív szint: ", new String[]{"RTS active level: ", "RTS-Aktivpegel: ", "Активный уровень RTS: "});
        dict.put("aktuális elektromos szint: ", new String[]{"current electrical level: ", "aktueller elektrischer Pegel: ", "текущий электрический уровень: "});
        dict.put("RTS adásba kapcsolások: ", new String[]{"RTS transmit activations: ", "RTS-Sendeaktivierungen: ", "Включения передачи RTS: "});
        dict.put("készenléti kapcsolások: ", new String[]{" | standby activations: ", " | Bereitschaftsaktivierungen: ", " | включения ожидания: "});
        dict.put("Zello playback indulások: ", new String[]{"Zello playback starts: ", "Zello-Wiedergabestarts: ", "Запуски воспроизведения Zello: "});
        dict.put("végek: ", new String[]{" | ends: ", " | Enden: ", " | завершения: "});
        dict.put("Zello PTT logikai állapot: ", new String[]{"Zello PTT logical state: ", "Logischer Zello-PTT-Status: ", "Логическое состояние PTT Zello: "});
        dict.put("LENYOMVA", new String[]{"PRESSED", "GEDRÜCKT", "НАЖАТ"});
        dict.put("FELOLDVA", new String[]{"RELEASED", "FREIGEGEBEN", "ОТПУЩЕН"});
        dict.put("DND aktív: ", new String[]{"DND active: ", "DND aktiv: ", "Режим DND активен: "});
        dict.put("IGEN", new String[]{"YES", "JA", "ДА"});
        dict.put("NEM", new String[]{"NO", "NEIN", "НЕТ"});
        dict.put("Utolsó USB esemény: ", new String[]{"Last USB event: ", "Letztes USB-Ereignis: ", "Последнее событие USB: "});
        dict.put("Utolsó RTS esemény: ", new String[]{"Last RTS event: ", "Letztes RTS-Ereignis: ", "Последнее событие RTS: "});
        dict.put("Utolsó Zello hang esemény: ", new String[]{"Last Zello audio event: ", "Letztes Zello-Audioereignis: ", "Последнее аудиособытие Zello: "});
        dict.put("ESEMÉNYNAPLÓ (legújabb elöl)", new String[]{"EVENT LOG (newest first)", "EREIGNISPROTOKOLL (neueste zuerst)", "ЖУРНАЛ СОБЫТИЙ (сначала новые)"});
        dict.put("USB VID:PID: 0403:6001 (FT232R)", new String[]{"USB VID:PID: 0403:6001 (FT232R)", "USB VID:PID: 0403:6001 (FT232R)", "USB VID:PID: 0403:6001 (FT232R)"});
        dict.put("Még nincs naplózott esemény.", new String[]{"No events logged yet.", "Noch keine Ereignisse protokolliert.", "Событий пока нет."});
        dict.put("Válaszd ki, milyen időszak naplóját szeretnéd elmenteni.", new String[]{"Choose which log period you want to save.", "Wähle aus, welchen Protokollzeitraum du speichern möchtest.", "Выберите период журнала для сохранения."});
        dict.put("RTS: LOW = ADÁS", new String[]{"RTS: LOW = TRANSMIT", "RTS: LOW = SENDEN", "RTS: LOW = ПЕРЕДАЧА"});
        dict.put("LOW = ADÁS", new String[]{"LOW = TRANSMIT", "LOW = SENDEN", "LOW = ПЕРЕДАЧА"});
        dict.put("HIGH = ADÁS", new String[]{"HIGH = TRANSMIT", "HIGH = SENDEN", "HIGH = ПЕРЕДАЧА"});
        dict.put("HIGH = VÉTEL", new String[]{"HIGH = RECEIVE", "HIGH = EMPFANG", "HIGH = ПРИЁМ"});
        dict.put("RTS polaritás azonnal alkalmazva", new String[]{"RTS polarity applied immediately", "RTS-Polarität sofort angewendet", "Полярность RTS применена немедленно"});
        dict.put("RTS polaritás mentve: ", new String[]{"RTS polarity saved: ", "RTS-Polarität gespeichert: ", "Полярность RTS сохранена: "});
        dict.put("CTS polaritás mentve: ", new String[]{"CTS polarity saved: ", "CTS-Polarität gespeichert: ", "Полярность CTS сохранена: "});
        dict.put("Mégse", new String[]{"Cancel", "Abbrechen", "Отмена"});
        dict.put("Leállítás", new String[]{"Stop", "Stoppen", "Остановить"});
        dict.put("Orfeusz Gateway leállítása", new String[]{"Stop Orpheus Gateway", "Orpheus Gateway stoppen", "Остановить шлюз Orfeusz"});
        dict.put("Biztosan leállítod a rádiókaput? A PTT felenged, az RTS készenléti állapotba kerül, az USB-kapcsolat és a háttérszolgáltatás leáll. Újraindításhoz nyisd meg ismét az alkalmazást.", new String[]{"Are you sure you want to stop the radio gateway? PTT will be released, RTS will return to standby, and the USB connection and background service will stop. Reopen the app to restart.", "Möchtest du das Funk-Gateway wirklich stoppen? PTT wird freigegeben, RTS wechselt in Bereitschaft, USB-Verbindung und Hintergrunddienst werden beendet. Zum Neustart die App erneut öffnen.", "Вы действительно хотите остановить радиошлюз? PTT будет отпущен, RTS перейдёт в режим ожидания, USB-соединение и фоновая служба остановятся. Для перезапуска откройте приложение снова."});
        dict.put("NINCS KAPCSOLAT", new String[]{"NO CONNECTION", "KEINE VERBINDUNG", "НЕТ СОЕДИНЕНИЯ"});
        dict.put("NINCS USB-SOROS KAPCSOLAT – CSATLAKOZTASD AZ INTERFÉSZT OTG-N.", new String[]{"NO CONNECTION – CONNECT THE INTERFACE VIA OTG.", "KEINE VERBINDUNG – SCHLIESSE DIE SCHNITTSTELLE ÜBER OTG AN.", "НЕТ СОЕДИНЕНИЯ – ПОДКЛЮЧИТЕ ИНТЕРФЕЙС ЧЕРЕЗ OTG."});
        dict.put("USB-engedélykérés: ", new String[]{"USB permission request: ", "USB-Berechtigungsanfrage: ", "Запрос разрешения USB: "});
        dict.put("USB-engedély megtagadva", new String[]{"USB permission denied", "USB-Berechtigung verweigert", "В разрешении USB отказано"});
        dict.put("Nem sikerült megnyitni az USB-eszközt.", new String[]{"Could not open the USB device.", "Das USB-Gerät konnte nicht geöffnet werden.", "Не удалось открыть USB-устройство."});
        dict.put("USB-soros adapter leválasztva – Zello PTT felengedve; RTS fizikailag nem vezérelhető. Automatikus újracsatlakozásra várakozás...", new String[]{"USB serial interface disconnected – Zello PTT released; RTS cannot be controlled. Waiting for automatic reconnection...", "USB-Serienschnittstelle getrennt – Zello-PTT freigegeben; RTS kann nicht gesteuert werden. Warte auf automatische Wiederverbindung...", "USB-интерфейс отключён – PTT Zello отпущен; управление RTS недоступно. Ожидание автоматического подключения..."});
        dict.put("Interfész csatlakoztatva.", new String[]{"Interface connected.", "Schnittstelle verbunden.", "Интерфейс подключён."});
        dict.put("USB-hiba: ", new String[]{"USB error: ", "USB-Fehler: ", "Ошибка USB: "});

        dict.put("AKTÍV", new String[]{"ACTIVE", "AKTIV", "АКТИВНО"});
        dict.put("● AKTÍV", new String[]{"● ACTIVE", "● AKTIV", "● АКТИВНО"});
        dict.put("HIBA", new String[]{"ERROR", "FEHLER", "ОШИБКА"});
        dict.put("● VÉTELEZ", new String[]{"● RECEIVING", "● EMPFANG", "● ПРИЁМ"});
        dict.put("● KÉSZENLÉT", new String[]{"● STANDBY", "● EMPFANGSBEREIT", "● ОЖИДАНИЕ"});
        dict.put("ZELLO KAPCSOLAT AKTÍV", new String[]{"ACTIVE", "AKTIV", "АКТИВНО"});
        dict.put("ZELLO KAPCSOLAT HIBA", new String[]{"ERROR", "FEHLER", "ОШИБКА"});

        dict.put("LICENC / JOGI INFORMÁCIÓK", new String[]{"LICENCE / LEGAL INFORMATION", "LIZENZ / RECHTLICHE HINWEISE", "ЛИЦЕНЗИЯ / ПРАВОВАЯ ИНФОРМАЦИЯ"});
        dict.put("GNU GPL-3.0-only – teljes licenc", new String[]{"GNU GPL-3.0-only – full licence", "GNU GPL-3.0-only – vollständige Lizenz", "GNU GPL-3.0-only – полный текст лицензии"});
        dict.put("Külső összetevők és licenceik", new String[]{"Third-party components and licences", "Komponenten von Drittanbietern und deren Lizenzen", "Сторонние компоненты и их лицензии"});
        dict.put("Név- és emblémahasználat", new String[]{"Name and logo usage", "Verwendung von Name und Logo", "Использование названия и логотипа"});
        dict.put("A program GNU GPL-3.0-only licenc alatt érhető el. A teljes licencszöveg az alkalmazásban megtekinthető.", new String[]{"The program is licensed under GNU GPL-3.0-only. The full licence text is available in the app.", "Das Programm steht unter der GNU GPL-3.0-only. Der vollständige Lizenztext ist in der App verfügbar.", "Программа распространяется по лицензии GNU GPL-3.0-only. Полный текст лицензии доступен в приложении."});
        dict.put("A felhasználók a GPL feltételei szerint futtathatják, másolhatják, módosíthatják és továbbadhatják a programot.", new String[]{"Users may run, copy, modify and redistribute the program under the GPL terms.", "Nutzer dürfen das Programm gemäß den GPL-Bedingungen ausführen, kopieren, ändern und weitergeben.", "Пользователи могут запускать, копировать, изменять и распространять программу на условиях GPL."});
        dict.put("Forráskód és kiadások", new String[]{"Source code and releases", "Quellcode und Veröffentlichungen", "Исходный код и выпуски"});
        dict.put("A hivatkozás nem nyitható meg.", new String[]{"The link could not be opened.", "Der Link konnte nicht geöffnet werden.", "Не удалось открыть ссылку."});
        dict.put("A programot mindenféle garancia nélkül, ‘AS IS’ állapotban adjuk közre, a GPL 15–16. pontja szerint.", new String[]{"The program is provided ‘AS IS’, without warranty, under GPL sections 15–16.", "Das Programm wird gemäß den Abschnitten 15–16 der GPL ohne jegliche Gewährleistung und „AS IS“ bereitgestellt.", "Программа предоставляется «КАК ЕСТЬ», без гарантий, в соответствии с разделами 15–16 GPL."});
        dict.put("Az Orfeusz Gateway név, embléma és hivatalos arculat nem része a GPL-licencnek.", new String[]{"The Orfeusz Gateway name, emblem and official branding are not covered by the GPL.", "Der Name Orfeusz Gateway, das Emblem und das offizielle Erscheinungsbild sind nicht Bestandteil der GPL-Lizenz.", "Название Orfeusz Gateway, эмблема и официальный фирменный стиль не охватываются лицензией GPL."});
        dict.put("A licencváltás a 1.10.75 verziótól érvényes; a korábbi kiadások eredeti licencfeltételei változatlanok.", new String[]{"The licence change applies from version 1.10.75; earlier releases remain under their original licence terms.", "Der Lizenzwechsel gilt ab Version 1.10.75; frühere Versionen bleiben unter ihren ursprünglichen Lizenzbedingungen.", "Изменение лицензии действует с версии 1.10.75; предыдущие выпуски остаются под исходными условиями лицензии."});
        dict.put("A jogi dokumentum nem tölthető be.", new String[]{"The legal document could not be loaded.", "Das Rechtsdokument konnte nicht geladen werden.", "Не удалось загрузить юридический документ."});
        dict.put("NAPLÓ BEKÜLDÉSE", new String[]{"SEND DIAGNOSTIC LOG", "DIAGNOSEPROTOKOLL SENDEN", "ОТПРАВКА ЖУРНАЛА ДИАГНОСТИКИ"});
        dict.put("E-MAIL KÜLDÉSE", new String[]{"SEND BY EMAIL", "PER E-MAIL SENDEN", "ОТПРАВИТЬ ПО ЭЛЕКТРОННОЙ ПОЧТЕ"});
        dict.put("Az E-MAIL gomb a 14 napos diagnosztikai naplót a levél szövegébe illeszti. A TXT és ZIP külön exportálható.", new String[]{"The diagnostic ZIP will be attached in your email app. Check the recipient and attachment before sending.", "Das Diagnose-ZIP wird in deiner E-Mail-App angehängt. Prüfe Empfänger und Anhang vor dem Senden.", "Диагностический ZIP будет прикреплён в почтовом приложении. Перед отправкой проверьте адресата и вложение."});
        dict.put("Nem található e-mail alkalmazás.", new String[]{"No email app is available.", "Keine E-Mail-App gefunden.", "Почтовое приложение не найдено."});
        dict.put("A csatolt ZIP a diagnosztikai jelentést és az elérhető naplófájlokat tartalmazza.", new String[]{"The attached ZIP contains the diagnostic report and available log files.", "Das angehängte ZIP enthält den Diagnosebericht und verfügbare Protokolldateien.", "В приложенном ZIP содержится диагностический отчёт и доступные файлы журналов."});
        dict.put("Diagnosztikai napló küldése e-mailben", new String[]{"Send diagnostic log by email", "Diagnoseprotokoll per E-Mail senden", "Отправить журнал диагностики по электронной почте"});
        dict.put("A diagnosztikai ZIP jelenleg csak a készülékre menthető. Az anonim feltöltési cím a naplófogadó szerver telepítése után lesz elérhető. A ZIP-et addig őrizd meg, és csak saját döntésed alapján oszd meg.",
                new String[]{"The diagnostic ZIP can currently only be saved on this device. Anonymous upload will be available after the log receiver is deployed. Keep the ZIP until then and share it only at your discretion.",
                "Das Diagnose-ZIP kann derzeit nur auf diesem Gerät gespeichert werden. Der anonyme Upload wird verfügbar, sobald der Protokollempfänger bereitgestellt wurde. Bewahre die ZIP-Datei bis dahin auf und teile sie nur nach eigenem Ermessen.",
                "Сейчас диагностический ZIP можно сохранить только на этом устройстве. Анонимная отправка станет доступна после развертывания сервера приема журналов. Пока сохраните ZIP и передавайте его только по своему усмотрению."});

        // Main-screen and remaining dialog strings: keep all four UI languages complete.
        dict.put("A kiadáshoz nem tartozik változáslista.", new String[]{"No release notes are available for this version.", "Für diese Version sind keine Versionshinweise verfügbar.", "Для этой версии нет списка изменений."});
        dict.put("Az állandó előtérszolgáltatás-értesítés jelzi, hogy a Gateway fut a háttérben. Android 13 és újabb rendszereken ehhez külön értesítési engedély szükséges.", new String[]{"The ongoing foreground-service notification shows that Gateway is running in the background. Android 13 and later require a separate notification permission.", "Die permanente Benachrichtigung des Vordergrunddienstes zeigt, dass das Gateway im Hintergrund läuft. Ab Android 13 ist dafür eine separate Benachrichtigungsberechtigung erforderlich.", "Постоянное уведомление службы переднего плана показывает, что Gateway работает в фоновом режиме. В Android 13 и новее для этого требуется отдельное разрешение на уведомления."});
        dict.put("Az értesítési engedély nem lett megadva. A Gateway működhet, de az állapotjelző értesítés nem lesz látható. Az engedélyt később az alkalmazás beállításaiban kapcsolhatod be.", new String[]{"Notification permission was not granted. Gateway may still run, but its status notification will not be visible. You can enable permission later in the app settings.", "Die Benachrichtigungsberechtigung wurde nicht erteilt. Das Gateway kann weiterhin funktionieren, aber die Statusbenachrichtigung wird nicht angezeigt. Du kannst die Berechtigung später in den App-Einstellungen aktivieren.", "Разрешение на уведомления не предоставлено. Gateway может продолжать работу, но уведомление о состоянии отображаться не будет. Позже разрешение можно включить в настройках приложения."});
        dict.put("Beállítások → Viselkedés → „Állítsd a Zellót foglaltra, ha a telefon némítva (kikapcsolva)”", new String[]{"Settings → Behavior → ‘Set Zello to busy when the phone is muted (silent)’", "Einstellungen → Verhalten → „Zello auf Beschäftigt setzen, wenn das Telefon stummgeschaltet ist“", "Настройки → Поведение → «Устанавливать статус Zello „Занят“, когда телефон выключен в беззвучный режим»"});
        dict.put("HANGFIGYELÉS INDUL...", new String[]{"STARTING AUDIO MONITOR...", "AUDIOÜBERWACHUNG STARTET...", "ЗАПУСК МОНИТОРИНГА ЗВУКА..."});
        dict.put("Orfeusz Gateway", new String[]{"Orfeusz Gateway", "Orfeusz Gateway", "Orfeusz Gateway"});
        dict.put("PTT: FELOLDVA", new String[]{"PTT: RELEASED", "PTT: FREIGEGEBEN", "PTT: ОТПУЩЕН"});
        dict.put("Válassz egy korábbi kiadást:", new String[]{"Choose a previous release:", "Wähle eine frühere Version:", "Выберите предыдущую версию:"});
        dict.put("↻  FRISSÍTÉS KERESÉSE", new String[]{"↻  CHECK FOR UPDATES", "↻  NACH UPDATES SUCHEN", "↻  ПРОВЕРИТЬ ОБНОВЛЕНИЯ"});
        dict.put("⏻  KAPU LEÁLLÍTÁSA", new String[]{"⏻  STOP GATEWAY", "⏻  GATEWAY STOPPEN", "⏻  ОСТАНОВИТЬ ШЛЮЗ"});
        dict.put("▦  EGYÉB FUNKCIÓK", new String[]{"▦  MORE FEATURES", "▦  WEITERE FUNKTIONEN", "▦  ДРУГИЕ ФУНКЦИИ"});
        dict.put("⚙  BEÁLLÍTÁSOK", new String[]{"⚙  SETTINGS", "⚙  EINSTELLUNGEN", "⚙  НАСТРОЙКИ"});
        dict.put("HANGKAPCSOLAT AKTÍV", new String[]{"AUDIO LINK ACTIVE", "AUDIOVERBINDUNG AKTIV", "АУДИОСОЕДИНЕНИЕ АКТИВНО"});
        dict.put("VÁRAKOZÁS A HANGRA", new String[]{"WAITING FOR AUDIO", "WARTE AUF AUDIO", "ОЖИДАНИЕ ЗВУКА"});
        dict.put("ZELLO NINCS TELEPÍTVE", new String[]{"ZELLO NOT INSTALLED", "ZELLO NICHT INSTALLIERT", "ZELLO НЕ УСТАНОВЛЕНО"});
        dict.put("HANGFIGYELÉS NEM ELÉRHETŐ", new String[]{"AUDIO MONITOR UNAVAILABLE", "AUDIOÜBERWACHUNG NICHT VERFÜGBAR", "МОНИТОРИНГ ЗВУКА НЕДОСТУПЕН"});

        // Additional UI/status strings audited for all four supported languages.
        dict.put("● CTS OLVASÁSI HIBA – VÁRAKOZÁS", new String[]{"● CTS READ ERROR – WAITING", "● CTS-LESEFEHLER – WARTE", "● ОШИБКА ЧТЕНИЯ CTS – ОЖИДАНИЕ"});
        dict.put("CTS olvasási hiba; nincs automatikus USB Engine-helyreállítás.\\n", new String[]{"CTS read error; automatic USB Engine recovery is disabled.\\n", "CTS-Lesefehler; automatische USB-Engine-Wiederherstellung ist deaktiviert.\\n", "Ошибка чтения CTS; автоматическое восстановление USB Engine отключено.\\n"});
        dict.put("Interfész csatlakoztatva.", new String[]{"Interface connected.", "Schnittstelle verbunden.", "Интерфейс подключён."});
        dict.put("● INTERFÉSZ KERESÉSE...", new String[]{"● SEARCHING FOR INTERFACE...", "● SUCHE NACH SCHNITTSTELLE...", "● ПОИСК ИНТЕРФЕЙСА..."});
        dict.put("● KÉSZENLÉT", new String[]{"● STANDBY", "● BEREITSCHAFT", "● ОЖИДАНИЕ"});
        dict.put("● ADÁSRA KÉSZ – VÉTELI KÉSZENLÉT", new String[]{"● READY TO TRANSMIT – RECEIVING STANDBY", "● SENDEBEREIT – EMPFANGSBEREITSCHAFT", "● ГОТОВ К ПЕРЕДАЧЕ – ОЖИДАНИЕ ПРИЁМА"});
        dict.put("RÁDIÓ VÉTELI ÁLLAPOT", new String[]{"RADIO RECEIVE STATUS", "FUNKEMPFANGSSTATUS", "СОСТОЯНИЕ РАДИОПРИЁМА"});
        dict.put("RÁDIÓ ADÁSI ÁLLAPOT", new String[]{"RADIO TRANSMIT STATUS", "FUNKSENDESTATUS", "СОСТОЯНИЕ РАДИОПЕРЕДАЧИ"});
        dict.put("Zello telepítve – gondoskodj a futásáról", new String[]{"Zello installed – make sure it is running", "Zello installiert – stelle sicher, dass es läuft", "Zello установлено — убедитесь, что оно запущено"});
        dict.put("Roger hangjelzés", new String[]{"Roger tone", "Roger-Ton", "Сигнал Roger"});
        dict.put("Mentés", new String[]{"Save", "Speichern", "Сохранить"});
        dict.put("Zello indítása", new String[]{"Start Zello", "Zello starten", "Запустить Zello"});
        dict.put("További tartalom lefelé", new String[]{"More content below", "Weitere Inhalte unten", "Дополнительное содержимое ниже"});
        dict.put("Zello nincs telepítve", new String[]{"Zello is not installed", "Zello ist nicht installiert", "Zello не установлено"});
        dict.put("A Zello nem indítható el.", new String[]{"Zello could not be started.", "Zello konnte nicht gestartet werden.", "Не удалось запустить Zello."});
        dict.put("A Zello nincs telepítve vagy nem található indítható alkalmazás.", new String[]{"Zello is not installed or no launchable app was found.", "Zello ist nicht installiert oder es wurde keine startfähige App gefunden.", "Zello не установлено или запускаемое приложение не найдено."});
        dict.put("A Zello Play Áruház-oldala nem nyitható meg.", new String[]{"Zello's Google Play page could not be opened.", "Die Google-Play-Seite von Zello konnte nicht geöffnet werden.", "Не удалось открыть страницу Zello в Google Play."});
        dict.put("Zello PTT teszt: elküldve → ", new String[]{"Zello PTT test: sent → ", "Zello-PTT-Test: gesendet → ", "Тест PTT Zello: отправлено → "});
        dict.put("Zello broadcast hiba: ", new String[]{"Zello broadcast error: ", "Zello-Broadcast-Fehler: ", "Ошибка трансляции Zello: "});
        dict.put("RTS: NINCS KAPCSOLAT", new String[]{"RTS: NOT CONNECTED", "RTS: NICHT VERBUNDEN", "RTS: НЕТ ПОДКЛЮЧЕНИЯ"});
        dict.put("Diagnosztikai ZIP sikeresen mentve.", new String[]{"Diagnostic ZIP saved successfully.", "Diagnose-ZIP erfolgreich gespeichert.", "Диагностический ZIP успешно сохранён."});
        dict.put("ZIP mentési hiba: ", new String[]{"ZIP save error: ", "Fehler beim Speichern der ZIP-Datei: ", "Ошибка сохранения ZIP: "});
        dict.put("Naplómentési hiba: ", new String[]{"Log save error: ", "Fehler beim Speichern des Protokolls: ", "Ошибка сохранения журнала: "});
        dict.put("E-mail előkészítési hiba: ", new String[]{"Email preparation error: ", "Fehler bei der E-Mail-Vorbereitung: ", "Ошибка подготовки электронной почты: "});
        dict.put("A ZIP exportálása nem indítható: ", new String[]{"ZIP export could not be started: ", "ZIP-Export konnte nicht gestartet werden: ", "Не удалось начать экспорт ZIP: "});
        dict.put("A napló exportálása nem indítható: ", new String[]{"Log export could not be started: ", "Protokoll-Export konnte nicht gestartet werden: ", "Не удалось начать экспорт журнала: "});
        dict.put("Nyelv", new String[]{"Language", "Sprache", "Язык"});
        dict.put("Orfeusz Gateway frissítés", new String[]{"Orfeusz Gateway update", "Orfeusz-Gateway-Update", "Обновление Orfeusz Gateway"});
        dict.put("HANGFELDOLGOZÁS", new String[]{"AUDIO PROCESSING", "AUDIOVERARBEITUNG", "ОБРАБОТКА АУДИО"});
        dict.put("PAPAGÁJ HANGMÓD", new String[]{"PAPAGAJ AUDIO MODE", "PAPAGEI-AUDIOMODUS", "АУДИОРЕЖИМ РЕТРАНСЛЯТОРА"});
        dict.put("Beszédoptimalizált mód", new String[]{"Speech-optimized mode", "Sprachoptimierter Modus", "Режим оптимизации речи"});
        dict.put("Orfeusz rádióchat mód (Telegram és más digitális rádiós adatátvitel)", new String[]{"Orfeusz radio chat mode (Telegram and other digital radio data transmission)", "Orfeusz-Radiochat-Modus (Telegram und andere digitale Funkdatenübertragung)", "Режим радиочата Orfeusz (Telegram и другая цифровая радиопередача данных)"});
        dict.put("Beszédoptimalizáló DSP (szűrés + AGC + limiter)", new String[]{"Speech optimization DSP (filtering + AGC + limiter)", "Sprachoptimierungs-DSP (Filterung + AGC + Limiter)", "DSP оптимизации речи (фильтрация + AGC + ограничитель)"});
        dict.put("Zajzár / halk háttérzaj csökkentése", new String[]{"Noise gate / reduce low-level background noise", "Rauschsperre / leise Hintergrundgeräusche reduzieren", "Шумоподавитель / снижение тихого фонового шума"});
        dict.put("Audio puffer mérete", new String[]{"Audio buffer size", "Audiopuffergröße", "Размер аудиобуфера"});
        dict.put("Gyorsított visszajátszás", new String[]{"Accelerated playback", "Beschleunigte Wiedergabe", "Ускоренное воспроизведение"});
        dict.put("Gyorsított visszajátszás sebessége (hangmagasság-megőrzéssel)", new String[]{"Accelerated playback speed (pitch preserved)", "Wiedergabegeschwindigkeit (Tonhöhe bleibt erhalten)", "Скорость воспроизведения (с сохранением высоты тона)"});
        dict.put("A sebességet itt választhatod ki; a gyorsítás kézzel vagy DTMF-paranccsal kapcsolható.", new String[]{"Select the speed here; acceleration can be toggled manually or by DTMF command.", "Wähle hier die Geschwindigkeit; die Beschleunigung kann manuell oder per DTMF-Befehl ein- und ausgeschaltet werden.", "Выберите скорость здесь; ускорение можно включать вручную или командой DTMF."});
        dict.put("DTMF PARANCSKÓDOK", new String[]{"DTMF COMMAND CODES", "DTMF-BEFEHLSCODES", "КОДЫ КОМАНД DTMF"});
        dict.put("A beállítások módosításkor automatikusan mentődnek. A puffer mérete a Papagáj mód következő újraindításakor lép életbe.", new String[]{"Settings are saved automatically when changed. The buffer size takes effect the next time Voice Repeater mode is restarted.", "Änderungen werden automatisch gespeichert. Die Puffergröße wird beim nächsten Neustart des Sprachrepeater-Modus übernommen.", "Настройки сохраняются автоматически. Размер буфера применяется при следующем перезапуске режима голосового ретранслятора."});
        dict.put("Papagáj beállítások", new String[]{"Voice repeater settings", "Sprachrepeater-Einstellungen", "Настройки голосового ретранслятора"});
        dict.put("Kód betanítása rádióról", new String[]{"Learn code from radio", "Code per Funk anlernen", "Обучить код по радио"});
        dict.put("Kód kézi megadása", new String[]{"Enter code manually", "Code manuell eingeben", "Ввести код вручную"});
        dict.put("Kód törlése", new String[]{"Delete code", "Code löschen", "Удалить код"});
        dict.put("A DTMF-kód törölve.", new String[]{"DTMF code deleted.", "DTMF-Code gelöscht.", "Код DTMF удалён."});
        dict.put("Pontosan 2 DTMF karakter", new String[]{"Exactly 2 DTMF characters", "Genau 2 DTMF-Zeichen", "Ровно 2 символа DTMF"});
        dict.put("kézi kód", new String[]{"manual code", "manueller Code", "ручной код"});
        dict.put("Elfogadott karakterek: 0–9, A–D, * és #. Pontosan 2 karakter szükséges.", new String[]{"Accepted characters: 0–9, A–D, * and #. Exactly 2 characters are required.", "Zulässige Zeichen: 0–9, A–D, * und #. Genau 2 Zeichen sind erforderlich.", "Допустимые символы: 0–9, A–D, * и #. Требуется ровно 2 символа."});
        dict.put("Érvénytelen DTMF-kód. Pontosan 2 karakter szükséges.", new String[]{"Invalid DTMF code. Exactly 2 characters are required.", "Ungültiger DTMF-Code. Genau 2 Zeichen sind erforderlich.", "Неверный код DTMF. Требуется ровно 2 символа."});
        dict.put("Ez a kód már egy másik funkcióhoz van rendelve.", new String[]{"This code is already assigned to another function.", "Dieser Code ist bereits einer anderen Funktion zugeordnet.", "Этот код уже назначен другой функции."});
        dict.put("DTMF-kód elmentve: ", new String[]{"DTMF code saved: ", "DTMF-Code gespeichert: ", "Код DTMF сохранён: "});
        dict.put("A DTMF-tanítás nem indult el: ", new String[]{"DTMF learning could not be started: ", "DTMF-Anlernen konnte nicht gestartet werden: ", "Не удалось запустить обучение DTMF: "});
        dict.put("Kódtanítás aktív 30 másodpercig. Küldd el mindkét DTMF-karaktert; az első önmagában nem mentődik el.", new String[]{"Code learning is active for 30 seconds. Send both DTMF characters; the first character is not saved by itself.", "Das Anlernen ist 30 Sekunden aktiv. Sende beide DTMF-Zeichen; das erste Zeichen wird nicht allein gespeichert.", "Обучение коду активно 30 секунд. Передайте оба символа DTMF; первый символ отдельно не сохраняется."});
        dict.put("A DTMF-kódtanítás 30 másodperc után lejárt.", new String[]{"DTMF code learning timed out after 30 seconds.", "Das DTMF-Anlernen ist nach 30 Sekunden abgelaufen.", "Время обучения коду DTMF истекло через 30 секунд."});
        dict.put("PAPAGÁJ BE", new String[]{"VOICE REPEATER ON", "SPRACHREPEATER EIN", "ГОЛОСОВОЙ РЕТРАНСЛЯТОР ВКЛ"});
        dict.put("PAPAGÁJ KI", new String[]{"VOICE REPEATER OFF", "SPRACHREPEATER AUS", "ГОЛОСОВОЙ РЕТРАНСЛЯТОР ВЫКЛ"});
        dict.put("Papagáj", new String[]{"Voice repeater", "Sprachrepeater", "Голосовой ретранслятор"});
        dict.put("kikapcsolva", new String[]{"off", "aus", "выключен"});
        dict.put("Papagáj beállítások / DTMF-kódok", new String[]{"Voice repeater settings / DTMF codes", "Sprachrepeater-Einstellungen / DTMF-Codes", "Настройки голосового ретранслятора / коды DTMF"});
        dict.put("Átjátszás váltása (BE / KI)", new String[]{"Toggle voice repeater (ON / OFF)", "Sprachrepeater umschalten (EIN / AUS)", "Переключить голосовой ретранслятор (ВКЛ / ВЫКЛ)"});
        dict.put("Beszédoptimalizálás váltása (BE / KI)", new String[]{"Toggle speech optimization (ON / OFF)", "Sprachoptimierung umschalten (EIN / AUS)", "Переключить оптимизацию речи (ВКЛ / ВЫКЛ)"});
        dict.put("Roger hang váltása (BE / KI)", new String[]{"Toggle Roger tone (ON / OFF)", "Roger-Ton umschalten (EIN / AUS)", "Переключить сигнал Roger (ВКЛ / ВЫКЛ)"});
        dict.put("Beszédgyorsítás váltása (BE / KI)", new String[]{"Toggle speech acceleration (ON / OFF)", "Sprachbeschleunigung umschalten (EIN / AUS)", "Переключить ускорение речи (ВКЛ / ВЫКЛ)"});
        dict.put("Állapot lekérdezése", new String[]{"Request status", "Status abfragen", "Запросить состояние"});
        dict.put("ÁTJÁTSZÁS AKTÍV – DTMF FIGYELÉS AKTÍV", new String[]{"REPEATER ACTIVE – DTMF MONITORING ACTIVE", "REPEATER AKTIV – DTMF-ÜBERWACHUNG AKTIV", "РЕТРАНСЛЯЦИЯ АКТИВНА – КОНТРОЛЬ DTMF АКТИВЕН"});
        dict.put("ÁTJÁTSZÁS SZÜNETEL – DTMF FIGYELÉS AKTÍV", new String[]{"REPEATER PAUSED – DTMF MONITORING ACTIVE", "REPEATER PAUSIERT – DTMF-ÜBERWACHUNG AKTIV", "РЕТРАНСЛЯЦИЯ ПРИОСТАНОВЛЕНА – КОНТРОЛЬ DTMF АКТИВЕН"});
        dict.put("PAPAGÁJ FIGYEL – CTS VÉTELRE VÁR", new String[]{"VOICE REPEATER MONITORING – WAITING FOR CTS RECEIVE", "SPRACHREPEATER-ÜBERWACHUNG – WARTE AUF CTS-EMPFANG", "МОНИТОРИНГ ГОЛОСОВОГО РЕТРАНСЛЯТОРА – ОЖИДАНИЕ ПРИЁМА CTS"});
        dict.put("PAPAGÁJ KIKAPCSOLVA", new String[]{"VOICE REPEATER OFF", "SPRACHREPEATER AUS", "ГОЛОСОВОЙ РЕТРАНСЛЯТОР ВЫКЛ"});
        dict.put("PAPAGÁJ FIGYEL – CTS VÉTELRE VÁR (MIKROFON KÉSZENLÉTBEN ZÁRVA)", new String[]{"VOICE REPEATER MONITORING – WAITING FOR CTS (MICROPHONE CLOSED IN STANDBY)", "SPRACHREPEATER-ÜBERWACHUNG – WARTE AUF CTS (MIKROFON IM STANDBY GESCHLOSSEN)", "МОНИТОРИНГ ГОЛОСОВОГО РЕТРАНСЛЯТОРА – ОЖИДАНИЕ CTS (МИКРОФОН В РЕЖИМЕ ОЖИДАНИЯ ЗАКРЫТ)"});
        dict.put("PAPAGÁJ FIGYEL – CTS VÉTELRE VÁR (MIKROFON LEZÁRVA)", new String[]{"VOICE REPEATER MONITORING – WAITING FOR CTS (MICROPHONE CLOSED)", "SPRACHREPEATER-ÜBERWACHUNG – WARTE AUF CTS (MIKROFON GESCHLOSSEN)", "МОНИТОРИНГ ГОЛОСОВОГО РЕТРАНСЛЯТОРА – ОЖИДАНИЕ CTS (МИКРОФОН ЗАКРЫТ)"});
        dict.put("ÁTJÁTSZÁS SZÜNETELTETVE – DTMF FIGYELÉS AKTÍV", new String[]{"REPEATER PAUSED – DTMF MONITORING ACTIVE", "REPEATER PAUSIERT – DTMF-ÜBERWACHUNG AKTIV", "РЕТРАНСЛЯЦИЯ ПРИОСТАНОВЛЕНА – КОНТРОЛЬ DTMF АКТИВЕН"});
        dict.put("ÜRES / NÉMA VÉTEL KISZŰRVE – KÉSZENLÉT", new String[]{"EMPTY / SILENT RECEIVE FILTERED – STANDBY", "LEERER / STUMMER EMPFANG GEFILTERT – BEREITSCHAFT", "ПУСТОЙ / БЕЗЗВУЧНЫЙ ПРИЁМ ОТФИЛЬТРОВАН – ОЖИДАНИЕ"});
        dict.put("Bezárás", new String[]{"Close", "Schließen", "Закрыть"});
        dict.put("Mégse", new String[]{"Cancel", "Abbrechen", "Отмена"});
        dict.put("Mentés", new String[]{"Save", "Speichern", "Сохранить"});
        dict.put("Végrehajtva.", new String[]{"Executed.", "Ausgeführt.", "Выполнено."});
        dict.put("CTS VÉTEL – MIKROFON AKTÍV", new String[]{"CTS RECEIVE – MICROPHONE ACTIVE", "CTS-EMPFANG – MIKROFON AKTIV", "ПРИЁМ CTS – МИКРОФОН АКТИВЕН"});
        dict.put("75 S VÉGE – CSONKA ÜZENET TOVÁBBÍTÁSA", new String[]{"75 S LIMIT – FORWARDING TRUNCATED MESSAGE", "75-S-GRENZE – GEKÜRZTE NACHRICHT WIRD ÜBERTRAGEN", "ЛИМИТ 75 С – ПЕРЕДАЧА ОБРЕЗАННОГО СООБЩЕНИЯ"});
        dict.put("VÉTEL / FELVÉTEL", new String[]{"RECEIVE / RECORDING", "EMPFANG / AUFNAHME", "ПРИЁМ / ЗАПИСЬ"});
        dict.put("VISSZAJÁTSZÁS", new String[]{"PLAYBACK", "WIEDERGABE", "ВОСПРОИЗВЕДЕНИЕ"});
        dict.put("Papagáj visszajátszás megszakítva", new String[]{"Voice repeater playback interrupted", "Sprachrepeater-Wiedergabe unterbrochen", "Воспроизведение голосового ретранслятора прервано"});
        dict.put("Papagáj: ", new String[]{"Voice repeater: ", "Sprachrepeater: ", "Голосовой ретранслятор: "});
        dict.put("nincs kód", new String[]{"no code", "kein Code", "нет кода"});
        dict.put("új kód szükséges", new String[]{"new code required", "neuer Code erforderlich", "требуется новый код"});
        String[] vals = dict.get(hu);
        if (vals == null) return hu;
        int index = "en".equals(lang) ? 0 : ("de".equals(lang) ? 1 : 2);
        return vals[index];
    }

    private void chooseLanguage() {
        final String[] codes = {"hu", "en", "de", "ru"};
        final String[] names = {"Magyar", "English", "Deutsch", "Русский"};
        int selected = 0;
        String current = getLanguage();
        for (int i = 0; i < codes.length; i++) if (codes[i].equals(current)) selected = i;
        AlertDialog languageDialog = new AlertDialog.Builder(this)
                .setTitle(tr("Nyelv"))
                .setSingleChoiceItems(names, selected, (dialog, which) -> {
                    gatewayPrefs.edit().putString("ui_language", codes[which]).apply();
                    dialog.dismiss();
                    recreate();
                })
                .setNegativeButton(tr("Bezárás"), null)
                .create();
        languageDialog.setOnShowListener(d -> styleDialogButtons(languageDialog));
        languageDialog.show();
    }

    private void pruneDiagnosticLogLocked() {
        long cutoff = System.currentTimeMillis() - LOG_RETENTION_MS;
        for (int i = diagnosticLogEpochs.size() - 1; i >= 0; i--) {
            if (diagnosticLogEpochs.get(i) < cutoff) {
                diagnosticLogEpochs.remove(i);
                diagnosticLog.remove(i);
            }
        }
        while (diagnosticLog.size() > 1500) {
            diagnosticLog.remove(diagnosticLog.size() - 1);
            diagnosticLogEpochs.remove(diagnosticLogEpochs.size() - 1);
        }
    }



    private String papagajCodePref(String commandKey) { return "papagaj_dtmf_" + commandKey; }

    /** Preserve one existing learned code when upgrading from separate ON/OFF commands. */
    private void migrateLegacyPapagajDtmfCodes() {
        migrateLegacyPapagajCode("papagaj_toggle", "papagaj_on", "papagaj_off");
        migrateLegacyPapagajCode("dsp_toggle", "dsp_on", "dsp_off");
        migrateLegacyPapagajCode("roger_toggle", "roger_on", "roger_off");
    }

    private void migrateLegacyPapagajCode(String target, String legacyOn, String legacyOff) {
        String targetPref = papagajCodePref(target);
        if (!gatewayPrefs.getString(targetPref, "").isEmpty()) return;
        String code = gatewayPrefs.getString(papagajCodePref(legacyOn), "");
        if (code.isEmpty()) code = gatewayPrefs.getString(papagajCodePref(legacyOff), "");
        if (!code.isEmpty()) gatewayPrefs.edit().putString(targetPref, code).apply();
    }

    private void showPapagajCommandSettings() {
        migrateLegacyPapagajDtmfCodes();
        if (papagajSettingsDialog != null && papagajSettingsDialog.isShowing()) {
            papagajSettingsDialog.dismiss();
        }
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(14);
        content.setPadding(pad, dp(4), pad, dp(4));

        // VOX-only controls: these are hidden entirely in USB-UART mode.
        LinearLayout voxSection = new LinearLayout(this);
        voxSection.setOrientation(LinearLayout.VERTICAL);
        voxSection.setPadding(dp(8), dp(6), dp(8), dp(8));
        voxSection.setBackground(orangeOutline(Color.rgb(18, 18, 18), Color.rgb(255, 145, 55), dp(10)));
        voxSection.setVisibility(papagajModeActive && isVoxHoldEnabled() ? View.VISIBLE : View.GONE);
        TextView voxHeader = new TextView(this);
        voxHeader.setText(tr("VOX BEÁLLÍTÁSOK"));
        voxHeader.setTextColor(Color.rgb(255, 145, 55));
        voxHeader.setTextSize(14);
        voxHeader.setTypeface(null, Typeface.BOLD);
        voxSection.addView(voxHeader);

        int savedThreshold = gatewayPrefs.getInt("papagaj_vox_threshold", 500);
        int sensitivity = Math.max(0, Math.min(10, Math.round((2034 - savedThreshold) / 193.2f)));
        TextView sensitivityLabel = new TextView(this);
        sensitivityLabel.setTextColor(Color.WHITE);
        sensitivityLabel.setText(tr("VOX érzékenység") + ": " + sensitivity + "/10");
        voxSection.addView(sensitivityLabel);
        SeekBar sensitivitySeek = new SeekBar(this);
        sensitivitySeek.setMax(10);
        sensitivitySeek.setProgress(sensitivity - 1);
        voxSection.addView(sensitivitySeek);
        sensitivitySeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int level = progress;
                int threshold = 2034 - level * 193;
                sensitivityLabel.setText(tr("VOX érzékenység") + ": " + level + "/10");
                gatewayPrefs.edit().putInt("papagaj_vox_threshold", threshold).apply();
                if (papagajAudioEngine != null) papagajAudioEngine.setVoxThreshold(threshold);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });

        int savedRelease = gatewayPrefs.getInt("papagaj_vox_release_ms", 600);
        TextView releaseLabel = new TextView(this);
        releaseLabel.setTextColor(Color.WHITE);
        releaseLabel.setText(tr("VOX timeout / csendidő") + ": " + savedRelease + " ms");
        voxSection.addView(releaseLabel);
        SeekBar releaseSeek = new SeekBar(this);
        releaseSeek.setMax(18);
        releaseSeek.setProgress(Math.max(0, Math.min(18, (savedRelease - 200) / 100)));
        voxSection.addView(releaseSeek);
        releaseSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int delay = 200 + progress * 100;
                releaseLabel.setText(tr("VOX timeout / csendidő") + ": " + delay + " ms");
                gatewayPrefs.edit().putInt("papagaj_vox_release_ms", delay).apply();
                if (papagajAudioEngine != null) papagajAudioEngine.setVoxReleaseMs(delay);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        TextView voxHint = new TextView(this);
        voxHint.setText(tr("Ezek a beállítások csak VOX módban érvényesek."));
        voxHint.setTextColor(Color.LTGRAY);
        voxHint.setTextSize(11);
        voxSection.addView(voxHint);
        content.addView(voxSection);

        TextView audioHeader = new TextView(this);
        audioHeader.setText(tr("HANGFELDOLGOZÁS"));
        audioHeader.setTextColor(Color.rgb(255, 145, 55));
        audioHeader.setTextSize(14);
        audioHeader.setTypeface(null, Typeface.BOLD);
        content.addView(audioHeader);

        createPapagajAudioModeSelector(content);

        TextView bufferTitle = new TextView(this);
        bufferTitle.setText(tr("Audio puffer mérete"));
        bufferTitle.setTextColor(Color.WHITE);
        bufferTitle.setPadding(0, dp(8), 0, dp(2));
        content.addView(bufferTitle);

        RadioGroup bufferGroup = new RadioGroup(this);
        bufferGroup.setOrientation(RadioGroup.HORIZONTAL);
        String[] bufferLabels = {"1×", "2×", "4×"};
        int[] bufferValues = {1, 2, 4};
        int selectedBuffer = gatewayPrefs.getInt("papagaj_audio_buffer_multiplier", 2);
        for (int i = 0; i < bufferValues.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setText(bufferLabels[i]);
            option.setTag(bufferValues[i]);
            option.setTextColor(Color.WHITE);
            option.setId(ViewGroup.generateViewId());
            bufferGroup.addView(option);
            if (bufferValues[i] == selectedBuffer) bufferGroup.check(option.getId());
        }
        content.addView(bufferGroup);

        // Playback output remains fixed at 100%; do not expose a gain warning/control.
        gatewayPrefs.edit().putInt("papagaj_playback_gain_percent", 100).apply();
        if (papagajAudioEngine != null) papagajAudioEngine.setPlaybackGain(1.0f);

        CheckBox speedEnabled = new CheckBox(this);
        speedEnabled.setText(tr("Gyorsított visszajátszás"));
        speedEnabled.setTextColor(Color.WHITE);
        speedEnabled.setChecked(gatewayPrefs.getBoolean("papagaj_playback_speed_enabled", false));
        content.addView(speedEnabled);

        TextView speedTitle = new TextView(this);
        speedTitle.setText(tr("Gyorsított visszajátszás sebessége (hangmagasság-megőrzéssel)"));
        speedTitle.setTextColor(Color.WHITE);
        speedTitle.setPadding(0, dp(8), 0, dp(2));
        content.addView(speedTitle);
        RadioGroup speedGroup = new RadioGroup(this);
        speedGroup.setOrientation(RadioGroup.HORIZONTAL);
        int savedSpeed = gatewayPrefs.getInt("papagaj_playback_speed_factor", 15);
        if (savedSpeed >= 20) {
            savedSpeed = 18;
            gatewayPrefs.edit().putInt("papagaj_playback_speed_factor", 18).apply();
        }
        for (int speed : new int[]{15, 18}) {
            RadioButton option = new RadioButton(this);
            option.setText(speed == 15 ? "1,5×" : "1,8×");
            option.setTag(speed);
            option.setTextColor(Color.WHITE);
            option.setId(ViewGroup.generateViewId());
            speedGroup.addView(option);
            if (speed == savedSpeed) speedGroup.check(option.getId());
        }
        content.addView(speedGroup);
        speedGroup.setEnabled(speedEnabled.isChecked());
        for (int i = 0; i < speedGroup.getChildCount(); i++) speedGroup.getChildAt(i).setEnabled(speedEnabled.isChecked());
        speedEnabled.setOnCheckedChangeListener((button, checked) -> {
            gatewayPrefs.edit().putBoolean("papagaj_playback_speed_enabled", checked).apply();
            int factor = gatewayPrefs.getInt("papagaj_playback_speed_factor", 15);
            speedGroup.setEnabled(checked);
            for (int i = 0; i < speedGroup.getChildCount(); i++) speedGroup.getChildAt(i).setEnabled(checked);
            if (papagajAudioEngine != null) papagajAudioEngine.setPlaybackSpeed(checked, factor / 10f);
            logDiagnostic("PAPAGAJ-AUDIO", "Gyorsított visszajátszás kézi kapcsoló: " + (checked ? "BE" : "KI"));
        });
        TextView speedHint = new TextView(this);
        speedHint.setText(tr("A sebességet itt választhatod ki; a gyorsítás kézzel vagy DTMF-paranccsal kapcsolható."));
        speedHint.setTextColor(Color.LTGRAY);
        speedHint.setTextSize(11);
        content.addView(speedHint);
        speedGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == -1) return;
            RadioButton selected = group.findViewById(checkedId);
            if (selected == null || !(selected.getTag() instanceof Integer)) return;
            int factor = (Integer) selected.getTag();
            gatewayPrefs.edit().putInt("papagaj_playback_speed_factor", factor).apply();
            if (papagajAudioEngine != null) {
                papagajAudioEngine.setPlaybackSpeed(
                        gatewayPrefs.getBoolean("papagaj_playback_speed_enabled", false), factor / 10f);
            }
            logDiagnostic("PAPAGAJ-AUDIO", "Visszajátszási sebesség beállítva: " + (factor / 10f) + "x");
        });

        TextView dtmfHeader = new TextView(this);
        dtmfHeader.setText(tr("DTMF PARANCSKÓDOK"));
        dtmfHeader.setTextColor(Color.rgb(255, 145, 55));
        dtmfHeader.setTextSize(14);
        dtmfHeader.setTypeface(null, Typeface.BOLD);
        dtmfHeader.setPadding(0, dp(14), 0, dp(4));
        content.addView(dtmfHeader);

        for (int i = 0; i < PAPAGAJ_COMMAND_KEYS.length; i++) {
            final String key = PAPAGAJ_COMMAND_KEYS[i];
            final String label = PAPAGAJ_COMMAND_LABELS[i];
            String code = gatewayPrefs.getString(papagajCodePref(key), "");
            String shownCode = code.isEmpty() ? tr("nincs kód") : (isValidPapagajDtmfCode(code) ? code : tr("új kód szükséges"));
            Button command = new Button(this);
            command.setAllCaps(false);
            command.setText(tr(label) + "  [" + shownCode + "]");
            command.setTextColor(Color.WHITE);
            command.setTextSize(13);
            command.setMinHeight(dp(42));
            command.setOnClickListener(v -> {
                if (papagajSettingsDialog != null && papagajSettingsDialog.isShowing())
                    papagajSettingsDialog.dismiss();
                showPapagajCodeEditor(key, label);
            });
            content.addView(command, new LinearLayout.LayoutParams(-1, -2));
        }

        TextView hint = new TextView(this);
        hint.setText(tr("A beállítások módosításkor automatikusan mentődnek. A puffer mérete a Papagáj mód következő újraindításakor lép életbe."));
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(12);
        hint.setPadding(0, dp(8), 0, 0);
        content.addView(hint);

        // Audio profile is controlled by the shared mode selector.
        bufferGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == -1) return;
            RadioButton selected = group.findViewById(checkedId);
            if (selected == null || !(selected.getTag() instanceof Integer)) return;
            int multiplier = (Integer) selected.getTag();
            gatewayPrefs.edit().putInt("papagaj_audio_buffer_multiplier", multiplier).apply();
            logDiagnostic("PAPAGAJ-AUDIO", "Audio puffer=" + multiplier + "x (újraindítás után aktív)");
        });

        ScrollView settingsScroll = new ScrollView(this);
        settingsScroll.setFillViewport(false);
        settingsScroll.setClipToPadding(false);
        settingsScroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Papagáj beállítások"))
                .setView(settingsScroll)
                .setPositiveButton(tr("Bezárás"), null)
                .create();
        papagajSettingsDialog = dialog;
        dialog.setOnShowListener(v -> {
            styleDialogButtons(dialog);
            android.view.Window window = dialog.getWindow();
            if (window != null) {
                android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        Math.min((int) (metrics.heightPixels * 0.78f), dp(680)));
            }
            Button closeButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (closeButton != null) closeButton.setOnClickListener(view -> {
                dialog.dismiss();
            });
        });
        dialog.setOnDismissListener(d -> {
            if (papagajSettingsDialog == dialog) papagajSettingsDialog = null;
        });
        dialog.show();
    }

    private void showPapagajCodeEditor(String key, String label) {
        String[] choices = {tr("Kód betanítása rádióról"), tr("Kód kézi megadása"), tr("Kód törlése")};
        new AlertDialog.Builder(this).setTitle(label)
                .setItems(choices, (d, which) -> {
                    if (which == 0) beginPapagajDtmfLearning(key);
                    else if (which == 1) showManualPapagajCodeEntry(key, label);
                    else {
                        gatewayPrefs.edit().remove(papagajCodePref(key)).apply();
                        Toast.makeText(this, tr("A DTMF-kód törölve."), Toast.LENGTH_SHORT).show();
                        showPapagajCommandSettings();
                    }
                }).show();
    }

    private void showManualPapagajCodeEntry(String key, String label) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(tr("Pontosan 2 DTMF karakter"));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2), new InputFilter.AllCaps()});
        input.setText(gatewayPrefs.getString(papagajCodePref(key), ""));
        new AlertDialog.Builder(this).setTitle(tr(label) + " – " + tr("kézi kód"))
                .setMessage(tr("Elfogadott karakterek: 0–9, A–D, * és #. Pontosan 2 karakter szükséges."))
                .setView(input) .setNegativeButton(tr("Mégse"), null)
                .setPositiveButton(tr("Mentés"), (d, w) -> {
                    String code = input.getText().toString().trim().toUpperCase(java.util.Locale.US);
                    if (!isValidPapagajDtmfCode(code)) {
                        Toast.makeText(this, tr("Érvénytelen DTMF-kód. Pontosan 2 karakter szükséges."), Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (isPapagajCodeDuplicate(key, code)) {
                        Toast.makeText(this, tr("Ez a kód már egy másik funkcióhoz van rendelve."), Toast.LENGTH_LONG).show();
                        return;
                    }
                    gatewayPrefs.edit().putString(papagajCodePref(key), code).apply();
                    Toast.makeText(this, tr("DTMF-kód elmentve: ") + code, Toast.LENGTH_SHORT).show();
                    showPapagajCommandSettings();
                }).show();
    }

    private boolean isValidPapagajDtmfCode(String code) {
        return code != null && code.length() == 2
                && code.matches("[0-9A-D*#]{2}");
    }

    private boolean isPapagajCodeDuplicate(String exceptKey, String code) {
        for (String key : PAPAGAJ_COMMAND_KEYS) {
            if (key.equals(exceptKey)) continue;
            if (code.equals(gatewayPrefs.getString(papagajCodePref(key), ""))) return true;
        }
        return false;
    }

    private void beginPapagajDtmfLearning(String key) {
        if (papagajDtmfLearning) {
            Toast.makeText(this, "Már folyamatban van egy kódtanítás.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!hasRadioAdapter()) {
            Toast.makeText(this, "A rádiós betanításhoz csatlakoztatott USB- vagy BLE-UART adapter szükséges.", Toast.LENGTH_LONG).show();
            return;
        }
        // A menüpont kiválasztása azonnal indítsa a tanulást; nincs külön megerősítő ablak.
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingPapagajCodeKey = key;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_PAPAGAJ_AUDIO_PERMISSION);
        } else {
            startPapagajDtmfLearning(key);
        }
    }

    private void startPapagajDtmfLearning(String key) {
        if (papagajDtmfLearning) return;
        if (papagajModeActive && papagajAudioEngine == null) {
            Toast.makeText(this, "A Papagáj hangfigyelése nem aktív; indítsd újra a Papagáj módot.", Toast.LENGTH_LONG).show();
            return;
        }
        pendingPapagajCodeKey = key;
        papagajDtmfLearning = true;

        // If Papagaj is already running, reuse its AudioRecord/Goertzel decoder.
        // Never open a second microphone capture session over the active engine.
        if (!papagajModeActive) {
            papagajAudioEngine = new PapagajAudioEngine(new PapagajAudioEngine.Listener() {
                @Override public void onPttRequest(boolean transmit) { /* DTMF tanítás alatt nincs adás. */ }
                @Override public void onRogerRequested() { }
                @Override public void onDtmf(String digits) {
                    handler.post(() -> completePapagajDtmfLearning(digits));
                }
                @Override public void onState(String state) { }
                @Override public void onError(String error) {
                    handler.post(() -> {
                        Toast.makeText(MainActivity.this, error, Toast.LENGTH_LONG).show();
                        stopPapagajDtmfLearning();
                    });
                }
            });
            try {
                papagajAudioEngine.startDtmfLearning();
                if (receiveDetected) papagajAudioEngine.setReceive(true);
            } catch (Exception e) {
                stopPapagajDtmfLearning();
                Toast.makeText(this, tr("A DTMF-tanítás nem indult el: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
        }

        handler.removeCallbacks(papagajDtmfLearningTimeout);
        handler.postDelayed(papagajDtmfLearningTimeout, 30000L);
        Toast.makeText(this, tr("Kódtanítás aktív 30 másodpercig. Küldd el mindkét DTMF-karaktert; az első önmagában nem mentődik el."), Toast.LENGTH_LONG).show();
    }

    private void completePapagajDtmfLearning(String digits) {
        if (!papagajDtmfLearning || pendingPapagajCodeKey == null) return;
        String learned = digits == null ? "" : digits.toUpperCase(java.util.Locale.US);
        if (!isValidPapagajDtmfCode(learned)) {
            Toast.makeText(this, "A felismert kód nem megfelelő: pontosan 2 karakter szükséges.", Toast.LENGTH_LONG).show();
            return;
        }
        String keyNow = pendingPapagajCodeKey;
        if (isPapagajCodeDuplicate(keyNow, learned)) {
            Toast.makeText(this, "Ez a kód már másik funkcióhoz van rendelve. Taníts be egy másikat.", Toast.LENGTH_LONG).show();
            return;
        }
        gatewayPrefs.edit().putString(papagajCodePref(keyNow), learned).apply();
        stopPapagajDtmfLearning();
        Toast.makeText(this, "Kód betanítva és elmentve: " + learned, Toast.LENGTH_LONG).show();
        showPapagajCommandSettings();
    }

    private void stopPapagajDtmfLearning() {
        handler.removeCallbacks(papagajDtmfLearningTimeout);
        papagajDtmfLearning = false;
        pendingPapagajCodeKey = null;
        if (papagajAudioEngine != null && !papagajModeActive) {
            papagajAudioEngine.stop();
            papagajAudioEngine = null;
        }
    }

    private void handlePapagajDtmf(String digits) {
        if (papagajDtmfLearning) return;
        migrateLegacyPapagajDtmfCodes();
        if (digits == null || digits.isEmpty()) return;
        for (String key : PAPAGAJ_COMMAND_KEYS) {
            String configured = gatewayPrefs.getString(papagajCodePref(key), "");
            if (configured.isEmpty() || !configured.equalsIgnoreCase(digits)) continue;
            switch (key) {
                case "papagaj_toggle":
                    if (papagajModeActive && papagajAudioEngine != null) {
                        boolean enableRepeater = !papagajAudioEngine.isRepeaterEnabled();
                        papagajAudioEngine.setRepeaterEnabled(enableRepeater);
                        if (enableRepeater) {
                            updatePapagajState("ÁTJÁTSZÁS AKTÍV – DTMF FIGYELÉS AKTÍV");
                        } else {
                            updatePapagajState("ÁTJÁTSZÁS SZÜNETEL – DTMF FIGYELÉS AKTÍV");
                        }
                        papagajVoiceFeedback(papagajFeedbackText("repeater", enableRepeater));
                    }
                    break;
                case "dsp_toggle": {
                    boolean enabled = !gatewayPrefs.getBoolean(PREF_PAPAGAJ_DSP, true);
                    gatewayPrefs.edit().putBoolean(PREF_PAPAGAJ_DSP, enabled).apply();
                    if (papagajAudioEngine != null) papagajAudioEngine.setSpeechOptimizationEnabled(enabled);
                    papagajVoiceFeedback(papagajFeedbackText("dsp", enabled));
                    logDiagnostic("PAPAGAJ-COMMAND", "Beszédoptimalizálás váltva: " + (enabled ? "BE" : "KI"));
                    break;
                }
                case "roger_toggle": {
                    rogerEnabled = !rogerEnabled;
                    gatewayPrefs.edit().putBoolean("roger_enabled", rogerEnabled).apply();
                    updateRogerBadge();
                    papagajVoiceFeedback(papagajFeedbackText("roger", rogerEnabled));
                    logDiagnostic("PAPAGAJ-COMMAND", "Roger hang váltva: " + (rogerEnabled ? "BE" : "KI"));
                    break;
                }
                case "speed_toggle": {
                    boolean enabled = gatewayPrefs.getBoolean("papagaj_playback_speed_enabled", false);
                    int factor = gatewayPrefs.getInt("papagaj_playback_speed_factor", 15);
                    // Three-state cycle: 1.5x -> 1.8x -> OFF -> 1.5x.
                    if (!enabled) {
                        enabled = true;
                        factor = 15;
                    } else if (factor <= 15) {
                        enabled = true;
                        factor = 18;
                    } else {
                        enabled = false;
                        factor = 15;
                    }
                    gatewayPrefs.edit().putBoolean("papagaj_playback_speed_enabled", enabled)
                            .putInt("papagaj_playback_speed_factor", factor).apply();
                    if (papagajAudioEngine != null) papagajAudioEngine.setPlaybackSpeed(enabled, factor / 10f);
                    papagajVoiceFeedback(papagajFeedbackText("speed", enabled, factor));
                    logDiagnostic("PAPAGAJ-COMMAND", "Beszédgyorsítás ciklus: " + (enabled ? (factor / 10f) + "x BE" : "KI"));
                    break;
                }
                case "status":
                    if (papagajModeActive && papagajAudioEngine != null) {
                        papagajVoiceFeedback(getPapagajStatusAnnouncement());
                    }
                    break;
            }
            logDiagnostic("PAPAGAJ-COMMAND", "DTMF parancs végrehajtva: " + key);
            return;
        }
        logDiagnostic("PAPAGAJ-DTMF", "Ismeretlen DTMF-parancs: " + digits);
    }

    private String getAndroidUptimeSpeech() {
        long seconds = Math.max(0L, android.os.SystemClock.elapsedRealtime()) / 1000L;
        long days = seconds / 86400L;
        long hours = (seconds % 86400L) / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        boolean started = false;
        String lang = getLanguage();
        StringBuilder out = new StringBuilder();
        if (days > 0) {
            out.append(days).append(" ").append("en".equals(lang) ? "days" : "de".equals(lang) ? "Tage" : "ru".equals(lang) ? "дней" : "nap");
            started = true;
        }
        if (started || hours > 0) {
            if (out.length() > 0) out.append(" ");
            out.append(hours).append(" ").append("en".equals(lang) ? "hours" : "de".equals(lang) ? "Stunden" : "ru".equals(lang) ? "часов" : "óra");
            started = true;
        }
        if (started || minutes > 0) {
            if (out.length() > 0) out.append(" ");
            out.append(minutes).append(" ").append("en".equals(lang) ? "minutes" : "de".equals(lang) ? "Minuten" : "ru".equals(lang) ? "минут" : "perc");
            started = true;
        }
        if (!started) return "en".equals(lang) ? "less than one minute" : "de".equals(lang) ? "weniger als eine Minute" : "ru".equals(lang) ? "меньше одной минуты" : "kevesebb mint egy perc";
        return out.toString();
    }

    private String papagajFeedbackText(String function, boolean enabled) {
        String lang = getLanguage();
        if ("repeater".equals(function)) {
            if ("en".equals(lang)) return enabled ? "Papagaj repeater enabled." : "Papagaj repeater disabled.";
            if ("de".equals(lang)) return enabled ? "Papagaj-Weiterleitung eingeschaltet." : "Papagaj-Weiterleitung ausgeschaltet.";
            if ("ru".equals(lang)) return enabled ? "Ретрансляция Papagaj включена." : "Ретрансляция Papagaj выключена.";
            return enabled ? "Papagáj átjátszás bekapcsolva." : "Papagáj átjátszás kikapcsolva.";
        }
        if ("dsp".equals(function)) {
            if ("en".equals(lang)) return enabled ? "Speech optimization enabled." : "Speech optimization disabled.";
            if ("de".equals(lang)) return enabled ? "Sprachoptimierung eingeschaltet." : "Sprachoptimierung ausgeschaltet.";
            if ("ru".equals(lang)) return enabled ? "Оптимизация речи включена." : "Оптимизация речи выключена.";
            return enabled ? "Beszédoptimalizálás bekapcsolva." : "Beszédoptimalizálás kikapcsolva.";
        }
        if ("en".equals(lang)) return enabled ? "Roger tone enabled." : "Roger tone disabled.";
        if ("de".equals(lang)) return enabled ? "Roger-Ton eingeschaltet." : "Roger-Ton ausgeschaltet.";
        if ("ru".equals(lang)) return enabled ? "Сигнал Roger включён." : "Сигнал Roger выключен.";
        return enabled ? "Roger hangjelzés bekapcsolva." : "Roger hangjelzés kikapcsolva.";
    }

    private String papagajFeedbackText(String function, boolean enabled, int factor) {
        if (!"speed".equals(function)) return papagajFeedbackText(function, enabled);
        String lang = getLanguage();
        if (!enabled) return "en".equals(lang) ? "Speech acceleration disabled." : "de".equals(lang) ? "Sprachbeschleunigung ausgeschaltet." : "ru".equals(lang) ? "Ускорение речи выключено." : "Beszédgyorsítás kikapcsolva.";
        if (factor >= 18) return "en".equals(lang) ? "Speech acceleration set to one point eight times." : "de".equals(lang) ? "Sprachbeschleunigung auf das 1,8-Fache eingestellt." : "ru".equals(lang) ? "Ускорение речи установлено на одну целую восемь десятых." : "Beszédgyorsítás egy egész nyolctizedes sebességre állítva.";
        return "en".equals(lang) ? "Speech acceleration set to one point five times." : "de".equals(lang) ? "Sprachbeschleunigung auf das 1,5-Fache eingestellt." : "ru".equals(lang) ? "Ускорение речи установлено на полтора раза." : "Beszédgyorsítás másfélszeres sebességre állítva.";
    }

    private String getPapagajStatusAnnouncement() {
        int batteryPercent = -1;
        try {
            android.content.Intent batteryIntent = registerReceiver(null,
                    new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (batteryIntent != null) {
                int level = batteryIntent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                int scale = batteryIntent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) batteryPercent = Math.round(level * 100f / scale);
            }
        } catch (Exception e) {
            logDiagnostic("PAPAGAJ-TTS", "A töltöttség lekérdezése nem sikerült: " + e.getMessage());
        }
        boolean repeater = papagajAudioEngine != null && papagajAudioEngine.isRepeaterEnabled();
        boolean dsp = gatewayPrefs.getBoolean(PREF_PAPAGAJ_DSP, true);
        boolean speed = gatewayPrefs.getBoolean("papagaj_playback_speed_enabled", false);
        int factor = gatewayPrefs.getInt("papagaj_playback_speed_factor", 15);
        String lang = getLanguage();
        String uptime = getAndroidUptimeSpeech();
        if ("en".equals(lang)) return "Papagaj repeater is running. Repeater " + (repeater ? "enabled" : "disabled")
                + ". Speech optimization " + (dsp ? "enabled" : "disabled") + ". Roger tone " + (rogerEnabled ? "enabled" : "disabled")
                + ". Speech acceleration " + (speed ? (factor >= 18 ? "one point eight times" : "one point five times") : "disabled")
                + (batteryPercent >= 0 ? ". Battery " + batteryPercent + " percent." : ".") + " Android uptime " + uptime + ".";
        if ("de".equals(lang)) return "Der Papagaj-Funkrepeater ist in Betrieb. Weiterleitung " + (repeater ? "eingeschaltet" : "ausgeschaltet")
                + ". Sprachoptimierung " + (dsp ? "eingeschaltet" : "ausgeschaltet") + ". Roger-Ton " + (rogerEnabled ? "eingeschaltet" : "ausgeschaltet")
                + ". Sprachbeschleunigung " + (speed ? (factor >= 18 ? "1,8-fach" : "1,5-fach") : "ausgeschaltet")
                + (batteryPercent >= 0 ? ". Akku " + batteryPercent + " Prozent." : ".") + " Android-Laufzeit " + uptime + ".";
        if ("ru".equals(lang)) return "Радиоретранслятор Papagaj работает. Ретрансляция " + (repeater ? "включена" : "выключена")
                + ". Оптимизация речи " + (dsp ? "включена" : "выключена") + ". Сигнал Roger " + (rogerEnabled ? "включён" : "выключен")
                + ". Ускорение речи " + (speed ? (factor >= 18 ? "одна целая восемь десятых" : "полтора раза") : "выключено")
                + (batteryPercent >= 0 ? ". Заряд батареи " + batteryPercent + " процентов." : ".") + " Время работы Android " + uptime + ".";
        return "A Papagáj rádiós átjátszó működik. Átjátszás " + (repeater ? "bekapcsolva" : "kikapcsolva")
                + ". Beszédoptimalizálás " + (dsp ? "bekapcsolva" : "kikapcsolva") + ". Roger hangjelzés " + (rogerEnabled ? "bekapcsolva" : "kikapcsolva")
                + ". Beszédgyorsítás " + (speed ? (factor >= 18 ? "egy egész nyolctizedes sebességen" : "másfélszeres sebességen") : "kikapcsolva")
                + (batteryPercent >= 0 ? ". Akkumulátor " + batteryPercent + " százalék." : ".") + " Android üzemideje " + uptime + ".";
    }

    private void papagajVoiceFeedback(String message) {
        if (!papagajModeActive || papagajAudioEngine == null || message == null || message.isEmpty()) return;
        pendingPapagajVoiceFeedback = message;
        if (hourlyTts == null && !hourlyTtsInitializing) initializeHourlyTts();
        if (!papagajAudioEngine.isRepeaterEnabled()) {
            // The repeater is paused, but DTMF/status feedback must still be audible.
            papagajAudioEngine.transmitStandaloneFeedback(this::transmitQueuedPapagajVoiceFeedback);
            logDiagnostic("PAPAGAJ-TTS", "Önálló DTMF-visszajelző adás indul szüneteltetett átjátszás mellett.");
        } else {
            logDiagnostic("PAPAGAJ-TTS", "DTMF visszajelzés sorba állítva; a következő Papagáj-adás végén kerül továbbításra.");
        }
    }

    private void transmitQueuedPapagajVoiceFeedback() {
        final String message = pendingPapagajVoiceFeedback;
        if (message == null || message.isEmpty() || !papagajModeActive
                || papagajAudioEngine == null) return;
        long ttsReadyDeadline = android.os.SystemClock.elapsedRealtime() + 8000L;
        while ((hourlyTts == null || !hourlyTtsReady) && android.os.SystemClock.elapsedRealtime() < ttsReadyDeadline) {
            if (hourlyTts == null && !hourlyTtsInitializing) handler.post(this::initializeHourlyTts);
            try { Thread.sleep(100L); } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        if (hourlyTts == null || !hourlyTtsReady) {
            logDiagnostic("PAPAGAJ-TTS-HIBA", "A TTS-motor 8 másodpercen belül nem állt készen; a visszajelzés várakozik.");
            return;
        }
        pendingPapagajVoiceFeedback = null;
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        papagajFeedbackLatch = latch;
        final String utteranceId = PAPAGAJ_FEEDBACK_UTTERANCE_PREFIX + android.os.SystemClock.elapsedRealtime();
        handler.post(() -> {
            try {
                int result = hourlyTts.speak(message, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
                if (result == TextToSpeech.ERROR) latch.countDown();
            } catch (Exception e) {
                latch.countDown();
            }
        });
        try {
            if (!latch.await(20, java.util.concurrent.TimeUnit.SECONDS)) {
                logDiagnostic("PAPAGAJ-TTS-HIBA", "A DTMF TTS-visszajelzés időtúllépés miatt megszakadt.");
                handler.post(() -> { if (hourlyTts != null) hourlyTts.stop(); });
            } else {
                logDiagnostic("PAPAGAJ-TTS", "DTMF parancs hangos visszajelzése befejeződött.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            papagajFeedbackLatch = null;
        }
    }

    private void requestPapagajToggle() {
        if (papagajModeActive) {
            new AlertDialog.Builder(this).setTitle("Papagáj mód kikapcsolása?")
                    .setMessage("A Papagáj rögzítés és visszajátszás leáll. A rádió visszaáll vételi készenlétbe.")
                     .setNegativeButton(tr("Mégse"), null).setPositiveButton("Kikapcsolás", (d, w) -> stopPapagajMode()).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("⚠ PAPAGÁJ MÓD – FONTOS FIGYELMEZTETÉS")
                .setMessage("A Papagáj önálló, Zello nélküli üzemmód.\n\nA Zello alkalmazásból nem elég kijelentkezni: magát az alkalmazást teljesen be kell zárni, és a háttérben sem futhat. Ellenkező esetben hangütközés és hibás működés léphet fel.\n\nA Zello bezárását neked kell ellenőrizned. Folytatod?")
                 .setNegativeButton(tr("Mégse"), null).setPositiveButton("Tudomásul vettem", (d, w) -> {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_PAPAGAJ_AUDIO_PERMISSION);
                    } else startPapagajMode();
                }).show();
    }

    private void startPapagajMode() {
        if (papagajModeActive) return;
        if (hourlyTts == null && !hourlyTtsInitializing) initializeHourlyTts();
        if (!isVoxHoldEnabled() && !hasRadioAdapter()) {
            Toast.makeText(this, "Papagáj indításához USB- vagy BLE-UART adapter szükséges, vagy kapcsold be a VOX módot.", Toast.LENGTH_LONG).show();
            return;
        }
        setGatewayMicrophoneForeground(true);
        if (hourlyAnnouncementActive) finishHourlyAnnouncement("Papagáj mód indítása", false);
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                papagajAudioWakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,
                        "OrfeuszGateway:PapagajAudio");
                papagajAudioWakeLock.setReferenceCounted(false);
                papagajAudioWakeLock.acquire();
            }
        } catch (Exception e) {
            logDiagnostic("PAPAGAJ-POWER", "Papagáj CPU-ébrentartás nem indult: " + e.getMessage());
        }
        papagajAudioEngine = new PapagajAudioEngine(new PapagajAudioEngine.Listener() {
            @Override public void onPttRequest(boolean transmit) {
                setPapagajPtt(transmit);
            }
            @Override public void onRogerRequested() {
                playPapagajRogerTone();
            }
            @Override public void onDtmf(String digits) {
                logDiagnostic("PAPAGAJ-DTMF", "Felismert DTMF: " + digits);
                handler.post(() -> {
                    if (papagajDtmfLearning) completePapagajDtmfLearning(digits);
                    else handlePapagajDtmf(digits);
                });
            }
            @Override public void onState(String state) { handler.post(() -> updatePapagajState(state)); }
            @Override public void onForwardedMessageComplete() { transmitQueuedPapagajVoiceFeedback(); }
            @Override public void onError(String error) {
                logDiagnostic("PAPAGAJ-HIBA", error);
                handler.post(() -> { Toast.makeText(MainActivity.this, error, Toast.LENGTH_LONG).show(); stopPapagajMode(); });
            }
        });
        try {
            papagajAudioEngine.setSpeechOptimizationEnabled(gatewayPrefs.getBoolean(PREF_PAPAGAJ_DSP, true));
            papagajAudioEngine.setNoiseSuppressionEnabled(gatewayPrefs.getBoolean("papagaj_noise_suppression", true));
            papagajAudioEngine.setAudioBufferMultiplier(gatewayPrefs.getInt("papagaj_audio_buffer_multiplier", 2));
            papagajAudioEngine.setPlaybackGain(1.0f);
            int savedPapagajSpeed = gatewayPrefs.getInt("papagaj_playback_speed_factor", 15);
            if (savedPapagajSpeed >= 20) {
                savedPapagajSpeed = 18;
                gatewayPrefs.edit().putInt("papagaj_playback_speed_factor", 18).apply();
            }
            papagajAudioEngine.setPlaybackSpeed(
                    gatewayPrefs.getBoolean("papagaj_playback_speed_enabled", false), savedPapagajSpeed / 10f);
            papagajAudioEngine.setVoxThreshold(gatewayPrefs.getInt("papagaj_vox_threshold", 500));
            papagajAudioEngine.setVoxReleaseMs(gatewayPrefs.getInt("papagaj_vox_release_ms", 600));
            papagajAudioEngine.setRepeaterEnabled(true);
            papagajAudioEngine.start();
            papagajModeActive = true;
            papagajSavedStationIdEnabled = hourlyAnnouncementEnabled;
            papagajSavedWeatherEnabled = weatherAnnouncementEnabled;
            hourlyAnnouncementEnabled = false;
            weatherAnnouncementEnabled = false;
            gatewayPrefs.edit().putBoolean(PREF_STATION_ID_ENABLED, false).putBoolean("weather_enabled", false).apply();
            handler.removeCallbacks(hourlyAnnouncementDue);
            if (zelloPttDown) sendZelloPtt(false);
            updatePapagajState("PAPAGÁJ FIGYEL – CTS VÉTELRE VÁR");
            if (papagajAudioEngine != null && isVoxHoldEnabled()) {
                // VOX Papagaj uses its own continuous microphone detector. CTS is
                // deliberately not consulted; keep the foreground service startup
                // grace period, then open AudioRecord exactly once.
                handler.postDelayed(() -> {
                    if (papagajModeActive && isVoxHoldEnabled() && papagajAudioEngine != null) {
                        try {
                            papagajAudioEngine.startVoxMonitoring();
                            logDiagnostic("PAPAGAJ-VOX", "Folyamatos mikrofonfigyelés elindult; CTS-től független VOX érzékelés.");
                        } catch (Exception e) {
                            logDiagnostic("PAPAGAJ-VOX-HIBA", "VOX mikrofonfigyelés indítása sikertelen: " + e.getClass().getSimpleName() + ": " + e.getMessage());
                            handler.post(() -> Toast.makeText(MainActivity.this, "Papagáj VOX mikrofonhiba: " + e.getMessage(), Toast.LENGTH_LONG).show());
                            stopPapagajMode();
                        }
                    }
                }, 500L);
            } else if (papagajAudioEngine != null && receiveDetected) {
                // Existing USB CTS path remains unchanged.
                papagajAudioEngine.setReceive(true);
            }
            logDiagnostic("PAPAGAJ", "Papagáj mód aktiválva; Zello PTT és időjárás/Station ID tiltva.");
        } catch (Exception e) {
            papagajModeActive = false;
            if (papagajAudioEngine != null) { papagajAudioEngine.stop(); papagajAudioEngine = null; }
            releasePapagajAudioWakeLock();
            setGatewayMicrophoneForeground(false);
            Toast.makeText(this, "Papagáj indítási hiba: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void stopPapagajMode() {
        papagajModeActive = false;
        handler.removeCallbacks(releaseVoxHoldTone);
        stopVoxHoldTone("Papagáj mód kikapcsolása");
        if (papagajAudioEngine != null) { papagajAudioEngine.stop(); papagajAudioEngine = null; }
        releasePapagajAudioWakeLock();
        setGatewayMicrophoneForeground(false);
        hourlyAnnouncementEnabled = papagajSavedStationIdEnabled;
        weatherAnnouncementEnabled = papagajSavedWeatherEnabled;
        gatewayPrefs.edit().putBoolean(PREF_STATION_ID_ENABLED, hourlyAnnouncementEnabled)
                .putBoolean("weather_enabled", weatherAnnouncementEnabled).apply();
        if (hourlyAnnouncementEnabled || weatherAnnouncementEnabled) {
            initializeHourlyTts();
            scheduleHourlyAnnouncementRemaining("Papagáj mód kikapcsolása");
        }
        setPapagajPtt(false);
        updatePapagajState("PAPAGÁJ KIKAPCSOLVA");
        logDiagnostic("PAPAGAJ", "Papagáj mód kikapcsolva.");
    }

    private void releasePapagajAudioWakeLock() {
        try {
            if (papagajAudioWakeLock != null && papagajAudioWakeLock.isHeld()) papagajAudioWakeLock.release();
        } catch (Exception ignored) { }
        papagajAudioWakeLock = null;
    }


    private static final String VOX_STARTER_URL =
            "https://raw.githubusercontent.com/szotsy/Zello-Android-Radio-Gateway/main/docs/VOXStartR950Hz_600ms.wav";
    private static final String VOX_STARTER_FILE = "Orfeusz_VOX_Starter_950Hz_600ms.wav";

    private void downloadVoxStarter(Button button) {
        if (button != null) {
            button.setEnabled(false);
            button.setText(tr("VOX Starter letöltése…"));
        }
        new Thread(() -> {
            Uri savedUri = null;
            String error = null;
            HttpURLConnection connection = null;
            try {
                URL url = new URL(VOX_STARTER_URL);
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestMethod("GET");
                int code = connection.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) throw new java.io.IOException("HTTP " + code);
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                try (InputStream input = connection.getInputStream()) {
                    byte[] buffer = new byte[8192];
                    int n;
                    while ((n = input.read(buffer)) != -1) {
                        output.write(buffer, 0, n);
                        if (output.size() > 2 * 1024 * 1024) throw new java.io.IOException("A WAV fájl mérete túl nagy.");
                    }
                }
                byte[] wav = output.toByteArray();
                if (wav.length < 44 || wav[0] != 'R' || wav[1] != 'I' || wav[2] != 'F' || wav[3] != 'F'
                        || wav[8] != 'W' || wav[9] != 'A' || wav[10] != 'V' || wav[11] != 'E') {
                    throw new java.io.IOException("A letöltött fájl nem érvényes WAV.");
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, VOX_STARTER_FILE);
                    values.put(MediaStore.Downloads.MIME_TYPE, "audio/wav");
                    values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    values.put(MediaStore.Downloads.IS_PENDING, 1);
                    Uri collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                    savedUri = getContentResolver().insert(collection, values);
                    if (savedUri == null) throw new java.io.IOException("A hangfájl nem menthető a Letöltések mappába.");
                    try (java.io.OutputStream stream = getContentResolver().openOutputStream(savedUri, "w")) {
                        if (stream == null) throw new java.io.IOException("A fájl nem nyitható meg írásra.");
                        stream.write(wav);
                        stream.flush();
                    }
                    ContentValues complete = new ContentValues();
                    complete.put(MediaStore.Downloads.IS_PENDING, 0);
                    getContentResolver().update(savedUri, complete, null, null);
                } else {
                    File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!downloads.exists() && !downloads.mkdirs()) throw new java.io.IOException("A Letöltések mappa nem hozható létre.");
                    File target = new File(downloads, VOX_STARTER_FILE);
                    try (java.io.FileOutputStream stream = new java.io.FileOutputStream(target)) {
                        stream.write(wav);
                        stream.flush();
                    }
                    savedUri = Uri.fromFile(target);
                }
            } catch (Exception e) {
                error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                if (savedUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try { getContentResolver().delete(savedUri, null, null); } catch (Exception ignored) { }
                }
            } finally {
                if (connection != null) connection.disconnect();
            }
            final Uri resultUri = savedUri;
            final String resultError = error;
            runOnUiThread(() -> {
                if (button != null) {
                    button.setEnabled(true);
                    button.setText(tr("VOX Starter letöltése (Zello bejövő hang)"));
                }
                if (resultError != null || resultUri == null) {
                    new AlertDialog.Builder(this).setTitle(tr("VOX Starter letöltési hiba"))
                            .setMessage(tr("A hangfájl letöltése nem sikerült: ") + resultError)
                            .setPositiveButton(tr("Rendben"), null).show();
                    logDiagnostic("VOX-STARTER", "Letöltési hiba: " + resultError);
                    return;
                }
                logDiagnostic("VOX-STARTER", "VOX Starter letöltve a Letöltések mappába.");
                new AlertDialog.Builder(this).setTitle(tr("VOX Starter letöltve"))
                        .setMessage(tr("A fájl a Belső tárhely / Download mappába került. A hang kiválasztása a Zello alkalmazáson belül történik: Beállítások → Értesítések → Bejövő üzenet."))
                        .setPositiveButton(tr("Rendben"), null)
                        .show();
            });
        }, "Orfeusz-VoxStarter-Download").start();
    }

    private boolean isUartModeActive() {
        return hasRadioAdapter();
    }

    private void refreshModeDependentUi() {
        boolean uart = isUartModeActive();
        boolean showPilotControls = isVoxHoldEnabled() && !uart;
        boolean showStarter = showPilotControls && !papagajModeActive;
        if (voxVolumeLabelView != null) voxVolumeLabelView.setVisibility(showPilotControls ? View.VISIBLE : View.GONE);
        if (voxHoldVolumeSeek != null) voxHoldVolumeSeek.setVisibility(showPilotControls ? View.VISIBLE : View.GONE);
        if (voxVolumeValueView != null) voxVolumeValueView.setVisibility(showPilotControls ? View.VISIBLE : View.GONE);
        if (voxStarterDownloadButtonView != null) voxStarterDownloadButtonView.setVisibility(showStarter ? View.VISIBLE : View.GONE);
        if (voxStarterHintView != null) voxStarterHintView.setVisibility(showStarter ? View.VISIBLE : View.GONE);

        // Roger is available in UART mode and in Papagáj mode.
        // Hide and force it OFF only for normal Zello VOX operation.
        boolean zelloVoxMode = isVoxHoldEnabled() && !papagajModeActive;
        boolean allowRoger = !zelloVoxMode;
        if (!allowRoger && rogerEnabled) {
            rogerEnabled = false;
            gatewayPrefs.edit().putBoolean("roger_enabled", false).apply();
            logDiagnostic("ROGER", "Roger automatikusan kikapcsolva: Zello VOX / nem támogatott üzemmód.");
        }
        if (rogerCardView != null) rogerCardView.setVisibility(allowRoger ? View.VISIBLE : View.GONE);
        if (rogerBadge != null) {
            rogerBadge.setEnabled(allowRoger);
            updateRogerBadge();
        }
        if (radioToZelloConfirmCardView != null) {
            boolean showConfirm = !papagajModeActive && !isVoxHoldEnabled();
            radioToZelloConfirmCardView.setVisibility(showConfirm ? View.VISIBLE : View.GONE);
            updateRadioToZelloConfirmBadge();
        }

    }

    private void applyVoxHoldSetting(boolean enabled) {
        gatewayPrefs.edit().putBoolean("vox_hold_enabled", enabled).apply();
        if (!papagajModeActive) {
        }
        if (!papagajModeActive) setZelloVoxForegroundService(enabled);
        if (!enabled && voxHoldToneEngine != null) {
            handler.removeCallbacks(releaseVoxHoldTone);
            voxHoldToneEngine.stop();
            voxHoldToneEngine.release();
        }
        if (enabled) {
            stopVoxHoldTest();
            try {
                voxHoldToneEngine.prepare();
                logDiagnostic("VOX-HOLD", "Adásfenntartó jel előkészítve.");
            } catch (Exception e) {
                logDiagnostic("VOX-HIBA", "Adásfenntartó jel előkészítése sikertelen: " + e.getMessage());
            }
            stopCtsPolling();
            releaseZelloPttIfNeeded();
            logDiagnostic("VOX-HOLD", "VOX mód=BE; CTS-figyelés és USB-UART PTT kihagyva; rádió → Zello indítás a Zello saját VOX-ával.");
        } else {
            stopVoxHoldTest();
            logDiagnostic("VOX-HOLD", "VOX mód=KI; hagyományos USB-UART/CTS vezérlés visszaállítva.");
            if (hasUsbRadioConnection() && !isBleRadioActive() && !gatewayShuttingDown) {
                startCtsPolling();
            }
        }
        if (enabled && papagajModeActive && papagajAudioEngine != null) {
            handler.postDelayed(() -> {
                if (papagajModeActive && isVoxHoldEnabled() && papagajAudioEngine != null) {
                    try { papagajAudioEngine.startVoxMonitoring(); }
                    catch (Exception e) {
                        logDiagnostic("PAPAGAJ-VOX-HIBA", "VOX figyelés indítása sikertelen: " + e.getMessage());
                        stopPapagajMode();
                    }
                }
            }, 500L);
        }
        if (systemStatusCard != null) {
            systemStatusCard.setVisibility(enabled ? View.GONE : View.VISIBLE);
        }
        refreshModeDependentUi();
        updateButtons();
        updateVoxHeadsetStatus();
    }

    private boolean isVoxHoldEnabled() {
        return gatewayPrefs != null && gatewayPrefs.getBoolean("vox_hold_enabled", false);
    }

    private void toggleVoxHoldTest() {
        if (voxHoldToneEngine == null) return;
        if (voxHoldTestPlaying) { stopVoxHoldTest(); return; }
        try {
            voxHoldToneEngine.prepare();
            voxHoldToneEngine.start();
            voxHoldTestPlaying = voxHoldToneEngine.isPlaying();
            if (voxHoldTestButton != null) voxHoldTestButton.setText(voxHoldTestPlaying
                    ? tr("Adásfenntartó jel tesztelésének leállítása")
                    : tr("Adásfenntartó jel tesztelése"));
            logDiagnostic("VOX-HOLD", "Kézi adásfenntartó jel teszt elindítva.");
        } catch (Exception e) {
            stopVoxHoldTest();
            logDiagnostic("VOX-HIBA", "Kézi adásfenntartó jel teszt sikertelen: " + e.getMessage());
            Toast.makeText(this, tr("A tesztjel nem indítható el."), Toast.LENGTH_LONG).show();
        }
    }

    private void stopVoxHoldTest() {
        if (voxHoldTestPlaying && voxHoldToneEngine != null) {
            voxHoldToneEngine.stop();
            logDiagnostic("VOX-HOLD", "Kézi adásfenntartó jel teszt leállítva.");
        }
        voxHoldTestPlaying = false;
        if (voxHoldTestButton != null) voxHoldTestButton.setText(tr("Adásfenntartó jel tesztelése"));
    }

    private void startVoxHoldTone(String reason) {
        if (scheduledStandbyActive || !isVoxHoldEnabled() || voxHoldToneEngine == null) return;
        try {
            boolean alreadyPlaying = voxHoldToneEngine.isPlaying();
            voxHoldToneEngine.start();
            if (!alreadyPlaying && voxHoldToneEngine.isPlaying())
                logDiagnostic("VOX-HOLD", "Adásfenntartó jel elindítva: " + reason);
        } catch (Exception e) {
            logDiagnostic("VOX-HOLD-HIBA", "Pilot indítási hiba: " + e.getMessage());
        }
    }

    private void stopVoxHoldTone(String reason) {
        if (voxHoldToneEngine == null) return;
        boolean wasPlaying = voxHoldToneEngine.isPlaying();
        voxHoldToneEngine.stop();
        if (wasPlaying) logDiagnostic("VOX-HOLD", "Adásfenntartó jel leállítva: " + reason);
    }

    private void updatePapagajState(String state) {
        if (papagajStateView != null) papagajStateView.setText(tr("Papagáj") + ": " + tr(state));
        refreshModeDependentUi();
        if (papagajModeButton != null) {
            papagajModeButton.setText(papagajModeActive ? "🦜 " + tr("PAPAGÁJ BE") : "🦜 " + tr("PAPAGÁJ KI"));
            int stateColor = papagajModeActive ? Color.rgb(35, 145, 75) : Color.rgb(190, 45, 45);
            papagajModeButton.setBackground(orangeOutline(stateColor, stateColor, dp(14)));
        }
    }

    private void setPapagajPtt(boolean transmit) {
        if (transmit && scheduledStandbyActive) {
            logDiagnostic("IDŐZÍTŐ", "Papagáj PTT tiltva: időzített üzemszünet aktív.");
            return;
        }
        if (!papagajModeActive && transmit) return;
        if (isVoxHoldEnabled()) {
            if (transmit) startVoxHoldTone("Papagáj visszajátszás");
            else stopVoxHoldTone("Papagáj visszajátszás vége");
            handler.post(() -> {
                markRadioTxActivity(transmit ? "Papagáj VOX adás kezdete" : "Papagáj VOX adás vége", transmit);
                updateButtons();
            });
            return;
        }
        try {
            sendRadioPtt(transmit, transmit ? "Papagáj visszajátszás PTT kezdete" : "Papagáj visszajátszás PTT vége");
            handler.post(() -> {
                markRadioTxActivity(transmit ? "Papagáj visszajátszás PTT kezdete" : "Papagáj visszajátszás PTT vége", transmit);
                updateButtons();
            });
        } catch (Exception e) {
            logDiagnostic("PAPAGAJ-PTT-HIBA", e.getMessage());
            if (transmit) stopPapagajMode();
        }
    }

    private void playPapagajRogerTone() {
        if (!rogerEnabled || !papagajModeActive) return;
        synchronized (this) {
            if (papagajRogerPlaybackActive) {
                logDiagnostic("PAPAGAJ-ROGER", "Átfedő Roger-kérés kihagyva.");
                return;
            }
            papagajRogerPlaybackActive = true;
        }
        final short[] pcm;
        try { pcm = loadRogerPcm(selectedRogerTone); }
        catch (Exception e) {
            synchronized (this) { papagajRogerPlaybackActive = false; }
            logDiagnostic("PAPAGAJ-ROGER", "Roger hang betöltési hiba: " + e.getMessage());
            return;
        }
        AudioTrack track = null;
        try {
            AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            AudioFormat format = new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
            int min = AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(Math.max(min, pcm.length * 2)).build();
            track.write(pcm, 0, pcm.length);
            if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
            track.setVolume(1.0f);
            track.play();
            long deadline = android.os.SystemClock.elapsedRealtime()
                    + pcm.length * 1000L / ROGER_SAMPLE_RATE + 1500L;
            while (track.getPlaybackHeadPosition() < pcm.length
                    && android.os.SystemClock.elapsedRealtime() < deadline) {
                Thread.sleep(5L);
            }
            if (track.getPlaybackHeadPosition() < pcm.length) {
                logDiagnostic("PAPAGAJ-ROGER", "Roger lejátszás időtúllépés; playback head="
                        + track.getPlaybackHeadPosition() + "/" + pcm.length);
            }
            // Let the final output buffer drain before the next audio segment/PTT transition.
            Thread.sleep(140L);
        } catch (Exception e) { logDiagnostic("PAPAGAJ-ROGER", e.getMessage()); }
        finally {
            if (track != null) { try { track.stop(); } catch (Exception ignored) {} track.release(); }
            if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
            synchronized (this) { papagajRogerPlaybackActive = false; }
        }
    }

    private void updateZelloConnectionStatus(Button view) {
        if (view == null) return;
        boolean installed = isPackageEnabled("com.loudtalks")
                || isPackageEnabled("net.loudtalks")
                || isPackageEnabled("com.pttsdk")
                || isPackageEnabled("com.zello.client")
                || isPackageEnabled("com.zello.ptt");
        boolean audioActive = installed && playbackMonitoringEnabled
                && Build.VERSION.SDK_INT >= 26 && activePlaybackConfigurations > 0;
        boolean monitorAvailable = Build.VERSION.SDK_INT >= 26 && playbackMonitor != null;
        String label;
        if (!installed) {
            label = tr("ZELLO NINCS TELEPÍTVE");
            view.setText("📻  " + label);
            view.setContentDescription(label);
            styleActionButton(view, Color.rgb(133, 48, 54), Color.rgb(210, 91, 99));
        } else if (audioActive) {
            label = tr("HANGKAPCSOLAT AKTÍV");
            view.setText("📻  " + label);
            view.setContentDescription(label);
            styleActionButton(view, Color.rgb(24, 105, 55), Color.rgb(83, 205, 125));
        } else if (!monitorAvailable || !playbackMonitoringEnabled) {
            label = tr("HANGFIGYELÉS NEM ELÉRHETŐ");
            view.setText("📻  " + label);
            view.setContentDescription(label);
            styleOutlinedActionButton(view);
        } else {
            label = tr("VÁRAKOZÁS A HANGRA");
            view.setText("📻  " + label);
            view.setContentDescription(label);
            styleOutlinedActionButton(view);
        }
        if (radioAudioDisplay != null) {
            radioAudioDisplay.setText(label);
            if (audioActive) {
                radioAudioDisplay.setTextColor(Color.rgb(8, 30, 12));
                radioAudioDisplay.setBackground(adapterBadgeBackground(Color.rgb(130, 220, 105), Color.rgb(80, 190, 70), dp(12), dp(2)));
            } else if (!installed) {
                radioAudioDisplay.setTextColor(Color.WHITE);
                radioAudioDisplay.setBackground(adapterBadgeBackground(Color.rgb(110, 30, 34), Color.rgb(210, 75, 80), dp(12), dp(2)));
            } else {
                radioAudioDisplay.setTextColor(Color.WHITE);
                radioAudioDisplay.setBackground(adapterBadgeBackground(Color.rgb(85, 55, 18), Color.rgb(243, 108, 33), dp(12), dp(2)));
            }
        }
        // Keep the compact home-screen row compact regardless of the selected state style.
        view.setMinHeight(0);
        view.setMinimumHeight(0);
        view.setTextSize(12);
        view.setPadding(dp(6), 0, dp(6), 0);
        view.setMaxLines(2);
        view.setIncludeFontPadding(false);
    }

    /**
     * Opens Zello or brings its existing task to the foreground.
     * Package visibility is declared in AndroidManifest.xml for the supported package IDs.
     */
    private void openZello() {
        String[] packages = {
                "com.loudtalks",
                "net.loudtalks",
                "com.pttsdk",
                "com.zello.client",
                "com.zello.ptt"
        };
        for (String packageName : packages) {
            try {
                if (!isPackageEnabled(packageName)) continue;
                Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
                if (launchIntent == null) continue;
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(launchIntent);
                return;
            } catch (Exception ignored) {
                // Try the next known Zello package identifier.
            }
        }
        // No supported Zello package is available: open the official Play Store listing.
        openZelloPlayStore();
    }

    private void openZelloPlayStore() {
        Uri marketUri = Uri.parse("market://details?id=com.loudtalks");
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, marketUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        } catch (Exception ignored) {
            // Play Store app is unavailable; use the web listing.
        }
        try {
            Uri webUri = Uri.parse("https://play.google.com/store/apps/details?id=com.loudtalks");
            startActivity(new Intent(Intent.ACTION_VIEW, webUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this,
                    tr("A Zello Play Áruház-oldala nem nyitható meg."),
                    Toast.LENGTH_LONG).show();
        }
    }

    private boolean isPackageEnabled(String packageName) {
        try {
            android.content.pm.ApplicationInfo info =
                    getPackageManager().getApplicationInfo(packageName, 0);
            return info != null && info.enabled;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void buildUi() {
        detachFromParent(adapterBadge);
        detachFromParent(rogerBadge);
        detachFromParent(status);
        detachFromParent(ctsStatus);
        detachFromParent(rtsStatus);
        detachFromParent(zelloConnectionStatusView);
        radioAudioDisplay = null;
        final int orange = Color.rgb(243, 108, 33); // Web brand #F36C21
        final int black = Color.rgb(7, 7, 7);
        final int panel = Color.argb(232, 13, 13, 13);
        final int muted = Color.rgb(190, 190, 190);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(12), dp(14), dp(18));
        root.setBackgroundColor(Color.TRANSPARENT);

        // Header: app icon is a direct link to the language-appropriate project website.
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView appMark = new ImageView(this);
        appMark.setImageResource(R.mipmap.ic_launcher);
        appMark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        appMark.setContentDescription(tr("Orfeusz Gateway weboldal megnyitása"));
        appMark.setClickable(true);
        appMark.setFocusable(true);
        appMark.setOnClickListener(v -> {
            String language = getLanguage();
            String page = "hu".equals(language) ? "index.html" : "index-en.html";
            String url = "https://szotsy.github.io/Zello-Android-Radio-Gateway/" + page;
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
            catch (Exception e) { Toast.makeText(this, tr("A weboldal nem nyitható meg."), Toast.LENGTH_LONG).show(); }
        });
        header.addView(appMark, new LinearLayout.LayoutParams(dp(58), dp(58)));
        TextView title = new TextView(this);
        title.setText("ORFEUSZ GATEWAY\n" + AppVersion.VERSION_NAME);
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setLineSpacing(0f, 0.94f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(dp(12), 0, dp(8), 0);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        adapterBadge = new TextView(this);
        adapterBadge.setText(tr("USB NINCS CSATLAKOZVA"));
        adapterBadge.setOnClickListener(v -> showBleUartPicker());
        adapterBadge.setTextColor(Color.WHITE);
        adapterBadge.setTextSize(10);
        adapterBadge.setGravity(Gravity.CENTER);
        adapterBadge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        adapterBadge.setPadding(dp(8), dp(7), dp(8), dp(7));
        adapterBadge.setBackground(adapterBadgeBackground(Color.rgb(65, 25, 20), orange, dp(18), dp(1)));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(dp(116), dp(38));
        LinearLayout badgeColumn = new LinearLayout(this);
        badgeColumn.setOrientation(LinearLayout.VERTICAL);
        badgeColumn.setGravity(Gravity.CENTER_HORIZONTAL);
        badgeColumn.addView(adapterBadge, badgeLp);
        rogerBadge = new TextView(this);
        rogerBadge.setGravity(Gravity.CENTER);
        rogerBadge.setTextSize(11);
        rogerBadge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        rogerBadge.setPadding(dp(7), dp(6), dp(7), dp(6));
        rogerBadge.setOnClickListener(v -> showRogerDialog());
        header.addView(badgeColumn);
        root.addView(header);
        updateAdapterBadgeFromUsbList();
        updateRogerBadge();

        View divider = new View(this);
        divider.setBackgroundColor(orange);
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(-1, dp(2));
        dividerLp.topMargin = dp(10); dividerLp.bottomMargin = dp(10);
        root.addView(divider, dividerLp);

        // Tablets and landscape displays use the legacy two-pane home layout.
        // Phones in portrait keep the compact single-column layout.
        android.util.DisplayMetrics screenMetrics = getResources().getDisplayMetrics();
        boolean twoPaneHome = getResources().getConfiguration().smallestScreenWidthDp >= 600
                || screenMetrics.widthPixels > screenMetrics.heightPixels;
        LinearLayout contentArea = new LinearLayout(this);
        contentArea.setOrientation(twoPaneHome ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        contentArea.setGravity(Gravity.TOP);
        LinearLayout primaryColumn = new LinearLayout(this);
        primaryColumn.setOrientation(LinearLayout.VERTICAL);
        LinearLayout secondaryColumn = twoPaneHome ? new LinearLayout(this) : primaryColumn;
        secondaryColumn.setOrientation(LinearLayout.VERTICAL);
        if (twoPaneHome) {
            LinearLayout.LayoutParams columnLp = new LinearLayout.LayoutParams(0, -2, 1f);
            columnLp.rightMargin = dp(6);
            contentArea.addView(primaryColumn, columnLp);
            LinearLayout.LayoutParams secondColumnLp = new LinearLayout.LayoutParams(0, -2, 1f);
            secondColumnLp.leftMargin = dp(6);
            contentArea.addView(secondaryColumn, secondColumnLp);
        } else {
            contentArea.addView(primaryColumn, new LinearLayout.LayoutParams(-1, -2));
        }
        root.addView(contentArea, new LinearLayout.LayoutParams(-1, -2));

        uptimeView = new TextView(this);
        uptimeView.setTextColor(muted); uptimeView.setTextSize(11);
        uptimeView.setGravity(Gravity.END); updateUptimeDisplay();
        handler.removeCallbacks(uptimeTicker); handler.postDelayed(uptimeTicker, 1000L);

        status = makeStatusView(tr("● INTERFÉSZ KERESÉSE..."));
        ctsStatus = makeStatusView(tr("● KÉSZENLÉT"));
        rtsStatus = makeStatusView(tr("● ADÁSRA KÉSZ – VÉTELI KÉSZENLÉT"));
        applyMainIndicatorStyle(status); applyMainIndicatorStyle(ctsStatus); applyMainIndicatorStyle(rtsStatus);
        audioDiagStatus = makeStatusView(tr("HANGFIGYELÉS INDUL..."));
        zelloStatus = makeStatusView(tr("PTT: FELOLDVA"));
        modemStatus = new TextView(this); eventLog = new TextView(this);
        modemStatus.setVisibility(View.GONE); eventLog.setVisibility(View.GONE);

        // Main status card: three equally weighted indicators.
        systemStatusCard = uiCard(panel, orange, tr("RENDSZERÁLLAPOT"));
        systemStatusCard.setVisibility(isVoxHoldEnabled() ? View.GONE : View.VISIBLE);
        LinearLayout statusGrid = new LinearLayout(this);
        statusGrid.setOrientation(LinearLayout.HORIZONTAL);
        statusGrid.addView(statusTile("⌁", tr("USB-interfész"), status), new LinearLayout.LayoutParams(0, -2, 1f));
        statusGrid.addView(statusTile("📡", tr("Rádió vétel (CTS)"), ctsStatus), new LinearLayout.LayoutParams(0, -2, 1f));
        statusGrid.addView(statusTile("📻", tr("Rádió adás (RTS)"), rtsStatus), new LinearLayout.LayoutParams(0, -2, 1f));
        systemStatusCard.addView(statusGrid);
        primaryColumn.addView(systemStatusCard, uiCardLp(0));

        // Audio / Zello status: intentionally use a generic radio symbol, never the Zello logo.
        LinearLayout audioCard = uiCompactCard(panel, orange, tr("HANGKAPCSOLAT"));
        LinearLayout audioRow = new LinearLayout(this);
        audioRow.setOrientation(LinearLayout.HORIZONTAL); audioRow.setGravity(Gravity.CENTER_VERTICAL);
        zelloConnectionStatusView = new Button(this);
        zelloConnectionStatusView.setAllCaps(false);
        zelloConnectionStatusView.setTextSize(13);
        zelloConnectionStatusView.setTextColor(Color.WHITE);
        zelloConnectionStatusView.setBackground(orangeOutline(panel, orange, dp(14)));
        zelloConnectionStatusView.setOnClickListener(v -> openZello());
        LinearLayout.LayoutParams zelloLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        zelloLp.leftMargin = dp(3); zelloLp.rightMargin = dp(3);
        audioRow.addView(zelloConnectionStatusView, zelloLp);
        papagajModeButton = new Button(this);
        papagajModeButton.setAllCaps(false);
        papagajModeButton.setTextSize(11);
        papagajModeButton.setSingleLine(false);
        papagajModeButton.setMaxLines(2);
        papagajModeButton.setGravity(Gravity.CENTER);
        papagajModeButton.setPadding(dp(3), 0, dp(3), 0);
        papagajModeButton.setMinWidth(0);
        papagajModeButton.setTextColor(Color.WHITE);
        papagajModeButton.setBackground(orangeOutline(Color.rgb(190, 45, 45), Color.rgb(190, 45, 45), dp(14)));
        papagajModeButton.setText("🦜 " + tr("PAPAGÁJ KI"));
        papagajModeButton.setOnClickListener(v -> requestPapagajToggle());
        LinearLayout.LayoutParams papagajLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        papagajLp.leftMargin = dp(3); papagajLp.rightMargin = dp(3);
        audioRow.addView(papagajModeButton, papagajLp);
        audioCard.addView(audioRow);
        papagajStateView = new TextView(this);
        papagajStateView.setTextSize(11);
        papagajStateView.setTextColor(Color.LTGRAY);
        papagajStateView.setText(tr("Papagáj") + ": " + tr("kikapcsolva"));
        audioCard.addView(papagajStateView);

        voxHoldEnabledCheck = new CheckBox(this);
        voxHoldEnabledCheck.setText(tr("VOX mód – adásfenntartó jel"));
        voxHoldEnabledCheck.setTextColor(Color.WHITE);
        voxHoldEnabledCheck.setChecked(gatewayPrefs.getBoolean("vox_hold_enabled", false));
        audioCard.addView(voxHoldEnabledCheck);
        voxVolumeLabelView = new TextView(this);
        voxVolumeLabelView.setText(tr("A tesztet a Zello VOX bekapcsolása előtt végezd el. A hangerőt úgy állítsd be, hogy a rádió stabilan adásban maradjon, de a jel ne legyen zavaró."));
        voxVolumeLabelView.setTextColor(Color.LTGRAY);
        voxVolumeLabelView.setTextSize(11);
        audioCard.addView(voxVolumeLabelView);
        voxHoldVolumeSeek = new SeekBar(this);
        voxHoldVolumeSeek.setMax(100);
        voxHoldVolumeSeek.setProgress(gatewayPrefs.getInt("vox_hold_volume_percent", 5));
        audioCard.addView(voxHoldVolumeSeek);
        voxVolumeValueView = new TextView(this);
        voxVolumeValueView.setTextColor(Color.LTGRAY);
        voxVolumeValueView.setTextSize(11);
        voxVolumeValueView.setText(voxHoldVolumeSeek.getProgress() + "%");
        audioCard.addView(voxVolumeValueView);

        voxHoldTestButton = new Button(this);
        voxHoldTestButton.setAllCaps(false);
        voxHoldTestButton.setText(tr("Adásfenntartó jel tesztelése"));
        voxHoldTestButton.setTextColor(Color.WHITE);
        voxHoldTestButton.setTextSize(12);
        voxHoldTestButton.setBackground(orangeOutline(panel, orange, dp(12)));
        LinearLayout.LayoutParams voxTestLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        voxTestLp.topMargin = dp(6);
        audioCard.addView(voxHoldTestButton, voxTestLp);
        voxHoldTestButton.setOnClickListener(v -> toggleVoxHoldTest());

        voxStarterDownloadButtonView = new Button(this);
        voxStarterDownloadButtonView.setAllCaps(false);
        voxStarterDownloadButtonView.setText(tr("VOX Starter letöltése (Zello bejövő hang)"));
        voxStarterDownloadButtonView.setTextColor(Color.WHITE);
        voxStarterDownloadButtonView.setTextSize(12);
        voxStarterDownloadButtonView.setBackground(orangeOutline(panel, orange, dp(12)));
        LinearLayout.LayoutParams voxStarterButtonLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        voxStarterButtonLp.topMargin = dp(6);
        audioCard.addView(voxStarterDownloadButtonView, voxStarterButtonLp);
        voxStarterHintView = new TextView(this);
        voxStarterHintView.setText(tr("A letöltött hangot a Zello alkalmazásban, a Beállítások → Értesítések → Bejövő üzenet résznél válaszd ki."));
        voxStarterHintView.setTextColor(Color.LTGRAY);
        voxStarterHintView.setTextSize(10);
        audioCard.addView(voxStarterHintView);
        voxStarterDownloadButtonView.setOnClickListener(v -> downloadVoxStarter(voxStarterDownloadButtonView));

        voxHoldEnabledCheck.setOnCheckedChangeListener((button, checked) -> {
            if (voxToggleDialogInProgress) return;
            if (checked && !papagajModeActive) {
                showZelloVoxSetupDialog();
                return;
            }
            applyVoxHoldSetting(checked);
        });
        voxHoldVolumeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (voxHoldToneEngine != null) voxHoldToneEngine.setVolumePercent(progress);
                gatewayPrefs.edit().putInt("vox_hold_volume_percent", progress).apply();
                if (voxVolumeValueView != null) voxVolumeValueView.setText(progress + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                logDiagnostic("VOX-HOLD", "Pilotjel hangerő=" + seekBar.getProgress() + "%");
            }
        });

        papagajSettingsButton = new Button(this);
        papagajSettingsButton.setAllCaps(false);
        papagajSettingsButton.setTextSize(12);
        papagajSettingsButton.setText(tr("Papagáj beállítások / DTMF-kódok"));
        papagajSettingsButton.setTextColor(Color.WHITE);
        papagajSettingsButton.setBackground(orangeOutline(panel, orange, dp(12)));
        papagajSettingsButton.setOnClickListener(v -> showPapagajCommandSettings());
        LinearLayout.LayoutParams papagajSettingsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        papagajSettingsLp.topMargin = dp(5);
        audioCard.addView(papagajSettingsButton, papagajSettingsLp);
        primaryColumn.addView(audioCard, uiCardLp(0));
        updateZelloConnectionStatus(zelloConnectionStatusView);
        audioDiagStatus.setVisibility(View.GONE); zelloStatus.setVisibility(View.GONE);

        // Roger and radio-to-Zello confirmation share one compact two-button row.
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
        refreshModeDependentUi();

        // Primary actions in a balanced two-column row.
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setClipChildren(false);
        actions.setClipToPadding(false);
        actions.setMinimumHeight(dp(76));
        Button settingsButton = uiButton(tr("⚙  BEÁLLÍTÁSOK"), orange, true);
        settingsButton.setOnClickListener(v -> showSettingsDialog());
        Button updateButton = uiButton(tr("↻  FRISSÍTÉS KERESÉSE"), orange, false);
        updateButton.setOnClickListener(v -> checkForUpdates());
        settingsButton.setMinHeight(dp(76)); settingsButton.setMinimumHeight(dp(76));
        updateButton.setMinHeight(dp(76)); updateButton.setMinimumHeight(dp(76));
        settingsButton.setIncludeFontPadding(false); updateButton.setIncludeFontPadding(false);
        settingsButton.setGravity(Gravity.CENTER);
        updateButton.setGravity(Gravity.CENTER);
        settingsButton.setMaxLines(2); updateButton.setMaxLines(2);
        updateButton.setTextSize(11);
        updateButton.setIncludeFontPadding(false);
        settingsButton.setPadding(dp(8), dp(4), dp(8), dp(4));
        updateButton.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(76), 1f);
        half.rightMargin = dp(5); actions.addView(settingsButton, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, dp(64), 1f);
        half2.leftMargin = dp(5); actions.addView(updateButton, half2);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
        actionsLp.topMargin = dp(6); actionsLp.bottomMargin = dp(12); secondaryColumn.addView(actions, actionsLp);

        Button moreButton = uiButton(tr("▦  EGYÉB FUNKCIÓK"), orange, false);
        moreButton.setOnClickListener(v -> showMoreFunctionsDialog());
        secondaryColumn.addView(moreButton, new LinearLayout.LayoutParams(-1, dp(54)));

        Button stopGatewayButton = uiButton(tr("⏻  KAPU LEÁLLÍTÁSA"), Color.rgb(190, 20, 24), true);
        stopGatewayButton.setOnClickListener(v -> {
            AlertDialog stopDialog = new AlertDialog.Builder(this)
                    .setTitle(tr("Orfeusz Gateway leállítása"))
                    .setMessage(tr("Biztosan leállítod a rádiókaput? A PTT felenged, az RTS készenléti állapotba kerül, az USB-kapcsolat és a háttérszolgáltatás leáll. Újraindításhoz nyisd meg ismét az alkalmazást."))
                    .setNegativeButton(tr("Mégse"), null)
                    .setPositiveButton(tr("Leállítás"), (dialog, which) -> stopGatewayAndExit())
                    .create();
            stopDialog.setOnShowListener(d -> styleDialogButtons(stopDialog)); stopDialog.show();
        });
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(-1, dp(60));
        stopLp.topMargin = dp(9); secondaryColumn.addView(stopGatewayButton, stopLp);

        TextView footer = new TextView(this);
        footer.setText("Orfeusz Gateway  •  USB UART"); footer.setTextColor(muted);
        footer.setTextSize(11); footer.setGravity(Gravity.CENTER); footer.setPadding(0, dp(12), 0, dp(4));
        secondaryColumn.addView(footer);

        FrameLayout pageFrame = new FrameLayout(this);
        pageFrame.setBackground(new HoneycombDrawable(getResources().getDisplayMetrics().density));
        ScrollView pageScroll = new ScrollView(this); mainPageScroll = pageScroll;
        pageScroll.setFillViewport(true); pageScroll.setBackgroundColor(Color.TRANSPARENT);
        pageScroll.setClipToPadding(false);
        pageScroll.addView(root, new FrameLayout.LayoutParams(-1, -2));
        pageFrame.addView(pageScroll, new FrameLayout.LayoutParams(-1, -1));

        TextView downHint = new TextView(this); scrollDownHint = downHint;
        downHint.setText("↓"); downHint.setTextColor(Color.WHITE); downHint.setTextSize(28);
        downHint.setTypeface(Typeface.DEFAULT, Typeface.BOLD); downHint.setGravity(Gravity.CENTER);
        downHint.setContentDescription(tr("További tartalom lefelé"));
        GradientDrawable hintBackground = new GradientDrawable(); hintBackground.setShape(GradientDrawable.OVAL);
        hintBackground.setColor(orange); hintBackground.setStroke(dp(2), Color.rgb(255, 170, 100));
        downHint.setBackground(hintBackground); downHint.setElevation(dp(8)); downHint.setVisibility(View.GONE);
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM | Gravity.END);
        hintLp.setMargins(0, 0, dp(16), dp(16)); pageFrame.addView(downHint, hintLp);
        downHint.setOnClickListener(v -> { if (mainPageScroll != null) mainPageScroll.smoothScrollBy(0, Math.max(dp(220), (int)(mainPageScroll.getHeight() * .72f))); });
        pageScroll.setOnScrollChangeListener((View v, int x, int y, int oldX, int oldY) -> updateScrollDownHint());
        pageScroll.getViewTreeObserver().addOnGlobalLayoutListener(this::updateScrollDownHint);
        setContentView(pageFrame); pageFrame.post(this::updateScrollDownHint); updateButtons();
        if (gatewayPrefs.getBoolean("radio_appearance", false)) {
            buildRadioAppearance();
        }
    }

    private void detachFromParent(View view) {
        if (view == null) return;
        if (view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
    }

    private void buildRadioAppearance() {
        final int orange = Color.rgb(243, 108, 33);
        final int dark = Color.rgb(15, 17, 18);
        final int green = Color.rgb(115, 205, 90);
        LinearLayout radioRoot = new LinearLayout(this);
        radioRoot.setOrientation(LinearLayout.VERTICAL);
        radioRoot.setPadding(dp(14), dp(16), dp(14), dp(16));
        radioRoot.setBackground(new HoneycombDrawable(getResources().getDisplayMetrics().density));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.mipmap.ic_launcher);
        header.addView(mark, new LinearLayout.LayoutParams(dp(58), dp(58)));
        TextView title = new TextView(this);
        title.setText("ORFEUSZ GATEWAY\n" + AppVersion.VERSION_NAME);
        title.setTextColor(Color.WHITE); title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(dp(12), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        detachFromParent(adapterBadge);
        header.addView(adapterBadge, new LinearLayout.LayoutParams(dp(112), dp(38)));
        radioRoot.addView(header);

        radioAudioDisplay = new TextView(this);
        radioAudioDisplay.setText(tr("VÁRAKOZÁS A HANGRA"));
        radioAudioDisplay.setTextColor(Color.WHITE);
        radioAudioDisplay.setTextSize(22); radioAudioDisplay.setGravity(Gravity.CENTER);
        radioAudioDisplay.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        radioAudioDisplay.setPadding(dp(10), dp(18), dp(10), dp(18));
        radioAudioDisplay.setBackground(adapterBadgeBackground(Color.rgb(100, 65, 18), orange, dp(12), dp(2)));
        LinearLayout.LayoutParams displayLp = new LinearLayout.LayoutParams(-1, dp(92));
        displayLp.topMargin = dp(20); displayLp.bottomMargin = dp(12);
        radioRoot.addView(radioAudioDisplay, displayLp);
        // Keep the actual connection button as the active control and status source.
        detachFromParent(zelloConnectionStatusView);
        zelloConnectionStatusView.setTextSize(17);
        radioRoot.addView(zelloConnectionStatusView, new LinearLayout.LayoutParams(-1, dp(54)));

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] indicators = {status, ctsStatus, rtsStatus};
        String[] labels = {tr("USB"), "CTS", "RTS"};
        for (int i = 0; i < indicators.length; i++) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            TextView label = new TextView(this);
            label.setText(labels[i]); label.setTextColor(Color.WHITE);
            label.setGravity(Gravity.CENTER); label.setTextSize(13);
            cell.addView(label);
            detachFromParent(indicators[i]);
            indicators[i].setGravity(Gravity.CENTER);
            indicators[i].setTextSize(11);
            cell.addView(indicators[i], new LinearLayout.LayoutParams(-1, dp(42)));
            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, -2, 1f);
            cellLp.setMargins(dp(3), 0, dp(3), 0);
            statusRow.addView(cell, cellLp);
        }
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = dp(10); radioRoot.addView(statusRow, statusLp);

        detachFromParent(rogerBadge);
        rogerBadge.setTextSize(20);
        rogerBadge.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rogerLp = new LinearLayout.LayoutParams(-1, dp(76));
        rogerLp.topMargin = dp(16); radioRoot.addView(rogerBadge, rogerLp);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setClipChildren(false);
        actions.setClipToPadding(false);
        actions.setMinimumHeight(dp(76));
        Button settings = uiButton(tr("⚙  BEÁLLÍTÁSOK"), dark, false);
        settings.setOnClickListener(v -> showSettingsDialog());
        Button update = uiButton(tr("↻  FRISSÍTÉS KERESÉSE"), dark, false);
        update.setOnClickListener(v -> checkForUpdates());
        settings.setGravity(Gravity.CENTER); update.setGravity(Gravity.CENTER);
        settings.setMinHeight(dp(76)); settings.setMinimumHeight(dp(76));
        update.setMinHeight(dp(76)); update.setMinimumHeight(dp(76));
        settings.setMaxLines(2); update.setMaxLines(2);
        update.setTextSize(11);
        update.setIncludeFontPadding(false);
        settings.setPadding(dp(8), dp(4), dp(8), dp(4));
        update.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, dp(76), 1f);
        a.rightMargin = dp(5); actions.addView(settings, a);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, dp(64), 1f);
        b.leftMargin = dp(5); actions.addView(update, b);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(-1, -2);
        actionsLp.topMargin = dp(18); radioRoot.addView(actions, actionsLp);

        Button more = uiButton(tr("▦  EGYÉB FUNKCIÓK"), dark, false);
        more.setOnClickListener(v -> showMoreFunctionsDialog());
        LinearLayout.LayoutParams moreLp = new LinearLayout.LayoutParams(-1, dp(58));
        moreLp.topMargin = dp(10); radioRoot.addView(more, moreLp);
        Button stop = uiButton(tr("⏻  KAPU LEÁLLÍTÁSA"), Color.rgb(190, 20, 24), true);
        stop.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(tr("Orfeusz Gateway leállítása"))
                .setMessage(tr("Biztosan leállítod a rádiókaput? A PTT felenged, az RTS készenléti állapotba kerül, az USB-kapcsolat és a háttérszolgáltatás leáll. Újraindításhoz nyisd meg ismét az alkalmazást."))
                .setNegativeButton(tr("Mégse"), null)
                .setPositiveButton(tr("Leállítás"), (d, w) -> stopGatewayAndExit()).show());
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(-1, dp(62));
        stopLp.topMargin = dp(10); radioRoot.addView(stop, stopLp);
        TextView footer = new TextView(this);
        footer.setText("Orfeusz Gateway  •  USB UART");
        footer.setTextColor(Color.LTGRAY); footer.setGravity(Gravity.CENTER);
        footer.setTextSize(11);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(-1, -2);
        footerLp.topMargin = dp(14); radioRoot.addView(footer, footerLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true); scroll.setBackgroundColor(Color.TRANSPARENT);
        scroll.addView(radioRoot);
        setContentView(scroll);
        updateZelloConnectionStatus(zelloConnectionStatusView);
        updateButtons();
    }

    private LinearLayout uiCard(int color, int accent, String heading) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(9), dp(12), dp(11));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(color); bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), accent); card.setBackground(bg);
        TextView title = new TextView(this); title.setText(tr(heading)); title.setTextColor(Color.WHITE);
        title.setTextSize(15); title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(dp(2), 0, 0, dp(7)); card.addView(title);
        View line = new View(this); line.setBackgroundColor(accent);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(-1, dp(1));
        lineLp.bottomMargin = dp(7); card.addView(line, lineLp);
        return card;
    }

    private LinearLayout uiCompactCard(int color, int accent, String heading) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(6), dp(10), dp(7));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(color); bg.setCornerRadius(dp(15));
        bg.setStroke(dp(1), accent); card.setBackground(bg);
        TextView title = new TextView(this); title.setText(tr(heading)); title.setTextColor(Color.WHITE);
        title.setTextSize(14); title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(dp(2), 0, 0, dp(4)); card.addView(title);
        View line = new View(this); line.setBackgroundColor(accent);
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(-1, dp(1));
        lineLp.bottomMargin = dp(5); card.addView(line, lineLp);
        return card;
    }

    private LinearLayout.LayoutParams uiCardLp(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top == 0 ? 5 : top); lp.bottomMargin = dp(7); return lp;
    }

    private View statusTile(String icon, String label, TextView state) {
        LinearLayout tile = new LinearLayout(this); tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER); tile.setPadding(dp(3), dp(4), dp(3), dp(4));
        TextView symbol = new TextView(this); symbol.setText(icon); symbol.setTextSize(23);
        symbol.setTextColor(Color.WHITE); symbol.setGravity(Gravity.CENTER);
        tile.addView(symbol, new LinearLayout.LayoutParams(-1, dp(34)));
        TextView caption = new TextView(this); caption.setText(tr(label)); caption.setTextColor(Color.WHITE);
        caption.setTextSize(10); caption.setGravity(Gravity.CENTER); caption.setMaxLines(2);
        tile.addView(caption, new LinearLayout.LayoutParams(-1, dp(34)));
        state.setGravity(Gravity.CENTER); state.setTextSize(11); state.setMaxLines(2); state.setSingleLine(false);
        state.setPadding(dp(3), dp(4), dp(3), dp(4));
        LinearLayout.LayoutParams stateLp = new LinearLayout.LayoutParams(-1, dp(42));
        stateLp.topMargin = dp(4); tile.addView(state, stateLp);
        return tile;
    }

    private Button uiButton(String label, int color, boolean filled) {
        Button button = new Button(this); button.setText(label); button.setAllCaps(false);
        button.setTextColor(Color.WHITE); button.setTextSize(12);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD); button.setGravity(Gravity.CENTER);
        button.setPadding(dp(5), 0, dp(5), 0);
        button.setMinHeight(0); button.setMinimumHeight(0);
        button.setMinWidth(0); button.setMinimumWidth(0);
        button.setIncludeFontPadding(false); button.setMaxLines(2);
        button.setEllipsize(android.text.TextUtils.TruncateAt.END);
        button.setBackground(orangeOutline(filled ? color : Color.rgb(12, 12, 12), color, dp(13)));
        return button;
    }

    private GradientDrawable orangeOutline(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(fill); d.setCornerRadius(radius);
        d.setStroke(dp(1), stroke); return d;
    }

    private static class HoneycombDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        HoneycombDrawable(float density) { this.density = density; }
        @Override public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            canvas.drawColor(Color.rgb(5, 5, 5));
            float r = 22f * density;
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.15f * density);
            for (int row = -1; row < (b.height() / (int)(r * 1.72f)) + 2; row++) {
                for (int col = -1; col < (b.width() / (int)(r * 1.9f)) + 2; col++) {
                    float cx = col * r * 1.9f + ((row & 1) == 0 ? 0 : r * .95f);
                    float cy = row * r * 1.72f;
                    Path path = new Path();
                    for (int i = 0; i < 6; i++) {
                        double a = Math.PI / 3d * i;
                        float x = cx + (float)Math.cos(a) * r;
                        float y = cy + (float)Math.sin(a) * r;
                        if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    }
                    path.close();
                    paint.setColor(((row + col) % 3 == 0) ? Color.argb(105, 243, 108, 33) : Color.argb(42, 243, 108, 33));
                    canvas.drawPath(path, paint);
                }
            }
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    private void updateScrollDownHint() {
        if (mainPageScroll == null || scrollDownHint == null) return;
        boolean hasMore = mainPageScroll.getChildCount() > 0 && mainPageScroll.canScrollVertically(1);
        scrollDownHint.setVisibility(hasMore ? View.VISIBLE : View.GONE);
    }

    private void showMoreFunctionsDialog() {
        final AlertDialog dialog;
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(16));
        GradientDrawable panelBackground = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.rgb(30, 33, 36), Color.rgb(10, 13, 16) });
        panelBackground.setCornerRadius(dp(20));
        panelBackground.setStroke(dp(1), Color.rgb(255, 112, 0));
        panel.setBackground(panelBackground);

        TextView heading = new TextView(this);
        heading.setText(tr("EGYÉB FUNKCIÓK"));
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(19);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setPadding(dp(4), dp(2), dp(4), dp(12));
        panel.addView(heading);

        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(255, 112, 0));
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(-1, dp(1));
        dividerLp.bottomMargin = dp(12);
        panel.addView(divider, dividerLp);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(panel);
        dialog = builder.create();

        addMoreFunctionButton(panel, "▤  " + tr("DIAGNOSZTIKA / NAPLÓ"),
                Color.rgb(24, 28, 32), Color.rgb(255, 112, 0),
                () -> { dialog.dismiss(); showDiagnosticsDialog(); });
        addMoreFunctionButton(panel, "♥  " + tr("FEJLESZTÉS TÁMOGATÁSA"),
                Color.rgb(24, 28, 32), Color.rgb(255, 112, 0),
                () -> { dialog.dismiss(); showSupportDialog(); });
        addMoreFunctionButton(panel, "↻  " + tr("KORÁBBI VERZIÓK"),
                Color.rgb(24, 28, 32), Color.rgb(255, 112, 0),
                () -> { dialog.dismiss(); loadPreviousReleases(); });
        addMoreFunctionButton(panel, "§  " + tr("LICENC / JOGI INFORMÁCIÓK"),
                Color.rgb(24, 28, 32), Color.rgb(255, 112, 0),
                () -> { dialog.dismiss(); showLicensingDialog(); });

        Button closeButton = new Button(this);
        closeButton.setText(tr("Bezárás"));
        styleOutlinedActionButton(closeButton);
        closeButton.setOnClickListener(v -> dialog.dismiss());
        panel.addView(closeButton, compactActionButtonLayout(dp(8), dp(44)));

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(
                    Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(420)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void showLicensingDialog() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(16));
        panel.setBackgroundColor(Color.rgb(10, 13, 16));

        TextView summary = new TextView(this);
        summary.setTextColor(Color.rgb(230, 237, 245));
        summary.setTextSize(14);
        summary.setText(tr("Orfeusz Gateway") + " " + AppVersion.VERSION_NAME + "\n"
                + "Copyright © 2026 Orfeusz Gateway project contributors\n\n"
                + tr("A program GNU GPL-3.0-only licenc alatt érhető el. A teljes licencszöveg az alkalmazásban megtekinthető.") + "\n\n"
                + tr("A felhasználók a GPL feltételei szerint futtathatják, másolhatják, módosíthatják és továbbadhatják a programot.") + "\n\n"
                + tr("A programot mindenféle garancia nélkül, ‘AS IS’ állapotban adjuk közre, a GPL 15–16. pontja szerint.") + "\n\n"
                + tr("Az Orfeusz Gateway név, embléma és hivatalos arculat nem része a GPL-licencnek.") + "\n\n"
                + tr("A licencváltás a 1.10.75 verziótól érvényes; a korábbi kiadások eredeti licencfeltételei változatlanok."));
        summary.setPadding(0, 0, 0, dp(12));
        panel.addView(summary);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("LICENC / JOGI INFORMÁCIÓK"))
                .setView(panel)
                .setPositiveButton(tr("Bezárás"), null)
                .create();
        addLegalDialogButton(panel, "📄  " + tr("GNU GPL-3.0-only – teljes licenc"), () -> showLicenseTextDialog(
                tr("GNU GPL-3.0-only – teljes licenc"), "LICENSE.txt"));
        addLegalDialogButton(panel, "ⓘ  " + tr("Külső összetevők és licenceik"), () -> showLicenseTextDialog(
                tr("Külső összetevők és licenceik"), "THIRD_PARTY_LICENSES.txt"));
        addLegalDialogButton(panel, "™  " + tr("Név- és emblémahasználat"), () -> showLicenseTextDialog(
                tr("Név- és emblémahasználat"), "TRADEMARK.txt"));
        addLegalDialogButton(panel, "↗  " + tr("Forráskód és kiadások"), () -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/szotsy/Zello-Android-Radio-Gateway/releases"))); }
            catch (Exception e) { Toast.makeText(this, tr("A hivatkozás nem nyitható meg."), Toast.LENGTH_LONG).show(); }
        });
        dialog.setOnShowListener(d -> styleDialogButtons(dialog));
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.rgb(10, 13, 16)));
            dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(440)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void addLegalDialogButton(LinearLayout panel, String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        styleOutlinedActionButton(button);
        button.setTextSize(12);
        button.setOnClickListener(v -> action.run());
        panel.addView(button, compactActionButtonLayout(dp(4), dp(46)));
    }

    private void showLicenseTextDialog(String title, String assetName) {
        String content;
        try (InputStream input = getAssets().open(assetName);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            content = output.toString("UTF-8");
        } catch (Exception e) {
            content = tr("A jogi dokumentum nem tölthető be.") + "\n" + e.getMessage();
        }
        TextView text = new TextView(this);
        text.setText(content);
        text.setTextColor(Color.rgb(230, 237, 245));
        text.setTextSize(12);
        text.setPadding(dp(16), dp(12), dp(16), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(10, 13, 16));
        scroll.addView(text);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton(tr("Bezárás"), null)
                .create();
        dialog.setOnShowListener(d -> styleDialogButtons(dialog));
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.rgb(10, 13, 16)));
            dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels - dp(28), dp(520)),
                    Math.min(getResources().getDisplayMetrics().heightPixels - dp(100), dp(620)));
        }
    }

    private void addMoreFunctionButton(LinearLayout panel, String label,
                                       int backgroundColor, int rippleColor, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        styleOutlinedActionButton(button);
        button.setTextSize(13);
        button.setOnClickListener(v -> action.run());
        panel.addView(button, compactActionButtonLayout(dp(5), dp(48)));
    }

    private LinearLayout.LayoutParams compactActionButtonLayout(int topMarginDp, int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, heightDp);
        lp.topMargin = topMarginDp;
        return lp;
    }

    private void setCompactStatusMargins(TextView view) {
        // Status panels use the same fixed height as the primary action buttons.
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.bottomMargin = dp(2);
        view.setLayoutParams(lp);
    }

    private TextView compactSectionLabel(String text) {
        TextView v = sectionLabel(text);
        v.setTextSize(10);
        v.setPadding(dp(1), dp(3), dp(1), dp(2));
        return v;
    }

    // A legfrissebb stabil GitHub Release adatait közvetlenül a GitHub API szolgáltatja.
    // Nincs szükség külön update.json fájl kézi karbantartására.
    private HttpURLConnection openUpdateConnection(URL url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setInstanceFollowRedirects(true);
        connection.setUseCaches(false);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        connection.setRequestProperty("Cache-Control", "no-cache");
        connection.setRequestProperty("User-Agent", "Orfeusz-Gateway-Android-Updater");
        return connection;
    }

    private boolean isAllowedApkUrl(String apkUrl) {
        try {
            Uri uri = Uri.parse(apkUrl);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(scheme) || host == null) return false;
            host = host.toLowerCase(java.util.Locale.ROOT);
            return host.equals("github.com")
                    || host.equals("objects.githubusercontent.com")
                    || host.equals("release-assets.githubusercontent.com");
        } catch (Exception e) {
            return false;
        }
    }

    private int compareVersionNames(String first, String second) {
        String a = first == null ? "" : first.trim().replaceFirst("^[vV]", "");
        String b = second == null ? "" : second.trim().replaceFirst("^[vV]", "");
        String[] aa = a.split("\\.");
        String[] bb = b.split("\\.");
        int count = Math.max(aa.length, bb.length);
        for (int i = 0; i < count; i++) {
            long av = 0L, bv = 0L;
            try { if (i < aa.length) av = Long.parseLong(aa[i].replaceAll("[^0-9].*$", "")); }
            catch (Exception ignored) { }
            try { if (i < bb.length) bv = Long.parseLong(bb[i].replaceAll("[^0-9].*$", "")); }
            catch (Exception ignored) { }
            if (av < bv) return -1;
            if (av > bv) return 1;
        }
        return 0;
    }

    private void checkForUpdates() {
        Toast.makeText(this, tr("Frissítések keresése…"), Toast.LENGTH_SHORT).show();
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                byte[] response = null;
                int lastCode = -1;
                Exception lastError = null;
                for (int attempt = 1; attempt <= 3 && response == null; attempt++) {
                    HttpURLConnection connection = null;
                    try {
                        connection = openUpdateConnection(new URL(GITHUB_LATEST_RELEASE_URL));
                        lastCode = connection.getResponseCode();
                        if (lastCode >= 200 && lastCode < 300) {
                            InputStream in = connection.getInputStream();
                            ByteArrayOutputStream out = new ByteArrayOutputStream();
                            byte[] buffer = new byte[4096]; int count;
                            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                            in.close();
                            response = out.toByteArray();
                            String bodyStart = new String(response, "UTF-8").trim();
                            if (!bodyStart.startsWith("{")) {
                                response = null;
                                lastError = new Exception("A GitHub API nem JSON-adatot küldött.");
                            }
                        } else {
                            lastError = new Exception("GitHub API HTTP " + lastCode);
                            if (lastCode < 500 && lastCode != 429) break;
                        }
                    } catch (Exception e) {
                        lastError = e;
                    } finally {
                        if (connection != null) connection.disconnect();
                    }
                    if (response == null && attempt < 3) {
                        try { Thread.sleep(1000L * attempt); }
                        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw interrupted; }
                    }
                }
                if (response == null) {
                    if (lastError != null) throw lastError;
                    throw new Exception("GitHub API HTTP " + lastCode);
                }
                JSONObject release = new JSONObject(new String(response, "UTF-8"));
                if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) {
                    throw new Exception("A GitHub legfrissebb kiadása nem stabil release.");
                }
                String tagName = release.optString("tag_name", "").trim();
                String remoteName = tagName.replaceFirst("^[vV]", "");
                if (remoteName.isEmpty()) throw new Exception("A GitHub Release nem tartalmaz verziócímkét.");
                String releaseNotes = release.optString("body", "").trim();
                // Ha a legfrissebb GitHub Release verziója már telepítve van,
                // nincs szükség APK-asset keresésére. A release asset neve
                // ettől függetlenül eltérhet a tag nevétől.
                if (compareVersionNames(remoteName, CURRENT_VERSION) <= 0) {
                    handler.post(() -> showUpdateResult(remoteName, releaseNotes, ""));
                    return;
                }
                String apkUrl = "";
                JSONArray assets = release.optJSONArray("assets");
                String expectedAsset = "Orfeusz.Gateway_v" + remoteName + ".apk";
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset == null) continue;
                        if (expectedAsset.equalsIgnoreCase(asset.optString("name", ""))) {
                            apkUrl = asset.optString("browser_download_url", "");
                            break;
                        }
                    }
                }
                if (apkUrl.isEmpty()) {
                    throw new Exception("A " + expectedAsset + " APK nem található a GitHub Release fájljai között.");
                }
                if (!isAllowedApkUrl(apkUrl)) {
                    throw new Exception("A GitHub Release APK-hivatkozása nem megbízható HTTPS-cím.");
                }
                final String notesForUi = releaseNotes;
                final String apkUrlForUi = apkUrl;
                handler.post(() -> showUpdateResult(remoteName, notesForUi, apkUrlForUi));
            } catch (Exception e) {
                String message = e.getMessage() == null ? "Ismeretlen hiba" : e.getMessage();
                handler.post(() -> new AlertDialog.Builder(this)
                        .setTitle(tr("FRISSÍTÉS KERESÉSE"))
                        .setMessage(tr("A frissítés ellenőrzése sikertelen: ") + message)
                        .setPositiveButton(tr("Bezárás"), null).show());
            }
        });
    }

    private void showUpdateResult(String remoteName, String releaseNotes, String apkUrl) {
        if (compareVersionNames(remoteName, CURRENT_VERSION) <= 0) {
            new AlertDialog.Builder(this).setTitle(tr("FRISSÍTÉS KERESÉSE"))
                    .setMessage(tr("Nincs új verzió. Az alkalmazás naprakész.") + "\n\n" +
                            tr("Telepített verzió: ") + CURRENT_VERSION)
                    .setPositiveButton(tr("Bezárás"), null).show();
            return;
        }
        StringBuilder message = new StringBuilder();
        message.append(tr("Telepített verzió: ")).append(CURRENT_VERSION).append("\n");
        message.append(tr("Elérhető verzió: ")).append(remoteName).append("\n\n");
        message.append(tr("Változások:")).append("\n");
        if (releaseNotes == null || releaseNotes.trim().isEmpty()) {
            message.append(tr("A kiadáshoz nem tartozik változáslista."));
        } else {
            message.append(releaseNotes.trim());
        }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(tr("Új verzió érhető el"))
                .setMessage(message.toString())
                .setNegativeButton(tr("Később"), null)
                .setPositiveButton(tr("FRISSÍTÉS LETÖLTÉSE"), (d, w) -> {
                    pendingApkVersion = remoteName;
                    downloadUpdateApk(apkUrl);
                })
                .create();
        dialog.show();
    }

    private void showUpdateReadyDialog(Uri apkUri, String version) {
        String availableVersion = (version == null || version.trim().isEmpty()) ? "ismeretlen" : version.trim();
        String message = tr("Elérhető verzió: ") + availableVersion + "\n\n"
                + tr("A frissítés letöltése elkészült. A Gateway tovább működik; a telepítés csak a Telepítés most gombbal indul.")
                + "\n\n" + tr("Az Android az APK telepítésekor újraindítja az alkalmazást. Ezt a rendszer kezeli.");
        new AlertDialog.Builder(this)
                .setTitle(tr("Frissítés letöltve"))
                .setMessage(message)
                .setNegativeButton(tr("Később"), null)
                .setPositiveButton(tr("TELEPÍTÉS MOST"), (dialog, which) -> launchApkInstaller(apkUri))
                .show();
    }

    private void launchApkInstaller(Uri apkUri) {
        if (apkUri == null) {
            showDownloadError("A letöltött APK nem található.");
            return;
        }
        Intent install = new Intent(Intent.ACTION_VIEW);
        install.setDataAndType(apkUri, "application/vnd.android.package-archive");
        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(install); }
        catch (Exception e) { showDownloadError("Az Android telepítő nem indítható: " + e.getMessage()); }
    }

    private void showDownloadError(String detail) {
        runOnUiThread(() -> new AlertDialog.Builder(MainActivity.this)
                .setTitle(tr("FRISSÍTÉS LETÖLTÉSE"))
                .setMessage(tr("A letöltés nem sikerült: ") + detail)
                .setPositiveButton(tr("Bezárás"), null).show());
    }

    private void downloadUpdateApk(String apkUrl) {
        try {
            if (!isAllowedApkUrl(apkUrl)) throw new IllegalArgumentException("Érvénytelen APK-hivatkozás");
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                pendingApkUrlAfterPermission = apkUrl;
                Intent settings = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivity(settings);
                Toast.makeText(this, tr("Engedélyezd az alkalmazás számára az ismeretlen alkalmazások telepítését, majd térj vissza ide."), Toast.LENGTH_LONG).show();
                return;
            }
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Az Android Letöltéskezelő nem érhető el.");
            java.io.File downloadDir = getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS);
            if (downloadDir == null) throw new IllegalStateException("Az alkalmazás letöltési mappája nem érhető el.");
            java.io.File previousApk = new java.io.File(downloadDir, "OrfeuszGateway-update.apk");
            if (previousApk.exists() && !previousApk.delete())
                throw new IllegalStateException("A korábbi frissítő APK nem törölhető; a letöltés biztonsági okból nem indul el.");
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(apkUrl));
            request.setTitle(tr("Orfeusz Gateway frissítés"));
            request.setDescription(tr("Az APK letöltése folyamatban…"));
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalFilesDir(this, android.os.Environment.DIRECTORY_DOWNLOADS,
                    "OrfeuszGateway-update.apk");
            pendingApkDownloadId = manager.enqueue(request);
            if (pendingApkDownloadId <= 0L) throw new IllegalStateException("A Letöltéskezelő nem fogadta el a letöltési feladatot.");
            Toast.makeText(this, tr("Az APK letöltése elindult. A folyamatot az értesítési sávban követheted."), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            pendingApkVersion = "";
            String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            showDownloadError(detail);
        }
    }

    private void loadPreviousReleases() {
        Toast.makeText(this, tr("Korábbi kiadások betöltése…"), Toast.LENGTH_SHORT).show();
        Executors.newSingleThreadExecutor().execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = openUpdateConnection(new URL(GITHUB_RELEASES_URL));
                int code = connection.getResponseCode();
                if (code < 200 || code >= 300) throw new Exception("GitHub API HTTP " + code);
                InputStream in = connection.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096]; int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                in.close();
                JSONArray releases = new JSONArray(new String(out.toByteArray(), "UTF-8"));
                java.util.ArrayList<JSONObject> previous = new java.util.ArrayList<>();
                for (int i = 0; i < releases.length(); i++) {
                    JSONObject release = releases.optJSONObject(i);
                    if (release == null || release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) continue;
                    String tag = release.optString("tag_name", "").trim();
                    String version = tag.replaceFirst("^[vV]", "");
                    if (version.isEmpty() || compareVersionNames(version, CURRENT_VERSION) >= 0) continue;
                    JSONArray assets = release.optJSONArray("assets");
                    String expected = "Orfeusz.Gateway_v" + version + ".apk";
                    boolean hasApk = false;
                    if (assets != null) {
                        for (int a = 0; a < assets.length(); a++) {
                            JSONObject asset = assets.optJSONObject(a);
                            if (asset != null && expected.equalsIgnoreCase(asset.optString("name", ""))
                                    && isAllowedApkUrl(asset.optString("browser_download_url", ""))) {
                                hasApk = true; break;
                            }
                        }
                    }
                    if (hasApk) {
                        previous.add(release);
                        if (previous.size() >= 3) break;
                    }
                }
                handler.post(() -> showPreviousReleasesDialog(previous));
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                handler.post(() -> showThemedMessage(tr("KORÁBBI VERZIÓK"), tr("A frissítés ellenőrzése sikertelen: ") + message));
            } finally { if (connection != null) connection.disconnect(); }
        });
    }

    private void showPreviousReleasesDialog(java.util.ArrayList<JSONObject> releases) {
        if (releases == null || releases.isEmpty()) {
            showThemedMessage(tr("KORÁBBI VERZIÓK"), tr("Nincs elérhető korábbi APK-kiadás."));
            return;
        }
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        panel.setPadding(pad, dp(8), pad, 0);
        panel.setBackgroundColor(Color.rgb(10, 13, 16));
        TextView intro = new TextView(this);
        intro.setText(tr("Telepített verzió: ") + CURRENT_VERSION + "\n" + tr("Válassz egy korábbi kiadást:"));
        intro.setTextColor(Color.rgb(230, 237, 245));
        intro.setTextSize(14);
        intro.setPadding(0, 0, 0, dp(12));
        panel.addView(intro);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (JSONObject release : releases) {
            String version = release.optString("tag_name", "").replaceFirst("^[vV]", "");
            String published = release.optString("published_at", "");
            String date = published.length() >= 10 ? published.substring(0, 10) : "";
            Button item = new Button(this);
            item.setText("↶  " + version + (date.isEmpty() ? "" : "   •   " + date));
            styleActionButton(item, Color.rgb(24, 28, 32), Color.rgb(255, 112, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
            lp.bottomMargin = dp(7);
            list.addView(item, lp);
            item.setOnClickListener(v -> showRollbackConfirmation(release));
        }
        scroll.addView(list);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, dp(Math.min(360, releases.size() * 55))));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("KORÁBBI VERZIÓK"))
                .setView(panel)
                .setNegativeButton(tr("Bezárás"), null)
                .create();
        dialog.setOnShowListener(d -> styleDialogButtons(dialog));
        dialog.show();
    }

    private void showRollbackConfirmation(JSONObject release) {
        String version = release.optString("tag_name", "").replaceFirst("^[vV]", "");
        JSONArray assets = release.optJSONArray("assets");
        String expected = "Orfeusz.Gateway_v" + version + ".apk";
        String apkUrl = "";
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset != null && expected.equalsIgnoreCase(asset.optString("name", ""))) {
                    apkUrl = asset.optString("browser_download_url", ""); break;
                }
            }
        }
        if (!isAllowedApkUrl(apkUrl)) {
            showThemedMessage(tr("FIGYELEM – VISSZAÁLLÍTÁS"), tr("A letöltés nem indítható el."));
            return;
        }
        final String url = apkUrl;
        final String selectedVersion = version;
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(8), dp(18), 0);
        panel.setBackgroundColor(Color.rgb(10, 13, 16));
        TextView warning = new TextView(this);
        warning.setText(tr("A kiválasztott verzió régebbi a jelenleginél. A letöltés után el kell távolítanod a jelenlegi Orfeusz Gateway alkalmazást, majd a Letöltések mappából telepítheted a korábbi APK-t. Az eltávolítás törölheti az alkalmazás helyi adatait és beállításait. A visszaállítás csak azonos aláírású APK-val lehetséges."));
        warning.setTextColor(Color.rgb(230, 237, 245));
        warning.setTextSize(14);
        warning.setPadding(0, 0, 0, dp(8));
        panel.addView(warning);
        TextView selected = new TextView(this);
        selected.setText(tr("Visszaállítás") + ": " + selectedVersion);
        selected.setTextColor(Color.rgb(255, 145, 45));
        selected.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        selected.setTextSize(16);
        panel.addView(selected);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("FIGYELEM – VISSZAÁLLÍTÁS"))
                .setView(panel)
                .setNegativeButton(tr("Mégse"), null)
                .setPositiveButton(tr("LETÖLTÉS ÉS VISSZAÁLLÍTÁS"), (d, w) -> downloadRollbackApk(url, selectedVersion))
                .create();
        dialog.setOnShowListener(d -> styleDialogButtons(dialog));
        dialog.show();
    }

    private void downloadRollbackApk(String apkUrl, String version) {
        try {
            if (!isAllowedApkUrl(apkUrl)) throw new IllegalArgumentException("Érvénytelen APK-hivatkozás");
            // Android 6–9 requires runtime storage permission for DownloadManager's
            // public Downloads destination. Newer Android versions use scoped storage.
            if (Build.VERSION.SDK_INT <= 28
                    && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                pendingRollbackApkUrlAfterPermission = apkUrl;
                pendingRollbackVersion = version;
                requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        REQUEST_ROLLBACK_STORAGE_PERMISSION);
                return;
            }
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Az Android Letöltéskezelő nem érhető el.");
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(apkUrl));
            request.setTitle("Orfeusz Gateway " + version);
            request.setDescription(tr("Korábbi verzió letöltése"));
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS,
                    "Orfeusz.Gateway_v" + version + "-rollback.apk");
            pendingRollbackDownload = true;
            pendingRollbackVersion = version;
            pendingApkDownloadId = manager.enqueue(request);
            if (pendingApkDownloadId <= 0L) throw new IllegalStateException("A Letöltéskezelő nem fogadta el a letöltési feladatot.");
            Toast.makeText(this, tr("Az APK letöltése elindult. A folyamatot az értesítési sávban követheted."), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            pendingRollbackDownload = false;
            pendingRollbackVersion = "";
            showDownloadError(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private void showRollbackDownloadedDialog(String version) {
        showThemedMessage(tr("FIGYELEM – VISSZAÁLLÍTÁS"), tr("A korábbi APK letöltése befejeződött. Most távolítsd el a jelenlegi alkalmazást, majd nyisd meg a Letöltések mappában a letöltött APK-t a telepítéshez.") + "\n\n" + version);
    }

    private void showThemedMessage(String title, String message) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(8), dp(18), 0);
        panel.setBackgroundColor(Color.rgb(10, 13, 16));
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(Color.rgb(230, 237, 245));
        text.setTextSize(14);
        panel.addView(text);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title).setView(panel).setPositiveButton(tr("Bezárás"), null).create();
        dialog.setOnShowListener(d -> styleDialogButtons(dialog));
        dialog.show();
    }

    private void showSupportDialog() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        panel.setPadding(pad, pad / 2, pad, pad / 2);
        panel.setBackgroundColor(Color.rgb(10, 13, 16));

        TextView message = new TextView(this);
        message.setText(tr("A támogatás teljesen önkéntes."));
        message.setTextColor(Color.rgb(230, 237, 245));
        message.setTextSize(15);
        message.setPadding(0, 0, 0, pad / 2);
        panel.addView(message);

        addSupportButton(panel, "☕ 2 € – Egy kávé",
                "https://revolut.me/tungerdani?currency=EUR&amount=200&note=Coffe");
        addSupportButton(panel, "❤️ 5 € – Fejlesztés támogatása",
                "https://revolut.me/tungerdani?currency=EUR&amount=500&note=Development%20support");
        addSupportButton(panel, "🙏 10 € – Nagylelkű támogatás",
                "https://revolut.me/tungerdani?currency=EUR&amount=1000&note=Generous%20%F0%9F%99%8F%20");

        AlertDialog supportDialog = new AlertDialog.Builder(this)
                .setTitle(tr("FEJLESZTÉS TÁMOGATÁSA"))
                .setView(panel)
                .setNegativeButton(tr("Bezárás"), null)
                .create();
        supportDialog.setOnShowListener(d -> styleDialogButtons(supportDialog));
        supportDialog.show();
    }

    private void addSupportButton(LinearLayout parent, String label, String url) {
        Button button = new Button(this);
        button.setText(tr(label));
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setBackground(roundedPanel(Color.rgb(24, 28, 32), Color.rgb(255, 112, 0), 12));
        button.setOnClickListener(v -> openSupportLink(url));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = 4;
        parent.addView(button, lp);
    }

    private void openSupportLink(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, tr("A Revolut támogatási oldal nem nyitható meg."),
                    Toast.LENGTH_LONG).show();
        }
    }


    private String sanitizeCustomRogerFileName(String fileName) {
        String source = fileName == null ? "" : fileName.trim();
        StringBuilder safe = new StringBuilder();
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c < 32 || c == 127 || c == '/' || c == '\\' || c == ':' || c == '*' || c == '?'
                    || c == '"' || c == '<' || c == '>' || c == '|') safe.append('_');
            else safe.append(c);
        }
        String result = safe.toString().trim();
        if (result.isEmpty() || ".".equals(result) || "..".equals(result)) result = "custom_roger.wav";
        if (!result.toLowerCase(java.util.Locale.ROOT).endsWith(".wav")) result += ".wav";
        if (result.length() > 100) result = result.substring(0, 96) + ".wav";
        return result;
    }

    private String getRogerToneDisplayName(int tone) {
        int safeTone = Math.max(0, Math.min(ROGER_TONE_NAMES.length - 1, tone));
        String label = tr(ROGER_TONE_NAMES[safeTone]);
        if (safeTone == 5 && new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE).isFile())
            return label + " (" + getCustomRogerWavName() + ")";
        return label;
    }

    private String getCustomRogerWavName() {
        return sanitizeCustomRogerFileName(gatewayPrefs.getString("custom_roger_name", "custom_roger.wav"));
    }

    private byte[] readCustomRogerWav() {
        java.io.File file = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
        if (!file.isFile() || file.length() < 44 || file.length() > MAX_CUSTOM_ROGER_BYTES) return null;
        try (java.io.InputStream in = new java.io.FileInputStream(file);
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream((int) file.length())) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        } catch (Exception e) {
            logDiagnostic("REMOTE-ROGER", "Saját WAV olvasási hiba: " + e.getMessage());
            return null;
        }
    }

    private String storeCustomRogerWav(byte[] wav, String fileName) {
        java.io.File target = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
        java.io.File temp = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE + ".tmp");
        try {
            if (wav == null || wav.length < 44) throw new java.io.IOException("A fájl nem érvényes WAV.");
            if (wav.length > MAX_CUSTOM_ROGER_BYTES) throw new java.io.IOException("A WAV fájl nagyobb 1 MB-nál.");
            decodeWavToRogerPcm(wav);
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(temp)) {
                out.write(wav);
                out.flush();
                out.getFD().sync();
            }
            if (target.exists() && !target.delete()) throw new java.io.IOException("A korábbi saját WAV nem cserélhető le.");
            if (!temp.renameTo(target)) {
                try (java.io.InputStream in = new java.io.FileInputStream(temp);
                     java.io.OutputStream out = new java.io.FileOutputStream(target)) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                    out.flush();
                }
                if (!target.isFile() || target.length() != wav.length) throw new java.io.IOException("A WAV mentése nem sikerült.");
                temp.delete();
            }
            String safeName = sanitizeCustomRogerFileName(fileName);
            selectedRogerTone = 5;
            gatewayPrefs.edit().putString("custom_roger_name", safeName)
                    .putInt("roger_tone", 5).apply();
            updateRogerBadge();
            logDiagnostic("ROGER", "Saját WAV feltöltve távoli hozzáférésből: " + safeName + "; méret=" + wav.length + " bájt.");
            return "OK: Saját WAV feltöltve: " + safeName;
        } catch (Exception e) {
            temp.delete();
            logDiagnostic("REMOTE-ROGER", "Saját WAV feltöltési hiba: " + e.getMessage());
            return "ERR: WAV feltöltési hiba: " + e.getMessage();
        }
    }

    private String deleteCustomRogerWav() {
        java.io.File custom = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
        if (custom.exists() && !custom.delete()) return "ERR: A saját WAV nem törölhető.";
        if (selectedRogerTone == 5) selectedRogerTone = 1;
        if (radioToZelloConfirmTone == 5) radioToZelloConfirmTone = 1;
        gatewayPrefs.edit().remove("custom_roger_name")
                .putInt("roger_tone", selectedRogerTone)
                .putInt("radio_to_zello_confirm_tone", radioToZelloConfirmTone).apply();
        updateRogerBadge();
        logDiagnostic("ROGER", "A saját WAV távolról törölve; a hangválasztók biztonságos alapértékre álltak.");
        return "OK: Saját WAV törölve.";
    }

    private String getDisplayNameFromUri(android.net.Uri uri) {
        if (uri == null) return "custom_roger.wav";
        android.database.Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (column >= 0) return sanitizeCustomRogerFileName(cursor.getString(column));
            }
        } catch (Exception e) {
            logDiagnostic("ROGER", "A WAV eredeti fájlneve nem olvasható: " + e.getMessage());
        } finally {
            if (cursor != null) cursor.close();
        }
        return sanitizeCustomRogerFileName(uri.getLastPathSegment());
    }

    private int getRemoteVolumeLevel() {
        AudioManager manager = audioManager != null ? audioManager
                : (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (manager == null) return 5;
        int max = Math.max(1, manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        return Math.max(0, Math.min(10,
                Math.round(manager.getStreamVolume(AudioManager.STREAM_MUSIC) * 10f / max)));
    }

    private String remoteSettingsJson() {
        return "{"
                + "\"rogerEnabled\":" + rogerEnabled + ","
                + "\"rogerTone\":" + selectedRogerTone + ","
                + "\"customRogerAvailable\":" + new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE).isFile() + ","
                + "\"customRogerName\":\"" + remoteJsonEscape(getCustomRogerWavName()) + "\","
                + "\"radioToZelloConfirmEnabled\":" + gatewayPrefs.getBoolean("radio_to_zello_confirm_enabled", false) + ","
                + "\"radioToZelloConfirmTone\":" + gatewayPrefs.getInt("radio_to_zello_confirm_tone", 1) + ","
                + "\"gatewayScheduleEnabled\":" + gatewayPrefs.getBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, false) + ","
                + "\"gatewayScheduleStart\":\"" + remoteJsonEscape(gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_START, "22:00")) + "\","
                + "\"gatewayScheduleEnd\":\"" + remoteJsonEscape(gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_END, "06:00")) + "\","
                + "\"gatewayScheduleEnabled\":" + gatewayPrefs.getBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, false) + ","
                + "\"gatewayScheduleStart\":\"" + remoteJsonEscape(gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_START, "22:00")) + "\","
                + "\"gatewayScheduleEnd\":\"" + remoteJsonEscape(gatewayPrefs.getString(PREF_GATEWAY_SCHEDULE_END, "06:00")) + "\","
                + "\"weatherEnabled\":" + weatherAnnouncementEnabled + ","
                + "\"stationIdEnabled\":" + hourlyAnnouncementEnabled + ","
                + "\"stationIdText\":\"" + remoteJsonEscape(getStationAnnouncementText()) + "\","
                + "\"stationIdMaxChars\":" + STATION_ID_MAX_CHARS + ","
                + "\"volumeLevel\":" + getRemoteVolumeLevel() + ","
                + "\"voxHoldEnabled\":" + isVoxHoldEnabled() + ","
                + "\"voxVolumePercent\":" + gatewayPrefs.getInt("vox_hold_volume_percent", 5) + ","
                + "\"voxSensitivity\":" + Math.max(0, Math.min(10, Math.round((2034 - gatewayPrefs.getInt("papagaj_vox_threshold", 500)) / 193.2f))) + ","
                + "\"voxTimeoutMs\":" + gatewayPrefs.getInt("papagaj_vox_release_ms", 600)
                + "}";
    }

    private String applyRemoteSetting(String key, String value) {
        if (key == null || value == null) return "Érvénytelen beállítás.";
        if ("volumeLevel".equals(key)) {
            int level;
            try { level = Integer.parseInt(value); } catch (Exception e) { return "Érvénytelen hangerőérték."; }
            if (level < 0 || level > 10) return "A hangerő 0 és 10 között állítható.";
            AudioManager manager = audioManager != null ? audioManager
                    : (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (manager == null) return "Az Android hangkezelése nem érhető el.";
            int max = Math.max(1, manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int deviceLevel = Math.round(level * max / 10f);
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, deviceLevel, 0);
            logDiagnostic("REMOTE", "Kimeneti hangerő távolról módosítva: " + level + "/10.");
            return "Kimeneti hangerő beállítva: " + level + "/10.";
        }
        if ("voxVolumePercent".equals(key)) {
            int level;
            try { level = Integer.parseInt(value); } catch (Exception e) { return "Érvénytelen pilot hangerő."; }
            if (level < 0 || level > 100) return "A pilot hangerő 0 és 100% között állítható.";
            gatewayPrefs.edit().putInt("vox_hold_volume_percent", level).apply();
            if (voxHoldToneEngine != null) voxHoldToneEngine.setVolumePercent(level);
            logDiagnostic("REMOTE-VOX", "VOX pilot hangerő távolról: " + level + "%.");
            return "VOX pilot hangerő mentve: " + level + "%";
        }
        if ("voxSensitivity".equals(key)) {
            int level;
            try { level = Integer.parseInt(value); } catch (Exception e) { return "Érvénytelen VOX érzékenység."; }
            if (level < 0 || level > 10) return "A VOX érzékenység 0 és 10 között állítható.";
            int threshold = 2034 - level * 193;
            gatewayPrefs.edit().putInt("papagaj_vox_threshold", threshold).apply();
            if (papagajAudioEngine != null) papagajAudioEngine.setVoxThreshold(threshold);
            logDiagnostic("REMOTE-VOX", "VOX érzékenység távolról: " + level + "/10.");
            return "VOX érzékenység mentve: " + level + "/10";
        }
        if ("voxTimeoutMs".equals(key)) {
            int delay;
            try { delay = Integer.parseInt(value); } catch (Exception e) { return "Érvénytelen VOX timeout."; }
            if (delay < 200 || delay > 2000 || delay % 100 != 0) return "A VOX timeout 200–2000 ms között, 100 ms-os lépésekben állítható.";
            gatewayPrefs.edit().putInt("papagaj_vox_release_ms", delay).apply();
            if (papagajAudioEngine != null) papagajAudioEngine.setVoxReleaseMs(delay);
            logDiagnostic("REMOTE-VOX", "VOX timeout távolról: " + delay + " ms.");
            return "VOX timeout mentve: " + delay + " ms";
        }
        if ("rogerEnabled".equals(key)) {
            boolean on = "true".equalsIgnoreCase(value) || "1".equals(value);
            if (on && !(isUartModeActive() || papagajModeActive)) {
                rogerEnabled = false;
                gatewayPrefs.edit().putBoolean("roger_enabled", false).apply();
                updateRogerBadge();
                return "Roger csak Papagáj vagy USB-UART üzemmódban használható.";
            }
            rogerEnabled = on;
            gatewayPrefs.edit().putBoolean("roger_enabled", on).apply();
            updateRogerBadge();
            logDiagnostic("REMOTE", "Roger távolról " + (on ? "bekapcsolva" : "kikapcsolva") + ".");
            return "Roger " + (on ? "bekapcsolva." : "kikapcsolva.");
        }
        if ("rogerTone".equals(key)) {
            int tone;
            try { tone = Integer.parseInt(value); } catch (Exception e) { return "Érvénytelen Roger-hang."; }
            if (tone < 0 || tone >= ROGER_TONE_NAMES.length) return "Érvénytelen Roger-hang.";
            if (tone == 5 && !new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE).isFile())
                return "Előbb töltsd fel vagy importáld a saját WAV hangot.";
            selectedRogerTone = tone;
            gatewayPrefs.edit().putInt("roger_tone", tone).apply();
            logDiagnostic("REMOTE", "Roger hang távolról módosítva: " + getRogerToneDisplayName(tone));
            return "Roger hang mentve: " + getRogerToneDisplayName(tone);
        }
        if ("gatewayScheduleEnabled".equals(key)) {
            boolean on = "true".equalsIgnoreCase(value) || "1".equals(value);
            gatewayPrefs.edit().putBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, on).apply();
            logDiagnostic("IDŐZÍTŐ", "Gateway napi időzítés " + (on ? "bekapcsolva" : "kikapcsolva") + ".");
            return "Gateway időzítés " + (on ? "bekapcsolva." : "kikapcsolva.");
        }
        if ("gatewayScheduleStart".equals(key) || "gatewayScheduleEnd".equals(key)) {
            if (!value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) return "Az időpont formátuma HH:MM legyen.";
            String prefKey = "gatewayScheduleStart".equals(key) ? PREF_GATEWAY_SCHEDULE_START : PREF_GATEWAY_SCHEDULE_END;
            gatewayPrefs.edit().putString(prefKey, value).apply();
            logDiagnostic("IDŐZÍTŐ", "Gateway időzítés időpontja módosítva: " + key + "=" + value);
            return "Időpont mentve: " + value;
        }
        if ("radioToZelloConfirmEnabled".equals(key)) {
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
            logDiagnostic("REMOTE", "Adásvégi visszacsapás hangja távolról módosítva: " + getRogerToneDisplayName(tone));
            return "Adásvégi visszacsapás hangja mentve.";
        }
        if ("gatewayScheduleEnabled".equals(key)) {
            boolean on = "true".equalsIgnoreCase(value) || "1".equals(value);
            gatewayPrefs.edit().putBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, on).apply();
            logDiagnostic("REMOTE", "Ütemezett üzemszünet távolról " + (on ? "bekapcsolva." : "kikapcsolva."));
            return "Ütemezett üzemszünet " + (on ? "bekapcsolva." : "kikapcsolva.");
        }
        if ("gatewayScheduleStart".equals(key) || "gatewayScheduleEnd".equals(key)) {
            if (value == null || !value.matches("^(?:[01]\\d|2[0-3]):[0-5]\\d$"))
                return "Az időpont formátuma HH:MM legyen.";
            String pref = "gatewayScheduleStart".equals(key) ? PREF_GATEWAY_SCHEDULE_START : PREF_GATEWAY_SCHEDULE_END;
            gatewayPrefs.edit().putString(pref, value).apply();
            logDiagnostic("REMOTE", "Üzemidőzítő időpontja távolról módosítva: " + value);
            return "Üzemidőzítő időpontja mentve: " + value;
        }
        if ("weatherEnabled".equals(key)) {
            boolean on = "true".equalsIgnoreCase(value) || "1".equals(value);
            weatherAnnouncementEnabled = on;
            gatewayPrefs.edit().putBoolean("weather_enabled", on).apply();
            refreshTtsSettingStatusButtons();
            if (on) {
                initializeHourlyTts();
                scheduleHourlyAnnouncementFromNow("Távoli időjárás-bemondás engedélyezése");
                if (!hasWeatherLocationPermission()) {
                    logDiagnostic("REMOTE", "Időjárás-bemondás bekapcsolva távolról; helyengedély szükséges, ezt helyben kell megadni.");
                    handler.post(() -> showWeatherLocationPermissionPrompt("Távoli időjárás-bemondás engedélyezése"));
                }
            } else if (!hourlyAnnouncementEnabled) {
                handler.removeCallbacks(hourlyAnnouncementDue);
                lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
            }
            logDiagnostic("WEATHER", "Időjárás-bemondás távolról " + (on ? "engedélyezve" : "letiltva") + ".");
            return on && !hasWeatherLocationPermission()
                    ? "Bekapcsolva, de a helyengedélyt a Gateway eszközön kell megadni."
                    : "Időjárás-bemondás " + (on ? "bekapcsolva." : "kikapcsolva.");
        }
        if ("stationIdText".equals(key)) {
            String text = value.trim();
            if (text.length() > STATION_ID_MAX_CHARS) return "A szöveg legfeljebb " + STATION_ID_MAX_CHARS + " karakter lehet.";
            if (text.isEmpty() && hourlyAnnouncementEnabled) return "Bekapcsolt állomásazonosítóhoz a szöveg nem lehet üres.";
            gatewayPrefs.edit().putString(PREF_STATION_ID_TEXT, text).apply();
            logDiagnostic("STATION-ID", "Állomásazonosító szövege távolról módosítva.");
            return "Állomásazonosító szövege mentve.";
        }
        if ("stationIdEnabled".equals(key)) {
            boolean on = "true".equalsIgnoreCase(value) || "1".equals(value);
            String text = getStationAnnouncementText().trim();
            if (on && text.isEmpty()) return "Előbb adj meg állomásazonosító szöveget.";
            boolean wasEnabled = hourlyAnnouncementEnabled;
            hourlyAnnouncementEnabled = on;
            gatewayPrefs.edit().putBoolean(PREF_STATION_ID_ENABLED, on).apply();
            refreshTtsSettingStatusButtons();
            if (on) {
                if (hourlyTts == null) initializeHourlyTts(); else applyHourlyTtsLanguage();
                if (!wasEnabled) scheduleHourlyAnnouncementFromNow("Távoli állomásazonosító engedélyezése");
                if (hostPingActive) {
                    handler.removeCallbacks(hostPingRelease);
                    hostPingActive = false;
                    try { if (hasRadioAdapter()) sendRadioPtt(false, "Host Ping megszakítása TTS bekapcsolásakor"); } catch (Exception ignored) { }
                }
            } else if (!weatherAnnouncementEnabled) {
                handler.removeCallbacks(hourlyAnnouncementDue);
                if (hourlyTts != null) hourlyTts.stop();
                if (hourlyAnnouncementActive) finishHourlyAnnouncement("Távoli TTS-kikapcsolás", false);
                lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
            }
            logDiagnostic("STATION-ID", "Állomásazonosító távolról " + (on ? "bekapcsolva" : "kikapcsolva") + ".");
            return "Óránkénti állomásazonosító " + (on ? "bekapcsolva." : "kikapcsolva.");
        }
        return "Ez a beállítás távolról nem módosítható.";
    }

    private void applyScheduledStandbyState(boolean standby) {
        if (scheduledStandbyActive == standby) return;
        scheduledStandbyActive = standby;
        gatewayPrefs.edit().putBoolean(PREF_GATEWAY_SCHEDULE_STANDBY, standby).apply();
        if (standby) {
            handler.removeCallbacks(releasePlaybackRts);
            handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
            handler.removeCallbacks(releaseVoxHoldTone);
            handler.removeCallbacks(hourlyAnnouncementDue);
            playbackGeneration++;
            scheduledReleaseGeneration = -1L;
            playbackPttActive = false;
            if (zelloPttDown) sendZelloPtt(false);
            stopVoxHoldTone("Időzített Gateway üzemszünet");
            forceRadioReceiveForScheduledStandby();
            gatewayPrefs.edit().putBoolean(PREF_RADIO_TX_ACTIVE, false).apply();
            logDiagnostic("IDŐZÍTŐ", "Időzített üzemszünet aktiválva. A háttérszolgáltatás és a Remote kapcsolat tovább fut.");
        } else {
            lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
            logDiagnostic("IDŐZÍTŐ", "Időzített üzemszünet véget ért; a Gateway újra aktív.");
            if (hourlyAnnouncementEnabled || weatherAnnouncementEnabled)
                scheduleHourlyAnnouncementFromNow("Időzített üzemszünet vége");
        }
        updateButtons();
    }

    private void forceRadioReceiveForScheduledStandby() {
        try {
            if (hasRadioAdapter()) sendRadioPtt(false, "Időzített üzemszünet");
        } catch (Exception e) {
            logDiagnostic("IDŐZÍTŐ-HIBA", "A rádió vételi készenlétbe állítása sikertelen: " + e.getMessage());
        }
        if (papagajModeActive) setPapagajPtt(false);
    }

    private void createRemoteAccessServer() {
        RemoteAccessServer.Bridge bridge = new RemoteAccessServer.Bridge() {
                @Override public String statusJson() {
                    int battery = -1;
                    int batteryTempTenthsC = Integer.MIN_VALUE;
                    int batteryPlugged = 0;
                    int batteryStatus = -1;
                    try {
                        android.content.Context appContext = getApplicationContext();
                        android.content.IntentFilter filter = new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED);
                        android.content.Intent batteryIntent = appContext.registerReceiver(null, filter);
                        if (batteryIntent != null) {
                            int level = batteryIntent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                            int scale = batteryIntent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
                            if (level >= 0 && scale > 0) battery = Math.round(level * 100f / scale);
                            batteryTempTenthsC = batteryIntent.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                            batteryPlugged = batteryIntent.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0);
                            batteryStatus = batteryIntent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                        }
                    } catch (Exception ignored) { }
                    boolean batteryCharging = batteryPlugged != 0
                            || batteryStatus == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                            || batteryStatus == android.os.BatteryManager.BATTERY_STATUS_FULL;
                    boolean usb = port != null && usbConnection != null;
                    String deviceName = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL;
                    String networkTransport = "NINCS HÁLÓZAT";
                    String networkSignalLevel = "unknown";
                    String networkSignalLabel = "Nem elérhető";
                    try {
                        android.net.ConnectivityManager cm = (android.net.ConnectivityManager)getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
                        android.net.Network an = cm == null ? null : cm.getActiveNetwork();
                        android.net.NetworkCapabilities caps = an == null || cm == null ? null : cm.getNetworkCapabilities(an);
                        if (caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) {
                            networkTransport = "WIFI";
                            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                            int rssi = wm == null ? -127 : wm.getConnectionInfo().getRssi();
                            int level = android.net.wifi.WifiManager.calculateSignalLevel(rssi, 5);
                            networkSignalLevel = level >= 3 ? "strong" : (level >= 2 ? "medium" : "weak");
                            networkSignalLabel = level >= 3 ? "Erős" : (level >= 2 ? "Közepes" : "Gyenge");
                        } else if (caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)) {
                            networkTransport = "MOBIL";
                            int dbm = Build.VERSION.SDK_INT >= 29 ? caps.getSignalStrength() : -1;
                            if (dbm > -90) { networkSignalLevel = "strong"; networkSignalLabel = "Erős"; }
                            else if (dbm > -110) { networkSignalLevel = "medium"; networkSignalLabel = "Közepes"; }
                            else if (dbm > -200) { networkSignalLevel = "weak"; networkSignalLabel = "Gyenge"; }
                        } else if (caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)) {
                            networkTransport = "ETHERNET"; networkSignalLevel = "wired"; networkSignalLabel = "Vezetékes";
                        }
                    } catch (Exception ignored) { }
                    String networkLogState = networkTransport + ":" + networkSignalLevel;
                    if (!networkLogState.equals(lastRemoteNetworkSignalLog)) {
                        lastRemoteNetworkSignalLog = networkLogState;
                        logDiagnostic("HÁLÓZAT", "Aktív kapuállomás-hálózat: " + networkTransport + "; jelerősség: " + networkSignalLabel + ".");
                    }
                    boolean bleConnected = bleUartEngine != null && bleUartEngine.isConnected();
                    int bleRssi = bleConnected ? bleUartEngine.getLatestRssi() : -127;
                    String bleSignalLevel = bleRssi == -127 ? "unknown" : (bleRssi >= -65 ? "strong" : (bleRssi >= -85 ? "medium" : "weak"));
                    String bleSignalLabel = "strong".equals(bleSignalLevel) ? "Erős" : ("medium".equals(bleSignalLevel) ? "Közepes" : ("weak".equals(bleSignalLevel) ? "Gyenge" : "Nem elérhető"));
                    String json = "{"
                            + "\"appVersion\":\"" + AppVersion.VERSION_NAME + "\","
                            + "\"uiLanguage\":\"" + remoteJsonEscape(getLanguage()) + "\","
                            + "\"deviceName\":\"" + remoteJsonEscape(deviceName) + "\","
                            + "\"deviceTemperatureC\":" + (batteryTempTenthsC == Integer.MIN_VALUE ? "null" : String.valueOf(batteryTempTenthsC / 10.0)) + " ,"
                            + "\"gatewayServiceRunning\":" + GatewayKeepAliveService.isServiceActive + " ,"
                            + "\"gatewayUptime\":\"" + remoteJsonEscape(GatewayKeepAliveService.getUptimeText()) + "\","
                            + "\"gateway\":\"" + (gatewayShuttingDown ? "stopping" : "running") + "\","
                            + "\"gatewayMode\":\"" + (scheduledStandbyActive ? "IDŐZÍTETT ÜZEMSZÜNET" : (papagajModeActive ? "PAPAGÁJ AKTÍV" : "ZELLO GATEWAY AKTÍV")) + "\","
                            + "\"gatewayScheduledStandby\":" + scheduledStandbyActive + ","
                            + "\"gatewayScheduleEnabled\":" + gatewayPrefs.getBoolean(PREF_GATEWAY_SCHEDULE_ENABLED, false) + ","
                            + "\"usbConnected\":" + usb + ","
                            + "\"bleConnected\":" + bleConnected + ","
                            + "\"bleAdapterName\":\"" + remoteJsonEscape(bleConnected ? activeAdapterName : "") + "\","
                            + "\"bleCts\":" + (bleConnected && bleUartEngine.isCtsAsserted()) + ","
                            + "\"bleRssi\":" + (bleConnected && bleRssi != -127 ? bleRssi : "null") + ","
                            + "\"bleSignalLevel\":\"" + bleSignalLevel + "\","
                            + "\"bleSignalLabel\":\"" + bleSignalLabel + "\","
                            + "\"networkTransport\":\"" + networkTransport + "\","
                            + "\"networkSignalLevel\":\"" + networkSignalLevel + "\","
                            + "\"networkSignalLabel\":\"" + remoteJsonEscape(networkSignalLabel) + "\","

                            + "\"usbUptime\":\"" + remoteJsonEscape(getUptimeText()) + "\","
                            + "\"batteryPercent\":" + battery + ","
                            + "\"batteryPlugged\":" + (batteryPlugged != 0) + ","
                            + "\"batteryCharging\":" + batteryCharging + ","
                            + "\"batteryPlugType\":" + batteryPlugged + ","
                            + "\"batteryStatus\":" + batteryStatus + ","
                            + "\"usbErrors\":" + usbErrorCount + ","
                            + "\"usbConnects\":" + usbConnectCount + ","
                            + "\"usbDisconnects\":" + usbDisconnectCount + ","
                            + "\"zelloMessageIn\":" + zelloMessageInActive + ","
                            + "\"zelloMessageOut\":" + zelloMessageOutActive + ","
                            + "\"weatherEnabled\":" + weatherAnnouncementEnabled + ","
                            + "\"stationIdEnabled\":" + hourlyAnnouncementEnabled + ","
                            + "\"rogerEnabled\":" + rogerEnabled + ","
                            + "\"rogerTone\":" + selectedRogerTone + ","
                            + "\"usbLastEvent\":\"" + remoteJsonEscape(lastUsbEvent) + "\","
                            + "\"uartBackend\":\"" + remoteJsonEscape(activeUartBackend == null ? "Nincs csatlakoztatva" : activeAdapterName) + "\","
                            + "\"usbDevicePath\":\"" + remoteJsonEscape(activeUsbDevice == null ? "" : activeUsbDevice.getDeviceName()) + "\","
                            + "\"ttsActive\":" + hourlyAnnouncementActive + ","
                            + "\"lastTtsEvent\":\"" + remoteJsonEscape(lastRemoteTtsEvent) + "\","
                            + "\"lastTtsEventAt\":" + lastRemoteTtsEventWallMs + ","
                            + "\"lastRadioTxAt\":" + gatewayPrefs.getLong(PREF_LAST_TX_WALL_MS, 0L) + ","
                            + "\"nextAnnouncementAt\":" + ((hourlyAnnouncementEnabled || weatherAnnouncementEnabled) && gatewayPrefs.getLong(PREF_LAST_TX_WALL_MS, 0L) > 0L ? (gatewayPrefs.getLong(PREF_LAST_TX_WALL_MS, 0L) + 3600000L) : 0L) + ","
                            + "\"volumeLevel\":" + getRemoteVolumeLevel()
                            + "}";
                    return json;
                }

                @Override public String settingsJson() { return remoteSettingsJson(); }

                @Override public byte[] customRogerWav() { return readCustomRogerWav(); }

                @Override public String uploadCustomRogerWav(byte[] wav, String fileName) {
                    final String[] result = new String[]{"ERR: A WAV-feltöltés nem indult el."};
                    java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                    handler.post(() -> {
                        try { result[0] = storeCustomRogerWav(wav, fileName); }
                        catch (Exception e) { result[0] = "ERR: " + e.getMessage(); }
                        finally { latch.countDown(); }
                    });
                    try {
                        if (!latch.await(10, java.util.concurrent.TimeUnit.SECONDS))
                            return "ERR: A WAV-feltöltés időtúllépés miatt nem fejeződött be.";
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return "ERR: A WAV-feltöltés megszakadt.";
                    }
                    return result[0];
                }

                @Override public String deleteCustomRogerWav() {
                    final String[] result = new String[]{"ERR: A törlés nem indult el."};
                    java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                    handler.post(() -> {
                        try { result[0] = MainActivity.this.deleteCustomRogerWav(); }
                        finally { latch.countDown(); }
                    });
                    try {
                        if (!latch.await(5, java.util.concurrent.TimeUnit.SECONDS))
                            return "ERR: A törlés időtúllépés miatt nem fejeződött be.";
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return "ERR: A törlés megszakadt.";
                    }
                    return result[0];
                }

                @Override public String updateSetting(String key, String value) {
                    final String[] result = new String[]{"A beállítás feldolgozása folyamatban."};
                    java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                    handler.post(() -> {
                        try { result[0] = applyRemoteSetting(key, value); }
                        catch (Exception e) { result[0] = "Beállítási hiba: " + e.getMessage(); }
                        finally { latch.countDown(); }
                    });
                    try { latch.await(5, java.util.concurrent.TimeUnit.SECONDS); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); return "A beállítás időtúllépés miatt nem fejeződött be."; }
                    return result[0];
                }

                @Override public String language() { return getLanguage(); }

                @Override public String logsText() {
                    try {
                        if (persistentLogger != null) {
                            persistentLogger.flush();
                            return persistentLogger.getRolling24HourLogText();
                        }
                    } catch (Exception e) {
                        return "Naplóolvasási hiba: " + e.getMessage();
                    }
                    return "A napló még nem érhető el.";
                }

                @Override public String logsText14Days() {
                    try {
                        if (persistentLogger != null) {
                            persistentLogger.flush();
                            return persistentLogger.getAllLogText();
                        }
                    } catch (Exception e) {
                        return "Naplóolvasási hiba: " + e.getMessage();
                    }
                    return "A napló még nem érhető el.";
                }

                @Override public String execute(String command) {
                    if ("usb_restart".equals(command)) {
                        handler.post(() -> restartUsbFromRemote());
                        logDiagnostic("REMOTE", "Távoli USB Engine újraindítási parancs érkezett.");
                        return "USB Engine újraindítás elindítva.";
                    }
                    if ("ble_restart".equals(command)) {
                        handler.post(() -> {
                            if (bleUartEngine != null && bleUartEngine.isConnected()) {
                                logDiagnostic("REMOTE", "Távoli BLE-UART újraindítási parancs érkezett.");
                                bleUartEngine.restartConnection();
                            }
                        });
                        return bleUartEngine != null && bleUartEngine.isConnected()
                                ? "BLE-UART újracsatlakozás elindítva." : "Nincs aktív BLE-UART kapcsolat.";
                    }
                    if ("gateway_refresh".equals(command)) {
                        logDiagnostic("REMOTE", "Távoli állapotfrissítési kérés.");
                        return "Állapotfrissítés kész.";
                    }
                    if ("gateway_stop".equals(command)) {
                        logDiagnostic("REMOTE", "Távoli Gateway leállítási parancs érkezett.");
                        handler.postDelayed(() -> stopGatewayAndExit(), 700);
                        return "A Gateway leállítása elindult.";
                    }
                    return "Ismeretlen vagy nem engedélyezett parancs.";
                }


                @Override public void logEvent(String category, String message) {
                    handler.post(() -> logDiagnostic(category, message));
                }
            };
        RemoteAccessService.configure(getApplicationContext(), bridge);
        remoteAccessServer = RemoteAccessService.getServer();
        if (remoteAccessServer == null) {
            // The service creates and owns the server; no Activity-owned accept thread.
        }
    }

    private boolean ensureRemoteAccessServer() {
        // Configure the Activity bridge first, then ask Android to create the
        // foreground service. The service binds the HTTP port only from
        // onStartCommand, after startForeground() has completed.
        createRemoteAccessServer();
        boolean requested = RemoteAccessService.start(getApplicationContext());
        remoteAccessServer = RemoteAccessService.getServer();
        return requested;
    }

    private static String remoteJsonEscape(String value) {
        if (value == null) return "";
        return value.replace("\\\\", "\\\\\\\\").replace("\"", "\\\\\"")
                .replace("\\n", " ").replace("\\r", " ");
    }

    private void restartUsbFromRemote() {
        if (gatewayShuttingDown) return;
        try {
            releaseZelloPttIfNeeded();
            if (hasRadioAdapter()) {
                try { setRtsFromPlayback(false, "Távoli USB újraindítás: rádió vételi készenlét"); }
                catch (Exception ignored) { }
            }
            synchronized (portLock) {
                try { if (port != null) port.close(); } catch (Exception ignored) { }
                port = null;
                try { if (usbConnection != null) usbConnection.close(); } catch (Exception ignored) { }
                usbConnection = null;
            }
            updateButtons();
            handler.postDelayed(this::refreshUsb, 500L);
            logDiagnostic("REMOTE", "USB Engine távoli újraindítása végrehajtva.");
        } catch (Exception e) {
            logDiagnostic("REMOTE-HIBA", "USB újraindítás sikertelen: " + e.getMessage());
        }
    }

    private RemoteAccessServer currentRemoteAccessServer() {
        RemoteAccessServer current = RemoteAccessService.getServer();
        if (current != null) remoteAccessServer = current;
        return remoteAccessServer;
    }

    private boolean isRemoteAccessRunning() {
        RemoteAccessServer current = currentRemoteAccessServer();
        return current != null && current.isRunning();
    }

    private void showRemoteAccessDialog() {
        if (currentRemoteAccessServer() == null) createRemoteAccessServer();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(14), dp(18), dp(12));
        TextView title = new TextView(this);
        title.setText("OG Remote"); title.setTextColor(Color.WHITE); title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD); panel.addView(title);
        TextView description = new TextView(this);
        description.setText("Olvasd be a QR-kódot, vagy másold le a címet. Több eszköz is csatlakozhat egyszerre.");
        description.setTextColor(Color.LTGRAY); description.setTextSize(13);
        description.setPadding(0, dp(6), 0, dp(10)); panel.addView(description);
        TextView state = makeStatusView(""); panel.addView(state);
        TextView address = makeStatusView(""); panel.addView(address);
        android.widget.ImageView qr = new android.widget.ImageView(this);
        qr.setAdjustViewBounds(true); qr.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(190), dp(190));
        qrLp.gravity = Gravity.CENTER_HORIZONTAL; qrLp.topMargin = dp(8); qrLp.bottomMargin = dp(8); panel.addView(qr, qrLp);
        Runnable update = () -> {
            RemoteAccessServer current = currentRemoteAccessServer();
            boolean running = current != null && current.isRunning();
            state.setText("Szolgáltatás: " + (running ? "● AKTÍV" : "● LEÁLLÍTVA"));
            state.setTextColor(running ? Color.rgb(100, 220, 140) : Color.rgb(255, 145, 145));
            String url = current == null ? "" : current.getUrl();
            address.setText("Cím: " + (url.isEmpty() ? "—" : url));
            try {
                if (running && url.contains(".")) {
                    com.google.zxing.common.BitMatrix matrix = new com.google.zxing.qrcode.QRCodeWriter().encode(url, com.google.zxing.BarcodeFormat.QR_CODE, 420, 420);
                    android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(420, 420, android.graphics.Bitmap.Config.ARGB_8888);
                    for (int y = 0; y < 420; y++) for (int x = 0; x < 420; x++) bitmap.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
                    qr.setImageBitmap(bitmap);
                } else qr.setImageDrawable(null);
            } catch (Exception e) { qr.setImageDrawable(null); }
        };
        update.run();
        Button toggle = new Button(this);
        toggle.setText(isRemoteAccessRunning() ? "Távoli hozzáférés leállítása" : "Távoli hozzáférés indítása");
        toggle.setOnClickListener(v -> {
            if (isRemoteAccessRunning()) {
                RemoteAccessService.stop(getApplicationContext()); remoteAccessServer = null;
                gatewayPrefs.edit().putBoolean("remote_access_enabled", false).apply();
            } else {
                boolean started = ensureRemoteAccessServer(); gatewayPrefs.edit().putBoolean("remote_access_enabled", started).apply();
                if (!started) Toast.makeText(this, "A Remote háttérszolgáltatás nem indítható. Ellenőrizd az Android értesítési/előtétszolgáltatás-engedélyeit.", Toast.LENGTH_LONG).show();
            }
            toggle.setEnabled(false);
            toggle.setText("Remote állapotának ellenőrzése…");
            update.run();
            handler.postDelayed(() -> {
                if (remoteAccessDialog == null || !remoteAccessDialog.isShowing()) return;
                boolean active = isRemoteAccessRunning();
                toggle.setText(active ? "Távoli hozzáférés leállítása" : "Távoli hozzáférés indítása");
                toggle.setEnabled(true);
                update.run();
            }, 900L);
            handler.postDelayed(() -> {
                if (remoteAccessDialog == null || !remoteAccessDialog.isShowing()) return;
                boolean active = isRemoteAccessRunning();
                toggle.setText(active ? "Távoli hozzáférés leállítása" : "Távoli hozzáférés indítása");
                toggle.setEnabled(true);
                update.run();
            }, 1800L);
        }); panel.addView(toggle);
        Button copy = new Button(this); copy.setText("Cím másolása");
        copy.setOnClickListener(v -> {
            RemoteAccessServer current = currentRemoteAccessServer();
            if (current == null || !current.isRunning()) { Toast.makeText(this, "A Remote szerver jelenleg nem érhető el.", Toast.LENGTH_LONG).show(); return; }
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (clipboard != null) clipboard.setPrimaryClip(android.content.ClipData.newPlainText("OG Remote", current.getUrl()));
            Toast.makeText(this, "Cím másolva.", Toast.LENGTH_SHORT).show();
        }); panel.addView(copy);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this); scroll.setFillViewport(false); scroll.setClipToPadding(false);
        scroll.addView(panel, new android.widget.ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(scroll).setNegativeButton("Bezárás", null).create();
        remoteAccessDialog = dialog; dialog.setOnDismissListener(d -> { if (remoteAccessDialog == dialog) remoteAccessDialog = null; }); dialog.show();
        if (dialog.getWindow() != null) { dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent); dialog.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92), -2); }
    }

    private void showGatewayScheduleDialog() {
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

    private void showSettingsDialog() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        // Compact layout: keep the complete settings panel visible without scrolling.
        int pad = dp(10);
        panel.setPadding(pad, dp(2), pad, dp(2));

        Button languageButton = new Button(this);
        languageButton.setText(tr("Nyelv") + ": " + getLanguage().toUpperCase(java.util.Locale.ROOT));
        languageButton.setTextColor(Color.WHITE);
        languageButton.setTextSize(13);
        languageButton.setMinHeight(dp(38));
        languageButton.setPadding(dp(8), 0, dp(8), 0);
        languageButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(8, 12, 18)));
        languageButton.setOnClickListener(v -> chooseLanguage());
        panel.addView(languageButton);

        Button remoteAccessButton = new Button(this);
        remoteAccessButton.setText("⌁  " + tr("Távoli hozzáférés"));
        remoteAccessButton.setTextColor(Color.WHITE);
        remoteAccessButton.setTextSize(13);
        remoteAccessButton.setMinHeight(dp(42));
        remoteAccessButton.setPadding(dp(8), 0, dp(8), 0);
        remoteAccessButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(28, 48, 58)));
        remoteAccessButton.setOnClickListener(v -> showRemoteAccessDialog());
        LinearLayout.LayoutParams remoteAccessLp = new LinearLayout.LayoutParams(-1, -2);
        remoteAccessLp.topMargin = dp(3);
        panel.addView(remoteAccessButton, remoteAccessLp);

        stationIdSettingsStatusButton = new Button(this);
        Button stationIdButton = stationIdSettingsStatusButton;
        stationIdButton.setText(tr("Óránkénti állomásazonosító") + (hourlyAnnouncementEnabled ? "  •  " + tr("BE") : "  •  " + tr("KI")));
        stationIdButton.setTextColor(Color.WHITE);
        stationIdButton.setTextSize(13);
        stationIdButton.setMinHeight(dp(38));
        stationIdButton.setPadding(dp(8), 0, dp(8), 0);
        stationIdButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(8, 12, 18)));
        stationIdButton.setOnClickListener(v -> showStationIdSettingsDialog());
        LinearLayout.LayoutParams stationIdButtonLp = new LinearLayout.LayoutParams(-1, -2);
        stationIdButtonLp.topMargin = dp(3);
        panel.addView(stationIdButton, stationIdButtonLp);

        weatherSettingsStatusButton = new Button(this);
        Button weatherButton = weatherSettingsStatusButton;
        boolean weatherEnabled = gatewayPrefs.getBoolean("weather_enabled", false);
        weatherButton.setText(tr("Időjárás-bemondás") + (weatherEnabled ? "  •  " + tr("BE") : "  •  " + tr("KI")));
        weatherButton.setTextColor(Color.WHITE);
        weatherButton.setTextSize(13);
        weatherButton.setMinHeight(dp(38));
        weatherButton.setPadding(dp(8), 0, dp(8), 0);
        weatherButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(8, 12, 18)));
        weatherButton.setOnClickListener(v -> showWeatherSettingsDialog());
        LinearLayout.LayoutParams weatherButtonLp = new LinearLayout.LayoutParams(-1, -2);
        weatherButtonLp.topMargin = dp(3);
        panel.addView(weatherButton, weatherButtonLp);
        Button gatewayScheduleButton = new Button(this);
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

        CheckBox autoStartOnBoot = new CheckBox(this);
        autoStartOnBoot.setText(tr("Automatikus indulás rendszerindításkor"));
        autoStartOnBoot.setTextSize(13);
        autoStartOnBoot.setMinHeight(dp(34));
        autoStartOnBoot.setChecked(gatewayPrefs.getBoolean("auto_start_on_boot", true));
        autoStartOnBoot.setOnCheckedChangeListener((button, checked) ->
                gatewayPrefs.edit().putBoolean("auto_start_on_boot", checked).apply());
        panel.addView(autoStartOnBoot);

        TextView appearanceLabel = new TextView(this);
        appearanceLabel.setText(tr("Megjelenés"));
        appearanceLabel.setTextSize(15);
        appearanceLabel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams appearanceLabelLp = new LinearLayout.LayoutParams(-1, -2);
        appearanceLabelLp.topMargin = dp(5);
        panel.addView(appearanceLabel, appearanceLabelLp);

        RadioGroup appearanceGroup = new RadioGroup(this);
        appearanceGroup.setOrientation(RadioGroup.VERTICAL);
        appearanceGroup.setPadding(0, 0, 0, 0);
        RadioButton modernAppearance = new RadioButton(this);
        modernAppearance.setText(tr("Modern nézet"));
        modernAppearance.setId(ViewGroup.generateViewId());
        RadioButton radioAppearanceOption = new RadioButton(this);
        radioAppearanceOption.setText(tr("Egyszerű nézet"));
        radioAppearanceOption.setId(ViewGroup.generateViewId());
        appearanceGroup.addView(modernAppearance);
        appearanceGroup.addView(radioAppearanceOption);
        boolean radioAppearanceSelected = gatewayPrefs.getBoolean("radio_appearance", false);
        appearanceGroup.check(radioAppearanceSelected ? radioAppearanceOption.getId() : modernAppearance.getId());
        appearanceGroup.setOnCheckedChangeListener((group, checkedId) -> {
            boolean useRadio = checkedId == radioAppearanceOption.getId();
            if (useRadio != gatewayPrefs.getBoolean("radio_appearance", false)) {
                gatewayPrefs.edit().putBoolean("radio_appearance", useRadio).apply();
                setRequestedOrientation(useRadio
                        ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR);
                settingsDialogRebuildPending = true;
            }
        });
        panel.addView(appearanceGroup);

        TextView delayLabel = new TextView(this);
        delayLabel.setText(tr("Rádió PTT elengedési késleltetés"));
        delayLabel.setTextSize(14);
        delayLabel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams delayLabelLp = new LinearLayout.LayoutParams(-1, -2);
        delayLabelLp.topMargin = dp(5);
        panel.addView(delayLabel, delayLabelLp);

        TextView delayValue = new TextView(this);
        delayValue.setTextSize(14);
        delayValue.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        delayValue.setText(rtsReleaseDelayMs + " ms");
        panel.addView(delayValue);

        SeekBar delaySeek = new SeekBar(this);
        delaySeek.setMax((MAX_RTS_RELEASE_DELAY_MS - MIN_RTS_RELEASE_DELAY_MS) / 50);
        delaySeek.setProgress(((int) rtsReleaseDelayMs - MIN_RTS_RELEASE_DELAY_MS) / 50);
        delaySeek.setMinimumHeight(dp(26));
        panel.addView(delaySeek);

        TextView delayScale = new TextView(this);
        delayScale.setText("100 ms                         800 ms                         1500 ms");
        delayScale.setTextSize(10);
        delayScale.setTextColor(Color.rgb(190, 195, 200));
        panel.addView(delayScale);

        delaySeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int value = MIN_RTS_RELEASE_DELAY_MS + progress * 50;
                delayValue.setText(value + " ms");
                if (fromUser) {
                    rtsReleaseDelayMs = value;
                    gatewayPrefs.edit().putInt("rts_release_delay_ms", value).apply();
                    updateSettingsSummary();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });

        TextView rtsLabel = new TextView(this);
        rtsLabel.setText(tr("RTS – rádió adásvezérlés"));
        rtsLabel.setTextSize(14);
        rtsLabel.setTypeface(null, Typeface.BOLD);
        panel.addView(rtsLabel);

        RadioGroup rtsGroup = new RadioGroup(this);
        rtsGroup.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rtsHigh = new RadioButton(this);
        rtsHigh.setText(tr("H – HIGH"));
        rtsHigh.setId(ViewGroup.generateViewId());
        RadioButton rtsLow = new RadioButton(this);
        rtsLow.setText(tr("L – LOW"));
        rtsLow.setId(ViewGroup.generateViewId());
        rtsGroup.addView(rtsHigh);
        rtsGroup.addView(rtsLow);
        rtsGroup.check(rtsActiveLow ? rtsLow.getId() : rtsHigh.getId());
        panel.addView(rtsGroup);

        TextView ctsLabel = new TextView(this);
        ctsLabel.setText(tr("CTS – rádió vételérzékelés"));
        ctsLabel.setTextSize(14);
        ctsLabel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams ctsLabelLp = new LinearLayout.LayoutParams(-1, -2);
        ctsLabelLp.topMargin = dp(2);
        panel.addView(ctsLabel, ctsLabelLp);

        RadioGroup ctsGroup = new RadioGroup(this);
        ctsGroup.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton ctsHigh = new RadioButton(this);
        ctsHigh.setText(tr("H – HIGH"));
        ctsHigh.setId(ViewGroup.generateViewId());
        RadioButton ctsLow = new RadioButton(this);
        ctsLow.setText(tr("L – LOW"));
        ctsLow.setId(ViewGroup.generateViewId());
        ctsGroup.addView(ctsHigh);
        ctsGroup.addView(ctsLow);
        ctsGroup.check(receiveOnHigh ? ctsHigh.getId() : ctsLow.getId());
        panel.addView(ctsGroup);

        TextView volumeLabel = new TextView(this);
        volumeLabel.setText(tr("Média hangerő – kimeneti szint"));
        volumeLabel.setTextSize(14);
        modernAppearance.setTextSize(13);
        radioAppearanceOption.setTextSize(13);
        rtsHigh.setTextSize(13);
        rtsLow.setTextSize(13);
        ctsHigh.setTextSize(13);
        ctsLow.setTextSize(13);
        ctsLow.setMinHeight(dp(30));
        ctsHigh.setMinHeight(dp(30));
        rtsLow.setMinHeight(dp(30));
        rtsHigh.setMinHeight(dp(30));
        radioAppearanceOption.setMinHeight(dp(30));
        modernAppearance.setMinHeight(dp(30));
        volumeLabel.setPadding(0, dp(4), 0, 0);
        panel.addView(volumeLabel);

        int deviceVolumeMax = audioManager != null
                ? audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
        int deviceVolumeCurrent = audioManager != null
                ? audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) : 0;
        final int volumeMax = Math.max(1, deviceVolumeMax);

        TextView volumeValue = new TextView(this);
        int initialLevel = Math.round(deviceVolumeCurrent * 10f / volumeMax);
        volumeValue.setText(tr("Kimeneti hangerő: ") + initialLevel + " / 10");
        volumeValue.setTextSize(14);
        volumeValue.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        panel.addView(volumeValue);

        SeekBar volume = new SeekBar(this);
        volume.setMax(10);
        volume.setProgress(initialLevel);
        volume.setMinimumHeight(dp(26));
        panel.addView(volume);

        LinearLayout volumeScale = new LinearLayout(this);
        volumeScale.setOrientation(LinearLayout.HORIZONTAL);
        for (int level = 0; level <= 10; level++) {
            TextView tick = new TextView(this);
            tick.setText(String.valueOf(level));
            tick.setTextSize(10);
            tick.setGravity(Gravity.CENTER);
            volumeScale.addView(tick, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        panel.addView(volumeScale);

        final boolean[] applying = {false};
        rtsGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (applying[0] || checkedId == -1) return;
            boolean newRtsLow = checkedId == rtsLow.getId();
            if (newRtsLow != rtsActiveLow) {
                rtsActiveLow = newRtsLow;
                gatewayPrefs.edit().putBoolean("rts_active_low", rtsActiveLow).apply();
                if (hasRadioAdapter()) setRtsFromPlayback(playbackPttActive, "RTS polaritás azonnal alkalmazva");
                updateSettingsSummary();
                appendAudioLog("RTS polaritás mentve: " + (rtsActiveLow ? "L – LOW" : "H – HIGH"));
            }
        });

        ctsGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (applying[0] || checkedId == -1) return;
            boolean newCtsHigh = checkedId == ctsHigh.getId();
            if (newCtsHigh != receiveOnHigh) {
                receiveOnHigh = newCtsHigh;
                gatewayPrefs.edit().putBoolean("cts_active_high", receiveOnHigh).apply();
                ctsBaselineSet = false;
                ctsEdgeSeen = false;
                previousCts = null;
                pendingCts = null;
                updateSettingsSummary();
                appendAudioLog("CTS polaritás mentve: " + (receiveOnHigh ? "H – HIGH" : "L – LOW"));
            }
        });

        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                volumeValue.setText(tr("Kimeneti hangerő: ") + progress + " / 10");
                if (fromUser && audioManager != null) {
                    int deviceLevel = Math.round(progress * volumeMax / 10f);
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, deviceLevel, 0);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });

        panel.setBackgroundColor(Color.rgb(10, 13, 16));
        darkenDialogTree(panel);
        AlertDialog settingsDialog = new AlertDialog.Builder(this)
                .setTitle(tr("Beállítások"))
                .setView(panel)
                .setPositiveButton(tr("Bezárás"), null)
                .create();
        mainSettingsDialog = settingsDialog;
        settingsDialog.setOnShowListener(dialog -> styleDialogButtons(settingsDialog));
        settingsDialog.setOnDismissListener(dialog -> {
            if (mainSettingsDialog == settingsDialog) mainSettingsDialog = null;
            if (settingsDialogRebuildPending) {
                settingsDialogRebuildPending = false;
                buildUi();
            }
        });
        settingsDialog.show();
    }


    private void applyPapagajAudioMode(int mode) {
        boolean speechMode = mode == 0;
        gatewayPrefs.edit().putInt(PREF_PAPAGAJ_AUDIO_MODE, speechMode ? 0 : 1)
                .putBoolean(PREF_PAPAGAJ_DSP, speechMode)
                .putBoolean("papagaj_noise_suppression", speechMode)
                .putBoolean("papagaj_playback_speed_enabled", false).apply();
        if (papagajAudioEngine != null) {
            papagajAudioEngine.setSpeechOptimizationEnabled(speechMode);
            papagajAudioEngine.setNoiseSuppressionEnabled(speechMode);
            papagajAudioEngine.setPlaybackSpeed(false, gatewayPrefs.getInt("papagaj_playback_speed_factor", 15) / 10f);
        }
        logDiagnostic("PAPAGAJ-AUDIO", "Üzemmód=" + (speechMode ? "beszédoptimalizált" : "Orfeusz rádióchat / digitális adat"));
    }

    private RadioGroup createPapagajAudioModeSelector(LinearLayout parent) {
        TextView title = new TextView(this);
        title.setText(tr("PAPAGÁJ HANGMÓD"));
        title.setTextColor(Color.rgb(255, 145, 55));
        title.setTextSize(14);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, dp(8), 0, dp(3));
        parent.addView(title);
        RadioGroup modes = new RadioGroup(this);
        modes.setOrientation(RadioGroup.VERTICAL);
        String[] labels = { tr("Beszédoptimalizált mód"), tr("Orfeusz rádióchat mód (Telegram és más digitális rádiós adatátvitel)") };
        int selectedMode = gatewayPrefs.getInt(PREF_PAPAGAJ_AUDIO_MODE, 0);
        for (int i = 0; i < labels.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setText(labels[i]);
            option.setTextColor(Color.WHITE);
            option.setId(ViewGroup.generateViewId());
            option.setTag(i);
            modes.addView(option);
            if (i == selectedMode) modes.check(option.getId());
        }
        parent.addView(modes);
        modes.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton selected = group.findViewById(checkedId);
            if (selected != null && selected.getTag() instanceof Integer) applyPapagajAudioMode((Integer) selected.getTag());
        });
        return modes;
    }
    private void showPapagajAudioSettingsDialog() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(14);
        content.setPadding(pad, dp(4), pad, dp(4));

        createPapagajAudioModeSelector(content);

        TextView voxHeader = new TextView(this);
        voxHeader.setText(tr("VOX BEÁLLÍTÁSOK (CSAK VOX ÜZEMMÓDBAN)"));
        voxHeader.setTextColor(Color.rgb(255, 145, 55));
        voxHeader.setTextSize(13);
        voxHeader.setTypeface(null, Typeface.BOLD);
        voxHeader.setPadding(0, dp(12), 0, dp(2));
        content.addView(voxHeader);

        TextView sensitivityLabel = new TextView(this);
        sensitivityLabel.setTextColor(Color.WHITE);
        int savedThreshold = gatewayPrefs.getInt("papagaj_vox_threshold", 500);
        int sensitivity = Math.max(0, Math.min(10, Math.round((2034 - savedThreshold) / 193.2f)));
        sensitivityLabel.setText(tr("VOX érzékenység") + ": " + sensitivity + "/10");
        content.addView(sensitivityLabel);
        SeekBar sensitivitySeek = new SeekBar(this);
        sensitivitySeek.setMax(9);
        sensitivitySeek.setProgress(sensitivity - 1);
        content.addView(sensitivitySeek);
        sensitivitySeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int level = progress;
                int threshold = 2034 - level * 193;
                sensitivityLabel.setText(tr("VOX érzékenység") + ": " + level + "/10");
                gatewayPrefs.edit().putInt("papagaj_vox_threshold", threshold).apply();
                if (papagajAudioEngine != null) papagajAudioEngine.setVoxThreshold(threshold);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });

        TextView releaseLabel = new TextView(this);
        releaseLabel.setTextColor(Color.WHITE);
        int savedRelease = gatewayPrefs.getInt("papagaj_vox_release_ms", 600);
        releaseLabel.setText(tr("Csendidő / PTT elengedése") + ": " + savedRelease + " ms");
        content.addView(releaseLabel);
        SeekBar releaseSeek = new SeekBar(this);
        releaseSeek.setMax(18);
        releaseSeek.setProgress(Math.max(0, Math.min(18, (savedRelease - 200) / 100)));
        content.addView(releaseSeek);
        releaseSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int delay = 200 + progress * 100;
                releaseLabel.setText(tr("Csendidő / PTT elengedése") + ": " + delay + " ms");
                gatewayPrefs.edit().putInt("papagaj_vox_release_ms", delay).apply();
                if (papagajAudioEngine != null) papagajAudioEngine.setVoxReleaseMs(delay);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        TextView voxHint = new TextView(this);
        voxHint.setText(tr("A mikrofon VOX módban folyamatosan figyel; a csendidő letelte után indul a visszajátszás. USB-s CTS/RTS módban ezek a csúszkák nem módosítják a vezérlést."));
        voxHint.setTextColor(Color.LTGRAY);
        voxHint.setTextSize(11);
        content.addView(voxHint);

        TextView bufferTitle = new TextView(this);
        bufferTitle.setText("Audio puffer mérete (nagyobb = stabilabb, nagyobb késleltetés)");
        bufferTitle.setTextColor(Color.WHITE);
        bufferTitle.setPadding(0, dp(10), 0, dp(3));
        content.addView(bufferTitle);

        RadioGroup bufferGroup = new RadioGroup(this);
        bufferGroup.setOrientation(RadioGroup.HORIZONTAL);
        String[] bufferLabels = {"1×", "2×", "4×"};
        int[] bufferValues = {1, 2, 4};
        int selectedBuffer = gatewayPrefs.getInt("papagaj_audio_buffer_multiplier", 2);
        for (int i = 0; i < bufferValues.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setText(bufferLabels[i]);
            option.setTag(bufferValues[i]);
            option.setTextColor(Color.WHITE);
            option.setId(ViewGroup.generateViewId());
            bufferGroup.addView(option);
            if (bufferValues[i] == selectedBuffer) bufferGroup.check(option.getId());
        }
        content.addView(bufferGroup);

        TextView gainTitle = new TextView(this);
        gainTitle.setText("Visszajátszás kimeneti jelszint");
        gainTitle.setTextColor(Color.WHITE);
        gainTitle.setPadding(0, dp(10), 0, 0);
        content.addView(gainTitle);

        int gainPercent = gatewayPrefs.getInt("papagaj_playback_gain_percent", 100);
        TextView gainValue = new TextView(this);
        gainValue.setText(gainPercent + " %");
        gainValue.setTextColor(Color.WHITE);
        content.addView(gainValue);
        SeekBar gainSeek = new SeekBar(this);
        gainSeek.setMax(20);
        gainSeek.setProgress(Math.max(0, Math.min(20, (gainPercent - 50) / 5)));
        content.addView(gainSeek);
        gainSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                gainValue.setText((50 + progress * 5) + " %");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });

        TextView hint = new TextView(this);
        hint.setText("A DSP és a zajzár azonnal alkalmazható. A puffer méretének módosítása a Papagáj mód következő újraindításakor lép életbe.");
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(12);
        hint.setPadding(0, dp(8), 0, 0);
        content.addView(hint);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Papagáj – hang / diagnosztika")
                .setView(content)
                 .setNegativeButton(tr("Mégse"), null)
                .setPositiveButton(tr("Mentés"), (d, w) -> {
                    int checked = bufferGroup.getCheckedRadioButtonId();
                    int multiplier = selectedBuffer;
                    if (checked != -1) {
                        RadioButton selected = bufferGroup.findViewById(checked);
                        if (selected != null && selected.getTag() instanceof Integer) multiplier = (Integer) selected.getTag();
                    }
                    int newGain = 50 + gainSeek.getProgress() * 5;
                    gatewayPrefs.edit()
                            .putInt("papagaj_audio_buffer_multiplier", multiplier)
                            .putInt("papagaj_playback_gain_percent", newGain)
                            .apply();
                    if (papagajAudioEngine != null) papagajAudioEngine.setPlaybackGain(newGain / 100f);
                    logDiagnostic("PAPAGAJ-AUDIO", "Hangbeállítások mentve: puffer=" + multiplier + "x, kimenet=" + newGain + "%");
                    Toast.makeText(this, "Papagáj hangbeállítások mentve.", Toast.LENGTH_SHORT).show();
                }).create();
        dialog.setOnShowListener(v -> styleDialogButtons(dialog));
        dialog.show();
    }

    private void logDiagnostic(String category, String message) {
        if (category != null && (category.startsWith("TTS") || category.startsWith("STATION-ID") || category.startsWith("WEATHER"))) {
            lastRemoteTtsEventWallMs = System.currentTimeMillis();
            lastRemoteTtsEvent = message == null ? category : message;
        }
        String stamp = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS",
                java.util.Locale.getDefault()).format(new java.util.Date());
        synchronized (diagnosticLog) {
            diagnosticLog.add(0, stamp + " [" + category + "] " + message);
            diagnosticLogEpochs.add(0, System.currentTimeMillis());
            pruneDiagnosticLogLocked();
        }
        if (persistentLogger != null) persistentLogger.log(category, message);
    }

    private void startFtdiUptime() {
        if (ftdiConnectedSinceElapsed == 0L) {
            ftdiConnectedSinceElapsed = android.os.SystemClock.elapsedRealtime();
            updateUptimeDisplay();
        }
    }

    private void stopFtdiUptime() {
        if (ftdiConnectedSinceElapsed != 0L) {
            ftdiAccumulatedUptimeMs += Math.max(0L,
                    android.os.SystemClock.elapsedRealtime() - ftdiConnectedSinceElapsed);
            ftdiConnectedSinceElapsed = 0L;
            updateUptimeDisplay();
        }
    }

    private void updateUptimeDisplay() {
        if (uptimeView != null) uptimeView.setText(tr("USB-adapter üzemidő: ") + getUptimeText());
    }

    private String getUptimeText() {
        long elapsed = ftdiAccumulatedUptimeMs;
        if (ftdiConnectedSinceElapsed != 0L) {
            elapsed += Math.max(0L, android.os.SystemClock.elapsedRealtime() - ftdiConnectedSinceElapsed);
        }
        long seconds = elapsed / 1000L;
        long days = seconds / 86400L;
        long hours = (seconds % 86400L) / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secs = seconds % 60L;
        return days + " nap " + hours + " óra " + minutes + " perc " + secs + " mp";
    }

    private void showZelloVoxSetupDialog() {
        final String instructions =
                tr("1. A telefon Ne zavarjanak (DND) módját KAPCSOLD KI.") + "\n"
                + tr("A Zello DND módban nem játssza le a jelzőhangokat, csak a szöveges értesítést. A VOX Starter hangnak hallhatóan le kell játszódnia.") + "\n\n"
                + tr("2. A Zello alkalmazásban állítsd be a VOX Starter hangot: Beállítások → Értesítések → Bejövő üzenet. A hangfájlt előtte töltsd le az Orfeusz Gateway VOX beállításainál.") + "\n\n"
                + tr("3. A csengőhang hangerejét állítsd maximumra. A megerősítés után megnyitom a telefon csengőhang-hangerő paneljét. A VOX Starter ezen a hangcsatornán szólal meg.") + "\n\n"
                + tr("4. Az értesítések hangját NÉMÍTSD EL, hogy más alkalmazások értesítései ne indítsanak véletlenül rádióadást. A Zello bejövő üzenethez kiválasztott VOX Starter hang maradjon beállítva.") + "\n\n"
                + tr("5. A Zello VOX bekapcsolása előtt az Orfeusz Gateway felületén indítsd el az adásfenntartó jel tesztjét. Állítsd be a hangerőt úgy, hogy a rádió saját VOX-a stabilan nyitva maradjon. Csak a sikeres teszt után kapcsold be a Zello VOX-ot. Ezután ellenőrizd a Zello VOX érzékenységét, aktiválási idejét és elengedési idejét. A rádió saját VOX funkciója is legyen bekapcsolva.")
                + "\n\n" + tr("6. A teljes beállítási útmutató a távoli felügyeleti felületen is bármikor elérhető: Beállítások → VOX → Zello VOX – beállítási segédlet.");

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        int pad = dp(18);
        scroll.setPadding(pad, dp(8), pad, dp(8));
        scroll.setFillViewport(false);
        TextView message = new TextView(this);
        message.setText(instructions);
        message.setTextColor(Color.rgb(230, 237, 245));
        message.setTextSize(15);
        message.setLineSpacing(dp(3), 1.0f);
        scroll.addView(message, new android.widget.ScrollView.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setLayoutParams(new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(420)));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("⚠ FIGYELEM! – ZELLO VOX BEÁLLÍTÁS"))
                .setView(scroll)
                .setCancelable(false)
                .setNegativeButton(tr("Mégse"), (d, w) -> {
                    voxToggleDialogInProgress = true;
                    voxHoldEnabledCheck.setChecked(false);
                    voxToggleDialogInProgress = false;
                })
                .setPositiveButton(tr("Értettem, bekapcsolás"), (d, w) -> {
                    applyVoxHoldSetting(true);
                    handler.postDelayed(() -> {
                        if (audioManager != null) {
                            audioManager.adjustStreamVolume(AudioManager.STREAM_RING,
                                    AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
                        }
                    }, 350L);
                })
                .create();
        dialog.setOnShowListener(d -> {
            styleDialogButtons(dialog);
            android.widget.Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setEnabled(false);
            scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
                if (!scroll.canScrollVertically(1)) ok.setEnabled(true);
            });
            scroll.post(() -> {
                if (!scroll.canScrollVertically(1)) ok.setEnabled(true);
            });
            if (dialog.getWindow() != null) {
                dialog.getWindow().setLayout(
                        Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(560)),
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        dialog.show();
    }


    private boolean isDndActive() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || Build.VERSION.SDK_INT < 23) return false;
            return nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
        } catch (Exception e) {
            logDiagnostic("DND", "DND-állapot nem kérdezhető le: " + e.getMessage());
            return false;
        }
    }

    private static final String PREF_DND_WARNING_ACKNOWLEDGED = "dnd_startup_warning_acknowledged";

    private void showDndStartupWarningIfNeeded() {
        // Az emlékeztetőt a felhasználó csak egyszer fogadja el; a beállítás
        // Activity-újralétrehozás (pl. képernyőforgatás) és újraindítás után is megmarad.
        if (gatewayPrefs.getBoolean(PREF_DND_WARNING_ACKNOWLEDGED, false)) {
            handler.postDelayed(() -> showPermissionGuideIfNeeded(), 500L);
            return;
        }
        handler.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (gatewayPrefs.getBoolean(PREF_DND_WARNING_ACKNOWLEDGED, false)) return;
            boolean dndActive = isDndActive();
            String message = (dndActive
                    ? tr("A készüléken már aktív a Ne zavarjanak üzemmód.")
                    : tr("Váltsd át az eszközt Ne zavarjanak üzemmódra a gyorsbeállításokban."))
                    + "\n\n" + tr("A Zello beállításait is ellenőrizd:")
                    + "\n" + tr("Beállítások → Viselkedés → „Állítsd a Zellót foglaltra, ha a telefon némítva (kikapcsolva)”")
                    + "\n\n" + tr("Ez az opció legyen KIKAPCSOLVA, hogy a Zello Ne zavarjanak módban is elérhető maradjon.");
            AlertDialog d = new AlertDialog.Builder(this)
                    .setTitle(tr("ORFEUSZ – INDÍTÁSI EMLÉKEZTETŐ"))
                    .setMessage(message)
                    .setPositiveButton(tr("ÉRTETTEM"), (dialog, which) ->
                            { gatewayPrefs.edit().putBoolean(PREF_DND_WARNING_ACKNOWLEDGED, true).apply(); handler.postDelayed(() -> showPermissionGuideIfNeeded(), 500L); })
                    .create();
            d.setOnShowListener(dialog -> styleDialogButtons(d));
            d.show();
            logDiagnostic("DND", "Indítási emlékeztető megjelenítve; DND=" + (dndActive ? "AKTÍV" : "INAKTÍV"));
        }, 700L);
    }

    private void darkenDialogTree(android.view.View view) {
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(Color.rgb(230, 237, 245));
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) darkenDialogTree(group.getChildAt(i));
        }
    }

    private void styleDialogButtons(AlertDialog dialog) {
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(Color.rgb(10, 13, 16)));
        int[] ids = { android.app.AlertDialog.BUTTON_POSITIVE,
                android.app.AlertDialog.BUTTON_NEGATIVE, android.app.AlertDialog.BUTTON_NEUTRAL };
        for (int id : ids) {
            android.widget.Button b = dialog.getButton(id);
            if (b != null) b.setTextColor(Color.rgb(255, 145, 45));
        }
    }

    private String buildDiagnosticReport() {
        StringBuilder out = new StringBuilder();
        out.append("ORFEUSZ GATEWAY – DIAGNOSZTIKAI ESEMÉNYNAPLÓ\n");
        out.append("Verzió: ").append(AppVersion.VERSION_NAME)
                .append(" (versionCode ").append(AppVersion.VERSION_CODE).append(")\n");
        out.append("Munkamenet-azonosító: ").append(persistentLogger == null ? "N/A" : persistentLogger.getSessionId()).append("\n");
        out.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        out.append("Készülék gyártója: ").append(Build.MANUFACTURER).append("\n");
        out.append("Készülék márkája: ").append(Build.BRAND).append("\n");
        out.append("Készülék típusa: ").append(Build.MODEL).append("\n");
        out.append("Eszközmodell: ").append(Build.DEVICE).append("\n");
        out.append("Hardver: ").append(Build.HARDWARE).append("\n");
        out.append("Android build: ").append(Build.DISPLAY).append(" / ").append(Build.ID).append("\n");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            out.append("Android biztonsági javítás: ").append(Build.VERSION.SECURITY_PATCH).append("\n");
        }
        out.append("Rendszer nyelve: ").append(java.util.Locale.getDefault().toLanguageTag()).append("\n");
        out.append("Időzóna: ").append(java.util.TimeZone.getDefault().getID()).append("\n");
        out.append("Export időpontja: ").append(new java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date())).append("\n");
        out.append(tr("USB-adapter üzemidő: ")).append(getUptimeText()).append("\n");
        out.append("USB-soros kapcsolat: ").append(port != null && usbConnection != null ? "CSATLAKOZTATVA" : "NINCS KAPCSOLAT").append("\n");
        android.hardware.usb.UsbDevice reportDevice = activeUsbDevice;
        if (reportDevice != null) {
            out.append("USB-adapter: ").append(activeAdapterName).append("\n");
            out.append("USB VID:PID: ").append(String.format(java.util.Locale.US, "%04X:%04X",
                    reportDevice.getVendorId(), reportDevice.getProductId())).append("\n");
            out.append("USB eszköz: ").append(reportDevice.getDeviceName()).append("\n");
        } else {
            out.append("USB-adapter: ").append(activeAdapterName).append("\n");
            out.append("USB VID:PID: nincs aktív USB-kapcsolat\n");
        }
        out.append("USB csatlakozások: ").append(usbConnectCount)
                .append(" | leválasztások: ").append(usbDisconnectCount)
                .append(" | kommunikációs hibák: ").append(usbErrorCount).append("\n");
        out.append("CTS-szintváltások: ").append(changeCount)
                .append(" | CTS aktív szint: ").append(receiveOnHigh ? "HIGH" : "LOW").append("\n");
        out.append("RTS aktív szint: ").append(rtsActiveLow ? "LOW" : "HIGH")
                .append(" | aktuális elektromos szint: ").append(bit(rts)).append("\n");
        out.append("RTS adásba kapcsolások: ").append(rtsTxCount)
                .append(" | készenléti kapcsolások: ").append(rtsStandbyCount).append("\n");
        out.append("Zello playback indulások: ").append(playbackStartCount)
                .append(" | végek: ").append(playbackEndCount).append("\n");
        out.append("Zello PTT logikai állapot: ").append(zelloPttDown ? "LENYOMVA" : "FELOLDVA").append("\n");
        out.append("Zello MESSAGE_STATE: ").append(zelloMessageStateSeen ? "észlelve" : "nem észlelve").append("\n");
        out.append("Zello üzenet iránya: ").append(zelloMessageOutActive ? "OUT" : (zelloMessageInActive ? "IN" : "IDLE")).append("\n");
        out.append("Zello partner: ").append(zelloContactName.isEmpty() ? "nincs adat" : zelloContactName).append("\n");
        out.append("Zello Echo állapot: ").append(zelloEchoMessageActive ? "AKTÍV (engedélyezett)" : "nem aktív").append("\n");
        out.append("Óránkénti állomásazonosító: ").append(hourlyAnnouncementEnabled ? "BE" : "KI")
                .append(" | TTS: Android alapértelmezett hang")
                .append(" | TTS kész: ").append(hourlyTtsReady ? "IGEN" : "NEM")
                .append(" | bemondás aktív: ").append(hourlyAnnouncementActive ? "IGEN" : "NEM").append("\n");
        out.append("Életjel-ping: ").append((hourlyAnnouncementEnabled || weatherAnnouncementEnabled) ? "LETILTVA az automatikus TTS miatt" : "ENGEDÉLYEZVE").append("\n");
        out.append("DND aktív: ").append(isDndActive() ? "IGEN" : "NEM").append("\n");
        out.append("Utolsó USB esemény: ").append(lastUsbEvent).append("\n");
        out.append("Utolsó RTS esemény: ").append(lastRtsEvent).append("\n");
        out.append("Utolsó Zello hang esemény: ").append(lastPlaybackEvent).append("\n");
        out.append("\n--- ESEMÉNYNAPLÓ (legújabb elöl) ---\n");
        synchronized (diagnosticLog) {
            for (String line : diagnosticLog) out.append(line).append("\n");
        }
        if (persistentLogger != null) {
            out.append("\n--- TARTÓS NAPLÓFÁJLOK ---\n");
            for (java.io.File file : persistentLogger.getLogFiles()) out.append(file.getName()).append(" ( ").append(file.length()).append(" byte )\n");
        }
        return out.toString();
    }

    private void showDiagnosticsDialog() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        panel.setPadding(pad, pad, pad, pad);
        panel.setBackgroundColor(Color.rgb(10, 13, 16));

        TextView summary = new TextView(this);
        summary.setTextColor(Color.rgb(220, 230, 240));
        summary.setTextSize(11);
        summary.setLineSpacing(0f, 0.92f);
        summary.setText("USB: " + getUptimeText() + "  |  " + (port != null && usbConnection != null ? "KAPCSOLAT" : "NINCS KAPCSOLAT")
                + "\nUSB: " + usbConnectCount + " csatl. / " + usbDisconnectCount + " lev. / " + usbErrorCount + " hiba"
                + "  |  CTS: " + changeCount
                + "\nRTS: " + rtsTxCount + " adás / " + rtsStandbyCount + " készenlét"
                + "  |  Zello: " + playbackStartCount + " indulás / " + playbackEndCount + " vég"
                + "\nDND: " + (isDndActive() ? "AKTÍV" : "INAKTÍV"));
        summary.setPadding(0, 0, 0, dp(8));
        panel.addView(summary);

        TextView logTitle = new TextView(this);
        logTitle.setText(tr("ESEMÉNYNAPLÓ"));
        logTitle.setTextColor(Color.rgb(255, 145, 45));
        logTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        logTitle.setTextSize(13);
        panel.addView(logTitle);

        TextView logView = new TextView(this);
        logView.setTextColor(Color.rgb(220, 225, 230));
        logView.setTextSize(10);
        synchronized (diagnosticLog) {
            pruneDiagnosticLogLocked();
            StringBuilder text = new StringBuilder();
            int limit = Math.min(5, diagnosticLog.size());
            for (int i = 0; i < limit; i++) text.append(diagnosticLog.get(i)).append("\n");
            logView.setText(text.length() == 0 ? tr("Még nincs naplózott esemény.") : text.toString().trim());
        }
        logView.setMaxLines(5);
        logView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        logView.setPadding(dp(9), dp(6), dp(9), dp(6));
        logView.setBackgroundColor(Color.rgb(18, 23, 28));
        panel.addView(logView, new LinearLayout.LayoutParams(-1, dp(82)));

        TextView hint = new TextView(this);
        hint.setText(tr("Válaszd ki, milyen időszak naplóját szeretnéd elmenteni."));
        hint.setTextColor(Color.rgb(255, 226, 170));
        hint.setTextSize(12);
        hint.setPadding(0, dp(8), 0, dp(8));
        panel.addView(hint);

        LinearLayout todayRow = new LinearLayout(this);
        todayRow.setOrientation(LinearLayout.HORIZONTAL);
        addDiagnosticActionButton(todayRow, tr("UTOLSÓ 24 ÓRA (TXT)") + "\n" + tr("Gördülő 24 óra eseményei"),
                () -> startLogExport(), 1f);
        panel.addView(todayRow, new LinearLayout.LayoutParams(-1, dp(64)));

        LinearLayout archiveRow = new LinearLayout(this);
        archiveRow.setOrientation(LinearLayout.HORIZONTAL);
        addDiagnosticActionButton(archiveRow, tr("14 NAPOS NAPLÓ (ZIP)") + "\n" + tr("Az elmúlt 14 nap naplói egy csomagban"),
                () -> startLogZipExport(), 1f);
        LinearLayout.LayoutParams archiveLp = new LinearLayout.LayoutParams(-1, dp(64));
        archiveLp.topMargin = dp(7);
        panel.addView(archiveRow, archiveLp);

        LinearLayout emailRow = new LinearLayout(this);
        emailRow.setOrientation(LinearLayout.HORIZONTAL);
        addDiagnosticActionButton(emailRow, "E-MAIL", () -> sendDiagnosticEmail(), 1f);
        LinearLayout.LayoutParams emailLp = new LinearLayout.LayoutParams(-1, dp(52));
        emailLp.topMargin = dp(7);
        panel.addView(emailRow, emailLp);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Diagnosztika és eseménynapló"))
                .setView(panel)
                .setNegativeButton(tr("Bezárás"), null)
                .create();
        dialog.setOnShowListener(d -> {
            styleDialogButtons(dialog);
            if (dialog.getWindow() != null) dialog.getWindow().setLayout(
                    Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(560)), -2);
        });
        dialog.show();
    }

    private void addDiagnosticActionButton(LinearLayout row, String label, Runnable action, float weight) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setTextSize(12);
        button.setGravity(Gravity.CENTER);
        button.setAllCaps(false);
        button.setPadding(dp(8), dp(5), dp(8), dp(5));
        button.setMinHeight(dp(48));
        button.setBackground(roundedPanel(Color.rgb(24, 28, 32), Color.rgb(255, 145, 45), 9));
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, weight);
        lp.setMargins(dp(3), dp(2), dp(3), dp(2));
        row.addView(button, lp);
    }

    private String buildDiagnosticEmailBody() throws java.io.IOException {
        StringBuilder body = new StringBuilder(buildDiagnosticReport());
        body.append("\n\n========== TELJES MEGŐRZÖTT NAPLÓ (14 NAP) ==========\n");
        if (persistentLogger == null) {
            body.append("A tartós diagnosztikai napló nem érhető el.\n");
            return body.toString();
        }
        for (java.io.File file : persistentLogger.getLogFiles()) {
            body.append("\n--- ").append(file.getName()).append(" ---\n");
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream(file),
                            java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line).append('\n');
            }
        }
        return body.toString();
    }

    private void sendDiagnosticEmail() {
        try {
            if (persistentLogger != null) persistentLogger.flush();
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",
                    java.util.Locale.US).format(new java.util.Date());
            String adapter = activeAdapterName == null || activeAdapterName.trim().isEmpty()
                    ? "USB-nincs" : activeAdapterName;
            String subject = "Orfeusz Gateway | " + AppVersion.VERSION_NAME + " | "
                    + adapter + " | " + stamp;
            String body = buildDiagnosticEmailBody();

            // Gmail and several other mail clients ignore EXTRA_SUBJECT/EXTRA_TEXT
            // on ACTION_SENDTO. Put all fields directly into the mailto URI instead.
            // Uri.encode preserves UTF-8 text while escaping spaces, line breaks and
            // reserved URI characters in the subject and diagnostic body.
            String mailto = "mailto:orfeuszgateway@boxfi.uk"
                    + "?subject=" + Uri.encode(subject)
                    + "&body=" + Uri.encode(body);
            Intent email = new Intent(Intent.ACTION_SENDTO);
            email.setData(Uri.parse(mailto));
            startActivity(email);
        } catch (Exception e) {
            Toast.makeText(this, tr("E-mail előkészítési hiba: ") + e.getMessage(),
                    Toast.LENGTH_LONG).show();
            logDiagnostic("HIBA", "Diagnosztikai e-mail előkészítési hiba: " + e.getMessage());
        }
    }

    private void startLogZipExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, "Orfeusz_Gateway_diagnosztika_"
                + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
                .format(new java.util.Date()) + ".zip");
        try { startActivityForResult(intent, REQUEST_EXPORT_LOG_ZIP); }
        catch (Exception e) { Toast.makeText(this, tr("A ZIP exportálása nem indítható: ") + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void startLogExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "Orfeusz_Gateway_diagnosztika_"
                + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
                .format(new java.util.Date()) + ".txt");
        try {
            startActivityForResult(intent, REQUEST_EXPORT_LOG);
        } catch (Exception e) {
            Toast.makeText(this, tr("A napló exportálása nem indítható: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            logDiagnostic("HIBA", "Napló export indítási hiba: " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMPORT_CUSTOM_ROGER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            java.io.File target = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
            java.io.File temp = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE + ".tmp");
            String originalFileName = getDisplayNameFromUri(data.getData());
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
                gatewayPrefs.edit().putInt("roger_tone", 5)
                        .putString("custom_roger_name", originalFileName).apply();
                Toast.makeText(this, tr("Saját Roger WAV importálva."), Toast.LENGTH_LONG).show();
                logDiagnostic("ROGER", "Saját WAV importálva, méret: " + total + " bájt.");
            } catch (Exception e) {
                temp.delete();
                Toast.makeText(this, tr("WAV importálási hiba: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                logDiagnostic("ROGER", "Saját WAV importálási hiba: " + e.getMessage());
            }
        }
        if (requestCode == REQUEST_EXPORT_LOG_ZIP && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try (java.io.OutputStream raw = getContentResolver().openOutputStream(data.getData());
                 java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(raw)) {
                if (raw == null) throw new java.io.IOException("Nem nyitható meg a kiválasztott fájl.");
                if (persistentLogger != null) persistentLogger.flush();
                zip.putNextEntry(new java.util.zip.ZipEntry("diagnostic-report.txt"));
                zip.write(buildDiagnosticReport().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                zip.closeEntry();
                if (persistentLogger != null) {
                    byte[] buffer = new byte[8192];
                    for (java.io.File file : persistentLogger.getLogFiles()) {
                        zip.putNextEntry(new java.util.zip.ZipEntry("logs/" + file.getName()));
                        try (java.io.InputStream in = new java.io.FileInputStream(file)) {
                            int count; while ((count = in.read(buffer)) != -1) zip.write(buffer, 0, count);
                        }
                        zip.closeEntry();
                    }
                }
                zip.finish();
                Toast.makeText(this, tr("Diagnosztikai ZIP sikeresen mentve."), Toast.LENGTH_LONG).show();
                logDiagnostic("INFO", "Diagnosztikai ZIP exportálva.");
            } catch (Exception e) {
                Toast.makeText(this, tr("ZIP mentési hiba: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                logDiagnostic("HIBA", "ZIP export hiba: " + e.getMessage());
            }
        }
        if (requestCode == REQUEST_EXPORT_LOG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try (java.io.OutputStream os = getContentResolver().openOutputStream(data.getData())) {
                if (os == null) throw new java.io.IOException("Nem nyitható meg a kiválasztott fájl.");
                if (persistentLogger != null) persistentLogger.flush();
                String rollingLog = persistentLogger == null
                        ? "A diagnosztikai napló nem érhető el.\n"
                        : persistentLogger.getRolling24HourLogText();
                os.write(rollingLog.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                os.flush();
                Toast.makeText(this, tr("Diagnosztikai TXT sikeresen mentve."), Toast.LENGTH_LONG).show();
                logDiagnostic("INFO", "Diagnosztikai TXT exportálva.");
            } catch (Exception e) {
                Toast.makeText(this, tr("Naplómentési hiba: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                logDiagnostic("HIBA", "Naplómentési hiba: " + e.getMessage());
            }
        }
    }

    private LinearLayout.LayoutParams actionButtonLayout(int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54));
        lp.topMargin = dp(topMarginDp);
        return lp;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable roundedPanel(int color, int strokeColor, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(1), strokeColor);
        return shape;
    }

    private void styleOutlinedActionButton(Button button) {
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(18), 0, dp(18), 0);
        button.setMinHeight(dp(54));
        button.setStateListAnimator(null);
        GradientDrawable shape = roundedPanel(Color.rgb(24, 28, 32), Color.rgb(255, 112, 0), 22);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(Color.rgb(90, 55, 25)), shape, null));
    }

    private void setStatusPanelBackground(TextView view, int color, int strokeColor) {
        if (view != null) view.setBackground(roundedPanel(color, strokeColor, 16));
    }

    private void styleActionButton(Button button, int backgroundColor, int rippleColor) {
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
        button.setPadding(dp(18), 0, dp(18), 0);
        button.setMinHeight(dp(54));
        button.setStateListAnimator(null);
        button.setElevation(dp(2));
        int endColor = backgroundColor == Color.rgb(255, 112, 0)
                ? Color.rgb(224, 78, 0) : backgroundColor;
        int strokeColor = backgroundColor == Color.rgb(133, 48, 54)
                ? Color.rgb(220, 82, 88)
                : (backgroundColor == Color.rgb(24, 105, 55)
                    ? Color.rgb(83, 205, 125) : Color.rgb(255, 145, 45));
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { backgroundColor, endColor });
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(1), strokeColor);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, null));
    }

    private void updateSettingsSummary() {
        if (settingsSummary != null) {
            settingsSummary.setText(tr("PTT elengedési késleltetés: ") + rtsReleaseDelayMs + " ms");
        }
    }

    private TextView makeStatusView(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(Color.WHITE);
        v.setTextSize(14);
        v.setPadding(dp(10), dp(7), dp(10), dp(7));
        v.setBackground(roundedPanel(Color.rgb(25, 29, 33), Color.rgb(55, 60, 64), 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(2);
        v.setLayoutParams(lp);
        return v;
    }

    private void applyMainIndicatorStyle(TextView view) {
        if (view == null) return;
        view.setTextSize(11);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setSingleLine(false);
        view.setMaxLines(2);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        view.setPadding(dp(2), dp(2), dp(2), dp(2));
        view.setTextColor(Color.rgb(100, 220, 140));
        setStatusPanelBackground(view, Color.rgb(23, 62, 36), Color.rgb(91, 174, 88));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(42));
        lp.bottomMargin = dp(2);
        view.setLayoutParams(lp);
    }

    private TextView sectionLabel(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(Color.rgb(255, 132, 28));
        v.setTextSize(12);
        v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setPadding(dp(2), dp(13), dp(2), dp(6));
        return v;
    }

    private void installAudioDiagnostics() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT < 26) {
            // AudioPlaybackCallback was introduced in API 26. Keep Android 6/7
            // fully usable for USB, CTS->Zello and manual RTS; do not resolve
            // API-26 framework classes on older releases.
            appendAudioLog("Automatikus Zello-lejátszásfigyelés ezen az Android-verzión nem támogatott; a kézi RTS-vezérlés elérhető.");
            return;
        }
        try {
            playbackMonitor = new PlaybackMonitorApi26();
            playbackMonitor.start(audioManager, handler,
                    count -> handler.post(() -> handlePlaybackConfigurationCount(count)), getApplicationInfo().uid);
        } catch (Exception e) {
            playbackMonitor = null;
            appendAudioLog("Playback callback nem elérhető: " + e.getMessage());
        }
    }

    // A Zello-lejátszás figyeléséhez elegendő az AudioManager callback.
    // Nem kérünk MediaProjection engedélyt, és nem rögzítünk hangot.
    private void startPlaybackMonitoring() {
        if (audioManager == null) {
            updateAudioDiag("Az Android AudioManager szolgáltatása nem érhető el.");
            return;
        }
        playbackMonitoringEnabled = true;
        activePlaybackConfigurations = 0;
        updateZelloConnectionStatus(zelloConnectionStatusView);
        if (Build.VERSION.SDK_INT >= 26 && playbackMonitor != null) {
            try {
                handlePlaybackConfigurationCount(playbackMonitor.getCurrentRelevantCount());
            } catch (Exception e) {
                appendAudioLog("Kezdeti lejátszási állapot lekérdezése nem sikerült: " + e.getMessage());
            }
        }
        updateAudioDiag("Rendszerlejátszás-figyelés aktív.\n"
                + "Indíts Zello-adást egy másik eszközről.");
        appendAudioLog("Rendszerlejátszás-figyelés elindult (AudioManager callback).");
    }

    private void stopPlaybackCapture() {
        playbackMonitoringEnabled = false;
        updateZelloConnectionStatus(zelloConnectionStatusView);
        handler.removeCallbacks(releasePlaybackRts);
        handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
        playbackGeneration++;
        scheduledReleaseGeneration = -1L;
        activePlaybackConfigurations = 0;
        playbackPttActive = false;
        setRtsFromPlayback(false, "Hangfigyelés leállítva; rádió vételi készenlét");
        updateAudioDiag("Hangfigyelés leállítva. Az automatikus RTS-vezérlés leállt; a rádió készenlétbe állítva.");
        appendAudioLog("Rendszerlejátszás-figyelés leállítva.");
    }

    /**
     * Echo MESSAGE_STATE arrives ahead of the actual audio callback on tested Zello.
     * Pre-key RTS after radio RX has ended so the first Echo audio is not clipped.
     * A short watchdog releases RTS if the expected playback callback never arrives.
     */
    private void prepareEchoRadioTransmit(String reason) {
        if (!playbackMonitoringEnabled || !zelloEchoMessageActive || zelloMessageOutActive || !hasRadioAdapter()) return;
        if (zelloPttDown || receiveDetected) {
            logDiagnostic("ECHO-PTT", "Echo előkulcsolás elhalasztva: a rádió RX/Zello PTT még aktív.");
            return;
        }
        if (!playbackPttActive) {
            handler.removeCallbacks(releasePlaybackRts);
            playbackGeneration++;
            scheduledReleaseGeneration = -1L;
            playbackPttActive = true;
            setRtsFromPlayback(true, reason + "; rádió adás előkulcsolva");
            logDiagnostic("ECHO-PTT", "Echo előkulcsolás: RTS aktiválva a hang indulása előtt.");
        }
        // Do not arm the pre-key timeout once playback has already been observed.
        // AudioPlaybackCallback cancels this timeout when the Echo audio starts.
        if (activePlaybackConfigurations == 0) {
            schedulePlaybackRtsRelease(600L, "Echo előkulcsolás – hangindítási biztonsági időkorlát");
        }
    }

    private void handlePlaybackConfigurationCount(int count) {
        if (!playbackMonitoringEnabled) return;
        if (weatherTtsSpeaking && count > 0) {
            stopWeatherTtsForExternalActivity("külső Android/Zello hanglejátszás");
        }
        // Papagaj owns its PTT/Roger sequence. Ignore its own AudioTrack events
        // so the independent Zello monitor cannot trigger a duplicate Roger.
        if (papagajModeActive) return;
        if (scheduledStandbyActive) {
            activePlaybackConfigurations = count;
            return;
        }
        if (hourlyAnnouncementActive) {
            int previousCount = activePlaybackConfigurations;
            activePlaybackConfigurations = count;
            updateZelloConnectionStatus(zelloConnectionStatusView);
            if (count > 0) {
                logDiagnostic("TTS-RETESZ", "Külső Android/Zello hanglejátszás indult az automatikus TTS alatt; a bemondás megszakad.");
                abortHourlyAnnouncementForExternalActivity("külső Android/Zello hanglejátszás");
            } else if (previousCount > 0) {
                logDiagnostic("TTS-RETESZ", "A külső hanglejátszás megszűnt az automatikus TTS alatt.");
            }
            return;
        }
        if (rogerTonePlaying) {
            activePlaybackConfigurations = count;
            return;
        }
        int previousCount = activePlaybackConfigurations;
        activePlaybackConfigurations = count;
        updateZelloConnectionStatus(zelloConnectionStatusView);

        // The radio-to-Zello path has priority. When Zello PTT is already down
        // because CTS detected radio reception, playback callbacks must not
        // key the local radio; this prevents the CTS/RTS feedback loop.
        if (zelloPttDown) {
            if (isVoxHoldEnabled()) {
                handler.removeCallbacks(releaseVoxHoldTone);
                stopVoxHoldTone("Zello saját PTT / MESSAGE_OUT retesz");
            }
            handler.removeCallbacks(releasePlaybackRts);
            if (playbackPttActive) {
                playbackPttActive = false;
                setRtsFromPlayback(false, "PTT-reteszelés: Zello PTT adás aktív; rádió vételi készenlét kényszerítve");
            }
            updateAudioDiag("Aktív lejátszási konfigurációk: " + count
                    + "\nPTT-reteszelés: Zello PTT aktív, automatikus RTS tiltva.");
            return;
        }

        // Do not mistake Zello's own outbound transmission playback/monitoring
        // for a new remote message. Echo is MESSAGE_IN and is deliberately allowed.
        if (zelloMessageOutActive) {
            if (isVoxHoldEnabled()) {
                handler.removeCallbacks(releaseVoxHoldTone);
                stopVoxHoldTone("Zello MESSAGE_OUT");
            }
            handler.removeCallbacks(releasePlaybackRts);
            playbackGeneration++;
            scheduledReleaseGeneration = -1L;
            if (playbackPttActive) {
                playbackPttActive = false;
                if (!isVoxHoldEnabled())
                    setRtsFromPlayback(false, "Zello MESSAGE_OUT aktív; helyi RTS reteszelve");
            }
            if (!zelloPlaybackSuppressedByMessageOut) {
                zelloPlaybackSuppressedByMessageOut = true;
                logDiagnostic("ZELLO-STATE", "AudioPlaybackCallback figyelmen kívül hagyva: Zello MESSAGE_OUT aktív.");
            }
            updateAudioDiag("Zello saját kimenő üzenete aktív.\nHelyi RTS reteszelve.\nEcho IN visszajátszás nincs letiltva.");
            return;
        }
        zelloPlaybackSuppressedByMessageOut = false;

        if (isVoxHoldEnabled() && !papagajModeActive) {
            // Normal Zello VOX: only Zello MESSAGE_IN may key the pilot.
            // Ignore global Android playback callbacks (notifications, etc.).
            activePlaybackConfigurations = count;
            updateAudioDiag("Normál Zello VOX mód: pilotvezérlés kizárólag Zello MESSAGE_IN alapján.\\n"
                    + "Android-hanglejátszás figyelmen kívül hagyva; aktív konfigurációk: " + count);
            return;
        }

        updateAudioDiag("Aktív lejátszási konfigurációk: " + count
                + "\nAutomatikus RTS: " + (playbackPttActive
                        ? (rtsActiveLow ? "LOW – RÁDIÓ ADÁS" : "HIGH – RÁDIÓ ADÁS")
                        : (rtsActiveLow ? "HIGH – KÉSZENLÉT" : "LOW – KÉSZENLÉT"))
                + "\nPTT elengedési késleltetés: " + rtsReleaseDelayMs + " ms");

        if (count > 0) {
            // Invalidate any pending release before processing this active playback state.
            playbackGeneration++;
            scheduledReleaseGeneration = -1L;
            if (previousCount == 0) {
                rogerTriggeredForPlayback = false;
                playbackStartCount++;
                lastPlaybackEvent = "Zello-hanglejátszás indult";
                logDiagnostic("ZELLO", lastPlaybackEvent);
            }
            handler.removeCallbacks(releasePlaybackRts);
            handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
            if (!playbackPttActive) {
                playbackPttActive = true;
                setRtsFromPlayback(true, "Zello-lejátszás indult; rádió adás");
            }
        } else if (previousCount > 0 && playbackPttActive) {
            playbackEndCount++;
            lastPlaybackEvent = "Android-hanglejátszás véget ért";
            logDiagnostic("ZELLO", lastPlaybackEvent);
            handler.removeCallbacks(releasePlaybackRts);
            if (zelloMessageInActive) {
                logDiagnostic("ROGER", "Roger kihagyva: a Zello MESSAGE_IN még aktív.");
            } else if (!rogerTriggeredForPlayback) {
                schedulePlaybackRtsRelease(rtsReleaseDelayMs, "Android playback vége; Roger nélkül");
            } else if (!rogerTonePlaying) {
                schedulePlaybackRtsRelease(rtsReleaseDelayMs, "Android playback vége");
            }
        }
    }

    // Parameter means logical radio TX state, not the electrical RTS level.
    private boolean hasUsbRadioConnection() {
        return port != null && usbConnection != null && activeUartBackend != null;
    }

    private boolean isBleRadioActive() {
        return radioAdapterController != null
                ? radioAdapterController.isBleActive()
                : bleUartEngine != null && bleUartEngine.isConnected();
    }

    private boolean hasRadioAdapter() {
        return radioAdapterController != null
                ? radioAdapterController.hasConnectedAdapter()
                : hasUsbRadioConnection() || isBleRadioActive();
    }

    /** Single PTT dispatch point: BLE takes priority, otherwise the untouched USB engine is used. */
    private boolean sendRadioPtt(boolean transmit, String reason) throws Exception {
        if (radioAdapterController == null) throw new IllegalStateException("A rádióadapter-vezérlő nem inicializált.");
        boolean synchronous = radioAdapterController.setPtt(transmit, rtsActiveLow);
        if (synchronous) {
            rts = transmit ? !rtsActiveLow : rtsActiveLow;
        } else {
            // The BLE engine tracks both queued and confirmed RTS states;
            // this survives Activity recreation and keeps rapid toggles ordered.
            logDiagnostic("BLE-RTS", "CH914x PTT-parancs GATT-nyugtára vár: "
                    + (transmit ? "TX" : "RX") + "; " + reason);
        }
        return synchronous;
    }

    private void setRtsFromPlayback(boolean radioTx, String reason) {
        if (radioTx && zelloMessageInStartedElapsed > 0L) {
            long elapsed = Math.max(0L, SystemClock.elapsedRealtime() - zelloMessageInStartedElapsed);
            logDiagnostic("IDŐZÍTÉS", "Zello MESSAGE_IN → RTS-aktiválási kérés: " + elapsed + " ms; " + reason);
            zelloMessageInStartedElapsed = 0L;
        }
        if (radioTx && scheduledStandbyActive) {
            logDiagnostic("IDŐZÍTŐ", "Adás tiltva: a Gateway időzített üzemszünetben van.");
            return;
        }
        // VOX mode delegates radio keying to the radio's own VOX circuit.
        // The hold tone is mixed as a separate STREAM_MUSIC track.
        if (isVoxHoldEnabled()) {
            markRadioTxActivity(reason + " (VOX mód; USB-UART PTT kihagyva)", radioTx);
            if (radioTx) startVoxHoldTone(reason);
            else stopVoxHoldTone(reason);
            return;
        }
        // Every real RTS transition resets the idle timer; the maintenance pulse
        // bypasses this method so it never postpones itself accidentally.
        markRadioTxActivity(reason, radioTx);
        if (!hasRadioAdapter()) {
            appendAudioLog(reason + " – nincs csatlakoztatott USB- vagy BLE-UART adapter, RTS-parancs nem küldhető.");
            return;
        }
        try {
            long started = SystemClock.elapsedRealtime();
            boolean synchronous = sendRadioPtt(radioTx, reason);
            long elapsed = Math.max(0L, SystemClock.elapsedRealtime() - started);
            logDiagnostic("RTS-PARANCS", "Aktív adapter=" + (isBleRadioActive() ? "BLE-UART" : "USB-UART")
                    + "; PTT=" + (radioTx ? "TX" : "RX") + "; parancsidő=" + elapsed + " ms; " + reason);
            if (synchronous) {
                updateButtons();
                appendRtsEvent();
            }
            appendAudioLog(reason);
        } catch (Exception e) {
            setStatus("Automatikus RTS hiba: " + e.getMessage());
            appendAudioLog("Automatikus RTS hiba: " + e.getMessage());
        }
    }


    private String[] getMissingBlePermissions() {
        java.util.ArrayList<String> missing = new java.util.ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)
                missing.add(Manifest.permission.BLUETOOTH_SCAN);
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                missing.add(Manifest.permission.BLUETOOTH_CONNECT);
        } else if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        return missing.toArray(new String[0]);
    }

    private boolean hasBleRuntimePermissions() {
        return getMissingBlePermissions().length == 0;
    }

    private boolean canRequestBlePermissions(String[] missing) {
        if (missing.length == 0) return true;
        if (!gatewayPrefs.getBoolean("ble_permission_requested", false)) return true;
        for (String permission : missing) {
            if (shouldShowRequestPermissionRationale(permission)) return true;
        }
        return false;
    }

    private void requestBlePermissions(boolean resumeScan, boolean fromGuide) {
        String[] missing = getMissingBlePermissions();
        if (missing.length == 0) {
            if (fromGuide) showPermissionGuideStep(4);
            else if (resumeScan) startBleUartScan();
            return;
        }
        if (!canRequestBlePermissions(missing)) {
            if (fromGuide) permissionGuideResumeStep = 4;
            if (resumeScan) bleScanPendingAfterSettings = true;
            new AlertDialog.Builder(this).setTitle(tr("Bluetooth engedély"))
                    .setMessage(tr("A Bluetooth-engedély korábban elutasításra került. Az Orfeusz Gateway alkalmazásbeállításaiban engedélyezd a Bluetooth-hozzáférést."))
                    .setPositiveButton(tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> openAppDetailsSettings())
                    .setNegativeButton(tr("KÉSŐBB"), null).show();
            return;
        }
        bleScanPendingAfterPermission = resumeScan;
        blePermissionRequestedFromGuide = fromGuide;
        gatewayPrefs.edit().putBoolean("ble_permission_requested", true).apply();
        requestPermissions(missing, REQUEST_BLE_PERMISSIONS);
    }

    private void startBleUartScan() {
        if (bleUartEngine == null) return;
        bleFoundDevices.clear();
        bleUartEngine.startScan();
        if (!bleUartEngine.isScanning()) return;
        final long generation = ++bleScanGeneration;
        new AlertDialog.Builder(this).setTitle("CH914x BLE-UART keresése")
                .setMessage("Keresés folyamatban. A megtalált adapterek a keresés után választhatók ki.")
                .setPositiveButton("Eszközlista", (d, w) -> {
                    ++bleScanGeneration;
                    bleUartEngine.stopScan();
                    showFoundBleDevices();
                })
                .setNeutralButton("Keresés leállítása", (d, w) -> {
                    ++bleScanGeneration;
                    bleUartEngine.stopScan();
                })
                .setNegativeButton("Mégse", (d, w) -> {
                    ++bleScanGeneration;
                    bleUartEngine.stopScan();
                }).show();
        handler.postDelayed(() -> {
            if (generation == bleScanGeneration && bleUartEngine != null && bleUartEngine.isScanning()) {
                bleUartEngine.stopScan();
                showFoundBleDevices();
            }
        }, 7000L);
    }

    private void showBleUartPicker() {
        if (bleUartEngine == null) return;
        if (bleUartEngine.isConnected()) {
            new AlertDialog.Builder(this).setTitle("BLE-UART")
                    .setMessage("CH914x adapter csatlakoztatva.")
                    .setPositiveButton("Leválasztás", (d, w) -> {
                        gatewayPrefs.edit().putBoolean("ble_auto_reconnect_enabled", false).apply();
                        handler.removeCallbacks(bleReconnectWatchdog);
                        pendingBootBleAddress = "";
                        bleUartEngine.disconnect();
                    })
                    .setNegativeButton("Bezárás", null).show();
            return;
        }
        requestBlePermissions(true, false);
    }

    private void showFoundBleDevices() {
        if (isFinishing() || bleFoundDevices.isEmpty()) {
            Toast.makeText(this, "Nem található CH914x BLE-UART adapter.", Toast.LENGTH_LONG).show();
            return;
        }
        java.util.ArrayList<BluetoothDevice> devices = new java.util.ArrayList<>(bleFoundDevices.values());
        String[] labels = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            BluetoothDevice device = devices.get(i);
            String name = "CH914x";
            try { if (device.getName() != null) name = device.getName(); } catch (SecurityException ignored) { }
            labels[i] = name + "  •  " + device.getAddress();
        }
        new AlertDialog.Builder(this).setTitle("BLE-UART adapter kiválasztása")
                .setItems(labels, (dialog, which) -> {
                    BluetoothDevice selected = devices.get(which);
                    try {
                        gatewayPrefs.edit()
                                .putString("ble_last_device_address", selected.getAddress())
                                .putBoolean("ble_auto_reconnect_enabled", true)
                                .apply();
                    } catch (SecurityException ignored) { }
                    bleUartEngine.connect(selected);
                })
                .setNegativeButton("Mégse", null).show();
    }

    private void updateRogerBadge() {
        if (rogerBadge == null) return;
        rogerBadge.setText(rogerEnabled ? tr("ROGER BE") : tr("ROGER KI"));
        rogerBadge.setTextColor(rogerEnabled ? Color.rgb(150, 255, 170) : Color.rgb(255, 145, 145));
        rogerBadge.setBackground(adapterBadgeBackground(
                rogerEnabled ? Color.rgb(24, 66, 40) : Color.rgb(67, 25, 28),
                rogerEnabled ? Color.rgb(55, 165, 95) : Color.rgb(190, 65, 65), dp(10), dp(1)));
    }

    private void updateRadioToZelloConfirmBadge() {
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
            radios[i].setText(getRogerToneDisplayName(i));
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
                            + getRogerToneDisplayName(radioToZelloConfirmTone));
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

    private void showRogerDialog() {
        if (!(isUartModeActive() || papagajModeActive)) return;
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(12), dp(18), dp(8));
        CheckBox enabled = new CheckBox(this);
        enabled.setText(tr("ROGER BE"));
        enabled.setTextColor(Color.WHITE);
        enabled.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{Color.rgb(65, 190, 105), Color.rgb(180, 180, 180)}));
        enabled.setChecked(rogerEnabled);
        panel.addView(enabled);
        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(RadioGroup.VERTICAL);
        RadioButton[] radios = new RadioButton[ROGER_TONE_NAMES.length];
        for (int i = 0; i < radios.length; i++) {
            radios[i] = new RadioButton(this);
            radios[i].setText(tr(getRogerToneDisplayName(i)));
            radios[i].setTextColor(Color.WHITE);
            radios[i].setId(1000 + i);
            radios[i].setButtonTintList(ColorStateList.valueOf(Color.rgb(255, 130, 35)));
            final int previewToneIndex = i;
            radios[i].setOnClickListener(v -> playRogerTonePreview(previewToneIndex));
            choices.addView(radios[i]);
        }
        radios[Math.min(selectedRogerTone, radios.length - 1)].setChecked(true);
        panel.addView(choices);
        TextView customInfo = new TextView(this);
        java.io.File customRogerFile = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
        customInfo.setText(customRogerFile.isFile()
                ? "Saját WAV: " + getCustomRogerWavName() + " · " + tr("A telefon eredeti fájlja törölhető.")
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
            if (custom.exists() && !custom.delete()) {
                Toast.makeText(this, tr("A saját WAV nem törölhető."), Toast.LENGTH_LONG).show();
                return;
            }
            if (selectedRogerTone == 5) selectedRogerTone = 1;
            if (radioToZelloConfirmTone == 5) radioToZelloConfirmTone = 1;
            gatewayPrefs.edit().remove("custom_roger_name")
                    .putInt("roger_tone", selectedRogerTone)
                    .putInt("radio_to_zello_confirm_tone", radioToZelloConfirmTone).apply();
            radios[5].setChecked(false);
            radios[selectedRogerTone].setChecked(true);
            customInfo.setText(tr("Saját hanghoz válaszd a Saját WAV lehetőséget, majd importálj egy fájlt."));
            updateRogerBadge();
            Toast.makeText(this, tr("Saját Roger hang törölve."), Toast.LENGTH_SHORT).show();
        });
        panel.addView(removeCustom);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Roger hangjelzés"))
                .setView(panel)
                .setPositiveButton(tr("Mentés"), (d, w) -> {
                    rogerEnabled = enabled.isChecked();
                    for (int i = 0; i < radios.length; i++) if (radios[i].isChecked()) selectedRogerTone = i;
                    gatewayPrefs.edit().putBoolean("roger_enabled", rogerEnabled)
                            .putInt("roger_tone", selectedRogerTone).apply();
                    updateRogerBadge();
                    logDiagnostic("ROGER", "Roger " + (rogerEnabled ? "BE" : "KI") + "; hang: " + getRogerToneDisplayName(selectedRogerTone));
                })
                .setNegativeButton(tr("Mégse"), null).create();
        dialog.setOnShowListener(d -> styleDialogButtons(dialog));
        dialog.show();
    }

    private void startCustomRogerImport() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("audio/*");
        pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/wav", "audio/x-wav", "audio/wave"});
        try { startActivityForResult(pick, REQUEST_IMPORT_CUSTOM_ROGER); }
        catch (Exception e) {
            Toast.makeText(this, tr("A fájlválasztó nem indítható: ") + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static final int ROGER_SAMPLE_RATE = 44100;

    // A csomagolt, eredeti SEL5/ZVEI-1 WAV mintát játsszuk le; nincs többé szintetikus hanggenerálás.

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

    private short[] loadRogerPcm(int toneIndex) throws java.io.IOException {
        final String[] files = {
                "roger/01_Emelkedo.wav", "roger/02_Lepegeto.wav",
                "roger/03_Felfuto.wav", "roger/04_Lefuto.wav",
                "roger/05_Digitalis.wav"
        };
        if (toneIndex == 5) {
            java.io.File custom = new java.io.File(getFilesDir(), CUSTOM_ROGER_FILE);
            try (java.io.InputStream in = new java.io.FileInputStream(custom);
                 java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) != -1) out.write(b, 0, n);
                return decodeWavToRogerPcm(out.toByteArray());
            }
        }
        String file = files[Math.max(0, Math.min(files.length - 1, toneIndex))];
        try (java.io.InputStream input = getAssets().open(file);
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            byte[] wav = output.toByteArray();
            if (wav.length < 44 || wav[0] != 'R' || wav[1] != 'I' || wav[2] != 'F' || wav[3] != 'F'
                    || wav[8] != 'W' || wav[9] != 'A' || wav[10] != 'V' || wav[11] != 'E') {
                throw new java.io.IOException("Érvénytelen Roger WAV: " + file);
            }
            int channels = (wav[22] & 0xff) | ((wav[23] & 0xff) << 8);
            int sampleRate = (wav[24] & 0xff) | ((wav[25] & 0xff) << 8)
                    | ((wav[26] & 0xff) << 16) | ((wav[27] & 0xff) << 24);
            int bits = (wav[34] & 0xff) | ((wav[35] & 0xff) << 8);
            if (channels != 1 || sampleRate != ROGER_SAMPLE_RATE || bits != 16) {
                throw new java.io.IOException("Nem támogatott Roger WAV formátum: " + file);
            }
            int dataOffset = 44;
            int dataLength = wav.length - dataOffset;
            if (dataLength <= 0 || (dataLength & 1) != 0) throw new java.io.IOException("Üres vagy hibás WAV-adat: " + file);
            short[] pcm = new short[dataLength / 2];
            for (int i = 0; i < pcm.length; i++) {
                pcm[i] = (short) ((wav[dataOffset + i * 2] & 0xff) | (wav[dataOffset + i * 2 + 1] << 8));
            }
            return pcm;
        }
    }

    // Selection preview only: it must not key RTS or alter the active Roger cycle.
    private void playRogerTonePreview(int toneIndex) {
        final short[] pcm;
        try {
            pcm = loadRogerPcm(toneIndex);
        } catch (Exception e) {
            logDiagnostic("ROGER", "Roger előhallgatás betöltési hiba: " + e.getMessage());
            return;
        }
        new Thread(() -> {
            AudioTrack track = null;
            try {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                AudioFormat format = new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                int min = AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(Math.max(min, pcm.length * 2)).build();
                track.write(pcm, 0, pcm.length);
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.setVolume(1.0f);
                track.play();
                Thread.sleep(pcm.length * 1000L / ROGER_SAMPLE_RATE + 50L);
            } catch (Exception e) {
                logDiagnostic("ROGER", "Roger előhallgatási hiba: " + e.getMessage());
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) {}
                    try { track.release(); } catch (Exception ignored) {}
                }
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
            }
        }, "OG-Roger-Preview").start();
    }

    private void playRogerToneThenRelease() {
        if (rogerTonePlaying) return;
        rogerTonePlaying = true;
        final short[] pcm;
        try { pcm = loadRogerPcm(selectedRogerTone); }
        catch (Exception e) {
            rogerTonePlaying = false;
            logDiagnostic("ROGER", "Roger WAV betöltési hiba: " + e.getMessage());
            handler.post(() -> schedulePlaybackRtsRelease(rtsReleaseDelayMs, "Roger WAV betöltési hiba"));
            return;
        }
        new Thread(() -> {
            AudioTrack track = null;
            try {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                AudioFormat format = new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                int min = AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(Math.max(min, pcm.length * 2)).build();
                track.write(pcm, 0, pcm.length);
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.setVolume(1.0f);
                track.play();
                long durationMs = pcm.length * 1000L / ROGER_SAMPLE_RATE;
                Thread.sleep(durationMs + 35L);
            } catch (Exception e) {
                logDiagnostic("ROGER", "Roger hang lejátszási hiba: " + e.getMessage());
            } finally {
                if (track != null) { try { track.stop(); } catch (Exception ignored) {} try { track.release(); } catch (Exception ignored) {} }
                handler.post(() -> {
                    rogerTonePlaying = false;
                    if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
                    appendAudioLog("Roger hang lejátszása befejeződött; RTS elengedése " + rtsReleaseDelayMs + " ms múlva.");
                    schedulePlaybackRtsRelease(rtsReleaseDelayMs, "Roger hang lejátszása befejeződött");
                });
            }
        }, "OG-Roger-Beep").start();
        appendAudioLog("Roger hang indítása: " + getRogerToneDisplayName(selectedRogerTone));
    }

    private void updateAudioDiag(String message) {
        if (audioDiagStatus != null) audioDiagStatus.setText(message);
    }

    private void appendAudioLog(String message) {
        logDiagnostic("AUDIO", message);
        if (eventLog == null) return;
        String stamp = new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(new java.util.Date());
        eventLog.setText(stamp + "  AUDIO: " + message + "\n" + eventLog.getText());
    }

    private GradientDrawable adapterBadgeBackground(int fill, int stroke, int radius, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fill);
        drawable.setCornerRadius(radius);
        drawable.setStroke(strokeWidth, stroke);
        return drawable;
    }

    private boolean isSupportedRadioAdapter(android.hardware.usb.UsbDevice device) {
        if (device == null) return false;
        return usbUartEngine.findBackend(device.getVendorId(), device.getProductId()) != null;
    }

    private void updateAdapterBadge(String label, boolean supported) {
        if (adapterBadge == null) return;
        adapterBadge.setText(label);
        if (adapterNameView != null) adapterNameView.setText(activeAdapterName);
        adapterBadge.setTextColor(supported ? Color.rgb(150, 255, 170) : Color.rgb(255, 145, 145));
        adapterBadge.setBackground(adapterBadgeBackground(
                supported ? Color.rgb(20, 65, 35) : Color.rgb(67, 25, 28),
                supported ? Color.rgb(55, 170, 85) : Color.rgb(190, 65, 65),
                dp(10), dp(1)));
    }

    private void updateAdapterBadgeFromUsbList() {
        if (adapterBadge == null) return;
        if (isBleRadioActive()) {
            updateAdapterBadge(activeAdapterName, true);
            return;
        }
        if (hasUsbRadioConnection()) {
            activeAdapterName = activeUartBackend.getProfile().getDisplayName();
            updateAdapterBadge(activeAdapterName, true);
            return;
        }
        if (usbManager == null) {
            updateAdapterBadge("NINCS ADAPTER", false);
            return;
        }
        java.util.Collection<android.hardware.usb.UsbDevice> devices = usbManager.getDeviceList().values();
        if (devices.isEmpty()) {
            updateAdapterBadge("NINCS ADAPTER", false);
            return;
        }
        for (android.hardware.usb.UsbDevice device : devices) {
            if (isSupportedRadioAdapter(device)) {
                String name = adapterNameFor(device);
                updateAdapterBadge(name, true);
                return;
            }
        }
        android.hardware.usb.UsbDevice device = devices.iterator().next();
        updateAdapterBadge("NEM TÁMOGATOTT", false);
    }

    private String adapterNameFor(android.hardware.usb.UsbDevice device) {
        UsbUartAdapterBackend backend = usbUartEngine.findBackend(device.getVendorId(), device.getProductId());
        return backend == null ? "ISMERETLEN" : backend.getProfile().getDisplayName();
    }

    private void refreshUsb() {
        java.util.List<UsbSerialDriver> drivers =
                UsbSerialProber.getDefaultProber().findAllDrivers(usbManager);
        if (port != null && usbConnection != null) return;
        if (SystemClock.elapsedRealtime() < usbPermissionRetryAfterElapsed) return;
        if (isBleRadioActive()) {
            UsbSerialDriver detectedUsb = usbUartEngine.findSupportedDriver(drivers);
            if (detectedUsb != null) {
                String detectedName = adapterNameFor(detectedUsb.getDevice());
                String detectedEvent = detectedName + " USB-adapter felismerve; megnyitása a BLE-kapcsolat aktív idejére elhalasztva.";
                if (!detectedEvent.equals(lastUsbEvent)) {
                    lastUsbEvent = detectedEvent;
                    logDiagnostic("USB-FELISMERÉS", detectedEvent);
                }
            }
            updateAdapterBadge(activeAdapterName, true);
            updateButtons();
            return;
        }
        if (drivers.isEmpty()) {
            updateAdapterBadgeFromUsbList();
            if (isBleRadioActive()) { updateButtons(); return; }
            setStatus(tr("NINCS KAPCSOLAT"));
            logDiagnostic("USB", "Nem található támogatott USB-soros eszköz.");
            enableButtons(false);
            updateButtons();
            return;
        }
        UsbSerialDriver driver = usbUartEngine.findSupportedDriver(drivers);
        if (driver == null) {
            updateAdapterBadgeFromUsbList();
            if (isBleRadioActive()) { updateButtons(); return; }
            setStatus(tr("NINCS KAPCSOLAT"));
            logDiagnostic("USB", "Nem található támogatott USB-UART adapter (FTDI, WCH CH34x, Silicon Labs CP210x vagy Prolific PL2303 profil). Talált soros eszközök: " + drivers.size());
            enableButtons(false);
            updateButtons();
            return;
        }
        if (!usbManager.hasPermission(driver.getDevice())) {
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= 0x02000000; // FLAG_MUTABLE
            // Android 14 blocks mutable PendingIntents wrapping implicit intents.
            // The USB manager still supplies the permission result extras.
            Intent permissionIntent = new Intent(ACTION_USB_PERMISSION);
            permissionIntent.setPackage(getPackageName());
            PendingIntent pi = PendingIntent.getBroadcast(this, 0, permissionIntent, flags);
            usbPermissionPending = true;
            usbManager.requestPermission(driver.getDevice(), pi);
            setStatus(tr("NINCS KAPCSOLAT"));
            logDiagnostic("USB", "USB-engedélykérés: " + driver.getDevice().getDeviceName());
            updateButtons();
            return;
        }
        openDriver(driver);
    }

    private void handleFtdiDetached() {
        stopFtdiUptime();
        usbDisconnectCount++;
        boolean bleRemainsActive = isBleRadioActive();
        String detachedName = activeUsbDevice != null
                ? adapterNameFor(activeUsbDevice) : "USB-UART";
        lastUsbEvent = detachedName + " leválasztva";
        logDiagnostic("USB", lastUsbEvent);
        usbPermissionPending = false;
        stopCtsPolling();
        synchronized (portLock) {
            try { if (port != null) port.close(); } catch (Exception ignored) {}
            port = null;
            activeUartBackend = null;
            activeUsbDevice = null;
            try { if (usbConnection != null) usbConnection.close(); } catch (Exception ignored) {}
            usbConnection = null;
        }

        // A USB detach must not cancel an active BLE radio session or its PTT state.
        if (bleRemainsActive) {
            updateAdapterBadge(activeAdapterName, true);
            setStatus("BLE-UART csatlakoztatva");
            updateButtons();
            logDiagnostic("BLE-UART", "A USB-adapter levált, de az aktív BLE-UART kapcsolat változatlanul működik.");
            return;
        }

        receiveDetected = false;
        releaseZelloPttIfNeeded();
        handler.removeCallbacks(releasePlaybackRts);
        playbackMonitoringEnabled = true;
        playbackPttActive = false;
        activePlaybackConfigurations = 0;
        rts = rtsActiveLow;
        enableButtons(false);
        updateButtons();
        setStatus(tr("NINCS KAPCSOLAT"));
        logDiagnostic("USB", "USB-UART adapter leválasztva – automatikus újracsatlakozásra várakozás.");
        if (isVoxHoldEnabled() && !papagajModeActive) {
            setZelloVoxForegroundService(true);
        } else {
            stopService(new Intent(this, GatewayKeepAliveService.class));
        }
    }

    private void requestUsbRecovery(String reason) {
        long now = SystemClock.elapsedRealtime();
        if (gatewayShuttingDown || usbRecoveryRunning || now - lastUsbRecoveryElapsed < USB_RECOVERY_COOLDOWN_MS) return;
        usbRecoveryRunning = true;
        lastUsbRecoveryElapsed = now;
        handler.post(() -> {
            logDiagnostic("USB-RECOVERY", "Automatikus USB Engine-helyreállítás indul: " + reason);
            stopCtsPolling();
            receiveDetected = false;
            releaseZelloPttIfNeeded();
            handler.removeCallbacks(releasePlaybackRts);
            playbackGeneration++;
            scheduledReleaseGeneration = -1L;
            playbackPttActive = false;
            hostPingActive = false;
            handler.removeCallbacks(hostPingRelease);
            synchronized (portLock) {
                try {
                    if (port != null && activeUartBackend != null)
                        usbUartEngine.setPtt(activeUartBackend, port, false, rtsActiveLow);
                } catch (Exception ignored) { }
                try { if (port != null) port.close(); } catch (Exception ignored) { }
                port = null;
                activeUartBackend = null;
                try { if (usbConnection != null) usbConnection.close(); } catch (Exception ignored) { }
                usbConnection = null;
            }
            activeUsbDevice = null;
            enableButtons(false);
            setStatus(tr("NINCS KAPCSOLAT"));
            handler.postDelayed(() -> {
                try {
                    if (usbManager != null && !usbManager.getDeviceList().isEmpty()) refreshUsb();
                    else logDiagnostic("USB-RECOVERY", "Az Android USB Host nem lát csatlakoztatott eszközt; alkalmazásból nem kényszeríthető újra az USB-enumeráció.");
                } finally {
                    usbRecoveryRunning = false;
                }
            }, 700L);
        });
    }

    private void speakWithGlobalDelay(TextToSpeech engine, String text, String utteranceId) {
        if (engine == null || text == null || text.trim().isEmpty()) return;
        final int delay = GLOBAL_TTS_DELAY_MS;
        handler.postDelayed(() -> {
            if (engine != hourlyTts && engine != weatherTts) return;
            if (HOURLY_ANNOUNCEMENT_UTTERANCE.equals(utteranceId) && !hourlyAnnouncementActive) return;
            if (WEATHER_TTS_UTTERANCE.equals(utteranceId) && isRadioOrZelloBusyForAnnouncement()) {
                logDiagnostic("WEATHER-TTS-RETESZ", "Időjárás-felolvasás elhalasztva: a rádió/Zello csatorna foglalt.");
                handler.postDelayed(() -> speakWithGlobalDelay(engine, text, utteranceId), 1000L);
                return;
            }
            logDiagnostic("TTS-TRACE", "speak() hívás előtt; engine=" + describeTtsEngine(engine)
                    + "; utteranceId=" + utteranceId + "; szöveghossz=" + text.length()
                    + "; queue=QUEUE_FLUSH; thread=" + Thread.currentThread().getName());
            if (WEATHER_TTS_UTTERANCE.equals(utteranceId)) weatherTtsSpeaking = true;
            int result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
            if (result == TextToSpeech.ERROR && WEATHER_TTS_UTTERANCE.equals(utteranceId)) weatherTtsSpeaking = false;
            logDiagnostic("TTS-TRACE", "speak() visszatért; result=" + result
                    + (result == TextToSpeech.SUCCESS ? " (SUCCESS)" : result == TextToSpeech.ERROR ? " (ERROR)" : " (ismeretlen)")
                    + "; utteranceId=" + utteranceId);
            if (result == TextToSpeech.ERROR) {
                logDiagnostic("TTS-HIBA", "A közös TTS-felolvasás nem indult el: " + utteranceId);
                if (WEATHER_TTS_UTTERANCE.equals(utteranceId))
                    fallbackWeatherTts(text, "A TTS speak() azonnali hibát jelzett");
                else if (HOURLY_ANNOUNCEMENT_UTTERANCE.equals(utteranceId))
                    finishHourlyAnnouncement("A TTS speak() hibaértékkel tért vissza", false);
            }
        }, delay);
        logDiagnostic("TTS", "Felolvasás ütemezve; közös késleltetés=" + delay + " ms; azonosító=" + utteranceId);
    }

    private void refreshTtsSettingStatusButtons() {
        if (stationIdSettingsStatusButton != null) {
            stationIdSettingsStatusButton.setText(tr("Óránkénti állomásazonosító")
                    + (gatewayPrefs.getBoolean(PREF_STATION_ID_ENABLED, false)
                    ? "  •  " + tr("BE") : "  •  " + tr("KI")));
        }
        if (weatherSettingsStatusButton != null) {
            weatherSettingsStatusButton.setText(tr("Időjárás-bemondás")
                    + (gatewayPrefs.getBoolean("weather_enabled", false)
                    ? "  •  " + tr("BE") : "  •  " + tr("KI")));
        }
    }

    private void showWeatherSettingsDialog() {
        if (papagajModeActive) { Toast.makeText(this, "Papagáj módban az időjárás-bemondás nem használható.", Toast.LENGTH_SHORT).show(); return; }
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(8), dp(16), dp(8));
        CheckBox enabled = new CheckBox(this);
        enabled.setText(tr("Időjárás-bemondás engedélyezése"));
        enabled.setTextColor(Color.WHITE);
        enabled.setChecked(gatewayPrefs.getBoolean("weather_enabled", false));
        panel.addView(enabled);
        TextView info = new TextView(this);
        info.setText(tr("Az időjárás lekérése friss GPS/hálózati helyadatot kér (legfeljebb 30 másodpercig), majd az Open-Meteo adatait olvassa fel."));
        info.setTextColor(Color.LTGRAY);
        info.setTextSize(13);
        info.setPadding(0, dp(8), 0, dp(8));
        panel.addView(info);
        Button readNow = new Button(this);
        readNow.setText(tr("Időjárás lekérése és felolvasása"));
        readNow.setAllCaps(false);
        panel.addView(readNow);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Időjárás-bemondás"))
                .setView(panel)
                .setNegativeButton(tr("Mégse"), null)
                .setPositiveButton(tr("Mentés"), (d, w) -> {
                    boolean on = enabled.isChecked();
                    weatherAnnouncementEnabled = on;
                    gatewayPrefs.edit().putBoolean("weather_enabled", on).apply();
                    refreshTtsSettingStatusButtons();
                    if (on) {
                        initializeHourlyTts();
                        scheduleHourlyAnnouncementFromNow("Weather engedélyezése");
                        if (!hasWeatherLocationPermission()) {
                            showWeatherLocationPermissionPrompt("Időjárás-bemondás engedélyezése");
                        }
                    } else if (!hourlyAnnouncementEnabled) {
                        handler.removeCallbacks(hourlyAnnouncementDue);
                        lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
                    }
                    logDiagnostic("WEATHER", "Időjárás-bemondás " + (on ? "engedélyezve" : "letiltva") + ".");
                    // The first automatic report is scheduled one hour after enabling.
                }).create();
        readNow.setOnClickListener(v -> {
            if (!enabled.isChecked()) {
                Toast.makeText(this, tr("Előbb engedélyezd az időjárás-bemondást."), Toast.LENGTH_SHORT).show();
                return;
            }
            weatherAnnouncementEnabled = true;
            gatewayPrefs.edit().putBoolean("weather_enabled", true).apply();
            refreshTtsSettingStatusButtons();
            dialog.dismiss();
            requestWeatherLocation();
        });
        dialog.show();
    }

    private boolean hasWeatherLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean isWeatherLocationProviderEnabled() {
        try {
            LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
            return manager != null && (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                    || manager.isProviderEnabled(LocationManager.GPS_PROVIDER));
        } catch (Exception e) {
            logDiagnostic("WEATHER", "A helyszolgáltatók állapota nem kérdezhető le: " + e.getMessage());
            return false;
        }
    }

    private void showWeatherLocationPermissionOnStartup() {
        if (isFinishing() || isDestroyed() || !weatherAnnouncementEnabled) return;
        if (!hasWeatherLocationPermission()) {
            showWeatherLocationPermissionPrompt("alkalmazásindítás");
        } else if (!isWeatherLocationProviderEnabled() && !hasCachedWeatherLocation()) {
            showWeatherLocationServicesPrompt("alkalmazásindítás");
        }
    }

    private void showWeatherLocationServicesPrompt(String reason) {
        if (isFinishing() || isDestroyed() || !weatherAnnouncementEnabled
                || !hasWeatherLocationPermission() || isWeatherLocationProviderEnabled()
                || weatherLocationPermissionDialogShowing) return;
        weatherLocationPermissionDialogShowing = true;
        weatherFetchAfterLocationSettings = "időjárás lekérése".equals(reason);
        new AlertDialog.Builder(this)
                .setTitle(tr("HELYADAT-ENGEDÉLY"))
                .setMessage(tr("Az időjárás-bemondás be van kapcsolva, de a készülék helymeghatározása ki van kapcsolva. Kapcsold be a GPS vagy hálózati helymeghatározást az aktuális időjárás lekéréséhez."))
                .setPositiveButton(tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> {
                    weatherLocationPermissionDialogShowing = false;
                    weatherLocationSettingsPending = true;
                    try { startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)); }
                    catch (Exception e) { openAppDetailsSettings(); }
                })
                .setNegativeButton(tr("KÉSŐBB"), (d, w) -> {
                    weatherLocationPermissionDialogShowing = false;
                    weatherFetchAfterLocationSettings = false;
                    logDiagnostic("WEATHER-HIBA", "A helymeghatározási szolgáltatások bekapcsolása elhalasztva: " + reason);
                })
                .setOnCancelListener(d -> {
                    weatherLocationPermissionDialogShowing = false;
                    weatherFetchAfterLocationSettings = false;
                })
                .show();
        logDiagnostic("WEATHER", "A készülék helymeghatározása ki van kapcsolva; tájékoztató párbeszédablak megjelenítve: " + reason);
    }

    private void showWeatherLocationPermissionPrompt(String reason) {
        if (isFinishing() || isDestroyed() || hasWeatherLocationPermission()
                || weatherLocationPermissionDialogShowing) return;
        weatherLocationPermissionDialogShowing = true;
        weatherFetchAfterPermission = "időjárás lekérése".equals(reason);
        boolean requestedBefore = gatewayPrefs.getBoolean(PREF_WEATHER_LOCATION_PERMISSION_REQUESTED, false);
        boolean canAskSystem = !requestedBefore
                || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("HELYADAT-ENGEDÉLY"))
                .setMessage(tr("Az időjárás-bemondás be van kapcsolva, de az Orfeusz Gateway nem kapott helymeghatározási engedélyt. A helyadat szükséges az aktuális időjárás lekéréséhez. Engedélyezed a hozzáférést?"))
                .setPositiveButton(canAskSystem ? tr("ENGEDÉLYEZÉS") : tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> {
                    weatherLocationPermissionDialogShowing = false;
                    if (canAskSystem) {
                        gatewayPrefs.edit().putBoolean(PREF_WEATHER_LOCATION_PERMISSION_REQUESTED, true).apply();
                        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_WEATHER_LOCATION);
                    } else {
                        weatherLocationSettingsPending = true;
                        openAppDetailsSettings();
                    }
                })
                .setNegativeButton(tr("KÉSŐBB"), (d, w) -> {
                    weatherLocationPermissionDialogShowing = false;
                    weatherFetchAfterPermission = false;
                    logDiagnostic("WEATHER-HIBA", "A helymeghatározási engedély kérése elhalasztva: " + reason);
                    Toast.makeText(this, tr("A helymeghatározási engedély hiányzik. Az időjárás-bemondás addig nem működik, amíg az engedélyt meg nem adod."), Toast.LENGTH_LONG).show();
                })
                .setOnCancelListener(d -> {
                    weatherLocationPermissionDialogShowing = false;
                    weatherFetchAfterPermission = false;
                })
                .create();
        dialog.show();
        logDiagnostic("WEATHER", "Helymeghatározási engedély szükséges; engedélykérő párbeszédablak megjelenítve: " + reason);
    }

    private void requestWeatherLocation() {
        if (!hasWeatherLocationPermission()) {
            showWeatherLocationPermissionPrompt("időjárás lekérése");
            return;
        }
        // A previously saved station location remains usable when GPS/network
        // location is temporarily disabled. Fresh providers are tried below;
        // the persistent cache is the fallback.
        fetchWeatherAtLastLocation();
    }

    private void fetchWeatherAtLastLocation() {
        if (weatherLocationRequestActive) {
            logDiagnostic("WEATHER", "Helymeghatározási kérés már folyamatban van; duplikált kérés kihagyva.");
            return;
        }
        try {
            weatherLocationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (weatherLocationManager == null) throw new IllegalStateException("LocationManager nem érhető el");
            if (!hasWeatherLocationPermission()) {
                logDiagnostic("WEATHER-HIBA", "Nincs helymeghatározási engedély; az időjárás-ciklus adás nélkül lezárul.");
                if (hourlyAnnouncementActive) {
                    finishHourlyAnnouncement("Nincs helymeghatározási engedély", false, false);
                    // Ne próbálkozzon percenként ugyanazzal a biztosan sikertelen lekéréssel.
                    handler.removeCallbacks(hourlyAnnouncementDue);
                    handler.postDelayed(hourlyAnnouncementDue, HOST_PING_INTERVAL_MS);
                    logDiagnostic("WEATHER", "Engedélyhiány miatt a következő automatikus próbálkozás 60 perc múlva lesz.");
                }
                return;
            }
            // Use a previously obtained location immediately. The Gateway is normally
            // stationary; this avoids depending on a new GPS fix during every hourly
            // background announcement. A fresh fix is requested only when no cache exists.
            Location cachedAtStart = getRecentCachedWeatherLocation();
            if (cachedAtStart != null) {
                String cacheSource = "orfeusz-saved".equals(cachedAtStart.getProvider())
                        ? "korábban mentett állomáskoordináták"
                        : "utolsó ismert, legfeljebb 15 perces Android-helyadat";
                logDiagnostic("WEATHER", "Korábban elérhető helyadat azonnali használata: " + cacheSource);
                weatherLocationRequestActive = true;
                completeWeatherLocationRequest(cachedAtStart, cacheSource);
                return;
            }
            weatherLocationRequestActive = true;
            logDiagnostic("WEATHER", "Nincs használható gyorsítótár; friss GPS/hálózati helyadat kérése indul; időkorlát="
                    + (WEATHER_LOCATION_TIMEOUT_MS / 1000L) + " másodperc.");
            weatherLocationListener = new LocationListener() {
                @Override public void onLocationChanged(Location location) {
                    if (location == null || !weatherLocationRequestActive) return;
                    completeWeatherLocationRequest(location, "friss " + location.getProvider());
                }
                @Override public void onProviderEnabled(String provider) { }
                @Override public void onProviderDisabled(String provider) {
                    logDiagnostic("WEATHER", "Helyszolgáltató kikapcsolva: " + provider);
                }
            };
            boolean requested = false;
            for (String provider : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
                try {
                    if (weatherLocationManager.isProviderEnabled(provider)) {
                        weatherLocationManager.requestLocationUpdates(provider, 0L, 0f,
                                weatherLocationListener, Looper.getMainLooper());
                        requested = true;
                        logDiagnostic("WEATHER", "Helyadat-kérés aktív szolgáltatóval: " + provider);
                    }
                } catch (SecurityException | IllegalArgumentException e) {
                    logDiagnostic("WEATHER", "A szolgáltató nem indítható (" + provider + "): " + e.getMessage());
                }
            }
            if (!requested) {
                Location cached = getRecentCachedWeatherLocation();
                if (cached != null) {
                    String cacheSource = "orfeusz-saved".equals(cached.getProvider())
                            ? "korábban mentett állomáskoordináták (GPS/hálózat kikapcsolva)"
                            : "utolsó ismert, legfeljebb 15 perces helyadat";
                    logDiagnostic("WEATHER", "Nincs aktív helyszolgáltató; gyorsítótár használata: " + cacheSource);
                    completeWeatherLocationRequest(cached, cacheSource);
                } else finishWeatherLocationFailure("Nincs aktív GPS/hálózati helyszolgáltató és nincs korábban mentett helyadat");
                return;
            }
            weatherLocationTimeout = () -> {
                if (!weatherLocationRequestActive) return;
                Location cached = getRecentCachedWeatherLocation();
                if (cached != null) {
                    logDiagnostic("WEATHER", "A 30 másodperces friss helyadat-időkorlát lejárt; legfeljebb 15 perces gyorsítótár használata.");
                    completeWeatherLocationRequest(cached, "időkorlát utáni friss gyorsítótár");
                } else {
                    finishWeatherLocationFailure("30 másodpercen belül nem érkezett helyadat");
                }
            };
            handler.postDelayed(weatherLocationTimeout, WEATHER_LOCATION_TIMEOUT_MS);
        } catch (Exception e) {
            weatherLocationRequestActive = false;
            logDiagnostic("WEATHER-HIBA", "Helymeghatározási hiba: " + e.getMessage());
            if (hourlyAnnouncementActive) finishHourlyAnnouncement("Helymeghatározási hiba", false, false);
        }
    }

    private boolean hasCachedWeatherLocation() {
        try {
            if (weatherLocationManager == null) {
                weatherLocationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            }
            return getRecentCachedWeatherLocation() != null;
        } catch (Exception ignored) {
            return false;
        }
    }

    private Location getRecentCachedWeatherLocation() {
        try {
            if (weatherLocationManager == null) return null;
            Location best = null;
            long now = System.currentTimeMillis();
            for (String provider : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
                try {
                    Location candidate = weatherLocationManager.getLastKnownLocation(provider);
                    if (candidate != null && candidate.getTime() > 0L
                            && now >= candidate.getTime()
                            && now - candidate.getTime() <= WEATHER_LOCATION_MAX_CACHE_AGE_MS
                            && candidate.getLatitude() >= -90.0 && candidate.getLatitude() <= 90.0
                            && candidate.getLongitude() >= -180.0 && candidate.getLongitude() <= 180.0
                            && (candidate.getLatitude() != 0.0 || candidate.getLongitude() != 0.0)
                            && (best == null || candidate.getTime() > best.getTime())) best = candidate;
                } catch (SecurityException | IllegalArgumentException ignored) { }
            }
            if (best != null) return best;

            // Older devices may not deliver a fresh fix reliably. Reuse the last
            // successfully obtained coordinates, persisted across process/device restarts.
            if (gatewayPrefs != null && gatewayPrefs.contains(PREF_WEATHER_LAST_LATITUDE)
                    && gatewayPrefs.contains(PREF_WEATHER_LAST_LONGITUDE)) {
                double latitude = Double.longBitsToDouble(gatewayPrefs.getLong(PREF_WEATHER_LAST_LATITUDE, 0L));
                double longitude = Double.longBitsToDouble(gatewayPrefs.getLong(PREF_WEATHER_LAST_LONGITUDE, 0L));
                if (latitude >= -90.0 && latitude <= 90.0 && longitude >= -180.0 && longitude <= 180.0
                        && (latitude != 0.0 || longitude != 0.0)) {
                    Location saved = new Location("orfeusz-saved");
                    saved.setLatitude(latitude);
                    saved.setLongitude(longitude);
                    saved.setTime(gatewayPrefs.getLong(PREF_WEATHER_LAST_LOCATION_TIME, now));
                    saved.setAccuracy(10000f);
                    return saved;
                }
            }
            return null;
        } catch (Exception ignored) { return null; }
    }

    private void clearWeatherLocationRequest() {
        weatherLocationRequestActive = false;
        if (weatherLocationTimeout != null) handler.removeCallbacks(weatherLocationTimeout);
        weatherLocationTimeout = null;
        if (weatherLocationManager != null && weatherLocationListener != null) {
            try { weatherLocationManager.removeUpdates(weatherLocationListener); } catch (SecurityException ignored) { }
        }
        weatherLocationListener = null;
    }

    private void completeWeatherLocationRequest(Location location, String source) {
        if (!weatherLocationRequestActive || location == null) return;
        clearWeatherLocationRequest();
        final Location selectedLocation = new Location(location);
        if (gatewayPrefs != null && !"orfeusz-saved".equals(selectedLocation.getProvider())) {
            gatewayPrefs.edit()
                    .putLong(PREF_WEATHER_LAST_LATITUDE, Double.doubleToRawLongBits(selectedLocation.getLatitude()))
                    .putLong(PREF_WEATHER_LAST_LONGITUDE, Double.doubleToRawLongBits(selectedLocation.getLongitude()))
                    .putLong(PREF_WEATHER_LAST_LOCATION_TIME, selectedLocation.getTime())
                    .putString(PREF_WEATHER_LAST_LOCATION_PROVIDER, selectedLocation.getProvider())
                    .apply();
            logDiagnostic("WEATHER", "Az új helyadat tartós gyorsítótárba mentve; későbbi GPS-hiba esetén is használható.");
        } else if ("orfeusz-saved".equals(selectedLocation.getProvider())) {
            logDiagnostic("WEATHER", "Nincs friss helyadat; az utoljára sikeresen mentett állomáskoordináták használata.");
        }
        logDiagnostic("WEATHER", "Helyadat rendelkezésre áll (" + source + "); kor="
                + Math.max(0L, System.currentTimeMillis() - selectedLocation.getTime()) + " ms; pontosság="
                + selectedLocation.getAccuracy() + " m.");
        if (weatherEngine == null) weatherEngine = new WeatherEngine();
        Toast.makeText(this, tr("Időjárási adatok lekérése…"), Toast.LENGTH_SHORT).show();
        weatherEngine.fetch(selectedLocation.getLatitude(), selectedLocation.getLongitude(), getLanguage(), new WeatherEngine.Callback() {
            @Override public void onSuccess(String speechText, String details) {
                handler.post(() -> {
                    logDiagnostic("WEATHER", "Open-Meteo adat sikeresen lekérve.");
                    Toast.makeText(MainActivity.this, details, Toast.LENGTH_LONG).show();
                    if (hourlyAnnouncementActive) {
                        String stationText = hourlyAnnouncementEnabled ? getStationAnnouncementText().trim() : "";
                        String combinedText = combineAnnouncementTexts(stationText, speechText);
                        logDiagnostic("TTS", "Közös felolvasási sor összeállítva: Station ID="
                                + (!stationText.isEmpty() ? "BE" : "KI") + "; Weather=BE.");
                        beginTtsRadioSequence(combinedText, HOURLY_ANNOUNCEMENT_UTTERANCE);
                    } else initializeWeatherTts(speechText);
                });
            }
            @Override public void onError(String message) {
                handler.post(() -> {
                    logDiagnostic("WEATHER-HIBA", "Időjárás lekérési hiba: " + message);
                    Toast.makeText(MainActivity.this, tr("Az időjárás lekérése nem sikerült: ") + message, Toast.LENGTH_LONG).show();
                    if (hourlyAnnouncementActive) {
                        String stationText = hourlyAnnouncementEnabled ? getStationAnnouncementText().trim() : "";
                        if (!stationText.isEmpty()) {
                            logDiagnostic("WEATHER-HIBA", "Az időjárás nem érhető el; a Station ID önállóan kerül adásba.");
                            beginTtsRadioSequence(stationText, HOURLY_ANNOUNCEMENT_UTTERANCE);
                        } else finishHourlyAnnouncement("Időjárás-frissítési hiba: " + message, false, false);
                    }
                });
            }
        });
    }

    private void finishWeatherLocationFailure(String reason) {
        clearWeatherLocationRequest();
        logDiagnostic("WEATHER-HIBA", reason);
        if (hourlyAnnouncementActive) {
            String stationText = hourlyAnnouncementEnabled ? getStationAnnouncementText().trim() : "";
            if (!stationText.isEmpty()) {
                logDiagnostic("WEATHER-HIBA", "Nincs időjárási helyadat; a Station ID önállóan kerül adásba.");
                beginTtsRadioSequence(stationText, HOURLY_ANNOUNCEMENT_UTTERANCE);
            } else finishHourlyAnnouncement(reason, false, false);
        } else Toast.makeText(this, tr("Nincs elérhető friss helyadat. Ellenőrizd a helymeghatározást."), Toast.LENGTH_LONG).show();
    }

    private void initializeWeatherTts(String speechText) {
        if (weatherTts != null) {
            speakWithGlobalDelay(weatherTts, speechText, WEATHER_TTS_UTTERANCE);
            return;
        }
        logDiagnostic("WEATHER-TTS-ENGINE", "Időjárás TTS motor inicializálása indul; kiválasztott motor="
                + (weatherTtsEnginePackage == null ? "rendszer-alapértelmezett" : weatherTtsEnginePackage));
        final int generation = ++weatherTtsGeneration;
        TextToSpeech.OnInitListener listener = status -> handler.post(() -> {
            if (generation != weatherTtsGeneration) return;
            logDiagnostic("WEATHER-TTS-ENGINE", "Inicializálási callback; status=" + status
                    + (status == TextToSpeech.SUCCESS ? " (SUCCESS)" : " (ERROR)")
                    + "; engine=" + describeTtsEngine(weatherTts));
            if (status == TextToSpeech.SUCCESS && weatherTts != null) {
                try {
                    String activeEngine = weatherTts.getDefaultEngine();
                    if (activeEngine != null) {
                        weatherTtsEnginePackage = activeEngine;
                        triedWeatherTtsEngines.add(activeEngine);
                    }
                } catch (Exception ignored) { }
                weatherTts.setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build());
                final int listenerGeneration = weatherTtsGeneration;
                weatherTts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {
                        if (WEATHER_TTS_UTTERANCE.equals(utteranceId)) weatherTtsSpeaking = true;
                        logDiagnostic("WEATHER-TTS-CALLBACK", "onStart; utteranceId=" + utteranceId
                                + "; thread=" + Thread.currentThread().getName());
                    }
                    @Override public void onDone(String utteranceId) {
                        if (WEATHER_TTS_UTTERANCE.equals(utteranceId)) weatherTtsSpeaking = false;
                        logDiagnostic("WEATHER-TTS-CALLBACK", "onDone; utteranceId=" + utteranceId
                                + "; thread=" + Thread.currentThread().getName());
                    }
                    @Override public void onError(String utteranceId) {
                        if (listenerGeneration != weatherTtsGeneration) return;
                        if (WEATHER_TTS_UTTERANCE.equals(utteranceId)) {
                            weatherTtsSpeaking = false;
                            handler.post(() -> fallbackWeatherTts(speechText,
                                    "A TTS-motor hanggenerálási callback hibát jelzett"));
                        }
                        logDiagnostic("WEATHER-TTS-CALLBACK-HIBA", "onError; utteranceId=" + utteranceId
                                + "; thread=" + Thread.currentThread().getName());
                    }
                });
                logDiagnostic("WEATHER-TTS-ENGINE", "AudioAttributes beállítva; " + describeTtsEngine(weatherTts));
                speakWithGlobalDelay(weatherTts, speechText, WEATHER_TTS_UTTERANCE);
            } else {
                fallbackWeatherTts(speechText, "Az időjárás TTS-motor nem indult el");
            }
        });
        weatherTts = weatherTtsEnginePackage == null
                ? new TextToSpeech(getApplicationContext(), listener)
                : new TextToSpeech(getApplicationContext(), listener, weatherTtsEnginePackage);
    }

    private void fallbackWeatherTts(String speechText, String reason) {
        rememberFailedWeatherTtsEngine();
        if (weatherTts != null) {
            try { weatherTts.stop(); } catch (Exception ignored) { }
            try { weatherTts.shutdown(); } catch (Exception ignored) { }
            weatherTts = null;
        }
        String nextEngine = findNextTtsEngine(triedWeatherTtsEngines);
        if (nextEngine == null) {
            logDiagnostic("WEATHER-TTS-FALLBACK-HIBA", reason + "; nincs több elérhető, kipróbálható TTS-motor. A rádiós adás nem indul.");
            return;
        }
        weatherTtsEnginePackage = nextEngine;
        logDiagnostic("WEATHER-TTS-FALLBACK", reason + "; automatikus váltás erre a motorra: " + nextEngine);
        initializeWeatherTts(speechText);
    }

    private String combineAnnouncementTexts(String stationText, String weatherText) {
        String station = stationText == null ? "" : stationText.trim();
        String weather = weatherText == null ? "" : weatherText.trim();
        if (station.isEmpty()) return weather;
        if (weather.isEmpty()) return station;
        return station + ". " + weather;
    }

    private String getStationAnnouncementText() {
        String text = gatewayPrefs.getString(PREF_STATION_ID_TEXT, null);
        if (text == null) {
            // Migrate the previously selected language text once; preserve existing user settings.
            String oldLanguage = gatewayPrefs.getString("station_id_language", "hu");
            text = gatewayPrefs.getString("station_id_text_" + oldLanguage, "");
            if (text.isEmpty()) {
                for (String code : new String[]{"hu", "en", "de", "ru"}) {
                    text = gatewayPrefs.getString("station_id_text_" + code, "");
                    if (!text.isEmpty()) break;
                }
            }
            gatewayPrefs.edit().putString(PREF_STATION_ID_TEXT, text).apply();
        }
        return text == null ? "" : text;
    }

    private void stopWeatherTtsForExternalActivity(String reason) {
        if (!weatherTtsSpeaking) return;
        weatherTtsSpeaking = false;
        try { if (weatherTts != null) weatherTts.stop(); } catch (Exception ignored) { }
        logDiagnostic("WEATHER-TTS-RETESZ", "Az időjárás-felolvasás megszakítva külső aktivitás miatt: " + reason);
    }

    private boolean isRadioOrZelloBusyForAnnouncement() {
        return hourlyAnnouncementActive || isExternalRadioOrZelloBusyForAnnouncement()
                || playbackPttActive || rogerTonePlaying || (rts != rtsActiveLow);
    }

    // Re-check external radio/Zello activity at every asynchronous TTS boundary.
    // The TTS sequence itself is excluded so its own RTS/audio does not trip the interlock.
    private boolean isExternalRadioOrZelloBusyForAnnouncement() {
        return scheduledStandbyActive || hostPingActive || zelloPttDown
                || zelloMessageInActive || zelloMessageOutActive
                || activePlaybackConfigurations > 0 || receiveDetected;
    }

    private void initializeHourlyTts() {
        if (hourlyTts != null || hourlyTtsInitializing) return;
        hourlyTtsInitializing = true;
        logDiagnostic("TTS-ENGINE", "TTS inicializálás indul; készülék=" + Build.MANUFACTURER + " " + Build.MODEL
                + "; Android API=" + Build.VERSION.SDK_INT + "; Android release=" + Build.VERSION.RELEASE
                + "; locale=" + java.util.Locale.getDefault()
                + "; elérhető TTS motorok=" + describeInstalledTtsEngines());
        final int generation = ++hourlyTtsGeneration;
        TextToSpeech.OnInitListener listener = status -> handler.post(() -> {
            if (generation != hourlyTtsGeneration) return;
            handleHourlyTtsInitialization(status);
        });
        hourlyTts = hourlyTtsEnginePackage == null
                ? new TextToSpeech(getApplicationContext(), listener)
                : new TextToSpeech(getApplicationContext(), listener, hourlyTtsEnginePackage);
    }

    private void handleHourlyTtsInitialization(int status) {
        hourlyTtsInitializing = false;
        logDiagnostic("TTS-ENGINE", "TTS inicializálási callback; status=" + status
                + (status == TextToSpeech.SUCCESS ? " (SUCCESS)" : " (ERROR)")
                + "; engine=" + describeTtsEngine(hourlyTts));
        if (status != TextToSpeech.SUCCESS || hourlyTts == null) {
            hourlyTtsReady = false;
            rememberFailedHourlyTtsEngine();
            try { if (hourlyTts != null) hourlyTts.shutdown(); } catch (Exception ignored) { }
            hourlyTts = null;
            String nextEngine = findNextTtsEngine(triedHourlyTtsEngines);
            if (nextEngine != null) {
                hourlyTtsEnginePackage = nextEngine;
                logDiagnostic("TTS-FALLBACK", "Az elsődleges TTS-motor inicializálása sikertelen; váltás erre: " + nextEngine);
                initializeHourlyTts();
                return;
            }
            logDiagnostic("STATION-ID-TTS-HIBA", "A TTS inicializálása minden elérhető motorral sikertelen; rádiós adás nem indul.");
            if (hourlyManualTestPending) {
                hourlyManualTestPending = false;
                Toast.makeText(this, tr("A TTS-motorok nem indultak el. Ellenőrizd az Android szövegfelolvasási beállításait."), Toast.LENGTH_LONG).show();
            }
            return;
        }
        try {
            String activeEngine = hourlyTts.getDefaultEngine();
            if (activeEngine != null) {
                hourlyTtsEnginePackage = activeEngine;
                triedHourlyTtsEngines.add(activeEngine);
            }
        } catch (Exception ignored) { }
        hourlyTts.setAudioAttributes(new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                .build());
        final int listenerGeneration = hourlyTtsGeneration;
        hourlyTts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String utteranceId) {
                logDiagnostic("TTS-CALLBACK", "onStart; utteranceId=" + utteranceId
                        + "; callbackThread=" + Thread.currentThread().getName());
                if (utteranceId != null && utteranceId.startsWith(HOURLY_SYNTH_UTTERANCE_PREFIX)) {
                    logDiagnostic("STATION-ID-TTS", "Az Android TTS-motor megkezdte a tényleges bemondás hangfájlba szintetizálását.");
                } else if (utteranceId != null && utteranceId.startsWith(PAPAGAJ_FEEDBACK_UTTERANCE_PREFIX)) {
                    logDiagnostic("PAPAGAJ-TTS", "A Papagáj DTMF-visszajelzés felolvasása elindult.");
                } else {
                    logDiagnostic("STATION-ID-TTS", STATION_ID_LOCAL_TEST_UTTERANCE.equals(utteranceId)
                            ? "Helyi TTS-próba felolvasása elindult." : "A rádiós állomásazonosító felolvasása elindult.");
                }
            }
            @Override public void onDone(String utteranceId) {
                logDiagnostic("TTS-CALLBACK", "onDone; utteranceId=" + utteranceId
                        + "; callbackThread=" + Thread.currentThread().getName());
                if (utteranceId != null && utteranceId.startsWith(HOURLY_SYNTH_UTTERANCE_PREFIX)) {
                    handler.removeCallbacks(hourlyTtsSynthesisTimeout);
                    handler.post(() -> {
                        if (hourlyAnnouncementActive && pendingHourlySpeechFile != null && pendingHourlySpeechFile.isFile()
                                && pendingHourlySpeechFile.length() > 44L) {
                            logDiagnostic("STATION-ID-TTS", "A tényleges bemondás hangfájlja elkészült (" + pendingHourlySpeechFile.length() + " bájt); most indulhat a rádióadás.");
                            startPreparedHourlyRadioPlayback();
                        } else recoverHourlyTts("A TTS nem adott használható hangfájlt");
                    });
                } else if (utteranceId != null && utteranceId.startsWith(PAPAGAJ_FEEDBACK_UTTERANCE_PREFIX)) {
                    java.util.concurrent.CountDownLatch latch = papagajFeedbackLatch;
                    logDiagnostic("PAPAGAJ-TTS", "A Papagáj DTMF-visszajelzés elkészült.");
                    if (latch != null) latch.countDown();
                } else if (STATION_ID_LOCAL_TEST_UTTERANCE.equals(utteranceId)) {
                    logDiagnostic("STATION-ID-TTS", "Helyi TTS-próba befejeződött; USB/PTT nem volt használva.");
                } else {
                    handler.post(() -> playRogerForAnnouncement(
                            () -> finishHourlyAnnouncement("TTS-felolvasás és záró Roger hang befejeződött", true)));
                }
            }
            @Override public void onError(String utteranceId) {
                if (listenerGeneration != hourlyTtsGeneration) return;
                logDiagnostic("TTS-CALLBACK-HIBA", "onError; utteranceId=" + utteranceId
                        + "; callbackThread=" + Thread.currentThread().getName());
                if (utteranceId != null && utteranceId.startsWith(HOURLY_SYNTH_UTTERANCE_PREFIX)) {
                    handler.removeCallbacks(hourlyTtsSynthesisTimeout);
                    handler.post(() -> recoverHourlyTts("Az Android TTS hanggenerálási callback hibát jelzett"));
                } else if (utteranceId != null && utteranceId.startsWith(PAPAGAJ_FEEDBACK_UTTERANCE_PREFIX)) {
                    java.util.concurrent.CountDownLatch latch = papagajFeedbackLatch;
                    logDiagnostic("PAPAGAJ-TTS-HIBA", "A Papagáj DTMF-visszajelzés TTS-hibával leállt.");
                    if (latch != null) latch.countDown();
                } else if (STATION_ID_LOCAL_TEST_UTTERANCE.equals(utteranceId)) {
                    logDiagnostic("STATION-ID-TTS-HIBA", "A helyi TTS-próba felolvasása sikertelen.");
                    handler.post(() -> Toast.makeText(MainActivity.this, tr("A próba felolvasása nem sikerült. Ellenőrizd az Android szövegfelolvasási beállításait."), Toast.LENGTH_LONG).show());
                } else {
                    handler.post(() -> playRogerForAnnouncement(
                            () -> finishHourlyAnnouncement("TTS-felolvasási hiba; záró SEL5 elküldve", false)));
                }
            }
        });
        boolean languageReady = applyHourlyTtsLanguage();
        if (hourlyManualTestPending) {
            hourlyManualTestPending = false;
            if (languageReady) speakLocalStationIdTest();
            else Toast.makeText(this, tr("Nem érhető el TTS-hang. Ellenőrizd az Android szövegfelolvasási beállításait."), Toast.LENGTH_LONG).show();
        } else if ((hourlyAnnouncementEnabled || weatherAnnouncementEnabled) && languageReady) {
            if (hourlyTtsRetryPending) {
                hourlyTtsRetryPending = false;
                scheduleHourlyAnnouncementRetry("TTS-motor sikeresen újrainicializálva");
            } else {
                scheduleHourlyAnnouncementRemaining("TTS-motor készen áll");
            }
        }
    }

    // Local preview uses the phone speaker only. It deliberately does not touch USB or radio PTT.
    private void speakLocalStationIdTest() {
        if (hourlyTts == null || !hourlyTtsReady) {
            Toast.makeText(this, tr("A TTS-motor még nem áll készen."), Toast.LENGTH_LONG).show();
            return;
        }
        String previewText = getStationAnnouncementText().trim();
        if (previewText.isEmpty()) return;
        // The shared helper schedules speech asynchronously; its UtteranceProgressListener
        // reports failures, so there is no synchronous result value to inspect here.
        speakWithGlobalDelay(hourlyTts, previewText, STATION_ID_LOCAL_TEST_UTTERANCE);
    }

    private String safeTtsValue(String value) {
        return value == null || value.trim().isEmpty() ? "(nincs adat)" : value;
    }

    private int safeMediaDuration(MediaPlayer player) {
        try { return player.getDuration(); } catch (Exception ignored) { return -1; }
    }

    private int safeMediaPosition(MediaPlayer player) {
        try { return player.getCurrentPosition(); } catch (Exception ignored) { return -1; }
    }

    // Select another installed Android TTS provider after the current provider fails.
    // Keep a per-purpose tried set so a broken provider is not selected repeatedly.
    private String findNextTtsEngine(java.util.Set<String> triedEngines) {
        try {
            android.content.Intent intent = new android.content.Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE);
            java.util.List<android.content.pm.ResolveInfo> services = getPackageManager().queryIntentServices(intent, 0);
            for (android.content.pm.ResolveInfo service : services) {
                if (service.serviceInfo == null) continue;
                String packageName = service.serviceInfo.packageName;
                if (packageName != null && !packageName.trim().isEmpty() && !triedEngines.contains(packageName)) {
                    return packageName;
                }
            }
        } catch (Exception e) {
            logDiagnostic("TTS-FALLBACK-HIBA", "Elérhető alternatív TTS-motorok lekérdezése sikertelen: "
                    + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return null;
    }

    private void rememberFailedHourlyTtsEngine() {
        String packageName = hourlyTtsEnginePackage;
        try { if (hourlyTts != null) packageName = hourlyTts.getDefaultEngine(); } catch (Exception ignored) { }
        if (packageName != null && !packageName.trim().isEmpty()) triedHourlyTtsEngines.add(packageName);
    }

    private void rememberFailedWeatherTtsEngine() {
        String packageName = weatherTtsEnginePackage;
        try { if (weatherTts != null) packageName = weatherTts.getDefaultEngine(); } catch (Exception ignored) { }
        if (packageName != null && !packageName.trim().isEmpty()) triedWeatherTtsEngines.add(packageName);
    }

    private String describeInstalledTtsEngines() {
        try {
            android.content.Intent intent = new android.content.Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE);
            java.util.List<android.content.pm.ResolveInfo> services = getPackageManager().queryIntentServices(intent, 0);
            StringBuilder result = new StringBuilder();
            for (android.content.pm.ResolveInfo service : services) {
                if (service.serviceInfo == null) continue;
                if (result.length() > 0) result.append(" | ");
                result.append(service.serviceInfo.packageName).append("/").append(service.serviceInfo.name);
            }
            return result.length() == 0 ? "(nincs felsorolható motor)" : result.toString();
        } catch (Exception e) {
            return "lekérdezési hiba=" + e.getClass().getSimpleName() + ": " + e.getMessage();
        }
    }

    private String describeTtsEngine(TextToSpeech engine) {
        if (engine == null) return "(engine=null)";
        StringBuilder info = new StringBuilder();
        try { info.append("defaultEngine=").append(safeTtsValue(engine.getDefaultEngine())); }
        catch (Exception e) { info.append("defaultEngineLekérdezésiHiba=").append(e.getClass().getSimpleName()); }
        try {
            android.speech.tts.Voice voice = engine.getDefaultVoice();
            info.append("; voice=").append(voice == null ? "(nincs)" : voice.getName());
            if (voice != null) info.append("; locale=").append(voice.getLocale())
                    .append("; networkRequired=").append(voice.isNetworkConnectionRequired());
        } catch (Exception e) { info.append("; voiceLekérdezésiHiba=").append(e.getClass().getSimpleName()); }
        try { info.append("; language=").append(engine.getLanguage()); }
        catch (Exception e) { info.append("; languageLekérdezésiHiba=").append(e.getClass().getSimpleName()); }
        try { info.append("; voicesCount=").append(engine.getVoices() == null ? 0 : engine.getVoices().size()); }
        catch (Exception e) { info.append("; voicesLekérdezésiHiba=").append(e.getClass().getSimpleName()); }
        return info.toString();
    }

    private void logTtsOutputDevices(String stage) {
        try {
            AudioManager manager = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (manager == null) {
                logDiagnostic("TTS-AUDIO-ROUTE", stage + "; AudioManager=null");
                return;
            }
            StringBuilder outputs = new StringBuilder();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                for (android.media.AudioDeviceInfo device : manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                    if (outputs.length() > 0) outputs.append(" | ");
                    outputs.append("type=").append(device.getType())
                            .append("; product=").append(device.getProductName())
                            .append("; id=").append(device.getId())
                            .append("; address=").append(device.getAddress());
                }
            }
            logDiagnostic("TTS-AUDIO-ROUTE", stage + "; mode=" + manager.getMode()
                    + "; speakerphone=" + manager.isSpeakerphoneOn()
                    + "; musicVolume=" + manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    + "/" + manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    + "; outputs=" + (outputs.length() == 0 ? "(nincs felsorolható kimenet)" : outputs));
        } catch (Exception e) {
            logDiagnostic("TTS-AUDIO-ROUTE", stage + "; kimeneti útvonal lekérdezési hiba="
                    + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private boolean applyHourlyTtsLanguage() {
        if (hourlyTts == null) return false;
        // Let Android use the user's currently configured default TTS engine and voice.
        hourlyTtsReady = true;
        String voiceName = hourlyTts.getDefaultVoice() != null
                ? hourlyTts.getDefaultVoice().getName() : "rendszer alapértelmezett hang";
        logDiagnostic("STATION-ID-TTS", "A rendszer alapértelmezett TTS-hangja használatban: " + voiceName
                + "; részletes motoradatok: " + describeTtsEngine(hourlyTts));
        logTtsOutputDevices("TTS motor inicializálva");
        return true;
    }

    private void scheduleHourlyAnnouncementFromNow(String reason) {
        lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
        gatewayPrefs.edit().putLong(PREF_LAST_TX_WALL_MS, System.currentTimeMillis()).apply();
        scheduleHourlyAnnouncementRemaining(reason);
    }

    private void scheduleHourlyAnnouncementRetry(String reason) {
        handler.removeCallbacks(hourlyAnnouncementDue);
        if (!hourlyAnnouncementEnabled && !weatherAnnouncementEnabled) return;
        handler.postDelayed(hourlyAnnouncementDue, ANNOUNCEMENT_RETRY_INTERVAL_MS);
        logDiagnostic("STATION-ID", "Újrapróbálkozás 1 perc múlva: " + reason + ".");
    }

    private void scheduleHourlyAnnouncementRemaining(String reason) {
        handler.removeCallbacks(hourlyAnnouncementDue);
        if (!hourlyAnnouncementEnabled && !weatherAnnouncementEnabled) return;
        long lastTxWall = gatewayPrefs.getLong(PREF_LAST_TX_WALL_MS, 0L);
        if (lastTxWall <= 0L) {
            lastTxWall = System.currentTimeMillis();
            gatewayPrefs.edit().putLong(PREF_LAST_TX_WALL_MS, lastTxWall).apply();
        }
        long elapsed = Math.max(0L, System.currentTimeMillis() - lastTxWall);
        long remaining = Math.max(0L, HOST_PING_INTERVAL_MS - elapsed);
        handler.postDelayed(hourlyAnnouncementDue, remaining);
        logDiagnostic("STATION-ID", "A gördülő 60 perces időzítő ütemezve: " + reason
                + "; hátralévő idő=" + Math.max(1L, (remaining + 59999L) / 60000L) + " perc.");
    }

    private void startHourlyAnnouncement(boolean manualTest) {
        if (!hourlyAnnouncementEnabled && !weatherAnnouncementEnabled && !manualTest) return;
        if (hourlyTts == null || !hourlyTtsReady) {
            hourlyTtsRetryPending = true;
            initializeHourlyTts();
            logDiagnostic("TTS", "A bemondás nem indítható: a TTS-motor még nem áll készen. PTT és Roger nélkül várakozás, majd újrapróbálás.");
            scheduleHourlyAnnouncementRetry("TTS-motor hibája utáni újrapróbálás");
            return;
        }
        if (!hasRadioAdapter() || isRadioOrZelloBusyForAnnouncement()) {
            logDiagnostic("TTS", "A bemondás kihagyva: nincs UART-kapcsolat vagy a csatorna foglalt.");
            sendHostPingForTtsFailure("A rádiós bemondás nem indítható");
            scheduleHourlyAnnouncementRetry("bemondásindítási hiba utáni újrapróbálás");
            return;
        }
        hourlyWeatherCycle = weatherAnnouncementEnabled && !manualTest;
        hourlyAnnouncementActive = true;
        gatewayPrefs.edit().putLong(PREF_LAST_TX_WALL_MS, System.currentTimeMillis())
                .putBoolean(PREF_RADIO_TX_ACTIVE, true).apply();
        String stationText = hourlyAnnouncementEnabled && !manualTest
                ? getStationAnnouncementText().trim() : "";
        if (hourlyAnnouncementEnabled && !manualTest && stationText.isEmpty()) {
            if (!weatherAnnouncementEnabled) {
                finishHourlyAnnouncement("Üres Station Info szöveg", false);
                return;
            }
            logDiagnostic("STATION-ID", "A Station ID aktív, de a szöveg üres; az időjárás-bemondás ettől még folytatódik.");
        }
        logDiagnostic("TTS", "Óránkénti közös bemondási ciklus indul; Station ID="
                + (hourlyAnnouncementEnabled && !manualTest ? "BE" : "KI")
                + "; Weather=" + (hourlyWeatherCycle ? "BE" : "KI") + ".");
        if (hourlyWeatherCycle) {
            // Fetch fresh weather before keying the radio; compose both enabled modules afterwards.
            fetchWeatherAtLastLocation();
        } else {
            beginTtsRadioSequence(stationText, HOURLY_ANNOUNCEMENT_UTTERANCE);
        }
    }

    /**
     * Generate the real announcement to a private cache file before keying the radio.
     * This wakes a sleeping Android TTS service without sending any test speech over RF.
     */
    private void beginTtsRadioSequence(String text, String utteranceId) {
        if (!hourlyAnnouncementActive) return;
        if (isExternalRadioOrZelloBusyForAnnouncement()) {
            abortHourlyAnnouncementForExternalActivity("külső rádiós/Zello-aktivitás a TTS előállítása előtt");
            return;
        }
        if (!hasRadioAdapter()) {
            finishHourlyAnnouncement("A frissítés után megszűnt az UART-kapcsolat", false);
            return;
        }
        if (hourlyTts == null || !hourlyTtsReady || text == null || text.trim().isEmpty()) {
            recoverHourlyTts("A TTS-motor nem áll készen a hang előállítására");
            return;
        }
        try {
            acquireHourlyTtsWakeLock();
            if (pendingHourlySpeechFile != null) pendingHourlySpeechFile.delete();
            pendingHourlySpeechFile = new File(getCacheDir(), "og-hourly-" + SystemClock.elapsedRealtime() + ".wav");
            String synthId = HOURLY_SYNTH_UTTERANCE_PREFIX + SystemClock.elapsedRealtime();
            handler.removeCallbacks(hourlyTtsSynthesisTimeout);
            handler.postDelayed(hourlyTtsSynthesisTimeout, 30000L);
            logDiagnostic("TTS-SYNTH", "synthesizeToFile() indul; engine=" + describeTtsEngine(hourlyTts)
                    + "; utteranceId=" + synthId + "; file=" + pendingHourlySpeechFile.getAbsolutePath()
                    + "; textLength=" + text.length() + "; timeout=30000ms");
            int result = hourlyTts.synthesizeToFile(text, new Bundle(), pendingHourlySpeechFile, synthId);
            logDiagnostic("TTS-SYNTH", "synthesizeToFile() visszatért; result=" + result
                    + (result == TextToSpeech.SUCCESS ? " (SUCCESS)" : result == TextToSpeech.ERROR ? " (ERROR)" : " (ismeretlen)")
                    + "; utteranceId=" + synthId + "; fileExists=" + pendingHourlySpeechFile.exists()
                    + "; fileBytes=" + (pendingHourlySpeechFile.exists() ? pendingHourlySpeechFile.length() : 0L));
            if (result == TextToSpeech.ERROR) {
                handler.removeCallbacks(hourlyTtsSynthesisTimeout);
                recoverHourlyTts("A TTS hangfájl-előállítása azonnal hibát jelzett");
            } else {
                logDiagnostic("STATION-ID-TTS", "A tényleges bemondás előállítása elindult rádióadás nélkül; PTT még nincs aktiválva.");
            }
        } catch (Exception e) {
            recoverHourlyTts("TTS hangfájl-előállítási kivétel: " + e.getMessage());
        }
    }

    private void recoverHourlyTts(String reason) {
        releaseHourlyTtsWakeLock();
        logDiagnostic("STATION-ID-TTS-HIBA", reason + "; a TTS-motor újrainicializálása indul. Rádióadás és Roger nem történt.");
        if (pendingHourlySpeechFile != null) { pendingHourlySpeechFile.delete(); pendingHourlySpeechFile = null; }
        hourlyTtsReady = false;
        rememberFailedHourlyTtsEngine();
        if (hourlyTts != null) {
            try { hourlyTts.stop(); } catch (Exception ignored) { }
            try { hourlyTts.shutdown(); } catch (Exception ignored) { }
            hourlyTts = null;
        }
        if (hourlyAnnouncementActive) finishHourlyAnnouncement(reason, false);
        if (!gatewayShuttingDown && (hourlyAnnouncementEnabled || weatherAnnouncementEnabled)) {
            String nextEngine = findNextTtsEngine(triedHourlyTtsEngines);
            if (nextEngine != null) {
                hourlyTtsEnginePackage = nextEngine;
                logDiagnostic("TTS-FALLBACK", "TTS-hanggenerálási hiba; automatikus váltás a következő motorra: " + nextEngine);
                initializeHourlyTts();
                scheduleHourlyAnnouncementRetry("alternatív TTS-motor inicializálása után");
            } else {
                logDiagnostic("TTS-FALLBACK-HIBA", "Nincs több kipróbálható TTS-motor; a rádiós bemondás biztonságosan elmarad.");
            }
        }
    }

    private void startPreparedHourlyRadioPlayback() {
        if (!hourlyAnnouncementActive || pendingHourlySpeechFile == null || !pendingHourlySpeechFile.isFile()) {
            recoverHourlyTts("Az előállított TTS-hangfájl nem található");
            return;
        }
        if (isExternalRadioOrZelloBusyForAnnouncement()) {
            abortHourlyAnnouncementForExternalActivity("külső rádiós/Zello-aktivitás a kész TTS-hang kiküldése előtt");
            return;
        }
        setRtsFromPlayback(true, "Előállított TTS – rádióadás");
        handler.postDelayed(() -> {
            if (!hourlyAnnouncementActive) return;
            if (isExternalRadioOrZelloBusyForAnnouncement()) {
                abortHourlyAnnouncementForExternalActivity("külső rádiós/Zello-aktivitás a TTS adás előtti várakozás alatt");
                return;
            }
            playRogerForAnnouncement(() -> {
                if (!hourlyAnnouncementActive) return;
                if (isExternalRadioOrZelloBusyForAnnouncement()) {
                    abortHourlyAnnouncementForExternalActivity("külső rádiós/Zello-aktivitás a TTS lejátszás indítása előtt");
                    return;
                }
                try {
                    MediaPlayer player = new MediaPlayer();
                    hourlySpeechPlayer = player;
                    player.setAudioAttributes(new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build());
                    logDiagnostic("TTS-MEDIAPLAYER", "MediaPlayer előkészítés; file="
                            + pendingHourlySpeechFile.getAbsolutePath() + "; bytes=" + pendingHourlySpeechFile.length());
                    logTtsOutputDevices("MediaPlayer prepare előtt");
                    player.setDataSource(pendingHourlySpeechFile.getAbsolutePath());
                    player.setOnCompletionListener(mp -> {
                        logDiagnostic("TTS-MEDIAPLAYER", "onCompletion; duration=" + mp.getDuration()
                                + "ms; position=" + mp.getCurrentPosition() + "ms");
                        releaseHourlySpeechPlayer();
                        playRogerForAnnouncement(() -> {
                            if (pendingHourlySpeechFile != null) pendingHourlySpeechFile.delete();
                            pendingHourlySpeechFile = null;
                            finishHourlyAnnouncement("Az előállított TTS-bemondás és a záró Roger hang befejeződött", true);
                        });
                    });
                    player.setOnErrorListener((mp, what, extra) -> {
                        logDiagnostic("TTS-MEDIAPLAYER-HIBA", "onError; what=" + what + "; extra=" + extra
                                + "; duration=" + safeMediaDuration(mp) + "; position=" + safeMediaPosition(mp));
                        releaseHourlySpeechPlayer();
                        if (pendingHourlySpeechFile != null) pendingHourlySpeechFile.delete();
                        pendingHourlySpeechFile = null;
                        finishHourlyAnnouncement("A rádiós TTS-hanglejátszás hibát adott; Roger nem kerül kiküldésre", false);
                        return true;
                    });
                    player.setOnPreparedListener(mp -> {
                        if (!hourlyAnnouncementActive || isExternalRadioOrZelloBusyForAnnouncement()) {
                            logDiagnostic("TTS-RETESZ", "A kész TTS-hang lejátszása tiltva: a rádió/Zello csatorna időközben foglalt lett.");
                            releaseHourlySpeechPlayer();
                            if (hourlyAnnouncementActive) {
                                abortHourlyAnnouncementForExternalActivity("külső rádiós/Zello-aktivitás a MediaPlayer előkészítése alatt");
                            }
                            return;
                        }
                        if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(mp.getAudioSessionId());
                        logDiagnostic("TTS-MEDIAPLAYER", "onPrepared; duration=" + mp.getDuration()
                                + "ms; audioSessionId=" + mp.getAudioSessionId() + "; start() következik.");
                        logTtsOutputDevices("MediaPlayer onPrepared előtt");
                        mp.start();
                        logDiagnostic("TTS-MEDIAPLAYER", "start() meghívva; isPlaying=" + mp.isPlaying());
                    });
                    player.prepareAsync();
                    logDiagnostic("TTS-MEDIAPLAYER", "prepareAsync() meghívva.");
                } catch (Exception e) {
                    releaseHourlySpeechPlayer();
                    if (pendingHourlySpeechFile != null) pendingHourlySpeechFile.delete();
                    pendingHourlySpeechFile = null;
                    finishHourlyAnnouncement("A TTS-hang lejátszása nem indítható: " + e.getMessage(), false);
                }
            });
        }, GLOBAL_TTS_DELAY_MS);
    }

    private void acquireHourlyTtsWakeLock() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm == null) return;
            if (hourlyTtsWakeLock == null) {
                hourlyTtsWakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,
                        "OrfeuszGateway:HourlyTTS");
                hourlyTtsWakeLock.setReferenceCounted(false);
            }
            if (!hourlyTtsWakeLock.isHeld()) hourlyTtsWakeLock.acquire(60000L);
            logDiagnostic("STATION-ID-TTS", "Részleges ébresztőzár aktív a TTS előállítás és rádiós lejátszás idejére.");
        } catch (Exception e) {
            logDiagnostic("STATION-ID-TTS", "TTS ébresztőzár nem aktiválható: " + e.getMessage());
        }
    }

    private void releaseHourlyTtsWakeLock() {
        try {
            if (hourlyTtsWakeLock != null && hourlyTtsWakeLock.isHeld()) hourlyTtsWakeLock.release();
        } catch (Exception ignored) { }
        hourlyTtsWakeLock = null;
    }

    private void releaseHourlySpeechPlayer() {
        MediaPlayer player = hourlySpeechPlayer;
        hourlySpeechPlayer = null;
        if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
        if (player != null) {
            try { player.setOnCompletionListener(null); player.setOnErrorListener(null); player.setOnPreparedListener(null); } catch (Exception ignored) { }
            try { player.stop(); } catch (Exception ignored) { }
            try { player.reset(); } catch (Exception ignored) { }
            try { player.release(); } catch (Exception ignored) { }
        }
    }

    private void playRogerForAnnouncement(Runnable onComplete) {
        // SEL5 is part of the automatic TTS transmission protocol and is always
        // emitted at both ends, independently of the optional general Roger setting.
        final short[] pcm;
        try { pcm = loadRogerPcm(selectedRogerTone); }
        catch (Exception e) {
            logDiagnostic("TTS-ROGER-HIBA", "Roger WAV betöltési hiba: " + e.getMessage());
            handler.post(onComplete);
            return;
        }
        new Thread(() -> {
            AudioTrack track = null;
            try {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                AudioFormat format = new AudioFormat.Builder().setSampleRate(ROGER_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
                int min = AudioTrack.getMinBufferSize(ROGER_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(Math.max(min, pcm.length * 2)).build();
                track.write(pcm, 0, pcm.length);
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(track.getAudioSessionId());
                track.play();
                Thread.sleep(pcm.length * 1000L / ROGER_SAMPLE_RATE + 40L);
            } catch (Exception e) {
                logDiagnostic("TTS-ROGER-HIBA", "Roger hang hiba: " + e.getMessage());
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) { }
                    try { track.release(); } catch (Exception ignored) { }
                }
                if (playbackMonitor != null) playbackMonitor.setIgnoredAudioSessionId(-1);
                handler.post(onComplete);
            }
        }, "OG-TTS-Roger").start();
    }

    private boolean startHostPingIfDue(String reason, boolean ttsFailure) {
        if (gatewayShuttingDown || !hasRadioAdapter()
                || hostPingActive || playbackPttActive || zelloPttDown || zelloMessageInActive
                || zelloMessageOutActive || receiveDetected || rogerTonePlaying || hourlyAnnouncementActive) {
            logDiagnostic("HOST-PING", "Életjel kihagyva: az USB nem elérhető vagy a rádió foglalt. Ok=" + reason);
            return false;
        }
        long now = System.currentTimeMillis();
        long lastPing = gatewayPrefs.getLong(PREF_LAST_HOST_PING_WALL_MS, 0L);
        long sinceLastPing = lastPing <= 0L ? Long.MAX_VALUE : Math.max(0L, now - lastPing);
        if (sinceLastPing < HOST_PING_INTERVAL_MS) {
            long remaining = HOST_PING_INTERVAL_MS - sinceLastPing;
            logDiagnostic("HOST-PING", "Életjel kihagyva: 60 perces korlát aktív; hátralévő idő=" + Math.max(1L, (remaining + 59999L) / 60000L) + " perc. Ok=" + reason);
            return false;
        }
        try {
            sendRadioPtt(true, ttsFailure ? "TTS-hiba utáni Host Ping" : "60 perces Host Ping");
            hostPingActive = true;
            gatewayPrefs.edit().putLong(PREF_LAST_HOST_PING_WALL_MS, now).apply();
            logDiagnostic("HOST-PING", (ttsFailure
                    ? "TTS-hiba után " : "60 perc adásmentes idő után ")
                    + "500 ms-os PTT-életjel indul (hang és Roger nélkül). Ok=" + reason);
            handler.postDelayed(hostPingRelease, HOST_PING_PULSE_MS);
            return true;
        } catch (Exception e) {
            logDiagnostic("HOST-PING-HIBA", "Az életjel nem küldhető: " + e.getMessage());
            return false;
        }
    }

    private void sendHostPingForTtsFailure(String reason) {
        // A TTS-hibák is kérhetnek USB-életjelet, de a közös időbélyeg miatt
        // legfeljebb egy Host Ping történhet bármely gördülő 60 perces időszakban.
        startHostPingIfDue(reason, true);
    }

    private void abortHourlyAnnouncementForExternalActivity(String reason) {
        if (!hourlyAnnouncementActive) return;
        logDiagnostic("STATION-ID", "A bemondás megszakítva külső adás miatt: " + reason);
        if (hourlyTts != null) hourlyTts.stop();
        finishHourlyAnnouncement("Bemondás megszakítva: " + reason, false);
    }

    private void finishHourlyAnnouncement(String reason, boolean success) {
        finishHourlyAnnouncement(reason, success, true);
    }

    private void finishHourlyAnnouncement(String reason, boolean success, boolean retryOnFailure) {
        if (!hourlyAnnouncementActive) return;
        hourlyAnnouncementActive = false;
        gatewayPrefs.edit().putLong(PREF_LAST_TX_WALL_MS, System.currentTimeMillis())
                .putBoolean(PREF_RADIO_TX_ACTIVE, false).apply();
        releaseHourlyTtsWakeLock();
        releaseHourlySpeechPlayer();
        if (pendingHourlySpeechFile != null) { pendingHourlySpeechFile.delete(); pendingHourlySpeechFile = null; }
        try {
            if (hasRadioAdapter()) sendRadioPtt(false, "Óránkénti bemondás utáni RTS-felengedés");
        } catch (Exception e) {
            logDiagnostic("STATION-ID-HIBA", "RTS felengedési hiba a bemondás után: " + e.getMessage());
            if (!isBleRadioActive()) requestUsbRecovery("Állomásazonosító utáni RTS-felengedési hiba");
        }
        logDiagnostic(success ? "STATION-ID" : "STATION-ID-HIBA", reason + (success ? "; rádió vételi készenlétbe állítva." : "; RTS felengedve."));
        lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
        gatewayPrefs.edit().putLong(PREF_LAST_TX_WALL_MS, System.currentTimeMillis()).apply();
        if (!success && (reason == null || !reason.toLowerCase(java.util.Locale.ROOT).contains("tts"))) sendHostPingForTtsFailure(reason);
        if (hourlyAnnouncementEnabled || weatherAnnouncementEnabled) {
            if (success) {
                handler.removeCallbacks(hourlyAnnouncementDue);
                handler.postDelayed(hourlyAnnouncementDue, HOST_PING_INTERVAL_MS);
                logDiagnostic("STATION-ID", "Sikeres adás után új 60 perces időzítő indul.");
            } else if (retryOnFailure) {
                scheduleHourlyAnnouncementRetry("sikertelen vagy megszakított bemondás után: " + reason);
            } else {
                handler.removeCallbacks(hourlyAnnouncementDue);
                handler.postDelayed(hourlyAnnouncementDue, HOST_PING_INTERVAL_MS);
                logDiagnostic("STATION-ID", "Hiba után nincs rövid újrapróbálkozás; a következő kísérlet a rendes 60 perces ciklusban lesz.");
            }
        }
        updateButtons();
    }

    private void showStationIdSettingsDialog() {
        if (papagajModeActive) { Toast.makeText(this, "Papagáj módban az állomásazonosító nem használható.", Toast.LENGTH_SHORT).show(); return; }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, dp(8));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(panel);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        CheckBox enabled = new CheckBox(this);
        enabled.setText(tr("Óránkénti automatikus bemondás"));
        enabled.setTextColor(Color.WHITE);
        enabled.setChecked(hourlyAnnouncementEnabled);
        panel.addView(enabled);

        TextView label = new TextView(this);
        label.setText(tr("Állomásazonosító szöveg"));
        label.setTextColor(Color.rgb(255, 145, 45));
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setPadding(0, dp(12), 0, dp(4));
        panel.addView(label);

        EditText text = new EditText(this);
        text.setTextColor(Color.WHITE);
        text.setHintTextColor(Color.GRAY);
        text.setHint(tr("Add meg a bemondandó szöveget…"));
        text.setText(getStationAnnouncementText());
        text.setSingleLine(false);
        text.setMinLines(2);
        text.setMaxLines(4);
        text.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(STATION_ID_MAX_CHARS)});
        text.setTextSize(15);
        panel.addView(text, new LinearLayout.LayoutParams(-1, -2));

        TextView hint = new TextView(this);
        hint.setText(tr("Legfeljebb 160 karakter. A próba a telefon hangszóróján, USB-adapter nélkül szólal meg. Az automatikus rádiós bemondáshoz csatlakoztatott USB-UART adapter szükséges; az utolsó adás végétől 60 perc után indul."));
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(12);
        hint.setPadding(0, dp(10), 0, dp(4));
        panel.addView(hint);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setPadding(0, dp(8), 0, 0);
        root.addView(actions, new LinearLayout.LayoutParams(-1, -2));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr("Óránkénti állomásazonosító"))
                .setView(root)
                .create();

        android.view.View.OnClickListener cancel = v -> dialog.dismiss();
        android.view.View.OnClickListener save = v -> {
            boolean wasEnabled = hourlyAnnouncementEnabled;
            hourlyAnnouncementEnabled = enabled.isChecked();
            String announcementText = text.getText().toString().trim();
            gatewayPrefs.edit().putBoolean(PREF_STATION_ID_ENABLED, hourlyAnnouncementEnabled)
                    .putString(PREF_STATION_ID_TEXT, announcementText).apply();
            if (hourlyAnnouncementEnabled && announcementText.isEmpty()) {
                hourlyAnnouncementEnabled = false;
                gatewayPrefs.edit().putBoolean(PREF_STATION_ID_ENABLED, false).apply();
                if (!weatherAnnouncementEnabled) handler.removeCallbacks(hourlyAnnouncementDue);
                Toast.makeText(this, tr("A bemondás szövege nem lehet üres."), Toast.LENGTH_LONG).show();
                return;
            }
            refreshTtsSettingStatusButtons();
            if (hourlyAnnouncementEnabled) {
                if (hourlyTts == null) initializeHourlyTts(); else applyHourlyTtsLanguage();
                if (!wasEnabled) scheduleHourlyAnnouncementFromNow("beállítás engedélyezése");
                else logDiagnostic("STATION-ID", "Állomásazonosító-beállítások mentve; a meglévő időzítés megmaradt.");
                if (hostPingActive) {
                    handler.removeCallbacks(hostPingRelease);
                    hostPingActive = false;
                    try { if (hasRadioAdapter()) sendRadioPtt(false, "Host Ping leállítása Station ID bekapcsolásakor"); } catch (Exception ignored) { }
                }
                logDiagnostic("STATION-ID", "Óránkénti állomásazonosító BE; életjel-ping kikapcsolva.");
            } else {
                if (!weatherAnnouncementEnabled) handler.removeCallbacks(hourlyAnnouncementDue);
                if (!weatherAnnouncementEnabled) {
                    if (hourlyTts != null) hourlyTts.stop();
                    if (hourlyAnnouncementActive) finishHourlyAnnouncement("Minden automatikus TTS-funkció kikapcsolva", false);
                    lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
                }
                logDiagnostic("STATION-ID", "Óránkénti állomásazonosító KI; Weather="
                        + (weatherAnnouncementEnabled ? "BE" : "KI") + ".");
            }
            dialog.dismiss();
        };
        android.widget.Button testButton = new android.widget.Button(this);
        testButton.setText(tr("Próba bemondás"));
        testButton.setOnClickListener(v -> {
            String testText = text.getText().toString().trim();
            if (testText.isEmpty()) {
                Toast.makeText(this, tr("A bemondás szövege nem lehet üres."), Toast.LENGTH_LONG).show();
                return;
            }
            if (testText.length() > STATION_ID_MAX_CHARS) return;
            gatewayPrefs.edit().putString(PREF_STATION_ID_TEXT, testText).apply();
            if (hourlyTts == null || hourlyTtsInitializing) {
                hourlyManualTestPending = true;
                initializeHourlyTts();
            } else if (applyHourlyTtsLanguage()) speakLocalStationIdTest();
        });
        android.widget.Button cancelButton = new android.widget.Button(this);
        cancelButton.setText(tr("Mégse"));
        cancelButton.setOnClickListener(cancel);
        android.widget.Button saveButton = new android.widget.Button(this);
        saveButton.setText(tr("Mentés"));
        saveButton.setOnClickListener(save);
        testButton.setAllCaps(false);
        cancelButton.setAllCaps(false);
        saveButton.setAllCaps(false);
        actions.addView(testButton, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout secondaryActions = new LinearLayout(this);
        secondaryActions.setOrientation(LinearLayout.HORIZONTAL);
        secondaryActions.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams secondaryParams = new LinearLayout.LayoutParams(-1, -2);
        secondaryParams.topMargin = dp(6);
        actions.addView(secondaryActions, secondaryParams);
        LinearLayout.LayoutParams halfButton = new LinearLayout.LayoutParams(0, -2, 1f);
        halfButton.rightMargin = dp(4);
        secondaryActions.addView(cancelButton, halfButton);
        LinearLayout.LayoutParams otherHalfButton = new LinearLayout.LayoutParams(0, -2, 1f);
        otherHalfButton.leftMargin = dp(4);
        secondaryActions.addView(saveButton, otherHalfButton);

        dialog.setOnShowListener(d -> {
            styleDialogButtons(dialog);
            if (dialog.getWindow() != null) {
                int maxHeight = getResources().getDisplayMetrics().heightPixels - dp(96);
                dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(560)),
                        Math.min(maxHeight, dp(460)));
            }
        });
        dialog.show();
    }

    private void markRadioTxActivity(String reason, boolean transmitting) {
        if (hourlyAnnouncementActive) return;
        lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
        gatewayPrefs.edit().putLong(PREF_LAST_TX_WALL_MS, System.currentTimeMillis())
                .putBoolean(PREF_RADIO_TX_ACTIVE, transmitting).apply();
        if (hourlyAnnouncementEnabled || weatherAnnouncementEnabled) {
            handler.removeCallbacks(hourlyAnnouncementDue);
            handler.postDelayed(hourlyAnnouncementDue, HOST_PING_INTERVAL_MS);
            logDiagnostic("STATION-ID-IDŐZÍTŐ", "A 60 perces visszaszámlálás újraindult az adás eseménye után: " + reason);
        }
        handler.removeCallbacks(hostPingRelease);
        if (hostPingActive) {
            hostPingActive = false;
            logDiagnostic("HOST-PING", "Életjel megszakítva valódi adás miatt.");
        }
        logDiagnostic("HOST-PING", "Órás életjel-időzítő újraindítva: " + reason);
    }

    private void maybeRunHostPing() {
        // Ha legalább egy automatikus TTS-funkció aktív, normál esetben a sikeres
        // bemondás tartja életben az USB-t. Ping csak TTS-hiba esetén kérhető.
        if ((!scheduledStandbyActive && (hourlyAnnouncementEnabled || weatherAnnouncementEnabled)) || gatewayShuttingDown
                || hostPingActive || !hasRadioAdapter()
                || hourlyAnnouncementActive || playbackPttActive || zelloPttDown || zelloMessageInActive
                || zelloMessageOutActive || activePlaybackConfigurations > 0 || receiveDetected || rogerTonePlaying) return;
        long idle = SystemClock.elapsedRealtime() - lastRadioTxActivityElapsed;
        if (idle < HOST_PING_INTERVAL_MS) return;
        if (startHostPingIfDue("nincs aktív SID vagy Weather; 60 perc inaktivitás", false)) updateButtons();
    }

    private void openDriver(UsbSerialDriver driver) {
        if (isBleRadioActive()) {
            logDiagnostic("USB-FELISMERÉS", "USB-UART eszköz felismerve, de a BLE-UART az aktív rádióadapter; USB megnyitása későbbre halasztva.");
            return;
        }
        try {
            stopCtsPolling();
            synchronized (portLock) {
                if (port != null) {
                    try { port.close(); } catch (Exception ignored) {}
                    port = null;
                }
            }
            if (usbConnection != null) { usbConnection.close(); usbConnection = null; }
            android.hardware.usb.UsbDeviceConnection connection =
                    usbManager.openDevice(driver.getDevice());
            if (connection == null) {
                setStatus(tr("NINCS KAPCSOLAT"));
                logDiagnostic("USB-HIBA", "Nem sikerült megnyitni az USB-eszközt.");
                updateButtons();
                return;
            }
            android.hardware.usb.UsbDevice device = driver.getDevice();
            activeUsbDevice = device;
            activeUartBackend = usbUartEngine.findBackend(device.getVendorId(), device.getProductId());
            if (activeUartBackend == null) throw new IllegalStateException("Nincs regisztrált USB-UART backend ehhez az adapterhez");
            activeAdapterName = activeUartBackend.getProfile().getDisplayName();
            updateAdapterBadge(activeAdapterName, true);
            selectedPortNumber = 0; // first serial port
            UsbSerialPort p = usbUartEngine.openPort(activeUartBackend, driver, connection, 19200);
            usbConnection = connection;
            usbConnectCount++;
            consecutiveCtsErrors = 0;
            lastRadioTxActivityElapsed = SystemClock.elapsedRealtime();
            lastUsbEvent = activeAdapterName + " csatlakoztatva: " + device.getDeviceName();
            logDiagnostic("USB", lastUsbEvent + " VID:PID=" + String.format(java.util.Locale.US, "%04X:%04X", device.getVendorId(), device.getProductId()));
            logDiagnostic("USB", "Csatlakoztatáskori rövid TX/modemvonal-átmenet elfogadott; nem indít automatikus helyreállítást.");
            // The engine has already configured the UART and placed RTS in standby.
            synchronized (portLock) { port = p; }
            rts = rtsActiveLow;
            if (hourlyAnnouncementEnabled) scheduleHourlyAnnouncementRemaining("USB-interfész csatlakoztatása");
            ctsBaselineSet = false;
            ctsEdgeSeen = false;
            previousCts = null;
            pendingCts = null;
            pendingCtsSinceMs = 0L;
            changeCount = 0;
            deltaCtsSamples = 0;
            deltaDsrSamples = 0;
            deltaRiSamples = 0;
            deltaDcdSamples = 0;
            lastDeltaMask = -1;
            receiveDetected = false;
            lastCtsSnapshot = null;
            lastInputSnapshot = null;
            ctsStatus.setText(activeAdapterName + " CTS állapot: stabilizálás...\nRádióvétel: --");
            // Give the USB-UART bridge and radio interface time to settle before CTS polling.
            handler.postDelayed(() -> {
                if (port == p && usbConnection != null && !gatewayShuttingDown) {
                    if (isVoxHoldEnabled()) {
                        logDiagnostic("ENGINE", "USB stabilizáció befejeződött; VOX mód aktív, CTS-figyelés nem indul.");
                    } else {
                        logDiagnostic("ENGINE", "USB stabilizáció befejeződött; CTS-figyelés indul.");
                        startCtsPolling();
                    }
                }
            }, USB_POST_CONNECT_SETTLE_MS);
            android.hardware.usb.UsbDevice dev = driver.getDevice();
            usbPermissionPending = false;
            setStatus(tr("Interfész csatlakoztatva."));
            startFtdiUptime();
            startGatewayForegroundService();
            enableButtons(true);
            updateButtons();
        } catch (Exception e) {
            stopCtsPolling();
            synchronized (portLock) { port = null; }
            try { if (usbConnection != null) usbConnection.close(); } catch (Exception ignored) {}
            usbConnection = null;
            stopFtdiUptime();
            usbPermissionPending = false;
            setStatus(tr("NINCS KAPCSOLAT"));
            logDiagnostic("USB-HIBA", e.getClass().getSimpleName() + ": " + e.getMessage());
            enableButtons(false);
            updateButtons();
        }
    }

    private String bit(boolean value) { return value ? "HIGH" : "LOW"; }

    private String modemInputLevel(int statusByte, int mask) {
        if (statusByte < 0) return "N/A";
        return (statusByte & mask) != 0 ? "HIGH" : "LOW";
    }

    private void updateCtsDisplay(boolean validCts, String detail) {
        if (!hasRadioAdapter()) {
            ctsStatus.setText("● " + tr("NINCS KAPCSOLAT"));
            ctsStatus.setTextColor(Color.rgb(255, 145, 145));
            setStatusPanelBackground(ctsStatus, Color.rgb(67, 25, 28), Color.rgb(190, 65, 65));
            ctsStatus.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            modemStatus.setText(tr("Nincs aktív UART-adapter; a CTS vételi állapot nem olvasható."));
            return;
        }
        if (!validCts) {
            ctsStatus.setText(tr("● NINCS ÉRVÉNYES CTS-ADAT"));
            ctsStatus.setTextColor(Color.rgb(255, 145, 145));
            setStatusPanelBackground(ctsStatus, Color.rgb(67, 25, 28), Color.rgb(190, 65, 65));
        } else if (receiveDetected) {
            ctsStatus.setText(tr("● VÉTELEZ"));
            ctsStatus.setTextColor(Color.rgb(255, 170, 100));
            setStatusPanelBackground(ctsStatus, Color.rgb(74, 43, 20), Color.rgb(255, 132, 28));
        } else {
            ctsStatus.setText(tr("● KÉSZENLÉT"));
            ctsStatus.setTextColor(Color.rgb(100, 220, 140));
            setStatusPanelBackground(ctsStatus, Color.rgb(23, 62, 36), Color.rgb(91, 174, 88));
        }
        ctsStatus.setTypeface(Typeface.DEFAULT, Typeface.BOLD);

        modemStatus.setText(activeAdapterName + " CTS (aktív UART): "
                + (validCts ? bit(previousCts != null && previousCts) : "N/A")
                + "\nRX aktív szint: " + (receiveOnHigh ? "HIGH" : "LOW")
                + "\nCTS-szintváltások: " + changeCount
                + "\nZello PTT: " + (zelloPttDown ? "LENYOMVA" : "FELOLDVA")
                + "\n" + detail
                + (lastCtsError.isEmpty() ? "" : "\nHiba: " + lastCtsError));
    }

    private void sendZelloPtt(boolean down) {
        long pttRequestStarted = SystemClock.elapsedRealtime();
        if (down && ctsAcceptedEdgeElapsed > 0L) {
            long ctsToPtt = Math.max(0L, pttRequestStarted - ctsAcceptedEdgeElapsed);
            logDiagnostic("IDŐZÍTÉS", "Elfogadott CTS-él → Zello PTT broadcast-kérés: " + ctsToPtt + " ms");
            ctsAcceptedEdgeElapsed = 0L;
        }
        if (down && scheduledStandbyActive) {
            logDiagnostic("IDŐZÍTŐ", "Zello PTT tiltva: időzített üzemszünet aktív.");
            return;
        }
        String action = down ? "com.zello.ptt.down" : "com.zello.ptt.up";
        if (down && hourlyAnnouncementActive) abortHourlyAnnouncementForExternalActivity("rádiós vétel / CTS PTT");
        if (down) stopWeatherTtsForExternalActivity("rádiós vétel / CTS PTT");
        try {
            sendBroadcast(new Intent(action));
            zelloPttDown = down;
            long localTransitionElapsed = Math.max(0L, SystemClock.elapsedRealtime() - pttRequestStarted);
            logDiagnostic("IDŐZÍTÉS", "Zello PTT " + (down ? "lenyomás" : "elengedés")
                    + " broadcast elküldésétől a helyi állapotfrissítésig: " + localTransitionElapsed + " ms");
            markRadioTxActivity(down ? "CTS által indított Zello PTT kezdete" : "CTS által indított Zello PTT vége", down);
            zelloStatus.setText(tr("Zello PTT teszt: elküldve → ") + action
                    + "\nEz csak a broadcast elküldését jelzi, Zello-visszaigazolást nem.");
        } catch (Exception e) {
            zelloStatus.setText(tr("Zello broadcast hiba: ") + e.getClass().getSimpleName()
                    + ": " + e.getMessage());
        }
    }

    private void playRadioToZelloConfirmation() {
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
                Thread.sleep(250L);
                track.setVolume(1f); track.play();
                Thread.sleep(pcm.length * 1000L / ROGER_SAMPLE_RATE + 40L);
                Thread.sleep(250L);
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
        logDiagnostic("RÁDIÓ→ZELLO", "Rádiós adás vége; visszajelző hang: " + getRogerToneDisplayName(radioToZelloConfirmTone));
    }

    private void releaseZelloPttIfNeeded() {
        if (zelloPttDown) sendZelloPtt(false);
    }

    private void toggleRts() {
        if (scheduledStandbyActive) {
            Toast.makeText(this, "A Gateway időzített üzemszünetben van.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!hasRadioAdapter()) return;
        try {
            Boolean effectiveBleTransmit = isBleRadioActive() && bleUartEngine != null
                    ? bleUartEngine.getEffectiveRtsTransmit() : null;
            final boolean transmit = effectiveBleTransmit != null
                    ? !effectiveBleTransmit : (rts == rtsActiveLow);
            boolean synchronous = sendRadioPtt(transmit, transmit ? "Kézi RTS-adás kezdete" : "Kézi RTS-adás vége");
            markRadioTxActivity(transmit ? "Kézi RTS-adás kezdete" : "Kézi RTS-adás vége", transmit);
            if (synchronous) {
                updateButtons();
                appendRtsEvent();
            }
        } catch (Exception e) {
            setStatus("RTS hiba: " + e.getMessage());
        }
    }

    private void allOff() {
        handler.removeCallbacks(releasePlaybackRts);
        handler.removeCallbacks(releasePlaybackRtsOnMessageIdle);
        playbackGeneration++;
        scheduledReleaseGeneration = -1L;
        playbackPttActive = false;
        activePlaybackConfigurations = 0;
        try {
            boolean synchronous = hasRadioAdapter() && sendRadioPtt(false, "ALL OFF");
            boolean standbyLevel = rtsActiveLow;
            boolean changed = synchronous && rts != standbyLevel;
            if (synchronous) rts = standbyLevel;
            if (rtsButton != null) updateButtons();
            if (changed) appendRtsEvent();
        } catch (Exception e) { setStatus("Kikapcsolási hiba: " + e.getMessage()); }
    }

    private void updateButtons() {
        refreshModeDependentUi();
        boolean interfaceConnected = hasRadioAdapter();

        if (rtsButton != null) {
            rtsButton.setEnabled(interfaceConnected);
            if (interfaceConnected) {
                rtsButton.setText((rts ? "RTS HIGH" : "RTS LOW")
                        + (rts == rtsActiveLow ? " – VÉTELI KÉSZENLÉT" : " – RÁDIÓ ADÁS (PTT)"));
            } else {
                rtsButton.setText(tr("RTS: NINCS KAPCSOLAT"));
            }
        }

        if (ctsStatus != null && !interfaceConnected) {
            ctsStatus.setText("● " + tr("NINCS KAPCSOLAT"));
            ctsStatus.setTextColor(Color.rgb(255, 145, 145));
            setStatusPanelBackground(ctsStatus, Color.rgb(67, 25, 28), Color.rgb(190, 65, 65));
            applyMainIndicatorStyle(ctsStatus);
            ctsStatus.setTextColor(Color.rgb(255, 145, 145));
            setStatusPanelBackground(ctsStatus, Color.rgb(67, 25, 28), Color.rgb(190, 65, 65));
        }
        if (rtsStatus != null) {
            if (!interfaceConnected) {
                rtsStatus.setText("● " + tr("NINCS KAPCSOLAT"));
                applyMainIndicatorStyle(rtsStatus);
                rtsStatus.setTextColor(Color.rgb(255, 145, 145));
                setStatusPanelBackground(rtsStatus, Color.rgb(67, 25, 28), Color.rgb(190, 65, 65));
            } else {
                boolean standby = (rts == rtsActiveLow);
                rtsStatus.setText(standby
                        ? tr("● KÉSZENLÉT")
                        : tr("● AKTÍV"));
                rtsStatus.setTextColor(standby
                        ? Color.rgb(100, 220, 140)
                        : Color.rgb(255, 170, 100));
                setStatusPanelBackground(rtsStatus,
                        standby ? Color.rgb(23, 62, 36) : Color.rgb(74, 43, 20),
                        standby ? Color.rgb(91, 174, 88) : Color.rgb(255, 132, 28));
                applyMainIndicatorStyle(rtsStatus);
                if (!standby) {
                    rtsStatus.setTextColor(Color.rgb(255, 170, 100));
                    setStatusPanelBackground(rtsStatus, Color.rgb(74, 43, 20), Color.rgb(255, 132, 28));
                }
            }
        }
    }

    private void appendRtsEvent() {
        String rtsDescription = "RTS=" + bit(rts) + " | " + (rts == rtsActiveLow ? "VÉTELI KÉSZENLÉT" : "PTT/ADÁS");
        lastRtsEvent = rtsDescription;
        if (rts == rtsActiveLow) rtsStandbyCount++; else rtsTxCount++;
        logDiagnostic("RTS", rtsDescription);
        if (eventLog == null) return;
        String stamp = new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault())
                .format(new java.util.Date());
        String oldText = eventLog.getText().toString();
        eventLog.setText(stamp + "  RTS kimenet=" + bit(rts)
                + " | " + (rts == rtsActiveLow ? "VÉTELI KÉSZENLÉT" : "PTT/ADÁS") + "\n" + oldText);
    }

    private void enableButtons(boolean enabled) {
        if (rtsButton != null) rtsButton.setEnabled(enabled);
    }

    private void registerVoxHeadsetDeviceCallback() {
        if (audioManager == null || Build.VERSION.SDK_INT < 23) return;
        voxHeadsetDeviceCallback = new AudioDeviceCallback() {
            @Override public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
                updateVoxHeadsetStatus();
            }
            @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                updateVoxHeadsetStatus();
            }
        };
        audioManager.registerAudioDeviceCallback(voxHeadsetDeviceCallback, handler);
    }

    private boolean isWiredHeadsetInputConnected() {
        if (audioManager == null || Build.VERSION.SDK_INT < 23) return false;
        AudioDeviceInfo[] inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS);
        for (AudioDeviceInfo device : inputs) {
            if (!device.isSource()) continue;
            int type = device.getType();
            // Wired analog headset or wired USB headset microphone input.
            if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                    || type == AudioDeviceInfo.TYPE_USB_HEADSET) return true;
        }
        return false;
    }

    private void updateVoxHeadsetStatus() {
        if (status == null || !isVoxHoldEnabled()) return;
        boolean connected = isWiredHeadsetInputConnected();
        status.setText(connected
                ? "● " + tr("VOX kábel csatlakoztatva")
                : "● " + tr("VOX kábel nincs csatlakoztatva"));
        applyMainIndicatorStyle(status);
        status.setTextColor(connected
                ? Color.rgb(100, 220, 140)
                : Color.rgb(255, 145, 145));
        setStatusPanelBackground(status,
                connected ? Color.rgb(23, 62, 36) : Color.rgb(67, 25, 28),
                connected ? Color.rgb(91, 174, 88) : Color.rgb(190, 65, 65));
    }

    private void setStatus(String message) {
        if (isVoxHoldEnabled()) {
            updateVoxHeadsetStatus();
            return;
        }
        if (status != null) {
            boolean connected = hasRadioAdapter()
                    && message != null && (message.toLowerCase(java.util.Locale.ROOT).contains("connected")
                    || message.toLowerCase(java.util.Locale.ROOT).contains("csatlakoztatva")
                    || message.toLowerCase(java.util.Locale.ROOT).contains("verbunden")
                    || message.toLowerCase(java.util.Locale.ROOT).contains("подключ"));
            boolean disconnected = !hasRadioAdapter();
            boolean error = disconnected || (message != null
                    && (message.contains("hiba") || message.contains("HIBA")
                    || message.contains("megtagadva") || message.contains("Nem található")));
            if (disconnected && !connected) {
                status.setText("● " + tr("NINCS KAPCSOLAT"));
                applyMainIndicatorStyle(status);
                status.setTextColor(Color.rgb(255, 145, 145));
                setStatusPanelBackground(status, Color.rgb(67, 25, 28), Color.rgb(190, 65, 65));
            } else {
                status.setText((connected || error ? "● " : "") + message);
                applyMainIndicatorStyle(status);
                if (connected) {
                    status.setTextColor(Color.rgb(100, 220, 140));
                    setStatusPanelBackground(status, Color.rgb(23, 62, 36), Color.rgb(91, 174, 88));
                } else if (error) {
                    status.setTextColor(Color.rgb(255, 145, 145));
                    setStatusPanelBackground(status, Color.rgb(67, 25, 28), Color.rgb(190, 65, 65));
                } else {
                    status.setTextColor(Color.WHITE);
                    setStatusPanelBackground(status, Color.rgb(25, 29, 33), Color.rgb(255, 112, 0));
                }
            }
        }
    }

    private void stopGatewayAndExit() {
        if (gatewayShuttingDown) return;
        gatewayShuttingDown = true;

        // Stop future reconnect/poll work first.
        handler.removeCallbacks(usbReconnectWatchdog);
        handler.removeCallbacks(hostHealthWatchdog);
        handler.removeCallbacks(hostPingRelease);
        handler.removeCallbacks(releasePlaybackRts);
        stopCtsPolling();
        playbackMonitoringEnabled = false;
        stopVoxHoldTone("Gateway leállítása");

        // Release Zello PTT and place the radio in receive standby before closing USB.
        releaseZelloPttIfNeeded();
        try {
            if (hasRadioAdapter()) setRtsFromPlayback(false, "Leállítás: rádió vételi készenlét");
        } catch (Exception ignored) { }

        if (playbackMonitor != null) {
            try { playbackMonitor.stop(); } catch (Exception ignored) { }
            playbackMonitor = null;
        }

        synchronized (portLock) {
            try { if (port != null) port.close(); } catch (Exception ignored) { }
            port = null;
            try { if (usbConnection != null) usbConnection.close(); } catch (Exception ignored) { }
            usbConnection = null;
            stopFtdiUptime();
        }

        try { unregisterReceiver(permissionReceiver); } catch (Exception ignored) { }
        try { unregisterReceiver(zelloMessageStateReceiver); } catch (Exception ignored) { }
        if (usbReceiverRegistered) {
            try { unregisterReceiver(usbConnectionReceiver); } catch (Exception ignored) { }
            usbReceiverRegistered = false;
        }

        if (bleUartEngine != null) {
            bleUartEngine.close();
            synchronized (MainActivity.class) { bleUartEngine = null; }
        }
        stopService(new Intent(this, GatewayKeepAliveService.class));
        // Close the gateway task completely and remove it from Recents.
        // Android may keep the now-idle process cached, but no Activity or service remains running.
        finishAndRemoveTask();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BLE_PERMISSIONS) {
            gatewayPrefs.edit().putBoolean("ble_permission_requested", true).apply();
            boolean granted = hasBleRuntimePermissions();
            boolean resumeScan = bleScanPendingAfterPermission;
            boolean fromGuide = blePermissionRequestedFromGuide;
            boolean resumeBootReconnect = bootBleReconnectPendingAfterPermission;
            bleScanPendingAfterPermission = false;
            blePermissionRequestedFromGuide = false;
            bootBleReconnectPendingAfterPermission = false;
            if (!granted) {
                Toast.makeText(this, tr("A BLE-UART használatához Bluetooth-engedély szükséges."), Toast.LENGTH_LONG).show();
            }
            if (resumeBootReconnect && granted) {
                startBootBleReconnect();
            } else if (fromGuide && permissionGuideActive) {
                showPermissionGuideStep(4);
            } else if (resumeScan && granted) {
                startBleUartScan();
            }
            return;
        }
        if (requestCode == REQUEST_PAPAGAJ_AUDIO_PERMISSION) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (permissionGuideActive) {
                if (!granted) {
                    logDiagnostic("ENGEDÉLY-HIBA", "A mikrofonengedélyt az első indítási engedélyezésnél nem adták meg.");
                    Toast.makeText(this, tr("A mikrofonengedély nélkül a Papagáj mód nem tud rádióhangot rögzíteni."), Toast.LENGTH_LONG).show();
                } else {
                    logDiagnostic("ENGEDÉLY", "Mikrofonengedély megadva.");
                }
                showPermissionGuideStep(2);
                return;
            }
            if (granted) {
                if (pendingPapagajCodeKey != null) {
                    String key = pendingPapagajCodeKey;
                    pendingPapagajCodeKey = null;
                    startPapagajDtmfLearning(key);
                } else startPapagajMode();
            } else {
                pendingPapagajCodeKey = null;
                Toast.makeText(this, "A Papagáj módhoz mikrofonengedély szükséges.", Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode == REQUEST_WEATHER_LOCATION) {
            gatewayPrefs.edit().putBoolean(PREF_WEATHER_LOCATION_PERMISSION_REQUESTED, true).apply();
            weatherLocationPermissionDialogShowing = false;
            boolean granted = hasWeatherLocationPermission();
            boolean fetchAfterGrant = weatherFetchAfterPermission;
            weatherFetchAfterPermission = false;
            if (!granted) {
                logDiagnostic("WEATHER-HIBA", "Helymeghatározási engedély megtagadva; az időjárás-bemondás a következő órás ciklusig vár.");
                Toast.makeText(this, tr("A helymeghatározási engedély nélkül az időjárás nem kérhető le."), Toast.LENGTH_LONG).show();
            } else if (fetchAfterGrant) {
                requestWeatherLocation();
            } else {
                logDiagnostic("WEATHER", "Helymeghatározási engedély megadva; az automatikus időjárás-bemondás a következő ütemezett ciklusban használja.");
            }
            return;
        }
        if (requestCode == REQUEST_GATEWAY_NOTIFICATION_PERMISSION) {
            handler.postDelayed(() -> {
                if (hasNotificationPermission() && notificationsEnabled()) {
                    showPermissionGuideStep(3);
                } else {
                    new AlertDialog.Builder(this)
                            .setTitle(tr("Értesítések"))
                            .setMessage(tr("Az értesítési engedély nem lett megadva. A Gateway működhet, de az állapotjelző értesítés nem lesz látható. Az engedélyt később az alkalmazás beállításaiban kapcsolhatod be."))
                            .setPositiveButton(tr("BEÁLLÍTÁSOK MEGNYITÁSA"), (d, w) -> {
                                try {
                                    Intent i = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                                    i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
                                    startActivity(i);
                                } catch (Exception ignored) { openAppDetailsSettings(); }
                                permissionGuideResumeStep = 3;
                            })
                            .setNegativeButton(tr("KÉSŐBB"), (d, w) -> showPermissionGuideStep(3))
                            .show();
                }
            }, 250L);
            return;
        }
        if (requestCode == REQUEST_ROLLBACK_STORAGE_PERMISSION) {
            String url = pendingRollbackApkUrlAfterPermission;
            String version = pendingRollbackVersion;
            pendingRollbackApkUrlAfterPermission = null;
            if (url == null) return;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                handler.post(() -> downloadRollbackApk(url, version));
            } else {
                pendingRollbackVersion = "";
                showDownloadError("A korábbi APK nyilvános Letöltések mappába mentéséhez tárhelyengedély szükséges.");
            }
        }
    }

    @Override protected void onPause() {
        // The gateway must continue while the screen is off or Zello is foreground.
        if (zelloPackageReceiverRegistered) {
            try { unregisterReceiver(zelloPackageReceiver); } catch (Exception ignored) { }
            zelloPackageReceiverRegistered = false;
        }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (weatherLocationSettingsPending) {
            weatherLocationSettingsPending = false;
            boolean fetchAfterSettings = weatherFetchAfterLocationSettings || weatherFetchAfterPermission;
            weatherFetchAfterLocationSettings = false;
            weatherFetchAfterPermission = false;
            if (hasWeatherLocationPermission() && weatherAnnouncementEnabled) {
                if (isWeatherLocationProviderEnabled()) {
                    logDiagnostic("WEATHER", "A helymeghatározás elérhető az Android beállításaiból visszatérve.");
                    if (fetchAfterSettings) handler.postDelayed(this::requestWeatherLocation, 300L);
                } else if (hasCachedWeatherLocation()) {
                    logDiagnostic("WEATHER", "A helymeghatározás továbbra is ki van kapcsolva, de mentett helyadat elérhető; az időjárás a gyorsítótárból kérhető le.");
                    if (fetchAfterSettings) handler.postDelayed(this::requestWeatherLocation, 300L);
                } else {
                    logDiagnostic("WEATHER-HIBA", "A helymeghatározási szolgáltatás továbbra is ki van kapcsolva, és nincs mentett helyadat.");
                    handler.postDelayed(() -> showWeatherLocationServicesPrompt(
                            fetchAfterSettings ? "időjárás lekérése" : "alkalmazásindítás"), 300L);
                }
            } else {
                logDiagnostic("WEATHER-HIBA", "A helymeghatározási engedély továbbra sincs megadva az Android beállításaiban.");
            }
        }
        if (bleScanPendingAfterSettings) {
            bleScanPendingAfterSettings = false;
            if (hasBleRuntimePermissions()) handler.postDelayed(this::startBleUartScan, 350L);
            else Toast.makeText(this, tr("A Bluetooth-engedély továbbra sincs megadva."), Toast.LENGTH_LONG).show();
        }
        if (bootBleReconnectPendingAfterPermission && hasBleRuntimePermissions()) {
            bootBleReconnectPendingAfterPermission = false;
            handler.postDelayed(this::startBootBleReconnect, 350L);
        }
        if (permissionGuideResumeStep >= 0) {
            final int next = permissionGuideResumeStep;
            permissionGuideResumeStep = -1;
            handler.postDelayed(() -> showPermissionGuideStep(next), 350L);
        }
        // Refresh immediately on return from Play Store / installer.
        updateZelloConnectionStatus(zelloConnectionStatusView);
        // React to package install/removal/replacement while this screen is visible.
        if (!zelloPackageReceiverRegistered) {
            IntentFilter packageFilter = new IntentFilter();
            packageFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
            packageFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
            packageFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
            packageFilter.addDataScheme("package");
            try {
                registerReceiverCompat(zelloPackageReceiver, packageFilter, true);
                zelloPackageReceiverRegistered = true;
            } catch (Exception ignored) { }
        }
        if (pendingApkUrlAfterPermission != null
                && (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls())) {
            String url = pendingApkUrlAfterPermission;
            pendingApkUrlAfterPermission = null;
            handler.postDelayed(() -> downloadUpdateApk(url), 350L);
            return;
        }
        if (pendingApkDownloadId > 0) {
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            DownloadManager.Query query = new DownloadManager.Query().setFilterById(pendingApkDownloadId);
            Cursor cursor = manager.query(query);
            if (cursor != null) {
                try {
                    if (cursor.moveToFirst()) {
                        int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                        int downloadStatus = statusIndex >= 0 ? cursor.getInt(statusIndex) : -1;
                        if (downloadStatus == DownloadManager.STATUS_SUCCESSFUL) {
                            Uri apkUri = manager.getUriForDownloadedFile(pendingApkDownloadId);
                            pendingApkDownloadId = -1L;
                            if (apkUri != null) {
                                String downloadedVersion = pendingApkVersion;
                                pendingApkVersion = "";
                                showUpdateReadyDialog(apkUri, downloadedVersion);
                            } else showDownloadError("A letöltött APK nem található.");
                        } else if (downloadStatus == DownloadManager.STATUS_FAILED) {
                            int reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                            int reason = reasonIndex >= 0 ? cursor.getInt(reasonIndex) : -1;
                            pendingApkDownloadId = -1L;
                            showDownloadError("A letöltés sikertelen. Letöltéskezelő hibakód: " + reason);
                        }
                    }
                } finally { cursor.close(); }
            }
        }
    }

    @Override protected void onDestroy() {
        if (papagajAudioEngine != null) stopPapagajMode();
        clearWeatherLocationRequest();
        if (hourlyAnnouncementActive) finishHourlyAnnouncement("Activity újralétrehozása vagy bezárása", false);
        handler.removeCallbacks(hourlyAnnouncementDue);
        if (hourlyTts != null) { hourlyTts.stop(); hourlyTts.shutdown(); hourlyTts = null; }
        if (weatherTts != null) { weatherTts.stop(); weatherTts.shutdown(); weatherTts = null; }
        if (weatherEngine != null) { weatherEngine.shutdown(); weatherEngine = null; }
        handler.removeCallbacks(uptimeTicker);
        // Do not tear down USB/PTT/audio monitoring when the UI is dismissed.
        // The foreground service keeps this process alive; explicit safe shutdown
        // is provided by Android's service stop action in a later maintenance build.
        handler.removeCallbacks(usbReconnectWatchdog);
        handler.removeCallbacks(hostHealthWatchdog);
        // Keep an already running 500 ms Host Ping release alive across Activity recreation.
        if (!hostPingActive) handler.removeCallbacks(hostPingRelease);
        if (audioManager != null && voxHeadsetDeviceCallback != null && Build.VERSION.SDK_INT >= 23) {
            try { audioManager.unregisterAudioDeviceCallback(voxHeadsetDeviceCallback); } catch (Exception ignored) { }
            voxHeadsetDeviceCallback = null;
        }
        try { unregisterReceiver(updateDownloadReceiver); } catch (Exception ignored) {}
        try { unregisterReceiver(permissionReceiver); } catch (Exception ignored) {}
        try { unregisterReceiver(zelloMessageStateReceiver); } catch (Exception ignored) {}
        try { unregisterReceiver(gatewayScheduleReceiver); } catch (Exception ignored) {}
        if (usbReceiverRegistered) { try { unregisterReceiver(usbConnectionReceiver); } catch (Exception ignored) {} usbReceiverRegistered = false; }
        super.onDestroy();
    }

    private void setGatewayMicrophoneForeground(boolean enabled) {
        try {
            Intent service = new Intent(this, GatewayKeepAliveService.class);
            service.setAction(enabled
                    ? "com.videotourzala.zellogateway.PAPAGAJ_MICROPHONE_ON"
                    : "com.videotourzala.zellogateway.PAPAGAJ_MICROPHONE_OFF");

            // VOX Papagaj drives the radio acoustically through the pilot tone;
            // it does not require USB permission or a connected-device FGS type.
            // Non-VOX Papagaj continues to use the existing USB/RTS path.
            boolean usbReady = isBleRadioActive() || (port != null && activeUartBackend != null
                    && activeUsbDevice != null && usbManager != null && usbManager.hasPermission(activeUsbDevice));
            boolean connectedDeviceRequired = usbReady && (!enabled || !isVoxHoldEnabled());
            service.putExtra("connected_device_active", connectedDeviceRequired);

            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
            logDiagnostic("PAPAGAJ-POWER", "Mikrofonos előtérszolgáltatás "
                    + (enabled ? "aktiválási" : "kikapcsolási")
                    + " kérés elküldve; VOX=" + isVoxHoldEnabled()
                    + ", UART/connectedDevice=" + connectedDeviceRequired);
        } catch (Exception e) {
            logDiagnostic("PAPAGAJ-POWER-HIBA", "Mikrofonos előtérszolgáltatás állítása sikertelen: " + e.getMessage());
        }
    }

    private void setZelloVoxForegroundService(boolean enabled) {
        try {
            if (!enabled && !GatewayKeepAliveService.isServiceActive) return;
            Intent service = new Intent(this, GatewayKeepAliveService.class);
            service.setAction(enabled
                    ? "com.videotourzala.zellogateway.ZELLO_VOX_ON"
                    : "com.videotourzala.zellogateway.ZELLO_VOX_OFF");
            boolean usbReady = isBleRadioActive() || (port != null && usbConnection != null && activeUartBackend != null
                    && activeUsbDevice != null && usbManager != null && usbManager.hasPermission(activeUsbDevice));
            service.putExtra("connected_device_active", !enabled && usbReady);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
        } catch (Exception e) {
            logDiagnostic("VOX-ÉRTESÍTÉS-HIBA", "Állandó VOX értesítés indítása/frissítése sikertelen: " + e.getMessage());
        }
    }

    private void startGatewayForegroundService() {
        Intent service = new Intent(this, GatewayKeepAliveService.class);
        try {
            // Start only after USB permission has been granted and the serial
            // device is open. Android 14+ requires a connected-device FGS
            // prerequisite before the service calls startForeground().
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
        } catch (Exception e) {
            logDiagnostic("FGS-HIBA", e.getClass().getSimpleName() + ": " + e.getMessage());
            appendAudioLog("Háttérszolgáltatás nem indítható: " + e.getMessage());
        }
    }
}
