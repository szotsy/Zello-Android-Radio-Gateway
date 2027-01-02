package com.videotourzala.zellogateway;

import android.app.Application;
import android.content.Context;
import android.os.Build;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.BufferedReader;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.text.ParsePosition;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Persistent, asynchronous diagnostic event logger. */
public final class DiagnosticLogger {
    private static final long MAX_FILE_BYTES = 2L * 1024L * 1024L;
    private static final long RETENTION_MS = 14L * 24L * 60L * 60L * 1000L;
    private final File directory;
    private final String sessionId = UUID.randomUUID().toString();
    private final int processId;
    private final String processName;
    private final String serviceInstanceId;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Orfeusz-Diagnostic-Writer");
        t.setDaemon(true);
        return t;
    });

    public DiagnosticLogger(Context context) {
        this(context, "unknown");
    }

    public DiagnosticLogger(Context context, String serviceInstanceId) {
        directory = new File(context.getFilesDir(), "diagnostics");
        this.processId = android.os.Process.myPid();
        String currentProcessName = null;
        if (Build.VERSION.SDK_INT >= 28) currentProcessName = Application.getProcessName();
        if (currentProcessName == null || currentProcessName.isEmpty())
            currentProcessName = context.getApplicationInfo().processName;
        this.processName = currentProcessName == null ? "unknown" : currentProcessName;
        this.serviceInstanceId = serviceInstanceId == null ? "unknown" : serviceInstanceId;
        if (!directory.exists()) directory.mkdirs();
        pruneOldFiles();
    }

    public String getSessionId() { return sessionId; }

    public void log(String category, String message) {
        final String line = timestamp() + " [" + safe(category) + "] [session=" + sessionId
                + "] [pid=" + processId + "] [process=" + safe(processName)
                + "] [service=" + safe(serviceInstanceId) + "] " + safe(message) + "\n";
        writer.execute(() -> {
            try {
                File file = dailyFile();
                if (file.exists() && file.length() >= MAX_FILE_BYTES) {
                    file = new File(directory, date() + "_" + System.currentTimeMillis() + ".log");
                }
                try (BufferedWriter out = new BufferedWriter(new FileWriter(file, true))) {
                    out.write(line);
                    out.flush();
                }
            } catch (IOException ignored) {
                // Logging must never crash or block gateway control.
            }
        });
    }

    public void flush() {
        try { writer.submit(() -> {}).get(3, java.util.concurrent.TimeUnit.SECONDS); }
        catch (Exception ignored) {}
    }

    /** Returns the persistent log file for the current local day. */
    public File getTodayLogFile() { return dailyFile(); }

    /**
     * Builds a chronological, rolling 24-hour export across daily and size-rotated
     * log files. The export is based on each event timestamp, not the file date.
     */
    public String getRolling24HourLogText() throws IOException {
        final long now = System.currentTimeMillis();
        final long cutoff = now - 24L * 60L * 60L * 1000L;
        final SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);
        parser.setLenient(false);
        final SimpleDateFormat headerFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        final TreeMap<Long, ArrayList<String>> entries = new TreeMap<>();

        for (File file : getLogFiles()) {
            if (file == null || !file.isFile()) continue;
            try (BufferedReader in = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.length() < 23) continue;
                    ParsePosition position = new ParsePosition(0);
                    Date parsed = parser.parse(line, position);
                    if (parsed == null || position.getIndex() != 23) continue;
                    long eventTime = parsed.getTime();
                    if (eventTime < cutoff || eventTime > now) continue;
                    ArrayList<String> sameTime = entries.get(eventTime);
                    if (sameTime == null) {
                        sameTime = new ArrayList<>();
                        entries.put(eventTime, sameTime);
                    }
                    sameTime.add(line);
                }
            }
        }

        StringBuilder result = new StringBuilder();
        result.append("ORFEUSZ GATEWAY – GÖRDÜLŐ 24 ÓRÁS NAPLÓ\n");
        result.append("Időszak: ").append(headerFormat.format(new Date(cutoff)))
                .append(" – ").append(headerFormat.format(new Date(now))).append("\n\n");
        for (Map.Entry<Long, ArrayList<String>> entry : entries.entrySet()) {
            for (String line : entry.getValue()) result.append(line).append('\n');
        }
        if (entries.isEmpty()) result.append("Az elmúlt 24 órában nem található naplózott esemény.\n");
        return result.toString();
    }

    /** Returns all retained diagnostic logs (up to the configured 14-day retention). */
    public String getAllLogText() throws IOException {
        StringBuilder result = new StringBuilder();
        result.append("ORFEUSZ GATEWAY – TELJES DIAGNOSZTIKAI NAPLÓ\n");
        result.append("Megőrzés: legfeljebb 14 nap\n\n");
        for (File file : getLogFiles()) {
            if (file == null || !file.isFile()) continue;
            result.append("===== ").append(file.getName()).append(" =====\n");
            try (BufferedReader in = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = in.readLine()) != null) result.append(line).append('\n');
            }
            result.append('\n');
        }
        if (result.length() < 100) result.append("Nincs elérhető diagnosztikai napló.\n");
        return result.toString();
    }

    public ArrayList<File> getLogFiles() {
        ArrayList<File> files = new ArrayList<>();
        File[] found = directory.listFiles((dir, name) -> name.endsWith(".log"));
        if (found != null) {
            java.util.Arrays.sort(found, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
            java.util.Collections.addAll(files, found);
        }
        return files;
    }

    private File dailyFile() { return new File(directory, date() + ".log"); }
    private static String date() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
    private static String timestamp() { return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date()); }
    private static String safe(String value) { return value == null ? "(null)" : value.replace('\n', ' ').replace('\r', ' '); }

    private void pruneOldFiles() {
        File[] files = directory.listFiles((dir, name) -> name.endsWith(".log"));
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - RETENTION_MS;
        for (File file : files) if (file.lastModified() < cutoff) file.delete();
    }
}
